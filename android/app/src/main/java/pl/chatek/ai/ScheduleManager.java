package pl.chatek.ai;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** User-authored schedules are independent of the microphone service, stored privately. */
final class ScheduleManager {
    static final String FIRE="pl.chatek.ai.schedule.FIRE",RING="pl.chatek.ai.schedule.RING",STOP="pl.chatek.ai.schedule.STOP",DISMISS="pl.chatek.ai.schedule.DISMISS";
    static final String LOUD="chatek_schedule_alerts",QUIET="chatek_schedule_ringing",MISSED="chatek_schedule_missed";
    static final String SHOW="showSchedule";
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm",new Locale("pl","PL"));
    static final class Entry {
        final int id;final ScheduleCommand.Kind kind;final long when,elapsed;final int boot;final String label;final boolean daily;final int hour,minute;
        Entry(int id,ScheduleCommand.Kind kind,long when,long elapsed,int boot,String label,boolean daily,int hour,int minute){this.id=id;this.kind=kind;this.when=when;this.elapsed=elapsed;this.boot=boot;this.label=label;this.daily=daily;this.hour=hour;this.minute=minute;}
        JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("kind",kind.name()).put("when",when).put("elapsed",elapsed).put("boot",boot).put("label",label).put("daily",daily).put("hour",hour).put("minute",minute);}
        static Entry from(JSONObject j) throws JSONException{return new Entry(j.getInt("id"),ScheduleCommand.Kind.valueOf(j.getString("kind")),j.getLong("when"),j.optLong("elapsed",0),j.optInt("boot",-1),j.getString("label"),j.optBoolean("daily"),j.optInt("hour"),j.optInt("minute"));}
        String display(){String prefix=ScheduleCommand.kindName(kind);return "#"+id+" • "+prefix+" • "+date(when)+(daily?" • codziennie":"")+(kind==ScheduleCommand.Kind.REMINDER?" • "+label:"");}
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("chatek_schedules_v1",Context.MODE_PRIVATE);}
    private static int boot(Context c){try{return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}catch(Exception e){return -1;}}
    static boolean exact(Context c){AlarmManager a=c.getSystemService(AlarmManager.class);return a!=null&&(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms());}
    static boolean alerts(Context c){
        ensureChannels(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
        return nm!=null&&nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&nm.getNotificationChannel(LOUD).getImportance()!=NotificationManager.IMPORTANCE_NONE&&nm.getNotificationChannel(QUIET).getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static void ensureChannels(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null)return;
        AudioAttributes audio=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        NotificationChannel loud=new NotificationChannel(LOUD,"Budzik, minutnik i przypomnienia",NotificationManager.IMPORTANCE_HIGH);
        loud.setDescription("Sygnały dźwiękowe dla zaplanowanych terminów");Uri u=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);if(u==null)u=Settings.System.DEFAULT_NOTIFICATION_URI;loud.setSound(u,audio);loud.enableVibration(true);loud.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);nm.createNotificationChannel(loud);
        NotificationChannel quiet=new NotificationChannel(QUIET,"Trwający alarm — zatrzymaj",NotificationManager.IMPORTANCE_HIGH);quiet.setSound(null,null);quiet.enableVibration(false);quiet.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);quiet.setDescription("Przycisk wyłączenia dzwoniącego budzika lub minutnika");nm.createNotificationChannel(quiet);
        NotificationChannel missed=new NotificationChannel(MISSED,"Nieodebrane terminy",NotificationManager.IMPORTANCE_DEFAULT);missed.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);nm.createNotificationChannel(missed);
    }
    static String date(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DATE);}
    static synchronized List<Entry> list(Context c){
        List<Entry> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs(c).getString("items","[]"));for(int i=0;i<a.length();i++)try{out.add(Entry.from(a.getJSONObject(i)));}catch(Exception ignored){}}catch(Exception ignored){}
        out.sort(Comparator.comparingLong(e->e.when));return out;
    }
    private static boolean save(Context c,List<Entry> items){
        try{JSONArray a=new JSONArray();for(Entry e:items)a.put(e.json());return prefs(c).edit().putString("items",a.toString()).commit();}catch(Exception e){return false;}
    }
    private static PendingIntent operation(Context c,int id){
        Intent i=new Intent(c,ScheduleReceiver.class).setAction(FIRE).setData(Uri.parse("chatek-schedule://alarm/"+id)).putExtra("id",id);
        return PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static PendingIntent show(Context c,int id){
        Intent i=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(SHOW,true);
        return PendingIntent.getActivity(c,id+10000,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static boolean schedule(Context c,Entry e){
        AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null||!exact(c))return false;
        try{
            PendingIntent op=operation(c,e.id);
            if(e.kind==ScheduleCommand.Kind.ALARM)a.setAlarmClock(new AlarmManager.AlarmClockInfo(e.when,show(c,e.id)),op);
            else if(e.elapsed>0&&e.boot>=0&&e.boot==boot(c))a.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,e.elapsed,op);
            else a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,e.when,op);
            return true;
        }catch(Exception e1){return false;}
    }
    static synchronized String command(Context c,String raw){
        ScheduleCommand.Request r=ScheduleCommand.parse(raw,ZonedDateTime.now());if(r==null)return null;
        ensureChannels(c);
        if(r.action==ScheduleCommand.Action.ERROR)return r.error;
        List<Entry> items=list(c);
        if(r.action==ScheduleCommand.Action.LIST){
            StringBuilder b=new StringBuilder();for(Entry e:items)if(r.kind==null||r.kind==e.kind){if(b.length()>0)b.append("\n");b.append(e.display());}
            if(b.length()==0)return "Nie masz ustawionych terminów tego rodzaju.";
            return (exact(c)&&alerts(c)?"Zaplanowane terminy:\n":"Zapisane terminy — brak wymaganych uprawnień, mogą nie zadzwonić:\n")+b;
        }
        if(r.action==ScheduleCommand.Action.CANCEL){
            List<Entry> selected=new ArrayList<>();for(Entry e:items)if((r.kind==null||e.kind==r.kind)&&(r.id==0||r.id==e.id))selected.add(e);
            if(selected.isEmpty())return "Nie znalazłem takiego aktywnego terminu.";
            if(selected.size()>1&&!r.all&&r.id==0)return "Masz kilka terminów. Powiedz „anuluj termin numer” i podaj numer:\n"+String.join("\n",selected.stream().map(Entry::display).toArray(String[]::new));
            items.removeAll(selected);if(!save(c,items))return "Nie udało się zapisać zmiany.";
            for(Entry e:selected)cancelSystem(c,e.id);
            return "Anulowano "+selected.size()+" "+(selected.size()==1?"termin.":"terminy.");
        }
        if(!alerts(c))return "Nie ustawiono terminu. Otwórz Alarmy i przypomnienia i zezwól na powiadomienia oraz ich kanały.";
        if(!exact(c))return "Nie ustawiono terminu. Otwórz Alarmy i przypomnienia i zezwól na dokładne alarmy w Androidzie.";
        if(items.size()>=80)return "Masz już 80 aktywnych terminów. Anuluj niepotrzebne.";
        if(r.when<=System.currentTimeMillis())return "Podany termin już minął. Spróbuj ponownie.";
        int id=prefs(c).getInt("next",1);if(id<1||id>1000000000)id=1;
        final Set<Integer> ids=new HashSet<>();for(Entry e:items)ids.add(e.id);while(ids.contains(id))id++;
        // Relative timers and reminders use monotonic elapsed realtime during this boot.
        int boot=boot(c);long elapsed=r.delay>0&&r.kind!=ScheduleCommand.Kind.ALARM&&boot>=0?SystemClock.elapsedRealtime()+r.delay:0;
        Entry e=new Entry(id,r.kind,r.when,elapsed,boot,r.label,r.daily,r.hour,r.minute);
        if(!prefs(c).edit().putInt("next",id+1).commit())return "Nie udało się zapisać terminu.";
        items.add(e);if(!save(c,items))return "Nie udało się zapisać terminu.";
        if(!schedule(c,e)){items.remove(e);save(c,items);return "Android nie pozwolił ustawić terminu. Sprawdź uprawnienie do dokładnych alarmów.";}
        String label=e.kind==ScheduleCommand.Kind.REMINDER?": "+e.label:"";
        return ScheduleCommand.kindName(e.kind)+" numer "+e.id+" ustawiony na "+date(e.when)+(e.daily?", codziennie":"")+label+".";
    }
    static synchronized boolean cancel(Context c,int id){
        List<Entry> items=list(c);boolean removed=items.removeIf(e->e.id==id);if(!removed||!save(c,items))return false;cancelSystem(c,id);return true;
    }
    private static void cancelSystem(Context c,int id){try{AlarmManager a=c.getSystemService(AlarmManager.class);if(a!=null)a.cancel(operation(c,id));operation(c,id).cancel();}catch(Exception ignored){}}
    /** Consume exactly once, then reschedule a daily alarm without starting any microphone. */
    static synchronized Entry fire(Context c,int id){
        List<Entry> items=list(c);Entry found=null;for(Entry e:items)if(e.id==id){found=e;break;}
        if(found==null)return null;
        long remaining=found.elapsed>0&&found.boot>=0&&found.boot==boot(c)?found.elapsed-SystemClock.elapsedRealtime():found.when-System.currentTimeMillis();
        if(remaining>2000){schedule(c,found);return null;}
        items.remove(found);
        Entry next=null;if(found.daily){next=new Entry(found.id,found.kind,ScheduleCommand.nextDaily(found.hour,found.minute,ZonedDateTime.now()),0,boot(c),found.label,true,found.hour,found.minute);items.add(next);}
        if(!save(c,items))return null;if(next!=null)schedule(c,next);return found;
    }
    /** Re-arm after package upgrade / boot / permission grant. Old missed alarms are not rung on startup. */
    static synchronized void reconcile(Context c){reconcile(c,false);}
    static synchronized void reconcile(Context c,boolean timezoneChanged){
        if(!exact(c))return;List<Entry> items=list(c),keep=new ArrayList<>();List<Entry> missed=new ArrayList<>();
        long now=System.currentTimeMillis();int boot=boot(c);long er=SystemClock.elapsedRealtime();
        for(Entry e:items){
            if(timezoneChanged&&e.daily){keep.add(new Entry(e.id,e.kind,ScheduleCommand.nextDaily(e.hour,e.minute,ZonedDateTime.now()),0,boot,e.label,true,e.hour,e.minute));continue;}
            boolean same=e.elapsed>0&&e.boot>=0&&e.boot==boot;
            if((same?e.elapsed-er:e.when-now)<=0){
                missed.add(e);cancelSystem(c,e.id);
                if(e.daily)keep.add(new Entry(e.id,e.kind,ScheduleCommand.nextDaily(e.hour,e.minute,ZonedDateTime.now()),0,boot,e.label,true,e.hour,e.minute));
            }else if(!same&&e.elapsed>0)keep.add(new Entry(e.id,e.kind,e.when,boot>=0?er+Math.max(1000,e.when-now):0,boot,e.label,e.daily,e.hour,e.minute));
            else keep.add(e);
        }
        if(!save(c,keep))return;
        for(Entry e:keep)schedule(c,e);
        for(Entry e:missed)notify(c,e,true);
    }
    static Notification.Builder builder(Context c,String channel,Entry e){
        return new Notification.Builder(c,channel).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(ScheduleCommand.kindName(e.kind)+" Chatek").setContentText(e.kind==ScheduleCommand.Kind.REMINDER?e.label:"Upłynął zaplanowany termin").setStyle(new Notification.BigTextStyle().bigText(e.label+" • "+date(e.when))).setCategory(Notification.CATEGORY_ALARM).setContentIntent(show(c,e.id)).setVisibility(Notification.VISIBILITY_PRIVATE).setWhen(e.when).setShowWhen(true);
    }
    static void notify(Context c,Entry e,boolean missed){
        ensureChannels(c);NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null||!nm.areNotificationsEnabled())return;
        try{Notification.Builder b=builder(c,missed?MISSED:LOUD,e).setAutoCancel(true);if(missed)b.setContentTitle("Nieodebrany termin • "+ScheduleCommand.kindName(e.kind)).setContentText(e.label+" • "+date(e.when));nm.notify(e.id+20000,b.build());}catch(Exception ignored){}
    }
}
