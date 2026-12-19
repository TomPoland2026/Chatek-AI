package pl.chatek.ai;
import java.time.*;
import org.json.*;
public class Assistant25Test{
 static int checks;static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
 static String math(String q){return AssistantMath.answer(q);}
 static void equals(String q,String expected){check(expected.equals(math(q)),q+" expected "+expected+" actual "+math(q));}
 public static void main(String[] args)throws Exception{
  equals("ile to dwa tysiące trzysta pięćdziesiąt plus milion","Wynik: 1002350");
  equals("ile wynosi 5 razy 6","Wynik: 30");equals("dwa przecinek zero pięć razy cztery","Wynik: 8,2");
  equals("dwieście pięćdziesiąt tysięcy plus pięć","Wynik: 250005");equals("2,5 razy 4","Wynik: 10");
  equals("dwa do potęgi trzy","Wynik: 8");equals("pierwiastek z dziewięciu","Wynik: 3");
  equals("pierwiastek z 81","Wynik: 9");equals("kwadrat liczby 9","Wynik: 81");
  equals("100 + 20%","Wynik: 120");equals("100 - 20%","Wynik: 80");
  equals("1 000 + 2 000","Wynik: 3000");equals("5 x 12","Wynik: 60");
  equals("dziesięć i pół razy dwa","Wynik: 21");equals("ile procent stanowi 25 z 200","Wynik: 12,5%");
  equals("500 zł po rabacie 15 procent","Po rabacie: 425 zł. Oszczędzasz 75 zł.");
  equals("o ile procent wzrosło z 100 do 120","Zmiana: 20%.");
  equals("przelicz trzy kilometry na metry","3 km = 3000 m");equals("przelicz dwa kilogramy na gramy","2 kg = 2000 g");
  equals("przelicz 100 stopni celsjusza na fahrenheita","100 °C = 212 °F");
  equals("ile wynosi 5 podzielone przez 2","Wynik: 2,5");
  check(math("oblicz 1/0").contains("dzielić przez zero"),"zero error");check(math("2+").contains("Nie można"),"malformed expression");check(math("2^(3^2)").equals("Wynik: 512"),"right associative");
  for(String q:new String[]{"czym jest 20% rabatu","co to jest pierwiastek","Historia 2+3","2026-12-19","ile kosztuje pięć hot dogów","kto to był Jan III Sobieski","obliczanie pola w fizyce","ile wynosi populacja Polski"})check(math(q)==null,"not math "+q);
  LocalDate today=LocalDate.of(2026,12,19);
  check(PracticalTools.answer("ile dni do 25 grudnia 2026",today).contains("6 dni"),"countdown");
  check(PracticalTools.answer("ile dni między 1 grudnia 2026 a 19 grudnia 2026",today).contains("18 dni"),"between dates");
  check(PracticalTools.answer("jaki dzień tygodnia 25.12.2026",today).endsWith("piątek."),"weekday");
  check(PracticalTools.answer("jaka będzie data za trzy tygodnie",today).contains("9 stycznia 2027"),"date arithmetic");
  check(PracticalTools.answer("ile dni do 31 lutego 2027",today).contains("Nie rozpoznaję"),"invalid date");
  check(PracticalTools.answer("rzuć dwiema kostkami",today).contains("Suma"),"dice");
  check(PracticalTools.answer("wylosuj liczbę od minus 5 do -5",today).contains("-5"),"negative bounds");
  check(PracticalTools.answer("wylosuj liczbę od 50 do 1",today).contains("Początek"),"inverted bounds");
  check(PracticalTools.answer("ile dni trwa rok",today)==null,"normal question");
  check(MathSpeech.canTry("ile to dwa"),"explicit incomplete math");
  check(!MathSpeech.canTry("oblicz 1/0"),"never substitute parsed arithmetic even if error");
  check(!MathSpeech.canTry("ile to kosztuje pięć kilo"),"not arithmetic");
  check(!MathSpeech.canTry("ile to dwa plus dwa"),"never override complete expression");
  JSONArray words=new JSONArray();for(String w:"dwa plus dwa".split(" "))words.put(new JSONObject().put("word",w).put("conf",.95));
  String asr=new JSONObject().put("text","dwa plus dwa").put("result",words).toString();
  check("dwa plus dwa".equals(MathSpeech.recover("ile to dwa",asr)),"math second pass");
  check(MathSpeech.recover("pogoda w Łodzi",asr)==null,"no blind math");
  check(MathSpeech.recover("ile to dwa",asr.replace("0.95","0.1"))==null,"low confidence rejected");
  if(args.length>0)java.nio.file.Files.writeString(java.nio.file.Path.of(args[0]),MathSpeech.grammar(w->true));
  System.out.println("Assistant25Test: "+checks+" checks passed");
 }
}
