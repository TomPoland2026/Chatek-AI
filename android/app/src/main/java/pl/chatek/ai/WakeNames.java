package pl.chatek.ai;

import java.util.*;

/** Curated Polish names with common vocatives and narrowly scoped phonetic spellings.
 * Only variants of the selected name are active, never the entire catalog. */
final class WakeNames {
    private static final LinkedHashMap<String,String[]> CATALOG=new LinkedHashMap<>();
    static {
        add("Chatek","Chatku","Czatku","Czatek","Chat ek","Czat ek","Chatek AI","Czatek AI","Czadek","Chadek","Czat","Chat ek AI","Czat ek AI","Chatka","Czatka","Chatkę","Czat e k");
        add("Busia","Busiu","Buzia","Buziu","Bu sia","Bu zia","Busja","Buzja","Busza","Busie","Buzie","Buzi");
        add("Ania","Aniu","Anka");
        add("Basia","Basiu");
        add("Kasia","Kasiu");
        add("Ola","Olu");
        add("Zosia","Zosiu");
        add("Maja","Maju");
        add("Lena","Leno");
        add("Nina","Nino");
        add("Kaja","Kaju");
        add("Ada","Ado");
        add("Ala","Alu");
        add("Julka","Julko");
        add("Tosia","Tosiu");
        add("Hania","Haniu");
        add("Iga","Igo");
        add("Pola","Polu");
        add("Luna","Luno");
        add("Emma","Emmo","Ema");
        add("Zuzia","Zuziu");
        add("Mila","Milo");
        add("Sara","Saro");
        add("Nela","Nelo");
        add("Kuba","Kubo");
        add("Olek","Olku");
        add("Antek","Antku");
        add("Tomek","Tomku");
        add("Franek","Franku");
        add("Maks","Maksie","Max");
        add("Alex","Aleks","Aleksie");
        add("Jarvis","Jarwis","Dżarwis","Dżarvis","Jar wis","Dżar wis");
        add("Alexa","Aleksa","Aleks a");
        add("Aria","Ario","Arja");
        add("Nora","Noro");
        add("Wiki","Viki","Vicky","Wika");
    }
    private static void add(String name,String... aliases){CATALOG.put(name,aliases);}
    static String[] names(){return CATALOG.keySet().toArray(new String[0]);}
    static List<String> variants(String name){
        String key=HistoryIndex.normalize(name);
        if(key.equals("chatek ai"))key="chatek";
        for(Map.Entry<String,String[]> e:CATALOG.entrySet()){
            if(HistoryIndex.normalize(e.getKey()).equals(key)){
                List<String> result=new ArrayList<>();result.add(e.getKey());Collections.addAll(result,e.getValue());return result;
            }
        }
        return Collections.emptyList();
    }
}
