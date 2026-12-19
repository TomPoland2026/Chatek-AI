package pl.chatek.ai;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.*;

public class Background20Test {
    static int checks=0;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    static SharedPreferences prefs(){
        Map<String,Object> vals=new HashMap<>();
        vals.put("wakeName","Busia");vals.put("city","Łódź");vals.put("englishWiki",true);
        return (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
            if(m.getName().startsWith("get")&&a!=null&&a.length==2)return vals.getOrDefault((String)a[0],a[1]);
            if(m.getName().equals("contains"))return vals.containsKey((String)a[0]);
            if(m.getName().equals("getAll"))return vals;
            return null;
        });
    }
    public static void main(String[] args)throws Exception{
        check(AssistantPreferences.fileName("pl.chatek.ai.v17","pl.chatek.ai.MainActivity").equals("pl.chatek.ai.MainActivity"),"existing app preference file");
        check(AssistantPreferences.fileName("pl.chatek.ai","pl.chatek.ai.MainActivity").equals("MainActivity"),"normal package preference file");
        check(WakePhrase.parse("Hej buzia, która godzina","Busia").question.equals("która godzina"),"background uses configured name");
        check(BackgroundAnswerEngine.stopCommand("Zakończ rozmowę"),"voice stop");
        check(BackgroundAnswerEngine.stopCommand("wyłącz asystenta"),"voice stop alias");
        check(!BackgroundAnswerEngine.stopCommand("wyłącz światło"),"not unrelated action");
        check(BackgroundAnswerEngine.requiresUi("ustawienia"),"settings requires UI");
        check(BackgroundAnswerEngine.requiresUi("historia rozmów"),"archive requires UI");
        check(!BackgroundAnswerEngine.requiresUi("historia Polski"),"knowledge available in service");
        check(FollowUpCommand.accepts("opowiedz coś więcej"),"continuation without wake word");
        BackgroundAnswerEngine engine=new BackgroundAnswerEngine(null,prefs());
        check(engine.reply("największa planeta",false).text.contains("Jowisz"),"headless local facts");
        check(engine.reply("ile to dwa plus trzy",false).text.contains("5"),"headless calculation");
        check(engine.reply("która godzina",false).text.matches(".*[0-9]{2}:[0-9]{2}.*"),"headless date");
        check(engine.reply("rzuć monetą",false).text.toLowerCase(Locale.ROOT).matches(".*(orzeł|reszka).*"),"headless coin");
        check(engine.reply("horoskop dla Barana",false).text.contains("Baran"),"headless horoscope");
        check(engine.reply("co warto zobaczyć w Łodzi",false).text.contains("Manufaktura"),"headless travel");
        check(engine.reply("ustawienia",false).text.contains("Otwórz aplikację"),"UI guard");
        System.out.println("Background20Test: "+checks+" checks OK");
    }
}
