package local.xiaohe.relay;
import android.content.Context;import android.graphics.*;import android.view.View;import android.os.SystemClock;
/** Native flat panel: no WebView, eye sprites, projection, shaders or per-frame bitmap allocations. */
public final class EyesView extends View implements FaceScene.Paint {
 final FaceScene face=new FaceScene();
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 final long start=SystemClock.uptimeMillis();final Runnable redraw=this::invalidate;
 Canvas c;boolean active=true;
 private final android.text.TextPaint subtitle=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 private android.text.StaticLayout lines;
 private String laidOut="";
 private int laidSide;
 private CharSequence faceGuide; private String accessiblePhase="";
 public EyesView(Context ctx){super(ctx);setBackgroundColor(0xff000000|FaceScene.BACK);paint.setTextSize(23);paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));}
 double now(){return (SystemClock.uptimeMillis()-start)/1000.;}
 void state(String s,String caption){
  face.event(s,caption,now());
  updateAccessibility(s);
  invalidate();
 }
 private void updateAccessibility(String state){
  if(state==null)state="";
  String phase;
  switch(state){
   case "waking":phase="正在唤醒";break;
   case "listening":phase="正在听";break;
   case "transcribing":phase="正在识别";break;
   case "thinking":phase="正在思考";break;
   case "tool":phase="正在查询";break;
   case "speaking":phase="正在播报";break;
   case "muted":phase="麦克风已关闭";break;
   case "offline":phase="语音未连接";break;
   default:phase="";break;
  }
  if(phase.equals(accessiblePhase))return;
  if(faceGuide==null)faceGuide=getContentDescription();
  accessiblePhase=phase;
  setContentDescription(phase.isEmpty()?faceGuide:(faceGuide==null?"":faceGuide.toString())+" "+phase+"。");
 }
 void level(float v){face.amplitude(v,now());if(active)invalidate();}
 void running(boolean b){active=b;removeCallbacks(redraw);if(b)invalidate();}
 @Override protected void onDetachedFromWindow(){removeCallbacks(redraw);super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(!active)return;c=canvas;double t=now();c.save();
 float scale=Math.min(getWidth()/800f,getHeight()/480f);c.translate((getWidth()-800*scale)/2,(getHeight()-480*scale)/2);c.scale(scale,scale);
 face.draw(this,t);
 long captionDelay=drawCaption();
 c.restore();c=null;removeCallbacks(redraw);postDelayed(redraw,Math.min(captionDelay,face.nextDelay(t)));}
 private long drawCaption(){
  DialogueCaption dialogue=FaceBus.caption;
  long now=SystemClock.uptimeMillis();
  dialogue.advance(now);
  if(dialogue.side==0){lines=null;laidOut="";return Long.MAX_VALUE;}
  String shown=dialogue.shown();
  if(shown.isEmpty()){lines=null;laidOut="";return 32;}
  boolean user=dialogue.side==DialogueCaption.USER;
  double entry=dialogue.entry(now);
  if(lines==null||dialogue.side!=laidSide||!shown.equals(laidOut)){
   laidOut=shown;laidSide=dialogue.side;
   // Lay out only the last 240 code points. The newest complete lines stay visible.
   int count=shown.codePointCount(0,shown.length());
   String tail=count>240?shown.substring(shown.offsetByCodePoints(0,count-240)):shown;
   subtitle.setTextSize(25);
   subtitle.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
   lines=android.text.StaticLayout.Builder.obtain(tail,0,tail.length(),subtitle,676)
    .setAlignment(user?android.text.Layout.Alignment.ALIGN_OPPOSITE:android.text.Layout.Alignment.ALIGN_NORMAL)
    .setTextDirection(android.text.TextDirectionHeuristics.LTR).setIncludePad(false)
    .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE).setLineSpacing(4,1).build();
  }
  subtitle.setColor(user?0xfff4efe9:0xffffcd91);
  subtitle.setAlpha((int)(135+120*entry));
  int first=Math.max(0,lines.getLineCount()-2), top=lines.getLineTop(first);
  c.save();
  c.clipRect(45,325,755,403);
  c.translate(62+(float)((1-entry)*dialogue.side*24),392-lines.getHeight());
  c.clipRect(-30,top,705,lines.getHeight());
  lines.draw(c);
  c.restore();
  return entry<1?16:dialogue.visible<dialogue.text.length()?32:dialogue.hideAt==Long.MAX_VALUE?Long.MAX_VALUE:
    Math.max(16,dialogue.hideAt-now);
 }
 public void stage(int rgb){c.drawColor(0xff000000|rgb);}
 public void eye(double x,double y,double w,double h,double r,int rgb){paint.setColor(0xff000000|rgb);
 c.drawRoundRect((float)(x-w/2),(float)(y-h/2),(float)(x+w/2),(float)(y+h/2),(float)r,(float)r,paint);}
 public void meter(double x,double y,double w,double h,int rgb){eye(x,y,w,h,Math.min(w,h)*.5,rgb);}
 public void text(String s,double y,int rgb){paint.setColor(0xff000000|rgb);
 if(paint.measureText(s)>710){int n=paint.breakText(s,true,680,null);if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;s=s.substring(0,n)+"…";}c.drawText(s,400,(float)y,paint);}
}
