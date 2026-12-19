package pl.chatek.ai;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import java.util.*;

final class SpeechText {
    static void removeReferences(Element e){
        e.select("sup.reference, sup.mw-ref, .reference, .mw-editsection, .cite-bracket, .mw-cite-backlink, .noprint, .mw-empty-elt, .mw-references-wrap, .reflist, [role=note], [style*=display:none], script, style, noscript").remove();
    }
    static String display(String input){
        if(input==null)return "";
        String s=input.replace('\u00a0',' ').replace('\u202f',' ').replace("\u200b","").replace("\u00ad","");
        return s.replaceAll("(?iu)\\[\\s*(?:[0-9]+(?:\\s*[,–-]\\s*[0-9]+)*|[a-z]{1,2}|potrzebny przypis|źródło\\?|edytuj|edytuj kod|brak źródła|citation needed)\\s*\\]","")
          .replaceAll("[\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]","")
          .replaceAll("[ \\t]+([,.;:!?])","$1").replaceAll("[ \\t]{2,}"," ").replaceAll("\\n[ \\t]+","\n").trim();
    }
    static String spoken(String input){
        String s=display(input);
        if(s.matches("(?s).*<[/]?[a-zA-Z][^>]*>.*"))s=Jsoup.parse(s).text();
        s=s.replaceAll("(?i)https?://\\S+|www\\.[^\\s]+"," ");
        s=s.replaceAll("(?m)^\\s*(?:[-*•▪◦◆►▸]|[0-9]+[.)])\\s+","");
        s=s.replaceAll("(?iu)os\\.?\\s*/\\s*km[²2]","osób na kilometr kwadratowy");
        s=s.replaceAll("(?iu)km[²2]","kilometrów kwadratowych").replaceAll("(?iu)cm[²2]","centymetrów kwadratowych").replaceAll("(?iu)(?<![\\p{L}])m[²2]","metrów kwadratowych").replaceAll("(?iu)km[³3]","kilometrów sześciennych");
        s=s.replaceAll("(?iu)°\\s*C"," stopni Celsjusza").replace("%"," procent").replace("×"," razy ").replace("÷"," podzielić przez ").replace("≈"," około ").replace("€"," euro ").replace("$"," dolarów ");
        s=s.replaceAll("[•▪◦◆►▸★☆✓✔✕✖†‡※#*_~|«»\\[\\]{}]"," ").replaceAll("[\\p{So}\\p{Sk}]"," ");
        return s.replaceAll("(?m)^\\s*[:;–—,]+\\s*","").replaceAll("[ \\t]+"," ").replaceAll("\\s*\\n\\s*","; ").replaceAll(";\\s*;",";").trim();
    }
    static List<String> chunks(String s,int max){
        List<String> out=new ArrayList<>();String remaining=spoken(s);max=Math.max(100,Math.min(max,3000));
        if(remaining.length()>16000){int end=remaining.lastIndexOf(' ',16000);remaining=remaining.substring(0,end>0?end:16000);}
        while(remaining.length()>max){
            int end=remaining.lastIndexOf(". ",max-1);if(end<max/2)end=remaining.lastIndexOf("; ",max-1);if(end<max/2)end=remaining.lastIndexOf(' ',max-1);if(end<1)end=max-1;
            out.add(remaining.substring(0,end+1).trim());remaining=remaining.substring(end+1).trim();
        }
        if(!remaining.isEmpty())out.add(remaining);return out;
    }
}
