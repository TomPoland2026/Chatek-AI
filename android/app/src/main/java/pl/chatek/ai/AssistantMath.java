package pl.chatek.ai;
import java.util.*;
import java.util.regex.*;
import java.math.*;
import java.text.Normalizer;

final class AssistantMath {
    static String fmt(double v){
        if(!Double.isFinite(v))throw new IllegalArgumentException("Wynik poza zakresem");
        if(v==0)return "0";
        BigDecimal b=BigDecimal.valueOf(v).round(new MathContext(12)).stripTrailingZeros();
        return (Math.abs(v)>=1e18||Math.abs(v)<1e-10?b.toString():b.toPlainString()).replace('.',',');
    }
    private static final String EDGE_L="(?<![\\p{L}\\p{M}\\p{N}_])",EDGE_R="(?![\\p{L}\\p{M}\\p{N}_])";
    private static final String[] SMALL={"zero","jeden","dwa","trzy","cztery","piec","szesc","siedem","osiem","dziewiec","dziesiec","jedenascie","dwanascie","trzynascie","czternascie","pietnascie","szesnascie","siedemnascie","osiemnascie","dziewietnascie"};
    private static final String[] TENS={"dwadziescia","trzydziesci","czterdziesci","piecdziesiat","szescdziesiat","siedemdziesiat","osiemdziesiat","dziewiecdziesiat"};
    private static final String[] HUNDREDS={"sto","dwiescie","trzysta","czterysta","piecset","szescset","siedemset","osiemset","dziewiecset"};
    private static final Map<String,Long> NUM=new HashMap<>(),SCALE=new HashMap<>();
    static {
        for(int i=0;i<SMALL.length;i++)NUM.put(SMALL[i],(long)i);
        for(int i=0;i<TENS.length;i++)NUM.put(TENS[i],(i+2)*10L);
        for(int i=0;i<HUNDREDS.length;i++)NUM.put(HUNDREDS[i],(i+1)*100L);
        NUM.put("jedna",1L);NUM.put("jedno",1L);NUM.put("dwie",2L);
        String[] cases={"zera","jednego","dwoch","trzech","czterech","pieciu","szesciu","siedmiu","osmiu","dziewieciu","dziesieciu","jedenastu","dwunastu","trzynastu","czternastu","pietnastu","szesnastu","siedemnastu","osiemnastu","dziewietnastu"};
        for(int i=0;i<cases.length;i++)NUM.put(cases[i],(long)i);
        String[] tensCases={"dwudziestu","trzydziestu","czterdziestu","piecdziesieciu","szescdziesieciu","siedemdziesieciu","osiemdziesieciu","dziewiecdziesieciu"};
        for(int i=0;i<tensCases.length;i++)NUM.put(tensCases[i],(i+2)*10L);
        NUM.put("dwiema",2L);NUM.put("trzema",3L);NUM.put("czterema",4L);NUM.put("stu",100L);

        for(String a:new String[]{"tysiac","tysiace","tysiecy"})SCALE.put(a,1000L);
        for(String a:new String[]{"milion","miliony","milionow"})SCALE.put(a,1000000L);
        for(String a:new String[]{"miliard","miliardy","miliardow"})SCALE.put(a,1000000000L);
    }
    private static String word(String regex){return EDGE_L+"(?:"+regex+")"+EDGE_R;}
    private static final String NUMBER_TOKEN;
    static {List<String> parts=new ArrayList<>(NUM.keySet());parts.addAll(SCALE.keySet());parts.sort(Comparator.comparingInt(String::length).reversed());NUMBER_TOKEN="(?:"+String.join("|",parts)+")";}
    static final Pattern POLISH_NUMBER=Pattern.compile(word(NUMBER_TOKEN+"(?:\\s+"+NUMBER_TOKEN+")*"));
    static final Pattern PREFIX=Pattern.compile("^(?:oblicz|policz|wylicz|kalkulator|ile to|ile jest|ile wynosi|jaki jest wynik(?: dzialania)?|podaj wynik(?: dzialania)?)\\s*[:=]?\\s+");
    static final Pattern DIVIDE=Pattern.compile(word("podzielone\\s+przez|podzielony\\s+przez|podzielona\\s+przez|podzielic(?:\\s+przez)?|podziel(?:\\s+przez)?|dzielone\\s+przez|dziel\\s+przez|na\\s+podzielone"));
    static final Pattern TIMES=Pattern.compile(word("razy|pomnozony\\s+przez|pomnozona\\s+przez|pomnozone\\s+przez|pomnoz\\s+przez|pomnozyc\\s+przez"));
    static final Pattern ADD=Pattern.compile(word("plus|dodac|dodaj"));
    static final Pattern SUBTRACT=Pattern.compile(word("minus|odjac|odejmij"));
    static final Pattern CANDIDATE=Pattern.compile("[+*/^%×÷−√]|[0-9]\\s*-\\s*[0-9]|"+word("plus|minus|razy|podzielic|podziel|podzielone|podzielony|podzielona|dzielone|procent(?:y|ow)?|oblicz|policz|wylicz|pierwiastek|kwadrat|szescian|potegi|pomnozone|pomnozony|pomnozona|dodac|odjac|pomnozyc|pomnoz|rabat|znizka|podwyzka|x"));
    private static final String VALUE="-?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)";
    static final Pattern PERCENT_OF=Pattern.compile("^("+VALUE+")\\s*(?:%|procent(?:y|ow)?)\\s*(?:z|od)\\s*("+VALUE+")$");
    static final Pattern AMBIGUOUS=Pattern.compile("[0-9]\\s+[0-9]");
    static final Pattern DECIMAL_WORD=Pattern.compile(word("przecinek|kropka"));
    static final Pattern PERCENT_WORD=Pattern.compile(word("procent(?:y|ow)?"));
    private static String normalized(String raw){return Normalizer.normalize(raw==null?"":raw.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l').replace('\u00a0',' ').replace('\u202f',' ').trim();}
    private static long integerWords(String words){
        long total=0,part=0,lastScale=Long.MAX_VALUE,previous=1000;
        for(String w:words.split("\\s+")){
            if(SCALE.containsKey(w)){long scale=SCALE.get(w);if(scale>=lastScale)throw new IllegalArgumentException("Niejednoznaczna liczba");total+=(part==0?1:part)*scale;part=0;lastScale=scale;previous=1000;continue;}
            long v=NUM.get(w);
            // Each sub-thousand group has descending hundreds, tens, units.
            if(previous<10||previous<20&&previous>=10||v>=previous||v==0&&part!=0||previous<100&&v>=10)throw new IllegalArgumentException("Niejednoznaczna liczba — podaj cyfry");
            part+=v;previous=v;
        }
        return total+part;
    }
    private static String decimals(String words){
        String[] parts=words.split("\\s+");StringBuilder digits=new StringBuilder();boolean all=true;
        for(String w:parts){Long v=NUM.get(w);if(v==null||v>9){all=false;break;}digits.append(v);}
        return all?digits.toString():Long.toString(integerWords(words));
    }
    /** Keep punctuation and non-number words so ordinary questions never become calculations. */
    static String numbers(String raw){
        String s=normalized(raw).replace(',','.');
        Matcher frac=Pattern.compile(word("(?:przecinek|kropka)")+"\\s+("+NUMBER_TOKEN+"(?:\\s+"+NUMBER_TOKEN+")*)").matcher(s);
        StringBuffer f=new StringBuffer();while(frac.find())frac.appendReplacement(f,Matcher.quoteReplacement("."+decimals(frac.group(1))));frac.appendTail(f);s=f.toString();
        Matcher m=POLISH_NUMBER.matcher(s);StringBuffer out=new StringBuffer();
        while(m.find())m.appendReplacement(out,Long.toString(integerWords(m.group())));m.appendTail(out);
        s=out.toString().replaceAll("(?<=\\d)\\s*\\.\\s*(?=\\d)",".");
        s=s.replaceAll("(?<=\\d)\\s+(?:i\\s+)?pol"+EDGE_R,".5");
        // Accept spaces used as thousands grouping, not arbitrary adjacent numbers.
        Matcher groups=Pattern.compile("(?<![0-9.])([0-9]{1,3}(?: [0-9]{3})+)(?![0-9])").matcher(s);out=new StringBuffer();
        while(groups.find())groups.appendReplacement(out,groups.group(1).replace(" ",""));groups.appendTail(out);return out.toString();
    }
    static String expression(String raw){
        String s=PREFIX.matcher(normalized(raw)).replaceFirst("").replaceAll("[?!=]+$","").trim().replace('×','*').replace('÷','/').replace('−','-').replace('–','-').replace('√','r');
        s=numbers(s);
        s=DIVIDE.matcher(s).replaceAll("/");s=TIMES.matcher(s).replaceAll("*");s=ADD.matcher(s).replaceAll("+");s=SUBTRACT.matcher(s).replaceAll("-");
        s=s.replaceAll(word("otworz nawias|nawias otwarty"),"(").replaceAll(word("zamknij nawias|nawias zamkniety"),")");
        s=s.replaceAll(word("do kwadratu"),"^2").replaceAll(word("do szescianu"),"^3").replaceAll(word("do potegi"),"^");
        s=s.replaceAll(word("pierwiastek(?: kwadratowy)? z"),"r").replaceAll("^kwadrat(?: liczby)?\\s+("+VALUE+")$","($1)^2").replaceAll("(?<=\\d)\\s*[xX]\\s*(?=[0-9(])","*");
        s=s.replaceAll(word("reszta z dzielenia"),"").replaceAll(word("modulo|mod"),"~");
        s=DECIMAL_WORD.matcher(s).replaceAll(".");
        Matcher pct=PERCENT_OF.matcher(s.trim());if(pct.matches())return "("+pct.group(1)+"/100)*("+pct.group(2)+")";
        s=PERCENT_WORD.matcher(s).replaceAll("%");
        Matcher change=Pattern.compile("^("+VALUE+")\\s*([+-])\\s*("+VALUE+")\\s*%$").matcher(s.trim());
        if(change.matches())return "("+change.group(1)+")*(1"+change.group(2)+"("+change.group(3)+"/100))";
        if(AMBIGUOUS.matcher(s).find())throw new IllegalArgumentException("Niejednoznaczna liczba — użyj cyfr lub pełnego działania");
        return s.replaceAll("\\s+","");
    }
    static boolean explicitCalculation(String raw){if(raw==null||raw.length()>240)return false;String q=normalized(raw);return q.matches("^(oblicz|policz|wylicz|kalkulator)\\s+.+")&&(POLISH_NUMBER.matcher(q).find()||Pattern.compile("[0-9]").matcher(q).find());}
    static boolean looksLikeMath(String raw){
        if(raw==null||raw.length()>240)return false;String n=normalized(raw);
        if(n.matches("\\d{4}-\\d{1,2}-\\d{1,2}")||!CANDIDATE.matcher(n).find())return false;
        try{String e=expression(raw);return e.length()<=180&&e.matches("[0-9.()+*/^%r~\\-]+")&&e.matches(".*[+*/^%r~\\-].*")&&e.matches(".*[0-9].*");}
        catch(IllegalArgumentException ex){return false;}
    }
    static double calculate(String expression){String e=expression(expression);if(e.length()>180||!e.matches("[0-9.()+*/^%r~\\-]+"))throw new IllegalArgumentException("Podaj działanie, np. 20*(4+2)");Parser p=new Parser(e);double result=p.sum();if(p.i!=e.length()||!Double.isFinite(result))throw new IllegalArgumentException("Nieprawidłowe działanie lub wynik poza zakresem");return result;}
    private static final class Parser{
        final String s;int i;Parser(String s){this.s=s;}
        boolean eat(char c){if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        double sum(){double x=product();while(true){if(eat('+'))x+=product();else if(eat('-'))x-=product();else return x;}}
        double product(){double x=unary();while(true){if(eat('*'))x*=unary();else if(eat('/')||eat('~')){char op=s.charAt(i-1);double v=unary();if(v==0)throw new IllegalArgumentException("Nie można dzielić przez zero");x=op=='/'?x/v:x%v;}else return x;}}
        double unary(){if(eat('+'))return unary();if(eat('-'))return -unary();if(eat('r')){double v=unary();if(v<0)throw new IllegalArgumentException("Pierwiastek z liczby ujemnej");return Math.sqrt(v);}return power();}
        double power(){double x=primary();while(eat('%'))x/=100;if(eat('^'))x=Math.pow(x,unary());return x;}
        double primary(){if(eat('(')){double x=sum();if(!eat(')'))throw new IllegalArgumentException("Brak nawiasu");return x;}int st=i;while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'))i++;if(st==i)throw new IllegalArgumentException("Oczekiwano liczby");return Double.parseDouble(s.substring(st,i));}
    }
    /** Math utility requests remain local, including when a site is pinned. */
    static String answer(String raw){
        if(raw==null||raw.length()>240||WebEngine.findUrl(raw)!=null)return null;
        try{
            String conversion=spokenConversion(raw);if(conversion!=null)return conversion;
            String s=numbers(PREFIX.matcher(normalized(raw)).replaceFirst("").replaceAll("[?!.]+$","").trim());
            // Percent of a total, percentage ratio, discounts and increases.
            Matcher m=Pattern.compile("^(?:jaki|ile) (?:to )?procent(?:ow|y)? (?:stanowi )?("+VALUE+") (?:z|od|w|na) ("+VALUE+")$").matcher(s);
            if(m.matches()){double base=Double.parseDouble(m.group(2));if(base==0)throw new IllegalArgumentException("Nie można dzielić przez zero");return "Wynik: "+fmt(100*Double.parseDouble(m.group(1))/base)+"%";}
            m=Pattern.compile("^("+VALUE+")\\s*(?:zl|pln)?\\s*(?:po|minus|z)\\s*(?:rabacie|rabat|znizce|znizka|obnizce)\\s*("+VALUE+")\\s*(?:%|procent(?:y|ow)?)$").matcher(s);
            if(m.matches()){double price=Double.parseDouble(m.group(1)),pct=Double.parseDouble(m.group(2));if(price<0||pct<0||pct>100)throw new IllegalArgumentException("Rabat musi być od 0 do 100 procent, a cena nieujemna");return "Po rabacie: "+fmt(price*(1-pct/100))+" zł. Oszczędzasz "+fmt(price*pct/100)+" zł.";}
            m=Pattern.compile("^(?:o ile procent|jaka zmiana procentowa)(?: wzroslo| spadlo| zmienilo sie)? (?:z|od) ("+VALUE+") (?:do|na) ("+VALUE+")$").matcher(s);
            if(m.matches()){double a=Double.parseDouble(m.group(1)),b=Double.parseDouble(m.group(2));if(a==0)throw new IllegalArgumentException("Zmiana procentowa od zera nie jest określona");return "Zmiana: "+fmt((b-a)/Math.abs(a)*100)+"%.";}
            if(looksLikeMath(raw)||explicitCalculation(raw)||normalized(raw).matches("(?=.*[0-9])(?=.*[+*/^%−-])[0-9. ,()+*/^%−-]+")&&!normalized(raw).matches("\\d{4}-\\d{1,2}-\\d{1,2}"))return "Wynik: "+fmt(calculate(raw));
        }catch(IllegalArgumentException e){if(explicitCalculation(raw)||looksLikeMath(raw)||normalized(raw).matches("(?=.*[0-9])(?=.*[+*/^%−-])[0-9. ,()+*/^%−-]+")&&!normalized(raw).matches("\\d{4}-\\d{1,2}-\\d{1,2}")||normalized(raw).startsWith("przelicz ")||normalized(raw).matches("^(?:[0-9].*(?:rabat|znizka)|o ile procent).*"))return "Nie można obliczyć: "+(e.getMessage()==null?"sprawdź działanie":e.getMessage())+".";}
        return null;
    }
    static final String[] GROUPS={"Długość","Masa","Objętość","Temperatura","Czas","Prędkość","Powierzchnia","Dane"};
    static final String[][] UNITS={{"mm","cm","m","km","cal","ft","mi"},{"mg","g","kg","t","lb","oz"},{"ml","l","m³","gal US"},{"°C","°F","K"},{"s","min","h","d"},{"m/s","km/h","mph"},{"m²","ha","km²"},{"B","kB","MB","GB","KiB","MiB","GiB"}};
    static final double[][] FACTORS={{.001,.01,1,1000,.0254,.3048,1609.344},{.000001,.001,1,1000,.45359237,.028349523125},{.001,1,1000,3.785411784},{1,1,1},{1,60,3600,86400},{1,1/3.6,.44704},{1,10000,1000000},{1,1000,1e6,1e9,1024,1048576,1073741824}};
    static double convert(int group,int from,int to,double value){if(!Double.isFinite(value))throw new IllegalArgumentException("Nieprawidłowa liczba");if(group==3){double c=from==0?value:from==1?(value-32)*5/9:value-273.15;if(c< -273.15-1e-8)throw new IllegalArgumentException("Temperatura poniżej zera absolutnego");return to==0?c:to==1?c*9/5+32:c+273.15;}return value*FACTORS[group][from]/FACTORS[group][to];}
    private static final String[][][] WORD_UNITS={
      {{"milimetr","milimetry","milimetrow"},{"centymetr","centymetry","centymetrow"},{"metr","metry","metrow"},{"kilometr","kilometry","kilometrow"},{"cal","cale","cali"},{"stopa","stopy","stop"},{"mila","mile","mil"}},
      {{"miligram","miligramy","miligramow"},{"gram","gramy","gramow"},{"kilogram","kilogramy","kilogramow","kilo"},{"tona","tony","ton"},{"funt","funty","funtow"},{"uncja","uncje","uncji"}},
      {{"mililitr","mililitry","mililitrow"},{"litr","litry","litrow"},{"metr szescienny","metry szescienne","metrow szesciennych"},{"galon","galony","galonow"}},
      {{"celsjusza","stopni celsjusza","stopnie celsjusza","c"},{"fahrenheita","stopni fahrenheita","stopnie fahrenheita","f"},{"kelwin","kelwiny","kelwinow"}},
      {{"sekunda","sekundy","sekund"},{"minuta","minuty","minut"},{"godzina","godziny","godzin"},{"dzien","dni","doby","doba","dob"}},
      {{"metr na sekunde","metry na sekunde","metrow na sekunde"},{"kilometr na godzine","kilometry na godzine","kilometrow na godzine"},{"mila na godzine","mile na godzine","mil na godzine"}},
      {{"metr kwadratowy","metry kwadratowe","metrow kwadratowych"},{"hektar","hektary","hektarow"},{"kilometr kwadratowy","kilometry kwadratowe","kilometrow kwadratowych"}},
      {{"bajt","bajty","bajtow"},{"kilobajt","kilobajty","kilobajtow"},{"megabajt","megabajty","megabajtow"},{"gigabajt","gigabajty","gigabajtow"},{"kibibajt"},{"mebibajt"},{"gibibajt"}}
    };
    private static int unit(int g,String text){String s=normalized(text);for(int u=0;u<UNITS[g].length;u++){if(normalized(UNITS[g][u]).equals(s))return u;for(String alias:WORD_UNITS[g][u])if(alias.equals(s))return u;}return -1;}
    static String spokenConversion(String raw){
        String s=numbers(normalized(raw).replaceFirst("^(?:przelicz|zamien|ile to|ile jest|ile wynosi)\\s+","").replaceAll("[?.!]$","").trim());
        Matcher m=Pattern.compile("^("+VALUE+")\\s*(.+?)\\s+(?:na|w|to ile|ile to)\\s+(.+)$").matcher(s);
        while(m.matches()){
            double v=Double.parseDouble(m.group(1));String left=m.group(2).trim(),right=m.group(3).trim();
            for(int g=0;g<UNITS.length;g++){int a=unit(g,left),b=unit(g,right);if(a>=0&&b>=0)return fmt(v)+" "+UNITS[g][a]+" = "+fmt(convert(g,a,b,v))+" "+UNITS[g][b];}
            // Speed units themselves contain 'na'; move that boundary once.
            int next=right.indexOf(" na ");if(next<0)break;
            left+=" na "+right.substring(0,next);right=right.substring(next+4);for(int g=0;g<UNITS.length;g++){int a=unit(g,left),b=unit(g,right);if(a>=0&&b>=0)return fmt(v)+" "+UNITS[g][a]+" = "+fmt(convert(g,a,b,v))+" "+UNITS[g][b];}break;
        }
        return null;
    }
}
