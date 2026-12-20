import local.xiaohe.relay.FaceScene;
import local.xiaohe.relay.MicrodeviceMeter;
public final class SceneTest implements FaceScene.Paint {
 int frames,checks,n,captionCount,ink,segments,marks,holes; double signature;double[] x=new double[2],y=new double[2],h=new double[2];String line;
 double fill,leftBar; int fillInk;
 void ok(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
 public void stage(int rgb){ok(rgb==FaceScene.BACK,"uniform backdrop");n=captionCount=segments=marks=holes=0;signature=0;line="";}
 public void eye(double cx,double cy,double w,double ht,double radius,int rgb){
  ok(n<2&&Double.isFinite(cx+cy+ht+w+radius)&&cy-ht/2>95&&cy+ht/2<333,"panel bounds");
  ok(w==78&&ht>=7.8&&ht<=145&&radius>0&&radius<=ht/2&&radius<=w/2,"no foreshortening / valid lid");
  x[n]=cx;y[n]=cy;h[n]=ht;ink=rgb;n++;
 }
 public void text(String s,double base,int rgb){ok(++captionCount==1&&base>=390&&rgb==FaceScene.CAPTION,"single low caption");line=s;}
 public void meter(double cx,double cy,double width,double height,int rgb){
  ok(segments<5&&cx==400+(segments-2)*16&&cy==420&&width==6&&height>=6&&height<=45&&rgb!=FaceScene.BACK&&line.isEmpty(),"five short columns without a status caption");
  if(segments==0)leftBar=height;
  if(segments==2){fill=height;fillInk=rgb;}
  segments++;
 }
 public void signal(double cx,double cy,double w,double ht,int rgb){
  ok(Double.isFinite(cx+cy+w+ht)&&cx-w/2>360&&cx+w/2<440&&cy-ht/2>390&&cy+ht/2<455&&w>0&&ht>0,"signal stays small and below the eyes");
  marks++;if(rgb==FaceScene.BACK)holes++;
  else ok((rgb>>16&255)>(rgb>>8&255)&&(rgb>>8&255)>(rgb&255),"visible signal is warm gold");
  signature+=cx*1.31+cy*.74+w*2.19+ht*1.88+(rgb&255)*.41;
 }
 void one(FaceScene f,double t){f.draw(this,t);ok(n==2&&Math.abs((x[1]-x[0])-192)<.0001,"eye spacing never changes");if(!"listening".equals(f.state()))ok(segments==0,"only listening state may paint meter");frames++;}
 void runTo(FaceScene f,double from,double to){for(double t=from;t<to;t+=.016)one(f,t);one(f,to);}
 double xm(){return (x[0]+x[1])*.5;}double ym(){return (y[0]+y[1])*.5;}
 void run(){
  FaceScene f=new FaceScene();one(f,0);ok(xm()==400&&ym()==238&&h[0]==h[1]&&line.isEmpty()&&marks==0&&segments==0,"nothing but eyes at rest");ok(f.nextDelay(3.0)>500,"idle sleeps");
  runTo(f,.01,1.10);ok(xm()>419&&Math.abs(h[1]-h[0])<.001&&Math.abs(y[1]-y[0])<.001,"flat shared glance");
  runTo(f,1.11,1.37);ok(h[0]+15<h[1],"deliberate, briefly offset blink");
  runTo(f,1.38,2.10);ok(Math.abs(xm()-400)<3&&Math.abs(h[1]-h[0])<.01,"returns to face listener");
  f.event("waking","",2.15);double baseY=ym();runTo(f,2.15,2.34);ok(ym()<baseY-12&&h[0]>115&&line.isEmpty()&&segments==0&&marks==0,"visual wake perk without false listening");
  f.event("listening","正在连接…",2.5);runTo(f,2.50,2.65);ok(segments==0,"old connecting label suppressed");
  f.event("listening","",2.66);one(f,2.66);ok(segments==5&&line.isEmpty()&&fill==6,"ready immediately and quiet baseline");
  runTo(f,2.72,3.22);double idleFill=fill;int color=fillInk;ok(segments==5&&idleFill==6,"silence never simulates a waveform");
  f.event("listening","",3.24);one(f,3.25);ok(segments==5&&fillInk==color,"duplicate relay status may not restart fade");
  double idleListen=ym();f.amplitude(.93,3.80);runTo(f,3.80,3.91);ok(ym()<idleListen-.5&&fill>idleFill+18&&fill>leftBar+12,"actual input reaches meter");
  double loud=fill;runTo(f,3.92,4.09);ok(fill<loud,"smooth decay after input");
  f.event("thinking","问题",4.1);one(f,4.10);ok(segments==0,"stops listening immediately");runTo(f,4.11,4.85);ok(xm()<369&&h[0]+13<h[1]&&line.isEmpty()&&marks==3,"thought glance, intentional eyelid and three-dot icon");
  double held=xm();runTo(f,4.86,5.30);ok(Math.abs(xm()-held)<.2,"gaze rests");
  f.event("speaking","回答",6.50);runTo(f,6.5,7.12);double speechY=ym(), speechH=h[0];ok(line.equals("回答")&&marks==23,"real assistant caption above the playback signal");
  f.amplitude(1,7.13);runTo(f,7.13,7.31);ok(ym()>speechY+1&&Math.abs(h[1]-h[0])<.01,"PCM accent moves both eyes");
  runTo(f,7.32,8.11);ok(Math.abs(ym()-speechY)<.2&&Math.abs(h[0]-speechH)<.2,"no phantom speech pulse");
  f.event("standby","stale",8.2);runTo(f,8.2,8.46);ok(line.isEmpty()&&h[0]<h[1]&&marks==0&&segments==0,"stale text and signal hidden; soft blink after speech");
  f.event("muted","",9.1);runTo(f,9.1,9.9);f.amplitude(1,9.98);one(f,10);
  ok(ink==FaceScene.DIM&&h[0]<12&&line.contains("点击恢复")&&f.nextDelay(10)>50000,"muted/recovery");
  f.event("offline","长按检查连接",10.1);runTo(f,10.1,11.0);ok(h[0]>53&&ink==FaceScene.DIM&&line.equals("长按检查连接"),"offline/recovery");
  f.event("void","",11.1);ok(f.state().equals("offline"),"invalid state ignored");
  MicrodeviceMeter mic=new MicrodeviceMeter();FaceScene quick=new FaceScene();
  quick.event("waking","",0);quick.event("listening","",.1);one(quick,.1);
  short[] packet=new short[640];
  for(int i=0;i<320;i++){packet[i*2]=1200;packet[i*2+1]=(short)(15000*Math.sin(i*.19));}
  ok(mic.level(packet,640)==0,"ignore DC and unrelated right-channel noise");
  for(int i=0;i<320;i++)packet[i*2]=(short)(6*Math.sin(i*.19));
  for(int k=0;k<60;k++)ok(mic.level(packet,640)==0,"quiet room stays flat");
  for(int i=0;i<320;i++)packet[i*2]=(short)(34*Math.sin(i*.19));
  float weak=mic.level(packet,640);ok(weak>.075&&weak<.2,"~24 raw RMS produces a modest display level");
  quick.amplitude(weak,.12);one(quick,.136);ok(fill>=10,"quiet distant speech moves within one 16ms draw");
  quick.amplitude(0,.16);one(quick,.38);ok(fill<=6.01,"after speech returns to the static dots");
  quick.event("offline","",.41);quick.amplitude(1,.42);one(quick,.44);
  ok(segments==0&&quick.state().equals("offline"),"lost connection hides local meter");
  String[] phases={"transcribing","tool","thinking","speaking"};
  int[] silhouettes={6,8,3,23};
  for(int i=0;i<phases.length;i++){
   double t=1+i*4;
   quick.event(phases[i],i==3?"":"candidate private tool name",t);
   one(quick,t+.20);double oldMark=signature;
   ok(line.isEmpty()&&segments==0&&marks==silhouettes[i]&&holes==(i==1?1:0),
      "distinct icon and no placeholder text or private details: "+phases[i]);
   one(quick,t+.56);
   ok(Math.abs(signature-oldMark)>1.0,"the icon moves after entering: "+phases[i]);
   ok(quick.nextDelay(t+3)<60,"icon stays animated while waiting: "+phases[i]);
  }
  quick.event("timeout","",17);one(quick,17.1);
  ok(!line.isEmpty()&&marks==0&&segments==0,"a useful timeout message is not replaced with a busy icon");
  FaceScene sleep=new FaceScene();one(sleep,0);one(sleep,5.38);ok(Math.abs(xm()-400)<.1,"sleep wakes at cue, not endpoint");one(sleep,5.55);ok(xm()<375,"animated after wake");
  System.out.println("PASS "+checks+" assertions over "+frames+" frames; flat spacing/contour, captions, states, RMS and idle timer");
 }
 public static void main(String[] args){new SceneTest().run();}
}
