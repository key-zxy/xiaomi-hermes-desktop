package local.xiaohe.relay;
import android.app.*; import android.content.*;import android.os.*;import android.content.pm.PackageManager;import android.Manifest;
import java.io.*;import java.util.concurrent.*;
/** One process-wide serialized owner of microphone and native recognizer. */
public final class VoiceService extends Service {
 static final ExecutorService lane=Executors.newSingleThreadExecutor();
 private volatile boolean live; private boolean queued;
 private PowerManager.WakeLock wl;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("relay",MODE_PRIVATE);}
 static boolean permitted(Context c){return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
 static boolean runnable(Context c){return !prefs(c).getBoolean("mute",false)&&permitted(c)&&new File(c.getFilesDir(),"service-config.json").isFile();}
 static void sync(Context c){Intent i=new Intent(c,VoiceService.class);if(runnable(c))c.startForegroundService(i);else c.stopService(i);}
 static void control(String cmd){try{Class.forName("SessionControl").getMethod("request",String.class).invoke(null,cmd);}catch(Exception ignored){}}
 static void stopWorker(){try{Class.forName("SessionControl").getMethod("stop").invoke(null);}catch(Exception ignored){}}
 @Override public void onCreate(){super.onCreate();NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
 nm.createNotificationChannel(new NotificationChannel("voice","小赫 · 语音",NotificationManager.IMPORTANCE_LOW));
 PendingIntent view=PendingIntent.getActivity(this,0,new Intent(this,FaceActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 startForeground(3,new Notification.Builder(this,"voice").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("小赫桌面 · 本地唤醒").setContentText("对我说「小赫小赫」").setOngoing(true).setContentIntent(view).build());}
 @Override public int onStartCommand(Intent i,int flags,int id){if(!runnable(this)){stopSelf();return START_NOT_STICKY;}if(!queued){queued=true;live=true;
 wl=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"xiaohe:localwake");wl.acquire();lane.execute(()->work());}return START_STICKY;}
 void work(){while(live&&runnable(this)){try{
 File model=new File(getFilesDir(),"model-01");if(!model.isDirectory()&&!model.mkdirs())throw new IOException("model directory");
 String[] entries=getAssets().list("model");if(entries==null||entries.length<5)throw new IOException("wake assets");
 for(String name:entries){File f=new File(model,name);if(f.isFile()&&f.length()>0&&(!"wake.txt".equals(name)||wakeRuleMatches(f)))continue;File tmp=new File(model,name+".part");
 try(InputStream in=getAssets().open("model/"+name);FileOutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[32768];int n;while((n=in.read(b))>=0)out.write(b,0,n);out.getFD().sync();}
 if(!tmp.renameTo(f))throw new IOException("asset extraction");}
 if(!live||!runnable(this))return;
 Class.forName("PcmPlayer").getMethod("initialize",Context.class).invoke(null,this);
 Class.forName("SessionControl").getMethod("start").invoke(null);
 if(!live||!runnable(this)){stopWorker();return;}
 FaceBus.local("standby");Class.forName("WakeEndpoint").getMethod("runForever",String.class,String.class).invoke(null,model.getAbsolutePath(),new File(getFilesDir(),"service-config.json").getAbsolutePath());
 }catch(Exception|LinkageError e){if(live){
  Throwable detail=e instanceof java.lang.reflect.InvocationTargetException && e.getCause()!=null?e.getCause():e;
  android.util.Log.i("XiaoheTurn","engine_failure="+detail.getClass().getSimpleName());
  FaceBus.local("error");
 }}if(live)SystemClock.sleep(1400);}}
 /** Refresh the small keyword rule on upgrade; large ONNX assets are left in place. */
 boolean wakeRuleMatches(File installed) throws IOException {
  try(InputStream a=getAssets().open("model/wake.txt"); InputStream b=new FileInputStream(installed)){
   int x; while((x=a.read())!=-1)if(x!=b.read())return false;
   return b.read()==-1;
  }
 }
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onDestroy(){live=false;stopWorker();if(wl!=null&&wl.isHeld())wl.release();super.onDestroy();}
}
