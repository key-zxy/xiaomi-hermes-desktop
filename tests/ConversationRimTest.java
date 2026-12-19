package local.xiaohe.relay;

/** Pure JVM contract for the conversation indicator, incl. the pixels used by Android. */
public class ConversationRimTest {
 private static int checks;
 private static void ok(boolean condition,String what){checks++;if(!condition)throw new AssertionError(what);}
 private static int a(int x,int y){return ConversationRim.texel(x,y)>>>24;}
 private static int alpha(long t){return ConversationRim.alpha(t);}
 public static void main(String[] args){
  String[] talking={"waking","listening","thinking","speaking"};
  for(String s:talking){
   ok(ConversationRim.visible(42,false,s),s+" during active turn");
   ok(!ConversationRim.visible(0,false,s),s+" after true end / stale bus");
   ok(!ConversationRim.visible(42,true,s),s+" with microphone muted");
  }
  for(String s:new String[]{"standby","offline","muted","unrecognized","",null}){
   ok(!ConversationRim.visible(42,false,s),"silent state hides immediately: "+s);
  }
  ok(!ConversationRim.visible(-1,false,"listening"),"invalid generation");
  long crest=ConversationRim.RISE_MS,settle=ConversationRim.SETTLE_MS,period=ConversationRim.BREATH_MS;
  int hi=ConversationRim.ACTIVE_MAX,lo=ConversationRim.ACTIVE_MIN;
  ok(alpha(0)==0,"wake starts from black");
  ok(alpha(75)>0&&alpha(75)<ConversationRim.PEAK,"soft arrival");
  ok(alpha(crest)==ConversationRim.PEAK,"arrival crest");
  ok(alpha(640)>hi&&alpha(640)<ConversationRim.PEAK,"settles gently");
  ok(alpha(settle-1)==alpha(settle)&&alpha(settle)==hi,"first breath begins at settle without an alpha jump");
  ok(alpha(settle+period/2)==lo && alpha(settle+period)==hi,"takes one slow breath and never vanishes");
  ok(lo<alpha(settle+period/4)&&alpha(settle+period/4)<hi,"breathing passes through intermediate light");
  boolean smooth=true;
  for(long t=settle;t<settle+period*2;t+=ConversationRim.FRAME_MS){
   int v=alpha(t);
   smooth&=lo<=v&&v<=hi&&Math.abs(v-alpha(t+ConversationRim.FRAME_MS))<=2;
  }
  ok(smooth,"no abrupt brightness changes at the frame cadence");
  ok(alpha(60000)==alpha(60000+period),"re-entering an active session resumes the phase without a new flash");
  ok(50<=ConversationRim.FRAME_MS&&ConversationRim.FRAME_MS<=63,"edge never runs at display refresh rate");
  int center=ConversationRim.CAP,n=ConversationRim.TILE;
  ok(a(center,center)==0,"untouched center of screen");
  ok(a(0,0)==0&&a(5,5)==0&&a(12,12)==0,"no harsh marks outside rounded aperture");
  ok(a(center,0)==0&&a(center,1)<6&&a(center,4)>240&&a(center,4)>a(center,8)&&a(center,8)>a(center,12),"soft ridge inset well inside the straight glass edge");
  ok(a(center,14)==0,"no glow deeper than 14 px from aperture boundary");
  ok(a(17,17)>240&&a(13,21)>240&&a(23,12)>240,"parallel arc keeps same inset along diagonal");
  ok(a(20,0)==0&&a(20,2)==0,"no straight border across a clipped-off corner");
  int tangent=ConversationRim.APERTURE_RADIUS;
  ok(a(tangent-1,4)==a(tangent,4)&&a(tangent,4)==a(center,4),"arc joins straight strip tangentially");
  boolean four=true,seam=true;for(int y=0;y<n;y++)for(int x=0;x<n;x++){
   four&=a(x,y)==a(n-1-x,y)&&a(x,y)==a(y,x)&&a(x,y)==a(x,n-1-y);
   if(x==center)seam&=a(x-1,y)==a(x,y)&&a(x+1,y)==a(x,y);
  }
  ok(four,"symmetric on all four physical sides");ok(seam,"seamless nine-slice joins");
  System.out.println(checks+" conversation-rim checks passed");
 }
}
