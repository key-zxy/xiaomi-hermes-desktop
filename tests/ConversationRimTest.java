package local.xiaohe.relay;

/** Timings and pixel masks shared with the Android renderer, without requiring a device. */
public class ConversationRimTest {
 private static int checks;
 private static void ok(boolean condition,String what){checks++;if(!condition)throw new AssertionError(what);}
 private static int alpha(long t){return ConversationRim.alpha(t);}
 private static final int W=ConversationRim.WIDTH,H=ConversationRim.HEIGHT;
 private static int sample(byte[] mask,int stride,int x,int y){return mask[y*stride+x]&255;}
 private static double travel(double from,double to){return (1+to-from)%1;}
 public static void main(String[] args){
  for(String s:new String[]{"waking","listening","thinking","speaking"}){
   ok(ConversationRim.visible(42,false,s),s+" during active turn");
   ok(!ConversationRim.visible(0,false,s),s+" after true end / stale bus");
   ok(!ConversationRim.visible(42,true,s),s+" with microdevice muted");
  }
  for(String s:new String[]{"standby","offline","muted","unrecognized","",null})
   ok(!ConversationRim.visible(42,false,s),"silent state hides immediately: "+s);
  ok(!ConversationRim.visible(-1,false,"listening"),"invalid generation");
  long crest=ConversationRim.RISE_MS,settle=ConversationRim.SETTLE_MS,period=ConversationRim.BREATH_MS;
  int hi=ConversationRim.ACTIVE_MAX,lo=ConversationRim.ACTIVE_MIN;
  ok(alpha(0)==0,"wake starts from black");
  ok(alpha(75)>0&&alpha(75)<ConversationRim.PEAK,"soft, fast arrival");
  ok(alpha(crest)==ConversationRim.PEAK&&crest<=200,"arrival crest before 200 ms");
  ok(alpha(640)>hi&&alpha(640)<ConversationRim.PEAK,"settles gently");
  ok(alpha(settle-1)==alpha(settle)&&alpha(settle)==hi,"no alpha jump at first breath");
  ok(alpha(settle+period/2)==lo&&alpha(settle+period)==hi,"one slow breath without vanishing");
  ok(lo<alpha(settle+period/4)&&alpha(settle+period/4)<hi,"breathing passes through intermediate light");
  ok(alpha(60000)==alpha(60000+period),"re-entering a session need not flash");
  ok(50<=ConversationRim.FRAME_MS&&ConversationRim.FRAME_MS<=63,"edge never runs at panel refresh rate");

  ConversationRim.Flow flow=new ConversationRim.Flow();
  flow.reset(0,ConversationRim.Mode.WAKING);
  flow.advance(90);double turn=flow.turn();
  ok(turn>.10,"wake moves the highlights");
  ok(flow.bloomAlpha()>0&&flow.bloomAlpha()<flow.ridgeAlpha(),"light appears at the edge before filling out");
  flow.aim(ConversationRim.Mode.LISTENING,90);
  ok(flow.turn()==turn,"state change never jumps the highlight");
  flow.advance(2000);double listening=flow.turn();
  flow.advance(3000);double listenStep=travel(listening,flow.turn());
  flow.aim(ConversationRim.Mode.THINKING,3000);
  flow.advance(5500);double thinking=flow.turn();
  flow.advance(6500);double thinkStep=travel(thinking,flow.turn());
  flow.aim(ConversationRim.Mode.SPEAKING,6500);double last=flow.turn();int lastA=flow.ridgeAlpha();
  boolean smooth=true;
  for(int t=6555;t<=8500;t+=55){
   flow.advance(t);double step=travel(last,flow.turn());int a=flow.ridgeAlpha();
   smooth&=step>0&&step<.005&&Math.abs(lastA-a)<=3&&lo<=a&&a<=hi+4;
   last=flow.turn();lastA=a;
  }
  ok(smooth,"speaking flow is paced, continuous and never strobes");
  flow.advance(9000);double speaking=flow.turn();flow.advance(10000);
  ok(.027>listenStep&&.020<listenStep&&thinkStep>listenStep&&travel(speaking,flow.turn())>thinkStep,
     "listening breathes slowly, thinking glides, speaking is a little quicker");
  ok(flow.bloomAlpha()==flow.ridgeAlpha(),"the bloom and ridge breathe together after wake");

  byte[] core=new byte[W*H],bloom=new byte[W*H];
  ConversationRim.fillMask(core,W,W,H,false);
  ConversationRim.fillMask(bloom,W,W,H,true);
  int x=W/2;
  ok(sample(core,W,x,0)==0&&sample(core,W,x,1)>0&&sample(core,W,x,3)>240,"the visible highlight hugs the glass, not an inset frame");
  ok(sample(core,W,x,7)<sample(core,W,x,5)&&sample(core,W,x,13)==0,"fine line recedes quickly into the softer light");
  ok(sample(bloom,W,x,24)>=35&&sample(bloom,W,x,30)>10&&sample(bloom,W,x,35)>0&&sample(bloom,W,x,38)==0,
     "light falls off gradually to 38 px inside the aperture");
  int clear=ConversationRim.drawDepth(W,H,true);
  boolean symmetric=true,untouched=true,arcJoin=true;
  for(byte[] mask:new byte[][]{core,bloom}){
   for(int y=0;y<H;y++)for(int j=0;j<W;j++){
    byte a=mask[y*W+j];
    symmetric&=a==mask[y*W+W-1-j]&&a==mask[(H-1-y)*W+j];
    if(y>=clear&&y<H-clear&&j>=clear&&j<W-clear)untouched&=a==0;
   }
   for(int y=0;y<38;y++)arcJoin&=Math.abs(sample(mask,W,47,y)-sample(mask,W,48,y))<=2&&sample(mask,W,48,y)==sample(mask,W,x,y);
   ok(sample(mask,W,0,0)==0&&sample(mask,W,12,12)==0&&sample(mask,W,20,2)==0,"no light outside the rounded physical aperture");
  }
  ok(symmetric&&untouched,"both masks honor all four physical edges and leave the entire content area untouched");
  ok(arcJoin,"the rounded arc joins the straight strip tangentially without a color seam");
  ok(sample(core,W,17,17)>220&&sample(bloom,W,27,27)>40,"both nested profiles follow the arc");
  ok(sample(bloom,W,38,38)>0,"no square clipping where the diffuse arc extends past the straight depth");
  int w=601,h=361,stride=608;byte[] resized=new byte[stride*h];
  ConversationRim.fillMask(resized,stride,w,h,true);
  ok(sample(resized,stride,w/2,4)==sample(resized,stride,w/2,h-5)&&sample(resized,stride,w/2,h/2)==0
     &&sample(resized,stride,w,0)==0,"rounding remains symmetric with odd dimensions and padded rows");

  for(boolean soft:new boolean[]{true,false}){
   int[] colors=ConversationRim.colors(soft);
   int peach=colors[10],cream=colors[44],base=colors[27];
   ok(colors[0]==colors[colors.length-1],"perimeter color wraps without a seam");
   boolean honey=true;
   for(int color:colors){
    int red=color>>>16&255, green=color>>>8&255, blue=color&255;
    honey&=red>=green+8&&green>=blue+12;
   }
   ok(honey,"the full rim stays in Xiaohe's honey/champagne range, with no cool sectors");
   ok(cream>>>24>(base>>>24)+60&&peach>>>24>(base>>>24)+60&&(cream>>>8&255)>(peach>>>8&255)+10,
      "distinct cream and amber-peach highlights move along the dimmer gold base");
   boolean noStep=true;
   for(int i=1;i<colors.length;i++)for(int channel=0;channel<32;channel+=8)
    noStep&=Math.abs((colors[i]>>>channel&255)-(colors[i-1]>>>channel&255))<=32;
   ok(noStep,"neighboring colors have no sharp stripe boundary");
  }
  System.out.println(checks+" conversation-rim checks passed");
 }
}
