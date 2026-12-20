package local.xiaohe.relay;

import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Device-only opt-in. Foreground activity owns the outbound control channel, never the system. */
final class DeviceMcpClient {
 static final String KEY="device_mcp_pair_key", ENABLED="device_mcp_active";
 private final FaceActivity owner;
 private Endpoint current;
 DeviceMcpClient(FaceActivity owner){this.owner=owner;}
 void sync(){
  if(!owner.deviceMcpVisible()){stop();return;}
  try {
   File f=new File(owner.getFilesDir(),"service-config.json");if(!f.isFile()||f.length()>4096){stop();return;}
   JSONObject cfg;
   try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] chunk=new byte[1024];int n;while((n=in.read(chunk))>0){if(out.size()+n>4096)throw new IOException("config");out.write(chunk,0,n);}
    cfg=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
   }
   DeviceConnectionDraft voice=DeviceConnectionDraft.checked(cfg.getString("host"),Integer.toString(cfg.getInt("port")),cfg.getString("token"),"");
   String key=cfg.optString("mcp_key","");
   // Honor existing successful opt-in pairs during the transition; new pairs need only one code.
   if(!cfg.has("mcp_key")){
    SharedPreferences p=VoiceService.prefs(owner);
    if(p.getBoolean(ENABLED,false))key=p.getString(KEY,"");
   }
   if(voice==null||!key.matches("[0-9a-f]{64}")||key.equals(voice.token)){stop();return;}
   if(current!=null&&current.same(voice.host,voice.port,key))return;
   stop();Endpoint endpoint=new Endpoint(voice.host,voice.port,key);current=endpoint;endpoint.worker.start();
  }catch(Exception ignored){stop();}
 }
 void stop(){Endpoint e=current;current=null;if(e!=null)e.stop();}
 private final class Endpoint implements Runnable {
  final String host,key;
  final int port;
  final Thread worker=new Thread(this,"xiaohe-device-mcp");
  volatile boolean live=true,paired;
  private final Object lock=new Object();
  private Socket link;
  Endpoint(String host,int port,String key){this.host=host;this.port=port;this.key=key;worker.setDaemon(true);}
  boolean same(String h,int p,String k){return live&&host.equals(h)&&port==p&&key.equals(k);}
  void stop(){
   synchronized(lock){live=false;if(link!=null)try{link.close();}catch(IOException ignored){}}
   worker.interrupt();
  }
  public void run(){
   while(live){
    try{connect();}catch(Exception ignored){}finally{paired=false;}
    if(!live)return;
    try{Thread.sleep(1600);}catch(InterruptedException e){return;}
   }
  }
  private void connect()throws Exception {
   byte[] secret=RemoteWire.key(key);
   try(Socket socket=new Socket()){
    synchronized(lock){if(!live)return;link=socket;}
    socket.connect(new InetSocketAddress(host,port),4000);socket.setTcpNoDelay(true);socket.setSoTimeout(26000);
    DataInputStream in=new DataInputStream(socket.getInputStream());
    DataOutputStream out=new DataOutputStream(socket.getOutputStream());
    // Same established authenticated wire as the HardwareProfile; separate credential, no shared pairing state.
    String client=RemoteWire.nonce();
    send(out,new JSONObject().put("type","xiaohe-control-v1").put("nonce",client));
    JSONObject first=read(in);String server=first.getString("nonce"),tag=client+":"+server;
    if(!server.matches("[0-9a-f]{32}")||!RemoteWire.valid(secret,"server:"+tag,first.getString("mac")))throw new IOException("pairing");
    send(out,new JSONObject().put("mac",RemoteWire.mac(secret,"device:"+tag)));
    if(!RemoteWire.valid(secret,"ready:"+tag,read(in).getString("mac")))throw new IOException("ready");
    paired=true;
    for(long n=1;live;n++){
     JSONObject frame=read(in);String id=Long.toString(n),data=frame.getString("data");
     if(!id.equals(frame.getString("id"))||!RemoteWire.valid(secret,"request:"+tag+":"+id+":"+data,frame.getString("mac")))throw new IOException("request");
     JSONObject request=new JSONObject(new String(Base64.getDecoder().decode(data),StandardCharsets.UTF_8));
     JSONObject reply;
     try{reply=new JSONObject().put("ok",true).put("result",dispatch(request));}
     catch(Exception rejected){reply=new JSONObject().put("ok",false).put("error",rejected instanceof IllegalArgumentException?rejected.getMessage():"device_action_failed");}
     String payload=Base64.getEncoder().encodeToString(reply.toString().getBytes(StandardCharsets.UTF_8));
     send(out,new JSONObject().put("id",id).put("data",payload).put("mac",RemoteWire.mac(secret,"response:"+tag+":"+id+":"+payload)));
    }
   }finally{synchronized(lock){link=null;}}
  }
  private JSONObject dispatch(JSONObject request)throws Exception {
   FutureTask<JSONObject> task=new FutureTask<>(()->{
    if(!live||current!=this||!owner.deviceMcpVisible())throw new IllegalArgumentException("device_not_foreground");
    return owner.deviceMcpRequest(request);
   });
   if(!FaceBus.ui.post(task))throw new IOException("ui");
   try{return task.get(2100,TimeUnit.MILLISECONDS);}
   catch(ExecutionException e){if(e.getCause() instanceof IllegalArgumentException)throw (IllegalArgumentException)e.getCause();throw e;}
   finally{task.cancel(false);}
  }
 }
 private static JSONObject read(DataInputStream in)throws Exception{return new JSONObject(new String(RemoteWire.read(in),StandardCharsets.UTF_8));}
 private static void send(DataOutputStream out,JSONObject body)throws Exception{RemoteWire.write(out,body.toString().getBytes(StandardCharsets.UTF_8));}
}
