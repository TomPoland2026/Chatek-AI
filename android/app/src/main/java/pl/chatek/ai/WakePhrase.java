package pl.chatek.ai;

import java.util.*;
import java.util.regex.*;

/** Match the configured wake word, user-trained spellings and conservative pronunciation variants. */
final class WakePhrase {
    static final class Match {
        final boolean found; final String question;
        Match(boolean found,String question){this.found=found;this.question=question;}
    }
    static String normalizeAliases(String raw){
        LinkedHashMap<String,String> values=new LinkedHashMap<>();
        if(raw!=null)for(String a:raw.split("[,;\n]+")){
            String name=a.trim(),key=HistoryIndex.normalize(name);
            if(key.length()>=2&&key.length()<=80&&values.size()<12)values.putIfAbsent(key,name);
        }
        return String.join(", ",values.values());
    }
    static String addAlias(String aliases,String heard){
        return normalizeAliases((aliases==null?"":aliases)+", "+(heard==null?"":heard));
    }
    static List<String> variants(String name,String aliases){
        String hot=HistoryIndex.normalize(name);if(hot.isEmpty())hot="chatek";
        LinkedHashSet<String> names=new LinkedHashSet<>();names.add(hot);
        for(String alias:WakeNames.variants(hot)){String n=HistoryIndex.normalize(alias);if(!n.isEmpty())names.add(n);}
        for(String a:normalizeAliases(aliases).split(", ")){String n=HistoryIndex.normalize(a);if(!n.isEmpty())names.add(n);}
        List<String> out=new ArrayList<>(names);
        // Longest aliases first, so a phrase like "Hej Busia AI" is consumed completely.
        out.sort(Comparator.comparingInt((String s)->s.split(" ").length).thenComparingInt(String::length).reversed());
        return out;
    }
    static String phonetic(String name){
        return HistoryIndex.normalize(name).replace("rz","z").replace("ch","h").replace("ph","f").replace('v','w').replace('ó','u').replace(" ","");
    }
    static Match parse(String spoken,String name){return parse(spoken,name,"");}
    static Match parse(String spoken,String name,String aliases){
        String original=spoken==null?"":spoken.trim();
        String normalized=HistoryIndex.normalize(original);if(normalized.isEmpty())return new Match(false,original);
        List<String> names=variants(name,aliases);String[] parts=normalized.split(" ");int skip=0;
        if(parts.length>1&&(parts[0].equals("hej")||parts[0].equals("halo")||parts[0].equals("ok")||parts[0].equals("hey")||parts[0].equals("czesc")||parts[0].equals("witaj")||parts[0].equals("siema")))skip++;
        String tail=String.join(" ",Arrays.copyOfRange(parts,skip,parts.length));
        for(String candidate:names){
            if(tail.equals(candidate)||tail.startsWith(candidate+" "))return extract(original,skip+candidate.split(" ").length);
        }
        // Only phonetic equivalents (not arbitrary edit distance) at the beginning.
        for(String candidate:names){
            String sound=phonetic(candidate);if(sound.length()<4)continue;
            int wordCount=candidate.split(" ").length;
            for(int count=Math.max(1,wordCount-1);count<=Math.min(parts.length-skip,wordCount+1);count++){
                String front=String.join(" ",Arrays.copyOfRange(parts,skip,skip+count));
                if(sound.equals(phonetic(front)))return extract(original,skip+count);
            }
        }
        return new Match(false,original);
    }
    static Match extract(String original,int consume){
        Matcher m=Pattern.compile("[\\p{L}\\p{N}]+").matcher(original);int end=0;
        while(consume-->0&&m.find())end=m.end();
        return new Match(true,original.substring(end).replaceFirst("^[\\s,.:;!?–—-]+","").trim());
    }
}
