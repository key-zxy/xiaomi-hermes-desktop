/* LX04 gain/channel and keyword loop adapted from if-lensman/xiaoai-voice-bridge v0.1.0 (MIT). */
import android.media.*;import android.os.SystemClock;
import local.xiaohe.relay.WakePrompt;
import local.xiaohe.relay.FaceBus;
public final class WakeEndpoint {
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
       // Discard standby samples. During the LAN handshake the driver buffers only POST-wake samples (~1.2 s).
       cap.stop();
       if(spoken)WakePrompt.playBeforeCapture(PcmPlayer.appContext,()->SessionControl.enabled);
       if(!WakePrompt.safeToCapture(()->SessionControl.enabled)){
        if(!SessionControl.enabled)break;
        throw new IllegalStateException("Wake cue did not release the audio device");
       }
       if("end".equals(SessionControl.poll()))break;
       cap.startRecording();
       try{AudioEndpoint.session(config,cap);}catch(Exception e){failed=true;if(SessionControl.enabled)UiBridge.state("offline",false,false);}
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
