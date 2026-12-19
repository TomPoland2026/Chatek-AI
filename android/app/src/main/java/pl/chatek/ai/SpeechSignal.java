package pl.chatek.ai;

/** Local PCM preprocessor. Gain and soft-speech activity detection do not change wake-word rules. */
final class SpeechSignal {
    static final float MIN_GAIN=.5f,MAX_GAIN=16f,DEFAULT_GAIN=2.5f;
    static final int DEFAULT_SENSITIVITY=85;
    static final class Config {
        final float maxGain;final int sensitivity;final boolean automatic;final int source;
        Config(float gain,int sensitivity,boolean automatic,int source){
            maxGain=Float.isFinite(gain)?Math.max(MIN_GAIN,Math.min(MAX_GAIN,gain)):DEFAULT_GAIN;
            this.sensitivity=Math.max(0,Math.min(100,sensitivity));this.automatic=automatic;this.source=source==1?1:0;
        }
    }
    static final class Frame {
        final double rawRms,outputRms,gain,threshold,noise;final int peak;final boolean activity;
        Frame(double raw,double output,double gain,double threshold,double noise,int peak,boolean activity){
            this.rawRms=raw;this.outputRms=output;this.gain=gain;this.threshold=threshold;this.noise=noise;this.peak=peak;this.activity=activity;
        }
    }
    private final Config config;
    private double noiseFloor,smoothedGain=1;
    private boolean started;
    // Preserve the old threshold below 85%; 100% now reaches RMS 16. All samples reach ASR.
    static double baseThreshold(int sensitivity){int s=Math.max(0,Math.min(100,sensitivity));return s<=85?260-228*s/100.0:66.2-(66.2-16)*(s-85)/15.0;}
    SpeechSignal(Config config){this.config=config;noiseFloor=25-15*Math.max(0,config.sensitivity-85)/15.0;}
    Frame process(short[] pcm,int count,boolean recognizing){
        int n=Math.min(Math.max(0,count),pcm.length);
        if(n==0)return new Frame(0,0,1,baseThreshold(config.sensitivity),noiseFloor,0,false);
        double total=0;int peak=0;
        for(int i=0;i<n;i++){int v=pcm[i];peak=Math.max(peak,Math.abs(v));total+=(double)v*v;}
        double rms=Math.sqrt(total/n);
        double base=baseThreshold(config.sensitivity);
        if(rms<noiseFloor){noiseFloor=.82*noiseFloor+.18*rms;}
        else if(!recognizing&&rms<Math.max(noiseFloor*2.2,base*1.25)){noiseFloor=.97*noiseFloor+.03*Math.min(450,rms);}
        noiseFloor=Math.max(3,Math.min(450,noiseFloor));
        // A modest relative threshold rejects stable quiet background noise. No hard noise gate is used.
        double threshold=Math.max(base,noiseFloor*(config.sensitivity>85?1.625-.445*(config.sensitivity-85)/15.0:1.55+(100-config.sensitivity)*.005));
        boolean speech=rms>=threshold;
        double requested=config.maxGain;
        if(config.automatic){requested=Math.min(config.maxGain,Math.max(MIN_GAIN,1850/Math.max(1,rms)));}
        double peakSafe=peak==0?config.maxGain:30000.0/peak;
        double desired=Math.min(requested,peakSafe);
        // Reduce quickly for loud speech, recover gradually so noise does not pump audibly.
        if(!started){smoothedGain=desired;started=true;}
        else if(desired<smoothedGain)smoothedGain=desired;
        else smoothedGain+=.35*(desired-smoothedGain);
        double gain=Math.min(smoothedGain,peakSafe),out=0;
        for(int i=0;i<n;i++){int v=(int)Math.round(pcm[i]*gain);v=Math.max(-30000,Math.min(30000,v));pcm[i]=(short)v;out+=(double)v*v;}
        return new Frame(rms,Math.sqrt(out/n),gain,threshold,noiseFloor,peak,speech);
    }
    static double dbfs(double rms){return Math.max(-90,Math.min(0,20*Math.log10(Math.max(1e-9,rms/32768.0))));}
}
