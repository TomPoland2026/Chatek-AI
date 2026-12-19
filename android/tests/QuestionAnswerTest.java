package pl.chatek.ai;
import java.util.*;
public class QuestionAnswerTest {
  static int checks=0;
  static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
  public static void main(String[] args) {
    Source s=new Source("Historia Łodzi","https://example.pl/historia","","Treść strony","Łódź otrzymała prawa miejskie w 1423 roku.\n\nMiasto ma znane zakłady włókiennicze.\n\nPies i kot to zwierzęta domowe.",1);
    Source other=new Source("Sklep","https://example.pl/sklep","","Treść strony","Cena biletu wynosi 25 zł.\n\nOtwarcie kasy następuje rano.",1);
    List<Source> src=Arrays.asList(s,other);
    check(QuestionAnswer.answer(src,"Kiedy Łódź otrzymała prawa miejskie?",true,false).text.contains("1423"),"date in source");
    check(QuestionAnswer.answer(src,"Kiedy Łódź otrzymała prawa miejskie?",true,false).spoken.contains("1423"),"spoken actual evidence");
    check(!QuestionAnswer.answer(src,"Kiedy Łódź otrzymała prawa miejskie?",true,false).text.contains("25 zł"),"unrelated price rejected");
    check(QuestionAnswer.answer(src,"Ile kosztuje bilet?",true,false).text.contains("25 zł"),"price match");
    check(QuestionAnswer.answer(Collections.singletonList(other),"Ile kosztuje?",true,false).text.contains("25 zł"),"generic price question on site");
    check(QuestionAnswer.answer(src,"Jakie są objawy grypy?",true,false).text.contains("Nie znalazłem"),"no invented answer");
    check(QuestionAnswer.answer(src,"Łódź",true,true).text.contains("nieaktualne"),"offline label");
    check(QuestionAnswer.answer(src,"",true,false).text.contains("Zadaj teraz pytanie"),"address without question");
    String page="<a href='/historia'>Historia Łodzi</a><a href='https://other.pl/historia'>Historia Łodzi</a><a href='/foto.jpg'>Historia</a><a href='/pogoda'>Pogoda</a><a href='/login'>Historia</a>";
    List<String> links=WebEngine.siteLinks(page,"https://www.example.pl/","historia Łodzi");check(links.size()==1&&links.get(0).endsWith("/historia"),"relevant same-site link only");
    check(QuestionAnswer.normalize("Łódź! ŚĆŃ").equals("lodz scn"),"Polish normalization");
    Source preview=new Source("Łódź","https://example.pl/lodz","Łódź ma ładną architekturę.","Wynik");check(QuestionAnswer.answer(Collections.singletonList(preview),"architektura Łodzi",false,false).text.contains("fragment wyniku"),"preview marked");
    System.out.println("OK: "+checks+" question/website checks");
  }
}
