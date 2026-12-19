package pl.chatek.ai;
import java.nio.file.*;
import java.util.*;
import org.json.*;
public class WikiKnowledgeTest {
    static int checks=0;static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    static WikiKnowledge.Article load(Path dir,String n)throws Exception{return WikiKnowledge.parse(new JSONObject(Files.readString(dir.resolve(n+".json"))).getJSONObject("parse"));}
    static void req(String question,WikiKnowledge.Kind kind,String subject){WikiKnowledge.Request r=WikiKnowledge.request(question,"");check(r!=null&&r.kind==kind&&r.subject.equals(subject),question+" -> "+(r==null?"null":r.kind+" "+r.subject));}
    public static void main(String[] args)throws Exception{
        req("Historia Poznania",WikiKnowledge.Kind.HISTORY,"Poznań");
        req("Opowiedz o historii Łodzi",WikiKnowledge.Kind.HISTORY,"Łódź");
        req("Ile mieszkańców ma Polska?",WikiKnowledge.Kind.POPULATION,"Polska");
        req("Ile ludzi mieszka w Niemczech?",WikiKnowledge.Kind.POPULATION,"Niemcy");
        req("Ile wynosi liczba ludności we Francji?",WikiKnowledge.Kind.POPULATION,"Francja");
        req("Jaka jest powierzchnia Polski?",WikiKnowledge.Kind.AREA,"Polska");
        req("Powierzchnia Japonii",WikiKnowledge.Kind.AREA,"Japonia");
        req("Jaka jest stolica Czech?",WikiKnowledge.Kind.CAPITAL,"Czechy");
        req("Jaka waluta w Japonii?",WikiKnowledge.Kind.CURRENCY,"Japonia");
        req("Gęstość zaludnienia Poznania",WikiKnowledge.Kind.DENSITY,"Poznań");
        req("Polska ludność i powierzchnia",WikiKnowledge.Kind.PROFILE,"Polska");
        check(WikiKnowledge.request("A powierzchnia?","Poznań").subject.equals("Poznań"),"context");
        check(WikiKnowledge.request("pogoda w Łodzi","")==null,"weather stays separate");
        check(WikiKnowledge.request("co warto zobaczyć w Łodzi","")==null,"guide stays separate");
        check(SpeechText.display("Łódź [ 1 ] to miasto.[a] [potrzebny przypis]").equals("Łódź to miasto."),"remove refs");
        String v=SpeechText.spoken("★ Powierzchnia: 313 933 km² [ 1 ] https://pl.wikipedia.org/wiki/Polska");
        check(v.contains("kilometrów kwadratowych")&&!v.contains("★")&&!v.contains("http")&&!v.contains("["),"clean speech");
        check(SpeechText.spoken("Temperatura: -4°C; 20%").contains("-4 stopni Celsjusza"),"negative temperature");
        check(SpeechText.chunks(("Zdanie do przeczytania. ").repeat(700),2600).size()>4,"long voice answer chunks");
        Path dir=Path.of(args[0]);
        for(String name:new String[]{"polska","poznan","niemcy","francja","japonia"}){
            WikiKnowledge.Article a=load(dir,name);System.out.println(name+": "+a.facts+"; history chars="+a.history.length()+" intro="+a.intro.length());
            check(a.facts.containsKey(WikiKnowledge.Kind.AREA),name+" area");
            check(a.facts.containsKey(WikiKnowledge.Kind.POPULATION),name+" population");
            check(a.facts.get(WikiKnowledge.Kind.POPULATION).contains("stan:"),name+" dated population");
            check(!a.facts.get(WikiKnowledge.Kind.POPULATION).contains("os./km"),name+" population distinct from density");
            check(a.history.length()>350,name+" history section");
            AssistantInfo.Reply r=WikiKnowledge.answer(new WikiKnowledge.Request(WikiKnowledge.Kind.POPULATION,a.title),a);
            check(r.text.contains("liczba ludności")&&r.sources.size()==1,name+" direct answer");
            check(WikiKnowledge.more(r.sources.get(0)).text.length()>r.text.length(),name+" details");
        }
        WikiKnowledge.Article pol=load(dir,"polska"),poz=load(dir,"poznan");
        check(pol.facts.get(WikiKnowledge.Kind.POPULATION).contains("37 563 071"),"Polish population from fixture");
        check(pol.facts.get(WikiKnowledge.Kind.AREA).contains("313 933"),"Polish area from fixture");
        check(poz.facts.get(WikiKnowledge.Kind.POPULATION).contains("534 239"),"Poznań population");
        check(poz.facts.get(WikiKnowledge.Kind.DENSITY).contains("2040"),"Poznań density");
        AssistantInfo.Reply hist=WikiKnowledge.answer(new WikiKnowledge.Request(WikiKnowledge.Kind.HISTORY,"Poznań"),poz);
        check(hist.sources.get(0).url.contains("#Historia"),"section source");
        check(hist.text.length()>100&&!hist.text.contains("[1]"),"hist text");
        check(WikiKnowledge.more(hist.sources.get(0)).text.length()>hist.text.length(),"more history");
        WikiKnowledge.Article ein=load(dir,"einstein");check(ein.intro.contains("Einstein"),"generic non-geo article");
        System.out.println("OK: "+checks+" Wikipedia and speech checks");
    }
}
