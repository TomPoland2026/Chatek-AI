package pl.chatek.ai;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.json.*;
import java.util.*;
import java.util.regex.*;

/** Research specific historical subjects without reducing an article to its first paragraph. */
final class HistoryResearch {
    static boolean historical(String q){
        String n=QuestionAnswer.normalize(q);
        return n.matches(".*\\b(historia|historie|historii|historyczne|historycznych|dzieje|dziejow|prehistoria|starozytnosc|sredniowiecze|renesans|rewolucja|wojna|wojny|bitwa|bitwy|powstanie|powstaniu|dynastia|dynastii|krol|krolowie|wladca|cesarz|imperium|chronologia|cywilizacja|cywilizacje)\\b.*")
            ||n.matches("^(kiedy|w ktorym roku|w jakim roku|jak powstal|jak powstala|jak zalozono|kto zalozyl|kto odkryl|kto wynalazl|co wydarzylo sie|co sie wydarzylo|wydarzenia z|wydarzenia w)( |$).*");
    }
    static boolean broad(String q){String n=QuestionAnswer.normalize(q);return n.matches(".*\\b(historia|historie|historii|dzieje|chronologia|prehistoria)\\b.*")&&!n.matches("^(kiedy|kto|ile|gdzie|dlaczego|czy) .*");}
    static boolean whole(String q){return QuestionAnswer.normalize(q).matches(".*\\b(cala|cale|caly|pelna|pelne|pelny|szczegolowo|szczegolowa|dokladnie|od poczatku|chronologia|wszystkie epoki|wszystko)\\b.*");}
    static String topic(String q){
        return WebEngine.compact(q).replaceFirst("(?iu)^(?:chatek[, ]+)?(?:wyszukaj|poszukaj|znajdź|sprawdź|opowiedz(?: mi)?|przedstaw|podaj|napisz|pokaż|wyjaśnij)\\s+","")
            .replaceFirst("(?iu)^(?:całą|cała|całe|pełną|pełna|pełne|szczegółową|szczegółowa)\\s+","").replaceFirst("(?iu)^(?:o\\s+)?(?:historia|historię|historii|dzieje|chronologia)\\s+","")
            .replaceAll("(?iu)\\s+(?:od początku|w całości|szczegółowo|dokładnie|w internecie)$","").replaceAll("[?!.]+$","").trim();
    }
    static String primary(String q){return broad(q)?"historia "+topic(q):WebEngine.cleanQuery(q);}
    static String alternate(String q){String subject=topic(q);return broad(q)?subject+" dzieje chronologia":String.join(" ",QuestionAnswer.terms(q));}
    static boolean excluded(String heading){
        String n=QuestionAnswer.normalize(heading);
        return n.matches("^(przypisy|bibliografia|literatura|zobacz takze|linki zewnetrzne|uwagi|zrodla i przypisy|galeria|dalsza literatura|odnosniki)( |$).*");
    }
    static final class Chapter {
        final String heading;final List<String> paragraphs=new ArrayList<>();
        Chapter(String heading){this.heading=heading;}
    }
    /** Preserve section order and subordinate headings; avoid navigation and citations. */
    static List<Chapter> chapters(String html){
        Document d=Jsoup.parse(html);SpeechText.removeReferences(d);
        d.select("table,figure,.thumb,.hatnote,.navbox,.metadata,.ambox,.toc,#toc,.portal,script,style,[role=navigation]").remove();
        List<Chapter> result=new ArrayList<>();Chapter current=new Chapter("Wprowadzenie");result.add(current);boolean skip=false;Set<String> seen=new HashSet<>();
        for(Element e:d.select("h2,h3,h4,p,li")){
            String tag=e.tagName();if(tag.matches("h[234]")){String title=SpeechText.display(e.text());if(tag.equals("h2"))skip=excluded(title);if(skip||excluded(title))continue;current=new Chapter(WebEngine.limit(title,150));result.add(current);continue;}
            if(skip)continue;
            String value=SpeechText.display(e.text());if(value.length()>=40&&seen.add(value))current.paragraphs.add(WebEngine.limit(value,2500));
            if(result.size()>100)break;
        }
        result.removeIf(c->c.paragraphs.isEmpty());return result;
    }
    static String timeline(List<Chapter> chapters,boolean full){
        StringBuilder text=new StringBuilder();int remaining=full?14:7;int max=full?9200:4300;
        for(Chapter chapter:chapters){
            if(remaining<=0||text.length()>=max-200)break;
            String joined=String.join("\n\n",chapter.paragraphs);
            String summary=WikiKnowledge.excerpt(joined,full?3:2,full?720:530);
            if(summary.trim().isEmpty())continue;
            if(text.length()>0)text.append("\n\n");text.append(chapter.heading).append("\n").append(summary);remaining--;
        }
        return text.toString();
    }
    static String fullText(List<Chapter> chapters){
        StringBuilder text=new StringBuilder();
        for(Chapter chapter:chapters){if(text.length()>=58000)break;if(text.length()>0)text.append("\n\n");text.append(chapter.heading).append("\n").append(String.join("\n\n",chapter.paragraphs));}
        return WebEngine.limit(text.toString(),60000);
    }
    static Source selectArticle(List<Source> results,String q){
        Set<String> terms=QuestionAnswer.terms(topic(q));Source best=null;int score=0;
        for(Source s:results){
            if(!WebEngine.hostKey(s.url).equals("pl.wikipedia.org"))continue;
            int match=QuestionAnswer.overlap(s.title,terms);
            if(match==0)continue;
            String title=QuestionAnswer.normalize(s.title);int rank=match*8+(title.startsWith("historia ")||title.startsWith("dzieje ")?22:0)+QuestionAnswer.overlap(s.snippet,terms);
            if(rank>score){best=s;score=rank;}
        }return best;
    }
    static AssistantInfo.Reply answer(String q,List<Source> sources){
        if(broad(q)){
            Source selected=selectArticle(sources,q);
            if(selected!=null)try{
                JSONObject page=WikiKnowledge.parsePage(selected.title,null);
                if(page!=null){
                    List<Chapter> sections=chapters(page.optString("text"));String title=page.optString("title",selected.title);
                    // On a general city/country profile use its history group if available.
                    if(!QuestionAnswer.normalize(title).matches("^(historia|dzieje)( |$).*")){
                        List<Chapter> historical=new ArrayList<>();boolean inHistory=false;
                        for(Chapter c:sections){String n=QuestionAnswer.normalize(c.heading);if(n.startsWith("historia")||n.startsWith("dzieje"))inHistory=true;
                            else if(n.matches("^(geografia|gospodarka|demografia|kultura|transport|administracja|polityka|sport|turystyka)( |$).*"))inHistory=false;if(inHistory)historical.add(c);}
                        if(!historical.isEmpty())sections=historical;
                    }
                    String text=timeline(sections,whole(q));String all=fullText(sections);
                    if(!text.isEmpty()){
                        Source first=new Source(title,WikiKnowledge.articleUrl(title),WebEngine.limit(text,700),"Wikipedia • historia rozszerzona",all,System.currentTimeMillis());
                        List<Source> linked=new ArrayList<>();linked.add(first);for(Source s:sources)if(!s.url.equals(selected.url)&&linked.size()<10)linked.add(s);
                        String answer=title+" — przegląd według sekcji źródła\n\n"+text;
                        return new AssistantInfo.Reply(answer,SpeechText.spoken(answer),linked);
                    }
                }
            }catch(Exception e){if(Thread.currentThread().isInterrupted())return new AssistantInfo.Reply("Anulowano wyszukiwanie.","",Collections.emptyList());}
        }
        List<Source> enriched=WebEngine.enrichWide(sources,q,5);
        QuestionAnswer.Result r=QuestionAnswer.answer(enriched,q,false,false,broad(q)||whole(q));
        return new AssistantInfo.Reply(r.text,r.spoken,enriched);
    }
}
