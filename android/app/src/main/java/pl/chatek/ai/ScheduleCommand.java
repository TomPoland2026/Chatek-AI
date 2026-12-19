package pl.chatek.ai;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Strict, user-intended clock commands; all time calculations can be tested without Android. */
final class ScheduleCommand {
    enum Kind { ALARM, TIMER, REMINDER }
    enum Action { SET, LIST, CANCEL, ERROR }
    static final class Request {
        final Action action;final Kind kind;final long when,delay;final String label,error;final boolean daily,all;final int hour,minute,id;
        Request(Action a,Kind k,long w,long d,String l,boolean repeat,int h,int m,int id,boolean all,String e){action=a;kind=k;when=w;delay=d;label=l;daily=repeat;hour=h;minute=m;this.id=id;this.all=all;error=e;}
    }
    private static Request error(String message){return new Request(Action.ERROR,null,0,0,"",false,0,0,0,false,message);}
    static String kindName(Kind k){return k==Kind.ALARM?"Budzik":k==Kind.TIMER?"Minutnik":"Przypomnienie";}
    private static Kind kind(String n){return n.startsWith("budzik")||n.startsWith("alarm")?Kind.ALARM:n.startsWith("minutnik")||n.startsWith("timer")?Kind.TIMER:n.startsWith("przypomn")?Kind.REMINDER:null;}
    private static final String CLOCK_KIND="budzik(?:i|a|u)?|alarm(?:y|u|ow)?|minutnik(?:i|a|u)?|timer(?:y|a)?|przypomnieni(?:e|a|ach)";
    private static final Pattern DURATION=Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(godzin(?:a|e|y)?|minut(?:a|e|y)?|sekund(?:a|e|y)?|dni|dzien|h|min|s)(?![a-z])");
    static long duration(String raw){
        String n=AssistantMath.numbers(raw).replaceFirst("^(?:za|na|przez)\\s+","").trim();
        if(n.equals("pol godziny"))return 1800000;
        if(n.equals("poltorej godziny")||n.equals("poltora godziny"))return 5400000;
        if(n.matches("^(?:minute|minuta)$"))return 60000;
        if(n.matches("^(?:godzine|godzina)$"))return 3600000;
        if(n.matches("^(?:sekunde|sekunda)$"))return 1000;
        if(n.equals("kwadrans"))return 900000;
        Matcher m=DURATION.matcher(n);int at=0;double seconds=0;int found=0;
        while(m.find()){
            String between=n.substring(at,m.start()).trim();if(!between.isEmpty()&&!between.equals("i"))return 0;
            double v=Double.parseDouble(m.group(1));String unit=m.group(2);double mult=unit.startsWith("godzin")||unit.equals("h")?3600:unit.startsWith("min")?60:unit.startsWith("sek")||unit.equals("s")?1:86400;
            seconds+=v*mult;at=m.end();found++;
        }
        if(found==0||!n.substring(at).trim().isEmpty()||!Double.isFinite(seconds)||seconds<=0||seconds>31536000)return 0;
        return Math.max(1000,Math.round(seconds*1000));
    }
    private static final String[] HOURS={"polnocy","pierwszej","drugiej","trzeciej","czwartej","piatej","szostej","siodmej","osmej","dziewiatej","dziesiatej","jedenastej","dwunastej","trzynastej","czternastej","pietnastej","szesnastej","siedemnastej","osiemnastej","dziewietnastej","dwudziestej","dwudziestej pierwszej","dwudziestej drugiej","dwudziestej trzeciej"};
    private static final String[] HOURS_NOM={"polnoc","pierwsza","druga","trzecia","czwarta","piata","szosta","siodma","osma","dziewiata","dziesiata","jedenasta","dwunasta","trzynasta","czternasta","pietnasta","szesnasta","siedemnasta","osiemnasta","dziewietnasta","dwudziesta","dwudziesta pierwsza","dwudziesta druga","dwudziesta trzecia"};
    static int[] clock(String raw){
        String n=raw.toLowerCase(Locale.ROOT).replaceAll("[?!.]+$","").trim();n=java.text.Normalizer.normalize(n,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l');
        n=n.replaceFirst("^(?:(?:o|na|godzinie|godzina|godzine|godz)\\s+)+","");
        boolean evening=n.matches(".* (?:po poludniu|wieczorem)$"),night=n.endsWith(" w nocy"),morning=n.endsWith(" rano");
        n=n.replaceFirst(" (?:po poludniu|wieczorem|w nocy|rano)$","");
        if(n.equals("poludnie")||n.equals("poludnia"))return new int[]{12,0};
        for(int i=23;i>=0;i--)for(String form:new String[]{HOURS[i],HOURS_NOM[i]}){
            if(n.equals(form)||n.startsWith(form+" ")){n=i+n.substring(form.length());i=-1;break;}
        }
        // Split a spoken ordinal hour and minute, or accept digits with colon/dot/space.
        String original=n;
        try{n=AssistantMath.numbers(n);}catch(IllegalArgumentException ex){
            // Spoken cardinal hour and minute, e.g. "siedem trzydzieści".
            String[] words=original.split("\\s+");n="";
            for(int i=1;i<words.length;i++)try{
                String h=AssistantMath.numbers(String.join(" ",Arrays.copyOfRange(words,0,i))),min=AssistantMath.numbers(String.join(" ",Arrays.copyOfRange(words,i,words.length)));
                if(h.matches("\\d{1,2}")&&min.matches("\\d{1,2}")&&Integer.parseInt(h)<=23&&Integer.parseInt(min)<=59){n=h+":"+min;break;}
            }catch(RuntimeException ignored){}
            if(n.isEmpty())throw ex;
        }
        Matcher m=Pattern.compile("^(\\d{1,2})(?:[:. ](\\d{1,2}))?$").matcher(n);
        if(!m.matches())throw new IllegalArgumentException("Podaj godzinę, np. 7:30 lub o siódmej trzydzieści.");
        int h=Integer.parseInt(m.group(1)),minute=m.group(2)==null?0:Integer.parseInt(m.group(2));
        if((evening||night&&h>=8)&&h<12)h+=12;if(morning&&h==12)h=0;
        if(h>23||minute>59)throw new IllegalArgumentException("Godzina musi być od 00:00 do 23:59.");
        return new int[]{h,minute};
    }
    private static final class Moment {long at,delay;boolean daily;int h,m;Moment(long a,long d,boolean repeat,int h,int m){at=a;delay=d;daily=repeat;this.h=h;this.m=m;}}
    private static Moment time(String raw,ZonedDateTime now,Kind k){
        String value=raw.trim().replaceAll("[?!.]+$","");String normalized=HistoryIndex.normalize(value);
        boolean daily=normalized.contains("codziennie")||normalized.contains("kazdego dnia");value=value.replaceAll("(?iu)\\b(?:codziennie|każdego dnia|kazdego dnia)\\b","").trim();
        long delay=0;try{delay=duration(value);}catch(IllegalArgumentException ignored){}
        if(delay>0){if(daily)throw new IllegalArgumentException("Codzienny budzik wymaga godziny.");return new Moment(now.toInstant().toEpochMilli()+delay,delay,false,0,0);}
        if(k==Kind.TIMER)throw new IllegalArgumentException("Podaj czas minutnika, np. 5 minut i 30 sekund.");
        // Calendar date (today/tomorrow or a fully specified date), followed by an hour.
        value=value.replaceFirst("(?iu)^(?:na|w|we)\\s+","").trim();
        String plain=java.text.Normalizer.normalize(value.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l');
        String[] ordinalDays={"pierwszego","drugiego","trzeciego","czwartego","piatego","szostego","siodmego","osmego","dziewiatego","dziesiatego","jedenastego","dwunastego","trzynastego","czternastego","pietnastego","szesnastego","siedemnastego","osiemnastego","dziewietnastego","dwudziestego","dwudziestego pierwszego","dwudziestego drugiego","dwudziestego trzeciego","dwudziestego czwartego","dwudziestego piatego","dwudziestego szostego","dwudziestego siodmego","dwudziestego osmego","dwudziestego dziewiatego","trzydziestego","trzydziestego pierwszego"};
        for(int i=ordinalDays.length-1;i>=0;i--)if(plain.startsWith(ordinalDays[i]+" ")){value=(i+1)+plain.substring(ordinalDays[i].length());break;}
        String day="",clock=value;
        Matcher m=Pattern.compile("(?iu)^(dzisiaj|dziś|dzis|jutro|pojutrze|poniedziałek|poniedzialek|wtorek|środę|srode|środa|sroda|czwartek|piątek|piatek|sobotę|sobote|sobota|niedzielę|niedziele|niedziela|\\d{1,2}[./]\\d{1,2}(?:[./]\\d{4})?|\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}\\s+\\p{L}+(?:\\s+\\d{4})?)\\s+(?:o\\s+)?(.+)$").matcher(value);
        if(m.matches()){day=m.group(1);clock=m.group(2);}else{
            m=Pattern.compile("(?iu)^(.+?)\\s+(dzisiaj|dziś|dzis|jutro|pojutrze)$").matcher(value);
            if(m.matches()){clock=m.group(1);day=m.group(2);}
        }
        int[] hm=clock(clock);String dn=HistoryIndex.normalize(day);String[] weekdays={"poniedzialek","wtorek","sroda","czwartek","piatek","sobota","niedziela"};if(dn.equals("srode"))dn="sroda";if(dn.equals("sobote"))dn="sobota";if(dn.equals("niedziele"))dn="niedziela";
        int weekday=Arrays.asList(weekdays).indexOf(dn);
        LocalDate date=weekday>=0?now.toLocalDate().with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.of(weekday+1))):day.isEmpty()?now.toLocalDate():PracticalTools.parseDate(day,now.toLocalDate(),true);
        ZonedDateTime z=date.atTime(hm[0],hm[1]).atZone(now.getZone());
        if(!z.isAfter(now)){if(weekday>=0)z=z.plusDays(7);else if(day.isEmpty()||daily)z=z.plusDays(1);else throw new IllegalArgumentException("Podany termin już minął.");}
        if(daily&&k!=Kind.ALARM)throw new IllegalArgumentException("Powtarzanie codziennie jest dostępne dla budzika.");
        return new Moment(z.toInstant().toEpochMilli(),0,daily,hm[0],hm[1]);
    }
    static Request parse(String raw,ZonedDateTime now){
        if(raw==null||raw.length()>500)return null;String q=raw.trim(),n=HistoryIndex.normalize(q);
        Matcher m=Pattern.compile("^(?:pokaz |przeczytaj |jakie mam |lista |moje )?("+CLOCK_KIND+")$").matcher(n);
        if(m.matches())return new Request(Action.LIST,kind(m.group(1)),0,0,"",false,0,0,0,false,"");
        if(n.matches("^(alarmy i przypomnienia|moje alarmy i przypomnienia|lista alarmow i przypomnien|moje terminy|pokaz terminy)$"))return new Request(Action.LIST,null,0,0,"",false,0,0,0,false,"");
        m=Pattern.compile("^(?:anuluj|usun|skasuj|wylacz|zatrzymaj) (wszystkie |wszystkich )?("+CLOCK_KIND+")(?: (?:numer )?(\\d{1,9}))?$").matcher(n);
        if(m.matches())return new Request(Action.CANCEL,kind(m.group(2)),0,0,"",false,0,0,m.group(3)==null?0:Integer.parseInt(m.group(3)),m.group(1)!=null,"");
        m=Pattern.compile("^(?:anuluj|usun|skasuj) termin (?:numer )?(\\d{1,9})$").matcher(n);
        if(m.matches())return new Request(Action.CANCEL,null,0,0,"",false,0,0,Integer.parseInt(m.group(1)),false,"");
        Matcher set=Pattern.compile("(?iu)^(?:(?:ustaw|nastaw|włącz|wlacz|uruchom|dodaj|zaplanuj)\\s+)?(budzik|alarm|minutnik|timer|przypomnienie)\\s+(.+)$").matcher(q);
        String rest,label="";Kind k;
        if(set.matches()){k=kind(HistoryIndex.normalize(set.group(1)));rest=set.group(2);}
        else {
            Matcher remind=Pattern.compile("(?iu)^(?:przypomnij(?:\\s+mi)?)(?:\\s+(.+))?$").matcher(q);
            Matcher wake=Pattern.compile("(?iu)^(?:obudź|obudz)(?:\\s+mnie)?\\s+(.+)$").matcher(q);
            if(remind.matches()){if(n.matches("^przypomnij(?: mi)? (?:co|kto|jak|gdzie|dlaczego).*")&&!n.matches(".*(?:za |jutro|pojutrze|dzis| o [0-9]).*"))return null;k=Kind.REMINDER;rest=remind.group(1);if(rest==null)return error("Powiedz np. przypomnij mi za 10 minut o herbacie.");}
            else if(wake.matches()){k=Kind.ALARM;rest=wake.group(1);}
            else if(n.matches("^(?:ustaw|nastaw|wlacz|dodaj|uruchom) (?:budzik|alarm|minutnik|timer|przypomnienie)$"))return error("Podaj termin, np. ustaw budzik na 7:30 albo minutnik na 5 minut.");
            else return null;
        }
        try{
            if(k!=Kind.REMINDER){Moment t=time(rest,now,k);return new Request(Action.SET,k,t.at,t.delay,kindName(k),t.daily,t.h,t.m,0,false,"");}
            // Reminder labels are preserved as originally spoken or typed.
            List<String[]> options=new ArrayList<>();
            m=Pattern.compile("(?iu)^(.+?)\\s+(?:żeby|zeby|aby|o tym żeby|o tym, żeby)\\s+(.+)$").matcher(rest);
            if(m.matches())options.add(new String[]{m.group(1),m.group(2)});
            m=Pattern.compile("(?iu)^(?:o\\s+)?(.+?)\\s+((?:za|jutro|pojutrze|dzisiaj|dziś|dzis|na\\s+\\d|o\\s+\\d|o\\s+\\p{L}+).+)$").matcher(rest);
            if(m.matches())options.add(new String[]{m.group(2),m.group(1)});
            // Try every " o " boundary, from right to left, so "jutro o 7 o lekach" is accepted.
            Matcher boundaries=Pattern.compile("(?iu)\\s+o\\s+").matcher(rest);while(boundaries.find()){options.add(new String[]{rest.substring(0,boundaries.start()),rest.substring(boundaries.end())});options.add(new String[]{"o "+rest.substring(boundaries.end()),rest.substring(0,boundaries.start()).replaceFirst("(?iu)^o\\s+","")});}
            m=Pattern.compile("(?iu)^(.+?),\\s*(.+)$").matcher(rest);if(m.matches())options.add(new String[]{m.group(1),m.group(2)});
            for(String[] pair:options)try{
                label=pair[1].trim().replaceAll("[?!.]+$","");if(label.isEmpty())continue;Moment t=time(pair[0],now,k);
                return new Request(Action.SET,k,t.at,t.delay,WebEngine.limit(label,160),false,t.h,t.m,0,false,"");
            }catch(RuntimeException ignored){}
            return error("Podaj termin i treść. Na przykład: przypomnij mi za 10 minut o herbacie, lub przypomnij mi jutro o 7:30 żeby wyjść.");
        }catch(RuntimeException e){return error(e.getMessage()==null?"Nie rozpoznałem terminu.":e.getMessage());}
    }
    static long nextDaily(int hour,int minute,ZonedDateTime now){ZonedDateTime n=now.toLocalDate().atTime(hour,minute).atZone(now.getZone());if(!n.isAfter(now))n=n.plusDays(1);return n.toInstant().toEpochMilli();}
}
