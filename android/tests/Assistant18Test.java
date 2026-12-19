package pl.chatek.ai;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class Assistant18Test {
    static int checks=0;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args)throws Exception{
        WakePhrase.Match m=WakePhrase.parse("Chatek, największe i najmniejsze rzeczy","Chatek");check(m.found&&m.question.equals("największe i najmniejsze rzeczy"),"wake plus complete question");
        check(WakePhrase.parse("Czatek","Chatek").found&&WakePhrase.parse("Czatek","Chatek").question.isEmpty(),"wake only");
        check(WakePhrase.parse("hej czat ek ile to dwa plus dwa","Chatek").question.equals("ile to dwa plus dwa"),"split alias and prefix");
        check(WakePhrase.parse("Chatek historia Polski","Chatek").question.equals("historia Polski"),"same sentence without punctuation");
        check(!WakePhrase.parse("historia Chatek polska","Chatek").found,"not triggered by middle words");
        check(WakePhrase.parse("Halo Jarvis gdzie jest Łódź","Jarvis").question.equals("gdzie jest Łódź"),"custom key");
        check(EnglishWiki.explicit("Wyszukaj w angielskiej Wikipedii historię Islandii"),"explicit EN routing");
        check(EnglishWiki.clean("Wyszukaj w angielskiej Wikipedii historię Islandii").equals("historię Islandii"),"strip routing commands");
        check(EnglishWiki.googleResult("[[[\"Cześć. \",\"Hello. \",null,null,1],[\"Jak się masz?\",\"How are you?\",null,null,1]],null,\"en\"]").equals("Cześć. Jak się masz?"),"translation segments");
        check(EnglishWiki.memoryResult("{\"responseStatus\":200,\"responseData\":{\"translatedText\":\"Dzień dobry &amp; witaj\"}}").equals("Dzień dobry & witaj"),"fallback translation parse");
        try{EnglishWiki.memoryResult("{\"responseStatus\":429,\"responseData\":{\"translatedText\":\"MYMEMORY WARNING\"}}");throw new AssertionError("reject quota warning");}catch(IllegalArgumentException ex){checks++;}
        String big=String.join(" ",Collections.nCopies(250,"Łódź"));List<String> chunks=EnglishWiki.chunks(big,480);check(chunks.size()>1&&chunks.stream().allMatch(c->c.getBytes(StandardCharsets.UTF_8).length<=480),"UTF-8 byte limit");
        String raw="{\"query\":{\"pages\":[{\"index\":2,\"title\":\"Earth\",\"fullurl\":\"https://en.wikipedia.org/wiki/Earth\",\"extract\":\"Earth is the third planet from the Sun.\"},{\"index\":1,\"title\":\"Jupiter\",\"fullurl\":\"https://en.wikipedia.org/wiki/Jupiter\",\"extract\":\"Jupiter is the largest planet in the Solar System.\"}]}}";
        List<Source> found=EnglishWiki.parseSearch(raw);check(found.size()==2&&found.get(0).title.equals("Jupiter"),"ranked EN query results");
        Source translated=EnglishWiki.localize(found.get(0),"largest planet",false,(t,f,to)->t.equals("Jupiter")?"Jowisz":"Jowisz jest największą planetą Układu Słonecznego.");
        check(translated!=null&&translated.url.equals(found.get(0).url)&&translated.content.contains("największą")&&EnglishWiki.isTranslated(translated),"localize preserve citations");
        check(EnglishWiki.localize(found.get(0),"largest planet",false,(t,f,to)->t)==null,"never pretend unchanged English is translated");
        check(QuestionAnswer.answer(Collections.singletonList(translated),"Która jest największa planeta?",false,false).text.contains("Jowisz"),"answer from translated text");
        AssistantInfo.Reply r=RecordFacts.answer("największe i najmniejsze rzeczy");check(r!=null&&r.text.contains("Rosja")&&r.text.contains("Watykan")&&r.text.contains("Jowisz")&&r.text.contains("Merkury")&&r.sources.size()==8,"multiple record categories");
        check(RecordFacts.answer("najmniejszy kraj świata").text.contains("Watykan"),"smallest country");
        check(RecordFacts.answer("największa planeta").text.contains("Jowisz"),"largest planet");
        check(RecordFacts.answer("największa planeta we wszechświecie")==null,"don't confuse global planets");
        check(RecordFacts.answer("największy kraj według ludności")==null,"don't confuse area and population");
        check(RecordFacts.answer("największe miasto w Polsce")==null,"dynamic topic goes to search");
        String[] pair=RecordFacts.split("największe i najmniejsze zwierzęta na świecie");check(pair!=null&&pair[0].equals("największe zwierzęta na świecie")&&pair[1].equals("najmniejsze zwierzęta na świecie"),"separate extremes");
        check(RecordFacts.answer("największe państwo w 1900 roku")==null,"historical date not static");
        System.out.println("Assistant18Test: "+checks+" checks OK");
    }
}
