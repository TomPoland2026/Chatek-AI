package pl.chatek.ai;
import java.nio.file.*;
import java.util.*;
public class WebEngineTest {
  static int checks=0;
  static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
  public static void main(String[] args)throws Exception {
    String html="<div class='snippet' id='llm-snippet'><div class='title'>Generated answer</div></div><div class='snippet' data-type='web'><a href='/go/one'><div class='title'>Tytuł źródła</div></a><div class='generic-snippet'><div class='content'>Fragment wyników.</div></div></div>";
    List<Source> b=WebEngine.parseBrave(html,"https://search.brave.com/search?q=abc");check(b.size()==1,"only ordinary web results");check(b.get(0).url.equals("https://search.brave.com/go/one"),"resolve URL");check(b.get(0).snippet.equals("Fragment wyników."),"extract snippet");
    String ddg="<div class='result'><a class='result__a' href='https://duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fpage'>Example</a><a class='result__snippet'>Example text</a></div>";
    List<Source>d=WebEngine.parseDdg(ddg,"https://html.duckduckgo.com/html/");check(d.size()==1&&d.get(0).url.equals("https://example.org/page"),"DDG redirect parsing");
    check(WebEngine.cleanQuery("wyszukaj historię Łodzi").equals("historię Łodzi"),"trim command");check(WebEngine.findUrl("odczytaj https://example.com/a?b=1.").equals("https://example.com/a?b=1"),"URL detection");
    String doc="<html><title>Źródło</title><body><nav>Menu tego artykułu z bardzo długim tekstem do odrzucenia</nav><article><p>To jest dostatecznie długi tekst o historii miasta Łodzi i jego rozwoju.</p><p>Zorza polarna powstaje w wyniku oddziaływania cząstek na atmosferę Ziemi.</p><script>this is not content</script></article></body></html>";
    Source p=WebEngine.parsePage(doc,"https://example.org","zorza polarna");check(p.title.equals("Źródło"),"page title");check(!p.content.contains("Menu")&&!p.content.contains("script"),"remove navigation and scripts");check(p.snippet.startsWith("Zorza"),"rank matching passage first");
    check(WebEngine.rankSaved(Arrays.asList(p,new Source("Inne","https://other.example","koty","test")),"zorza polarna").size()==1,"offline rank");
    try{WebEngine.publicUrl("http://127.0.0.1/test");throw new AssertionError("local URL accepted");}catch(java.io.IOException expected){checks++;}
    if(args.length>0){List<Source> saved=WebEngine.parseBrave(Files.readString(Path.of(args[0])),"https://search.brave.com/search?q=historia");check(saved.size()>0,"actual Brave HTML fixture");System.out.println("Actual search parsed: "+saved.size()+" result cards");}
    System.out.println("OK: "+checks+" checks");
  }
}
