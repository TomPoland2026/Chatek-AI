package pl.chatek.ai;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.net.Uri;
import android.os.*;
import org.json.*;

/** Dedicated, bounded audible alarm; not a microphone service. */
public final class AlarmRingService extends Service {
    private static final int NOTICE=3001;
    private final Handler main=new Handler(Looper.getMainLooper());
    private static volatile boolean ringing;static boolean ringing(){return ringing;}private MediaPlayer player;private VoiceSpeaker reminderSpeaker;private final Runnable timeout=this::stopSelf;
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||ScheduleManager.STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        ScheduleManager.Entry e;
        try{e=ScheduleManager.Entry.from(new JSONObject(intent.getStringExtra("entry")));}catch(Exception bad){stopSelf();return START_NOT_STICKY;}
        ScheduleManager.ensureChannels(this);
        if(e.kind==ScheduleCommand.Kind.REMINDER&&player!=null){ScheduleManager.notify(this,e,false);return START_NOT_STICKY;}
        if(reminderSpeaker!=null){reminderSpeaker.close();reminderSpeaker=null;}
        PendingIntent stop=PendingIntent.getService(this,3100,new Intent(this,AlarmRingService.class).setAction(ScheduleManager.STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=ScheduleManager.builder(this,ScheduleManager.QUIET,e).setContentTitle(ScheduleCommand.kindName(e.kind)+" — dzwoni").setContentText("Dotknij Zatrzymaj, aby wyłączyć dźwięk").setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Zatrzymaj",stop).build()).build();
        try{
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(NOTICE,n);
            ringing=true;
            if(e.kind==ScheduleCommand.Kind.REMINDER){
                ScheduleManager.notify(this,e,false);
                reminderSpeaker=new VoiceSpeaker(this,msg->{});android.content.SharedPreferences prefs=AssistantPreferences.get(this);reminderSpeaker.configure(prefs.getString("ttsVoice",""),prefs.getFloat("ttsRate",1f));
                main.removeCallbacks(timeout);main.postDelayed(timeout,30000);
                // Give the notification chime a moment before speaking the selected reminder.
                final VoiceSpeaker active=reminderSpeaker;main.postDelayed(()->{if(reminderSpeaker==active)active.speak("Przypomnienie. "+e.label,()->{if(reminderSpeaker==active)stopSelf();});},1200);
                return START_NOT_STICKY;
            }
            if(player==null){
                Uri uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);if(uri==null)uri=android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
                player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());player.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);player.setDataSource(this,uri);player.setLooping(true);player.setOnErrorListener((p,what,extra)->{ScheduleManager.notify(this,e,false);stopSelf();return true;});player.setOnPreparedListener(MediaPlayer::start);player.prepareAsync();
            }
            main.removeCallbacks(timeout);main.postDelayed(timeout,120000);
        }catch(Exception fail){ScheduleManager.notify(this,e,false);stopSelf();}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){ringing=false;main.removeCallbacksAndMessages(null);if(reminderSpeaker!=null){reminderSpeaker.close();reminderSpeaker=null;}if(player!=null){try{player.stop();}catch(Exception ignored){}player.release();player=null;}try{stopForeground(STOP_FOREGROUND_REMOVE);}catch(Exception ignored){}super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
