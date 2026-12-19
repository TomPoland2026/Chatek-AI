package pl.chatek.ai;
import org.json.*;
import java.util.*;

public class Wake23Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    static String result(String text,double conf,double start,double end){
        return new JSONObject().put("text",text).put("result",new JSONArray().put(new JSONObject().put("word",text).put("conf",conf).put("start",start).put("end",end))).toString();
    }
    public static void main(String[] args)throws Exception{
        WakeDetector busia=new WakeDetector("Busia","");
        for(String s:Arrays.asList("Busia","Buzia","Busiu","Busza","Buzie","Busie","Buzi","Hej bozia","Halo Buzia"))check(busia.isStandalone(s),"short wake "+s);
        check(!busia.isStandalone("Busia jaka pogoda"),"inline question not a standalone call");
        check(!busia.isStandalone("Widziałem buzię"),"not a mid-sentence name");
        check(!busia.isStandalone("Kasia"),"other name");
        check(WakePhrase.parse("Hej Busia, jaka pogoda?","Busia").question.equals("jaka pogoda?"),"full query intact");
        JSONArray grammar=new JSONArray(busia.grammar());Set<String> terms=new HashSet<>();for(int i=0;i<grammar.length();i++)terms.add(grammar.getString(i));
        check(terms.contains("buzia")&&terms.contains("busia")&&terms.contains("busie")&&terms.contains("hej buzia")&&terms.contains("[unk]"),"known terms and unknown state");
        check(!terms.contains("kasia"),"only selected name grammar");
        check(new JSONArray(new WakeDetector("Żabka","żabko").grammar()).toString().contains("żabko"),"accented trained vocabulary");
        check(new WakeDetector("Chatek","").isStandalone("chatka"),"Chatek variant");
        check(busia.acceptFocused("",result("buzia",.95,.3,.85),1200,5),"empty normal result can activate with high focused confidence");
        check(busia.acceptFocused("buzio",result("buzia",.85,.3,.85),1200,5),"near normal result confirmed");
        check(!busia.acceptFocused("witaj w domu",result("buzia",.95,.3,.85),1200,5),"unrelated ordinary speech rejected");
        check(busia.acceptFocused("usa",.45,result("busza",.58,.2,.74),1200,5),"low confidence USA mishear of Busia");
        check(!busia.acceptFocused("usa",.99,result("busza",.99,.2,.74),1200,5),"actual high-confidence USA is not a call");
        check(busia.acceptFocused("usług",1,result("busza",.76,.2,.65),1200,5),"Busiu phonetic fallback with confirmed name");
        check(!busia.acceptFocused("usług",1,result("bu",.99,.2,.65),1200,5),"fragment is not enough");
        check(new WakeDetector("Chatek","").acceptFocused("kate",.58,result("chatek",1,.2,.8),1200,5),"weak Kate mishear of Chatek");
        check(!new WakeDetector("Chatek","").acceptFocused("kate",1,result("chatek",1,.2,.8),1200,5),"strong unrelated Kate rejected");
        check(WakeDetector.ordinaryConfidence(result("usa",.45,.2,.7),"usa")==.45,"ordinary confidence extracted");
        check(WakeDetector.ordinaryConfidence("{\"text\":\"usa\"}","usa")==1,"missing confidence conservative");
        check(busia.grammar(x->x.equals("buzia")||x.equals("hej")).contains("hej buzia")&&!busia.grammar(x->x.equals("buzia")).contains("busia"),"native vocabulary filter");
        check(busia.grammar(x->false)==null,"no supported token disables focused decoder");
        check(!busia.acceptFocused("kasia",result("buzia",.99,.3,.85),1200,5),"wrong name rejected");
        check(!busia.acceptFocused("buzio",result("buzia [unk]",.95,.3,.85),1200,5),"unknown token never activates");
        check(!busia.acceptFocused("",result("buzia",.70,.3,.85),1200,5),"weak confidence");
        check(!busia.acceptFocused("",result("buzia",.99,.3,.34),1200,5),"too short acoustic evidence");
        check(!busia.acceptFocused("",result("buzia",.99,.3,.85),3200,5),"long segment rejected");
        check(!busia.acceptFocused("",result("buzia",.99,.3,.85),1200,0),"silence rejected");
        check(!busia.acceptFocused("",new JSONObject().put("text","buzia").toString(),1200,5),"no confidence rejected");
        check(!busia.acceptFocused("",result("buzia jaka pogoda",.99,.3,.85),1200,5),"restricted decoder cannot submit questions");
        check(WakeDetector.forceEndpoint(2000,1100,1200,0,900,true,false),"flush quiet raw sound without partial");
        check(!WakeDetector.forceEndpoint(2000,1100,1900,0,900,true,false),"do not cut active speech");
        check(WakeDetector.forceEndpoint(3000,1000,2950,1500,900,true,true),"stable name in noise");
        check(!WakeDetector.forceEndpoint(3000,1000,2950,1500,900,false,true),"do not force questions based on stable name");
        check(WakeDetector.windowAllows(22000,21000,0),"question window active");
        check(!WakeDetector.windowAllows(22000,23000,0),"expired window");
        check(WakeDetector.windowAllows(22000,23000,21500),"question started in window can finish");
        check(!WakeDetector.windowAllows(22000,38000,21500),"hard limit");
        check(!WakeDetector.windowAllows(22000,23000,22500),"not started in window");
        check(!WakeDetector.windowAllows(0,2000,0),"closed window");
        check(WakeDetector.QUESTION_MS==20000,"default prompt window duration");
        check(WakeDetector.questionMillis(1)==5000,"minimum prompt");
        check(WakeDetector.questionMillis(120)==120000,"maximum prompt");
        check(WakeDetector.questionMillis(500)==120000,"clamp excessive prompt");
        check(WakeDetector.questionMillis(45)==45000,"selected duration");
        check(WakeDetector.windowAllows(121000,120000,0),"long selected window");
        WakeDetector.AudioWindow audio=new WakeDetector.AudioWindow(4);audio.add(new short[]{1,2,3},3);audio.add(new short[]{4,5,6},3);
        check(Arrays.equals(audio.snapshot(),new short[]{3,4,5,6}),"rolling PCM chronological");
        audio.clear();check(audio.snapshot().length==0,"clear between utterances");
        audio.add(new short[]{9,8,7},2);check(Arrays.equals(audio.snapshot(),new short[]{9,8}),"exact sample length");
        System.out.println("Wake23Test: "+checks+" checks passed");
        if(args.length>0){
            java.nio.file.Path dir=java.nio.file.Path.of(args[0]);java.nio.file.Files.createDirectories(dir);
            for(String name:WakeNames.names())java.nio.file.Files.writeString(dir.resolve(name+".json"),new WakeDetector(name,"").grammar());
        }
    }
}
