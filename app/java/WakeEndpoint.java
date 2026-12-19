/* LX04 gain/channel and keyword loop adapted from if-lensman/xiaoai-voice-bridge v0.1.0 (MIT). */
import android.media.*;import android.os.SystemClock;
import local.xiaohe.relay.WakePrompt;
import local.xiaohe.relay.FaceBus;
public final class WakeEndpoint {
 private static boolean discardPendingCapture(AudioRecord cap,short[] scratch){
  long end=SystemClock.elapsedRealtime()+65;
  // A full 76,800-byte capture ring fits in 60 reads of this scratch array.
  for(int read=0;read<192&&SessionControl.enabled&&SystemClock.elapsedRealtime()<end;read++){
   int n=cap.read(scratch,0,scratch.length,AudioRecord.READ_NON_BLOCKING);
   if(n==0)return true;
   if(n<0||(n&1)!=0)throw new IllegalStateException("Bad microphone queue");
  }
  return false;
 }

 public static void runForever(String model,String config) throws Exception {
  PcmPlayer.context();
  try(KwsEngine engine=new KwsEngine(model)){SessionControl.engine=engine;
   while(SessionControl.enabled){
    if(!WakePrompt.safeToCapture(()->SessionControl.enabled)){
     if(!SessionControl.enabled)break;
     throw new IllegalStateException("Local cue did not release the audio device");
    }
    engine.reset(); int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT);
    if(min<=0)throw new IllegalStateException("stereo microphone not supported");
    AudioRecord cap=new AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,76800));
    boolean failed=false,sessionStarted=false;
    try{if(cap.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("mic initialization");
     cap.startRecording(); short[] stereo=new short[640];float[] mono=new float[320];double prev=0,filter=0,alpha=Math.exp(-2*Math.PI*60/16000);
     while(SessionControl.enabled){boolean hit="wake".equals(SessionControl.poll()), spoken=false;
      if(!hit){int n=cap.read(stereo,0,stereo.length,AudioRecord.READ_NON_BLOCKING);if(n<0||n%2!=0)throw new IllegalStateException("capture");if(n==0){SystemClock.sleep(6);continue;}
       for(int i=0;i<n/2;i++){double v=stereo[i*2];filter=alpha*(filter+v-prev);prev=v;mono[i]=(float)(Math.max(-32768,Math.min(32767,filter*12))/32768);}
       hit=engine.feed(n==640?mono:java.util.Arrays.copyOf(mono,n/2)); spoken=hit;}
      if(hit&&SessionControl.enabled){sessionStarted=true;SessionControl.active=true;FaceBus.voiceStarted();UiBridge.state("connecting",false,true);
       long openedAt=SystemClock.elapsedRealtime();
       android.util.Log.i("XiaoheTurn","wake_detected source="+(spoken?"keyword":"touch"));
       try{
        org.json.JSONObject turn=AudioEndpoint.config(config);
        // Keep the same MIC running. The session owns cue playback; no AEC or restart.
        // The driver can have queued frames from before the keyword; discard them locally,
        // before telling the user the turn is open. The recognizer block itself is never sent.
        if(!discardPendingCapture(cap,stereo)){
         if(!SessionControl.enabled)break;
         throw new IllegalStateException("Pending microphone queue did not clear");
        }
        if(!SessionControl.enabled||"end".equals(SessionControl.poll()))break;
        if(cap.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)
         throw new IllegalStateException("Microphone is not recording after wake");
        FaceBus.captureReady();
        android.util.Log.i("XiaoheTurn","opening=direct capture_ready_ms="+(SystemClock.elapsedRealtime()-openedAt));
        AudioEndpoint.session(turn,cap,null,spoken);
       }catch(Exception e){
        failed=true;
        if(SessionControl.enabled){
         android.util.Log.i("XiaoheTurn","voice_failure="+e.getClass().getSimpleName());
         UiBridge.state("offline",false,false);
        }
       }
       break;}
     }
    }finally{
     try{try{if(cap.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)cap.stop();}finally{cap.release();}}
     finally{SessionControl.clear();if(sessionStarted)FaceBus.voiceFinished();}
    }
    if(SessionControl.enabled&&!failed)UiBridge.state("standby",false,true);
    if(failed)SystemClock.sleep(300);
   }
  }finally{SessionControl.engine=null;}
 }
}
