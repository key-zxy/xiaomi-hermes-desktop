package local.xiaohe.relay;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.view.WindowManager;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Outbound only. The voice service may stop while muted; this opt-in control service remains available. */
public final class RemoteControl extends Service {
 static final String KEY="mcp_pairing_key", BRIGHTNESS="mcp_brightness_override";
 private static final String[] PAGES={"xiaohe","clock","device"};
 private final ExecutorService lane=Executors.newSingleThreadExecutor();
 private volatile boolean running;
 private volatile Socket link;
 private boolean started;
 private final DeviceMetrics.Reader metrics=new DeviceMetrics.Reader();
 static void sync(Context c){Intent i=new Intent(c,RemoteControl.class);if(VoiceService.prefs(c).getString(KEY,"").matches("[0-9a-f]{64}")&&new File(c.getFilesDir(),"service-config.json").isFile())c.startForegroundService(i);else c.stopService(i);}
 static void reset(Context c){c.stopService(new Intent(c,RemoteControl.class));sync(c);}
 @Override public void onCreate(){super.onCreate();
  NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("mcp","小赫桌面 · MCP",NotificationManager.IMPORTANCE_LOW));
  PendingIntent view=PendingIntent.getActivity(this,0,new Intent(this,FaceActivity.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(4,new Notification.Builder(this,"mcp").setSmallIcon(android.R.drawable.ic_menu_manage).setContentTitle("小赫桌面 · MCP 已启用").setContentText("仅连接已配对的 Hermes").setContentIntent(view).setOngoing(true).build());
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){if(!started){started=true;running=true;lane.execute(this::loop);}return START_STICKY;}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onDestroy(){running=false;Socket s=link;if(s!=null)try{s.close();}catch(IOException ignored){}lane.shutdownNow();super.onDestroy();}
 private JSONObject config() throws Exception{
  try(DataInputStream in=new DataInputStream(new FileInputStream(new File(getFilesDir(),"service-config.json")))){
   byte[] b=new byte[4097];int n=0,read;while(n<b.length&&(read=in.read(b,n,b.length-n))>0)n+=read;
   if(n==0||n>4096)throw new IOException("config_size");return new JSONObject(new String(b,0,n,StandardCharsets.UTF_8));
  }
 }
 private void loop(){long backoff=1500;while(running){long start=SystemClock.elapsedRealtime();try{connect();}catch(Exception ignored){}
  if(!running)return;if(SystemClock.elapsedRealtime()-start>30_000)backoff=1500;else backoff=Math.min(30_000,backoff*2);SystemClock.sleep(backoff);
 }}
 private void connect() throws Exception {
  JSONObject cfg=config();String host=cfg.getString("host");int port=cfg.getInt("port");
  if(!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||port<1||port>65535||!InetAddress.getByName(host).isSiteLocalAddress())throw new IOException("private_relay_required");
  byte[] secret=RemoteWire.key(VoiceService.prefs(this).getString(KEY,""));
  try(Socket s=new Socket()){link=s;s.setTcpNoDelay(true);s.connect(new InetSocketAddress(host,port),5000);s.setSoTimeout(30000);
   DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
   String client=RemoteWire.nonce();
   send(out,new JSONObject().put("type","xiaohe-control-v1").put("nonce",client));
   JSONObject challenge=read(in);String server=challenge.getString("nonce"),tag=client+":"+server;
   if(!server.matches("[0-9a-f]{32}")||!RemoteWire.valid(secret,"server:"+tag,challenge.getString("mac")))throw new IOException("not_paired");
   send(out,new JSONObject().put("mac",RemoteWire.mac(secret,"device:"+tag)));
   if(!RemoteWire.valid(secret,"ready:"+tag,read(in).getString("mac")))throw new IOException("not_ready");
   for(long seq=1;running;seq++){
    JSONObject frame=read(in);String data=frame.getString("data"),id=Long.toString(seq);
    if(!id.equals(frame.getString("id"))||!RemoteWire.valid(secret,"request:"+tag+":"+id+":"+data,frame.getString("mac")))throw new IOException("invalid_request");
    JSONObject request=new JSONObject(new String(Base64.getDecoder().decode(data),StandardCharsets.UTF_8));
    JSONObject outcome;try{outcome=new JSONObject().put("ok",true).put("result",handle(request));}catch(Exception ex){String code=ex instanceof IllegalArgumentException?ex.getMessage():"device_action_failed";outcome=new JSONObject().put("ok",false).put("error",code);}
    String payload=Base64.getEncoder().encodeToString(outcome.toString().getBytes(StandardCharsets.UTF_8));
    send(out,new JSONObject().put("id",id).put("data",payload).put("mac",RemoteWire.mac(secret,"response:"+tag+":"+id+":"+payload)));
   }
  }finally{link=null;}
 }
 private static JSONObject read(DataInputStream in)throws Exception{return new JSONObject(new String(RemoteWire.read(in),StandardCharsets.UTF_8));}
 private static void send(DataOutputStream out,JSONObject o)throws Exception{RemoteWire.write(out,o.toString().getBytes(StandardCharsets.UTF_8));}
 private static int integer(JSONObject args,String field,int low,int high)throws Exception{Object o=args.opt(field);if(!(o instanceof Integer)||((int)o)<low||((int)o)>high)throw new IllegalArgumentException("invalid_"+field);return (int)o;}
 private JSONObject handle(JSONObject request)throws Exception{
  String op=request.optString("op"); JSONObject args=request.optJSONObject("args");if(args==null)throw new IllegalArgumentException("invalid_args");
  if("ping".equals(op))return new JSONObject();
  if("status".equals(op)){
   JSONObject s=onUi(()->settings());DeviceMetrics d=metrics.sample(this);
   return s.put("model",Build.MODEL).put("android_version",Build.VERSION.RELEASE).put("uptime_seconds",SystemClock.elapsedRealtime()/1000)
    .put("memory_percent",available(d.memoryPercent)).put("storage_percent",available(d.storagePercent))
    .put("cpu_percent",available(d.cpuPercent)).put("cpu_source",d.cpuPercent<0?JSONObject.NULL:d.cpuDetail)
    .put("temperature",d.temperature.equals("—")?JSONObject.NULL:d.temperature).put("temperature_source",d.temperatureDetail);
  }
  return onUi(()->change(op,args));
 }
 private static Object available(int i){return i<0?JSONObject.NULL:i;}
 private JSONObject onUi(Callable<JSONObject> call)throws Exception{
  FutureTask<JSONObject> future=new FutureTask<>(call);if(!FaceBus.ui.post(future))throw new IOException("ui_unavailable");try{return future.get(2200,TimeUnit.MILLISECONDS);}
  catch(ExecutionException e){if(e.getCause() instanceof IllegalArgumentException)throw (IllegalArgumentException)e.getCause();throw e;}finally{future.cancel(false);}
 }
 private JSONObject settings()throws Exception{
  SharedPreferences p=VoiceService.prefs(this);int b=p.getInt(BRIGHTNESS,-1);AudioManager a=getSystemService(AudioManager.class);int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC),v=a.getStreamVolume(AudioManager.STREAM_MUSIC);
  int city=Weather.city(p.getInt(Weather.CITY,0));return new JSONObject().put("conversation_state",FaceBus.state).put("conversation_active",FaceBus.activeVoice!=0)
   .put("microphone_muted",p.getBoolean("mute",false)).put("brightness_percent",b<0?JSONObject.NULL:b).put("brightness_scope","app_window")
   .put("brightness_active",FaceBus.target!=null).put("media_volume_percent",max>0?Math.round(v*100f/max):0).put("media_volume_step",v).put("media_volume_max_step",max)
   .put("startup_page",PAGES[PageRoute.startupPage(p.getInt("start_page",2))]).put("weather_city_index",city).put("weather_city",Weather.CITIES[city]);
 }
 private JSONObject change(String op,JSONObject args)throws Exception{
  SharedPreferences p=VoiceService.prefs(this);
  switch(op){
   case "get_settings": return settings();
   case "weather_cities": return new JSONObject().put("cities",new org.json.JSONArray(java.util.Arrays.asList(Weather.CITIES)));
   case "end_conversation":{long active=FaceBus.activeVoice;if(active!=0)VoiceService.control("end");return new JSONObject().put("end_requested",active!=0);}
   case "set_media_volume":{
    int percent=integer(args,"percent",0,100);AudioManager a=getSystemService(AudioManager.class);int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    a.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(percent*max/100f),0);break;
   }
   case "set_brightness":{
    int value=args.has("percent")&&!args.isNull("percent")?integer(args,"percent",10,100):-1;
    p.edit().putInt(BRIGHTNESS,value).apply();if(FaceBus.target!=null)applyBrightness(FaceBus.target);break;
   }
   case "set_startup_page":{
    int page=java.util.Arrays.asList(PAGES).indexOf(args.optString("page"));if(page<0)throw new IllegalArgumentException("invalid_page");
    p.edit().putInt("start_page",PageRoute.startupPreference(page)).apply();break;
   }
   case "set_weather_city":{
    int city=integer(args,"index",0,Weather.CITIES.length-1);
    p.edit().putInt(Weather.CITY,city).apply();if(FaceBus.target!=null)FaceBus.target.remoteWeatherChanged();break;
   }
   default: throw new IllegalArgumentException("unknown_op");
  }
  return settings();
 }
 static void applyBrightness(FaceActivity activity){int value=VoiceService.prefs(activity).getInt(BRIGHTNESS,-1);
  WindowManager.LayoutParams params=activity.getWindow().getAttributes();params.screenBrightness=value<0?WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE:value/100f;activity.getWindow().setAttributes(params);
 }
}
