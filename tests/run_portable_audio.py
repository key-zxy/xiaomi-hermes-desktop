"""Hardware-independent microphone negotiation, native fallback, and live relay-wire tests.
Usage: python tests/run_portable_audio.py [path/to/JDK/bin]
Only synthetic PCM and loopback are used. No Android device, model or account needed.
"""
from pathlib import Path
import os, shutil, subprocess, sys, tempfile

ROOT = Path(__file__).resolve().parents[1]
# Deliberately small, deterministic Android driver + UI fixtures. The tested negotiation,
# converter, turn lifecycle, authenticated wire and AudioEndpoint sender are production code.
STUBS = {
    "android/media/AudioFormat": r'''public final class AudioFormat {public static final int CHANNEL_IN_STEREO=12,CHANNEL_IN_MONO=16,CHANNEL_OUT_MONO=4,ENCODING_PCM_16BIT=2;}''',
    "android/media/MediaRecorder": r'''public final class MediaRecorder {public static final class AudioSource{public static final int MIC=1;}}''',
    "android/media/AudioManager": r'''public final class AudioManager {public static final int STREAM_MUSIC=3;}''',
    "android/media/AudioRecord": r'''public class AudioRecord {
 public static final int STATE_INITIALIZED=1,READ_NON_BLOCKING=1,RECORDSTATE_RECORDING=3;
 public static volatile int created,released,queries,rate,channels,bad;public static volatile boolean deny;
 final int hz,ch;final boolean works;boolean live;
 static int n(int mask){return mask==AudioFormat.CHANNEL_IN_MONO?1:2;}
 static boolean supported(int hz,int ch){return hz==rate&&(channels==0||channels==ch);}
 public static void reset(int h,int c){created=released=queries=bad=0;rate=h;channels=c;deny=false;}
 public static int getMinBufferSize(int h,int mask,int fmt){queries++;return (bad!=0||supported(h,n(mask)))?1024:-2;}
 public AudioRecord(int src,int h,int cfg,int fmt,int bytes){if(deny)throw new SecurityException();hz=h;ch=n(cfg);works=supported(h,ch);created++;}
 public int getState(){return works||bad==2?1:0;}public int getRecordingState(){return live?3:1;}
 public void startRecording(){live=works;}public void stop(){live=false;}public void release(){released++;}
 public int getSampleRate(){return hz;}public int getChannelCount(){return ch;}
 public int read(short[] a,int off,int count,int mode){
  if(!live)return -3;android.os.SystemClock.sleep(3);for(int i=0;i<count;i++)a[off+i]=(short)(ch==2&&i%2==1?0x45a9:0x1234);return count;
 }
}''',
    "android/media/AudioTrack": r'''public class AudioTrack {
 public static final int STATE_INITIALIZED=1,MODE_STREAM=1,WRITE_NON_BLOCKING=1;int head;public static volatile boolean manual;public static volatile int rendered,queued;
 public AudioTrack(int a,int b,int c,int d,int e,int f){}public static int getMinBufferSize(int a,int b,int c){return 960;}
 public int write(short[] p,int o,int n,int mode){head+=n;if(manual)queued=head;return n;}public int setVolume(float v){return 0;}public int getState(){return 1;}
 public int getUnderrunCount(){return 0;}public int getPlaybackHeadPosition(){return manual?rendered:head;}
 public void play(){}public void stop(){}public void pause(){}public void flush(){head=0;if(manual){rendered=0;queued=0;}}public void release(){}
}''',
    "android/os/SystemClock": r'''public class SystemClock {public static long elapsedRealtime(){return System.nanoTime()/1000000;}public static void sleep(long ms){try{Thread.sleep(ms);}catch(InterruptedException e){Thread.currentThread().interrupt();}}}''',
    "android/util/Log": r'''public class Log {public static int i(String t,String m){return 0;}public static int w(String t,String m){return 0;}}''',
    "local/xiaohe/relay/FaceBus": r'''public class FaceBus {
 public static volatile int completed;public static void voiceStarted(){} public static void voiceFinished(){completed++;}public static void captureReady(){}
 public static void level(short[] p,int off,int n,int stride,float gain){}public static void microphoneLevel(float v){}
 public static volatile long rendered,queued;public static volatile boolean sealed; public static volatile int drained,resets;
 public static void replyProgress(long played,long submitted,boolean end){queued=submitted;sealed=end;rendered=played;}public static void replyDrained(){drained++;} public static void resetCaption(){rendered=queued=0;sealed=false;resets++;}public static void transcription(org.json.JSONObject p){}
}''',
    "local/xiaohe/relay/DeviceProfile": r'''public class DeviceProfile {public static boolean speaker;public static boolean isSpeakerMode(Object c){return speaker;}public static boolean speakerMicrophone(Object c){return speaker;}}''',
    "local/xiaohe/relay/WakePrompt": r'''public class WakePrompt {
 public static boolean safeToCapture(java.util.function.BooleanSupplier b){return b.getAsBoolean();}
 public static boolean mayPlayAtWake(Object c){return false;}public static Cue atWake(Object c){return null;}
 public static class Cue {public boolean audioQuiet(){return true;}public void close(){}}
}''',
    "UiBridge": r'''final class UiBridge {static void update(org.json.JSONObject p){}static void state(String s,boolean show,boolean clear){}}''',
    "PcmPlayer": r'''final class PcmPlayer {static Object appContext=new Object();static void context(){}}''',
    "org/json/JSONObject": r'''import java.util.*;import java.util.regex.*;
public class JSONObject {
 final Map<String,Object> values=new LinkedHashMap<>();String original;
 public JSONObject(){} public JSONObject(String s){original=s;}
 public JSONObject put(String k,Object v){values.put(k,v);return this;}
 public String optString(String k){if(original==null)return String.valueOf(values.getOrDefault(k,""));Matcher m=Pattern.compile("\""+k+"\"\\s*:\\s*(?:\"([^\"]*)\"|([A-Za-z0-9]+))").matcher(original);return m.find()?(m.group(1)==null?m.group(2):m.group(1)):"";}
 public String getString(String k){return optString(k);} public int getInt(String k){return Integer.parseInt(optString(k));}
 public JSONObject optJSONObject(String k){return null;}public boolean optBoolean(String k,boolean d){String s=optString(k);return s.isEmpty()?d:Boolean.parseBoolean(s);}
 public String toString(){if(original!=null)return original;StringJoiner parts=new StringJoiner(",","{","}");for(Map.Entry<String,Object> kv:values.entrySet()){Object v=kv.getValue();parts.add("\""+kv.getKey()+"\":"+(v instanceof String?"\""+v+"\"":String.valueOf(v)));}return parts.toString();}
}''',
}


def main():
    jdk = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    def tool(name):
        return str(jdk / (name+('.exe' if os.name=='nt' else ''))) if jdk else shutil.which(name) or name
    with tempfile.TemporaryDirectory(prefix="xiaohe-portable-voice-") as tmp:
        d = Path(tmp)
        classes = d / "classes"; classes.mkdir()
        sources = []
        for name, body in STUBS.items():
            f = d / (name + ".java"); f.parent.mkdir(parents=True, exist_ok=True)
            pkg = name.rpartition("/")[0].replace("/", ".")
            f.write_text((f"package {pkg};\n" if pkg else "") + body, encoding="utf-8")
            sources.append(f)
        base = ROOT / "app/java"
        sources.extend(base/(n+".java") for n in ("VoiceInputPcm", "CaptureInput", "AudioEndpoint", "WakeEndpoint", "KwsEngine", "Wire", "LocalBarge", "VoiceTurnPolicy", "SessionControl"))
        sources.extend(base/"local/xiaohe/relay"/(n+".java") for n in ("VoicePhase","MicrophoneMeter"))
        sources.extend(sorted((ROOT/"tests/portable_audio").glob("*.java")))
        subprocess.run([tool("javac"), "-encoding", "UTF-8", "-d", str(classes), *map(str,sources)],check=True)
        for name in ("PortablePcmTest","PortableTurnTest"):
            subprocess.run([tool("java"), "-cp", str(classes), name],check=True,timeout=25)

if __name__=="__main__":
    main()
