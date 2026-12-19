package pl.chatek.ai;
import java.util.*;
import java.nio.file.*;
import java.lang.reflect.Proxy;
import android.content.SharedPreferences;
import org.json.*;
public class Assistant14Test {
    static int checks=0;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    public static void main(String[] args)throws Exception{
        List<Source> lodz=TravelGuide.lodz();
        check(TravelGuide.destination("Co warto zobaczyć w Łodzi?","Kraków").equals("Łódź"),"Łódź voice question");
        check(TravelGuide.destination("Co można zwiedzić w Krakowie?","Łódź").equals("Kraków"),"Kraków declension");
        check(TravelGuide.destination("atrakcje","Łódź").equals("Łódź"),"home city");
        check(TravelGuide.destination("co to jest Łódź","Łódź")==null,"avoid unrelated guide route");
        String list=TravelGuide.list(lodz).text;
        check(list.contains("Manufaktura")&&list.contains("Księży Młyn")&&list.split("\n").length==7&&!list.contains("kompleks"),"only place names");
        check(TravelGuide.guideSources(lodz)&&lodz.get(1).content.contains("fabryczny"),"details retained");
        check(QuestionAnswer.overlap("Manufaktura",QuestionAnswer.terms("Manufakturze"))>0,"recognize inflected follow-up");
        Source w=new Source("Łódź","https://example.pl/","", "Wikipedia PL","Łódź to miasto w Polsce. Łódź znana jest z przemysłowej historii i zabytków.",1);
        String shortAnswer=QuestionAnswer.answer(Collections.singletonList(w),"Co to jest Łódź?",false,false).text;
        String more=QuestionAnswer.answer(Collections.singletonList(w),"Co to jest Łódź?",false,false,true).text;
        check(shortAnswer.equals("Łódź to miasto w Polsce."),"short definition");
        check(more.length()>shortAnswer.length()+15,"detail longer");
        List<Source> actual=TravelGuide.parse(new JSONObject(Files.readString(Path.of(args[0]))).getJSONObject("parse").getString("text"),"https://pl.wikivoyage.org/wiki/Kraków");
        check(actual.size()>=5,"live Kraków article parser");check(actual.get(0).title.contains("Rynek Główny"),"actual Kraków place");
        check(actual.stream().allMatch(s->s.url.startsWith("https://pl.wikivoyage.org/")),"real citation links");
        System.out.println("Kraków: "+TravelGuide.list(actual).text);
        Map<String,String> p=new HashMap<>();
        SharedPreferences.Editor editor=(SharedPreferences.Editor)Proxy.newProxyInstance(Assistant14Test.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(o,m,a)->{switch(m.getName()){case "putString":p.put((String)a[0],(String)a[1]);return o;case "remove":p.remove(a[0]);return o;case "apply":return null;default:return null;}});
        SharedPreferences prefs=(SharedPreferences)Proxy.newProxyInstance(Assistant14Test.class.getClassLoader(),new Class[]{SharedPreferences.class},(o,m,a)->m.getName().equals("getString")?p.getOrDefault((String)a[0],(String)a[1]):m.getName().equals("edit")?editor:null);
        check(PersonalAssistant.local("Mam na imię Tomek",prefs).contains("Tomek"),"name store");
        check(PersonalAssistant.local("Jak mam na imię?",prefs).contains("Tomek"),"name recall");
        check(PersonalAssistant.local("Zanotuj kupić baterie",prefs).contains("baterie"),"add note");
        check(PersonalAssistant.local("Pokaż notatki",prefs).contains("baterie"),"show notes");
        check(PersonalAssistant.local("Dodaj mleko do listy zakupów",prefs).contains("mleko"),"add shopping");
        check(PersonalAssistant.local("Lista zakupów",prefs).contains("mleko"),"show shopping");
        check(PersonalAssistant.local("Usuń zakup 1",prefs).contains("mleko")&&PersonalAssistant.local("Lista zakupów",prefs).contains("brak"),"remove shopping");
        check(PersonalAssistant.local("Dodaj zadanie zapłacić rachunek",prefs).contains("rachunek"),"task add");
        check(PersonalAssistant.local("Zadania",prefs).contains("rachunek"),"task show");
        check(PersonalAssistant.local("Co warto zobaczyć w Łodzi?",prefs)==null,"unknown question routes to guide");
        System.out.println("OK: "+checks+" checks v1.4");
    }
}
