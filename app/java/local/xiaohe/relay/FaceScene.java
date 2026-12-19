package local.xiaohe.relay;

/** Flat, two-dimensional acting for an 800 × 480 panel. Both renderers receive final geometry. */
public final class FaceScene {
 public static final int BACK=0x111115, AMBER=0xffcd91, DIM=0xa38c79, CAPTION=0xd7c9ba;
 public interface Paint {
  void stage(int rgb);
  void eye(double cx,double cy,double width,double height,double radius,int rgb);
  void text(String line,double baseline,int rgb);
  void meter(double cx,double cy,double width,double height,int rgb);
  default void signal(double cx,double cy,double width,double height,int rgb){meter(cx,cy,width,height,rgb);}
 }
 public static final String[] ID={"standby","listening","thinking","speaking","muted","offline","waking","transcribing","tool","timeout"};
 // Both eyes move together. A purposeful eyelid pose, not a projected head, can differ left/right.
 // center offsets, shared eye height, left/right upper lid inset.
 private static final double[][] POSE={{0,0,112,0,0},{0,-8,121,0,0},{0,-7,107,0,0},{0,0,103,0,0},{0,0,10,0,0},{0,7,62,0,0},{0,-8,121,0,0},{0,-5,113,0,0},{0,-5,105,4,4},{0,0,112,0,0}};
 private static final double[] TIMES={.72,1.90,5.38,6.70,11.28,12.51,17.77,19.12,24.75,26.05};
 private static final double[] LOOK={22,0,-29,0,16,0,25,0,-19,0};
 private static final double[] GLANCE_Y={-5,0,5,0,2,0,-7,0,-3,0};
 private static final double[] BLINKS={1.32,4.12,8.48,13.18,13.49,20.72,27.52};
 private final double[] val=POSE[0].clone(),vel=new double[val.length],goal=new double[val.length];
 // One microphone level, shaped into five short accents; not a frequency analyzer.
 private static final double STATUS_Y=420, PRESENCE_Y=438, TAU=2*Math.PI;
 private static final double[] TRACE_WIDTH={42,33,23};
 private static final double[] METER_HEIGHT={12,27,39,30,15}, METER_ATTACK={34,46,60,52,38};
 private final double[] meterLevel=new double[METER_HEIGHT.length];
 private int st,previous;private double born=0,listenBorn=-1,tick=-1,level,levelAt=-10,en,prevEn,stressAt=-10;
 private boolean afterSpeech;private String caption="";
 public String state(){return ID[st];}
 public void event(String state,String text,double t){
  if("connecting".equals(state)||"wake_ack".equals(state))state="waking";
  boolean wasListening=showMeter();
  int n=-1;for(int i=0;i<ID.length;i++)if(ID[i].equals(state)){n=i;break;}
  if(n<0)return;
  if(n!=st){advance(t);previous=st;st=n;born=t;afterSpeech=n==0&&previous==3;level=en=prevEn=0;levelAt=stressAt=-10;}
  caption=text==null?"":text;
  if(showMeter()&&!wasListening){listenBorn=t;java.util.Arrays.fill(meterLevel,0);}
  else if(!showMeter())listenBorn=-1;
 }
 public void amplitude(double v,double t){if((st==1||st==3)&&Double.isFinite(v)){level=clip(v,0,1);levelAt=t;}}
 private boolean showMeter(){return st==1&&caption.isEmpty();}
 private static int tint(int from,int to,double amount){
  int r=(int)Math.round((from>>16&255)+amount*((to>>16&255)-(from>>16&255)));
  int g=(int)Math.round((from>>8&255)+amount*((to>>8&255)-(from>>8&255)));
  int b=(int)Math.round((from&255)+amount*((to&255)-(from&255)));
  return r<<16|g<<8|b;
 }
 private static double clip(double x,double l,double r){return Math.max(l,Math.min(r,x));}
 private static double ease(double x){x=clip(x,0,1);return x*x*(3-2*x);}
 private static double pulse(double t,double start,double attack,double release){
  double d=t-start;return d<0||d>=attack+release?0:ease(d<attack?d/attack:1-(d-attack)/release);
 }
 private void target(double t){
  System.arraycopy(POSE[st],0,goal,0,goal.length);
  double a=t-born;
  if(st==0){double z=a%30;
   for(int i=0;i<TIMES.length&&z>=TIMES[i];i++){goal[0]=LOOK[i];goal[1]=GLANCE_Y[i];}
  }else if(st==1||st==6){
   // On wake: catch the voice, open, settle. A returning listener makes a much smaller motion.
   double perk=pulse(a,.012,.065,.25)*(previous==6?0:previous==3?.38:1);
   goal[1]+=-22*perk-2.8*en;goal[2]+=13*perk+3*en;
   double curious=pulse(a,.56,.19,.46);goal[0]-=8*curious;goal[3]+=4*curious;
  }else if(st==7){
   goal[2]+=4*pulse(a,.0,.10,.25);
  }else if(st==8){
   goal[0]+=6*pulse(a,.04,.16,.35);goal[1]-=4*pulse(a,.08,.13,.27);
  }else if(st==2){
   double hold=ease((a-.08)/.17),other=ease((a-2.08)/.26);
   goal[0]=-36*hold+58*other;goal[1]+=-10*hold+4*other;
   goal[3]=17*hold*(1-other);goal[4]=12*other;
  }else if(st==3){double accent=pulse(t,stressAt,.075,.26);
   // Look at the listener; small paired nods follow actual accents, not a metronome.
   goal[1]+=10*accent-4*en;goal[2]+=9*en-13*accent;
  }
 }
 private void advance(double t){
  if(tick<0){tick=t;return;}double dt=t-tick;if(dt<=0)return;
  double raw=(st==1||st==3)?level*Math.exp(-Math.max(0,t-levelAt-.055)*9):0;
  en+=(raw-en)*(1-Math.exp(-Math.min(dt,.75)*(raw>en?24:10)));
  if(showMeter())for(int i=0;i<meterLevel.length;i++){
   double rate=raw>meterLevel[i]?METER_ATTACK[i]:13+(i%3);
   meterLevel[i]+=(raw-meterLevel[i])*(1-Math.exp(-Math.min(dt,.60)*rate));
  }
  if(st==3&&en>.33&&prevEn<=.33&&t-stressAt>.37)stressAt=t;
  prevEn=en;
  double start=tick;
  // The idle screen sleeps for long holds. Resume before the latest cue, not at its endpoint.
  if(dt>.6){start=t-.6;target(start);System.arraycopy(goal,0,val,0,val.length);java.util.Arrays.fill(vel,0);}
  while(t-start>1e-8){double h=Math.min(t-start,1./120);target(start+h*.5);start+=h;
   for(int i=0;i<val.length;i++){double k=i<2?23:25, damp=i<2?.78:.86;
    vel[i]+=(k*k*(goal[i]-val[i])-2*damp*k*vel[i])*h;val[i]+=vel[i]*h;}
  }tick=t;
 }
 private double blink(double t,int side){
  double age=t-born,delay=side*.016,b=0;
  if(st==0){double z=age%30;for(double point:BLINKS)b=Math.max(b,pulse(z,point+delay,.067,.132));
   if(afterSpeech)b=Math.max(b,pulse(age,.20+delay,.065,.16));
  }else if(st==1||st==3||st==6)b=pulse(age,2.73+delay,.067,.14);
  else if(st==2||st==7||st==8)b=pulse(age,1.42+delay,.075,.145);
  return b;
 }
 public long nextDelay(double t){
  double a=t-born;if(a<.75)return 16;if(st==4||st==5)return 60000;
  if(st==6)return 800;
  if(st==3||st==1)return en>.02?16:32;
  if(st==2||st==7||st==8)return a<2.8?20:48; // quiet eyes, but the small signal still moves
  if(st==9)return 800;
  double z=a%30,next=30-z;
  for(double e:TIMES){if(z>=e&&z<e+.46)return 16;if(e>z)next=Math.min(next,e-z);}
  for(double e:BLINKS){if(z>=e&&z<e+.25)return 16;if(e>z)next=Math.min(next,e-z);}
  return (long)clip(next*1000,16,5000);
 }
 public void draw(Paint p,double t){
  advance(t);p.stage(BACK);
  for(int i=0;i<2;i++){
   double b=blink(t,i),lid=val[3+i],open=Math.max(8,val[2]-lid),h=8+(open-8)*(1-b);
   double y=238+val[1]+lid*.5+b*open*.09;
   // Radius shrinks with the eyelid, avoiding a squared blink or distorted corner.
   p.eye(400+val[0]+(i==0?-96:96),y,78,h,Math.min(29,h*.5),(st==4||st==5)?DIM:AMBER);
  }
  String line=st==4?(caption.isEmpty()?"麦克风已关闭 · 点击恢复":caption):
   st==5?(caption.isEmpty()?"未连接 · 请检查设置":caption):
   st==3?caption:st==9?"需要时，再叫我":"";
  if(!line.isEmpty())p.text(line,406,CAPTION);
  drawSignal(p,t,st==3&&!line.isEmpty());
  if(showMeter()){
   // Five rounded marks, no horizontal track or metronome.
   double enter=.65+.35*ease((t-listenBorn)/.13);
   for(int i=0;i<meterLevel.length;i++){
    double strength=Math.sqrt(clip((meterLevel[i]-.015)/.90,0,1));
    p.meter(400+(i-2)*16,STATUS_Y,6,6+strength*METER_HEIGHT[i],
     tint(BACK,AMBER,enter*(.56+.38*strength)));
   }
  }
 }
 /** Presentation only: quiet motion conveys the phase, never fictitious mic or reply text. */
 private void drawSignal(Paint p,double t,boolean replyShown){
  if(st!=2&&st!=3&&st!=7&&st!=8)return;
  double age=Math.max(0,t-born), enter=.70+.30*ease(age/.19);
  if(st==7){
   // A short text trace reveals each line in turn as speech is recognized.
   for(int i=0;i<TRACE_WIDTH.length;i++){
    double trace=ease(.5-.5*Math.cos(TAU*(age/1.5-i*.18)));
    double y=STATUS_Y-8+i*8, w=TRACE_WIDTH[i], lit=4+(w-4)*trace;
    p.signal(380+w/2,y,w,3.5,signalInk(enter*.22));
    p.signal(380+lit/2,y,lit,3.5,signalInk(enter*(.48+.37*trace)));
   }
  }else if(st==2){
   // A soft ellipsis: tiny staggered lifts, not an all-at-once blink.
   for(int i=0;i<3;i++){
    double lift=ease(.5+.5*Math.cos(TAU*(age/1.48-i*.185)));
    double d=5.8+1.9*lift;
    p.signal(400+(i-1)*14,STATUS_Y-4*lift,d,d,signalInk(enter*(.35+.49*lift)));
   }
  }else if(st==8){
   // A traveling magnifier, optically centered with its diagonal handle.
   double scan=Math.sin(TAU*age/1.8);
   double x=396+6*scan, y=STATUS_Y-3;
   int ink=signalInk(enter*(.67+.17*(.5+.5*scan)));
   for(int i=0;i<6;i++)p.signal(x+7+i*.91,y+7+i*.91,3.3,3.3,ink);
   p.signal(x,y,21,21,ink);
   p.signal(x,y,15.4,15.4,BACK);
  }else{
   // Outbound ripples read as playback, clearly separate from the mic's five bars.
   double x=394, y=replyShown?PRESENCE_Y:STATUS_Y;
   p.signal(x-3,y,5.5,5.5,signalInk(enter*.76));
   for(int i=0;i<2;i++){
    double lift=ease(.5+.5*Math.cos(TAU*(age/1.28-i*.24)));
    double rad=7.5+i*6.0+1.7*lift;
    int ink=signalInk(enter*(.29+.49*lift));
    for(int j=-5;j<=5;j++){
     double angle=j*.18;
     p.signal(x+Math.cos(angle)*rad,y+Math.sin(angle)*rad,3.2,3.2,ink);
    }
   }
  }
 }
 private static int signalInk(double alpha){return tint(BACK,AMBER,alpha);}
}
