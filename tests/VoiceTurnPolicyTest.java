import java.util.*;
public final class VoiceTurnPolicyTest {
 static int n;static void ok(boolean b,String s){if(!b)throw new AssertionError(s);n++;}
 static short[] tone(int ms,int amp,int r){short[] p=new short[ms*32];for(int i=0;i<p.length;i+=2){p[i]=(short)(amp*Math.sin(i*.037));p[i+1]=(short)r;}return p;}
 static int step(VoiceTurnPolicy.Barge b,int t,int amp,boolean sound,boolean aec){short[] p=tone(20,amp,0);return b.step(t,p,p.length,sound,aec);}
 public static void main(String[] a){
  ok(VoiceTurnPolicy.mentionsWake("可以说“小赫，小赫”"),"punctuated assistant wake quote");
  ok(!VoiceTurnPolicy.mentionsWake("小赫可以查天气"),"single name does not block real keyword");
  VoiceTurnPolicy.WakeWindow w=new VoiceTurnPolicy.WakeWindow(8);
  for(int i=0;i<3;i++)w.offer(tone(20,230,0),640);ok(!w.speaking(),"no instantaneous trigger");
  w.offer(tone(20,230,0),640);ok(w.done()&&w.speaking(),"one shot after 80ms");
  ok(w.audio.take().length==80*64,"retain complete postwake onset including first sample");
  w=new VoiceTurnPolicy.WakeWindow(8);for(int i=0;i<13;i++)w.offer(tone(20,i==1?500:3,0),640);
  ok(w.done()&&!w.speaking(),"isolated transient preserves cue");ok(w.audio.take().length==260*64,"wake only bounded");
  w=new VoiceTurnPolicy.WakeWindow(8);for(int i=0;i<13;i++)w.offer(tone(20,0,15000),640);
  ok(!w.speaking(),"use calibrated wired left mic rather than noisy other channel");
  for(int dt:new int[]{5,10,20}){
   w=new VoiceTurnPolicy.WakeWindow(8);int elapsed=0;
   while(!w.done()&&elapsed<300){short[] p=tone(dt,200,0);w.offer(p,p.length);elapsed+=dt;}
   ok(elapsed>=65&&elapsed<85,"independent of packet size "+dt);
  }
  VoiceTurnPolicy.Barge b=new VoiceTurnPolicy.Barge();int d=0;
  for(int t=0;t<2500;t+=20)ok(step(b,t,1400,true,false)==0,"no hw AEC must never interrupt/duck");
  b=new VoiceTurnPolicy.Barge();
  for(int t=0;t<1600;t+=20)ok(step(b,t,15,true,true)==0,"steady residual does not interrupt");
  b=new VoiceTurnPolicy.Barge();for(int t=0;t<300;t+=20)step(b,t,14,true,true);
  int duck=-1,rest=-1;
  for(int t=300;t<1000;t+=20){d=step(b,t,duck<0||t-duck<100?330:12,true,true);if(d==1)duck=t;if(d==2)rest=t;ok(d!=3,"echo dies when ducked");}
  ok(duck>=400&&rest-duck>=300,"false candidate restores playback once");
  b=new VoiceTurnPolicy.Barge();for(int t=0;t<300;t+=20)step(b,t,12,true,true);
  int at=-1;duck=-1;for(int t=300;t<920;t+=20){d=step(b,t,260,true,true);if(d==1)duck=t;if(d==3){at=t;break;}}
  ok(duck>=0&&at-duck>=140+65&&at-duck<=260,"confirm only after guarded tail + continuing near speech");
  byte[] confirmed=b.confirmed();ok(confirmed.length>=85*64&&confirmed.length<=105*64,"only clean post-duck audio");
  b=new VoiceTurnPolicy.Barge();for(int t=0;t<320;t+=20)step(b,t,11,false,false);int stop=-1;
  for(int t=320;t<800;t+=20){d=step(b,t,180,false,false);if(d==3){stop=t;break;}}
  ok(stop>=440&&stop<490,"silent thinking can be interrupted without AEC");ok(b.confirmed().length>=130*64,"keep thinking onset");
  b.reset();ok(b.confirmed().length==0,"new turn clears previous audio");
  VoiceTurnPolicy.Prefix p=new VoiceTurnPolicy.Prefix(1200);for(int i=0;i<200;i++)p.add(tone(20,1000,0),640);
  ok(p.take().length==1200*64&&p.take().length==0,"bounded volatile gap / drain exactly once");
  System.out.println("PASS "+n+" synthetic assertions: one-shot delay, wake-only cue, packet size, echo safeguards, true/false barge, resumption");
 }
}
