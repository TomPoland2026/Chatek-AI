package pl.chatek.ai;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** Specialized internet categories: each reply is backed by fetched items, never invented. */
final class DiscoveryTools {
    enum Type { RECIPE, SPORT, EVENTS, FILM, SERIES, MUSIC, GAME, COUNTRY, CULTURE }
    static final class Request {
        final Type type;final String subject;final boolean near;
        Request(Type t,String s,boolean n){type=t;subject=s;near=n;}
    }
    static String clean(String q){return q.trim().replaceAll("[?!.]+$","").replaceFirst("(?iu)^(?:wyszukaj|poszukaj|znajdź|znajdz|pokaż|pokaz|sprawdź|sprawdz|podaj|powiedz mi)\\s+","").trim();}
    static Request parse(String raw){
        if(raw==null||raw.length()>350||WebEngine.findUrl(raw)!=null)return null;String q=clean(raw),n=HistoryIndex.normalize(q);boolean near=MapsTools.nearbyEvent(raw);
        Matcher m=Pattern.compile("(?iu)^(?:przepis(?:y)?(?:\\s+kulinarn[ey])?\\s*(?:na|jak)?|jak\\s+(?:ugotować|ugotowac|upiec|usmażyć|usmazyc|przyrządzić|przyrzadzic|zrobić|zrobic|przygotować|przygotowac))\\s*(.*)$").matcher(q);
        if(m.matches()&&!n.matches(".*(?:przepis praw|przepisy praw|przepis drogow|przepisy drogow|przepis podatk|przepisy podatk).*")){
            boolean implicit=n.matches("^jak (?:zrobic|przygotowac).*");
            if(!implicit||n.matches(".*(?:pizz|nalesnik|pierog|zup|ciast|chleb|salat|kotlet|kurczak|schab|makaron|spaghetti|bigos|barszcz|rosol|jaj|kanap|deser|sos|ryz|risotto|gulasz|plack|omlet|kaw|herbat|sernik|tort|ziemniak|kebab|fryt|hamburger|sushi|lasagn).*"))
                return new Request(Type.RECIPE,m.group(1).trim(),false);
        }
        if(n.matches("^(?:mecz(?:e|ow|u)?|wynik(?:i)? (?:mecz|sport).*|terminarz(?: meczow| ligi)?|kiedy gra(?:ja)?|kto gra|z kim gra(?:ja)?|pilka nozna|liga mistrzow|ekstraklasa|premier league|nba|koszykowka)(?: |$).*"))return new Request(Type.SPORT,q,near);
        if(near||n.matches("^(?:wydarzenia|koncerty|koncert|imprezy|spektakle|co sie odbywa|co robic w weekend)(?: |$).*"))return new Request(Type.EVENTS,q,near);
        if(n.matches("^(?:(?:najnowsze|nowe|premiery|premiera|nadchodzace|aktualne|polecane|jakie sa|co graja) )?(?:filmy|filmow|film|premiery filmowe|kino|kinowe|w kinach)(?: |$).*"))return new Request(Type.FILM,q,false);
        if(n.matches("^(?:(?:najnowsze|nowe|premiery|premiera|nadchodzace|aktualne|polecane|jakie sa) )?(?:seriale|seriali|serial|serialowe|odcinki)(?: |$).*"))return new Request(Type.SERIES,q,false);
        if(n.matches("^(?:(?:najnowsza|najnowsze|nowa|nowe|premiery|premiera|aktualna|popularna|popularne) )?(?:muzyka|muzyki|albumy|album|piosenki|utwory|utwor|single|singiel|muzyczne|wydania muzyczne)(?: |$).*"))return new Request(Type.MUSIC,q,false);
        if(n.matches("^(?:(?:najnowsze|nowe|premiery|premiera|nadchodzace|aktualne|polecane|jakie sa) )?(?:gry|gra|gier|growe|na steam)(?: |$).*")&&!n.matches(".*(?:gra w pilke|gra druzyna).*"))return new Request(Type.GAME,q,false);
        m=Pattern.compile("(?iu)^(?:kultura|kulturze|tradycje|tradycji|zwyczaje|obyczaje|obrzędy|obrzedy|kuchnia tradycyjna)(?:\\s+(?:kraju|państwa|panstwa|w|we|z|o))?\\s+(.+)$").matcher(q);if(m.matches())return new Request(Type.CULTURE,m.group(1).trim(),false);
        m=Pattern.compile("(?iu)^(?:informacje o kraju|informacje o państwie|informacje o panstwie|opowiedz o kraju|opowiedz o państwie|opowiedz o panstwie|profil kraju|kraj|państwo|panstwo)\\s+(.+)$").matcher(q);if(m.matches())return new Request(Type.COUNTRY,m.group(1).trim(),false);
        return null;
    }
    private static AssistantInfo.Reply list(String heading,List<Source> src,int max){
        List<Source> picked=new ArrayList<>();StringBuilder b=new StringBuilder(heading),s=new StringBuilder();Set<String> seen=new HashSet<>();
        for(Source item:src){if(item.title.isEmpty()||!item.url.startsWith("https://")||!seen.add(HistoryIndex.normalize(item.title)))continue;picked.add(item);b.append("\n").append(picked.size()).append(". ").append(item.title);if(!item.snippet.isEmpty())b.append(" — ").append(WebEngine.limit(item.snippet,260));if(picked.size()<=4)s.append(item.title).append(item.snippet.isEmpty()?"":". "+SpeechText.spoken(WebEngine.limit(item.snippet,150))).append(". ");if(picked.size()>=max)break;}
        if(picked.isEmpty())return new AssistantInfo.Reply(heading+"\nNie znalazłem danych w dostępnych źródłach.");
        return new AssistantInfo.Reply(b.toString(),s.toString(),picked);
    }
    private static List<Source> web(String query){try{return WebEngine.web(query);}catch(Exception e){return Collections.emptyList();}}
    private static List<Source> news(String query){
        try{return AssistantInfo.parseRss(WebEngine.download("https://news.google.com/rss/search?q="+WebEngine.enc(query+" when:30d")+"&hl=pl&gl=PL&ceid=PL%3Apl","ChatekAI/2.6").text,"Google News");}catch(Exception e){return Collections.emptyList();}
    }
    private static AssistantInfo.Reply freshSearch(String heading,String query){
        List<Source> a=new ArrayList<>(news(query));if(a.isEmpty())a.addAll(web(query));
        if(a.isEmpty())return new AssistantInfo.Reply("Nie udało się pobrać aktualnych wyników. Otwórz wyszukiwanie w przeglądarce.", "Nie udało się pobrać aktualnych wyników.",Collections.singletonList(new Source("Wyszukaj w przeglądarce","https://www.google.com/search?q="+WebEngine.enc(query),"","Wyszukiwanie")));
        return list(heading+" • źródła i zapowiedzi",a,7);
    }

    private static JSONObject recipeObject(Object root,int depth){
        if(depth>10)return null;
        if(root instanceof JSONObject){JSONObject j=(JSONObject)root;Object type=j.opt("@type");if("Recipe".equals(type)||type instanceof JSONArray&&type.toString().contains("\"Recipe\""))return j;
            Iterator<String> keys=j.keys();while(keys.hasNext()){Object v=j.opt(keys.next());if(v instanceof JSONObject||v instanceof JSONArray){JSONObject found=recipeObject(v,depth+1);if(found!=null)return found;}}}
        else if(root instanceof JSONArray){JSONArray a=(JSONArray)root;for(int i=0;i<Math.min(100,a.length());i++){JSONObject found=recipeObject(a.opt(i),depth+1);if(found!=null)return found;}}
        return null;
    }
    private static String recipeText(String s){return WebEngine.compact(Jsoup.parse(s==null?"":s).text());}
    static Source parseRecipe(String html,String url){
        Document doc=Jsoup.parse(html,url);
        for(Element script:doc.select("script[type=application/ld+json]"))try{
            JSONObject r=recipeObject(new JSONTokener(script.data()).nextValue(),0);if(r==null)continue;String title=recipeText(r.optString("name",doc.title()));JSONArray ingredients=r.optJSONArray("recipeIngredient");if(title.isEmpty()||ingredients==null||ingredients.length()==0)continue;
            List<String> ing=new ArrayList<>();for(int i=0;i<Math.min(24,ingredients.length());i++){String item=recipeText(ingredients.optString(i));if(!item.isEmpty())ing.add(WebEngine.limit(item,150));}
            if(ing.isEmpty())continue;
            String yield=recipeText(r.optString("recipeYield"));String total=r.optString("totalTime",r.optString("cookTime",""));String time="";try{Duration d=Duration.parse(total);time=d.toMinutes()+" min";}catch(Exception ignored){}
            String info=(yield.isEmpty()?"":WebEngine.limit(yield,60))+(time.isEmpty()?"":(yield.isEmpty()?"":" • ")+time);
            // Ingredient facts and short source excerpt; instructions remain accessible in the original article.
            String text=title+(info.isEmpty()?"":" • "+info)+"\nSkładniki:\n- "+String.join("\n- ",ing)+"\nPełny sposób przygotowania: otwórz przepis w źródle.";
            return new Source(title,url,info.isEmpty()?"Przepis ze składem":info,"Przepis • dane strony",text,System.currentTimeMillis());
        }catch(Exception ignored){}
        Element container=doc.selectFirst("[itemtype$=/Recipe]");
        if(container!=null){
            List<String> ing=new ArrayList<>();
            for(Element e:container.select("[itemprop=recipeIngredient], [itemprop=ingredients], .field-name-field-skladniki li, .field-name-field-skladniki .wyroznione")){
                String value=recipeText(e.text());if(!value.isEmpty()&&!ing.contains(value)&&ing.size()<24)ing.add(WebEngine.limit(value,150));
            }
            Element titleTag=doc.selectFirst("h1");String name=titleTag==null?doc.title():titleTag.text();
            if(!ing.isEmpty()&&!name.isEmpty()){
                Element portion=container.selectFirst("[itemprop=recipeYield], .field-name-field-ilosc-porcji");String info=portion==null?"":WebEngine.limit(portion.text(),70);
                String text=name+(info.isEmpty()?"":" • "+info)+"\nSkładniki:\n- "+String.join("\n- ",ing)+"\nPełny sposób przygotowania: otwórz przepis w źródle.";
                return new Source(name,url,info.isEmpty()?"Przepis ze składem":info,"Przepis • dane strony",text,System.currentTimeMillis());
            }
        }
        return null;
    }
    private static AssistantInfo.Reply recipes(String subject)throws Exception{
        if(subject.isEmpty())return new AssistantInfo.Reply("Podaj danie, np. przepis na naleśniki lub na zupę pomidorową.");
        String query="przepis "+subject+" składniki sposób przygotowania";List<Source> found=web(query);
        if(found.isEmpty())return freshSearch("Przepisy: "+subject,query);
        List<Source> items=new ArrayList<>();ExecutorService pool=Executors.newFixedThreadPool(3);
        try{
            List<Callable<Source>> jobs=new ArrayList<>();for(Source s:found.subList(0,Math.min(5,found.size())))jobs.add(()->{try{WebEngine.Response r=WebEngine.download(s.url,"ChatekAI/2.6 (user requested recipe)");return parseRecipe(r.text,r.url);}catch(Exception e){return null;}});
            for(Future<Source> f:pool.invokeAll(jobs,12,TimeUnit.SECONDS))try{Source s=f.get();if(s!=null)items.add(s);}catch(Exception ignored){}
        }finally{pool.shutdownNow();}
        if(items.isEmpty())return list("Przepisy: "+subject+" — otwórz wybrany przepis",found,6);
        Source top=items.get(0);List<Source> combined=new ArrayList<>(items);for(Source s:found)if(combined.stream().noneMatch(x->x.url.equals(s.url))&&combined.size()<6)combined.add(s);
        return new AssistantInfo.Reply(top.content+"\n\nInne przepisy są w źródłach.",top.content,combined);
    }

    static final class League {final String key,label,path;League(String k,String l,String p){key=k;label=l;path=p;}}
    static List<League> leagues(String query){
        String n=HistoryIndex.normalize(query);List<League> a=new ArrayList<>();
        if(n.matches(".*(?:nba|koszykowk).*")){a.add(new League("nba","NBA","basketball/nba"));return a;}
        if(n.matches(".*(?:ekstraklas|legia|legii|lech|lecha|widzew|widzewa|rakow|rakowa|jagiellon|pogoni|slask|gornik).*"))a.add(new League("pol.1","Ekstraklasa","soccer/pol.1"));
        if(n.matches(".*(?:premier league|angielsk|liverpool|arsenal|chelsea|manchester|tottenham|newcastle).*"))a.add(new League("eng.1","Premier League","soccer/eng.1"));
        if(n.matches(".*(?:la liga|hiszpansk|barcelona|barcelony|real madryt|atletico).*"))a.add(new League("esp.1","La Liga","soccer/esp.1"));
        if(n.matches(".*(?:liga mistrzow|ligi mistrzow|champions league|ucl).*"))a.add(new League("uefa.champions","Liga Mistrzów","soccer/uefa.champions"));
        if(n.matches(".*(?:bundeslig|bayern|borussia).*"))a.add(new League("ger.1","Bundesliga","soccer/ger.1"));
        if(n.matches(".*(?:serie a|juventus|inter mediolan|ac milan|napoli).*"))a.add(new League("ita.1","Serie A","soccer/ita.1"));
        if(n.matches(".*(?:reprezentacj|polska gra|mecz polski|polska mecz).*"))a.add(new League("fifa.worldq.uefa","Eliminacje UEFA","soccer/fifa.worldq.uefa"));
        if(a.isEmpty()){a.add(new League("pol.1","Ekstraklasa","soccer/pol.1"));a.add(new League("eng.1","Premier League","soccer/eng.1"));a.add(new League("uefa.champions","Liga Mistrzów","soccer/uefa.champions"));}
        return a;
    }
    static String teamFilter(String q){
        String n=HistoryIndex.normalize(q);for(String[] pair:new String[][]{{"legii|legia","legia"},{"lecha|lech poznan","lech"},{"widzewa|widzew","widzew"},{"rakowa|rakow","rakow"},{"jagiellonia|jagiellonii","jagiellonia"},{"barcelony|barcelona","barcelona"},{"real madryt","real madrid"},{"liverpool","liverpool"},{"arsenal","arsenal"},{"chelsea","chelsea"},{"manchester united","manchester united"},{"manchester city","manchester city"},{"bayern","bayern"},{"borussia","borussia"},{"juventus","juventus"},{"napoli","napoli"},{"reprezentacja polski|mecz polski|polska gra","poland"}})if(n.matches(".*(?<![a-z])(?:"+pair[0]+")(?![a-z]).*"))return pair[1];
        return "";
    }
    static List<Source> sportsReply(JSONObject j,String league,String filter,ZoneId zone){
        JSONArray a=j.optJSONArray("events");List<Source> out=new ArrayList<>();if(a==null)return out;
        DateTimeFormatter fmt=DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(zone);
        for(int i=0;i<Math.min(a.length(),100);i++)try{
            JSONObject e=a.getJSONObject(i);JSONArray comps=e.optJSONArray("competitions");if(comps==null||comps.length()==0)continue;JSONObject comp=comps.getJSONObject(0);JSONArray competitors=comp.optJSONArray("competitors");if(competitors==null||competitors.length()<2)continue;
            JSONObject home=null,away=null;for(int k=0;k<competitors.length();k++){JSONObject x=competitors.getJSONObject(k);if(x.optString("homeAway").equals("home"))home=x;else if(x.optString("homeAway").equals("away"))away=x;}
            if(home==null||away==null)continue;String h=home.getJSONObject("team").optString("displayName"),v=away.getJSONObject("team").optString("displayName");
            if(h.isEmpty()||v.isEmpty()||!filter.isEmpty()&&!HistoryIndex.normalize(h+" "+v).contains(filter))continue;
            Instant when=OffsetDateTime.parse(e.getString("date")).toInstant();String date=fmt.format(when);
            JSONObject status=comp.optJSONObject("status"),type=status==null?null:status.optJSONObject("type");String state=type==null?"":type.optString("state"),description=type==null?"":type.optString("name");String result="";
            if((state.equals("in")||state.equals("post"))&&!home.optString("score").isEmpty()&&!away.optString("score").isEmpty())result=" • "+home.optString("score")+":"+away.optString("score")+(state.equals("in")?" (w trakcie)":" (zakończony)");
            else if(description.contains("POSTPONED"))result=" • przełożony";else if(description.contains("CANCELED")||description.contains("CANCELLED"))result=" • odwołany";
            JSONArray links=e.optJSONArray("links");String url="";if(links!=null)for(int k=0;k<links.length();k++){String u=links.getJSONObject(k).optString("href");if(u.startsWith("https://www.espn.com/")){url=u;break;}}
            if(url.isEmpty())url="https://www.espn.com/soccer/scoreboard";String title=h+" – "+v;String detail=league+" • "+date+result;
            out.add(new Source(title,url,detail,"ESPN",detail,when.toEpochMilli()));
        }catch(Exception ignored){}
        return out;
    }
    private static AssistantInfo.Reply sports(String q)throws Exception{
        String n=HistoryIndex.normalize(q),filter=teamFilter(q);
        if(filter.isEmpty()&&n.matches("^(kiedy gra|z kim gra|wynik meczu) .+")&&!n.matches(".*(?:liga mistrzow|ekstraklasa|premier league|bundesliga|la liga|serie a|nba).*"))return freshSearch("Mecze i wyniki",q+" terminarz wynik");
        LocalDate date=LocalDate.now();if(n.contains("jutro"))date=date.plusDays(1);if(n.contains("wczoraj"))date=date.minusDays(1);
        Matcher d=Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(q);if(d.find())try{date=LocalDate.parse(d.group(1));}catch(Exception ignored){}
        boolean range=n.matches(".*(?:najblizsz|kiedy gra|terminarz|z kim gra|weekend|nadchodz).*")&&!n.contains("dzis")&&!n.contains("jutro")&&!n.contains("wczoraj");
        String dates=date.format(DateTimeFormatter.BASIC_ISO_DATE)+(range?"-"+date.plusDays(7).format(DateTimeFormatter.BASIC_ISO_DATE):"");
        List<League> leagues=leagues(q);List<Source> out=new ArrayList<>();ExecutorService pool=Executors.newFixedThreadPool(Math.min(4,leagues.size()));
        try{List<Callable<List<Source>>> jobs=new ArrayList<>();for(League l:leagues)jobs.add(()->{try{String url="https://site.api.espn.com/apis/site/v2/sports/"+l.path+"/scoreboard?dates="+dates+"&limit=80";return sportsReply(new JSONObject(WebEngine.download(url,"ChatekAI/2.6").text),l.label,filter,ZoneId.systemDefault());}catch(Exception e){return Collections.emptyList();}});
            for(Future<List<Source>> f:pool.invokeAll(jobs,13,TimeUnit.SECONDS))try{out.addAll(f.get());}catch(Exception ignored){}
        }finally{pool.shutdownNow();}
        out.sort(Comparator.comparingLong(s->s.time));
        if(out.isEmpty())return freshSearch("Mecze i wyniki • "+date,q+" terminarz wynik "+date);
        return list("Mecze • "+date+(range?" do "+date.plusDays(7):"")+" • "+String.join(", ",leagues.stream().map(l->l.label).toArray(String[]::new)),out,10);
    }

    static List<Source> steamReply(JSONObject j){return steamReply(j,"new_releases");}
    static List<Source> steamReply(JSONObject j,String section){
        JSONObject releases=j.optJSONObject(section);JSONArray a=releases==null?null:releases.optJSONArray("items");List<Source> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<Math.min(a.length(),20);i++){JSONObject g=a.optJSONObject(i);if(g==null||g.optInt("type",-1)!=0)continue;long id=g.optLong("id");String name=g.optString("name");if(id<=0||name.isEmpty())continue;String currency=g.optString("currency","PLN");long p=g.optLong("final_price",-1);String price=p<0?"":p==0?"darmowa":String.format(new Locale("pl","PL"),"%.2f",p/100.0)+" "+currency;
            out.add(new Source(name,"https://store.steampowered.com/app/"+id+"/",price,"Steam • nowe wydania"));}
        return out;
    }
    static List<Source> movieReply(JSONObject j){
        JSONObject feed=j.optJSONObject("feed");JSONArray a=feed==null?null:feed.optJSONArray("entry");List<Source> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<a.length();i++)try{
            JSONObject e=a.getJSONObject(i);String title=e.getJSONObject("im:name").optString("label"),director=e.optJSONObject("im:artist")==null?"":e.getJSONObject("im:artist").optString("label");
            String date=e.getJSONObject("im:releaseDate").optString("label");LocalDate release=LocalDate.parse(date.substring(0,10));String url="";
            JSONArray links=e.optJSONArray("link");if(links!=null)for(int k=0;k<links.length();k++){JSONObject attr=links.getJSONObject(k).optJSONObject("attributes");if(attr!=null&&attr.optString("rel").equals("alternate")){url=attr.optString("href");break;}}
            if(title.isEmpty()||!url.startsWith("https://"))continue;
            out.add(new Source(title,url,"Data wydania: "+release+(director.isEmpty()?"":" • reż. "+director),"Apple • popularne filmy","",release.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()));
        }catch(Exception ignored){}
        out.sort(Comparator.comparingLong((Source x)->x.time).reversed());return out;
    }
    static List<Source> appleChart(JSONObject j){
        JSONObject f=j.optJSONObject("feed");JSONArray a=f==null?null:f.optJSONArray("results");List<Source> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<a.length();i++)try{JSONObject e=a.getJSONObject(i);String name=e.optString("name"),artist=e.optString("artistName"),url=e.optString("url");LocalDate date=LocalDate.parse(e.getString("releaseDate"));
            if(name.isEmpty()||artist.isEmpty()||!url.startsWith("https://"))continue;
            out.add(new Source(artist+" – "+name,url,"Data wydania: "+date,"Apple Music • ranking PL","",date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()));
        }catch(Exception ignored){}
        out.sort(Comparator.comparingLong((Source x)->x.time).reversed());return out;
    }
    static List<Source> musicReply(JSONObject j,String artist){
        JSONArray a=j.optJSONArray("results");List<Source> out=new ArrayList<>();if(a==null)return out;
        for(int i=0;i<a.length();i++)try{JSONObject r=a.getJSONObject(i);String performer=r.optString("artistName"),title=r.optString("collectionName",r.optString("trackName")),url=r.optString("collectionViewUrl",r.optString("trackViewUrl")),released=r.optString("releaseDate");
            if(!url.startsWith("https://")||title.isEmpty()||!HistoryIndex.normalize(performer).contains(HistoryIndex.normalize(artist)))continue;
            Instant date=Instant.parse(released);out.add(new Source(performer+" – "+title,url,date.atZone(ZoneOffset.UTC).toLocalDate()+" • "+r.optString("primaryGenreName"),"Apple Music / iTunes","",date.toEpochMilli()));
        }catch(Exception ignored){}
        out.sort(Comparator.comparingLong((Source s)->s.time).reversed());return out;
    }
    static List<Source> seriesReply(JSONArray a,String country){
        List<Source> out=new ArrayList<>();for(int i=0;i<a.length();i++)try{JSONObject e=a.getJSONObject(i),embedded=e.optJSONObject("_embedded"),show=embedded==null?e.optJSONObject("show"):embedded.optJSONObject("show");if(show==null)continue;
            String title=show.optString("name"),url=show.optString("url");if(title.isEmpty()||!url.startsWith("https://"))continue;
            int season=e.optInt("season",0),number=e.optInt("number",0);String name=e.optString("name"),aired=e.optString("airdate");JSONObject network=show.optJSONObject("webChannel");if(network==null)network=show.optJSONObject("network");
            String desc=(season==1&&number==1?"premiera serialu":("sezon "+season+", odcinek "+number))+" • "+aired+(network!=null?" • "+network.optString("name"):"")+" • "+country;
            out.add(new Source(title+(name.isEmpty()?"":" — "+name),url,desc,"TVmaze"));
        }catch(Exception ignored){}
        return out;
    }
    private static AssistantInfo.Reply country(Request req)throws Exception{
        WikiKnowledge.Request r=WikiKnowledge.request("informacje o "+req.subject,"");if(r==null)return freshSearch("Informacje o "+req.subject,req.subject+" kraj kultura tradycje");
        String title=WikiKnowledge.resolve(r);if(title==null)return freshSearch("Informacje o "+req.subject,req.subject+" kultura tradycje");
        JSONObject p=WikiKnowledge.parsePage(title,null);if(p==null)return freshSearch("Informacje o "+req.subject,req.subject+" kultura tradycje");
        WikiKnowledge.Article a=WikiKnowledge.parse(p);AssistantInfo.Reply basic=WikiKnowledge.answer(r,a);Document doc=Jsoup.parse(p.optString("text"),a.url);SpeechText.removeReferences(doc);doc.select("table,figure,.thumb,.hatnote,.navbox,.metadata,.ambox,.toc").remove();
        StringBuilder culture=new StringBuilder();boolean include=false;String anchor="";
        for(Element e:doc.select("h2,h3,h4,p")){
            if(e.tagName().equals("h2")){String h=HistoryIndex.normalize(e.text());include=h.matches(".*(?:kultur|tradycj|zwyczaj|obyczaj|kuchni|religia|sztuka|literatur|muzyk).*");if(include&&anchor.isEmpty())anchor=e.id();}
            else if(e.tagName().matches("h[34]")&&HistoryIndex.normalize(e.text()).matches(".*(?:kultur|tradycj|zwyczaj|obyczaj|kuchni).*"))include=true;
            else if(e.tagName().equals("p")&&include&&culture.length()<9000){String t=SpeechText.display(e.text());if(t.length()>=40)WikiKnowledge.append(culture,t);}
        }
        List<Source> sources=new ArrayList<>();if(basic!=null)sources.addAll(basic.sources);
        if(culture.length()>0){String excerpt=WikiKnowledge.excerpt(culture.toString(),3,900);sources.add(new Source(title+" — kultura",a.url+(anchor.isEmpty()?"":"#"+WebEngine.enc(anchor)),excerpt,"Wikipedia • kultura",culture.toString(),System.currentTimeMillis()));
            if(req.type==Type.CULTURE)return new AssistantInfo.Reply(title+" — kultura i zwyczaje\n"+excerpt,SpeechText.spoken(excerpt),sources);
            String text=(basic==null?title:basic.text)+"\n\nKultura: "+WikiKnowledge.excerpt(culture.toString(),2,450);return new AssistantInfo.Reply(text,SpeechText.spoken(text),sources);}
        if(req.type==Type.COUNTRY&&basic!=null)return basic;
        return freshSearch("Kultura i zwyczaje: "+title,title+" kultura tradycje zwyczaje kuchnia");
    }
    static AssistantInfo.Reply answer(Context c,SharedPreferences prefs,Request r,boolean online,boolean gpsReady)throws Exception{
        if(!online)return new AssistantInfo.Reply("Włącz internet, aby pobrać aktualne wyniki. Możesz wyszukać zapisane informacje w historii rozmów.");
        String month=LocalDate.now().format(DateTimeFormatter.ofPattern("LLLL yyyy",new Locale("pl","PL")));
        switch(r.type){
            case RECIPE:return recipes(r.subject);
            case SPORT:if(!r.near)return sports(r.subject); // nearby matches use the location-aware events path
            case EVENTS:{
                String city=AssistantInfo.city(r.subject,prefs.getString("city","Łódź"));
                if(r.near){try{
                    DeviceLocation.Fix f=DeviceLocation.get(c,gpsReady);
                    String loc=MapsTools.reverseCity(f);
                    if(loc==null)return MapsTools.linkReply("Nie rozpoznano miejscowości z GPS. Otwórz wyszukiwanie wydarzeń na mapie.",MapsTools.mapsSearch("wydarzenia koncerty",f.coords()));city=loc;
                }catch(Exception e){return new AssistantInfo.Reply(e.getMessage()==null?"Nie udało się pobrać GPS.":e.getMessage());}}
                String key=prefs.getString("tmKey","");if(!key.isEmpty())try{return AssistantInfo.events(city,key);}catch(Exception ignored){}
                String term=r.type==Type.SPORT?"mecze piłkarskie sport":"wydarzenia koncerty";
                String n=HistoryIndex.normalize(r.subject);String date=n.contains("jutro")?LocalDate.now().plusDays(1).toString():n.contains("dzis")?LocalDate.now().toString():n.contains("weekend")?"weekend "+month:month;
                return freshSearch("Wydarzenia w "+city,term+" "+city+" "+date);
            }
            case FILM:{
                String n=HistoryIndex.normalize(r.subject);
                if(n.matches(".*(?:najnowsz|nowe|premier|popularne).*")||n.equals("filmy")||n.equals("kino"))try{
                    List<Source> movies=movieReply(new JSONObject(WebEngine.download("https://itunes.apple.com/pl/rss/topmovies/limit=25/json","ChatekAI/2.6").text));
                    if(!movies.isEmpty()){AssistantInfo.Reply picks=list("Najnowsze daty wydania w aktualnej liście popularnych filmów Apple (PL)",movies,7);List<Source> src=new ArrayList<>(picks.sources);List<Source> press=news("premiery kinowe filmy VOD Polska "+month);for(Source s:press.subList(0,Math.min(3,press.size())))src.add(s);
                        return new AssistantInfo.Reply(picks.text+"\n\nSprawdź też bieżące zapowiedzi kinowe w źródłach.",picks.spoken,src);}
                }catch(Exception ignored){}
                return freshSearch("Filmy i premiery","filmy kino VOD Polska "+month+" "+r.subject);
            }
            case SERIES:{
                if(HistoryIndex.normalize(r.subject).matches(".*(?:najnowsz|nowe|premier).*")||HistoryIndex.normalize(r.subject).equals("seriale")){
                    try{JSONArray a=new JSONArray(WebEngine.download("https://api.tvmaze.com/schedule/web?country=PL&date="+LocalDate.now(),"ChatekAI/2.6").text);List<Source> hits=seriesReply(a,"Polska");if(!hits.isEmpty())return list("Dzisiejsze odcinki i premiery streamingowe wg TVmaze",hits,8);}catch(Exception ignored){}
                }
                try{
                    List<Source> hits=seriesReply(new JSONArray(WebEngine.download("https://api.tvmaze.com/schedule/web?country=US&date="+LocalDate.now(),"ChatekAI/2.6").text),"USA — dostępność w Polsce niepotwierdzona");
                    if(!hits.isEmpty()&&(HistoryIndex.normalize(r.subject).matches(".*(?:najnowsz|nowe|premier).*")||HistoryIndex.normalize(r.subject).equals("seriale"))){AssistantInfo.Reply picks=list("Dzisiejsze odcinki i premiery streamingowe wg TVmaze (USA; dostępność PL może się różnić)",hits,8);List<Source> src=new ArrayList<>(picks.sources);List<Source> press=news("seriale premiery Netflix HBO Prime Disney Polska "+month);src.addAll(press.subList(0,Math.min(3,press.size())));return new AssistantInfo.Reply(picks.text,picks.spoken,src);}
                }catch(Exception ignored){}
                return freshSearch("Seriale i premiery streamingowe","seriale premiery nowe odcinki Netflix HBO Prime Disney Polska "+month+" "+r.subject);
            }
            case MUSIC:{
                String artist=r.subject.replaceFirst("(?iu)^(?:(?:najnowsza|najnowsze|nowa|nowe|premiery|premiera|popularna|popularne)\\s+)?(?:muzyki|muzyka|albumy|album|piosenki|utwory|utwor|single|singiel|muzyczne)\\s*","").trim().replaceFirst("(?iu)^(?:artysty|zespołu|zespolu|od)\\s+","");
                if(!artist.isEmpty()&&!HistoryIndex.normalize(artist).matches("^(?:dzis|dzisiaj|w polsce|w tym tygodniu|202[0-9])$"))try{JSONObject j=new JSONObject(WebEngine.download("https://itunes.apple.com/search?term="+WebEngine.enc(artist)+"&entity=album&country=pl&limit=80","ChatekAI/2.6").text);List<Source> hits=musicReply(j,artist);if(!hits.isEmpty())return list("Wydania "+artist+" (najnowsze daty z katalogu)",hits,8);}catch(Exception ignored){}
                try{List<Source> charts=appleChart(new JSONObject(WebEngine.download("https://rss.applemarketingtools.com/api/v2/pl/music/most-played/25/songs.json","ChatekAI/2.6").text));
                    if(!charts.isEmpty()){AssistantInfo.Reply picks=list("Najświeższe daty wydania z aktualnego rankingu Apple Music PL (nie pełny katalog premier)",charts,7);List<Source> src=new ArrayList<>(picks.sources);List<Source> press=news("premiery muzyczne albumy single "+month);src.addAll(press.subList(0,Math.min(3,press.size())));return new AssistantInfo.Reply(picks.text+"\n\nBieżące premiery i zapowiedzi także w źródłach.",picks.spoken,src);}
                }catch(Exception ignored){}
                return freshSearch("Nowa muzyka i premiery albumów","premiery muzyczne albumy single "+month+" "+r.subject);
            }
            case GAME:{
                if(HistoryIndex.normalize(r.subject).matches(".*(?:nadchodzac|premier|najnowsz|nowe|steam).*")||HistoryIndex.normalize(r.subject).equals("gry"))try{boolean upcoming=HistoryIndex.normalize(r.subject).contains("nadchodzac");List<Source> hits=steamReply(new JSONObject(WebEngine.download("https://store.steampowered.com/api/featuredcategories?cc=pl&l=polish","ChatekAI/2.6").text),upcoming?"coming_soon":"new_releases");if(!hits.isEmpty())return list((upcoming?"Nadchodzące gry na Steam":"Nowe wydania gier na Steam")+" • ceny w katalogu",hits,10);}catch(Exception ignored){}
                return freshSearch("Gry i premiery","premiery gier PC konsole "+month+" "+r.subject);
            }
            case COUNTRY:case CULTURE:return country(r);
        }
        return new AssistantInfo.Reply("Nie znalazłem danych.");
    }
}
