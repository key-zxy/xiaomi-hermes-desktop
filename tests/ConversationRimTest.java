package local.xiaohe.relay;

/** Pure JVM contract for the conversation indicator, incl. the pixels used by Android. */
public class ConversationRimTest {
 private static int checks;
 private static void ok(boolean condition,String what){checks++;if(!condition)throw new AssertionError(what);}
 private static int a(int x,int y){return ConversationRim.texel(x,y)>>>24;}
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
  ok(ConversationRim.alpha(0)==0,"wake starts from black");
  ok(ConversationRim.alpha(75)>0&&ConversationRim.alpha(75)<ConversationRim.PEAK,"soft arrival");
  ok(ConversationRim.alpha(192)==ConversationRim.PEAK,"arrival crest");
  ok(ConversationRim.alpha(640)>ConversationRim.HOLD&&ConversationRim.alpha(640)<ConversationRim.PEAK,"settles gently");
  ok(ConversationRim.alpha(1008)==ConversationRim.HOLD,"settled in about one second");
  ok(ConversationRim.alpha(60000)==ConversationRim.HOLD,"resume an old conversation without flashing");
  int center=ConversationRim.CAP,n=ConversationRim.TILE;
  ok(a(center,center)==0,"untouched center of screen");
  ok(a(0,0)==0,"rounded glass corner");
  ok(a(center,1)>a(center,0)&&a(center,1)>a(center,4)&&a(center,4)>a(center,9),"edge softly falls inward");
  ok(a(center,14)==0,"no glow deeper than 14 px at native resolution");
  ok(a(5,5)>10,"rounded corners join straight strips");
  boolean four=true,seam=true;for(int y=0;y<n;y++)for(int x=0;x<n;x++){
   four&=a(x,y)==a(n-1-x,y)&&a(x,y)==a(y,x)&&a(x,y)==a(x,n-1-y);
   if(x==center)seam&=a(x-1,y)==a(x,y)&&a(x+1,y)==a(x,y);
  }
  ok(four,"symmetric on all four physical sides");ok(seam,"seamless nine-slice joins");
  System.out.println(checks+" conversation-rim checks passed");
 }
}
