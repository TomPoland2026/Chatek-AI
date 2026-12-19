package pl.chatek.ai;
import java.util.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class WorkerSearch{
    static List<Source> search(String endpoint,String token,String query)throws Exception{
        String target=WebEngine.publicUrl(endpoint);HttpURLConnection c=(HttpURLConnection)new java.net.URL(target).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","application/json");if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
        byte[] body=new JSONObject().put("query",query).put("q",query).put("max_results",8).toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(body.length);
        try{try(OutputStream out=c.getOutputStream()){out.write(body);}int code=c.getResponseCode();if(code!=200)throw new IOException("Worker HTTP "+code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1_500_000)throw new IOException("Za duża odpowiedź Workera");out.write(b,0,n);}return parse(out.toString("UTF-8"));}}finally{c.disconnect();}
    }
    static List<Source> parse(String json)throws Exception{JSONObject j=new JSONObject(json);JSONArray results=j.optJSONArray("results");if(results==null)results=j.optJSONArray("items");List<Source> out=new ArrayList<>();if(results==null)return out;for(int i=0;i<Math.min(results.length(),8);i++){JSONObject x=results.optJSONObject(i);if(x==null)continue;String title=x.optString("title"),url=x.optString("url",x.optString("link")),snippet=x.optString("content",x.optString("snippet",""));if(!title.isEmpty()&&url.startsWith("https://"))out.add(new Source(WebEngine.limit(title,220),url,WebEngine.limit(snippet,650),"Wynik Workera"));}return out;}
}
