package local.xiaohe.relay;

/** The rim belongs to the real voice session, never to raw microphone activity. */
final class ConversationRim {
 static final int PEAK=166, HOLD=88, RISE_MS=192, SETTLE_MS=1008;
 static boolean visible(long session, boolean muted, String state){
  return session>0&&!muted&&("waking".equals(state)||"listening".equals(state)||"thinking".equals(state)||"speaking".equals(state));
 }
 private static double smooth(double x){return x*x*(3-2*x);}
 static int alpha(long ageMs){
  if(ageMs<=0)return 0;
  if(ageMs<RISE_MS)return (int)Math.round(PEAK*smooth(ageMs/(double)RISE_MS));
  if(ageMs<SETTLE_MS)return (int)Math.round(PEAK+(HOLD-PEAK)*smooth((ageMs-RISE_MS)/(double)(SETTLE_MS-RISE_MS)));
  return HOLD;
 }
 // Small reusable nine-slice. A soft ridge 1.5 pixels inside the glass, feathered
 // inward; radial corners join the four strips continuously. No full-screen shader.
 static final int CAP=28, TILE=2*CAP+1, RGB=0xffb878;
 static int texel(int x,int y){
  double px=x+.5,py=y+.5,r=18.0;
  double qx=Math.abs(px-TILE*.5)-(TILE*.5-r),qy=Math.abs(py-TILE*.5)-(TILE*.5-r);
  double inside=r-Math.hypot(Math.max(0,qx),Math.max(0,qy))-Math.min(0,Math.max(qx,qy));
  if(inside<=-2||inside>=14)return 0;
  double d=inside-1.5;
  double v=d<0?Math.max(0,1+d/3.5):Math.exp(-d/3.5);
  if(inside>10)v*=Math.min(1,(14-inside)/4);
  return ((int)Math.round(255*v)<<24)|RGB;
 }
 private ConversationRim(){}
}
