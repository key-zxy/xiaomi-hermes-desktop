package local.xiaohe.relay;
import android.os.*;
import org.json.*;
/** In-process, replayable presentation state. Transcripts never go to files or external broadcasts. */
public final class FaceBus {
 static final Handler ui=new Handler(Looper.getMainLooper());
 static String state="standby",text="";
 static boolean blocked=false;
 static final DialogueCaption caption=new DialogueCaption();
 static long replyId=-1;
 static void refreshCaption(){if(target!=null)target.event("caption",null,null,0);}
 static void clearCaption(){caption.clear();replyId=-1;refreshCaption();}
 public static void resetCaption(){ui.post(FaceBus::clearCaption);}
 public static void replyProgress(long rendered,long queued,boolean sealed){ui.post(()->{
  if(!blocked&&activeVoice!=0&&caption.side==DialogueCaption.REPLY){caption.progress(rendered,queued,sealed);refreshCaption();}
 });}
 public static void replyDrained(){ui.post(()->{
  if(caption.side==DialogueCaption.REPLY){caption.drained(SystemClock.uptimeMillis());refreshCaption();}
 });}
 public static void transcription(JSONObject p){
  if(!"user".equals(p.optString("speaker")))return;
  String value=p.optString("text","");
  final String s=value.substring(0,Math.min(1600,value.length())).trim();
  ui.post(()->{if(!blocked&&activeVoice!=0){
   if(!s.isEmpty() || caption.side==DialogueCaption.USER){
    if(caption.side!=DialogueCaption.USER)replyId=-1;
    caption.update(DialogueCaption.USER,s,SystemClock.uptimeMillis());refreshCaption();
   }
  }});
 }
 static final long PROCESS_ID=System.nanoTime();
 private static long nextVoice;
 static long activeVoice,finishedVoice,voiceStartedAt;
 public static void voiceStarted(){ui.post(()->{if(blocked)return;clearCaption();activeVoice=++nextVoice;voiceStartedAt=SystemClock.uptimeMillis();if(target!=null)target.syncVoiceRoute();});}
 public static void voiceFinished(){ui.post(()->{
  if("timeout".equals(state)&&activeVoice!=0&&!blocked){
   final long ending=activeVoice;
   ui.postDelayed(()->{
    if(!blocked&&activeVoice==ending&&"timeout".equals(state)){finishVoice();publish("standby","");}
   },1800);
  }else finishVoice();
 });}
 private static void finishVoice(){if(activeVoice==0)return;finishedVoice=activeVoice;activeVoice=0;clearCaption();if(target!=null)target.syncVoiceRoute();}
 static FaceActivity target; static long lastLevel=0;
 static void publish(String s,String t){state=s;text=t; if(target!=null)target.event("ui",s,t,0);}
 public static void local(String raw){ui.post(()->{if(blocked)return; switch(raw){
 case "connecting": publish("waking","");break;
 case "error":case "offline": publish("offline","未连上 Hermes · 长按检查设置");break;
 case "permission": publish("muted","需要麦克风权限 · 轻触授权");break;
 case "setup": publish("offline","长按设置 Hermes 连接");break;
 default:if(!"timeout".equals(state)||activeVoice==0)publish("standby","");}});}
 public static void relay(JSONObject p){
  String s=p.optString("state","");
  if ("OTHER_DEVICE_RESPONDED".equals(p.optString("status"))) {
   ui.post(()->{if(!blocked)publish("standby","已有其他设备回应");});
   return;
  }
  if(!VoicePhase.recognized(s))return;
  // No remote detail/name/arguments are shown while recognizing, thinking, or using a tool.
  JSONObject c=p.optJSONObject("current");
  String src=c!=null&&"speaking".equals(s)?c.optString("assistant"):"";
  final long id=c==null?-1:c.optLong("id",-1);
  final String t=src.substring(0,Math.min(src.length(),1600)).trim();
  ui.post(()->{if(!blocked&&(!"standby".equals(s)||!"timeout".equals(state))){
   if("speaking".equals(s)&&activeVoice!=0&&!t.isEmpty()&&replyId!=id){
    caption.clear();replyId=id;caption.update(DialogueCaption.REPLY,t,SystemClock.uptimeMillis());refreshCaption();
   }else if("standby".equals(s)||"offline".equals(s)||"timeout".equals(s))clearCaption();
   publish(s,"");
  }});
 }
 static void mute(boolean on){blocked=on;if(on){finishVoice();clearCaption();}publish(on?"muted":"standby","");}
 public static void captureReady(){ui.post(()->{
  if(!blocked && activeVoice!=0 && "waking".equals(state))publish("listening","");
 });}
 /** Capture envelope computed on the audio lane; never show it for playback, muted or idle screens. */
 public static void microphoneLevel(float value){ui.post(()->{
  if(!blocked && activeVoice!=0 && target!=null && "listening".equals(state))target.event("level",null,null,value);
 });}
 public static synchronized void level(short[] p,int off,int len,int stride,float gain){long now=SystemClock.uptimeMillis();if(len<=0||now-lastLevel<80)return;lastLevel=now;
 double sq=0;int n=0;for(int i=off;i<off+len;i+=stride){double v=p[i]/32768.0;sq+=v*v;n++;}
 final float a=Math.min(1f,(float)Math.sqrt(sq/Math.max(n,1))*gain);ui.post(()->{if(!blocked && target!=null && "speaking".equals(state))target.event("level",null,null,a);});}
}
