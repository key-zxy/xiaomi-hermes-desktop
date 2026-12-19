package local.xiaohe.relay;
import android.os.*;
import org.json.*;
/** In-process, replayable presentation state. Transcripts never go to files or external broadcasts. */
public final class FaceBus {
 static final Handler ui=new Handler(Looper.getMainLooper());
 static String state="standby",text="";
 static boolean blocked=false;
 static final long PROCESS_ID=System.nanoTime();
 private static long nextVoice;
 static long activeVoice,finishedVoice,voiceStartedAt;
 public static void voiceStarted(){ui.post(()->{if(blocked)return;activeVoice=++nextVoice;voiceStartedAt=SystemClock.uptimeMillis();if(target!=null)target.syncVoiceRoute();});}
 public static void voiceFinished(){ui.post(()->finishVoice());}
 private static void finishVoice(){if(activeVoice==0)return;finishedVoice=activeVoice;activeVoice=0;if(target!=null)target.syncVoiceRoute();}
 static FaceActivity target; static long lastLevel=0;
 static void publish(String s,String t){state=s;text=t; if(target!=null)target.event("ui",s,t,0);}
 public static void local(String raw){ui.post(()->{if(blocked)return; switch(raw){
 case "connecting": publish("waking","");break;
 case "error":case "offline": publish("offline","未连上 Hermes · 长按检查设置");break;
 case "permission": publish("muted","需要麦克风权限 · 轻触授权");break;
 case "setup": publish("offline","长按设置 Hermes 连接");break;
 default:publish("standby","");}});}
 public static void relay(JSONObject p){String s=p.optString("state","");JSONObject c=p.optJSONObject("current");
 String src=c==null?"":("speaking".equals(s)?c.optString("assistant"):"thinking".equals(s)?c.optString("user"):"");final String t=src.substring(0,Math.min(src.length(),300));
 ui.post(()->{if(!blocked && ("standby".equals(s)||"listening".equals(s)||"thinking".equals(s)||"speaking".equals(s)))publish(s,t);});}
 static void mute(boolean on){blocked=on;if(on)finishVoice();publish(on?"muted":"standby","");}
 public static synchronized void level(short[] p,int off,int len,int stride,float gain){long now=SystemClock.uptimeMillis();if(len<=0||now-lastLevel<80)return;lastLevel=now;
 double sq=0;int n=0;for(int i=off;i<off+len;i+=stride){double v=p[i]/32768.0;sq+=v*v;n++;}
 final float a=Math.min(1f,(float)Math.sqrt(sq/Math.max(n,1))*gain);ui.post(()->{if(!blocked && target!=null)target.event("level",null,null,a);});}
}
