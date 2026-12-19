package pl.chatek.ai;

import android.content.SharedPreferences;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

final class DailyFact {
    static final String CACHE="dailyFactV16", SEEN="dailyFactSeenV16";
    static final String HOME="https://pl.wikipedia.org/wiki/Wikipedia:Strona_główna#main-page-didyouknow";
    static final String AGENT="ChatekAI/1.6 (Android personal assistant)";
    static final String API="https://pl.wikipedia.org/w/api.php?";
    static class Candidate {final String title,hook;Candidate(String title,String hook){this.title=title;this.hook=hook;}}
    static class Fact {
        final String day,text;final List<Source> sources;
        Fact(String d,String t,List<Source> s){day=d;text=t;sources=s;}
        JSONObject json(){JSONObject j=new JSONObject();try{j.put("day",day);j.put("text",text);JSONArray arr=new JSONArray();for(Source s:sources)arr.put(s.json());j.put("sources",arr);}catch(Exception ignored){}return j;}
        static Fact from(String text){try{JSONObject j=new JSONObject(text);List<Source> sources=new ArrayList<>();JSONArray a=j.getJSONArray("sources");for(int i=0;i<a.length();i++)sources.add(Source.from(a.getJSONObject(i)));if(sources.isEmpty()||j.optString("text").isEmpty())return null;return new Fact(j.getString("day"),j.getString("text"),sources);}catch(Exception e){return null;}}
        AssistantInfo.Reply reply(){return new AssistantInfo.Reply("Ciekawostka dnia — "+DailyEntertainment.dayLabel(LocalDate.parse(day))+"\n\n"+text,text,sources);}
    }
    static boolean suitable(String text){
        String n=QuestionAnswer.normalize(text);
        // Choose broadly accessible, non-graphic encyclopedia material, not disambiguation lists.
        return text.length()>=45&&text.length()<=1000&&!n.matches(".*\\b(?:ujednoznacznienie|lista znaczen|zamachowiec|masakra|strzelanina|samobojstwo|ludobojstwo|pornografia|morderca|morderstwo|zabojca|terrorystyczny|terrorysta)\\b.*");
    }
    static List<Candidate> featured(JSONObject root){
        JSONObject p=root.optJSONObject("parse");if(p==null)return Collections.emptyList();
        Document doc=Jsoup.parse(p.optString("text"),"https://pl.wikipedia.org/");
        SpeechText.removeReferences(doc);
        Element box=doc.selectFirst("#main-page-didyouknow");
        if(box==null)return Collections.emptyList();
        List<Candidate> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element para:box.select("p,li")){
            Element link=para.selectFirst("b a[title][href^=/wiki/]");if(link==null)continue;String title=link.attr("title");
            if(title.contains(":")||!seen.add(QuestionAnswer.normalize(title)))continue;
            String hook=SpeechText.display(para.text()).replaceAll("^[…\\.\\s]+","").replaceAll("(?iu)\\s*\\((?:na zdjęciu|widoczn[^)]*|na ilustracji|rysunek)[^)]*\\)\\s*$","").trim();
            if(suitable(hook))out.add(new Candidate(title,hook));
        }
        return out;
    }
    static JSONObject fetch(String query)throws Exception{return new JSONObject(WebEngine.download(API+query+"&format=json&formatversion=2",AGENT).text);}
    static List<Source> articleSources(JSONObject root){
        JSONObject q=root.optJSONObject("query");JSONArray pages=q==null?null:q.optJSONArray("pages");List<Source> out=new ArrayList<>();
        if(pages==null)return out;
        for(int i=0;i<pages.length();i++){
            JSONObject p=pages.optJSONObject(i);if(p==null||p.has("missing")||p.optInt("ns",0)!=0)continue;
            JSONObject pp=p.optJSONObject("pageprops");if(pp!=null&&pp.has("disambiguation"))continue;
            String title=p.optString("title"),url=p.optString("fullurl"),extract=SpeechText.display(p.optString("extract"));
            if(title.isEmpty()||!url.startsWith("https://pl.wikipedia.org/wiki/")||extract.length()<65||!suitable(title+" "+WebEngine.limit(extract,700)))continue;
            String fact=factText(extract);if(fact.isEmpty())continue;
            out.add(new Source(title,url,fact,"Wikipedia • ciekawostka",extract,System.currentTimeMillis()));
        }
        return out;
    }
    static String factText(String extract){
        List<String> sentences=QuestionAnswer.passages(extract);if(sentences.isEmpty())return "";
        String first=sentences.get(0);
        if(first.length()<15||!suitable(first.length()<45?first+"                                             ":first))return "";
        StringBuilder b=new StringBuilder(first);int count=1;
        // Prefer a coherent short passage over an isolated surprising number with no subject.
        for(int i=1;i<sentences.size()&&count<3;i++){String next=sentences.get(i);if(!suitable(next)||b.length()+next.length()+1>590)break;b.append(' ').append(next);count++;}
        return suitable(b.toString())?b.toString():"";
    }
    static boolean used(Source s,Set<String> seen){return seen.contains(QuestionAnswer.normalize(s.title))||seen.contains(QuestionAnswer.normalize(s.snippet));}
    static int score(Source s){
        String n=QuestionAnswer.normalize(s.snippet);int val=s.snippet.length()/80;
        if(n.matches(".*\\b(?:gatunek|rodzina|planeta|gwiazda|kosmos|wynalazek|silnik|fizyka|ocean|zwierze|ptak|roslina|technologia|budowla|muzeum|film|muzyka|jezyk)\\b.*"))val+=12;
        if(n.matches(".*\\b(?:pierwszy|pierwsza|najwiekszy|najwieksza|najmniejszy|najstarszy|najstarsza|milion|tysiecy|niezwykly)\\b.*"))val+=8;
        if(n.matches(".*\\b(?:gmina|wies|osada|powiat|pilkarz|polityk|wybory)\\b.*"))val-=8;
        if(n.matches(".*\\b[0-9]{2,}\\b.*"))val+=3;
        return val;
    }
    static Source select(List<Source> candidates,Set<String> seen){
        Source best=null;int rank=Integer.MIN_VALUE;
        for(Source s:candidates)if(!used(s,seen)&&suitable(s.snippet)){int value=score(s);if(value>rank){rank=value;best=s;}}
        return best;
    }
    static Fact web(LocalDate date,Set<String> seen)throws Exception{
        String day=date.toString();List<Candidate> hooks=Collections.emptyList();
        try{hooks=featured(fetch("action=parse&page=Wikipedia%3AStrona_g%C5%82%C3%B3wna&prop=text&redirects=1&disableeditsection=1"));}catch(Exception ignored){}
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        List<Candidate> fresh=new ArrayList<>();for(Candidate c:hooks)if(!seen.contains(QuestionAnswer.normalize(c.title)))fresh.add(c);
        if(!fresh.isEmpty())try{
            StringJoiner titles=new StringJoiner("|");for(Candidate c:fresh)titles.add(c.title);
            List<Source> articles=articleSources(fetch("action=query&prop=extracts%7Cinfo%7Cpageprops&inprop=url&exintro=1&explaintext=1&exchars=1000&redirects=1&titles="+WebEngine.enc(titles.toString())));
            // A "że ..." statement is already the actual curated fact, not an unanswered question.
            for(Candidate c:fresh)if(QuestionAnswer.normalize(c.hook).startsWith("ze ")){
                for(Source src:articles)if(QuestionAnswer.normalize(c.title).equals(QuestionAnswer.normalize(src.title))&&!used(src,seen)){
                    String statement="Czy wiesz, "+c.hook.replaceAll("[?.!]+$","")+"?";
                    Source article=new Source(src.title,src.url,statement,"Wikipedia • ciekawostka",src.content,src.time);
                    Source original=new Source("Czy wiesz? — Wikipedia",HOME,statement,"Wikipedia • strona główna",statement,src.time);
                    return new Fact(day,statement,Arrays.asList(article,original));
                }
            }
            Source hit=select(articles,seen);if(hit!=null)return new Fact(day,hit.snippet,Collections.singletonList(hit));
        }catch(Exception ignored){}
        // If the front page is empty, reused, or unreachable, draw a fresh batch of random articles.
        for(int attempt=0;attempt<2;attempt++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{
                List<Source> articles=articleSources(fetch("action=query&generator=random&grnnamespace=0&grnlimit=12&prop=extracts%7Cinfo%7Cpageprops&inprop=url&exintro=1&explaintext=1&exchars=1000&redirects=1"));
                Source hit=select(articles,seen);if(hit!=null)return new Fact(day,hit.snippet,Collections.singletonList(hit));
            }catch(Exception ignored){}
        }
        return null;
    }
    static Set<String> history(SharedPreferences prefs){Set<String> seen=new LinkedHashSet<>();try{JSONArray a=new JSONArray(prefs.getString(SEEN,"[]"));for(int i=0;i<a.length();i++)seen.add(a.getString(i));}catch(Exception ignored){}return seen;}
    static AssistantInfo.Reply unavailable(Fact older){
        if(older==null)return new AssistantInfo.Reply("Nie udało się jeszcze pobrać ciekawostki dnia. Włącz internet i spróbuj ponownie.");
        return new AssistantInfo.Reply("Nie mam jeszcze nowej ciekawostki. Ostatnia zapisana ("+older.day+"):\n\n"+older.text,
          "Nie mam jeszcze nowej ciekawostki. Ostatnia zapisana: "+older.text,older.sources);
    }
    interface Loader {Fact load(LocalDate date,Set<String> seen)throws Exception;}
    static synchronized AssistantInfo.Reply daily(LocalDate day,boolean online,SharedPreferences prefs,Loader loader){
        Fact old=Fact.from(prefs.getString(CACHE,""));
        if(old!=null&&old.day.equals(day.toString()))return old.reply();
        if(!online)return unavailable(old);
        Set<String> seen=history(prefs);
        if(old!=null){seen.add(QuestionAnswer.normalize(old.sources.get(0).title));seen.add(QuestionAnswer.normalize(old.text));}
        try{
            Fact f=loader.load(day,seen);if(f==null||!day.toString().equals(f.day)||f.sources.isEmpty()||used(f.sources.get(0),seen)||seen.contains(QuestionAnswer.normalize(f.text)))return unavailable(old);
            seen.add(QuestionAnswer.normalize(f.sources.get(0).title));seen.add(QuestionAnswer.normalize(f.text));while(seen.size()>800)seen.remove(seen.iterator().next());
            prefs.edit().putString(CACHE,f.json().toString()).putString(SEEN,new JSONArray(seen).toString()).apply();
            return f.reply();
        }catch(Exception e){return unavailable(old);}
    }
}
