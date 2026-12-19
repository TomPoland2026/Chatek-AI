package pl.chatek.ai;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.*;
import java.util.*;
import java.io.*;

/** Append-only persistent message archive. The visible chat is only a window into it. */
final class HistoryArchive extends SQLiteOpenHelper {
    static final int PAGE=30;
    static final class Entry {
        final long id,time,session; final Store.Message message;
        Entry(long id,long time,long session,Store.Message message){this.id=id;this.time=time;this.session=session;this.message=message;}
    }
    HistoryArchive(Context context){super(context,"chatek_history_v17.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, session INTEGER NOT NULL, time INTEGER NOT NULL, search TEXT NOT NULL, payload TEXT NOT NULL)");
        db.execSQL("CREATE INDEX history_session_id ON history(session,id)");
        db.execSQL("CREATE TABLE meta (k TEXT PRIMARY KEY, v INTEGER NOT NULL)");
        db.execSQL("INSERT INTO meta(k,v) VALUES('session',1)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to){}
    private long meta(SQLiteDatabase db,String key,long fallback){try(Cursor c=db.query("meta",new String[]{"v"},"k=?",new String[]{key},null,null,null)){return c.moveToFirst()?c.getLong(0):fallback;}}
    private void setMeta(SQLiteDatabase db,String key,long value){ContentValues v=new ContentValues();v.put("k",key);v.put("v",value);db.insertWithOnConflict("meta",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
    static JSONObject json(Store.Message m)throws JSONException {
        JSONObject j=new JSONObject();j.put("user",m.user);j.put("text",m.text);j.put("query",m.query);JSONArray arr=new JSONArray();for(Source s:m.sources)arr.put(s.json());j.put("sources",arr);return j;
    }
    static Store.Message decode(JSONObject m)throws JSONException {
        List<Source> srcs=new ArrayList<>();JSONArray a=m.optJSONArray("sources");if(a!=null)for(int i=0;i<a.length();i++){JSONObject source=a.optJSONObject(i);if(source!=null)srcs.add(Source.from(source));}return new Store.Message(m.optBoolean("user"),m.optString("text"),m.optString("query"),srcs);
    }
    static String searchable(Store.Message m){
        StringBuilder b=new StringBuilder(m.text).append(' ').append(m.query);
        for(Source s:m.sources)b.append(' ').append(s.title).append(' ').append(s.snippet).append(' ').append(s.provider).append(' ').append(s.url);
        return HistoryIndex.normalize(b.toString());
    }
    private void append(SQLiteDatabase db,Store.Message message,long session,long time)throws JSONException{
        ContentValues v=new ContentValues();v.put("session",session);v.put("time",time);v.put("search",searchable(message));v.put("payload",json(message).toString());db.insertOrThrow("history",null,v);
    }
    synchronized void initialize(List<Store.Message> legacy){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{if(meta(db,"migrated",0)==0){long session=meta(db,"session",1);for(Store.Message m:legacy)append(db,m,session,0);setMeta(db,"migrated",1);}db.setTransactionSuccessful();}
        catch(JSONException e){throw new IllegalStateException(e);}finally{db.endTransaction();}
    }
    synchronized void append(Store.Message message){SQLiteDatabase db=getWritableDatabase();try{append(db,message,meta(db,"session",1),System.currentTimeMillis());}catch(JSONException e){throw new IllegalStateException(e);}}
    synchronized void newConversation(){SQLiteDatabase db=getWritableDatabase();setMeta(db,"session",meta(db,"session",1)+1);}
    synchronized void clear(){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{db.delete("history",null,null);setMeta(db,"session",meta(db,"session",1)+1);setMeta(db,"migrated",1);db.setTransactionSuccessful();}finally{db.endTransaction();}}
    synchronized List<Store.Message> recent(){SQLiteDatabase db=getReadableDatabase();List<Entry> entries=rows(db,"session=?",new String[]{Long.toString(meta(db,"session",1))},80,0);List<Store.Message> list=new ArrayList<>();for(int i=entries.size()-1;i>=0;i--)list.add(entries.get(i).message);return list;}
    synchronized List<Entry> search(String query,int limit,int offset){
        List<String> words=HistoryIndex.words(query);StringBuilder filter=new StringBuilder();List<String> args=new ArrayList<>();
        for(String w:words){if(filter.length()>0)filter.append(" AND ");filter.append("search LIKE ?");args.add("%"+w+"%");}
        return rows(getReadableDatabase(),filter.length()==0?null:filter.toString(),args.toArray(new String[0]),Math.max(1,Math.min(limit,100)),Math.max(0,offset));
    }
    private List<Entry> rows(SQLiteDatabase db,String where,String[] args,int limit,int offset){
        List<Entry> out=new ArrayList<>();
        try(Cursor c=db.query("history",new String[]{"id","time","session","payload"},where,args,null,null,"id DESC",limit+" OFFSET "+offset)){
            while(c.moveToNext())try{out.add(new Entry(c.getLong(0),c.getLong(1),c.getLong(2),decode(new JSONObject(c.getString(3)))));}catch(JSONException ignored){}
        }return out;
    }
    synchronized long count(){try(Cursor c=getReadableDatabase().rawQuery("SELECT count(*) FROM history",null)){return c.moveToFirst()?c.getLong(0):0;}}
    synchronized void exportText(OutputStream out)throws IOException {
        try(Writer w=new OutputStreamWriter(out,java.nio.charset.StandardCharsets.UTF_8);Cursor c=getReadableDatabase().query("history",new String[]{"time","session","payload"},null,null,null,null,"id ASC")){
            java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",new Locale("pl","PL"));long last=-1;
            while(c.moveToNext())try{long session=c.getLong(1);if(last!=session){w.write("\n========== Rozmowa "+session+" ==========\n");last=session;}Store.Message m=decode(new JSONObject(c.getString(2)));w.write((c.getLong(0)>0?fmt.format(new Date(c.getLong(0)))+" ":"")+(m.user?"Ty: ":"Chatek: ")+m.text+"\n");for(Source src:m.sources)w.write("Źródło: "+src.title+" "+src.url+"\n");w.write("\n");}catch(JSONException ignored){}
        }
    }
}
