package local.xiaohe.relay;

/** The rim belongs to the real voice session, never to raw microphone activity. */
final class ConversationRim {
 static final int PEAK=132, ACTIVE_MIN=53, ACTIVE_MAX=81, RISE_MS=210, SETTLE_MS=1050, BREATH_MS=3200;
 static final int FRAME_MS=55;
 static boolean visible(long session, boolean muted, String state){
  return session>0&&!muted&&("waking".equals(state)||"listening".equals(state)||"thinking".equals(state)||"speaking".equals(state));
 }
 private static double smooth(double x){return x*x*(3-2*x);}
 static int alpha(long ageMs){
  if(ageMs<=0)return 0;
  if(ageMs<RISE_MS)return (int)Math.round(PEAK*smooth(ageMs/(double)RISE_MS));
  if(ageMs<SETTLE_MS)return (int)Math.round(PEAK+(ACTIVE_MAX-PEAK)*smooth((ageMs-RISE_MS)/(double)(SETTLE_MS-RISE_MS)));
  long phase=(ageMs-SETTLE_MS)%BREATH_MS;
  double inhale=(1+Math.cos(2*Math.PI*phase/BREATH_MS))*.5;
  return (int)Math.round(ACTIVE_MIN+(ACTIVE_MAX-ACTIVE_MIN)*inhale);
 }
 // Median radius of the LX04's lit aperture, not the separate black bezel.
 // The signed distance makes each band a true parallel inset around the arc.
 // The small fixed tile flattens after the tangent into four nine-slice strips.
 static final int APERTURE_RADIUS=48, CAP=58, TILE=2*CAP+1, RGB=0xffb878;
 private static final double RIDGE=4.5, OUTER=1.25, INNER=14;
 static int texel(int x,int y){
  double radius=APERTURE_RADIUS;
  double qx=Math.abs(x+.5-TILE*.5)-(TILE*.5-radius),qy=Math.abs(y+.5-TILE*.5)-(TILE*.5-radius);
  double inside=radius-Math.hypot(Math.max(0,qx),Math.max(0,qy))-Math.min(0,Math.max(qx,qy));
  if(inside<=OUTER||inside>=INNER)return 0;
  double d=inside-RIDGE;
  double v=d<0?smooth((inside-OUTER)/(RIDGE-OUTER)):Math.exp(-d*d/13.5);
  if(inside>11)v*=smooth((INNER-inside)/(INNER-11));
  return ((int)Math.round(255*v)<<24)|RGB;
 }
 private ConversationRim(){}
}
