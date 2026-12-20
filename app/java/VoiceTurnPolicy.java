import java.io.ByteArrayOutputStream;

/** Post-wake only. No socket, Android, disk, transcript, or idle audio in these buffers. */
final class VoiceTurnPolicy {
    static final int RATE=16000, HZ_PER_MS=16;
    static final int WAKE_WINDOW_MS=260, WAKE_VOICE_MS=65;
    // Ignore our own readout of the wake phrase (including punctuation/spacing between words).
    static boolean mentionsWake(String s){return s!=null && s.replaceAll("[\\p{P}\\p{Z}\\s]","").contains("小赫小赫");}
    static double level(short[] pcm,int count) {
        if(count<4)return 0;
        double sum=0,mean=0;int n=count/2;
        for(int i=0;i<count;i+=2){double x=pcm[i];sum+=x*x;mean+=x;}
        return Math.sqrt(Math.max(0,sum/n-(mean/n)*(mean/n)));
    }
    static final class Prefix {
        final int cap; final ByteArrayOutputStream out;
        Prefix(int ms){cap=ms*64;out=new ByteArrayOutputStream(cap);}
        void add(short[] p,int n){int limit=Math.min(n,(cap-out.size())/2)&~1;
            for(int i=0;i<limit;i++){out.write(p[i]&255);out.write((p[i]>>>8)&255);}}
        byte[] take(){byte[] b=out.toByteArray();clear();return b;}
        void clear(){out.reset();}
    }
    static final class WakeWindow {
        final Prefix audio=new Prefix(WAKE_WINDOW_MS+20); int samples,voiced;
        final double threshold;
        WakeWindow(double idleFloor){threshold=Math.max(28,Math.min(220,idleFloor*2.1));}
        void offer(short[] pcm,int count){
            audio.add(pcm,count);int n=count/2;samples+=n;
            if(level(pcm,count)>=threshold)voiced+=n;else voiced=Math.max(0,voiced-2*n);
        }
        boolean speaking(){return voiced>=WAKE_VOICE_MS*HZ_PER_MS;}
        boolean done(){return speaking()||samples>=WAKE_WINDOW_MS*HZ_PER_MS;}
    }
    /** Probe only on confirmed platform echo control; microphone is never networked during audible playback.
     * A preliminary candidate can duck TTS, but only continued speech after a silent guard may interrupt it. */
    static final class Barge {
        static final int NONE=0, DUCK=1, RESTORE=2, INTERRUPT=3;
        static final int SETTLE=250, ECHO_TAIL=140, CONFIRM=85, PROBE_MAX=310, COOLDOWN=1500;
        final Prefix clean=new Prefix(400),thinking=new Prefix(400);
        long began=-1,duckAt=-1,cooldown;int voiced;double floor=12;
        boolean sounded;
        void reset(){began=-1;duckAt=-1;voiced=0;floor=12;sounded=false;clean.clear();thinking.clear();}
        int step(long now,short[] pcm,int n,boolean sound,boolean echoControl) {
            if(began<0||sounded!=sound){reset();began=now;sounded=sound;}
            if(sound&&!echoControl)return NONE;
            double v=level(pcm,n);
            if(duckAt>=0){
                if(now-duckAt<ECHO_TAIL)return NONE;
                if(v>=Math.max(34,Math.min(floor*2,130))){
                    clean.add(pcm,n);voiced+=n/2;
                    if(voiced>=CONFIRM*HZ_PER_MS){duckAt=-1;cooldown=now+COOLDOWN;return INTERRUPT;}
                }else {voiced=0;clean.clear();}
                if(now-duckAt>=PROBE_MAX){duckAt=-1;voiced=0;clean.clear();cooldown=now+COOLDOWN;return RESTORE;}
                return NONE;
            }
            if(now-began<SETTLE||now<cooldown){floor=.92*floor+.08*Math.min(v,350);return NONE;}
            double threshold=sound?Math.max(64,Math.min(1100,3.5*floor+18)):Math.max(32,Math.min(240,2.2*floor+10));
            if(v>=threshold){
                voiced+=n/2;
                if(!sound)thinking.add(pcm,n);
            }else{
                floor=.97*floor+.03*Math.min(v,400);voiced=Math.max(0,voiced-n);
                if(!sound){if(voiced==0)thinking.clear();else thinking.add(pcm,n);}
            }
            if(voiced<(sound?120:130)*HZ_PER_MS)return NONE;
            voiced=0;
            if(!sound){cooldown=now+COOLDOWN;return INTERRUPT;}
            duckAt=now;clean.clear();return DUCK;
        }
        byte[] confirmed(){return (sounded?clean:thinking).take();}
    }
}
