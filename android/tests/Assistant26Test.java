package pl.chatek.ai;
import java.time.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;

public class Assistant26Test {
    static int checks;
    static final ZonedDateTime NOW=ZonedDateTime.of(2026,12,19,20,15,0,0,ZoneId.of("Europe/Warsaw"));
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
    static ScheduleCommand.Request set(String q,ScheduleCommand.Kind kind){
        ScheduleCommand.Request r=ScheduleCommand.parse(q,NOW);check(r!=null&&r.action==ScheduleCommand.Action.SET&&r.kind==kind,"set "+q+" ("+(r==null?"null":r.error)+")");return r;
    }
    static void time(String q,ScheduleCommand.Kind k,int day,int hour,int minute){ScheduleCommand.Request r=set(q,k);ZonedDateTime date=Instant.ofEpochMilli(r.when).atZone(NOW.getZone());check(date.getDayOfMonth()==day&&date.getHour()==hour&&date.getMinute()==minute,"time "+q+" "+date);}
    static void cat(String q,DiscoveryTools.Type t){DiscoveryTools.Request r=DiscoveryTools.parse(q);check(r!=null&&r.type==t,"category "+q);}
    public static void main(String[] args)throws Exception{
        time("ustaw budzik na 7:30",ScheduleCommand.Kind.ALARM,20,7,30);
        time("budzik jutro o 7",ScheduleCommand.Kind.ALARM,20,7,0);
        time("budzik o siódmej trzydzieści",ScheduleCommand.Kind.ALARM,20,7,30);
        time("budzik na siódmą rano",ScheduleCommand.Kind.ALARM,20,7,0);
        time("nastaw budzik na siedem trzydzieści",ScheduleCommand.Kind.ALARM,20,7,30);
        time("budzik o drugiej w nocy",ScheduleCommand.Kind.ALARM,20,2,0);
        time("budzik o piątej wieczorem",ScheduleCommand.Kind.ALARM,20,17,0);
        time("budzik w poniedziałek o 7",ScheduleCommand.Kind.ALARM,21,7,0);
        time("budzik dwudziestego piątego grudnia o 7",ScheduleCommand.Kind.ALARM,25,7,0);
        ScheduleCommand.Request daily=set("ustaw budzik codziennie o 6:00",ScheduleCommand.Kind.ALARM);check(daily.daily&&daily.hour==6&&daily.minute==0,"daily");
        check(ScheduleCommand.nextDaily(6,0,NOW)==daily.when,"next daily");
        check(set("ustaw minutnik na pięć minut",ScheduleCommand.Kind.TIMER).delay==300000,"five minute timer");
        check(set("minutnik na 1 godzinę i 20 minut",ScheduleCommand.Kind.TIMER).delay==4800000,"combined units");
        check(set("minutnik na pół godziny",ScheduleCommand.Kind.TIMER).delay==1800000,"half hour");
        check(set("minutnik na minutę",ScheduleCommand.Kind.TIMER).delay==60000,"implicit minute");
        check(set("obudź mnie za dwie godziny",ScheduleCommand.Kind.ALARM).delay==7200000,"relative alarm");
        ScheduleCommand.Request reminder=set("przypomnij mi za 10 minut o herbacie",ScheduleCommand.Kind.REMINDER);check(reminder.delay==600000&&reminder.label.equals("herbacie"),"label and delay");
        check(set("przypomnij mi o lekach za piętnaście minut",ScheduleCommand.Kind.REMINDER).label.equals("lekach"),"label before time");
        check(set("przypomnij mi jutro o 7:30 żeby wyjść",ScheduleCommand.Kind.REMINDER).label.equals("wyjść"),"preserve accents");
        time("przypomnij mi o spotkaniu jutro o ósmej",ScheduleCommand.Kind.REMINDER,20,8,0);
        time("przypomnienie 25.12.2026 o 12:00, zadzwoń do mamy",ScheduleCommand.Kind.REMINDER,25,12,0);
        check(ScheduleCommand.parse("anuluj minutnik",NOW).action==ScheduleCommand.Action.CANCEL,"cancel timer");
        check(ScheduleCommand.parse("usuń termin numer 7",NOW).id==7,"cancel ID");
        check(ScheduleCommand.parse("anuluj wszystkie przypomnienia",NOW).all,"explicit cancel all");
        check(ScheduleCommand.parse("pokaż budziki",NOW).action==ScheduleCommand.Action.LIST,"list alarms");
        check(ScheduleCommand.parse("moje terminy",NOW).kind==null,"list everything");
        for(String q:new String[]{"ustaw budzik dzisiaj o 7","ustaw budzik o 25:30","minutnik na 0 minut","przypomnij mi za 5 minut","minutnik na minus pięć minut","ustaw budzik na 31.02.2027 o 8"})check(ScheduleCommand.parse(q,NOW).action==ScheduleCommand.Action.ERROR,"invalid "+q);
        for(String q:new String[]{"przypomnij co to było","jaki alarm jest najlepszy","jak działa budzik","pogoda w Łodzi","dwa plus dwa","ile mieszkańców ma Polska"})check(ScheduleCommand.parse(q,NOW)==null,"not schedule "+q);
        cat("przepis na naleśniki",DiscoveryTools.Type.RECIPE);cat("jak zrobić pizzę",DiscoveryTools.Type.RECIPE);cat("mecze dzisiaj",DiscoveryTools.Type.SPORT);cat("kiedy gra Widzew",DiscoveryTools.Type.SPORT);
        cat("najnowsze filmy",DiscoveryTools.Type.FILM);cat("najnowsze seriale",DiscoveryTools.Type.SERIES);cat("premiery seriali",DiscoveryTools.Type.SERIES);
        cat("najnowsza muzyka",DiscoveryTools.Type.MUSIC);cat("najnowsze gry",DiscoveryTools.Type.GAME);cat("kultura Japonii",DiscoveryTools.Type.CULTURE);cat("informacje o kraju Niemcy",DiscoveryTools.Type.COUNTRY);cat("wydarzenia w pobliżu",DiscoveryTools.Type.EVENTS);
        check(DiscoveryTools.parse("jak zrobić stronę internetową")==null,"not cooking");check(DiscoveryTools.parse("przepisy prawne")==null,"not recipe");check(DiscoveryTools.parse("jaka pogoda w Łodzi")==null,"don't steal weather");
        MapsTools.Request r=MapsTools.parse("jak dojechać z Łodzi do Krakowa");check(r.type==MapsTools.Type.ROUTE&&!r.needsGps()&&r.destination.equals("Krakowa"),"point to point");
        r=MapsTools.parse("jak dojechać do Warszawy pociągiem");check(r.type==MapsTools.Type.ROUTE&&r.needsGps()&&r.mode.equals("transit"),"transit");
        r=MapsTools.parse("znajdź w pobliżu aptekę");check(r.type==MapsTools.Type.NEARBY&&MapsTools.category(r.subject).equals("amenity=pharmacy"),"prefix nearby");
        r=MapsTools.parse("restauracje w pobliżu");check(r.type==MapsTools.Type.NEARBY&&r.needsGps(),"nearby");
        check(MapsTools.parse("gdzie jestem").type==MapsTools.Type.POSITION,"position");
        check(MapsTools.parse("wydarzenia w pobliżu")==null,"nearby events not POI");
        check(MapsTools.parse("jaka pogoda w Łodzi")==null,"not map");
        check(MapsTools.cityName("Łodzi").equals("Łódź")&&MapsTools.cityName("Krakowa").equals("Kraków"),"city declensions");
        check(MapsTools.mapsRoute("Łódź","Kraków","driving").contains("origin=%C5%81%C3%B3d%C5%BA&destination=Krak%C3%B3w"),"maps encoding");
        check(Math.abs(MapsTools.distance(0,0,0,1)-111195)<10,"haversine");
        String html="<script type=\"application/ld+json\">{\"@graph\":[{\"@type\":\"Recipe\",\"name\":\"Test\",\"recipeIngredient\":[\"1 jajko\",\"2 szklanki mleka\"],\"totalTime\":\"PT20M\"}]}</script>";
        Source recipe=DiscoveryTools.parseRecipe(html,"https://example.com/recipe");check(recipe!=null&&recipe.content.contains("1 jajko")&&recipe.snippet.contains("20 min"),"recipe structured data");
        html="<h1>Test</h1><div itemtype=\"https://schema.org/Recipe\"><div class=\"field-name-field-skladniki\"><ul><li>1 jajko</li></ul></div></div>";
        check(DiscoveryTools.parseRecipe(html,"https://example.com/recipe")!=null,"recipe microdata");
        JSONObject route=new JSONObject("{\"routes\":[{\"distance\":120000,\"duration\":5400}]}");
        check(MapsTools.routeReply(route,"A","B","https://example.com").text.contains("1 godz. 30 min"),"route summary");
        check(DiscoveryTools.teamFilter("kiedy gra Widzewa").equals("widzew"),"team filter");
        if(args.length>0){
            Path d=Path.of(args[0]);
            List<Source> espn=DiscoveryTools.sportsReply(new JSONObject(Files.readString(d.resolve("espn26.json"))),"Premier League","",NOW.getZone());check(!espn.isEmpty()&&espn.get(0).url.startsWith("https://www.espn.com/"),"live ESPN fixture");
            check(!DiscoveryTools.steamReply(new JSONObject(Files.readString(d.resolve("steam26.json")))).isEmpty(),"live Steam fixture");
            check(!DiscoveryTools.musicReply(new JSONObject(Files.readString(d.resolve("itunes26.json"))),"Metallica").isEmpty(),"live Apple catalog fixture");
            check(!DiscoveryTools.movieReply(new JSONObject(Files.readString(d.resolve("moviefeed26.json")))).isEmpty(),"live Apple movies fixture");
            check(!DiscoveryTools.appleChart(new JSONObject(Files.readString(d.resolve("applemusic26.json")))).isEmpty(),"live Apple chart fixture");
            check(!DiscoveryTools.seriesReply(new JSONArray(Files.readString(d.resolve("tvmaze_us26.json"))),"USA").isEmpty(),"live TVmaze fixture");
            check(MapsTools.routeReply(new JSONObject(Files.readString(d.resolve("osrm26.json"))),"Łódź","Warszawa","https://www.google.com/maps").text.contains("Odległość"),"live OSRM fixture");
            JSONObject places=MapsTools.nominatimElements(new JSONArray(Files.readString(d.resolve("nominatim_search26.json"))));check(places.getJSONArray("elements").length()>0,"live map fixture");
            check(MapsTools.nearbyReply(places,"restauracje",new DeviceLocation.Fix(51.759,19.459,20,false),"https://www.google.com/maps").sources.size()>1,"map result list");
            check(DiscoveryTools.parseRecipe(Files.readString(d.resolve("recipe_kwestia26.html")),"https://www.kwestiasmaku.com/przepis/nalesniki")!=null,"live recipe microdata fixture");
            JSONObject wiki=new JSONObject(Files.readString(d.resolve("wiki26.json"))).getJSONObject("parse");check(WikiKnowledge.parse(wiki).title.equals("Japonia"),"live country fixture");
            System.out.println("Live fixtures: ESPN, Steam, Apple music/movies, TVmaze, OSRM, Nominatim, recipe, Wikipedia OK");
        }
        System.out.println("Assistant26Test: "+checks+" checks passed");
    }
}
