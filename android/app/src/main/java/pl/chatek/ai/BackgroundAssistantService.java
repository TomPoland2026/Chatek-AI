package pl.chatek.ai;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

/** User-started microphone foreground service. No boot receiver, sticky restart or hidden recording. */
public final class BackgroundAssistantService extends Service {
    static final String CHANNEL="chatek_background_assistant";
    static final String START="pl.chatek.ai.action.START_BACKGROUND";
    static final String STOP="pl.chatek.ai.action.STOP_BACKGROUND";
    private static final int NOTICE=2001;
    private static volatile BackgroundAssistantService instance;
    private static volatile boolean starting;
    private static volatile String status="Tryb tła wyłączony";
    private static volatile long revision;private static long startSerial;
    private static Runnable observer;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ExecutorService work;
    private Future<?> pending;
    private Store store;private SharedPreferences prefs;private BackgroundAnswerEngine engine;
    private VoiceCapture voice;private VoiceSpeaker speaker;private PowerManager.WakeLock cpu;
    private boolean running,busy,closing,locationReady;private long request;
    static boolean active(){return starting||instance!=null&&instance.running;}
    static String status(){return status;}
    static long revision(){return revision;}
    static void observe(Runnable listener){observer=listener;}
    private static void changed(){Runnable listener=observer;if(listener!=null)listener.run();}
    static void ensureChannel(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null)return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Chatek — asystent głosowy",NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Widoczny stan mikrofonu i przycisk zatrzymania asystenta");
        channel.setShowBadge(false);channel.enableVibration(false);nm.createNotificationChannel(channel);
    }
    static boolean notificationsAllowed(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null||!nm.areNotificationsEnabled())return false;
        NotificationChannel chan=nm.getNotificationChannel(CHANNEL);
        return chan==null||chan.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    /** Called only by a visible Activity in response to a user tap. */
    static boolean startFromActivity(Activity activity){
        if(active())return true;
        if(activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return false;
        ensureChannel(activity);
        if(!notificationsAllowed(activity))return false;
        starting=true;long serial=++startSerial;status="Uruchamiam nasłuch w tle…";changed();
        try{activity.startForegroundService(new Intent(activity,BackgroundAssistantService.class).setAction(START).putExtra("session",serial));return true;}
        catch(Exception e){starting=false;status="Android nie zezwolił na uruchomienie nasłuchu.";changed();return false;}
    }
    static void stopFromActivity(Context c){
        BackgroundAssistantService s=instance;
        starting=false;startSerial++;
        if(s!=null){s.shutdown("Tryb tła wyłączony");}
        else {c.stopService(new Intent(c,BackgroundAssistantService.class));status="Tryb tła wyłączony";changed();}
    }
    /** All UI callers and service callbacks run on the main looper. */
    static boolean askFromUi(String text){
        BackgroundAssistantService s=instance;if(s==null||!s.running)return false;
        if(s.busy)return false;
        s.ask(text,false);return true;
    }
    static void stopSpeakingFromUi(){BackgroundAssistantService s=instance;if(s!=null&&s.running&&!s.busy){s.request++;if(s.speaker!=null)s.speaker.stop();s.resume(false);}}
    private void update(String text){
        status=text;changed();if(!running||closing)return;
        try{NotificationManager nm=getSystemService(NotificationManager.class);if(nm!=null)nm.notify(NOTICE,notification(text));}catch(Exception ignored){}
    }
    private Notification notification(String body){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPending=PendingIntent.getActivity(this,201,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stopPending=PendingIntent.getService(this,202,new Intent(this,BackgroundAssistantService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        String name=prefs==null?"Chatek":prefs.getString("wakeName","Chatek");
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(name+" — asystent w tle").setContentText(body)
            .setContentIntent(openPending).setOngoing(true).setOnlyAlertOnce(true)
            .setShowWhen(false).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Zatrzymaj",stopPending).build())
            .build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(STOP.equals(action)||!START.equals(action)){shutdown("Tryb tła wyłączony");return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        if(closing||!starting||intent.getLongExtra("session",-1)!=startSerial){shutdown("Tryb tła wyłączony");return START_NOT_STICKY;}
        prefs=AssistantPreferences.get(this);MicSettings.migrate(prefs);
        instance=this;
        try{
            ensureChannel(this);
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||!notificationsAllowed(this)||!PolishModel.ready(this)){
                shutdown("Brak zgody na mikrofon, powiadomień lub polskiego modelu mowy.");return START_NOT_STICKY;
            }
            Notification n=notification("Uruchamiam nasłuch…");
            locationReady=DeviceLocation.allowed(this);
            if(Build.VERSION.SDK_INT>=30){
                int type=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE|(locationReady?ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION:0);
                try{startForeground(NOTICE,n,type);}catch(SecurityException gpsDenied){if(!locationReady)throw gpsDenied;locationReady=false;startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);}
            }else if(Build.VERSION.SDK_INT==29)startForeground(NOTICE,n,locationReady?ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION:0);else startForeground(NOTICE,n);
            running=true;starting=false;
            PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
            if(pm!=null){cpu=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ChatekAI:BackgroundAssistant");cpu.setReferenceCounted(false);cpu.acquire();}
            store=Store.shared(this);engine=new BackgroundAnswerEngine(store,prefs,getApplicationContext(),locationReady);work=Executors.newSingleThreadExecutor();
            speaker=new VoiceSpeaker(this,msg->{if(running)update("Problem z polskim lektorem. Sprawdź ustawienia głosu.");});
            speaker.configure(prefs.getString("ttsVoice",""),prefs.getFloat("ttsRate",1f));speaker.warmUp();
            voice=new VoiceCapture(this,new VoiceCapture.Listener(){
                public void status(String msg){if(running&&!busy)update(msg);}
                public void partial(String value){/* ambient recognition is never written to history or notifications */}
                public void wake(){if(running&&!busy)update("Słucham pytania…");}
                public void wakeOnly(){if(running&&!busy)promptQuestion();else if(running)resume(false);}
                public void question(String value){if(running)ask(value,true);}
                public void ended(){if(running&&!closing)shutdown("Nasłuch zakończony. Otwórz aplikację, aby uruchomić ponownie.");}
            });
            voice.settings(prefs.getString("wakeName","Chatek"),prefs.getString("wakeAliases",""),prefs.getInt("silenceMs",900),MicSettings.read(prefs));
            // Always require the configured wake word in the background, regardless of UI microphone settings.
            voice.start(true,true);update(waiting(false));main.postDelayed(checkVisible,30000);
        }catch(Exception e){shutdown("Nie udało się uruchomić mikrofonu w tle. Sprawdź uprawnienia.");}
        return START_NOT_STICKY;
    }
    private final Runnable checkVisible=new Runnable(){
        public void run(){if(!running)return;if(!notificationsAllowed(BackgroundAssistantService.this)){shutdown("Powiadomienia asystenta zostały wyłączone.");return;}main.postDelayed(this,30000);}
    };
    private boolean online(){
        if(prefs.getBoolean("offline",false))return false;
        ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);if(manager==null)return false;
        Network network=manager.getActiveNetwork();NetworkCapabilities caps=network==null?null:manager.getNetworkCapabilities(network);
        return caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
    private String waiting(boolean follow){
        String name=prefs.getString("wakeName","Chatek");
        return follow?"Powiedz „więcej” lub „"+name+"”":"Czekam na „"+name+"” · mikrofon aktywny";
    }
    private void ask(String raw,boolean spoken){
        if(!running||closing||busy)return;
        String q=raw==null?"":raw.trim();if(q.isEmpty()){resume(false);return;}
        if(!spoken){WakePhrase.Match call=WakePhrase.parse(q,prefs.getString("wakeName","Chatek"),prefs.getString("wakeAliases",""));if(call.found&&!call.question.isEmpty())q=call.question;}
        if(BackgroundAnswerEngine.stopCommand(q)){shutdown("Asystent głosowy wyłączony");return;}
        final String question=WebEngine.limit(q,1500);long token=++request;
        speaker.stop();voice.pause();busy=true;
        store.add(new Store.Message(true,question,"",Collections.emptyList()));revision++;update("Szukam odpowiedzi…");
        boolean network=online();
        pending=work.submit(()->{
            BackgroundAnswerEngine.Answer answer;
            try{answer=engine.reply(question,network);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}catch(Exception e){answer=new BackgroundAnswerEngine.Answer("Nie udało się pobrać informacji. Spróbuj ponownie.","Nie udało się pobrać informacji.",question,Collections.emptyList());}
            if(Thread.currentThread().isInterrupted())return;
            final BackgroundAnswerEngine.Answer result=answer;main.post(()->complete(token,result,spoken));
        });
    }
    private void complete(long token,BackgroundAnswerEngine.Answer answer,boolean spoken){
        if(!running||closing||token!=request)return;busy=false;
        Store.Message msg=new Store.Message(false,SpeechText.display(answer.text),answer.query,answer.sources);store.add(msg);revision++;changed();
        boolean aloud=prefs.getBoolean("autoRead",true)&&(spoken||prefs.getBoolean("readTyped",false));
        boolean single=spoken&&prefs.getBoolean("oneVoiceAnswer",false);
        if(aloud){
            // No simultaneous microphone capture while speaking in the background.
            voice.pause();update("Czytam odpowiedź…");boolean follow=!answer.sources.isEmpty()&&prefs.getBoolean("followUpVoice",true);
            boolean offer=prefs.getBoolean("offerMoreVoice",true)&&!answer.sources.isEmpty()&&FollowUpEngine.hasMore(answer.sources,answer.query,store.priorAnswers(msg));
            String speech=answer.spoken+(offer?". Mam więcej informacji. "+(follow&&!single?"Powiedz więcej.":"Zapytaj o więcej."):"");
            speaker.speak(speech,()->main.postDelayed(()->{if(running&&token==request){if(single)shutdown("Nasłuch zakończony po odpowiedzi.");else resume(follow);}},300));
        }else if(single)shutdown("Nasłuch zakończony po odpowiedzi.");else resume(!answer.sources.isEmpty());
    }
    private void promptQuestion(){
        final VoiceCapture active=voice;if(!running||closing||busy||active==null||!active.running())return;
        long token=++request;speaker.stop();update("Usłyszano imię — Słucham…");
        speaker.speakPrompt("Słucham.",()->main.postDelayed(()->{
            if(!running||closing||busy||token!=request||voice!=active||!active.running())return;
            int seconds=WakeDetector.clampQuestionSeconds(prefs.getInt("wakeQuestionSeconds",20));update("Słucham pytania ("+seconds+" s)…");active.resumeQuestion(WakeDetector.questionMillis(seconds));
        },180));
    }
    private void resume(boolean follow){
        if(!running||closing||busy)return;
        if(voice==null||!voice.running()){shutdown("Mikrofon zatrzymany. Uruchom asystenta ponownie.");return;}
        voice.interruptOnly(false);boolean window=follow&&prefs.getBoolean("followUpVoice",true);if(window)voice.resumeFollowUp(30000);else voice.resume();update(waiting(window));
    }
    private void shutdown(String reason){
        if(closing)return;closing=true;running=false;starting=false;request++;busy=false;
        if(pending!=null)pending.cancel(true);if(work!=null)work.shutdownNow();
        if(voice!=null){voice.stop();voice=null;}if(speaker!=null){speaker.close();speaker=null;}
        if(cpu!=null){if(cpu.isHeld())cpu.release();cpu=null;}
        main.removeCallbacksAndMessages(null);if(instance==this)instance=null;
        try{stopForeground(STOP_FOREGROUND_REMOVE);}catch(Exception ignored){}
        status=reason;changed();stopSelf();
    }
    @Override public void onDestroy(){shutdown("Tryb tła wyłączony");super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
