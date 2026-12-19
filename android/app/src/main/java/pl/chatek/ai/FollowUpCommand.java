package pl.chatek.ai;

import java.util.regex.*;

/** Narrow command grammar for follow-ups. Never treats arbitrary speech as a new query after TTS. */
final class FollowUpCommand {
    static final class Request {
        final String topic;final int position;
        Request(String t,int p){topic=t;position=p;}
    }
    static final String PREFIX="(?:(?:a|no|to) )?(?:(?:prosze|mozesz|czy mozesz|chce|chcialbym|chcialabym) )?";
    static Request parse(String raw){
        String k=HistoryIndex.normalize(raw);
        if(k.isEmpty()||k.equals("wiecej wiadomosci"))return null;
        int idx=AssistantInfo.moreIndex(raw);if(idx>=0&&k.matches("^(?:wiecej o|rozwin|przeczytaj) (?:pierwszej|pierwszy|drugiej|drugi|trzeciej|trzeci|czwartej|czwarty|piatej|piaty|[1-5])(?: pozycj[a-z]*| punkt[a-z]*| zrodl[a-z]*)?$"))return new Request("",idx);
        String action="(?:(?:opowiedz|opowiedziec|powiedz|powiedziec|wiedziec|podaj|podac|daj|dac|przekaz|przekazac|znajdz|znalezc|wyszukaj|wyszukac|przeczytaj|przeczytac|czytaj|czytac|pokaz|pokazac) (?:mi )?(?:cos )?)?";
        String more="(?:jeszcze )?(?:wiecej|cos wiecej|troche wiecej|duzo wiecej)(?: informacji| szczegolow| faktow| danych)?";
        if(k.matches("^"+PREFIX+"(?:"+action+more+"(?: (?:na ten temat|o tym|o tym temacie|o tym wiecej|na temat tego))?|rozwin(?:ac)?(?: odpowiedz| temat| to)?|kontynuuj(?: odpowiedz| temat)?|czytaj dalej|opowiedz dalej|powiedz dalej|podaj szczegoly|szczegoly|co jeszcze|jeszcze cos|dalej opowiadaj|masz (?:cos )?wiecej(?: informacji)?)(?: prosze)?$"))return new Request("",-1);
        Matcher m=Pattern.compile("^"+PREFIX+action+more+" (?:o|na temat|dotyczacych) (.+)$").matcher(k);
        if(m.matches()){
            String topic=m.group(1).trim();
            if(topic.matches("^(?:tym|tego|tego tematu|tym temacie|ten temat|tego samego)$"))return new Request("",-1);
            // Recover original Polish spelling after the matched number of words.
            int wordsBefore=k.substring(0,m.start(1)).trim().split(" ").length;
            java.util.regex.Matcher original=Pattern.compile("[\\p{L}\\p{N}]+").matcher(raw);int end=0;
            while(wordsBefore-->0&&original.find())end=original.end();
            String originalTopic=raw.substring(end).replaceFirst("^[\\s,.:;!?–—-]+","").replaceAll("[?!.]+$","").trim();
            return new Request(originalTopic.isEmpty()?topic:originalTopic,-1);
        }
        if(k.matches("^(?:przeczytaj|czytaj) zapisana tresc$"))return new Request("",-1);
        return null;
    }
    static boolean accepts(String raw){return parse(raw)!=null||HistoryIndex.normalize(raw).equals("wiecej wiadomosci");}
}
