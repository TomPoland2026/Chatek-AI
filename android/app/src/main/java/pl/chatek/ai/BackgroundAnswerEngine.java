package pl.chatek.ai;

import android.content.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDate;

/** Headless assistant: no Activity or window access. Reuses existing local and web modules. */
final class BackgroundAnswerEngine {
    static final class Answer {
        final String text,spoken,query;final List<Source> sources;
        Answer(String t,String spoken,String q,List<Source> s){text=t;this.spoken=spoken;query=q;sources=new ArrayList<>(s);}
    }
    private final Store store;private final SharedPreferences preferences;private final Context context;private final boolean gpsReady;
    private List<Source> news=new ArrayList<>();private int newsOffset;private String newsQuery="";
    BackgroundAnswerEngine(Store store,SharedPreferences preferences){this(store,preferences,null,false);}
    BackgroundAnswerEngine(Store store,SharedPreferences preferences,Context context,boolean gpsReady){this.store=store;this.preferences=preferences;this.context=context;this.gpsReady=gpsReady;}
    static boolean stopCommand(String text){
        return HistoryIndex.normalize(text).matches("^(?:stop|zatrzymaj|wylacz(?: asystenta| mikrofon| nasluch| tryb tla)?|zakoncz(?: rozmowe| nasluch)?|przestan|ucisz|zatrzymaj nasluch|zatrzymaj asystenta|wylacz sie)$");
    }
    static boolean requiresUi(String text){
        String n=HistoryIndex.normalize(text);
        return HistoryIndex.command(text)!=null||n.matches("^(ustawienia|imie asystenta|czulosc mikrofonu|diagnostyka|test mikrofonu|sprawdz mikrofon|kalkulator|przelicznik|przelicznik miar|radio|wlacz radio|pusc radio|kamera i gesty|nowa rozmowa|zapisane strony)$");
    }
    private Answer from(AssistantInfo.Reply r,String q){return new Answer(r.text,r.spoken,q,r.sources);}
    private Answer from(QuestionAnswer.Result r,String q,List<Source> sources){return new Answer(r.text,r.spoken,q,sources);}
    private Answer say(String text,String q){return new Answer(text,SpeechText.spoken(text),q,Collections.emptyList());}
    private Answer say(String text,String q,List<Source> sources){return new Answer(text,SpeechText.spoken(text),q,sources);}
    Answer reply(String raw,boolean online)throws Exception{
        String q=WebEngine.limit(raw.trim(),1500),n=HistoryIndex.normalize(q);
        if(stopCommand(q))return say("Wyłączam asystenta w tle.",q);
        if(requiresUi(q))return say("Otwórz aplikację, aby skorzystać z tej funkcji.",q);
        if(n.matches("^(dalej|nastepne|wiecej wiadomosci)$")){
            if(news.isEmpty())return say("Najpierw poproś o wiadomości.",q);
            newsOffset+=5;return from(AssistantInfo.headlines(news,newsOffset),newsQuery);
        }
        FollowUpCommand.Request more=FollowUpCommand.parse(q);
        if(more!=null)return expand(more,online);
        if(context!=null){
            String schedule=ScheduleManager.command(context,q);if(schedule!=null)return say(schedule,q);
            MapsTools.Request map=MapsTools.parse(q);if(map!=null)return from(MapsTools.answer(context,map,online,gpsReady),q);
            DiscoveryTools.Request category=DiscoveryTools.parse(q);if(category!=null)return from(DiscoveryTools.answer(context,preferences,category,online,gpsReady),q);
        }
        String local=PersonalAssistant.local(q,preferences);
        if(local!=null)return say(local,q);
        String pinned=preferences.getString("pinnedSite","");
        if(pinned.isEmpty()&&!EnglishWiki.explicit(q)){AssistantInfo.Reply record=RecordFacts.answer(q);if(record!=null)return from(record,q);}
        DailyEntertainment.HoroscopeRequest horoscope=DailyEntertainment.horoscopeRequest(q);
        if(horoscope!=null)return from(DailyEntertainment.horoscope(horoscope,LocalDate.now()),q);
        int coin=DailyEntertainment.coinCount(q);if(coin>0)return say(DailyEntertainment.toss(coin),q);
        if(DailyEntertainment.dailyFact(q))return from(DailyFact.daily(LocalDate.now(),online,preferences,DailyFact::web),q);
        if(n.matches("^(ktora godzina|jaki dzis dzien|jaka jest data|jaka data|dzisiejsza data|ktora jest godzina)$"))return say(new java.text.SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm",new Locale("pl","PL")).format(new Date()),q);
        String travel=TravelGuide.destination(q,preferences.getString("city","Łódź"));
        if(travel!=null&&pinned.isEmpty())return from(TravelGuide.isLocal(travel)?TravelGuide.list(TravelGuide.lodz()):TravelGuide.guide(travel,online),q);
        if(AssistantInfo.isWeather(q)||AssistantInfo.isEvents(q)||AssistantInfo.isNews(q)){
            if(!online)return offline(q);
            String city=AssistantInfo.city(q,preferences.getString("city","Łódź"));
            if(AssistantInfo.isWeather(q))return from(AssistantInfo.weather(city,q),q);
            if(AssistantInfo.isEvents(q))return from(AssistantInfo.events(city,preferences.getString("tmKey","")),q);
            news=AssistantInfo.news(q,preferences.getString("newsProvider","Google News"));newsQuery=q;newsOffset=0;return from(AssistantInfo.headlines(news,0),q);
        }
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?iu)^(?:przeczytaj\\s+)?(?:źródło|zrodlo|strona|wynik)\\s*(\\d+)(?:\\s+(.*))?$").matcher(q);
        if(m.matches()){
            List<Source> srcs=store.lastSources();
            try{int i=Integer.parseInt(m.group(1))-1;if(i<0||i>=srcs.size())return say("Nie ma takiego źródła.",q);
                Source s=srcs.get(i);if(!online||EnglishWiki.isTranslated(s))return say(s.title+"\n"+(s.content.isEmpty()?s.snippet:s.content),q,Collections.singletonList(s));
                return site(s.url,m.group(2)==null?store.lastQuery():m.group(2),online);
            }catch(NumberFormatException e){return say("Nie ma takiego źródła.",q);}
        }
        String url=WebEngine.findUrl(q);
        if(url!=null){
            String filter=WebEngine.URL.matcher(q).replaceAll("").replaceFirst("(?iu)^(przeczytaj|otwórz|sprawdź|podsumuj|znajdź na stronie)\\s*","").trim();
            if(q.equals(url)||("https://"+q).equals(url))filter="";
            return site(url,filter,online);
        }
        if(!pinned.isEmpty()&&!n.matches(".*\\b(w internecie|w sieci|online)\\b.*"))return site(pinned,WebEngine.cleanQuery(q),online);
        return online?search(q):offline(q);
    }
    private Answer offline(String q){
        Store.Message previous=store.lastAnswerWithSources();WikiKnowledge.Request req=WikiKnowledge.request(q,previous==null?"":WikiKnowledge.context(previous.sources));
        List<Source> cached=store.cachedForQuery(q);AssistantInfo.Reply saved=WikiKnowledge.cached(req,cached);
        if(saved!=null)return new Answer("Zapisane dane (mogą być nieaktualne):\n"+saved.text,saved.spoken,q,saved.sources);
        List<Source> hits=WebEngine.rankSaved(cached,q);if(hits.isEmpty())return say("Nie znalazłem pasujących informacji w historii. Włącz internet i spróbuj ponownie.",q);
        if(req!=null&&WikiKnowledge.exactFact(req.kind)){QuestionAnswer.Result r=WikiKnowledge.exactFallback(req,hits,q);return new Answer("Zapisane dane (mogą być nieaktualne):\n"+r.text,r.spoken,q,hits);}
        return from(QuestionAnswer.answer(hits,q,false,true),q,hits);
    }
    private Answer expand(FollowUpCommand.Request command,boolean online)throws Exception{
        Store.Message last=store.lastAnswer();if(last==null)return say("Najpierw zadaj pytanie, które chcesz rozwinąć.","więcej");
        String q=last.query;
        if(!news.isEmpty()&&q.equals(newsQuery)&&command.position<0&&command.topic.isEmpty()){
            newsOffset+=5;return from(AssistantInfo.headlines(news,newsOffset),newsQuery);
        }
        if(last.sources.isEmpty()){
            if(!command.topic.isEmpty())return online?search(command.topic):offline(command.topic);
            return say("Nie mam dodatkowych źródeł do tej odpowiedzi. Zapytaj o konkretny szczegół.",q);
        }
        if(command.position>=0){
            if(command.position>=last.sources.size())return say("Nie ma takiej pozycji.",q,last.sources);
            Source src=last.sources.get(command.position);
            if(!online||EnglishWiki.isTranslated(src)||TravelGuide.guideSources(last.sources))return say(src.title+"\n"+(src.content.isEmpty()?src.snippet:src.content),q,Collections.singletonList(src));
            return site(src.url,q,online);
        }
        List<String> prior=store.priorAnswers(last);
        AssistantInfo.Reply r=FollowUpEngine.more(last.sources,q,command.topic,prior,!online);if(r!=null)return from(r,q);
        if(!online)return say("Nie mam kolejnych informacji w zapisanych źródłach.",q,last.sources);
        String focus=command.topic.isEmpty()?q:command.topic;
        List<Source> found=new ArrayList<>(last.sources);
        List<Callable<Source>> jobs=new ArrayList<>();List<Integer> indices=new ArrayList<>();
        for(int i=0;i<found.size()&&jobs.size()<3;i++){
            Source src=found.get(i);
            if(src.content.length()>=7000||!src.url.startsWith("https://")||src.provider.startsWith("Prognoza")||src.provider.equals("Ticketmaster")||src.provider.equals("Google News")||src.provider.equals("Polsat News"))continue;
            if(!command.topic.isEmpty()&&QuestionAnswer.overlap(src.title+" "+src.snippet,QuestionAnswer.terms(focus))==0)continue;
            indices.add(i);jobs.add(()->{
                if(WebEngine.hostKey(src.url).equals("en.wikipedia.org")){
                    if(!preferences.getBoolean("englishWiki",true))return src;
                    String en=EnglishWiki.translate(focus,"pl","en");Source raw=WebEngine.read(src.url,en);
                    Source translated=EnglishWiki.localize(raw,en,true,EnglishWiki::translate);
                    if(translated==null)return src;return new Source(src.title,src.url,translated.snippet,translated.provider,src.content+"\n\n"+translated.content,translated.time);
                }
                Source full=WebEngine.read(src.url,focus);
                return full.content.length()>src.content.length()?new Source(src.title,full.url,full.snippet,"Treść strony • "+src.provider,full.content,full.time):src;
            });
        }
        if(!jobs.isEmpty()){
            ExecutorService pool=Executors.newFixedThreadPool(jobs.size());
            try{List<Future<Source>> results=pool.invokeAll(jobs,18,TimeUnit.SECONDS);for(int i=0;i<results.size();i++)try{Source s=results.get(i).get();if(s!=null)found.set(indices.get(i),s);}catch(Exception ignored){}}
            finally{pool.shutdownNow();}
        }
        r=FollowUpEngine.more(found,q,command.topic,prior,false);if(r!=null)return from(r,q);
        if(!command.topic.isEmpty())return search(command.topic);
        return say("Nie znalazłem kolejnych informacji. Możesz zapytać o konkretny szczegół.",q,found);
    }
    private Answer site(String url,String q,boolean online)throws Exception{
        if(!online){List<Source> cached=new ArrayList<>();String host=WebEngine.hostKey(url);for(Source s:store.allCached())if(WebEngine.hostKey(s.url).equals(host)&&cached.size()<12)cached.add(s);
            return cached.isEmpty()?say("Nie mam zapisanej treści tej strony.",q):from(QuestionAnswer.answer(cached,q,true,true),q,cached);}
        List<Source> pages=WebEngine.readSite(url,q);
        if(WebEngine.hostKey(url).equals("en.wikipedia.org")&&preferences.getBoolean("englishWiki",true)){
            String en=q.isEmpty()?"":EnglishWiki.translate(q,"pl","en");List<Source> localized=new ArrayList<>();
            for(Source raw:pages)try{Source tr=EnglishWiki.localize(raw,en,true,EnglishWiki::translate);if(tr!=null)localized.add(tr);}catch(Exception ignored){}
            if(localized.isEmpty())return say("Nie udało się przetłumaczyć angielskiego artykułu.",q);
            pages=localized;
        }
        return from(QuestionAnswer.answer(pages,q,true,false),q,pages);
    }
    private List<Source> await(Future<List<Source>> future,long end){
        if(future==null)return Collections.emptyList();
        try{return future.get(Math.max(100,end-System.nanoTime()/1000000),TimeUnit.MILLISECONDS);}
        catch(InterruptedException e){Thread.currentThread().interrupt();return Collections.emptyList();}
        catch(Exception e){future.cancel(true);return Collections.emptyList();}
    }
    private Answer search(String q)throws Exception{
        Store.Message prev=store.lastAnswerWithSources();String context=prev==null?"":WikiKnowledge.context(prev.sources);
        boolean explicit=EnglishWiki.explicit(q),english=explicit||preferences.getBoolean("englishWiki",true);
        String actual=explicit?EnglishWiki.clean(q):q;if(actual.trim().isEmpty())return say("Podaj hasło do wyszukania.",q);
        WikiKnowledge.Request request=WikiKnowledge.request(actual,context);
        boolean historical=HistoryResearch.historical(actual)&&!AssistantInfo.isNews(actual)&&!AssistantInfo.isWeather(actual);
        ExecutorService englishPool=english?Executors.newSingleThreadExecutor():null;
        long deadline=System.nanoTime()/1000000+28000;
        Future<List<Source>> en=englishPool==null?null:englishPool.submit(()->EnglishWiki.search(actual,HistoryResearch.broad(actual)||(request!=null&&WikiKnowledge.exactFact(request.kind))));
        try{
            if(explicit){
                List<Source> hits=await(en,deadline);if(!EnglishWiki.hasTranslated(hits))return say("Nie udało się przetłumaczyć angielskiego artykułu.",q,hits);
                return from(WikiKnowledge.exactFallback(request,hits,actual),q,hits);
            }
            String[] pair=RecordFacts.split(actual);
            if(pair!=null&&RecordFacts.answer(actual)==null){
                ExecutorService pool=Executors.newFixedThreadPool(2);List<Source> big=new ArrayList<>(),small=new ArrayList<>();
                try{List<Future<List<Source>>> f=pool.invokeAll(Arrays.asList(()->WebEngine.enrichWide(WebEngine.searchWide(pair[0],String.join(" ",QuestionAnswer.terms(pair[0]))),pair[0],3),()->WebEngine.enrichWide(WebEngine.searchWide(pair[1],String.join(" ",QuestionAnswer.terms(pair[1]))),pair[1],3)),32,TimeUnit.SECONDS);
                    try{big.addAll(f.get(0).get());}catch(Exception ignored){}try{small.addAll(f.get(1).get());}catch(Exception ignored){}
                }finally{pool.shutdownNow();}
                List<Source> translated=await(en,deadline);big.addAll(translated);small.addAll(translated);String text="Największe: "+RecordFacts.evidence(big,pair[0],true)+"\n\nNajmniejsze: "+RecordFacts.evidence(small,pair[1],false);
                List<Source> combined=new ArrayList<>(big);for(Source s:small)if(combined.stream().noneMatch(x->x.url.equals(s.url)))combined.add(s);return say(text,q,combined);
            }
            if(request!=null&&!historical)try{
                AssistantInfo.Reply direct=WikiKnowledge.search(request);
                if(direct!=null){List<Source> combined=new ArrayList<>(direct.sources);combined.addAll(await(en,deadline));return new Answer(direct.text,direct.spoken,q,combined);}
            }catch(Exception ignored){}
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            String query=historical?HistoryResearch.primary(actual):request==null?WebEngine.cleanQuery(actual):(WikiKnowledge.exactFact(request.kind)?WikiKnowledge.label(request.kind)+" "+request.subject:request.subject);
            String alternate=historical?HistoryResearch.alternate(actual):String.join(" ",QuestionAnswer.terms(actual));
            List<Source> first=new ArrayList<>(WebEngine.searchWide(query,alternate));
            if(preferences.getBoolean("workerEnabled",false))try{first.addAll(WorkerSearch.search(preferences.getString("worker",""),preferences.getString("workerToken",""),query));}catch(Exception ignored){}
            first=WebEngine.rankWide(first,query,alternate,18);List<Source> translated=await(en,deadline);
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(historical&&(!first.isEmpty()||!translated.isEmpty())){first.addAll(translated);return from(HistoryResearch.answer(actual,first),q);}
            if(first.isEmpty()&&translated.isEmpty()&&request!=null)try{AssistantInfo.Reply direct=WikiKnowledge.search(request);if(direct!=null)return from(direct,q);}catch(Exception ignored){}
            List<Source> found=WebEngine.enrichWide(first,query,5);found.addAll(translated);
            if(found.isEmpty())return say("Nie udało się pobrać wyników. Spróbuj ponownie.",q);
            return from(WikiKnowledge.exactFallback(request,found,actual),q,found);
        }finally{if(en!=null)en.cancel(true);if(englishPool!=null)englishPool.shutdownNow();}
    }
}
