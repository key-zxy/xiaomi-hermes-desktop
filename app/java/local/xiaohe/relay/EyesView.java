package local.xiaohe.relay;
import android.content.Context;import android.graphics.*;import android.view.View;import android.os.SystemClock;
/** Native flat panel: no WebView, eye sprites, projection, shaders or per-frame bitmap allocations. */
public final class EyesView extends View implements FaceScene.Paint {
 final FaceScene face=new FaceScene();
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 final long start=SystemClock.uptimeMillis();final Runnable redraw=this::invalidate;
 Canvas c;boolean active=true;
 public EyesView(Context ctx){super(ctx);setBackgroundColor(0xff000000|FaceScene.BACK);paint.setTextSize(23);paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));}
 double now(){return (SystemClock.uptimeMillis()-start)/1000.;}
 void state(String s,String caption){face.event(s,caption,now());invalidate();}
 void level(float v){face.amplitude(v,now());if(active)invalidate();}
 void running(boolean b){active=b;removeCallbacks(redraw);if(b)invalidate();}
 @Override protected void onDetachedFromWindow(){removeCallbacks(redraw);super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(!active)return;c=canvas;double t=now();c.save();
 float scale=Math.min(getWidth()/800f,getHeight()/480f);c.translate((getWidth()-800*scale)/2,(getHeight()-480*scale)/2);c.scale(scale,scale);
 face.draw(this,t);c.restore();c=null;removeCallbacks(redraw);postDelayed(redraw,face.nextDelay(t));}
 public void stage(int rgb){c.drawColor(0xff000000|rgb);}
 public void eye(double x,double y,double w,double h,double r,int rgb){paint.setColor(0xff000000|rgb);
 c.drawRoundRect((float)(x-w/2),(float)(y-h/2),(float)(x+w/2),(float)(y+h/2),(float)r,(float)r,paint);}
 public void meter(double x,double y,double w,double h,int rgb){eye(x,y,w,h,Math.min(w,h)*.5,rgb);}
 public void text(String s,double y,int rgb){paint.setColor(0xff000000|rgb);
 if(paint.measureText(s)>710){int n=paint.breakText(s,true,680,null);if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;s=s.substring(0,n)+"…";}c.drawText(s,400,(float)y,paint);}
}
