package pl.chatek.ai;
import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Store {
    private static Store shared;
    static synchronized Store shared(Context c){if(shared==null)shared=new Store(c.getApplicationContext());return shared;}

    final Context ctx; final HistoryArchive archive; final List<Message> messages=new ArrayList<>(); final LinkedHashMap<String,Source> saved=new LinkedHashMap<>();
    static final class Message {final boolean user;final String text,query;final List<Source> sources;Message(boolean u,String t,String q,List<Source> src){user=u;text=t;query=q;sources=new ArrayList<>(src);}}
    Store(Context context){ctx=context;load();archive=new HistoryArchive(context);archive.initialize(messages);messages.clear();messages.addAll(archive.recent());}
    private AtomicFile file(){return new AtomicFile(new File(ctx.getFilesDir(),"chatek.json"));}
    private void load(){try{JSONObject j=new JSONObject(new String(file().readFully(),StandardCharsets.UTF_8));JSONArray msg=j.optJSONArray("messages");if(msg!=null)for(int i=0;i<msg.length();i++){JSONObject m=msg.getJSONObject(i);JSONArray arr=m.optJSONArray("sources");List<Source> list=new ArrayList<>();if(arr!=null)for(int a=0;a<arr.length();a++)list.add(Source.from(arr.getJSONObject(a)));messages.add(new Message(m.optBoolean("user"),m.optString("text"),m.optString("query"),list));}JSONArray arr=j.optJSONArray("saved");if(arr!=null)for(int i=0;i<arr.length();i++){Source s=Source.from(arr.getJSONObject(i));saved.put(s.url,s);}}catch(Exception ignored){}}
    synchronized void add(Message message){archive.append(message);messages.add(message);for(Source s:message.sources){Source old=saved.get(s.url);if(old!=null&&s.content.length()>old.content.length())saved.put(s.url,s);}while(messages.size()>80)messages.remove(0);persist();}
    synchronized void bookmark(Source s){saved.put(s.url,s);while(saved.size()>150)saved.remove(saved.keySet().iterator().next());persist();}
    synchronized boolean isSaved(String url){return saved.containsKey(url);}
    synchronized void unbookmark(String url){saved.remove(url);persist();}
    synchronized void newConversation(){archive.newConversation();messages.clear();persist();}
    synchronized void clearHistory(){archive.clear();messages.clear();persist();}
    synchronized List<HistoryArchive.Entry> history(String q,int limit,int offset){return archive.search(q,limit,offset);}
    synchronized long historyCount(){return archive.count();}
    synchronized List<Source> cachedForQuery(String q){LinkedHashMap<String,Source> out=new LinkedHashMap<>();for(Source s:allCached())out.put(s.url,s);List<HistoryArchive.Entry> hits=archive.search(String.join(" ",QuestionAnswer.terms(q)),60,0);if(hits.isEmpty())for(String term:QuestionAnswer.terms(q)){hits.addAll(archive.search(term,20,0));if(hits.size()>=60)break;}for(HistoryArchive.Entry e:hits)for(Source s:e.message.sources){Source old=out.get(s.url);if(old==null||old.content.length()<s.content.length())out.put(s.url,s);}return new ArrayList<>(out.values());}
    synchronized void clearSaved(){saved.clear();persist();}
    synchronized List<Source> allCached(){LinkedHashMap<String,Source> out=new LinkedHashMap<>(saved);for(int i=messages.size()-1;i>=0;i--)for(Source s:messages.get(i).sources){Source old=out.get(s.url);if(old==null||old.content.length()<s.content.length())out.put(s.url,s);}return new ArrayList<>(out.values());}
    synchronized Message lastAnswer(){for(int i=messages.size()-1;i>=0;i--){Message m=messages.get(i);if(!m.user)return m;}return null;}
    synchronized List<String> priorAnswers(Message target){
        List<String> out=new ArrayList<>();String key=QuestionAnswer.normalize(target.query);
        int start=messages.lastIndexOf(target);if(start<0)start=messages.size()-1;
        for(int i=start;i>=0&&out.size()<18;i--){Message m=messages.get(i);if(!m.user&&QuestionAnswer.normalize(m.query).equals(key))out.add(m.text);}
        if(out.isEmpty()||!out.contains(target.text))out.add(target.text);return out;
    }
    synchronized Message lastAnswerWithSources(){for(int i=messages.size()-1;i>=0;i--){Message m=messages.get(i);if(!m.user)return m.sources.isEmpty()?null:m;}return null;}
    synchronized List<Source> lastSources(){for(int i=messages.size()-1;i>=0;i--)if(!messages.get(i).sources.isEmpty())return new ArrayList<>(messages.get(i).sources);return new ArrayList<>();}
    synchronized String lastQuery(){for(int i=messages.size()-1;i>=0;i--)if(!messages.get(i).query.trim().isEmpty())return messages.get(i).query;return "";}
    private void persist(){AtomicFile f=file();FileOutputStream stream=null;try{JSONObject j=new JSONObject();JSONArray list=new JSONArray();for(Message m:messages){JSONObject obj=new JSONObject();obj.put("user",m.user);obj.put("text",m.text);obj.put("query",m.query);JSONArray src=new JSONArray();for(Source s:m.sources)src.put(s.json());obj.put("sources",src);list.put(obj);}j.put("messages",list);JSONArray bookmarks=new JSONArray();for(Source s:saved.values())bookmarks.put(s.json());j.put("saved",bookmarks);stream=f.startWrite();stream.write(j.toString().getBytes(StandardCharsets.UTF_8));f.finishWrite(stream);}catch(Exception e){if(stream!=null)f.failWrite(stream);}}
}
