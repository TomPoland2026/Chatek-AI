package pl.chatek.ai;
import java.nio.file.*;
import java.util.*;
import org.json.*;
public class AssistantToolsTest {
 static int checks=0;static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
 public static void main(String[] args)throws Exception{
   check(AssistantMath.calculate("2+3*4")==14,"precedence");
   check(AssistantMath.calculate("(2+3)*4")==20,"parenthesis");
   check(AssistantMath.calculate("20% z 150")==30,"percentage");
   check(AssistantMath.calculate("ile to dwa plus trzy")==5,"spoken operands");
   check(AssistantMath.calculate("dwadzieścia pięć razy dwa")==50,"compound spoken number");
   check(AssistantMath.calculate("sto dwadzieścia trzy plus dwa")==125,"spoken hundreds");
   check(!AssistantMath.looksLikeMath("Jaka pogoda w Łodzi?"),"don't calculate non-math");
   check(AssistantMath.looksLikeMath("2 - 3"),"subtraction detection");
   try{AssistantMath.calculate("1/0");throw new AssertionError("division by zero");}catch(IllegalArgumentException ex){checks++;}
   check(AssistantMath.convert(0,3,2,2)==2000,"km to m");
   check(Math.abs(AssistantMath.convert(3,0,1,100)-212)<.00001,"temperature");
   check(AssistantMath.convert(1,2,1,2)==2000,"kg to g");
   check(AssistantMath.spokenConversion("przelicz 3 km na m").equals("3 km = 3000 m"),"voice/text conversion");
   check(AssistantInfo.isNews("co nowego w Polsce")&&AssistantInfo.newsTopic("co nowego w Polsce").equals("Polska"),"news routing");
   check(AssistantInfo.newsTopic("wiadomości ze świata").equals("Świat"),"world topic");
   check(AssistantInfo.city("pogoda jutro w Łodzi","Warszawa").equals("Łódź"),"city declension");
   check(AssistantInfo.city("Pogoda jutro","Łódź").equals("Łódź"),"default city");
   check(AssistantInfo.city("Pogoda na jutro","Łódź").equals("Łódź"),"tomorrow city fallback");
   check(AssistantInfo.moreIndex("więcej o drugiej")==1,"follow-up");
   String xml="<rss><channel><item><title>Test</title><link>https://example.pl/a</link><pubDate>today</pubDate><description><![CDATA[<p>Treść</p>]]></description></item></channel></rss>";
   List<Source> src=AssistantInfo.parseRss(xml,"RSS");check(src.size()==1&&src.get(0).title.equals("Test"),"RSS parse");
   check(AssistantInfo.headlines(src,0).text.contains("Test"),"news output");
   check(AssistantInfo.headlines(src,5).text.contains("Nie ma więcej"),"news pagination");
   List<Source> worker=WorkerSearch.parse("{\"results\":[{\"title\":\"X\",\"url\":\"https://example.pl/\",\"content\":\"Test\"}]}");
   check(worker.size()==1&&worker.get(0).snippet.equals("Test"),"worker JSON");
   JSONObject event=new JSONObject("{\"_embedded\":{\"events\":[{\"name\":\"Koncert testowy\",\"url\":\"https://example.pl\",\"dates\":{\"start\":{\"localDate\":\"2027-01-02\",\"localTime\":\"18:00\"}},\"priceRanges\":[{\"min\":50,\"max\":90,\"currency\":\"PLN\"}],\"_embedded\":{\"venues\":[{\"name\":\"Sala\"}]}}]}}");
   AssistantInfo.Reply e=AssistantInfo.eventReply(event,"Łódź");check(e.text.contains("2027-01-02")&&e.text.contains("Sala")&&e.text.contains("PLN")&&e.sources.size()==1,"event JSON");
   if(args.length>0){Path base=Path.of(args[0]);List<Source> google=AssistantInfo.parseRss(Files.readString(base.resolve("news.xml")),"Google News");check(google.size()>0,"real Google RSS");List<Source> polsat=AssistantInfo.parseRss(Files.readString(base.resolve("polsat.xml")),"Polsat News");check(polsat.size()>0,"real Polsat RSS");JSONObject weather=new JSONObject(Files.readString(base.resolve("weather.json")));AssistantInfo.Reply w=AssistantInfo.weatherReply(weather,"Łódź","pogoda jutro",51.77,19.46);check(w.text.contains("Jutro")&&w.spoken.contains("Jutro")&&w.sources.size()==1,"real forecast JSON");System.out.println("RSS: Google "+google.size()+", Polsat "+polsat.size()+"; weather JSON OK");}
   System.out.println("OK: "+checks+" assistant checks");
 }
}
