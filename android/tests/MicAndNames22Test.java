package pl.chatek.ai;
import android.content.SharedPreferences;
import java.util.*;
import java.lang.reflect.Proxy;

public class MicAndNames22Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    static short[] pcm(int amp){short[] a=new short[1600];for(int i=0;i<a.length;i++)a[i]=(short)(i%2==0?amp:-amp);return a;}
    static SharedPreferences prefs(String name,String aliases){return (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)-> {
      if(m.getName().equals("getString"))return "wakeName".equals(a[0])?name:"wakeAliases".equals(a[0])?aliases:a[1];
      if(m.getName().startsWith("get")&&a!=null&&a.length==2)return a[1];return null;
    });}
    public static void main(String[] args)throws Exception{
        check(MicSettings.maxProgress()==155,"slider endpoint");
        check(MicSettings.sliderGain(155)==16f,"16x max");
        check(MicSettings.sliderGain(95)==10f,"10x preset");
        check(MicSettings.gainProgress(16)==155,"inverse max");
        check(MicSettings.sliderGain(500)==16f&&MicSettings.sliderGain(-1)==.5f,"bounded slider");
        check(SpeechSignal.baseThreshold(85)==66.2||Math.abs(SpeechSignal.baseThreshold(85)-66.2)<.01,"old threshold 85");
        check(SpeechSignal.baseThreshold(100)==16,"new lower threshold");
        for(int i=1;i<=100;i++)check(SpeechSignal.baseThreshold(i)<SpeechSignal.baseThreshold(i-1),"monotonic "+i);
        SpeechSignal sig=new SpeechSignal(new SpeechSignal.Config(16,100,true,0));short[] quiet=pcm(25);
        SpeechSignal.Frame f=sig.process(quiet,quiet.length,false);
        check(f.activity&&f.outputRms>=390&&f.gain==16,"very quiet amplified/detected");
        short[] loud=pcm(32000);check(sig.process(loud,1600,true).outputRms<=30000,"auto limiter");
        short[] manual=pcm(32000);check(new SpeechSignal(new SpeechSignal.Config(16,100,false,0)).process(manual,1600,true).outputRms<=30000,"manual limiter");
        check(!sig.process(pcm(0),1600,false).activity,"silence is not speech");
        check(WakeNames.names().length>=30,"catalog");
        Set<String> names=new HashSet<>();
        for(String name:WakeNames.names()){
            check(names.add(HistoryIndex.normalize(name)),"unique name "+name);
            for(String alias:WakeNames.variants(name)){
                WakePhrase.Match m=WakePhrase.parse("Hej "+alias+", jaka jest pogoda?",name);
                check(m.found&&m.question.equals("jaka jest pogoda?"),name+" / "+alias);
                check(WakePhrase.parse(alias,name).found&&WakePhrase.parse(alias,name).question.isEmpty(),"name alone "+alias);
            }
        }
        check(!WakePhrase.parse("Ania, pogoda","Busia").found,"only selected name");
        check(!WakePhrase.parse("Opowiedz o Basi","Basia").found,"not mid sentence");
        check(!WakePhrase.parse("Olek, powiedz coś","Ola").found,"name boundary");
        check(WakePhrase.parse("Cześć Busiu, pogoda","Busia").question.equals("pogoda"),"new greeting");
        check(WakePhrase.parse("Hej Żabko, pogoda","Żabka","Żabko").question.equals("pogoda"),"custom names");
        check(PersonalAssistant.local("Busiu",prefs("Busia","")).startsWith("Słucham"),"name-only typed reply");
        check(PersonalAssistant.local("Buzia",prefs("Busia","")).startsWith("Słucham"),"alias typed reply");
        check(PersonalAssistant.local("jak masz na imię",prefs("Luna","")).contains("Luna"),"assistant uses selected identity");
        check(PersonalAssistant.local("Ania",prefs("Busia",""))==null,"other name not intercepted");
        check(BackgroundAnswerEngine.requiresUi("czułość mikrofonu"),"foreground sensitivity settings command");
        check(BackgroundAnswerEngine.requiresUi("imię asystenta"),"foreground name settings command");
        System.out.println("MicAndNames22Test: "+checks+" checks passed");
    }
}
