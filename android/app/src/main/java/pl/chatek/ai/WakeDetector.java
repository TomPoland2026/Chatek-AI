package pl.chatek.ai;

import org.json.*;
import java.util.*;

/** Narrow, offline second-pass recognition for short standalone calls.
 * General transcription remains authoritative for questions. */
final class WakeDetector {
    static final int QUESTION_MS=20000;
    static final int MIN_QUESTION_SECONDS=5,MAX_QUESTION_SECONDS=120;
    static int clampQuestionSeconds(int seconds){return Math.max(MIN_QUESTION_SECONDS,Math.min(MAX_QUESTION_SECONDS,seconds));}
    static int questionMillis(int seconds){return clampQuestionSeconds(seconds)*1000;}
    static final int MAX_FOCUSED_MS=2850;
    private static final String[] GREETINGS={"hej","halo","cześć","witaj","ok","siema"};
    private final String name,aliases;
    private final List<String> speechOnly,forms;
    WakeDetector(String name,String aliases){
        this.name=name;this.aliases=aliases;
        LinkedHashSet<String> extras=new LinkedHashSet<>();
        String normalized=HistoryIndex.normalize(name);
        // Verified vocabulary entries in the bundled model; rare spoken spelling corrections.
        if(normalized.equals("busia"))Collections.addAll(extras,"buzie","buzi","busie","bozia","bozie");
        if(normalized.equals("chatek")||normalized.equals("chatek ai"))Collections.addAll(extras,"chatka","chatkę","czad ek","czat ku","czat e k");
        if(normalized.equals("jarvis"))Collections.addAll(extras,"jar wisi","jar visa");
        speechOnly=new ArrayList<>(extras);
        LinkedHashSet<String> list=new LinkedHashSet<>();
        if(name!=null&&!name.trim().isEmpty())list.add(name);
        list.addAll(WakeNames.variants(name));
        list.addAll(WakePhrase.variants(name,aliases));
        for(String a:WakePhrase.normalizeAliases(aliases).split(", "))if(!a.isEmpty())list.add(a);
        list.addAll(extras);
        forms=new ArrayList<>();
        for(String value:list){String cleaned=value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]+"," ").replaceAll("\\s+"," ").trim();if(!cleaned.isEmpty())forms.add(cleaned);}
    }
    WakePhrase.Match speechMatch(String phrase){
        WakePhrase.Match match=WakePhrase.parse(phrase,name,aliases);
        if(match.found)return match;
        return WakePhrase.parse(phrase,name,String.join(", ",speechOnly));
    }
    boolean isStandalone(String phrase){
        WakePhrase.Match m=speechMatch(phrase);
        if(m.found&&m.question.isEmpty())return true;
        String n=withoutGreeting(phrase);
        for(String a:speechOnly)if(n.equals(HistoryIndex.normalize(a)))return true;
        return false;
    }
    String grammar(){return grammar(w->true);}
    String grammar(java.util.function.Predicate<String> known){
        LinkedHashSet<String> terms=new LinkedHashSet<>();
        for(String form:forms){
            boolean supported=true;
            for(String w:form.split(" "))if(!known.test(w)){supported=false;break;}
            if(!supported)continue;
            terms.add(form);
            for(String greeting:GREETINGS)if(known.test(greeting))terms.add(greeting+" "+form);
        }
        if(terms.isEmpty())return null;
        // Crucial: unknown speech is allowed; do not constrain every sound to a wake word.
        terms.add("[unk]");
        return new JSONArray(terms).toString();
    }
    private static String withoutGreeting(String phrase){
        String n=HistoryIndex.normalize(phrase);
        for(String g:GREETINGS){String a=HistoryIndex.normalize(g)+" ";if(n.startsWith(a))return n.substring(a.length());}
        return n;
    }
    private static int edits(String a,String b){
        int[] row=new int[b.length()+1];for(int j=0;j<row.length;j++)row[j]=j;
        for(int i=1;i<=a.length();i++){int prev=row[0];row[0]=i;for(int j=1;j<row.length;j++){int old=row[j];row[j]=Math.min(Math.min(row[j]+1,row[j-1]+1),prev+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=old;}}
        return row[b.length()];
    }
    private boolean plausible(String general){
        String raw=withoutGreeting(general);
        if(raw.isEmpty())return true;
        if(raw.split(" ").length>3)return false;
        String a=WakePhrase.phonetic(raw);
        for(String form:forms){
            String b=WakePhrase.phonetic(form);
            if(a.equals(b))return true;
            if(a.length()>=4&&b.length()>=4&&edits(a,b)<=1)return true;
        }
        return false;
    }
    /** Minimum confidence of the non-greeting words from open-vocabulary ASR.
     * Missing word metadata is treated conservatively, except truly empty text. */
    static double ordinaryConfidence(String json,String general){
        if(HistoryIndex.normalize(general).isEmpty())return 0;
        try{
            JSONArray words=new JSONObject(json).optJSONArray("result");if(words==null||words.length()==0)return 1;
            double minimum=1;boolean found=false;
            for(int i=0;i<words.length();i++){JSONObject w=words.getJSONObject(i);String token=HistoryIndex.normalize(w.optString("word"));if(i==0){boolean hello=false;for(String g:GREETINGS)if(token.equals(HistoryIndex.normalize(g)))hello=true;if(hello)continue;}double conf=w.optDouble("conf",1);if(Double.isFinite(conf)){minimum=Math.min(minimum,conf);found=true;}}
            return found?minimum:1;
        }catch(Exception e){return 1;}
    }
    private boolean specificConfusion(String general,double ordinary){
        String n=withoutGreeting(general),selected=HistoryIndex.normalize(name);
        if(selected.equals("busia"))return (n.equals("usa")&&ordinary<.60)||n.equals("uslug")||n.equals("busha")&&ordinary<.80||n.equals("burza")&&ordinary<.60;
        if(selected.equals("chatek")||selected.equals("chatek ai"))return (n.equals("kate")||n.equals("ciotek"))&&ordinary<.85;
        if(selected.equals("luna"))return n.equals("zl a")&&ordinary<.80||n.equals("a")&&!HistoryIndex.normalize(general).equals(n)&&ordinary<.85;
        return false;
    }
    private boolean weakShort(String general,double ordinary){
        String n=withoutGreeting(general);return !n.isEmpty()&&n.split(" ").length<=2&&ordinary<.62;
    }
    boolean canTryFocused(String general,long spanMs,int soundFrames){return canTryFocused(general,1,spanMs,soundFrames);}
    boolean canTryFocused(String general,double ordinary,long spanMs,int soundFrames){
        return spanMs>0&&spanMs<=MAX_FOCUSED_MS&&soundFrames>=2&&(plausible(general)||specificConfusion(general,ordinary)||weakShort(general,ordinary));
    }
    boolean acceptFocused(String general,String json,long spanMs,int soundFrames){return acceptFocused(general,1,json,spanMs,soundFrames);}
    boolean acceptFocused(String general,double ordinary,String json,long spanMs,int soundFrames){
        if(!canTryFocused(general,ordinary,spanMs,soundFrames))return false;
        try{
            JSONObject result=new JSONObject(json);
            String text=result.optString("text","").trim();
            if(text.isEmpty()||text.contains("[unk]")||!isStandalone(text))return false;
            JSONArray words=result.optJSONArray("result");
            if(words==null||words.length()==0)return false;
            String selected=HistoryIndex.normalize(name),normal=withoutGreeting(general),restricted=withoutGreeting(text);
            boolean supportedConfusion=specificConfusion(general,ordinary);
            // The common "USA" mis-transcription may only be recovered if the ordinary
            // decoder was uncertain and the focused decoder heard a verified Busia variant.
            boolean usa=selected.equals("busia")&&normal.equals("usa")&&ordinary<.60&&(restricted.equals("busza")||restricted.equals("buzia"));
            boolean uslug=selected.equals("busia")&&normal.equals("uslug");
            if(uslug&&!(restricted.equals("busza")||restricted.equals("buzia")))return false;
            double minimumWord=usa?.54:.60;
            double sum=0;for(int i=0;i<words.length();i++){JSONObject w=words.getJSONObject(i);double confidence=w.optDouble("conf",0);if(!Double.isFinite(confidence)||confidence<minimumWord)return false;sum+=confidence;}
            double duration=words.getJSONObject(words.length()-1).optDouble("end",0)-words.getJSONObject(0).optDouble("start",0);
            if(duration<.13||duration>2.65)return false;
            if(usa)return duration>=.25&&duration<=.95&&sum/words.length()>=.55;
            if(uslug)return duration>=.20&&duration<=.95&&sum/words.length()>=.73;
            double threshold=normal.isEmpty()?.85:supportedConfusion?.74:plausible(general)?(ordinary<.83?.68:.75):.86;
            return sum/words.length()>=threshold;
        }catch(Exception e){return false;}
    }
    /** First pass may miss the name but correctly recognize the question after it.
     * Only rescore short, sound-alike prefixes; never activate for arbitrary words. */
    private int prefixLength(String text,double ordinary){
        String n=HistoryIndex.normalize(text);String[] parts=n.split(" ");
        int skip=0;for(String g:GREETINGS)if(parts.length>1&&parts[0].equals(HistoryIndex.normalize(g)))skip=1;
        for(int count=Math.min(3,parts.length-skip-1);count>=1;count--){
            String prefix=String.join(" ",Arrays.copyOfRange(parts,0,skip+count));
            String selected=HistoryIndex.normalize(name),front=withoutGreeting(prefix);
            boolean commonChatek=(selected.equals("chatek")||selected.equals("chatek ai"))&&(front.equals("kate")||front.equals("czapki")||front.equals("ciotek"));
            if((plausible(prefix)&&ordinary<.90)||specificConfusion(prefix,ordinary)||commonChatek)return skip+count;
        }
        return 0;
    }
    boolean canTryInline(String general,double ordinary){
        String n=HistoryIndex.normalize(general);
        // Only a short beginning is decoded; long ambient transcriptions
        // and empty text still use the ordinary standalone check.
        return n.split(" ").length>=2&&n.split(" ").length<=35;
    }
    WakePhrase.Match recoverInline(String general,double ordinary,String focusedJson){
        int count=prefixLength(general,ordinary);
        if(!canTryInline(general,ordinary))return new WakePhrase.Match(false,general);
        try{
            JSONObject result=new JSONObject(focusedJson);JSONArray words=result.optJSONArray("result");
            if(words==null||words.length()==0)return new WakePhrase.Match(false,general);
            StringBuilder first=new StringBuilder();int n=0;double sum=0,start=0,end=0;
            for(int i=0;i<Math.min(4,words.length());i++){
                JSONObject w=words.getJSONObject(i);String token=w.optString("word");
                if(token.contains("[unk]"))break;
                double confidence=w.optDouble("conf",0);
                if(confidence<.60||!Double.isFinite(confidence))break;
                if(i==0)start=w.optDouble("start",0);
                if(first.length()>0)first.append(' ');first.append(token);sum+=confidence;n++;end=w.optDouble("end",0);
                if(isStandalone(first.toString())&&start<.65&&end-start>=.18&&end-start<=1.8){
                    double mean=sum/n;
                    if(count>0&&mean>=(ordinary>=.90?.96:.77)){
                        WakePhrase.Match m=WakePhrase.extract(general,count);
                        if(m.question.length()>=2)return m;
                    }
                    // Strong independent evidence but no safe word boundary:
                    // wake with a prompt instead of submitting unrelated speech.
                    String recognized=withoutGreeting(first.toString());
                    String selected=HistoryIndex.normalize(name);
                    boolean canonical=recognized.equals(selected)||recognized.equals("buzia")&&selected.equals("busia")||recognized.equals("chatek")&&selected.equals("chatek ai");
                    if(canonical&&mean>=.98)return new WakePhrase.Match(true,"");
                }
            }
        }catch(Exception ignored){}
        return new WakePhrase.Match(false,general);
    }
    static boolean commandUncertain(String generalJson,String question){
        try{
            JSONArray a=new JSONObject(generalJson).optJSONArray("result");
            int count=HistoryIndex.normalize(question).split(" ").length;
            if(a==null||a.length()<count||count==0)return false;
            double sum=0,min=1;for(int i=a.length()-count;i<a.length();i++){double c=a.getJSONObject(i).optDouble("conf",1);sum+=c;min=Math.min(min,c);}
            // Do not execute a virtually unintelligible remainder after an identified name.
            return sum/count<.63||count<=3&&min<.50;
        }catch(Exception ignored){return false;}
    }
    static double prefixConfidence(String json,String general){
        try{
            JSONArray words=new JSONObject(json).optJSONArray("result");
            if(words==null||words.length()==0)return 1;
            JSONObject first=words.getJSONObject(0);
            for(String g:GREETINGS)if(HistoryIndex.normalize(first.optString("word")).equals(HistoryIndex.normalize(g))&&words.length()>1)return words.getJSONObject(1).optDouble("conf",1);
            return first.optDouble("conf",1);
        }catch(Exception e){return 1;}
    }
    /** Preserve first samples of an utterance, not just its tail. */
    static final class PrefixAudio {
        private final short[] data;private int size;
        PrefixAudio(int capacity){data=new short[capacity];}
        void add(short[] pcm,int count){int n=Math.min(Math.min(count,pcm.length),data.length-size);if(n>0){System.arraycopy(pcm,0,data,size,n);size+=n;}}
        short[] snapshot(){return Arrays.copyOf(data,size);}
        void clear(){size=0;}
    }
    static boolean forceEndpoint(long now,long start,long lastSound,long lastEvidence,int silenceMs,boolean waitingForName,boolean namePartial){
        if(start<=0)return false;
        if(now-start>=15000)return true;
        long last=Math.max(lastSound,lastEvidence);
        int delay=waitingForName?Math.min(silenceMs,750):silenceMs;
        if(last>0&&now-last>=delay)return true;
        // A short, stable recognized name may be masked by steady noise in the energy detector.
        return waitingForName&&namePartial&&lastEvidence>0&&now-lastEvidence>=1400;
    }
    static boolean windowAllows(long deadline,long now,long utteranceStart){
        return deadline>0&&(now<=deadline||utteranceStart>0&&utteranceStart<=deadline&&now<=deadline+15000);
    }
    /** Retain only the most recent 3.5 seconds of PCM (in memory, never saved). */
    static final class AudioWindow {
        private final short[] ring;
        private int size,next;
        AudioWindow(int capacity){ring=new short[capacity];}
        void add(short[] pcm,int count){for(int i=0;i<Math.min(pcm.length,count);i++){ring[next]=pcm[i];next=(next+1)%ring.length;if(size<ring.length)size++;}}
        short[] snapshot(){short[] out=new short[size];int start=(next-size+ring.length)%ring.length;int n=Math.min(size,ring.length-start);System.arraycopy(ring,start,out,0,n);if(size>n)System.arraycopy(ring,0,out,n,size-n);return out;}
        void clear(){size=0;next=0;}
    }
}
