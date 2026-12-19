package pl.chatek.ai;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

final class DailyEntertainment {
    static final String[] SIGNS={"Baran","Byk","Bliźnięta","Rak","Lew","Panna","Waga","Skorpion","Strzelec","Koziorożec","Wodnik","Ryby"};
    static final String[][] FORMS={
        {"baran","barana","baranie"},{"byk","byka","byku"},{"bliznieta","blizniat","bliznietach"},{"rak","raka","raku"},
        {"lew","lwa","lwie"},{"panna","panny","pannie"},{"waga","wagi","wadze"},{"skorpion","skorpiona","skorpionie"},
        {"strzelec","strzelca","strzelcu"},{"koziorozec","koziorozca","koziorozcu"},{"wodnik","wodnika","wodniku"},{"ryby","ryb","rybach"}
    };
    private static final String[] THEMES={
        "Dziś warto postawić na cierpliwość i spokojne tempo.",
        "To dobry motyw dnia na domknięcie drobnych spraw.",
        "Zwróć uwagę na pomysły, które wcześniej umknęły Twojej uwadze.",
        "Daj sobie przestrzeń na twórcze działanie.",
        "Postaw na szczerą rozmowę zamiast domysłów.",
        "Najważniejsze dziś jest zachowanie równowagi między planami a odpoczynkiem.",
        "Spróbuj spojrzeć na znajomą sytuację z innej perspektywy.",
        "Małe kroki mogą pomóc uporządkować większe zamiary.",
        "Wykorzystaj chwilę na zastanowienie się, czego naprawdę potrzebujesz.",
        "To dobry moment, aby zrobić miejsce na nowe zainteresowania.",
        "Niech dzisiejszym motywem będzie współpraca.",
        "Daj sobie prawo do zmiany zdania i korekty planów.",
        "Zamiast pośpiechu wybierz uważność i dobrą organizację.",
        "Warto docenić rzeczy, które już udało Ci się osiągnąć.",
        "Skup się na zadaniach, na które masz realny wpływ.",
        "Odrobina spontaniczności może urozmaicić rutynę.",
        "Zachowaj otwartość na sugestie innych osób."
    };
    private static final String[] TIPS={
        "Zapisz jeden najważniejszy cel i zacznij właśnie od niego.",
        "Znajdź chwilę dla kogoś, z kim dawno nie rozmawiałeś.",
        "Jeśli pojawi się wątpliwość, daj sobie czas na przemyślenie.",
        "Wybierz spokojną aktywność, która sprawia Ci przyjemność.",
        "Nie odkładaj małego zadania, które możesz łatwo zakończyć.",
        "Zrób krótką przerwę od telefonu i powiadomień.",
        "Zanim podejmiesz decyzję, rozważ kilka możliwości.",
        "Zadbaj o czas na hobby lub coś kreatywnego.",
        "Ustal granice między obowiązkami a własnym czasem.",
        "Pochwal siebie za choćby drobny postęp.",
        "Zadaj więcej pytań, zanim wyciągniesz wnioski.",
        "Wróć do pomysłu, który kiedyś Cię zaintrygował.",
        "Zaplanuj chwilę ciszy albo spacer.",
        "Nie komplikuj prostych spraw.",
        "Uporządkuj jedną rzecz, która od dawna czeka.",
        "Zrób coś miłego dla siebie lub bliskiej osoby.",
        "Wybierz jedno zadanie, któremu dziś poświęcisz uwagę.",
        "Poszukaj inspiracji w muzyce, książce albo rozmowie.",
        "Daj sobie czas na spokojne zakończenie dnia."
    };
    private static final SecureRandom RNG=new SecureRandom();
    static final class HoroscopeRequest {final int sign;HoroscopeRequest(int sign){this.sign=sign;}}
    static HoroscopeRequest horoscopeRequest(String q){
        String n=QuestionAnswer.normalize(q).replaceFirst("^(?:chatek |prosze |pokaz |podaj |powiedz mi |jaki jest )","");
        if(!n.matches(".*\\bhoroskop\\b.*"))return null;
        for(int i=0;i<FORMS.length;i++)for(String form:FORMS[i])if((" "+n+" ").contains(" "+form+" "))return new HoroscopeRequest(i);
        if(n.matches("^(?:horoskop|horoskop dnia|horoskop na dzis|horoskop na dzisiaj|dzisiejszy horoskop|horoskop dla wszystkich|horoskop dla kazdego znaku|horoskop wszystkich znakow|horoskop dla wszystkich znakow(?: zodiaku)?|horoskop dnia dla wszystkich(?: znakow(?: zodiaku)?)?|horoskop na dzis dla wszystkich(?: znakow(?: zodiaku)?)?)$"))return new HoroscopeRequest(-1);
        // Unknown/unspecified sign must not route to unrelated search.
        return new HoroscopeRequest(-2);
    }
    static String one(int sign,LocalDate date){
        long day=date.toEpochDay();
        int a=(int)Math.floorMod(day*7L+sign*3L,(long)THEMES.length);
        int b=(int)Math.floorMod(day*11L+sign*5L,(long)TIPS.length);
        return THEMES[a]+" "+TIPS[b];
    }
    static String dayLabel(LocalDate d){return d.format(DateTimeFormatter.ofPattern("d MMMM yyyy",new Locale("pl","PL")));}
    static AssistantInfo.Reply horoscope(HoroscopeRequest req,LocalDate date){
        if(req.sign==-2)return new AssistantInfo.Reply("Podaj znak zodiaku, np. „horoskop dla Barana”, lub powiedz „horoskop dla wszystkich”.");
        StringBuilder text=new StringBuilder("Horoskop dnia — "+dayLabel(date)+"\n\n");
        if(req.sign>=0)text.append(SIGNS[req.sign]).append("\n").append(one(req.sign,date));
        else for(int i=0;i<SIGNS.length;i++){if(i>0)text.append("\n\n");text.append(SIGNS[i]).append(" — ").append(one(i,date));}
        text.append("\n\nTreść rozrywkowa, nie rzeczywista prognoza.");
        return new AssistantInfo.Reply(text.toString());
    }
    static int coinCount(String q){
        String n=QuestionAnswer.normalize(q).replaceFirst("^(?:chatek |prosze |czy mozesz )","");
        String[] numberWords={"jeden","dwa","trzy","cztery","piec","szesc","siedem","osiem","dziewiec","dziesiec"};for(int i=0;i<numberWords.length;i++)n=n.replaceAll("\\b"+numberWords[i]+"\\b",Integer.toString(i+1));
        Matcher m=Pattern.compile("^(?:rzut moneta|rzuc moneta|rzuc monetka|rzuc monete|rzut monety|rzut monetka|orzel czy reszka)(?: (\\d{1,3})(?: raz(?:y)?)?)?$").matcher(n);
        if(m.matches())return m.group(1)==null?1:Math.max(1,Math.min(20,Integer.parseInt(m.group(1))));
        m=Pattern.compile("^(\\d{1,3}) (?:rzutow|rzuty|razy) moneta$").matcher(n);
        if(m.matches())return Math.max(1,Math.min(20,Integer.parseInt(m.group(1))));
        return 0;
    }
    static String toss(int count,Random random){
        count=Math.max(1,Math.min(20,count));int heads=0;StringJoiner values=new StringJoiner(", ");
        for(int i=0;i<count;i++){boolean h=random.nextBoolean();if(h)heads++;values.add(h?"Orzeł":"Reszka");}
        return count==1?values.toString()+"!":values+"\n\nOrzeł: "+heads+" • Reszka: "+(count-heads);
    }
    static String toss(int count){return toss(count,RNG);}
    static boolean dailyFact(String q){
        return QuestionAnswer.normalize(q).matches("^(?:ciekawostka(?: dnia| na dzis| na dzisiaj)?|dzisiejsza ciekawostka|powiedz ciekawostke(?: dnia| na dzis)?|opowiedz ciekawostke(?: dnia| na dzis)?|podaj ciekawostke(?: dnia| na dzis)?|czy wiesz(?: ze)?|powiedz cos ciekawego)$");
    }
}
