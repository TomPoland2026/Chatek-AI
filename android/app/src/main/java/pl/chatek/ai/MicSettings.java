package pl.chatek.ai;

import android.content.SharedPreferences;

final class MicSettings {
    static final String VERSION="micSensitivity21";
    static SpeechSignal.Config read(SharedPreferences prefs){
        float gain=prefs.getFloat("sensitivity",SpeechSignal.DEFAULT_GAIN);
        // The previous slider topped out at 1.5x (recognizer at 1.7x). Upgrade old values once.
        if(!prefs.getBoolean(VERSION,false))gain=Math.max(gain,SpeechSignal.DEFAULT_GAIN);
        return new SpeechSignal.Config(gain,prefs.getInt("voiceSensitivity",SpeechSignal.DEFAULT_SENSITIVITY),prefs.getBoolean("autoMicGain",true),prefs.getInt("micSource",0));
    }
    static void migrate(SharedPreferences prefs){if(!prefs.getBoolean(VERSION,false))write(prefs.edit(),read(prefs)).apply();}
    static SharedPreferences.Editor write(SharedPreferences.Editor editor,SpeechSignal.Config c){
        return editor.putFloat("sensitivity",c.maxGain).putInt("voiceSensitivity",c.sensitivity).putBoolean("autoMicGain",c.automatic).putInt("micSource",c.source).putBoolean(VERSION,true);
    }
    static int maxProgress(){return gainProgress(SpeechSignal.MAX_GAIN);}
    static int gainProgress(float gain){return Math.round((gain-SpeechSignal.MIN_GAIN)*10);}
    static float sliderGain(int value){return Math.max(SpeechSignal.MIN_GAIN,Math.min(SpeechSignal.MAX_GAIN,SpeechSignal.MIN_GAIN+value/10f));}
}
