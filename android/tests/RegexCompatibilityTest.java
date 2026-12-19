package pl.chatek.ai;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
public class RegexCompatibilityTest {
    static int checks=0;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    public static void main(String[] args)throws Exception{
        for(String q:new String[]{"Co nowego w Polsce?","Jaka jest pogoda w Łodzi?","Jak powstała Łódź?","Co to jest procent?","Ile to kosztuje?","Czy wzrost o 50% jest duży?","Wydarzenia w Warszawie","Zadaj pytanie o rok 2026 2027","Film i radio","plany na 2027-01-02","Z czego wynika 2/3?"}){
            check(!AssistantMath.looksLikeMath(q)&&!AssistantMath.explicitCalculation(q),"ordinary query passed: "+q);
        }
        check(AssistantMath.looksLikeMath("pięć plus sześć"),"Polish calculation");
        check(AssistantMath.calculate("dwa razy pięć")==10,"accented final word");
        check(AssistantMath.calculate("sto dziewięćdziesiąt pięć minus sześć")==189,"compound Polish");
        check(AssistantMath.calculate("DZIEWIĘĆ PODZIELIĆ PRZEZ TRZY")==3,"uppercase accented");
        check(AssistantMath.calculate("dwa przecinek pięć razy cztery")==10,"spoken decimal");
        check(AssistantMath.calculate("dwadzieścia procent z sto pięćdziesiąt")==30,"spoken percent");
        check(AssistantMath.spokenConversion("przelicz 5 kg na g").equals("5 kg = 5000 g"),"converter");
        check(AssistantInfo.city("pogoda na dziś","Łódź").equals("Łódź"),"accented day suffix");
        check(AssistantInfo.city("POGODA we WROCŁAWIU","Łódź").equals("Wrocław"),"upper-case city");
        check(AssistantInfo.newsTopic("WIADOMOŚCI ZE ŚWIATA").equals("Świat"),"upper-case news");
        List<Pattern> patterns=Arrays.asList(AssistantMath.POLISH_NUMBER,AssistantMath.PREFIX,AssistantMath.DIVIDE,AssistantMath.TIMES,AssistantMath.ADD,AssistantMath.SUBTRACT,AssistantMath.CANDIDATE,AssistantMath.PERCENT_OF,AssistantMath.AMBIGUOUS,AssistantMath.DECIMAL_WORD,AssistantMath.PERCENT_WORD);
        for(Pattern p:patterns)check(!p.pattern().matches(".*\\(\\?[a-zA-Z]*U.*"),"no incompatible Java-only inline flag");
        if(args.length>0){List<String> lines=new ArrayList<>();for(Pattern p:patterns)lines.add(p.pattern());Files.write(Path.of(args[0]),lines);}
        System.out.println("OK: "+checks+" regex and routing regression checks");
    }
}
