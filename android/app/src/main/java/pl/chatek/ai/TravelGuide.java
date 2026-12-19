package pl.chatek.ai;

import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.util.*;
import java.util.regex.*;

final class TravelGuide {
    private static final Pattern ASK=Pattern.compile("(?iu)^(?:co (?:warto |można |mozna )?(?:zobaczyć|zobaczyc|zwiedzić|zwiedzic|odwiedzić|odwiedzic)|atrakcje(?: turystyczne)?|ciekawe miejsca|zabytki|przewodnik(?: po)?)(?:\\s+(.*))?$");
    static String destination(String q,String home){
        Matcher m=ASK.matcher(q.trim().replaceAll("[?!.]+$",""));
        if(!m.matches())return null;
        String s=m.group(1)==null?"":m.group(1).trim().replaceFirst("(?iu)^(?:w|we|po|dla)\\s+","");
        if(s.isEmpty()||QuestionAnswer.normalize(s).equals("moim miescie"))return home;
        return AssistantInfo.city("w "+s,home);
    }
    static boolean isLocal(String city){return QuestionAnswer.normalize(city).matches("lodz|lodzi");}
    static List<Source> lodz(){
        String[][] data={
            {"Ulica Piotrkowska","ulica-piotrkowska","Zabytkowa ulica z kamienicami, restauracjami, kawiarniami i artystycznymi podwórkami."},
            {"Manufaktura","manufaktura","Dawny kompleks fabryczny przekształcony w centrum zakupów, kultury i rozrywki z muzeami i kinem."},
            {"Księży Młyn","ksiezy-mlyn","Historyczne osiedle robotnicze i zabudowania przemysłowe z XIX wieku, obecnie zrewitalizowana okolica spacerowa."},
            {"EC1 Łódź – Miasto Kultury","ec1-lodz-miasto-kultury","Dawna elektrownia z centrum nauki i techniki oraz planetarium."},
            {"Orientarium ZOO Łódź","orientarium-zoo-lodz","Kompleks ogrodu zoologicznego prezentujący zwierzęta z Azji Południowo-Wschodniej."},
            {"Ulica Włókiennicza","ulica-wlokiennicza","Odnowiona ulica z zabytkowymi kamienicami i ciekawą architekturą."},
            {"Muzeum Kinematografii","lodz-filmowa","Muzeum poświęcone historii filmu i łódzkiej kinematografii."}
        };
        List<Source> out=new ArrayList<>();
        for(String[] d:data)out.add(new Source(d[0],"https://lodz.travel/turystyka/co-zobaczyc/"+d[1]+"/",d[2],"Przewodnik • Łódź Travel",d[2],0));
        return out;
    }
    static AssistantInfo.Reply list(List<Source> items){
        if(items.isEmpty())return new AssistantInfo.Reply("Nie znalazłem listy atrakcji w przewodniku. Spróbuj podać nazwę większego miasta.");
        StringJoiner t=new StringJoiner("\n"),s=new StringJoiner(", ");
        for(int i=0;i<items.size();i++){t.add((i+1)+". "+items.get(i).title);s.add(items.get(i).title);}
        return new AssistantInfo.Reply(t.toString(),s.toString(),items);
    }
    static AssistantInfo.Reply guide(String city,boolean online)throws Exception{
        if(isLocal(city))return list(lodz());
        if(!online)return new AssistantInfo.Reply("Dla tej miejscowości potrzebuję internetu. Wbudowany przewodnik po Łodzi działa offline.");
        String api="https://pl.wikivoyage.org/w/api.php?action=parse&prop=text&redirects=1&disableeditsection=1&format=json&formatversion=2&page="+WebEngine.enc(city);
        JSONObject p=new JSONObject(WebEngine.download(api,"ChatekAI/1.4").text).optJSONObject("parse");
        if(p==null)return list(Collections.emptyList());
        String title=p.optString("title",city);
        String url="https://pl.wikivoyage.org/wiki/"+WebEngine.enc(title.replace(' ','_')).replace("+","%20");
        return list(parse(p.optString("text"),url));
    }
    static List<Source> parse(String html,String url){
        Document doc=Jsoup.parse(html,url);List<Source> out=new ArrayList<>();Set<String> seen=new HashSet<>();boolean in=false;String section="";
        for(Element e:doc.select("h2,h3,h4,li,.listing")){
            if(e.tagName().matches("h[234]")){
                if(!e.id().isEmpty())section=e.id();String n=QuestionAnswer.normalize(e.text());if(e.tagName().equals("h2"))in=n.matches("^(warto zobaczyc|zobacz|atrakcje|zabytki|zwiedzanie)( |$).*");
                else if(n.matches("^(warto zobaczyc|zobacz|atrakcje|zabytki|zwiedzanie)( |$).*"))in=true;
                continue;
            }
            if(!in)continue;
            Element name=e.selectFirst(".listing-name, .listing-name a, .fn, b, strong");
            if(name==null)continue;String t=WebEngine.compact(name.text());if(t.length()<3||t.length()>100||!seen.add(QuestionAnswer.normalize(t)))continue;
            String detail=WebEngine.limit(WebEngine.compact(e.text()),700);String anchor=name.id().isEmpty()?e.id():name.id();if(anchor.isEmpty())anchor=section;
            // The city guide is the evidence; use a real anchor if provided by the source.
            String link=anchor.isEmpty()?url:url+"#"+WebEngine.enc(anchor);
            out.add(new Source(t,link,detail,"Przewodnik • Wikipodróże",detail,System.currentTimeMillis()));
            if(out.size()==10)break;
        }
        return out;
    }
    static boolean guideSources(List<Source> items){return !items.isEmpty()&&items.get(0).provider.startsWith("Przewodnik •");}
}
