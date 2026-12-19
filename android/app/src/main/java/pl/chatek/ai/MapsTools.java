package pl.chatek.ai;
import android.content.Context;
import org.json.*;
import java.util.*;
import java.util.regex.*;

final class MapsTools {
    enum Type { NEARBY, ROUTE, POSITION }
    static final class Request {
        final Type type;final String subject,origin,destination,mode;final int radius;
        Request(Type t,String s,String from,String to,String mode,int r){type=t;subject=s;origin=from;destination=to;this.mode=mode;radius=r;}
        boolean needsGps(){return type!=Type.ROUTE||origin.isEmpty();}
    }
    private static String trim(String s){return s.trim().replaceAll("[?!.]+$","").trim();}
    static Request parse(String raw){
        if(raw==null||raw.length()>280||WebEngine.findUrl(raw)!=null)return null;String q=trim(raw);String n=HistoryIndex.normalize(q);
        if(n.matches("^(gdzie jestem|moja lokalizacja|pokaz moja lokalizacje|ustal lokalizacje|wspolrzedne gps)$"))return new Request(Type.POSITION,"","","","",0);
        String mode=n.matches(".*(?:pociagiem|komunikacja|autobusem|tramwajem|transportem publicznym).*")?"transit":n.matches(".*(?:pieszo|na piechote|spacerem).*")?"walking":n.matches(".*(?:rowerem|rowerowa).*")?"bicycling":"driving";
        Matcher route=Pattern.compile("(?iu)^(?:jak\\s+(?:dojechać|dojechac|dotrzeć|dotrzec|dojść|dojsc|dostać się|dostac sie)|(?:pokaż|pokaz|wyznacz|znajdź|znajdz)\\s+trasę|trasa|nawiguj|jak daleko|ile kilometrów|ile kilometrow|ile km|ile czasu jedzie się)\\s+(.+)$").matcher(q);
        if(route.matches()){
            String tail=trim(route.group(1).replaceAll("(?iu)\\s+(?:samochodem|autem|pieszo|na piechotę|rowerem|pociągiem|pociagiem|autobusem|komunikacją miejską|komunikacja miejska|transportem publicznym)$",""));
            Matcher both=Pattern.compile("(?iu)^(?:z|ze|od)\\s+(.+?)\\s+(?:do|na)\\s+(.+)$").matcher(tail);
            if(both.matches()){String from=trim(both.group(1));if(HistoryIndex.normalize(from).matches("(?:tad|stad|obecnej lokalizacji|mojej lokalizacji|tej lokalizacji|obecnego miejsca|miejsca w ktorym jestem)"))from="";return new Request(Type.ROUTE,"",from,trim(both.group(2)),mode,0);}
            Matcher reverse=Pattern.compile("(?iu)^(?:do|na)\\s+(.+?)\\s+(?:z|ze)\\s+(.+)$").matcher(tail);
            if(reverse.matches())return new Request(Type.ROUTE,"",trim(reverse.group(2)),trim(reverse.group(1)),mode,0);
            Matcher to=Pattern.compile("(?iu)^(?:stąd\\s+|stad\\s+)?(?:do|na)\\s+(.+)$").matcher(tail);if(to.matches())return new Request(Type.ROUTE,"","",trim(to.group(1)),mode,0);
        }
        // Nearby must be explicit, not ordinary questions mentioning a locality.
        Matcher near=Pattern.compile("(?iu)^(?:(?:znajdź|znajdz|wyszukaj|poszukaj|pokaż|pokaz|gdzie (?:jest|są|sa)|jakie są|jakie sa)\\s+)?(.+?)\\s+(?:w pobliżu(?: mnie)?|w poblizu(?: mnie)?|w okolicy(?: mnie)?|blisko mnie|niedaleko mnie|obok mnie|koło mnie|kolo mnie)(?:\\s+.*)?$").matcher(q);
        String subject=null;
        Matcher before=Pattern.compile("(?iu)^(?:(?:znajdź|znajdz|wyszukaj|poszukaj|pokaż|pokaz)\\s+)?(?:w pobliżu|w poblizu|w okolicy|blisko mnie|niedaleko mnie)\\s+(.+)$").matcher(q);
        if(before.matches())subject=trim(before.group(1));else if(near.matches())subject=trim(near.group(1));
        if(subject==null){near=Pattern.compile("(?iu)^(?:(?:znajdź|znajdz|wyszukaj|pokaż|pokaz)\\s+)?(?:najbliższe|najblizsze|najbliższy|najblizszy|najbliższa|najblizsza)\\s+(.+)$").matcher(q);if(near.matches())subject=trim(near.group(1));}
        if(subject==null){Matcher range=Pattern.compile("(?iu)^(?:(?:znajdź|znajdz|wyszukaj|poszukaj|pokaż|pokaz)\\s+)?(.+?)\\s+w promieniu\\s+\\d{1,2}\\s*km$").matcher(q);if(range.matches())subject=trim(range.group(1));}
        if(subject==null||subject.isEmpty()||subject.length()>80)return null;
        if(HistoryIndex.normalize(subject).matches(".*(?:mecz|koncert|wydarzeni|imprez).*"))return null;
        int radius=3500;Matcher km=Pattern.compile("(?iu)w promieniu\\s+(\\d{1,2})\\s*km").matcher(q);if(km.find())radius=Math.max(500,Math.min(10000,Integer.parseInt(km.group(1))*1000));
        return new Request(Type.NEARBY,subject,"","","",radius);
    }
    static boolean nearbyEvent(String q){String n=HistoryIndex.normalize(q);return n.matches(".*(?:wydarzeni|koncert|imprez|mecz).*")&&n.matches(".*(?:w poblizu|w okolicy|blisko mnie|niedaleko mnie).*");}
    static String coords(double lat,double lon){return String.format(Locale.US,"%.5f,%.5f",lat,lon);}
    static String mapsRoute(String from,String to,String mode){return "https://www.google.com/maps/dir/?api=1"+(from.isEmpty()?"":"&origin="+WebEngine.enc(from))+"&destination="+WebEngine.enc(to)+"&travelmode="+mode;}
    static String mapsSearch(String term,String location){return "https://www.google.com/maps/search/?api=1&query="+WebEngine.enc(term+(location.isEmpty()?"":" w pobliżu "+location));}
    static final class Place {final String name;final double lat,lon;Place(String n,double a,double b){name=n;lat=a;lon=b;}}
    static String cityName(String raw){
        String n=HistoryIndex.normalize(raw);switch(n){case "lodz":case "lodzi":return "Łódź";case "warszawy":case "warszawie":return "Warszawa";case "krakowa":case "krakowie":return "Kraków";case "wroclawia":case "wroclawiu":return "Wrocław";case "poznania":case "poznaniu":return "Poznań";case "gdanska":case "gdansku":return "Gdańsk";case "szczecina":case "szczecinie":return "Szczecin";case "katowic":case "katowicach":return "Katowice";case "uniejowa":return "Uniejów";case "leczycy":return "Łęczyca";case "kalisza":return "Kalisz";case "torunia":return "Toruń";case "lublina":return "Lublin";case "paryza":return "Paryż";case "berlina":return "Berlin";default:return trim(raw);}
    }
    static Place geocode(String raw)throws Exception{
        String name=cityName(raw);String url="https://geocoding-api.open-meteo.com/v1/search?name="+WebEngine.enc(name)+"&count=5&language=pl&format=json";JSONArray a=new JSONObject(WebEngine.download(url,"ChatekAI/2.6").text).optJSONArray("results");
        if(a==null||a.length()==0)return null;JSONObject best=a.getJSONObject(0);
        for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);if(p.optString("country_code").equals("PL")&&HistoryIndex.normalize(p.optString("name")).equals(HistoryIndex.normalize(name))){best=p;break;}}
        return new Place(best.optString("name",name)+(best.optString("country").isEmpty()?"":", "+best.optString("country")),best.getDouble("latitude"),best.getDouble("longitude"));
    }
    static String reverseCity(DeviceLocation.Fix f){
        try{
            paceNominatim();String url=String.format(Locale.US,"https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=10&accept-language=pl",f.lat,f.lon);
            JSONObject a=new JSONObject(WebEngine.download(url,"ChatekAI/2.6 (personal user requested city lookup; torsteinwiking.pl)").text).optJSONObject("address");
            if(a!=null)for(String key:new String[]{"city","town","village","municipality","county"})if(!a.optString(key).isEmpty())return a.optString(key);
        }catch(Exception ignored){}
        return null;
    }
    static String category(String raw){
        String n=HistoryIndex.normalize(raw);
        if(n.matches(".*(?:restaurac|knajp|obiad|jedzeni).*"))return "amenity=restaurant";
        if(n.matches(".*(?:kawiar|kawa).*"))return "amenity=cafe";
        if(n.matches(".*(?:apte|farmac).*"))return "amenity=pharmacy";
        if(n.matches(".*(?:stacj.*paliw|paliw|benzyn).*"))return "amenity=fuel";
        if(n.matches(".*(?:szpital).*"))return "amenity=hospital";
        if(n.matches(".*(?:przychodn).*"))return "amenity=clinic";
        if(n.matches(".*(?:bankomat).*"))return "amenity=atm";
        if(n.matches(".*(?:hotel|nocleg).*"))return "tourism=hotel";
        if(n.matches(".*(?:muze).*"))return "tourism=museum";
        if(n.matches(".*(?:atrakcj|zabyt).*"))return "tourism=attraction";
        if(n.matches(".*(?:pizz|fast food|kebab).*"))return "amenity=fast_food";
        if(n.matches(".*(?:supermarket|sklep.*spozywczy|market).*"))return "shop=supermarket";
        if(n.matches(".*(?:piekarn).*"))return "shop=bakery";
        if(n.matches(".*(?:sklep).*"))return "shop=*";
        if(n.matches(".*(?:parking).*"))return "amenity=parking";
        if(n.matches(".*(?:warsztat|mechanik).*"))return "shop=car_repair";
        if(n.matches(".*(?:dworzec|stacj.*kolej).*"))return "railway=station";
        if(n.matches(".*(?:przystan).*"))return "highway=bus_stop";
        if(n.matches(".*(?:park).*"))return "leisure=park";
        return null;
    }
    static String overpassQuery(String tag,int radius,double lat,double lon){
        if(tag==null||!tag.matches("[a-z_]+=(?:[a-z_]+|\\*)"))throw new IllegalArgumentException("tag");
        String[] parts=tag.split("=");String filter=parts[1].equals("*")?"[\""+parts[0]+"\"]":"[\""+parts[0]+"\"=\""+parts[1]+"\"]";
        return "[out:json][timeout:10];nwr"+filter+"[\"name\"](around:"+radius+","+String.format(Locale.US,"%.5f,%.5f",lat,lon)+");out center 120;";
    }
    static double distance(double a,double b,double c,double d){
        double x=Math.toRadians(c-a),y=Math.toRadians(d-b);double h=Math.sin(x/2)*Math.sin(x/2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(c))*Math.sin(y/2)*Math.sin(y/2);
        return 6371000*2*Math.atan2(Math.sqrt(Math.max(0,h)),Math.sqrt(Math.max(0,1-h)));
    }
    static AssistantInfo.Reply nearbyReply(JSONObject j,String subject,DeviceLocation.Fix f,String fallback){return nearbyReply(j,subject,f,fallback,Double.MAX_VALUE);}
    static AssistantInfo.Reply nearbyReply(JSONObject j,String subject,DeviceLocation.Fix f,String fallback,double maxDistance){
        JSONArray a=j.optJSONArray("elements");List<Source> hits=new ArrayList<>();Map<String,Double> dist=new HashMap<>();
        if(a!=null)for(int i=0;i<a.length();i++)try{
            JSONObject e=a.getJSONObject(i),tags=e.optJSONObject("tags");if(tags==null)continue;String name=WebEngine.compact(tags.optString("name"));if(name.isEmpty())continue;
            JSONObject c=e.optJSONObject("center");double lat=c==null?e.getDouble("lat"):c.getDouble("lat"),lon=c==null?e.getDouble("lon"):c.getDouble("lon");double d=distance(f.lat,f.lon,lat,lon);if(d>maxDistance)continue;
            String type=e.optString("type");if(!type.matches("node|way|relation"))continue;String url="https://www.openstreetmap.org/"+type+"/"+e.getLong("id");String street=tags.optString("addr:street"),number=tags.optString("addr:housenumber"),hours=tags.optString("opening_hours");
            String desc=(d<1000?Math.round(d)+" m":String.format(new Locale("pl","PL"),"%.1f km",d/1000))+" w linii prostej"+(street.isEmpty()?"":" • "+street+" "+number)+(hours.isEmpty()?"":" • godziny wg mapy: "+WebEngine.limit(hours,100));
            hits.add(new Source(name,url,desc,"OpenStreetMap",desc,System.currentTimeMillis()));dist.put(url,d);
        }catch(Exception ignored){}
        hits.sort(Comparator.comparingDouble(s->dist.get(s.url)));List<Source> list=new ArrayList<>();Set<String> seen=new HashSet<>();StringBuilder b=new StringBuilder("W pobliżu • "+subject+"\n"),speech=new StringBuilder("W pobliżu znalazłem: ");
        for(Source s:hits){if(!seen.add(HistoryIndex.normalize(s.title)+"|"+Math.round(dist.get(s.url)/50)))continue;list.add(s);b.append(list.size()).append(". ").append(s.title).append(" — ").append(s.snippet).append("\n");if(list.size()<=4)speech.append(s.title).append(", ").append(Math.round(dist.get(s.url))).append(" metrów w linii prostej. ");if(list.size()==7)break;}
        if(list.isEmpty()){b.append("Nie znalazłem pasujących obiektów w danych mapy. Sprawdź wyniki w Mapach.");speech=new StringBuilder("Nie znalazłem pasujących obiektów w danych mapy. Sprawdź wyniki w Mapach.");}
        else {b.append("Wybrane miejsca z mapy; lista nie jest kompletna. Odległości w linii prostej. Godziny mogą być nieaktualne.");if(f.approximate)b.append("\nLokalizacja przybliżona.");}
        list.add(new Source("Otwórz wyszukiwanie na mapie",fallback,"Wyniki i nawigacja","Mapy"));
        return new AssistantInfo.Reply(b.toString(),speech.toString(),list);
    }
    static JSONObject nominatimElements(JSONArray a)throws Exception{
        JSONArray items=new JSONArray();for(int i=0;i<Math.min(a.length(),8);i++)try{
            JSONObject e=a.getJSONObject(i),addr=e.optJSONObject("address");String type=e.optString("osm_type"),name=e.optString("name");
            if(name.isEmpty()||!type.matches("node|way|relation"))continue;
            JSONObject tags=new JSONObject().put("name",name);
            if(addr!=null){tags.put("addr:street",addr.optString("road")).put("addr:housenumber",addr.optString("house_number"));}
            items.put(new JSONObject().put("type",type).put("id",e.getLong("osm_id")).put("lat",Double.parseDouble(e.getString("lat"))).put("lon",Double.parseDouble(e.getString("lon"))).put("tags",tags));
        }catch(Exception ignored){}
        return new JSONObject().put("elements",items);
    }
    private static volatile long lastNominatim=0;
    private static synchronized void paceNominatim()throws InterruptedException{
        long wait=1100-(System.currentTimeMillis()-lastNominatim);if(wait>0&&wait<=1100)Thread.sleep(wait);lastNominatim=System.currentTimeMillis();
    }
    static String categoryQuery(String tag){switch(tag){case "amenity=restaurant":return "restaurant";case "amenity=cafe":return "cafe";case "amenity=pharmacy":return "pharmacy";case "amenity=fuel":return "fuel";case "amenity=hospital":return "hospital";case "amenity=clinic":return "clinic";case "amenity=atm":return "atm";case "tourism=hotel":return "hotel";case "tourism=museum":return "museum";case "tourism=attraction":return "attraction";case "amenity=fast_food":return "fast food";case "shop=supermarket":return "supermarket";case "shop=bakery":return "bakery";case "amenity=parking":return "parking";case "shop=car_repair":return "car repair";case "railway=station":return "railway station";case "leisure=park":return "park";default:return null;}}
    private static AssistantInfo.Reply boundedSearch(Request req,DeviceLocation.Fix f,String tag,String fallback)throws Exception{
        // A single, manually requested bounded place search, limited to 7 results.
        // Never bulk-download POIs or run polling / autocomplete against Nominatim.
        String term=categoryQuery(tag);if(term==null)return null;double dy=req.radius/111320d,dx=req.radius/(111320d*Math.max(.1,Math.cos(Math.toRadians(f.lat))));
        String box=String.format(Locale.US,"%.5f,%.5f,%.5f,%.5f",Math.max(-180,f.lon-dx),Math.min(90,f.lat+dy),Math.min(180,f.lon+dx),Math.max(-90,f.lat-dy));
        paceNominatim();String url="https://nominatim.openstreetmap.org/search?format=jsonv2&q="+WebEngine.enc(term)+"&viewbox="+WebEngine.enc(box)+"&bounded=1&limit=7&addressdetails=1&accept-language=pl";
        JSONArray matches=new JSONArray(WebEngine.download(url,"ChatekAI/2.6 (manual place search; torsteinwiking.pl)").text);
        return nearbyReply(nominatimElements(matches),req.subject,f,fallback,req.radius);
    }
    static AssistantInfo.Reply routeReply(JSONObject json,String from,String to,String map){
        JSONArray routes=json.optJSONArray("routes");if(routes==null||routes.length()==0)return linkReply("Nie udało się obliczyć trasy. Otwórz mapę, aby sprawdzić dojazd.",map);
        JSONObject r=routes.optJSONObject(0);double meters=r.optDouble("distance",Double.NaN),seconds=r.optDouble("duration",Double.NaN);if(!Double.isFinite(meters)||!Double.isFinite(seconds)||meters<0||seconds<0)return linkReply("Nie udało się obliczyć trasy. Otwórz mapę.",map);
        long minutes=Math.round(seconds/60);String time=minutes>=60?(minutes/60)+" godz. "+(minutes%60)+" min":Math.max(1,minutes)+" min";
        String km=String.format(new Locale("pl","PL"),"%.1f",meters/1000);String text="Trasa samochodem: "+from+" → "+to+"\nOdległość: "+km+" km\nSzacowany czas: "+time+"\nBez bieżącego ruchu i utrudnień. Otwórz trasę w Mapach, aby rozpocząć nawigację.";
        return new AssistantInfo.Reply(text,"Trasa samochodem do "+to+". Około "+km+" kilometrów, "+time+". Szacunek bez aktualnego ruchu.",Arrays.asList(new Source("Otwórz trasę w Mapach",map,"Nawigacja","Mapy"),new Source("OSRM • kalkulacja na danych OpenStreetMap","https://project-osrm.org/",text,"OSRM",text,System.currentTimeMillis())));
    }
    static AssistantInfo.Reply linkReply(String text,String link){return new AssistantInfo.Reply(text,text,Collections.singletonList(new Source("Otwórz w Mapach",link,"Sprawdź połączenie lub miejsca","Mapy")));}
    static AssistantInfo.Reply answer(Context c,Request req,boolean online,boolean gpsReady){
        if(req.type!=Type.POSITION&&!online)return new AssistantInfo.Reply("Włącz internet, aby pobrać miejsca lub wyznaczyć trasę.");
        DeviceLocation.Fix f=null;
        if(req.needsGps())try{f=DeviceLocation.get(c,gpsReady);}catch(InterruptedException e){Thread.currentThread().interrupt();return new AssistantInfo.Reply("Anulowano lokalizację.");}catch(Exception e){String msg=e.getMessage()==null?"Nie udało się ustalić lokalizacji.":e.getMessage();if(req.type==Type.ROUTE)return linkReply(msg+" Możesz otworzyć trasę w Mapach lub podać miejscowość początkową.",mapsRoute("",cityName(req.destination),req.mode));return new AssistantInfo.Reply(msg);}
        if(req.type==Type.POSITION){String text="Pozycja "+(f.approximate?"przybliżona":"GPS")+" • "+f.coords()+". Dokładność około "+Math.round(f.accuracy)+" m.";
            return new AssistantInfo.Reply(text,"Ustaliłem położenie z dokładnością około "+Math.round(f.accuracy)+" metrów.",Collections.singletonList(new Source("Pokaż pozycję na mapie","https://www.google.com/maps/search/?api=1&query="+WebEngine.enc(f.coords()),"Lokalizacja","Mapy")));}
        if(req.type==Type.NEARBY){String fallback=mapsSearch(req.subject,f.coords()),tag=category(req.subject);if(tag==null)return linkReply("Przygotowałem wyszukiwanie „"+req.subject+"” w pobliżu Twojej lokalizacji. Otwórz mapę, aby zobaczyć wyniki.",fallback);
            try{AssistantInfo.Reply bounded=boundedSearch(req,f,tag,fallback);if(bounded!=null&&bounded.sources.size()>1)return bounded;}catch(InterruptedException e){Thread.currentThread().interrupt();return new AssistantInfo.Reply("Anulowano wyszukiwanie.");}catch(Exception ignored){}
            String data=WebEngine.enc(overpassQuery(tag,req.radius,f.lat,f.lon));
            // Overpass is also a shared public service, queried only in response to this request.
            try{return nearbyReply(new JSONObject(WebEngine.download("https://overpass-api.de/api/interpreter?data="+data,"ChatekAI/2.6 (manual local search; torsteinwiking.pl)").text),req.subject,f,fallback,req.radius);}catch(Exception ignored){}
            return linkReply("Dane OpenStreetMap są chwilowo niedostępne. Otwórz wyszukiwanie na mapie.",fallback);
        }
        String from=req.origin.isEmpty()?f.coords():cityName(req.origin),to=cityName(req.destination),map=mapsRoute(from,to,req.mode);
        if(!req.mode.equals("driving"))return linkReply("Przygotowałem trasę "+(req.mode.equals("transit")?"transportem publicznym":req.mode.equals("walking")?"pieszo":"rowerem")+" do "+to+". Aktualne połączenia, rozkład i czas sprawdzisz po otwarciu Map.",map);
        try{
            Place a=req.origin.isEmpty()?new Place("bieżąca lokalizacja",f.lat,f.lon):geocode(req.origin),b=geocode(req.destination);
            if(a==null||b==null)return linkReply("Nie udało się jednoznacznie znaleźć miejscowości. Sprawdź trasę w Mapach.",map);
            String url=String.format(Locale.US,"https://router.project-osrm.org/route/v1/driving/%.5f,%.5f;%.5f,%.5f?overview=false&steps=false",a.lon,a.lat,b.lon,b.lat);
            return routeReply(new JSONObject(WebEngine.download(url,"ChatekAI/2.6 (user requested driving route)").text),a.name,b.name,map);
        }catch(Exception e){return linkReply("Nie udało się pobrać wyliczenia trasy. Otwórz przygotowaną trasę w Mapach.",map);}
    }
}
