package pl.chatek.ai;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.*;

public class Mic21Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    static short[] pcm(int amplitude){short[] p=new short[1600];for(int i=0;i<p.length;i++)p[i]=(short)((i%2==0?1:-1)*amplitude);return p;}
    static SharedPreferences prefs(Map<String,Object> vals){
        return (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
            if(m.getName().startsWith("get")&&a!=null&&a.length==2)return vals.getOrDefault((String)a[0],a[1]);
            if(m.getName().equals("edit"))return Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(e,em,ea)->{
                if(em.getName().startsWith("put")){vals.put((String)ea[0],ea[1]);return e;}return null;});
            return null;
        });
    }
    public static void main(String[] args){
        SpeechSignal.Config c=new SpeechSignal.Config(6,100,true,0);
        SpeechSignal s=new SpeechSignal(c);
        short[] q=pcm(80);SpeechSignal.Frame f=s.process(q,q.length,false);
        check(f.activity,"quiet sound detected");
        check(f.outputRms>=f.rawRms*5.9,"quiet sound amplified 6x");
        check(f.threshold<80,"quiet threshold");
        SpeechSignal.Frame low=new SpeechSignal(new SpeechSignal.Config(6,0,true,0)).process(pcm(80),1600,false);
        check(!low.activity,"low sensitivity ignores quiet activity");
        check(low.outputRms>400,"no hard gate on samples");
        check(SpeechSignal.baseThreshold(100)==16,"high sensitivity threshold");
        check(SpeechSignal.baseThreshold(0)==260,"low sensitivity threshold");
        short[] loud=pcm(32000);SpeechSignal.Frame l=s.process(loud,1600,true);
        check(l.outputRms<=30000,"limit loud signal");
        check(Math.abs(loud[0])<=30000,"clipping limiter");
        check(l.gain<1,"automatic gain attenuates loud input");
        for(int i=0;i<15;i++)f=s.process(pcm(80),1600,true);
        check(f.gain>5.9,"gain recovers");
        SpeechSignal.Frame sil=s.process(pcm(0),1600,false);
        check(!sil.activity&&sil.outputRms==0,"silence preserved");
        SpeechSignal.Frame manual=new SpeechSignal(new SpeechSignal.Config(3.5f,95,false,1)).process(pcm(100),1600,false);
        check(manual.outputRms==350,"manual gain");
        check(new SpeechSignal.Config(20,200,false,3).maxGain==16,"maximum clamp");
        check(new SpeechSignal.Config(-1,-1,false,3).sensitivity==0,"sensitivity clamp");
        check(new SpeechSignal.Config(Float.NaN,90,true,0).maxGain==2.5,"NaN safety");
        check(MicSettings.sliderGain(55)==6,"previous 6x slider remains valid");
        check(MicSettings.sliderGain(0)==.5f,"min slider");
        check(MicSettings.gainProgress(2.5f)==20,"default slider");
        check(SpeechSignal.dbfs(0)==-90,"silence dbfs");
        Map<String,Object> values=new HashMap<>();values.put("sensitivity",1.5f);values.put("wakeName","Busia");
        SharedPreferences p=prefs(values);MicSettings.migrate(p);
        check(MicSettings.read(p).maxGain==2.5f,"upgrade old settings");
        check(MicSettings.read(p).sensitivity==85,"default voice sensitivity");
        check("Busia".equals(values.get("wakeName")),"wake name remains unchanged");
        MicSettings.write(p.edit(),new SpeechSignal.Config(1,70,false,1)).apply();MicSettings.migrate(p);
        SpeechSignal.Config saved=MicSettings.read(p);
        check(saved.maxGain==1&&saved.sensitivity==70&&!saved.automatic&&saved.source==1,"saved choices remain");
        System.out.println("Mic21Test: "+checks+" checks passed");
    }
}
