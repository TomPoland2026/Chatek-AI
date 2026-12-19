package pl.chatek.ai;

import org.json.*;
import org.jsoup.Jsoup;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** English Wikipedia search and machine translation. Never substitutes untranslated English as a Polish answer. */
final class EnglishWiki {
    static final String PROVIDER="Wikipedia EN • tłumaczenie automatyczne";
    static final String AGENT="ChatekAI/1.8 (personal Android assistant; Wikipedia reader)";
    static final String API="https://en.wikipedia.org/w/api.php?";
    interface Translator {String translate(String text,String from,String to)throws Exception;}
    static String googleResult(String json)throws Exception{
        JSONArray root=new JSONArray(json),segments=root.optJSONArray(0);if(segments==null)throw new IllegalArgumentException("Brak tłumaczenia");
        StringBuilder text=new StringBuilder();for(int i=0;i<segments.length();i++){JSONArray segment=segments.optJSONArray(i);if(segment!=null&&!segment.isNull(0))text.append(segment.optString(0));}
        if(text.toString().trim().isEmpty())throw new IllegalArgumentException("Puste tłumaczenie");return text.toString().trim();
    }
    static String memoryResult(String json)throws Exception{
        JSONObject root=new JSONObject(json);if(root.optInt("responseStatus",0)!=200)throw new IllegalArgumentException("Tłumacz niedostępny");
        JSONObject data=root.optJSONObject("responseData");String text=data==null?"":data.optString("translatedText");
        if(text.trim().isEmpty()||text.toUpperCase(Locale.ROOT).contains("MYMEMORY WARNING"))throw new IllegalArgumentException("Brak tłumaczenia");
        return Jsoup.parse(text).text();
    }
    static List<String> chunks(String s,int maxBytes){
        List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();int size=0;
        for(String word:s.trim().split("\\s+")){
            if(word.isEmpty())continue;int n=word.getBytes(StandardCharsets.UTF_8).length;
            if(size>0&&size+1+n>maxBytes){out.add(b.toString());b.setLength(0);size=0;}
            if(n>maxBytes){for(int i=0;i<word.length();){int cp=word.codePointAt(i);String part=new String(Character.toChars(cp));int p=part.getBytes(StandardCharsets.UTF_8).length;if(size+p>maxBytes){out.add(b.toString());b.setLength(0);size=0;}b.append(part);size+=p;i+=Character.charCount(cp);}continue;}
            if(size>0){b.append(' ');size++;}b.append(word);size+=n;
        }if(size>0)out.add(b.toString());return out;
    }
    static String translate(String text,String from,String to)throws Exception{
        if(text==null||text.trim().isEmpty())return "";
        String bounded=WebEngine.limit(text,2000);
        // Documented MyMemory REST API, max 500 UTF-8 bytes per segment; parallel
        // segments retain order. The public Google endpoint is a best-effort fallback.
        List<String> parts=chunks(bounded,480);
        if(parts.size()<=5){
            ExecutorService pool=Executors.newFixedThreadPool(Math.max(1,Math.min(parts.size(),3)));
            try{
                List<Callable<String>> jobs=new ArrayList<>();for(String p:parts)jobs.add(()->{
                    String url="https://api.mymemory.translated.net/get?q="+WebEngine.enc(p)+"&langpair="+WebEngine.enc(from+"|"+to)+"&mt=1";
                    return memoryResult(WebEngine.download(url,AGENT).text);
                });
                List<String> result=new ArrayList<>();for(Future<String> f:pool.invokeAll(jobs,12,TimeUnit.SECONDS))result.add(f.get());
                return String.join(" ",result);
            }catch(InterruptedException ex){Thread.currentThread().interrupt();throw ex;}catch(Exception ignored){}finally{pool.shutdownNow();}
        }
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        String url="https://translate.googleapis.com/translate_a/single?client=gtx&sl="+from+"&tl="+to+"&dt=t&q="+WebEngine.enc(bounded);
        return googleResult(WebEngine.download(url,AGENT).text);
    }
    static boolean explicit(String q){String n=QuestionAnswer.normalize(q);return n.matches(".*\\b(angielsk[aiąeęij][a-z]* wikipedi[a-z]*|wikipedi[a-z]* po angielsku|wikipedia en|english wikipedia)\\b.*");}
    static String clean(String q){return WebEngine.cleanQuery(q).replaceAll("(?iu)\\b(?:w|na|z)\\s+angielsk(?:iej|ą|a|ą|a?j)\\s+wikipedii\\b","").replaceAll("(?iu)\\b(?:angielska wikipedia|angielskiej wikipedii|wikipedia en|wikipedii po angielsku|english wikipedia)\\b","").trim();}
    static List<Source> parseSearch(String response)throws Exception{
        JSONObject query=new JSONObject(response).optJSONObject("query");JSONArray pages=query==null?null:query.optJSONArray("pages");List<Source> out=new ArrayList<>();
        if(pages==null)return out;List<JSONObject> ordered=new ArrayList<>();for(int i=0;i<pages.length();i++){JSONObject page=pages.optJSONObject(i);if(page!=null)ordered.add(page);}ordered.sort(Comparator.comparingInt(p->p.optInt("index",999)));
        for(JSONObject p:ordered){String title=p.optString("title"),url=p.optString("fullurl"),extract=SpeechText.display(p.optString("extract"));if(!title.isEmpty()&&WebEngine.hostKey(url).equals("en.wikipedia.org")&&!extract.isEmpty())out.add(new Source(title,url,WebEngine.limit(extract,500),"Wikipedia EN",extract,System.currentTimeMillis()));}
        return out;
    }
    static String englishPassages(Source source,String query,boolean detailed){
        List<String> lines=QuestionAnswer.passages(source.content.isEmpty()?source.snippet:source.content);
        Set<String> terms=QuestionAnswer.terms(query);Set<String> generic=new HashSet<>(Arrays.asList("what","which","where","when","how","much","many","the","and","is","are","who","tell","about"));
        terms.removeAll(generic);List<Integer> indices=new ArrayList<>();for(int i=0;i<lines.size();i++)indices.add(i);
        indices.sort(Comparator.comparingInt((Integer i)->QuestionAnswer.overlap(lines.get(i),terms)*3+(i==0?3:0)).reversed().thenComparingInt(i->i));
        int max=detailed?5:3;List<String> pick=new ArrayList<>();int len=0;
        for(int i:indices){String line=lines.get(i);if(len+line.length()>(detailed?1300:900)||line.trim().isEmpty())continue;pick.add(line);len+=line.length();if(pick.size()>=max)break;}
        return String.join("\n\n",pick);
    }
    static Source localize(Source s,String englishQuery,boolean detailed,Translator translator)throws Exception{
        String raw=englishPassages(s,englishQuery,detailed);if(raw.isEmpty())return null;
        String translated=translator.translate(raw,"en","pl");if(translated==null||translated.trim().isEmpty()||QuestionAnswer.normalize(translated).equals(QuestionAnswer.normalize(raw)))return null;
        String title=s.title;try{String t=translator.translate(s.title,"en","pl");if(t!=null&&!t.trim().isEmpty())title=t;}catch(Exception ignored){}
        String body=SpeechText.display(translated);
        return new Source(title,s.url,WebEngine.limit(body,430),PROVIDER,body,System.currentTimeMillis());
    }
    static List<Source> search(String q,boolean detailed){
        List<Source> out=new ArrayList<>();ExecutorService pool=null;
        try{
            String original=clean(q);if(original.isEmpty())return out;
            String english;
            try{english=translate(original,"pl","en");}catch(Exception ex){if(Thread.currentThread().isInterrupted())return out;english=original;}
            if(english.trim().isEmpty())english=original;
            final String en=english;
            String url=API+"action=query&generator=search&gsrsearch="+WebEngine.enc(en)+"&gsrlimit=4&gsrnamespace=0&prop=extracts%7Cinfo&inprop=url&exintro=1&explaintext=1&exchars=1800&format=json&formatversion=2";
            List<Source> found=parseSearch(WebEngine.download(url,AGENT).text);
            if(found.isEmpty()){
                String keywords=String.join(" ",QuestionAnswer.terms(en));
                if(!keywords.isEmpty()&&!QuestionAnswer.normalize(keywords).equals(QuestionAnswer.normalize(en)))try{found=parseSearch(WebEngine.download(url.replace(WebEngine.enc(en),WebEngine.enc(keywords)),AGENT).text);}catch(Exception ignored){}
                if(found.isEmpty())return out;
            }
            List<Callable<Source>> jobs=new ArrayList<>();
            for(int i=0;i<Math.min(2,found.size());i++){Source src=found.get(i);final boolean expand=detailed||i==0;jobs.add(()->{
                Source content=src;
                if(expand)try{Source page=WebEngine.read(src.url,en);if(page.content.length()>src.content.length())content=new Source(src.title,src.url,src.snippet,src.provider,page.content,page.time);}catch(Exception ignored){}
                if(Thread.currentThread().isInterrupted())return null;
                return localize(content,en,detailed,EnglishWiki::translate);
            });}
            pool=Executors.newFixedThreadPool(jobs.size());
            List<Future<Source>> futures=pool.invokeAll(jobs,18,TimeUnit.SECONDS);
            for(int i=0;i<futures.size();i++){
                Source translated=null;try{translated=futures.get(i).get();}catch(Exception ignored){}
                if(translated!=null)out.add(translated);else{Source raw=found.get(i);out.add(new Source(raw.title,raw.url,"","Wikipedia EN • brak tłumaczenia","",raw.time));}
            }
        }catch(InterruptedException ex){Thread.currentThread().interrupt();}catch(Exception ignored){}finally{if(pool!=null)pool.shutdownNow();}
        return out;
    }
    static boolean isTranslated(Source s){return PROVIDER.equals(s.provider);}
    static boolean hasTranslated(List<Source> s){for(Source x:s)if(isTranslated(x))return true;return false;}
}
