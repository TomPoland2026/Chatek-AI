package pl.chatek.ai;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.select.Elements;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

final class WebEngine {
    private static final String AGENT="Mozilla/5.0 (Android 15; Mobile) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36";
    private static final int MAX_BYTES=2_500_000;
    static final Pattern URL=Pattern.compile("(?i)https?://[^\\s<>\\\"']+");
    static String enc(String x){try{return URLEncoder.encode(x,"UTF-8");}catch(Exception e){return x;}}
    static String compact(String s){return s==null?"":s.replaceAll("[\\s\\u00a0]+"," ").trim();}
    static String limit(String s,int n){s=s==null?"":s;return s.length()>n?s.substring(0,n).trim()+"…":s;}
    static String cleanQuery(String s){String q=compact(s).replaceFirst("(?iu)^(chatek[, ]+)?(wyszukaj|poszukaj|znajdź|sprawdź|powiedz mi|proszę|co wiesz o|informacje o)\\s+","");return q.trim().isEmpty()?s:q;}
    static String findUrl(String s){Matcher m=URL.matcher(s);if(m.find())return m.group().replaceAll("[.,;!?\\)]+$","");if(s.matches("(?iu)^(www\\.)?[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}(/[^\\s]*)?$"))return "https://"+s;return null;}
    static String publicUrl(String value) throws Exception {
        if(value==null)throw new IOException("Brak adresu.");String v=value.trim();if(v.startsWith("http://"))v="https://"+v.substring(7);URI u=new URI(v);String host=u.getHost();
        if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("Obsługuję wyłącznie publiczne adresy HTTPS.");
        host=host.toLowerCase(Locale.ROOT);if(!host.contains(".")||host.endsWith(".local")||host.endsWith(".internal")||host.endsWith(".localhost")||host.matches("[0-9.]+")||host.contains(":"))throw new IOException("Adres lokalny jest niedozwolony.");
        for(InetAddress addr:InetAddress.getAllByName(host)){byte[] b=addr.getAddress();boolean carrier=b.length==4&&(b[0]&255)==100&&((b[1]&255)&192)==64;boolean unique=b.length==16&&((b[0]&254)==252);if(addr.isAnyLocalAddress()||addr.isLoopbackAddress()||addr.isLinkLocalAddress()||addr.isSiteLocalAddress()||addr.isMulticastAddress()||carrier||unique)throw new IOException("Nie pobieram stron z sieci prywatnej.");}
        return v.split("#",2)[0];
    }
    static class Response{final String url,text;Response(String u,String t){url=u;text=t;}}
    static Response download(String input,String userAgent) throws Exception {
        String url=input;
        for(int i=0;i<5;i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Anulowano.");url=publicUrl(url);
            HttpURLConnection c=(HttpURLConnection)new java.net.URL(url).openConnection();
            c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent",userAgent);c.setRequestProperty("Accept","text/html,application/xhtml+xml,application/json,application/rss+xml,text/plain,*/*;q=0.5");c.setRequestProperty("Accept-Language","pl-PL,pl;q=0.9,en;q=0.7");
            try{
                int code=c.getResponseCode();if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("Brak adresu przekierowania.");url=new URI(url).resolve(loc).toString();continue;}if(code<200||code>=300)throw new IOException("Serwer HTTP "+code);
                String type=c.getContentType();if(type!=null){String l=type.toLowerCase(Locale.ROOT);if(!(l.contains("text/")||l.contains("html")||l.contains("json")||l.contains("xml")))throw new IOException("To nie jest obsługiwana strona tekstowa.");}
                java.nio.charset.Charset charset=StandardCharsets.UTF_8;if(type!=null){Matcher m=Pattern.compile("(?i)charset=([^;\\s]+)").matcher(type);if(m.find())try{charset=java.nio.charset.Charset.forName(m.group(1).replace("\"",""));}catch(Exception ignored){}}
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Anulowano.");if(out.size()+n>MAX_BYTES)throw new IOException("Strona przekracza limit rozmiaru (2,5 MB).");out.write(buf,0,n);}return new Response(url,new String(out.toByteArray(),charset));}
            }finally{c.disconnect();}
        }throw new IOException("Za dużo przekierowań.");
    }
    // Search result parsers exclude generated AI panels and advertisements.
    static List<Source> parseBrave(String html,String url){List<Source> list=new ArrayList<>();Document doc=Jsoup.parse(html,url);for(Element el:doc.select("[data-type=web]")){Element anchor=el.selectFirst("a[href]"),title=el.selectFirst(".title, .search-snippet-title"),body=el.selectFirst(".generic-snippet .content, .generic-snippet");if(anchor==null||title==null)continue;String href=anchor.absUrl("href"),t=compact(title.text()),s=body==null?"":compact(body.text());if(!href.startsWith("https://")||t.isEmpty())continue;list.add(new Source(limit(t,180),href,limit(s,430),"Brave Search"));if(list.size()>=8)break;}return list;}
    static List<Source> parseDdg(String html,String url){List<Source> list=new ArrayList<>();Document doc=Jsoup.parse(html,url);for(Element e:doc.select(".result")){Element a=e.selectFirst(".result__a[href]"),b=e.selectFirst(".result__snippet");if(a==null)continue;String link=a.absUrl("href");try{URI u=new URI(link);if(u.getHost()!=null&&u.getHost().endsWith("duckduckgo.com")&&u.getRawQuery()!=null){for(String param:u.getRawQuery().split("&"))if(param.startsWith("uddg="))link=URLDecoder.decode(param.substring(5),"UTF-8");}}catch(Exception ignored){}if(link.startsWith("http://"))link="https://"+link.substring(7);if(!link.startsWith("https://"))continue;String title=compact(a.text());if(title.isEmpty())continue;list.add(new Source(limit(title,180),link,b==null?"":limit(compact(b.text()),430),"DuckDuckGo"));if(list.size()>=8)break;}return list;}
    static List<Source> wiki(String q) throws Exception {
        String wikiQuery=compact(q).replaceFirst("(?iu)^(?:co to(?: jest)?|czym jest|kim jest|kto to|opowiedz o|powiedz coś o)\\s+","").replaceAll("[?!.]+$","");
        String url="https://pl.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch="+enc(wikiQuery)+"&gsrlimit=5&gsrnamespace=0&prop=extracts%7Cinfo&inprop=url&exintro=1&explaintext=1&exchars=1200&format=json&formatversion=2";
        Response r=download(url,"ChatekAI/1.0 (personal Android research assistant)");JSONObject j=new JSONObject(r.text);JSONObject query=j.optJSONObject("query");List<Source> list=new ArrayList<>();if(query==null)return list;JSONArray pages=query.optJSONArray("pages");if(pages==null)return list;List<JSONObject> ordered=new ArrayList<>();for(int i=0;i<pages.length();i++){JSONObject p=pages.optJSONObject(i);if(p!=null)ordered.add(p);}ordered.sort(Comparator.comparingInt(p->p.optInt("index",999)));
        for(JSONObject p:ordered){String t=p.optString("title"),u=p.optString("fullurl"),excerpt=SpeechText.display(p.optString("extract"));if(!t.isEmpty()&&u.startsWith("https://"))list.add(new Source(t,u,limit(excerpt,430),"Wikipedia PL",excerpt,System.currentTimeMillis()));}return list;
    }
    static List<Source> web(String q)throws Exception {String url="https://search.brave.com/search?q="+enc(q)+"&source=web";try{Response r=download(url,AGENT);List<Source> list=parseBrave(r.text,r.url);if(!list.isEmpty())return list;}catch(Exception ignored){}Response r=download("https://html.duckduckgo.com/html/?q="+enc(q),AGENT);return parseDdg(r.text,r.url);}
    static List<Source> search(String q){ExecutorService pool=Executors.newFixedThreadPool(2);List<Source> out=new ArrayList<>();try{List<Future<List<Source>>> results=pool.invokeAll(Arrays.asList(()->web(q),()->wiki(q)),15,TimeUnit.SECONDS);Set<String> seen=new HashSet<>();for(int i=0;i<results.size();i++){try{List<Source> list=results.get(i).get();int max=i==0?5:3;for(int n=0;n<Math.min(max,list.size());n++){Source s=list.get(n);if(seen.add(s.url))out.add(s);}}catch(Exception ignored){}}}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{pool.shutdownNow();}return out;}
    /** Independent public search paths; one blocked provider cannot suppress other results. */
    static List<Source> searchWide(String query,String alternate){
        List<Callable<List<Source>>> jobs=new ArrayList<>();
        jobs.add(()->{Response r=download("https://search.brave.com/search?q="+enc(query)+"&source=web",AGENT);return parseBrave(r.text,r.url);});
        jobs.add(()->{Response r=download("https://html.duckduckgo.com/html/?q="+enc(query),AGENT);return parseDdg(r.text,r.url);});
        jobs.add(()->wiki(query));
        if(alternate!=null&&!alternate.trim().isEmpty()&&!QuestionAnswer.normalize(query).equals(QuestionAnswer.normalize(alternate))){
            jobs.add(()->wiki(alternate));jobs.add(()->web(alternate));
        }
        ExecutorService pool=Executors.newFixedThreadPool(Math.min(5,jobs.size()));List<Source> out=new ArrayList<>();
        try{for(Future<List<Source>> f:pool.invokeAll(jobs,18,TimeUnit.SECONDS))try{List<Source> srcs=f.get();if(srcs!=null)out.addAll(srcs);}catch(Exception ignored){}
        }catch(InterruptedException e){Thread.currentThread().interrupt();}finally{pool.shutdownNow();}
        return rankWide(out,query,alternate,18);
    }
    static List<Source> rankWide(List<Source> sources,String q,String alternate,int cap){
        Map<String,Source> unique=new LinkedHashMap<>();
        for(Source s:sources){if(s==null||s.url==null||!s.url.startsWith("https://"))continue;String key=s.url.split("#",2)[0];Source old=unique.get(key);if(old==null||s.content.length()>old.content.length())unique.put(key,s);}
        Set<String> terms=QuestionAnswer.terms(q),extra=QuestionAnswer.terms(alternate==null?"":alternate);
        List<Source> ranked=new ArrayList<>(unique.values());ranked.sort(Comparator.comparingInt((Source s)->QuestionAnswer.overlap(s.title,terms)*6+QuestionAnswer.overlap(s.snippet,terms)*2+QuestionAnswer.overlap(s.title,extra)*3+(s.provider.contains("Wikipedia")?5:0)).reversed());
        List<Source> out=new ArrayList<>();Map<String,Integer> hosts=new HashMap<>();
        for(Source s:ranked){String host=hostKey(s.url);int used=hosts.getOrDefault(host,0);if(used>=4)continue;hosts.put(host,used+1);out.add(s);if(out.size()>=cap)break;}
        return out;
    }
    static List<Source> enrichWide(List<Source> original,String query,int max){
        List<Source> out=new ArrayList<>(original);List<Integer> indices=new ArrayList<>();List<Callable<Source>> tasks=new ArrayList<>();Map<String,Integer> hosts=new HashMap<>();
        for(int i=0;i<original.size()&&indices.size()<max;i++){Source src=original.get(i);String host=hostKey(src.url);if(hosts.getOrDefault(host,0)>=2)continue;if(src.provider.startsWith("Wikipedia EN"))continue;if(src.content.isEmpty()||src.provider.equals("Wikipedia PL")){hosts.merge(host,1,Integer::sum);indices.add(i);tasks.add(()->read(src.url,query));}}
        if(tasks.isEmpty())return out;ExecutorService executor=Executors.newFixedThreadPool(Math.min(tasks.size(),5));
        try{List<Future<Source>> results=executor.invokeAll(tasks,15,TimeUnit.SECONDS);for(int i=0;i<results.size();i++)try{Source page=results.get(i).get();int ix=indices.get(i);Source initial=original.get(ix);out.set(ix,new Source(initial.title,page.url,limit(bestPassages(page.content,query,4,850),850),"Treść strony • "+initial.provider,page.content,page.time));}catch(Exception ignored){}
        }catch(InterruptedException e){Thread.currentThread().interrupt();}finally{executor.shutdownNow();}return out;
    }
    static List<Source> enrich(List<Source> original,String query){
        List<Source> out=new ArrayList<>(original);List<Integer> indices=new ArrayList<>();List<Callable<Source>> tasks=new ArrayList<>();
        for(int i=0;i<original.size()&&indices.size()<2;i++){Source s=original.get(i);if(s.content.isEmpty()&&!s.provider.startsWith("Wikipedia EN")){indices.add(i);tasks.add(()->read(s.url,query));}}
        for(int i=0;i<original.size();i++){Source s=original.get(i);if(s.provider.equals("Wikipedia PL")&&!indices.contains(i)){indices.add(i);tasks.add(()->read(s.url,query));break;}}
        if(tasks.isEmpty())return out;ExecutorService executor=Executors.newFixedThreadPool(tasks.size());
        try{List<Future<Source>> results=executor.invokeAll(tasks,11,TimeUnit.SECONDS);for(int i=0;i<results.size();i++){try{Source page=results.get(i).get();int ix=indices.get(i);Source initial=original.get(ix);out.set(ix,new Source(initial.title,page.url,limit(bestPassages(page.content,query,3,650),650),"Treść strony • "+initial.provider,page.content,page.time));}catch(Exception ignored){}}}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{executor.shutdownNow();}return out;
    }
    static Source parsePage(String html,String url,String question){Document d=Jsoup.parse(html,url);String title=compact(d.title());Element og=d.selectFirst("meta[property=og:title][content]");if(og!=null&&!og.attr("content").trim().isEmpty())title=compact(og.attr("content"));if(title.isEmpty())title=url;SpeechText.removeReferences(d);d.select("script,style,noscript,svg,nav,footer,header,aside,form,iframe,button,[role=navigation],.cookie-banner,.advertisement,.ads,.sidebar,.navbox,.toc,#toc,.mw-indicators").remove();Element main=d.selectFirst(".mw-parser-output, article, main, [role=main]");if(main==null)main=d.body();List<String> paras=new ArrayList<>();if(main!=null){Set<String> seen=new HashSet<>();for(Element p:main.select("p, h1, h2, h3, li, blockquote, pre, tr, dt, dd")){String t=SpeechText.display(compact(p.text()));if(t.length()>=15&&seen.add(t))paras.add(limit(t,1800));if(paras.size()>=180)break;}if(paras.isEmpty()){String t=compact(main.text());if(t.length()>60)paras.add(limit(t,6000));}}
        String all=limit(String.join("\n\n",paras),24000);String excerpt=bestPassages(all,question,4,1100);return new Source(limit(title,220),url,excerpt,"Treść strony",all,System.currentTimeMillis());}
    static Source read(String url,String question)throws Exception{Response r=download(url,AGENT);Source s=parsePage(r.text,r.url,question);if(s.content.length()<65)throw new IOException("Brak czytelnej treści. Strona może wymagać JavaScript, logowania lub zgody na cookies.");return s;}
    static String hostKey(String url){try{String host=new URI(url).getHost();return host==null?"":host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");}catch(Exception e){return "";}}
    static List<String> siteLinks(String html,String url,String question){Set<String> terms=QuestionAnswer.terms(question);if(terms.isEmpty())return Collections.emptyList();Map<String,Integer> matches=new LinkedHashMap<>();String host=hostKey(url);for(Element a:Jsoup.parse(html,url).select("a[href]")){String link=a.absUrl("href").split("#",2)[0];if(!link.startsWith("https://")||host.isEmpty()||!host.equals(hostKey(link))||link.equals(url)||link.matches("(?i).*(\\.(png|jpg|jpeg|gif|webp|svg|pdf|zip|mp4|mp3|css|js)([?].*)?$|/login|/register|/logout|/wp-admin|/cart|/checkout).*"))continue;int rank=QuestionAnswer.overlap(a.text()+" "+link,terms);if(rank>0)matches.merge(link,rank,Math::max);}List<String> links=new ArrayList<>(matches.keySet());links.sort(Comparator.comparingInt((String l)->matches.get(l)).reversed());return new ArrayList<>(links.subList(0,Math.min(3,links.size())));}
    static List<Source> readSite(String url,String question)throws Exception{Response r=download(url,AGENT);List<Source> out=new ArrayList<>();Source page=parsePage(r.text,r.url,question);if(page.content.length()>=40)out.add(page);List<String> links=siteLinks(r.text,r.url,question);if(!links.isEmpty()){ExecutorService pool=Executors.newFixedThreadPool(links.size());try{List<Callable<Source>> tasks=new ArrayList<>();for(String link:links)tasks.add(()->read(link,question));for(Future<Source> f:pool.invokeAll(tasks,12,TimeUnit.SECONDS))try{Source s=f.get();if(hostKey(s.url).equals(hostKey(r.url))&&out.stream().noneMatch(x->x.url.equals(s.url)))out.add(s);}catch(Exception ignored){}}finally{pool.shutdownNow();}}if(out.isEmpty())throw new IOException("Brak czytelnej treści. Strona może wymagać JavaScript lub logowania.");return out;}
    static Set<String> tokens(String q){String plain=Normalizer.normalize(q.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l');Set<String> out=new LinkedHashSet<>();Set<String> ignore=new HashSet<>(Arrays.asList("jak","czy","jest","sie","dla","oraz","ktory","ktora","ktore","tego","tym","jaki","jaka","jakie","przez","prosze","znajdz","wyszukaj","sprawdz","informacje","strona","stronie","podsumuj","the","and","what","about"));for(String w:plain.split("[^a-z0-9]+"))if(w.length()>=3&&!ignore.contains(w))out.add(w);return out;}
    static int score(String text,Set<String> terms){String plain=Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l');int score=0;for(String term:terms){if(plain.contains(term))score+=3;else if(term.length()>5&&plain.contains(term.substring(0,term.length()-2)))score+=1;}return score;}
    static String bestPassages(String all,String q,int max,int chars){if(all.trim().isEmpty())return "";String[] parts=all.split("\\n{2,}");Set<String> terms=tokens(q);List<Integer> ids=new ArrayList<>();for(int i=0;i<parts.length;i++)ids.add(i);if(!terms.isEmpty())ids.sort(Comparator.comparingInt((Integer i)->score(parts[i],terms)).reversed().thenComparingInt(i->i));StringBuilder out=new StringBuilder();for(int ix:ids){if(max<=0)break;String p=parts[ix].trim();if(p.trim().isEmpty())continue;if(out.length()>0)out.append("\n\n");int remaining=chars-out.length();if(remaining<35)break;out.append(limit(p,Math.min(remaining,380)));max--;}return out.toString();}
    static List<Source> rankSaved(List<Source> pages,String q){Set<String> terms=tokens(q);List<Source> result=new ArrayList<>();for(Source s:pages){if(terms.isEmpty()||score(s.title+" "+s.snippet+" "+s.content,terms)>0)result.add(s);}result.sort(Comparator.comparingInt((Source s)->score(s.title,terms)*3+score(s.snippet+" "+s.content,terms)).reversed());return result.subList(0,Math.min(7,result.size()));}
}
