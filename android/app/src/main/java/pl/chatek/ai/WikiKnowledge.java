package pl.chatek.ai;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.util.*;
import java.util.regex.*;

final class WikiKnowledge {
    static final String AGENT="ChatekAI/1.5 (personal Android research assistant)";
    static final String API="https://pl.wikipedia.org/w/api.php?";
    enum Kind {HISTORY,POPULATION,AREA,CAPITAL,DENSITY,CURRENCY,LANGUAGE,PROFILE,DEFINITION}
    static class Request {final Kind kind;final String subject;Request(Kind k,String s){kind=k;subject=s;}}
    static final Map<String,String> ALIASES=new LinkedHashMap<>();
    static void alias(String title,String forms){ALIASES.put(QuestionAnswer.normalize(title),title);for(String s:forms.split("\\|"))if(!s.isEmpty())ALIASES.put(QuestionAnswer.normalize(s),title);}
    static{
        alias("Polska","Polski|Polsce|Polskę|Rzeczpospolita Polska");alias("Niemcy","Niemiec|Niemczech");alias("Francja","Francji|Francję");alias("Japonia","Japonii|Japonię");
        alias("Łódź","Łodzi|Lodz");alias("Poznań","Poznania|Poznaniu|Poznan");alias("Warszawa","Warszawy|Warszawie|Warszawę");alias("Kraków","Krakowa|Krakowie|Krakow");
        alias("Wrocław","Wrocławia|Wrocławiu");alias("Gdańsk","Gdańska|Gdańsku");alias("Katowice","Katowic|Katowicach");alias("Szczecin","Szczecina|Szczecinie");
        alias("Gdynia","Gdyni");alias("Sopot","Sopotu|Sopocie");alias("Lublin","Lublina|Lublinie");alias("Bydgoszcz","Bydgoszczy");alias("Białystok","Białegostoku|Białymstoku");alias("Toruń","Torunia|Toruniu");
        alias("Kalisz","Kalisza|Kaliszu");alias("Uniejów","Uniejowa|Uniejowie");alias("Łęczyca","Łęczycy");alias("Rzeszów","Rzeszowa|Rzeszowie");alias("Kielce","Kielc|Kielcach");
        alias("Wielka Brytania","Wielkiej Brytanii|Wielką Brytanię|Zjednoczone Królestwo|UK");alias("Stany Zjednoczone","Stanów Zjednoczonych|Stanach Zjednoczonych|USA");
        alias("Chiny","Chin|Chinach");alias("Indie","Indii|Indiach");alias("Rosja","Rosji|Rosję");alias("Ukraina","Ukrainy|Ukrainie");alias("Białoruś","Białorusi");
        alias("Czechy","Czech|Czechach");alias("Słowacja","Słowacji");alias("Litwa","Litwy|Litwie");alias("Łotwa","Łotwy|Łotwie");alias("Estonia","Estonii");
        alias("Hiszpania","Hiszpanii");alias("Portugalia","Portugalii");alias("Włochy","Włoch|Włoszech");alias("Grecja","Grecji");alias("Austria","Austrii");alias("Szwajcaria","Szwajcarii");
        alias("Norwegia","Norwegii");alias("Szwecja","Szwecji");alias("Finlandia","Finlandii");alias("Dania","Danii");alias("Islandia","Islandii");alias("Belgia","Belgii");alias("Holandia","Holandii|Niderlandów|Niderlandach|Niderlandy");
        alias("Kanada","Kanady|Kanadzie");alias("Brazylia","Brazylii");alias("Argentyna","Argentyny|Argentynie");alias("Meksyk","Meksyku");alias("Kolumbia","Kolumbii");alias("Australia","Australii");
        alias("Turcja","Turcji");alias("Egipt","Egiptu|Egipcie");alias("Korea Południowa","Korei Południowej");alias("Korea Północna","Korei Północnej");alias("Izrael","Izraela|Izraelu");alias("Iran","Iranu|Iranie");
        alias("Rumunia","Rumunii");alias("Bułgaria","Bułgarii");alias("Węgry","Węgier|Węgrzech");alias("Chorwacja","Chorwacji");alias("Serbia","Serbii");alias("Irlandia","Irlandii");
        alias("Paryż","Paryża|Paryżu");alias("Berlin","Berlina|Berlinie");alias("Londyn","Londynu|Londynie");alias("Rzym","Rzymu|Rzymie");alias("Tokio","Tokiu");alias("Nowy Jork","Nowego Jorku|Nowym Jorku");
    }
    static Request request(String raw,String context){
        String n=QuestionAnswer.normalize(raw).replaceFirst("^(?:chatek |a )","").replaceFirst("^(?:prosze |podaj |sprawdz |powiedz mi |wyszukaj |znajdz )","")
            .replaceAll(" (?:w internecie|w sieci|online|z wikipedii|na wikipedii|aktualnie|obecnie|dzis|dzisiaj)$","").trim();
        String field="(?:liczba ludnosci|ilosc ludnosci|liczba mieszkancow|ilosc mieszkancow|ludnosc|ludnosci|populacja|populacje|populacji|mieszkancow)";
        Matcher m; Kind type=null;String subject=null;
        if((m=Pattern.compile("^(?:historia|dzieje|histori[ei]|opowiedz (?:mi )?historie|opowiedz (?:mi )?o historii|jak powstal[ao]?|jak powstaly)(?: (.*))?$").matcher(n)).matches()){type=Kind.HISTORY;subject=m.group(1);}
        else if((m=Pattern.compile("^ile (?:osob|ludzi|mieszkancow)(?: (?:mieszka|zyje|jest|ma))?(?: (.*))?$").matcher(n)).matches()){type=Kind.POPULATION;subject=m.group(1);}
        else if((m=Pattern.compile("^ile (.+?) ma (?:mieszkancow|ludnosci|ludzi|osob)$").matcher(n)).matches()){type=Kind.POPULATION;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaka (?:jest )?|ile wynosi |ile jest |ile ma |ile |jaki jest )?"+field+"(?: (.*))?$").matcher(n)).matches()){type=Kind.POPULATION;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaka (?:jest )?|ile wynosi |ile ma )?(?:powierzchnia|powierzchnie|powierzchni|obszar)(?: (.*))?$").matcher(n)).matches()){type=Kind.AREA;subject=m.group(1);}
        else if((m=Pattern.compile("^ile (?:km2|km|kilometrow kwadratowych)(?: ma)?(?: (.*))?$").matcher(n)).matches()){type=Kind.AREA;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaka (?:jest )?|ile wynosi )?gestosc zaludnienia(?: (.*))?$").matcher(n)).matches()){type=Kind.DENSITY;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaka (?:jest )?|co jest )?stolica(?: (.*))?$").matcher(n)).matches()){type=Kind.CAPITAL;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaka (?:jest )?)?waluta(?: (.*))?$").matcher(n)).matches()){type=Kind.CURRENCY;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:jaki (?:jest )?)?(?:jezyk urzedowy|jezyk)(?: (.*))?$").matcher(n)).matches()){type=Kind.LANGUAGE;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:co to(?: jest)?|czym jest|kim jest|kto to) (.+)$").matcher(n)).matches()){type=Kind.DEFINITION;subject=m.group(1);}
        else if((m=Pattern.compile("^(?:informacje o|co wiesz o|opowiedz (?:mi )?o|powiedz (?:mi )?cos o|przeczytaj o|wikipedia|artykul o) (.+)$").matcher(n)).matches()){type=Kind.PROFILE;subject=m.group(1);}
        else if((m=Pattern.compile("^(.+?) (?:ludnosc|liczba ludnosci|liczba mieszkancow|populacja) (?:i |oraz )?powierzchnia$").matcher(n)).matches()){type=Kind.PROFILE;subject=m.group(1);}
        else if((m=Pattern.compile("^(.+?) (?:ludnosc|liczba ludnosci|liczba mieszkancow|populacja|powierzchnia|stolica|gestosc zaludnienia)$").matcher(n)).matches()){
            type=n.endsWith("powierzchnia")?Kind.AREA:n.endsWith("stolica")?Kind.CAPITAL:n.endsWith("gestosc zaludnienia")?Kind.DENSITY:Kind.POPULATION;subject=m.group(1);
        }else if(ALIASES.containsKey(n)){type=Kind.PROFILE;subject=n;}
        if(type==null)return null;
        subject=subject==null?"":subject.replaceFirst("^(?:ma |jest |wynosi |mieszka |zyje )","").replaceFirst("^(?:w |we |dla |na |o |kraju |panstwa |miasta |miasto |panstwo )+","").replaceAll(" (?:ma|mieszka|zyje|jest|wynosi)$","").trim();
        if(subject.matches(".* (?:i|oraz) (?:powierzchnia|powierzchnie|powierzchni|ludnosc|liczba ludnosci|populacja).*")){
            subject=subject.replaceFirst(" (?:i|oraz) (?:powierzchnia|powierzchnie|powierzchni|ludnosc|liczba ludnosci|populacja).*$","");type=Kind.PROFILE;
        }
        if(subject.isEmpty()||subject.matches("^(?:tego|tego kraju|tego panstwa|tego miasta|tam|ten kraj|to miasto|danego kraju|danego panstwa)$"))subject=context==null?"":context;
        if(subject.isEmpty())return null;
        return new Request(type,ALIASES.getOrDefault(QuestionAnswer.normalize(subject),subject));
    }
    static String context(List<Source> srcs){for(Source s:srcs)if(isKnowledge(s))return s.title;return "";}
    static boolean isKnowledge(Source s){return s.provider.startsWith("Wikipedia •");}
    static boolean exactFact(Kind k){return k!=Kind.HISTORY&&k!=Kind.PROFILE&&k!=Kind.DEFINITION;}
    static String articleUrl(String title){return "https://pl.wikipedia.org/wiki/"+WebEngine.enc(title.replace(' ','_')).replace("+","%20");}
    static JSONObject fetch(String query)throws Exception{return new JSONObject(WebEngine.download(API+query+"&format=json&formatversion=2",AGENT).text);}
    static JSONObject parsePage(String title,String section)throws Exception{
        JSONObject root=fetch("action=parse&prop=text%7Csections&redirects=1&disableeditsection=1&page="+WebEngine.enc(title)+(section==null?"":"&section="+WebEngine.enc(section)));
        return root.optJSONObject("parse");
    }
    static String resolve(Request req)throws Exception{
        String title=req.subject;
        JSONObject root=fetch("action=query&prop=info%7Cpageprops&redirects=1&titles="+WebEngine.enc(title));
        JSONArray pages=root.optJSONObject("query")==null?null:root.getJSONObject("query").optJSONArray("pages");
        if(pages!=null&&pages.length()>0){JSONObject page=pages.getJSONObject(0);JSONObject props=page.optJSONObject("pageprops");if(!page.has("missing")&&(props==null||!props.has("disambiguation")))return page.optString("title",title);}
        root=fetch("action=query&list=search&srnamespace=0&srlimit=7&srsearch="+WebEngine.enc(title));
        JSONObject query=root.optJSONObject("query");JSONArray hits=query==null?null:query.optJSONArray("search");if(hits==null)return null;
        String subject=QuestionAnswer.normalize(title),best=null;int bestScore=0;
        for(int i=0;i<hits.length();i++){String candidate=hits.getJSONObject(i).optString("title");String c=QuestionAnswer.normalize(candidate);
            int score=c.equals(subject)?100:QuestionAnswer.overlap(candidate,QuestionAnswer.terms(title))*10;
            if(c.startsWith(subject+" "))score+=12;if(c.contains("ujednoznacznienie"))score=0;
            if(score>bestScore){bestScore=score;best=candidate;}
        }
        return bestScore>=20?best:null;
    }
    static class Article {
        String title,url,intro="",history="",other="",historyAnchor="";final LinkedHashMap<Kind,String> facts=new LinkedHashMap<>();
        Article(String title){this.title=title;url=articleUrl(title);}
    }
    static Article parse(JSONObject p){
        Article a=new Article(p.optString("title"));Document d=Jsoup.parse(p.optString("text"),a.url);
        SpeechText.removeReferences(d);
        Element box=d.selectFirst("table.infobox, table.infobox_v2");
        if(box!=null)for(Element row:box.select("tr")){
            if(row.closest("table")!=box)continue;Element label=null,val=null;
            for(Element cell:row.children())if(cell.tagName().equals("th")&&label==null)label=cell;else if(cell.tagName().equals("td")&&val==null)val=cell;
            if(label==null&&row.childrenSize()>=2&&row.child(0).tagName().equals("td")){label=row.child(0);val=row.child(1);}
            if(label==null||val==null)continue;String tag=QuestionAnswer.normalize(label.text());
            String value=SpeechText.display(val.text());
            if(value.isEmpty()||value.length()>350)continue;
            if(tag.startsWith("powierzchnia")&&!tag.contains("wod")&&!tag.contains("las")&&value.matches(".*[0-9].*"))a.facts.putIfAbsent(Kind.AREA,value);
            if(tag.startsWith("populacja")||tag.startsWith("liczba ludnosci")||tag.startsWith("liczba mieszkancow")||tag.equals("ludnosc")||tag.startsWith("ludnosc ")){
                String plain=SpeechText.display(val.wholeText());String[] lines=plain.split("\\n+");List<String> pop=new ArrayList<>();
                for(String ln:lines){String l=WebEngine.compact(ln);if(l.isEmpty())continue;if(l.matches("(?iu).*os\\.?\\s*/\\s*km[²2].*"))a.facts.putIfAbsent(Kind.DENSITY,l);else if(l.matches(".*[0-9].*"))pop.add(l);}
                String population=String.join("; ",pop);
                Matcher date=Pattern.compile("\\(([^)]*\\d{4}[^)]*)\\)").matcher(SpeechText.display(label.text()));
                if(!population.isEmpty())a.facts.putIfAbsent(Kind.POPULATION,population+(date.find()?" (stan: "+date.group(1)+")":""));
            }
            if(tag.startsWith("gestosc")&&!tag.contains("wod"))a.facts.putIfAbsent(Kind.DENSITY,value);
            if(tag.equals("stolica"))a.facts.putIfAbsent(Kind.CAPITAL,value);
            if(tag.startsWith("waluta"))a.facts.putIfAbsent(Kind.CURRENCY,value);
            if(tag.startsWith("jezyk urzedowy")||tag.startsWith("jezyki urzedowe"))a.facts.putIfAbsent(Kind.LANGUAGE,value);
        }
        d.select("table,figure,.thumb,.hatnote,.shortdescription,.navbox,.metadata,.ambox,.toc,#toc,.portal").remove();
        StringBuilder intro=new StringBuilder(),hist=new StringBuilder(),other=new StringBuilder();boolean lead=true,history=false;Set<String> seen=new HashSet<>();
        for(Element e:d.select("h2,h3,h4,p")){
            if(e.tagName().matches("h[234]")){
                String n=QuestionAnswer.normalize(e.text());if(e.tagName().equals("h2")){lead=false;history=n.matches("^(historia|dzieje)( |$).*");if(history)a.historyAnchor=e.id().isEmpty()?"Historia":e.id();}
                continue;
            }
            String text=SpeechText.display(e.text());if(text.length()<55||!seen.add(text))continue;
            if(lead&&intro.length()<12000)append(intro,text);
            else if(history&&hist.length()<22000)append(hist,text);
            else if(other.length()<15000)append(other,text);
        }
        a.intro=WebEngine.limit(intro.toString(),12000);a.history=WebEngine.limit(hist.toString(),22000);a.other=WebEngine.limit(other.toString(),15000);
        return a;
    }
    static void append(StringBuilder b,String s){if(b.length()>0)b.append("\n\n");b.append(s);}
    static String label(Kind k){switch(k){case POPULATION:return "Liczba ludności";case AREA:return "Powierzchnia";case CAPITAL:return "Stolica";case DENSITY:return "Gęstość zaludnienia";case CURRENCY:return "Waluta";case LANGUAGE:return "Język urzędowy";default:return "";}}
    static String factBlock(Article a){StringBuilder b=new StringBuilder();for(Kind k:new Kind[]{Kind.POPULATION,Kind.AREA,Kind.CAPITAL,Kind.DENSITY,Kind.LANGUAGE,Kind.CURRENCY}){String fact=a.facts.get(k);if(fact!=null){if(b.length()>0)b.append("\n");b.append(label(k)).append(": ").append(fact);}}return b.toString();}
    static String excerpt(String text,int sentences,int max){
        if(text==null||text.isEmpty())return "";
        List<String> p=QuestionAnswer.passages(text);StringBuilder b=new StringBuilder();for(String s:p){if(b.length()+s.length()+1>max||sentences<=0)break;if(b.length()>0)b.append(' ');b.append(s);sentences--;}
        return b.length()==0?WebEngine.limit(text,max):b.toString();
    }
    static AssistantInfo.Reply answer(Request req,Article a){
        String info=factBlock(a),content,shortText,provider,url=a.url;
        if(exactFact(req.kind)){
            String fact=a.facts.get(req.kind);if(fact==null)return null;
            shortText=a.title+" — "+label(req.kind).toLowerCase(new Locale("pl","PL"))+": "+fact+".";
            content=(info.isEmpty()?"":info+"\n\n")+a.intro;
            provider="Wikipedia • dane";
        }else if(req.kind==Kind.HISTORY){
            if(a.history.isEmpty())return null;shortText=excerpt(a.history,4,1250);
            content=a.history;provider="Wikipedia • historia";
            if(!a.historyAnchor.isEmpty())url+="#"+WebEngine.enc(a.historyAnchor);
        }else {
            if(a.intro.isEmpty()&&info.isEmpty())return null;
            shortText=req.kind==Kind.PROFILE?(info.isEmpty()?excerpt(a.intro,4,1300):a.title+"\n"+info+"\n\n"+excerpt(a.intro,2,650)):excerpt(a.intro,2,700);
            if(shortText.trim().isEmpty())shortText=a.title+"\n"+info;
            content=(info.isEmpty()?"":info+"\n\n")+a.intro+(a.history.isEmpty()?"":"\n\nHistoria\n"+a.history)+(a.other.isEmpty()?"":"\n\n"+a.other);
            provider="Wikipedia • artykuł";
        }
        Source s=new Source(a.title,url,WebEngine.limit(shortText,600),provider,WebEngine.limit(content,26000),System.currentTimeMillis());
        return new AssistantInfo.Reply(SpeechText.display(shortText),SpeechText.spoken(shortText),Collections.singletonList(s));
    }
    static AssistantInfo.Reply search(Request req)throws Exception{
        String title=ALIASES.containsKey(QuestionAnswer.normalize(req.subject))?ALIASES.get(QuestionAnswer.normalize(req.subject)):resolve(req);if(title==null)return null;JSONObject p;
        try{p=parsePage(title,exactFact(req.kind)?"0":null);}catch(Exception e){
            if(Thread.currentThread().isInterrupted())throw e;
            if(req.kind==Kind.HISTORY){
                JSONObject sections=fetch("action=parse&prop=sections&redirects=1&page="+WebEngine.enc(title)).optJSONObject("parse");
                if(sections!=null){JSONArray list=sections.optJSONArray("sections");if(list!=null)for(int i=0;i<list.length();i++){JSONObject sec=list.getJSONObject(i);if(QuestionAnswer.normalize(sec.optString("line")).matches("^(historia|dzieje)( |$).*")){p=parsePage(title,sec.optString("index"));if(p==null)return null;Article a=parse(p);if(a.history.isEmpty())a.history=a.intro;return answer(req,a);}}}
                return null;
            }
            p=parsePage(title,"0");
        }
        if(p==null){String other=resolve(req);if(other==null||other.equals(title))return null;p=parsePage(other,exactFact(req.kind)?"0":null);}if(p==null)return null;Article a=parse(p);return answer(req,a);
    }
    static QuestionAnswer.Result exactFallback(Request req,List<Source> found,String query){
        if(req==null||!exactFact(req.kind))return QuestionAnswer.answer(found,query,false,false);
        String cue;
        switch(req.kind){
            case POPULATION:cue="(?:ludnosc|ludnosci|mieszkanc|populac|milion|mln)";break;
            case AREA:cue="(?:km2|km 2|kilometrow kwadratowych|powierzchni)";break;
            case DENSITY:cue="(?:gestosc|zaludnienia|os km|osob na kilometr)";break;
            case CAPITAL:cue="(?:stolica|stolice|stolica|stolicy)";break;
            case LANGUAGE:cue="(?:jezyk urzedowy|jezykiem urzedowym)";break;
            default:cue="(?:walut|platnicz)";break;
        }
        Set<String> terms=QuestionAnswer.terms(req.subject);String best=null;int score=0;boolean preview=false;
        for(Source source:found)for(String line:QuestionAnswer.passages(source.content.isEmpty()?source.snippet:source.content)){
            String n=QuestionAnswer.normalize(line.replace("km²","km2"));
            if(!n.matches(".*"+cue+".*"))continue;
            if((req.kind==Kind.POPULATION||req.kind==Kind.AREA||req.kind==Kind.DENSITY)&&!n.matches(".*[0-9].*"))continue;
            int rank=QuestionAnswer.overlap(source.title,terms)*3+QuestionAnswer.overlap(line,terms)*5;
            if(rank>score){best=line;score=rank;preview=source.content.isEmpty();}
        }
        if(best!=null&&score>=4)return new QuestionAnswer.Result(best+(preview?"\n(fragment wyniku wyszukiwania)":""),best);
        String t="Nie znalazłem jednoznacznej wartości dla: "+label(req.kind).toLowerCase(new Locale("pl","PL"))+" — "+req.subject+". Sprawdź dołączone źródła.";
        return new QuestionAnswer.Result(t,t);
    }
    static AssistantInfo.Reply cached(Request req,List<Source> srcs){
        if(req==null)return null;
        for(Source s:srcs)if(isKnowledge(s)&&QuestionAnswer.normalize(req.subject).equals(QuestionAnswer.normalize(s.title))){
            if(exactFact(req.kind)){String prefix=label(req.kind)+": ";for(String line:s.content.split("\\n"))if(line.startsWith(prefix)){String t=s.title+" — "+line;return new AssistantInfo.Reply(t,SpeechText.spoken(t),Collections.singletonList(s));}}
            else if(req.kind==Kind.HISTORY&&s.provider.equals("Wikipedia • historia")){String t=excerpt(s.content,4,1250);return new AssistantInfo.Reply(t,SpeechText.spoken(t),Collections.singletonList(s));}
            else if((req.kind==Kind.PROFILE||req.kind==Kind.DEFINITION)&&!s.provider.equals("Wikipedia • historia"))return more(s);
        }
        return null;
    }
    static AssistantInfo.Reply more(Source s){
        String content=s.content.trim();String text=s.provider.equals("Wikipedia • dane")?s.title+"\n"+WebEngine.limit(content,4800):excerpt(content,15,4700);
        if(text.isEmpty())text=s.snippet;
        return new AssistantInfo.Reply(SpeechText.display(text),SpeechText.spoken(text),Collections.singletonList(s));
    }
}
