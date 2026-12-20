import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import android.media.AudioRecord;
import local.xiaohe.relay.FaceBus;
import local.xiaohe.relay.DeviceProfile;

public final class PortableTurnTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static void waitFor(java.util.function.BooleanSupplier f,String m)throws Exception{
  long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);
  while(!f.getAsBoolean()&&System.nanoTime()<until)Thread.sleep(5);ok(f.getAsBoolean(),m);
 }
 static void probe() {
  for(boolean speaker:new boolean[]{true,false}){
   AudioRecord.reset(16000,0);
   try(CaptureInput cap=CaptureInput.open(speaker)){
    ok(cap.recording(),"driver actually started");ok(cap.record.getChannelCount()==(speaker?2:1),"hardware channel preference");
   }
   ok(AudioRecord.created==1&&AudioRecord.released==1,"close without leaks");
  }
  for(int bad:new int[]{1,2}){
   AudioRecord.reset(48000,1); AudioRecord.bad=bad;
   try(CaptureInput cap=CaptureInput.open(false)){
    ok(cap.record.getSampleRate()==48000&&cap.record.getChannelCount()==1,"probe negotiated actual alternative");
    ok(AudioRecord.created==3&&AudioRecord.released==2,"release bad init/start before retry");
   }
   ok(AudioRecord.released==3,"final candidate closed");
  }
  AudioRecord.reset(0,0);
  try{CaptureInput.open(false);throw new AssertionError("should reject all formats");}
  catch(IllegalStateException expected){ok(AudioRecord.created==0,"minBuffer negative skips without opening");}
  AudioRecord.reset(16000,1);AudioRecord.deny=true;
  try{CaptureInput.open(false);throw new AssertionError("should preserve mute/privacy");}
  catch(SecurityException expected){ok(AudioRecord.queries==1,"no fallback when permission denied");}
 }
 static void turn(int rate, int channels, boolean keywordFailure) throws Exception{
  AudioRecord.reset(rate,channels);FaceBus.completed=0;
  DeviceProfile.speaker=channels==2; SessionControl.start();
  Path cfg=Files.createTempFile("xh-audio-fixture-",".json");
  try(ServerSocket ss=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){
   ss.setSoTimeout(4000);int port=ss.getLocalPort();
   Files.write(cfg,("{\"host\":\"127.0.0.1\",\"port\":"+port+",\"token\":\"fixture\",\"seconds\":0}").getBytes(StandardCharsets.UTF_8));
   Throwable[] fail={null};Thread app=new Thread(()->{
    try{if(keywordFailure)WakeEndpoint.runForever("fixture-no-native",cfg.toString());else WakeEndpoint.runTap(cfg.toString());}
    catch(Throwable e){fail[0]=e;}
   });
   WakeEndpoint.tapOnly=false;app.start();
   try{
    if(keywordFailure){
     waitFor(()->WakeEndpoint.tapOnly,"unsupported native recognizer downgraded");
     Thread.sleep(135);
     ok(AudioRecord.created==0,"standby doesn't keep microdevice open");SessionControl.request("wake");
    }
    try(Socket s=ss.accept()){
     s.setSoTimeout(4000);DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
     ok(in.readUnsignedByte()==0,"same protocol handshake");
     String hello=new String(Wire.body(in),StandardCharsets.UTF_8);
     ok(hello.contains("\"rate\":16000")&&hello.contains("\"channels\":2")&&hello.contains("\"token\":\"fixture\""),"wire describes normalized format, not device format");
     Wire.send(out,3,"{\"type\":\"ready\"}".getBytes(StandardCharsets.UTF_8));
     ok(in.readUnsignedByte()==1,"mic produced ordinary speech payload");byte[] b=Wire.body(in);
     ok(b.length==1280,"20ms stereo wire block at any capture rate");boolean bits=true;
     for(int i=0;i<b.length;i+=4){bits&=(b[i]&255)==0x34&&(b[i+1]&255)==0x12;
         bits&=(b[i+2]&255)==(channels==2?0xa9:0x34)&&(b[i+3]&255)==(channels==2?0x45:0x12);}
     ok(bits,"mono mirrored / true stereo preserved in actual network bytes");
     Wire.send(out,9,new byte[0]);
     waitFor(()->FaceBus.completed==1,"completed face transition exactly once");
    }
   } finally {SessionControl.stop();app.join(3000);}
   ok(!app.isAlive()&&fail[0]==null,"returns cleanly: "+fail[0]);ok(AudioRecord.created==AudioRecord.released&&!SessionControl.active,"no leaked recorder/session");
  } finally {Files.deleteIfExists(cfg);}
 }
 static void captions()throws Exception{
  AudioRecord.reset(16000,1);FaceBus.completed=FaceBus.drained=FaceBus.resets=0;
  FaceBus.rendered=FaceBus.queued=0;FaceBus.sealed=false;DeviceProfile.speaker=false;
  android.media.AudioTrack.manual=true;android.media.AudioTrack.rendered=android.media.AudioTrack.queued=0;SessionControl.start();
  Path cfg=Files.createTempFile("xh-caption-fixture-",".json");
  try(ServerSocket ss=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){
   ss.setSoTimeout(4000);
   Files.writeString(cfg,"{\"host\":\"127.0.0.1\",\"port\":"+ss.getLocalPort()+",\"token\":\"fixture\",\"seconds\":0}");
   Throwable[] fail={null};Thread app=new Thread(()->{try{WakeEndpoint.runTap(cfg.toString());}catch(Throwable t){fail[0]=t;}});
   app.start();
   try(Socket s=ss.accept()){
    s.setSoTimeout(4000);DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
    ok(in.readUnsignedByte()==0,"caption test handshake");Wire.body(in);
    Wire.send(out,3,"{\"type\":\"ready\"}".getBytes(StandardCharsets.UTF_8));
    ok(in.readUnsignedByte()==1,"caption test initial capture");Wire.body(in);
    Wire.send(out,3,"{\"type\":\"ui\",\"state\":\"speaking\"}".getBytes(StandardCharsets.UTF_8));
    Wire.send(out,2,new byte[9600]);
    waitFor(()->android.media.AudioTrack.queued==4800,"initial audio enqueued in synthetic track");
    Thread.sleep(90);
    ok(FaceBus.rendered==0,"caption does not use write position or network arrival while buffering");
    android.media.AudioTrack.rendered=2400;
    waitFor(()->FaceBus.rendered==2400&&!FaceBus.sealed,"caption follows actual head before next packet arrives");
    Thread.sleep(160);
    ok(FaceBus.rendered==2400,"caption stops at stalled head without phantom audio");
    Wire.send(out,5,"{\"sequence\":2}".getBytes(StandardCharsets.UTF_8));
    waitFor(()->FaceBus.sealed,"AUDIO_END supplies exact rendered-frame total");
    ok(FaceBus.rendered==2400&&FaceBus.queued==4800&&FaceBus.drained==0,"AUDIO_END does not complete a half-drained caption");
    android.media.AudioTrack.rendered=4800;
    waitFor(()->FaceBus.drained==1,"full caption completes on true drain");
    int k;
    do{k=in.readUnsignedByte();Wire.body(in);}while(k==1);
    ok(k==6,"drain acknowledged on wire");
    Wire.send(out,3,"{\"type\":\"ui\",\"state\":\"speaking\"}".getBytes(StandardCharsets.UTF_8));
    Wire.send(out,2,new byte[9600]);
    waitFor(()->android.media.AudioTrack.queued==9600,"next playback starts at cumulative head");
    android.media.AudioTrack.rendered=6200;
    waitFor(()->FaceBus.rendered==1400&&!FaceBus.sealed,"new reply clock is relative, not previous absolute head");
    SessionControl.request("interrupt");
    waitFor(()->FaceBus.resets>=1,"interrupt clears subtitle and progress immediately");
    Thread.sleep(80);
    ok(FaceBus.rendered==0&&!FaceBus.sealed&&FaceBus.drained==1,"interrupted audio cannot resurrect old caption");
    Wire.send(out,8,new byte[0]);Wire.send(out,9,new byte[0]);
    app.join(3000);
    ok(!app.isAlive()&&fail[0]==null,"caption loopback clean stop");
   } finally {SessionControl.stop();app.join(3000);}
  } finally {android.media.AudioTrack.manual=false;Files.deleteIfExists(cfg);}
 }
 public static void main(String[] args)throws Exception{
  probe();turn(16000,1,false);turn(48000,1,false);turn(44100,1,false);turn(16000,2,false);turn(16000,1,true);captions();
  System.out.println("PASS "+checks+" capability, fallback and synthetic relay checks");
 }
}
