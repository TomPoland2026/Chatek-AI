package pl.chatek.ai;
import org.json.JSONObject;
final class Source {
    final String title,url,snippet,provider,content; final long time;
    Source(String t,String u,String s,String p,String c,long time){title=t;url=u;snippet=s;provider=p;content=c;this.time=time;}
    Source(String t,String u,String s,String p){this(t,u,s,p,"",System.currentTimeMillis());}
    JSONObject json() {JSONObject j=new JSONObject();try{j.put("title",title);j.put("url",url);j.put("snippet",snippet);j.put("provider",provider);j.put("content",content);j.put("time",time);}catch(Exception ignored){}return j;}
    static Source from(JSONObject j){return new Source(j.optString("title"),j.optString("url"),j.optString("snippet"),j.optString("provider"),j.optString("content"),j.optLong("time"));}
}
