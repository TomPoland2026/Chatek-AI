package pl.chatek.ai;
import android.content.Context;
import android.os.*;
import android.speech.tts.*;
import java.util.*;

final class VoiceSpeaker {
    final Handler main=new Handler(Looper.getMainLooper());
    interface Problem{void report(String message);}
    private final Context context;private String voiceName="";private float rate=1f;private Runnable voiceListCallback;private final Problem problem;private TextToSpeech tts;private boolean ready,initializing;private Runnable completion;private String pending,id;private long seq;
    VoiceSpeaker(Context c,Problem p){context=c.getApplicationContext();problem=p;}
    void configure(String voice,float speed){voiceName=voice;rate=Math.max(.6f,Math.min(1.6f,speed));}
    void listVoices(Runnable callback){voiceListCallback=callback;if(tts==null)init();else if(!initializing){voiceListCallback=null;callback.run();}}
    List<String> voices(){List<String> names=new ArrayList<>();if(!ready||tts==null)return names;try{Set<Voice> set=tts.getVoices();if(set!=null)for(Voice v:set)if(v.getLocale().getLanguage().equals("pl")&&!v.isNetworkConnectionRequired()&&(v.getFeatures()==null||!v.getFeatures().contains("notInstalled")))names.add(v.getName());}catch(Exception ignored){}Collections.sort(names);return names;}
    void speak(String text,Runnable ended){stop();pending=text;completion=ended;id="chatek-"+(++seq);if(tts==null)init();else if(!initializing)play();String requested=id;main.postDelayed(()->{if(requested!=null&&requested.equals(id)&&pending!=null&&initializing){problem.report("Synteza mowy nie odpowiada. Wznawiam nasłuch.");done(requested);}},12000);}
    void warmUp(){if(tts==null)init();}
    void speakPrompt(String text,Runnable ended){
        speak(text,ended);String requested=id;
        main.postDelayed(()->{if(requested!=null&&requested.equals(id)){if(tts!=null)tts.stop();done(requested);}},5500);
    }
    private void init(){initializing=true;tts=new TextToSpeech(context,status->main.post(()->{initializing=false;if(tts==null)return;ready=status==TextToSpeech.SUCCESS;if(ready){tts.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){public void onStart(String s){}public void onDone(String s){main.post(()->done(s));}public void onError(String s){main.post(()->failedPart(s));}public void onError(String s,int code){main.post(()->failedPart(s));}public void onStop(String s,boolean interrupted){main.post(()->{if(s!=null&&id!=null&&(s.equals(id)||s.startsWith(id+"-part-")))done(id);});}});}Runnable cb=voiceListCallback;voiceListCallback=null;if(cb!=null)cb.run();play();}));}
    private void play(){if(pending==null)return;if(!ready){fail();return;}Voice voice=null;try{Set<Voice> voices=tts.getVoices();if(voices!=null)for(Voice v:voices)if(v.getLocale().getLanguage().equals("pl")&&!v.isNetworkConnectionRequired()&&(v.getFeatures()==null||!v.getFeatures().contains("notInstalled"))){if(voice==null||v.getName().equals(voiceName))voice=v;if(v.getName().equals(voiceName))break;}if(voice==null||tts.setVoice(voice)==TextToSpeech.ERROR){fail();return;}tts.setSpeechRate(rate);String current=id;List<String> chunks=SpeechText.chunks(pending,Math.min(2600,TextToSpeech.getMaxSpeechInputLength()-20));pending=null;
        if(chunks.isEmpty()){done(current);return;}int length=0;
        for(int i=0;i<chunks.size();i++){String part=chunks.get(i),uid=i==chunks.size()-1?current:current+"-part-"+i;length+=part.length();if(tts.speak(part,i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,uid)==TextToSpeech.ERROR){tts.stop();fail();return;}}
        main.postDelayed(()->{if(current.equals(id)){if(tts!=null)tts.stop();done(current);}},Math.max(30000,Math.min(720000,length*150L)));}catch(Exception e){fail();}}
    private void failedPart(String s){if(s!=null&&id!=null&&(s.equals(id)||s.startsWith(id+"-part-"))){if(tts!=null)tts.stop();fail();}}
    private void fail(){problem.report("Brak działającego polskiego głosu offline. Zainstaluj go w ustawieniach syntezy mowy Androida.");done(id);}
    private void done(String s){if(s==null||!s.equals(id))return;Runnable cb=completion;completion=null;pending=null;id=null;if(cb!=null)cb.run();}
    void stop(){id=null;completion=null;pending=null;if(tts!=null)tts.stop();}
    void close(){stop();if(tts!=null){tts.shutdown();tts=null;}}
}
