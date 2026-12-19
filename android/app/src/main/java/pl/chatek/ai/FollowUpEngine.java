package pl.chatek.ai;

import java.util.*;

/** Select genuinely new, source-backed information for repeated follow-ups. */
final class FollowUpEngine {
    static final class Detail {
        final String sentence;final Source source;final int score,order;
        Detail(String t,Source s,int score,int order){sentence=t;source=s;this.score=score;this.order=order;}
    }
    static final class Seen {
        final List<String> full=new ArrayList<>(),sentences=new ArrayList<>();
        Seen(List<String> prior){for(String answer:prior){if(answer==null)continue;full.add(QuestionAnswer.normalize(answer));for(String old:QuestionAnswer.passages(answer)){String n=QuestionAnswer.normalize(old);if(n.length()>=50)sentences.add(n);}}}
        boolean contains(String sentence){
            String n=QuestionAnswer.normalize(sentence);if(n.length()<12)return true;
            for(String a:full)if(a.contains(n))return true;
            for(String o:sentences)if(n.contains(o)||o.contains(n))return true;
            return false;
        }
    }
    static boolean alreadyShown(String sentence,List<String> prior){return new Seen(prior).contains(sentence);}
    static List<Detail> candidates(List<Source> sources,String q,String topic,List<String> prior){
        Set<String> terms=QuestionAnswer.terms(q==null?"":q),focus=QuestionAnswer.terms(topic==null?"":topic);
        List<Detail> out=new ArrayList<>();Set<String> seen=new HashSet<>();int sourceIndex=0,order=0;Seen shown=new Seen(prior);
        for(Source s:sources){
            if(s==null||s.provider.contains("brak tłumaczenia"))continue;if(sourceIndex>=18)break;
            String content=s.content.isEmpty()?s.snippet:s.content;if(s.provider.contains("rekord encyklopedyczny")&&shown.full.stream().anyMatch(a->a.contains(QuestionAnswer.normalize(s.title)))){sourceIndex++;continue;}
            int subject=QuestionAnswer.overlap(s.title,terms),titleFocus=QuestionAnswer.overlap(s.title,focus);
            boolean trustedTopic=s.provider.startsWith("Wikipedia •")||EnglishWiki.isTranslated(s)||s.provider.startsWith("Wikipedia PL • rekord")||s.provider.startsWith("Przewodnik •");
            for(String p:QuestionAnswer.passages(content)){
                int seq=order++;String normalized=QuestionAnswer.normalize(p);
                if(p.length()<36||!seen.add(normalized)||shown.contains(p))continue;
                int body=QuestionAnswer.overlap(p,terms),focusBody=QuestionAnswer.overlap(p,focus);
                if(!focus.isEmpty()&&focusBody==0&&titleFocus==0)continue;
                if(focus.isEmpty()&&!terms.isEmpty()&&body==0&&subject==0&&!trustedTopic)continue;
                if(focus.isEmpty()&&!terms.isEmpty()&&body==0&&subject==0&&sourceIndex>0&&!s.provider.startsWith("Wikipedia •")&&!s.provider.startsWith("Przewodnik •"))continue;
                int score=body*4+Math.min(subject,16)*2+focusBody*8+titleFocus*4+(s.content.isEmpty()?0:4)+(sourceIndex==0?6:0);
                if(q!=null&&HistoryResearch.broad(q)&&s.provider.contains("historia rozszerzona"))score=120;
                out.add(new Detail(p,s,score,seq));
            }sourceIndex++;
        }
        out.sort(Comparator.comparingInt((Detail d)->d.score).reversed().thenComparingInt(d->d.order));
        return out;
    }
    static boolean hasMore(List<Source> sources,String q,List<String> prior){return !candidates(sources,q,"",prior).isEmpty();}
    static AssistantInfo.Reply more(List<Source> sources,String q,String topic,List<String> prior,boolean offline){
        List<Detail> selected=candidates(sources,q,topic,prior);
        if(selected.isEmpty())return null;
        List<String> fresh=new ArrayList<>();List<Source> refs=new ArrayList<>();int chars=0;
        for(Detail d:selected){
            if(fresh.size()>=4||chars+d.sentence.length()>2000)break;
            if(alreadyShown(d.sentence,fresh))continue;
            fresh.add(d.sentence);chars+=d.sentence.length();
            if(refs.stream().noneMatch(s->s.url.equals(d.source.url)))refs.add(d.source);
        }
        if(fresh.isEmpty())return null;
        String body=String.join("\n\n",fresh);
        // Preserve the complete topic source set for the next "więcej".
        return new AssistantInfo.Reply((offline?"Z zapisanych źródeł:\n":"")+body,SpeechText.spoken(body),sources);
    }
}
