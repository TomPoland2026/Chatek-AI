package pl.chatek.ai;
import java.util.*;
import org.json.*;

/** Optional offline, constrained second pass. Only used for a clear calculator request
 * that failed in the general decoder. Never overrides a valid calculation. */
final class MathSpeech {
    private static final String[] TERMS=("zero|jeden|jedna|jedno|dwa|dwie|trzy|cztery|pięć|sześć|siedem|osiem|dziewięć|dziesięć|jedenaście|dwanaście|trzynaście|czternaście|piętnaście|szesnaście|siedemnaście|osiemnaście|dziewiętnaście|dwadzieścia|trzydzieści|czterdzieści|pięćdziesiąt|sześćdziesiąt|siedemdziesiąt|osiemdziesiąt|dziewięćdziesiąt|sto|dwieście|trzysta|czterysta|pięćset|sześćset|siedemset|osiemset|dziewięćset|tysiąc|tysiące|tysięcy|milion|miliony|milionów|miliard|miliardy|miliardów|plus|minus|razy|podzielić przez|podzielone przez|dzielone przez|dodać|odjąć|pomnożone przez|przecinek|procent|procentów|procenty|z|od|do potęgi|do kwadratu|do sześcianu|pierwiastek z|oblicz|policz|ile to|ile jest|ile wynosi|otwórz nawias|zamknij nawias|podaj wynik").split("\\|");
    static String grammar(java.util.function.Predicate<String> known){
        LinkedHashSet<String> list=new LinkedHashSet<>();
        for(String term:TERMS){boolean ok=true;for(String w:term.split(" "))if(!known.test(w)){ok=false;break;}if(ok)list.add(term);}
        // Provide transitions as well as a vocabulary. Without number/operator
        // bigrams a constrained decoder may stop after the introductory phrase.
        List<String> numbers=new ArrayList<>();
        for(String term:TERMS){if(term.equals("plus"))break;if(list.contains(term))numbers.add(term);}
        String[] operators={"plus","minus","razy","podzielić przez","podzielone przez","przecinek","do potęgi","procent"};
        String[] prefixes={"oblicz","policz","ile to","ile jest","ile wynosi","pierwiastek z"};
        for(String n:numbers){
            for(String op:operators)if(list.contains(op)){list.add(n+" "+op);list.add(op+" "+n);}
            for(String prefix:prefixes)if(list.contains(prefix))list.add(prefix+" "+n);
        }
        list.add("[unk]");return new JSONArray(list).toString();
    }
    static boolean canTry(String raw){
        String n=HistoryIndex.normalize(raw);
        if(n.length()>180||!n.matches("^(?:oblicz|policz|ile to|ile jest|ile wynosi|podaj wynik)(?: .+)?$"))return false;
        // Don't decode questions about prices or facts as arithmetic.
        if(!n.matches(".*(?:[0-9]|jeden|jedna|dwa|dwie|trzy|cztery|piec|szesc|siedem|osiem|dziewiec|dziesiec|sto|tysiac|milion).*")&&!n.matches("^(oblicz|policz)$"))return false;
        if(n.matches(".*(?:kosztuje|mieszkancow|kilometrow|lat ma|godzina|cena|pogoda|ludnosci|osob|metr|kilogram|gram).*"))return false;
        return !AssistantMath.looksLikeMath(raw);
    }
    static String recover(String ordinary,String json){
        if(!canTry(ordinary))return null;
        try{
            JSONObject result=new JSONObject(json);String text=result.optString("text").trim();
            if(text.isEmpty()||text.contains("[unk]")||!AssistantMath.looksLikeMath(text))return null;
            JSONArray words=result.optJSONArray("result");if(words==null||words.length()<3)return null;
            double sum=0;for(int i=0;i<words.length();i++){double conf=words.getJSONObject(i).optDouble("conf",0);if(!Double.isFinite(conf)||conf<.55)return null;sum+=conf;}
            if(sum/words.length()<.79)return null;
            AssistantMath.calculate(text);return text;
        }catch(Exception e){return null;}
    }
}
