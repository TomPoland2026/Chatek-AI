package pl.chatek.ai;
import java.nio.file.*;
import java.util.*;
import java.time.*;
import java.lang.reflect.Proxy;
import android.content.SharedPreferences;
import org.json.*;

public class DailyToolsTest {
    static int checks=0;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    public static void main(String[] args)throws Exception{
        LocalDate d=LocalDate.of(2026,12,19),next=d.plusDays(1);
        Set<String> daily=new HashSet<>();
        for(int i=0;i<12;i++){
            String sign=DailyEntertainment.SIGNS[i];
            DailyEntertainment.HoroscopeRequest r=DailyEntertainment.horoscopeRequest("Horoskop dla "+sign);
            check(r!=null&&r.sign==i,"sign "+sign);
            String current=DailyEntertainment.one(i,d);
            check(daily.add(current),"different for each sign");
            check(!current.equals(DailyEntertainment.one(i,next)),"new horoscope tomorrow");
            check(current.equals(DailyEntertainment.one(i,d)),"same horoscope same day");
        }
        check(DailyEntertainment.horoscopeRequest("Horoskop dla Barana").sign==0,"declension");
        check(DailyEntertainment.horoscopeRequest("Horoskop dnia dla Skorpiona").sign==7,"declension");
        check(DailyEntertainment.horoscopeRequest("Horoskop dla wszystkich").sign==-1,"all signs");
        check(DailyEntertainment.horoscopeRequest("horoskop dla nieznanego znaku").sign==-2,"unknown sign clarification");
        String all=DailyEntertainment.horoscope(new DailyEntertainment.HoroscopeRequest(-1),d).text;
        for(String sign:DailyEntertainment.SIGNS)check(all.contains(sign+" —"),"all signs output");
        check(all.contains("rozrywkowa"),"entertainment disclosed");
        check(DailyEntertainment.coinCount("Rzuć monetą")==1,"coin");
        check(DailyEntertainment.coinCount("Rzuć monetą pięć razy")==5,"spoken number");
        check(DailyEntertainment.coinCount("Rzut monetą 10 razy")==10,"ten flips");
        check(DailyEntertainment.coinCount("Orzeł czy reszka")==1,"alternative");
        check(DailyEntertainment.coinCount("2 razy 4")==0,"ordinary math untouched");
        Random heads=new Random(1){public boolean nextBoolean(){return true;}};
        check(DailyEntertainment.toss(1,heads).equals("Orzeł!"),"single heads");
        check(DailyEntertainment.toss(5,heads).contains("Orzeł: 5")&&DailyEntertainment.toss(5,heads).contains("Reszka: 0"),"counts");
        Set<String> outcomes=new HashSet<>();for(int i=0;i<100;i++)outcomes.add(DailyEntertainment.toss(1));
        check(outcomes.size()==2,"random produces both outcomes");
        check(DailyEntertainment.dailyFact("Powiedz ciekawostkę dnia"),"daily fact route");
        check(DailyEntertainment.dailyFact("Ciekawostka na dziś"),"daily fact route");
        check(!DailyEntertainment.dailyFact("historia Łodzi"),"normal search unaffected");
        Path dir=Path.of(args[0]);
        JSONObject home=new JSONObject(Files.readString(dir.resolve("home.json")));
        List<DailyFact.Candidate> featured=DailyFact.featured(home);
        check(!featured.isEmpty(),"actual Wikipedia main page hooks");System.out.println("Featured articles: "+featured.size());
        for(DailyFact.Candidate c:featured)System.out.println(" - "+c.title);
        List<Source> random=DailyFact.articleSources(new JSONObject(Files.readString(dir.resolve("random.json"))));
        check(!random.isEmpty(),"actual random wiki results");
        Source a=DailyFact.select(random,Set.of());check(a!=null&&a.url.startsWith("https://pl.wikipedia.org/wiki/"),"verified article URL");
        Set<String> seen=new HashSet<>();seen.add(QuestionAnswer.normalize(a.title));
        Source b=DailyFact.select(random,seen);check(b!=null&&!b.title.equals(a.title),"next selection is different");
        final Map<String,String> p=new HashMap<>();
        SharedPreferences.Editor editor=(SharedPreferences.Editor)Proxy.newProxyInstance(DailyToolsTest.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(o,m,args0)->{switch(m.getName()){case "putString":p.put((String)args0[0],(String)args0[1]);return o;case "apply":return null;default:return null;}});
        SharedPreferences prefs=(SharedPreferences)Proxy.newProxyInstance(DailyToolsTest.class.getClassLoader(),new Class[]{SharedPreferences.class},(o,m,args0)->m.getName().equals("getString")?p.getOrDefault((String)args0[0],(String)args0[1]):m.getName().equals("edit")?editor:null);
        int[] requests={0};
        DailyFact.Loader loader=(date,old)->{requests[0]++;Source s=DailyFact.select(random,old);return s==null?null:new DailyFact.Fact(date.toString(),s.snippet,Collections.singletonList(s));};
        AssistantInfo.Reply r1=DailyFact.daily(d,true,prefs,loader),r2=DailyFact.daily(d,true,prefs,loader),r3=DailyFact.daily(d,false,prefs,loader);
        check(requests[0]==1&&r1.text.equals(r2.text)&&r2.text.equals(r3.text),"same day cache online and offline");
        AssistantInfo.Reply offline=DailyFact.daily(next,false,prefs,loader);check(offline.text.contains("Ostatnia zapisana")&&requests[0]==1,"offline new day labels old fact");
        AssistantInfo.Reply newest=DailyFact.daily(next,true,prefs,loader);
        check(requests[0]==2&&!newest.sources.get(0).title.equals(r1.sources.get(0).title),"fresh fact next day");
        check(DailyFact.history(prefs).size()>=4,"history persisted");
        check(!DailyFact.daily(next,true,prefs,loader).text.isEmpty()&&requests[0]==2,"new day cache");
        System.out.println("OK: "+checks+" daily tools checks");
    }
}
