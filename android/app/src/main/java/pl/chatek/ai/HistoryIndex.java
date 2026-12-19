package pl.chatek.ai;
import java.text.Normalizer;
import java.util.*;

/** Accent-insensitive index for local messages, questions and sources. */
final class HistoryIndex {
    static String normalize(String s){return Normalizer.normalize(s==null?"":s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l').replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
    static List<String> words(String query){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(String word:normalize(query).split(" "))if(!word.isEmpty()&&out.size()<16)out.add(word);
        return new ArrayList<>(out);
    }
    static boolean matches(String index,String query){String normalized=normalize(index);for(String w:words(query))if(!normalized.contains(w))return false;return true;}
    static String command(String input){
        String n=normalize(input);
        if(n.equals("historia rozmow")||n.equals("pokaz historie rozmow")||n.equals("pokaz cala historie rozmow")||n.equals("historia czatu")||n.equals("pokaz historie czatu"))return "";
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("^(?:szukaj|wyszukaj|znajdz|przeszukaj) (?:w (?:calej )?historii(?: rozmow| czatu)?|(?:calej )?historie(?: rozmow| czatu))(?: (.*))?$").matcher(n);
        if(m.matches()) return m.group(1)==null?"":m.group(1);
        return null;
    }
}
