package pl.chatek.ai;

import android.content.Context;
import android.media.*;
import android.os.*;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.IOException;

/** Local microphone for visible activity or explicit foreground service; pauses during answers. */
final class VoiceCapture {
    interface Listener {
        void status(String s);void partial(String s);void question(String s);
        default void wake(){}
        /** Capture is paused. The caller plays the prompt, then calls resumeQuestion. */
        default void wakeOnly(){}
        void ended();
    }
    private final Context context;private final Listener listener;private final Handler main=new Handler(Looper.getMainLooper());private final Object monitor=new Object();
    private volatile boolean running,paused,continuous,wakeWord,interruptOnly,calibration;private volatile String word="Chatek",aliases="";
    private volatile long followUntil=0,questionUntil=0;private volatile int silenceMs=900;private volatile SpeechSignal.Config micConfig=new SpeechSignal.Config(SpeechSignal.DEFAULT_GAIN,SpeechSignal.DEFAULT_SENSITIVITY,true,0);private volatile AudioRecord recorder;private volatile long epoch=0;private Thread worker;
    VoiceCapture(Context c,Listener listener){context=c.getApplicationContext();this.listener=listener;}
    void settings(String name,int silence,float gain){settings(name,"",silence,gain);}
    void settings(String name,String variants,int silence,float gain){settings(name,variants,silence,new SpeechSignal.Config(gain,SpeechSignal.DEFAULT_SENSITIVITY,true,0));}
    void settings(String name,String variants,int silence,SpeechSignal.Config config){word=name;aliases=variants==null?"":variants;silenceMs=Math.max(500,Math.min(2500,silence));micConfig=config;}
    void interruptOnly(boolean on){interruptOnly=on;if(on){followUntil=0;questionUntil=0;}}
    void startCalibration(){calibration=true;start(false,false);}
    void resumeFollowUp(int timeoutMs){synchronized(monitor){if(!running)return;questionUntil=0;followUntil=continuous&&!interruptOnly?SystemClock.elapsedRealtime()+Math.max(0,timeoutMs):0;paused=false;monitor.notifyAll();}}
    void resumeQuestion(int timeoutMs){synchronized(monitor){if(!running||!continuous)return;interruptOnly=false;followUntil=0;questionUntil=SystemClock.elapsedRealtime()+Math.max(5000,Math.min(120000,timeoutMs));paused=false;monitor.notifyAll();}}
    boolean running(){return running;}boolean continuous(){return continuous;}
    void start(boolean repeat,boolean wake){if(running||worker!=null&&worker.isAlive())return;continuous=repeat;wakeWord=wake;running=true;paused=false;worker=new Thread(this::run,"Chatek-Voice");worker.start();}
    void pause(){synchronized(monitor){followUntil=0;questionUntil=0;if(paused)return;paused=true;epoch++;AudioRecord r=recorder;if(r!=null)try{r.stop();}catch(Exception ignored){}monitor.notifyAll();}}
    void resume(){synchronized(monitor){if(!running)return;followUntil=0;questionUntil=0;paused=false;monitor.notifyAll();}}
    void stop(){synchronized(monitor){followUntil=0;questionUntil=0;running=false;paused=false;epoch++;AudioRecord r=recorder;if(r!=null)try{r.stop();}catch(Exception ignored){}monitor.notifyAll();}}
    private void status(String s){long e=epoch;main.post(()->{if(running&&e==epoch)listener.status(s);});}
    private String waitingStatus(){
        if(calibration)return "Powiedz wyłącznie swoje hasło…";
        if(questionUntil>SystemClock.elapsedRealtime())return "Słucham pytania ("+Math.max(1,(questionUntil-SystemClock.elapsedRealtime()+999)/1000)+" s)…";
        if(followUntil>SystemClock.elapsedRealtime()&&wakeWord&&continuous&&!interruptOnly)return "Powiedz „więcej” lub „"+word+"”";
        return (wakeWord&&continuous)||interruptOnly?"Czekam na „"+word+"” — powiedz imię albo imię i pytanie":"Nasłuchuję. Zadaj pytanie po polsku.";
    }
    static AudioRecord openMic(SpeechSignal.Config config)throws IOException{int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("Mikrofon nie obsługuje 16 kHz.");int source=config.source==1?MediaRecorder.AudioSource.MIC:MediaRecorder.AudioSource.VOICE_RECOGNITION;AudioRecord r=new AudioRecord.Builder().setAudioSource(source).setAudioFormat(new AudioFormat.Builder().setSampleRate(16000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).setBufferSizeInBytes(Math.max(min,6400)).build();if(r.getState()!=AudioRecord.STATE_INITIALIZED){r.release();throw new IOException("Nie można otworzyć mikrofonu.");}return r;}
    private String focusedGrammar(Model model,WakeDetector detector,boolean math){
        if((!continuous&&!math)||calibration)return null;
        try{
            // The installed small Polish model has a dynamic grammar graph. Fall back
            // to open vocabulary when a custom/incompatible model cannot build the grammar.
            if(!new java.io.File(PolishModel.modelDir(context),"graph/Gr.fst").isFile())return null;
            String grammar;
            try{
                // The native Vosk library exposes the lexicon lookup even though its
                // Java wrapper does not. Exclude unsupported spellings as entire phrases.
                com.sun.jna.Function find=com.sun.jna.NativeLibrary.getInstance("vosk").getFunction("vosk_model_find_word");
                java.util.Map<String,Boolean> known=new java.util.HashMap<>();
                java.util.function.Predicate<String> knownWord=w->known.computeIfAbsent(w,key->find.invokeInt(new Object[]{model.getPointer(),key})>=0);grammar=math?MathSpeech.grammar(knownWord):detector.grammar(knownWord);
            }catch(RuntimeException|LinkageError unavailable){grammar=math?MathSpeech.grammar(w->true):detector.grammar();}
            if(grammar==null)return null;
            return grammar;
        }catch(RuntimeException|LinkageError e){return null;}
    }
    private String focusedResult(Model model,String grammar,short[] clip){
        if(grammar==null||clip.length<2400)return "";
        // A fresh decoder is needed here: Vosk reset() can preserve the
        // accumulated word timestamps from previous clips.
        try(Recognizer focused=new Recognizer(model,16000f,grammar)){
            focused.setWords(true);boolean endpoint=focused.acceptWaveForm(clip,clip.length);
            return endpoint?focused.getResult():focused.getFinalResult();
        }catch(IOException|RuntimeException|LinkageError e){return "";}
    }
    private boolean focusedMatch(Model model,String grammar,WakeDetector detector,WakeDetector.AudioWindow audio,String general,double ordinary,long span,int frames){
        if(grammar==null||!detector.canTryFocused(general,ordinary,span,frames))return false;
        return detector.acceptFocused(general,ordinary,focusedResult(model,grammar,audio.snapshot()),span,frames);
    }
    private void run(){
        String failure=null;
        WakeDetector detector=new WakeDetector(word,aliases);
        try(Model model=new Model(PolishModel.modelDir(context).getAbsolutePath());Recognizer recognizer=new Recognizer(model,16000f) ){
            String grammar=focusedGrammar(model,detector,false);String mathGrammar=focusedGrammar(model,detector,true);
            recognizer.setWords(true);short[] data=new short[1600];int retries=0;
            WakeDetector.AudioWindow audio=new WakeDetector.AudioWindow(56000);
            WakeDetector.AudioWindow pre=new WakeDetector.AudioWindow(4800);
            WakeDetector.PrefixAudio prefix=new WakeDetector.PrefixAudio(44800);
            WakeDetector.PrefixAudio questionAudio=new WakeDetector.PrefixAudio(248000);
            while(running){
                synchronized(monitor){while(running&&paused)monitor.wait(250);}
                if(!running)break;
                long session=epoch;AudioRecord r=null;
                try{
                    SpeechSignal signal=new SpeechSignal(micConfig);r=openMic(micConfig);
                    synchronized(monitor){if(!running||paused||session!=epoch)continue;recorder=r;r.startRecording();}
                    if(r.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING){if(session!=epoch||paused||!running)continue;throw new IOException("Mikrofon nie działa.");}
                    recognizer.reset();audio.clear();pre.clear();prefix.clear();questionAudio.clear();status(waitingStatus());
                    String current="";long utteranceStart=0,lastPartial=0,lastSound=0,lastEvidence=0,lastFocused=0;int soundFrames=0;boolean alarmWasRinging=false;
                    while(running&&!paused&&session==epoch){
                        int n=r.read(data,0,data.length,AudioRecord.READ_BLOCKING);
                        if(!running||paused||session!=epoch)break;
                        if(n<0)throw new IOException("Błąd odczytu mikrofonu: "+n);if(n==0)continue;retries=0; 
                        if(AlarmRingService.ringing()){
                            if(!alarmWasRinging){recognizer.reset();audio.clear();prefix.clear();questionAudio.clear();pre.clear();utteranceStart=0;lastSound=0;lastEvidence=0;current="";soundFrames=0;alarmWasRinging=true;}
                            continue;
                        }
                        if(alarmWasRinging){recognizer.reset();alarmWasRinging=false;status(waitingStatus());}
                        long now=SystemClock.elapsedRealtime();
                        if(questionUntil>0&&!WakeDetector.windowAllows(questionUntil,now,utteranceStart)){questionUntil=0;status(waitingStatus());}
                        if(followUntil>0&&now>=followUntil){followUntil=0;status(waitingStatus());}
                        boolean gated=(wakeWord&&continuous)||interruptOnly;
                        boolean asking=WakeDetector.windowAllows(questionUntil,now,utteranceStart);
                        boolean waitingForName=gated&&!asking&&!calibration;
                        SpeechSignal.Frame frame=signal.process(data,n,!current.isEmpty());
                        if(frame.activity){lastSound=now;soundFrames++;if(utteranceStart==0){utteranceStart=now;short[] before=pre.snapshot();prefix.add(before,before.length);questionAudio.add(before,before.length);}}
                        if(waitingForName){audio.add(data,n);if(utteranceStart>0)prefix.add(data,n);}if(utteranceStart>0)questionAudio.add(data,n);pre.add(data,n);
                        boolean complete=recognizer.acceptWaveForm(data,n);
                        if(!complete&&now-lastPartial>=200){
                            lastPartial=now;String previous=current;current=new JSONObject(recognizer.getPartialResult()).optString("partial","").trim();
                            if(!current.isEmpty()){if(utteranceStart==0){utteranceStart=now;short[] before=pre.snapshot();prefix.add(before,before.length);questionAudio.add(before,before.length);}if(!current.equals(previous)||lastEvidence==0)lastEvidence=now;}
                            if(!gated||asking||detector.speechMatch(current).found||detector.isStandalone(current)||(followUntil>now&&!interruptOnly&&FollowUpCommand.accepts(current))){
                                final String display=current;main.post(()->{if(running&&!paused&&session==epoch)listener.partial(display);});
                            }
                        }
                        boolean forced=!complete&&WakeDetector.forceEndpoint(now,utteranceStart,lastSound,lastEvidence,silenceMs,waitingForName,detector.isStandalone(current));
                        // Quiet or noisy input may never produce a reliable open-vocabulary endpoint.
                        // Occasionally check a short, stable name-like utterance, but never interrupt
                        // a continuing question or activate on silence.
                        boolean early=false;
                        if(!complete&&!forced&&waitingForName&&grammar!=null&&utteranceStart>0&&now-utteranceStart>=650&&now-utteranceStart<=2600&&now-lastFocused>=650&&now-Math.max(lastSound,lastEvidence)>=450){
                            lastFocused=now;
                            early=focusedMatch(model,grammar,detector,audio,current,0.75,now-utteranceStart+100,soundFrames);
                            forced=early;
                        }
                        if(complete||forced){
                            String generalJson=complete?recognizer.getResult():recognizer.getFinalResult();
                            String words=new JSONObject(generalJson).optString("text","").trim();
                            if(forced)recognizer.reset();
                            asking=WakeDetector.windowAllows(questionUntil,now,utteranceStart);
                            long span=utteranceStart>0?now-utteranceStart+100:0;
                            WakePhrase.Match match=calibration?new WakePhrase.Match(false,words):detector.speechMatch(words);
                            boolean standalone=waitingForName&&(detector.isStandalone(words)||early&&detector.canTryFocused(words,WakeDetector.ordinaryConfidence(generalJson,words),span,soundFrames));
                            // Preserve the full question if the general decoder heard a clear name + command.
                            if(match.found&&!match.question.isEmpty())standalone=false;
                            if(waitingForName&&!standalone&&!match.found&&grammar!=null){
                                double confidence=WakeDetector.prefixConfidence(generalJson,words);
                                if(detector.canTryInline(words,confidence)){
                                    match=detector.recoverInline(words,confidence,focusedResult(model,grammar,prefix.snapshot()));
                                    // Empty question here deliberately means ask again after Słucham,
                                    // rather than execute text with an uncertain boundary.
                                    if(match.found&&match.question.isEmpty())standalone=true;
                                }
                            }
                            // Rescore only brief potential name calls, never execute a query from the restricted grammar.
                            if(!standalone&&waitingForName&&!match.found){
                                // Decode the last few seconds even if steady noise kept the earlier
                                // utterance open. Still require real sound and short spoken text.
                                long effectiveSpan=Math.min(span,WakeDetector.MAX_FOCUSED_MS);
                                standalone=focusedMatch(model,grammar,detector,audio,words,WakeDetector.ordinaryConfidence(generalJson,words),effectiveSpan,soundFrames);
                            }
                            if(waitingForName&&match.found&&!match.question.isEmpty()&&WakeDetector.commandUncertain(generalJson,match.question)){standalone=true;}
                            // Question intentionally constrained only when the normal decoder
                            // already heard a calculator command but couldn't parse it.
                            if(!standalone&&!calibration&&(!gated||asking)&&mathGrammar!=null&&MathSpeech.canTry(words)){
                                String repaired=MathSpeech.recover(words,focusedResult(model,mathGrammar,questionAudio.snapshot()));
                                if(repaired!=null){words=repaired;match=detector.speechMatch(words);}
                            }
                            utteranceStart=0;current="";lastSound=0;lastEvidence=0;soundFrames=0;audio.clear();prefix.clear();questionAudio.clear();pre.clear();lastFocused=0;
                            if(standalone){
                                long token;
                                synchronized(monitor){if(!running||paused||session!=epoch)break;paused=true;questionUntil=0;followUntil=0;token=++epoch;}
                                main.post(()->{if(running&&paused&&epoch==token)listener.wakeOnly();});break;
                            }
                            if(words.isEmpty())continue;
                            if(gated){
                                if(asking&&match.found&&match.question.isEmpty()){status(waitingStatus());continue;}
                                if(match.found){
                                    words=match.question;
                                    main.post(()->{if(running)listener.wake();});
                                }else if(!asking&&!(followUntil>now&&!interruptOnly&&FollowUpCommand.accepts(words)))continue;
                            }else if(!calibration&&match.found&&!match.question.isEmpty())words=match.question;
                            if(words.trim().length()<2)continue;
                            final String question=words.trim();synchronized(monitor){if(!running||paused||session!=epoch)break;paused=true;followUntil=0;questionUntil=0;epoch++;if(!continuous)running=false;}
                            main.post(()->listener.question(question));break;
                        }
                    }
                }catch(Exception e){
                    if(!running||paused||session!=epoch)continue;
                    if(++retries>2)throw e;status("Ponownie otwieram mikrofon…");Thread.sleep(450);
                }finally{
                    synchronized(monitor){if(recorder==r)recorder=null;}
                    if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}
                }
            }
        }catch(Exception e){if(running)failure=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
        finally{running=false;paused=false;String message=failure;main.post(()->{if(message!=null)listener.status("Błąd nasłuchu: "+message);listener.ended();});}
    }
}
