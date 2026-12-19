package local.xiaohe.relay;

/** Pure geometry and timing for the in-app optical rim; no audio or system overlays. */
final class ConversationRim {
 static final int WIDTH=800, HEIGHT=480, APERTURE_RADIUS=48;
 static final int CORE_DEPTH=13, BLOOM_DEPTH=38;
 static final int PEAK=224, ACTIVE_MIN=164, ACTIVE_MAX=182, RISE_MS=175, SETTLE_MS=900, BREATH_MS=3200;
 static final int FRAME_MS=55;
 private static final double TAU=2*Math.PI, SLEW_MS=520, OUTER=.7, RIDGE=3.8;
 private static final int SUBPIXELS=16, COLOR_STEPS=72;
 private static final byte[] CORE=profile(false), BLOOM=profile(true);

 static boolean visible(long session, boolean muted, String state){
  return session>0&&!muted&&("waking".equals(state)||"listening".equals(state)||VoicePhase.interruptible(state));
 }
 private static double smooth(double x){
  x=Math.max(0,Math.min(1,x));
  return x*x*(3-2*x);
 }
 private static double wrap(double turns){return turns-Math.floor(turns);}
 static int alpha(long ageMs){
  if(ageMs<=0)return 0;
  if(ageMs<RISE_MS)return (int)Math.round(PEAK*smooth(ageMs/(double)RISE_MS));
  if(ageMs<SETTLE_MS)return (int)Math.round(PEAK+(ACTIVE_MAX-PEAK)*smooth((ageMs-RISE_MS)/(double)(SETTLE_MS-RISE_MS)));
  double inhale=(1+Math.cos(TAU*((ageMs-SETTLE_MS)%BREATH_MS)/BREATH_MS))*.5;
  return (int)Math.round(ACTIVE_MIN+(ACTIVE_MAX-ACTIVE_MIN)*inhale);
 }

 enum Mode {
  WAKING(.00016), LISTENING(.000023), THINKING(.000037), SPEAKING(.000060);
  final double turnsPerMs;
  Mode(double turnsPerMs){this.turnsPerMs=turnsPerMs;}
  static Mode of(String name){
   if("waking".equals(name))return WAKING;
   if(VoicePhase.processing(name))return THINKING;
   if("speaking".equals(name))return SPEAKING;
   return LISTENING;
  }
 }
 static final class Flow {
  private Mode target=Mode.LISTENING;
  private long age;
  private double turn,speed,speech;
  void reset(long elapsed,Mode mode){
   age=Math.max(0,elapsed);target=mode;speed=mode.turnsPerMs;
   turn=wrap(age*speed+.10);speech=mode==Mode.SPEAKING?1:0;
  }
  void aim(Mode mode,long elapsed){advance(elapsed);target=mode;}
  void advance(long elapsed){
   long dt=elapsed-age;
   if(dt<=0)return;
   double decay=Math.exp(-dt/SLEW_MS), cruise=target.turnsPerMs;
   turn=wrap(turn+cruise*dt+(speed-cruise)*SLEW_MS*(1-decay));
   speed=cruise+(speed-cruise)*decay;
   double voice=target==Mode.SPEAKING?1:0;
   speech=voice+(speech-voice)*decay;
   age=elapsed;
  }
  double turn(){return turn;}
  int ridgeAlpha(){
   // An eased accent, not a second full-screen flash or a raw microphone meter.
   double pulse=2+2*Math.cos(TAU*(age%1780)/1780);
   return alpha(age)+(int)Math.round(speech*pulse*smooth((age-SETTLE_MS)/450.0));
  }
  int bloomAlpha(){return (int)Math.round(ridgeAlpha()*smooth((age-24)/210.0));}
 }

 private static byte[] profile(boolean bloom){
  int depth=bloom?BLOOM_DEPTH:CORE_DEPTH;
  byte[] result=new byte[depth*SUBPIXELS+1];
  for(int i=0;i<result.length;i++){
   double inset=i/(double)SUBPIXELS;
   if(inset<=OUTER||inset>=depth)continue;
   double crest=bloom?4.6:RIDGE, d=inset-crest, strength;
   if(d<0)strength=smooth((inset-OUTER)/(crest-OUTER));
   else if(bloom)strength=(.52*Math.exp(-d*d/122)+.48*Math.exp(-d*d/468))*smooth((depth-inset)/13);
   else strength=Math.exp(-d*d/11)*smooth((depth-inset)/3);
   result[i]=(byte)Math.round(strength*(bloom?178:255));
  }
  return result;
 }
 static double scale(int width,int height){return Math.min(width/(double)WIDTH,height/(double)HEIGHT);}
 static int drawDepth(int width,int height,boolean bloom){
  double depth=bloom?BLOOM_DEPTH:CORE_DEPTH;
  // The farthest equally-inset x/y pixel is on the diagonal of the inner arc.
  // Using the straight-edge depth cuts a square notch across the corner light.
  double diagonal=APERTURE_RADIUS-(APERTURE_RADIUS-depth)*Math.sqrt(.5);
  return (int)Math.ceil(scale(width,height)*diagonal)+1;
 }
 static void fillMask(byte[] data,int stride,int width,int height,boolean bloom){
  byte[] profile=bloom?BLOOM:CORE;
  double scale=scale(width,height), radius=APERTURE_RADIUS*scale;
  double sampleScale=SUBPIXELS/scale;
  int halfWidth=(width+1)/2,halfHeight=(height+1)/2;
  int depth=drawDepth(width,height,bloom);
  // Mirror one quadrant. Each sample is offset from a parallel rounded-rect edge;
  // the only square roots are in the small corner. Center bytes stay transparent.
  for(int y=0;y<halfHeight;y++){
   double sy=y+.5;
   int row=y*stride, mirrored=(height-1-y)*stride;
   int end=y<depth?halfWidth:Math.min(halfWidth,depth);
   for(int x=0;x<end;x++){
    double sx=x+.5;
    double inside=sx<radius&&sy<radius?radius-Math.hypot(radius-sx,radius-sy):Math.min(sx,sy);
    int i=(int)Math.round(inside*sampleScale);
    if(i<=0||i>=profile.length)continue;
    byte a=profile[i];
    data[row+x]=data[row+width-1-x]=data[mirrored+x]=data[mirrored+width-1-x]=a;
   }
  }
 }
 static int[] colors(boolean bloom){
  int[] result=new int[COLOR_STEPS+1];
  for(int i=0;i<COLOR_STEPS;i++){
   double u=i/(double)COLOR_STEPS;
   // Match the honey-gold face; two warm glints move around a muted champagne base.
   double cream=Math.exp(-7.3*(1-Math.cos(TAU*(u-.61))));
   double peach=Math.exp(-12.5*(1-Math.cos(TAU*(u-.14))));
   double gold=.5+.5*Math.cos(TAU*(u-.83));
   int base=rgb(0xb7824e,0xc69764,gold);
   int peachTint=rgb(0xf1ae86,0xffd39a,.5+.5*Math.sin(TAU*(u-.14)*2));
   int hue=rgb(rgb(base,peachTint,peach*.92),0xffe8bf,cream*.86);
   double opacity=(bloom?.57:.59)+peach*.33+cream*.36;
   if(!bloom)hue=rgb(hue,0xfff4de,.20+.21*Math.max(cream,peach));
   result[i]=(int)Math.round(255*Math.min(1,opacity))<<24|hue;
  }
  result[COLOR_STEPS]=result[0]; // no color discontinuity at the sweep seam
  return result;
 }
 private static int rgb(int from,int to,double t){
  return channel(from>>>16,to>>>16,t)<<16|channel(from>>>8,to>>>8,t)<<8|channel(from,to,t);
 }
 private static int channel(int a,int b,double t){
  int x=a&255,y=b&255;return (int)Math.round(x+(y-x)*t);
 }
 private ConversationRim(){}
}
