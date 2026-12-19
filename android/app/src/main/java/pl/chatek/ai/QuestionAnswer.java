package pl.chatek.ai;
import java.text.*;
import java.util.*;
import java.util.regex.*;

final class QuestionAnswer {
    static String normalize(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l').replaceAll("[^a-z0-9]+"," ").trim();}
    private static final Set<String> STOP=new HashSet<>(Arrays.asList("jak","jaka","jaki","jakie","jakich","kiedy","gdzie","ile","kto","czym","czego","dlaczego","czy","jest","sa","byl","byla","bylo","sie","dla","oraz","ktory","ktora","ktore","tego","tym","przez","prosze","znajdz","wyszukaj","sprawdz","informacje","strona","stronie","podsumuj","powiedz","chatek","czatek","mozesz","napisz","podaj","wynosi","kosztuje","kosztowac","koszt","cena","koszty","oplata","cennik","roku","rok","data","dnia","liczba","ilosc","the","and","what","about","which","where","when","how"));
    static Set<String> terms(String q){Set<String> out=new LinkedHashSet<>();for(String w:normalize(q).split(" "))if(w.length()>=3&&!STOP.contains(w))out.add(w);return out;}
    static int overlap(String text,Set<String> terms){Set<String> words=new HashSet<>(Arrays.asList(normalize(text).split(" ")));int total=0;for(String term:terms){if(words.contains(term)){total+=4;continue;}if(term.length()>=5){String stem=term.substring(0,term.length()-2);for(String w:words)if(w.length()>=4&&w.startsWith(stem)){total+=2;break;}}}return total;}
    static final Pattern NUMBER=Pattern.compile("(?iu)\\d|\\b(jeden|dwa|trzy|cztery|pięć|sześć|siedem|osiem|dziewięć|dziesięć|kilka|sto|tysiąc|milion)\\b");
    static final Pattern DATE=Pattern.compile("(?iu)\\b(?:[12]\\d{3}|\\d{1,4}\\s*(?:r\\.?|roku|p\\.\\s*n\\.\\s*e\\.?)|[IVXLCDM]+\\s+(?:wiek|wieku)|stycznia|lutego|marca|kwietnia|maja|czerwca|lipca|sierpnia|września|października|listopada|grudnia|wiek|wieku|wczoraj|dzisiaj|jutro)\\b");
    static final Pattern PRICE=Pattern.compile("(?iu)(?:\\d[\\d ,.]*\\s*(?:zł|pln|eur|usd|€|\\$)|cena|kosztuje|bezpłatn|darmow)");
    static class Hit{int source,score;String value;boolean preview;Hit(int source,int score,String value,boolean preview){this.source=source;this.score=score;this.value=value;this.preview=preview;}}
    static class Result {final String text,spoken;Result(String t,String s){text=t;spoken=s;}}
    static List<String> passages(String content){List<String> result=new ArrayList<>();BreakIterator br=BreakIterator.getSentenceInstance(Locale.forLanguageTag("pl"));for(String p:content.split("\\n+")){String cleaned=SpeechText.display(WebEngine.compact(p));if(cleaned.length()<12)continue;br.setText(cleaned);int a=br.first();for(int b=br.next();b!=BreakIterator.DONE;a=b,b=br.next()){String t=cleaned.substring(a,b).trim();if(t.length()<12)continue;if(t.length()>750)t=WebEngine.limit(t,750);result.add(t);}}return result;}
    static Result answer(List<Source> sources,String q,boolean site,boolean offline){return answer(sources,q,site,offline,false);}
    static Result answer(List<Source> sources,String q,boolean site,boolean offline,boolean detailed){
        String n=normalize(q);Set<String> terms=terms(q);boolean date=n.matches(".*\\b(kiedy|data|w ktorym roku|w jakim roku|jakiego dnia)\\b.*"),price=n.matches(".*\\b(koszt|kosztuje|cena|kosztowac|oplata|cennik|koszty)\\b.*"),number=price||n.matches(".*\\b(ile|liczba|ilosc|wynosi|procent|wielkosc|wysokosc)\\b.*");
        if(q.trim().isEmpty()){for(int i=0;i<sources.size();i++){Source s=sources.get(i);if(!s.content.trim().isEmpty()){String excerpt=WebEngine.bestPassages(s.content,"",3,1050);return new Result((offline?"Zapisana treść strony (może być nieaktualna): ":"Treść strony: ")+s.title+"\n\n"+excerpt+"\n\nZadaj teraz pytanie dotyczące tej strony.",excerpt+" Zadaj teraz pytanie.");}}return new Result("Nie udało się odczytać treści strony.","Nie udało się odczytać treści strony.");}
        List<Hit> hits=new ArrayList<>();for(int i=0;i<sources.size();i++){Source s=sources.get(i);boolean preview=s.content.trim().isEmpty();String content=preview?s.snippet:s.content;int title=overlap(s.title,terms);List<String> body=passages(content);for(String p:body){int match=overlap(p,terms);boolean cue=(date&&DATE.matcher(p).find())||(price&&PRICE.matcher(p).find())||(number&&!price&&NUMBER.matcher(p).find());if(terms.isEmpty()&&!cue)continue;if(!terms.isEmpty()&&match==0&&!(title>0&&cue))continue;if((date||number)&&!cue)continue;int rank=match*5+Math.min(title,8)+ (cue?8:0)+(preview?0:4);if(!detailed&&n.matches("^(co to|czym jest|kim jest|kto to)( |$).*")&&title>0&&s.provider.contains("Wikipedia")&&p.equals(body.get(0)))rank+=40;if(p.length()>500)rank-=2;hits.add(new Hit(i,rank,p,preview));}}
        hits.sort(Comparator.comparingInt((Hit h)->h.score).reversed().thenComparingInt(h->h.source));Set<String> seen=new HashSet<>();List<Hit> selected=new ArrayList<>();for(Hit h:hits){String key=normalize(h.value);if(!seen.add(key))continue;if(!selected.isEmpty()&&h.score<Math.max(4,selected.get(0).score/2))continue;selected.add(h);if(selected.size()==(detailed?5:1))break;}
        if(selected.isEmpty()){String message=site?"Nie znalazłem w odczytanej treści witryny fragmentu, który wystarczająco pasuje do pytania.":"Nie znalazłem w dostępnych źródłach fragmentu, który wystarczająco pasuje do pytania.";return new Result(message+" Spróbuj podać bardziej konkretne słowa. Nie będę zgadywać.",message);}
        Hit best=selected.get(0);
        String prefix=offline?"Z zapisanych źródeł (mogą być nieaktualne):\n":"";
        if(!detailed){
            String value=best.value;
            String reply=prefix+value+(EnglishWiki.isTranslated(sources.get(best.source))?"\n(tłumaczenie automatyczne z Wikipedii EN)":best.preview?"\n(fragment wyniku wyszukiwania)":"");
            return new Result(reply,value);
        }
        StringBuilder text=new StringBuilder(prefix);
        for(Hit h:selected){if(text.length()>prefix.length())text.append("\n\n");text.append(h.value);if(h.preview)text.append(" (fragment wyniku wyszukiwania)");text.append(" [").append(h.source+1).append("]");}
        return new Result(text.toString(),text.toString().replaceAll("\\[\\d+\\]",""));
    }
}
