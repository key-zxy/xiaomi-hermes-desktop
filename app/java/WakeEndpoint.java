/* LX04 gain/channel and keyword loop adapted from if-lensman/xiaoai-voice-bridge v0.1.0 (MIT). */
import android.os.SystemClock;
import android.util.Log;
import local.xiaohe.relay.DeviceProfile;
import local.xiaohe.relay.WakePrompt;
import local.xiaohe.relay.FaceBus;

public final class WakeEndpoint {
 public static volatile boolean tapOnly;
 private static boolean discardPendingCapture(CaptureInput cap) {
  long end=SystemClock.elapsedRealtime()+65;
  for(int read=0;read<192&&SessionControl.enabled&&SystemClock.elapsedRealtime()<end;read++) {
   int n=cap.discardQueuedBlock();
   if(n==0)return true;
   if(n<0)throw new IllegalStateException("Bad microphone queue");
  }
  return false;
 }
 private static boolean speaker() { return DeviceProfile.speakerMicrophone(PcmPlayer.appContext); }
 private static boolean safe() {
  return WakePrompt.safeToCapture(()->SessionControl.enabled) && SessionControl.enabled;
 }
 private static KwsEngine recognizer(String model) {
  // Class.forName in the worker never forces the optional JNI library to load.
  if(model!=null && !model.isEmpty())try {return new KwsEngine(model);}
  catch(LinkageError|RuntimeException unavailable) {
   // Unsupported ABI or a missing/corrupt optional model must not disable tap-to-talk.
   Log.w("XiaoheTurn","keyword_unavailable="+unavailable.getClass().getSimpleName());
  }
  return null;
 }
 private static void connectedTurn(org.json.JSONObject cfg,CaptureInput cap,boolean spoken,boolean drain) throws Exception {
  long openedAt=SystemClock.elapsedRealtime();
  Log.i("XiaoheTurn","wake_detected source="+(spoken?"keyword":"touch"));
  if(drain && !discardPendingCapture(cap)) {
   if(!SessionControl.enabled)return;
   throw new IllegalStateException("Pending microphone queue did not clear");
  }
  if(!SessionControl.enabled || "end".equals(SessionControl.poll()))return;
  if(!cap.recording())throw new IllegalStateException("Microphone is not recording after wake");
  FaceBus.captureReady();
  Log.i("XiaoheTurn","opening=direct capture_ready_ms="+(SystemClock.elapsedRealtime()-openedAt));
  AudioEndpoint.session(cfg,cap,null,spoken);
 }

 /** One explicit, foreground tap. Does not load a native keyword library or listen at idle. */
 public static void runTap(String config) throws Exception {
  PcmPlayer.context();
  tapOnly=true;
  if(!SessionControl.enabled)return;
  org.json.JSONObject cfg=AudioEndpoint.config(config);
  SessionControl.active=true;
  FaceBus.voiceStarted();UiBridge.state("connecting",false,true);
  try {
   if(!safe())return;
   try(CaptureInput cap=CaptureInput.open(speaker())) {connectedTurn(cfg,cap,false,false);}
   if(SessionControl.enabled)UiBridge.state("standby",false,true);
  } finally { SessionControl.clear();FaceBus.voiceFinished(); }
 }

 public static void runForever(String model,String config) throws Exception {
  PcmPlayer.context();
  try(KwsEngine engine=recognizer(model)) {
   if(engine!=null){runRecognizing(engine,config);return;}
   // Fallback for the classic long-lived service only; phones stay tap-only
   // if their strict, visible listener cannot load its optional native model.
   tapOnly=true;
   while(SessionControl.enabled) {
    if(!"wake".equals(SessionControl.poll())) {SystemClock.sleep(120);continue;}
    try {runTap(config);}catch(Exception error){report(error);}
   }
  } finally {SessionControl.engine=null;}
 }

 /** Visible, explicitly opted-in Android listener. Fail fast so the service can release. */
 public static void runKeyword(String model,String config) throws Exception {
  PcmPlayer.context();
  if(!SessionControl.enabled)return;
  try(KwsEngine engine=new KwsEngine(model)){runRecognizing(engine,config);}
  finally {SessionControl.engine=null;}
 }

 private static void runRecognizing(KwsEngine engine,String config) throws Exception {
   SessionControl.engine=engine;tapOnly=false;
   final double keywordGain=speaker()?12:1.5;
   while(SessionControl.enabled) {
    if(!safe()) {
     if(!SessionControl.enabled)break;
     throw new IllegalStateException("Local cue did not release the audio device");
    }
    engine.reset();
    boolean failed=false,sessionStarted=false;
    try(CaptureInput cap=CaptureInput.open(speaker())) {
     short[] stereo=new short[640];float[] mono=new float[320];double prev=0,filter=0,alpha=Math.exp(-2*Math.PI*60/16000);
     while(SessionControl.enabled) {
      boolean hit="wake".equals(SessionControl.poll()), spoken=false;
      if(!hit) {
       int n=cap.readStereo(stereo);if(n<0)throw new IllegalStateException("capture");
       if(n==0){SystemClock.sleep(6);continue;}
       for(int i=0;i<n/2;i++){double v=stereo[i*2];filter=alpha*(filter+v-prev);prev=v;mono[i]=(float)(Math.max(-32768,Math.min(32767,filter*keywordGain))/32768);}
       hit=engine.feed(n==640?mono:java.util.Arrays.copyOf(mono,n/2));spoken=hit;
      }
      if(hit&&SessionControl.enabled) {
       sessionStarted=true;SessionControl.active=true;FaceBus.voiceStarted();UiBridge.state("connecting",false,true);
       try { connectedTurn(AudioEndpoint.config(config),cap,spoken,true); }
       catch(Exception error) {failed=true;report(error);}
       break;
      }
     }
    } finally { SessionControl.clear();if(sessionStarted)FaceBus.voiceFinished(); }
    if(SessionControl.enabled&&!failed)UiBridge.state("standby",false,true);
    if(failed)SystemClock.sleep(300);
   }
 }
 private static void report(Exception error) {
  if(SessionControl.enabled){Log.i("XiaoheTurn","voice_failure="+error.getClass().getSimpleName());UiBridge.state("offline",false,false);}
 }
}
