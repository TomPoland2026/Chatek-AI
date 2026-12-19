package pl.chatek.ai;

import java.time.*;
import java.time.format.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.*;

/** Small offline utilities. Date parsing is explicit and never silently guesses a year for age. */
final class PracticalTools {
    private static final String[] MONTHS={"stycznia","lutego","marca","kwietnia","maja","czerwca","lipca","sierpnia","wrzesnia","pazdziernika","listopada","grudnia"};
    private static final Locale PL=new Locale("pl","PL");
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMMM uuuu",PL);
    private static String date(LocalDate d){return d.format(DATE);}
    static LocalDate parseDate(String raw,LocalDate today,boolean next){
        String s=AssistantMath.numbers(raw).replaceAll("\\s+r(?:oku)?$","").trim();
        if(s.equals("dzis")||s.equals("dzisiaj"))return today;
        if(s.equals("jutro"))return today.plusDays(1);
        if(s.equals("wczoraj"))return today.minusDays(1);
        if(s.equals("pojutrze"))return today.plusDays(2);
        Matcher m=Pattern.compile("^(\\d{4})[-./](\\d{1,2})[-./](\\d{1,2})$").matcher(s);
        if(m.matches())return LocalDate.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)));
        m=Pattern.compile("^(\\d{1,2})[./ -](\\d{1,2})(?:[./ -](\\d{4}))?$").matcher(s);
        if(m.matches())return dayMonth(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),m.group(3),today,next);
        m=Pattern.compile("^(\\d{1,2}) ("+String.join("|",MONTHS)+")(?: (\\d{4}))?$").matcher(s);
        if(m.matches())return dayMonth(Integer.parseInt(m.group(1)),Arrays.asList(MONTHS).indexOf(m.group(2))+1,m.group(3),today,next);
        throw new IllegalArgumentException("Podaj datę, np. 25 grudnia 2026 lub 25.12.2026");
    }
    private static LocalDate dayMonth(int day,int month,String year,LocalDate today,boolean next){
        LocalDate d=LocalDate.of(year==null?today.getYear():Integer.parseInt(year),month,day);
        if(year==null&&next&&d.isBefore(today))d=d.plusYears(1);
        return d;
    }
    static String answer(String raw,LocalDate today){
        if(raw==null||raw.length()>240)return null;
        String s=HistoryIndex.normalize(raw);
        if(s.matches("^(kiedy jest sylwester|ile dni do sylwestra)$")){LocalDate until=LocalDate.of(today.getYear(),12,31);return "Do sylwestra: "+ChronoUnit.DAYS.between(today,until)+" dni ("+date(until)+").";}
        if(s.matches("^(ile dni do nowego roku|za ile dni nowy rok)$")){LocalDate until=LocalDate.of(today.getYear()+1,1,1);return "Do nowego roku: "+ChronoUnit.DAYS.between(today,until)+" dni.";}
        if(s.matches("^(ile dni do swiat|ile dni do wigilii|ile dni do bozego narodzenia)$")){int day=s.endsWith("narodzenia")?25:24;LocalDate until=LocalDate.of(today.getYear(),12,day);if(until.isBefore(today))until=until.plusYears(1);return "Pozostało "+ChronoUnit.DAYS.between(today,until)+" dni, do "+date(until)+".";}
        try{
            // Preserve separators and minus signs from typed dates and numeric ranges.
            String n=AssistantMath.numbers(raw).replaceAll("[?!.]+$","").replaceAll("minus\\s+(?=[0-9])","-").trim();
            Matcher m=Pattern.compile("^(?:ile dni (?:do|zostalo do|pozostalo do)|za ile dni(?: jest)?) (.+)$").matcher(n);
            if(m.matches()){
                String input=m.group(1);
                if(!input.matches(".*\\d.*"))return null;
                LocalDate goal=parseDate(input,today,true);long days=ChronoUnit.DAYS.between(today,goal);
                return days<0?"Ta data była "+(-days)+" dni temu ("+date(goal)+").":"Pozostało "+days+" dni, do "+date(goal)+".";
            }
            m=Pattern.compile("^(?:ile dni (?:miedzy|pomiedzy)|ile dni od) (.+?) (?:a|do|i) (.+)$").matcher(n);
            if(m.matches()&&m.group(1).matches(".*\\d.*")&&m.group(2).matches(".*\\d.*")){
                LocalDate a=parseDate(m.group(1),today,false),b=parseDate(m.group(2),today,false);
                return "Między "+date(a)+" a "+date(b)+" jest "+Math.abs(ChronoUnit.DAYS.between(a,b))+" dni.";
            }
            m=Pattern.compile("^(?:jaki (?:to )?dzien tygodnia(?: byl|bedzie)?|dzien tygodnia) (.+)$").matcher(n);
            if(m.matches()){LocalDate d=parseDate(m.group(1),today,false);return date(d)+" to "+d.getDayOfWeek().getDisplayName(TextStyle.FULL,PL)+".";}
            m=Pattern.compile("^jaka (?:bedzie )?data za (\\d{1,6}) (?:dni|dzien|tygodni|tygodnie|tydzien)$").matcher(n);
            if(m.matches()){long days=Long.parseLong(m.group(1))*(n.contains("tygod")||n.contains("tydzien")?7:1);return "Będzie "+date(today.plusDays(days))+".";}
            m=Pattern.compile("^(?:rzuc|rzut) (?:(\\d{1,2}) )?(?:kostka|kostke|kostkami|kosci|koscia)(?: (\\d{1,3}) scienna)?$").matcher(n);
            if(m.matches()){
                int count=m.group(1)==null?1:Integer.parseInt(m.group(1)),sides=m.group(2)==null?6:Integer.parseInt(m.group(2));
                if(count<1||count>20||sides<2||sides>100)return "Wybierz od 1 do 20 kości, od 2 do 100 ścian.";
                List<String> results=new ArrayList<>();int sum=0;for(int i=0;i<count;i++){int v=ThreadLocalRandom.current().nextInt(1,sides+1);sum+=v;results.add(Integer.toString(v));}return count==1?"Wypadło: "+sum+".":"Wypadło: "+String.join(", ",results)+". Suma: "+sum+".";
            }
            m=Pattern.compile("^(?:wylosuj|losuj|losowa) (?:liczbe|liczba|numer)(?: od)? (-?\\d{1,10}) (?:do|a) (-?\\d{1,10})$").matcher(n);
            if(m.matches()){long a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(2));if(a>b)return "Początek zakresu musi być mniejszy lub równy końcowi.";return "Wylosowana liczba: "+ThreadLocalRandom.current().nextLong(a,b+1)+".";}
        }catch(DateTimeException|IllegalArgumentException ex){
            if(s.matches("^(ile dni|za ile dni|dzien tygodnia|jaki (?:to )?dzien tygodnia|jaka (?:bedzie )?data za).*"))return "Nie rozpoznaję daty. Podaj dzień, miesiąc i rok, np. 25.12.2026.";
        }
        return null;
    }
}
