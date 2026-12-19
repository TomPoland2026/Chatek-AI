package pl.chatek.ai;
import java.util.*;

/** A small reference catalogue of stable world records; specific changing records use web search. */
final class RecordFacts {
    static final class Pair {
        final String name,metric,big,small,bigPage,smallPage,pattern;
        Pair(String name,String metric,String big,String small,String bigPage,String smallPage,String pattern){
            this.name=name;this.metric=metric;this.big=big;this.small=small;this.bigPage=bigPage;this.smallPage=smallPage;this.pattern=pattern;
        }
    }
    static final List<Pair> PAIRS=Arrays.asList(
        new Pair("Państwa","powierzchnia","Rosja","Watykan","Rosja","Watykan","panstw[a-z]*|kraj[a-z]*"),
        new Pair("Planety Układu Słonecznego","średnica","Jowisz","Merkury","Jowisz","Merkury_(planeta)","planet[a-z]*"),
        new Pair("Oceany","powierzchnia","Ocean Spokojny","Ocean Arktyczny","Ocean_Spokojny","Ocean_Arktyczny","ocean[a-z]*"),
        new Pair("Kontynenty","powierzchnia (w modelu siedmiu kontynentów)","Azja","Australia","Azja","Australia_(kontynent)","kontynent[a-z]*")
    );
    static boolean largest(String n){return n.matches(".*\\b(najwieksz[a-z]*|najrozleglejsz[a-z]*)\\b.*");}
    static boolean smallest(String n){return n.matches(".*\\b(najmniejsz[a-z]*)\\b.*");}
    static Source src(String name,String page,String info){return new Source(name,"https://pl.wikipedia.org/wiki/"+WebEngine.enc(page).replace("+","%20"),info,"Wikipedia PL • rekord encyklopedyczny",info,System.currentTimeMillis());}
    static String[] split(String q){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?iu)\\b(najwi[ęe]ksz[\\p{L}]+)\\s+(?:i|oraz|a)\\s+(najmniejsz[\\p{L}]+)\\b").matcher(q);
        if(m.find())return new String[]{q.substring(0,m.start())+m.group(1)+q.substring(m.end()),q.substring(0,m.start())+m.group(2)+q.substring(m.end())};
        m=java.util.regex.Pattern.compile("(?iu)\\b(najmniejsz[\\p{L}]+)\\s+(?:i|oraz|a)\\s+(najwi[ęe]ksz[\\p{L}]+)\\b").matcher(q);
        if(m.find())return new String[]{q.substring(0,m.start())+m.group(2)+q.substring(m.end()),q.substring(0,m.start())+m.group(1)+q.substring(m.end())};
        return null;
    }
    static String evidence(List<Source> sources,String q,boolean biggest){
        List<Source> narrowed=new ArrayList<>();
        for(Source s:sources){List<String> selected=new ArrayList<>();for(String p:QuestionAnswer.passages(s.content.isEmpty()?s.snippet:s.content)){String n=QuestionAnswer.normalize(p);if(biggest?largest(n):smallest(n))selected.add(p);}if(!selected.isEmpty())narrowed.add(new Source(s.title,s.url,s.snippet,s.provider,String.join("\n\n",selected),s.time));}
        if(narrowed.isEmpty())return "Nie znalazłem potwierdzenia w pobranych źródłach.";
        QuestionAnswer.Result r=QuestionAnswer.answer(narrowed,q,false,false);
        return r.text.startsWith("Nie znalazłem")?"Nie znalazłem wystarczająco pasującej informacji.":r.text;
    }
    static AssistantInfo.Reply answer(String q){
        String n=QuestionAnswer.normalize(q);boolean big=largest(n),small=smallest(n);
        if(!big&&!small)return null;
        // Changing dimensions, local constraints and exoplanets must be looked up, not answered with a global area catalogue.
        if(n.matches(".*\\b(ludnos[a-z]*|mieszkanc[a-z]*|populac[a-z]*|gestosc|pkb|bogat[a-z]*|biedn[a-z]*|europ[a-z]*|afry[a-z]*|azj[a-z]*|amery[a-z]*|polsk[a-z]*|egzoplanet[a-z]*|wszechswie[a-z]*|mas[a-z]*|glebok[a-z]*|wieku|wagi|wzrostu|dzis|aktualn[a-z]*|poza|odkryt[a-z]*|historyczn[a-z]*|histori[a-z]*|[0-9]{3,4})\\b.*"))return null;
        List<Pair> selected=new ArrayList<>();for(Pair p:PAIRS)if(n.matches(".*\\b(?:"+p.pattern+")\\b.*"))selected.add(p);
        if(selected.isEmpty()){
            if(big&&small&&n.matches(".*\\b(rzecz[a-z]*|obiekt[a-z]*|rekord[a-z]*)\\b.*"))selected.addAll(PAIRS);else return null;
        }
        StringBuilder text=new StringBuilder();List<Source> sources=new ArrayList<>();
        for(Pair p:selected){
            if(text.length()>0)text.append("\n");
            text.append(p.name).append(" (").append(p.metric).append("): ");
            if(big){text.append("największe — ").append(p.big);sources.add(src(p.big,p.bigPage,p.name+": największe według kryterium: "+p.metric+" — "+p.big));}
            if(big&&small)text.append("; ");
            if(small){text.append("najmniejsze — ").append(p.small);sources.add(src(p.small,p.smallPage,p.name+": najmniejsze według kryterium: "+p.metric+" — "+p.small));}
            text.append(".");
        }
        if(selected.size()>1)text.append("\nMożesz zapytać o konkretną kategorię, np. zwierzęta, góry lub budynki.");
        String result=text.toString();return new AssistantInfo.Reply(result,SpeechText.spoken(result),sources);
    }
}
