package pl.chatek.ai;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.util.regex.*;

final class PersonalAssistant {
    static String local(String raw,SharedPreferences prefs){
        String n=QuestionAnswer.normalize(raw);
        String name=prefs.getString("userName","");
        String hi=name.isEmpty()?"":", "+name;
        String assistantName=prefs.getString("wakeName","Chatek");
        WakePhrase.Match attention=WakePhrase.parse(raw,assistantName,prefs.getString("wakeAliases",""));
        if(attention.found&&attention.question.isEmpty())return "Słucham"+hi+". W czym mogę pomóc?";

        if(n.matches("^(czesc|hej|siema|witaj|dzien dobry|dobry wieczor)$"))return "Cześć"+hi+"! W czym mogę pomóc?";
        if(n.matches("^(jak sie masz|co slychac|co u ciebie|jak leci)$"))return "Wszystko działa"+hi+". Co mogę dla Ciebie zrobić?";
        if(n.matches("^(dziekuje|dzieki|super|dziekuje bardzo|dzieki wielkie)$"))return "Nie ma za co"+hi+"!";
        if(n.matches("^(jak sie nazywasz|jak masz na imie|kim jestes)$"))return "Mam na imię "+assistantName+". Jestem Twoim asystentem.";
        if(n.matches("^(co potrafisz|pomoc|help|jak dzialasz)$"))return "Mogę wyszukiwać informacje, czytać strony, podawać atrakcje, pogodę, wiadomości i wydarzenia, liczyć, prowadzić notatki oraz listę zakupów. Ustawiam budzik, minutnik i przypomnienia, szukam przepisów, meczów, filmów, seriali, muzyki, gier i wydarzeń, sprawdzam kraje oraz miejsca i trasy z GPS. Znam też rabaty, procenty, daty i losowanie liczb. Powiedz „więcej”, by rozwinąć odpowiedź.";
        Matcher m=Pattern.compile("(?iu)^(?:mam na imię|mam na imie|nazywam się|nazywam sie|mów do mnie|mow do mnie)\\s+([\\p{L} -]{2,40})[!.]?$").matcher(raw.trim());
        if(m.matches()){String v=m.group(1).trim();prefs.edit().putString("userName",v).apply();return "Miło mi, "+v+"!";}
        if(n.matches("^(jak mam na imie|jak sie nazywam|znasz moje imie)$"))return name.isEmpty()?"Nie znam jeszcze Twojego imienia. Powiedz „mam na imię…”.":"Masz na imię "+name+".";
        m=Pattern.compile("(?iu)^(?:mieszkam w|mieszkam we|moje miasto to)\\s+([\\p{L} -]{2,60})[!.]?$").matcher(raw.trim());
        if(m.matches()){String city=AssistantInfo.city("w "+m.group(1).trim(),"Łódź");prefs.edit().putString("city",city).apply();return "Zapamiętałem miasto: "+city+".";}
        if(n.equals("jakie jest moje miasto")||n.equals("gdzie mieszkam"))return "Ustawione miasto: "+prefs.getString("city","Łódź")+".";
        if(n.matches("^(co o mnie wiesz|co pamietasz o mnie)$"))return (name.isEmpty()?"Nie zapisałeś imienia.":"Imię: "+name+".")+" Domyślne miasto: "+prefs.getString("city","Łódź")+". Dane są w ustawieniach telefonu.";
        if(n.matches("^(zapomnij o mnie|usun moje dane)$")){prefs.edit().remove("userName").remove("city").apply();return "Usunąłem zapisane imię i ustawienie miasta. Notatki i historia pozostają do osobnego usunięcia.";}
        String v=match(raw,"(?iu)^(?:zanotuj|zapisz notatkę|zapisz notatke|notatka|nowa notatka)[:\\s]+(.+)$");
        if(v!=null)return add(prefs,"notes",v,"Zanotowałem: ");
        if(n.matches("^(notatki|moje notatki|pokaz notatki|przeczytaj notatki|jakie mam notatki)$"))return show(prefs,"notes","Notatki");
        v=match(raw,"(?iu)^(?:dodaj zadanie|nowe zadanie|zadanie)[:\\s]+(.+)$");
        if(v!=null)return add(prefs,"tasks",v,"Dodałem zadanie: ");
        if(n.matches("^(zadania|moje zadania|lista zadan|pokaz zadania|co mam do zrobienia)$"))return show(prefs,"tasks","Zadania");
        v=match(raw,"(?iu)^(?:dodaj|dopisz|wpisz)\\s+(.+?)\\s+(?:do|na)\\s+list[ęey]\\s+zakup[óo]w[!.]?$");
        if(v==null)v=match(raw,"(?iu)^(?:dodaj do listy zakupów|dodaj do listy zakupow|muszę kupić|musze kupic)[:\\s]+(.+)$");
        if(v!=null)return add(prefs,"shopping",v,"Dodałem do zakupów: ");
        if(n.matches("^(lista zakupow|moja lista zakupow|pokaz liste zakupow|co mam kupic|co musze kupic|przeczytaj liste zakupow)$"))return show(prefs,"shopping","Lista zakupów");
        m=Pattern.compile("^(?:usun|odhacz|skresl) (notatke|zadanie|zakup) (\\d+)$").matcher(n);
        if(m.matches()){String key=m.group(1).equals("notatke")?"notes":m.group(1).equals("zadanie")?"tasks":"shopping";try{int pos=Integer.parseInt(m.group(2))-1;List<String> items=load(prefs,key);if(pos<0||pos>=items.size())return "Nie ma takiej pozycji.";String removed=items.remove(pos);save(prefs,key,items);return "Usunąłem: "+removed+".";}catch(Exception e){return "Podaj numer pozycji z listy.";}}
        if(n.matches("^(co robisz|czym sie zajmujesz)$"))return "Czekam na Twoje pytanie.";
        if(n.matches("^(opowiedz zart|powiedz zart|zart)$"))return "Dlaczego komputerowi było zimno? Bo miał otwarte okna.";
        String utility=PracticalTools.answer(raw,java.time.LocalDate.now());if(utility!=null)return utility;
        return AssistantMath.answer(raw);
    }
    private static String match(String s,String pattern){Matcher m=Pattern.compile(pattern).matcher(s.trim());return m.matches()?m.group(1).trim():null;}
    private static List<String> load(SharedPreferences p,String key){List<String> out=new ArrayList<>();try{JSONArray a=new JSONArray(p.getString(key,"[]"));for(int i=0;i<a.length();i++)out.add(a.getString(i));}catch(Exception ignored){}return out;}
    private static void save(SharedPreferences p,String key,List<String> items){p.edit().putString(key,new JSONArray(items).toString()).apply();}
    private static String add(SharedPreferences p,String key,String item,String prefix){List<String> a=load(p,key);if(a.size()>=100)return "Lista ma 100 pozycji. Usuń niepotrzebne pozycje.";item=WebEngine.limit(item,400);a.add(item);save(p,key,a);return prefix+item+".";}
    private static String show(SharedPreferences p,String key,String heading){List<String> a=load(p,key);if(a.isEmpty())return heading+": brak pozycji.";StringBuilder b=new StringBuilder();for(int i=0;i<a.size();i++){if(i>0)b.append("\n");b.append(i+1).append(". ").append(a.get(i));}return b.toString();}
}
