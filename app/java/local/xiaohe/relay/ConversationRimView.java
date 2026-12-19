package local.xiaohe.relay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.View;
import java.nio.ByteBuffer;

/** Drawn inside the Activity; no touch/focus surface or overlay window. */
final class ConversationRimView extends View {
 private final Matrix rotation=new Matrix();
 private final ConversationRim.Flow flow=new ConversationRim.Flow();
 private Layer bloom,ridge;
 private long onset=-1;
 private boolean queued;
 private final Runnable tick=()->{queued=false;if(drawable())invalidate();};
 ConversationRimView(Context ctx){super(ctx);
  setClickable(false);setFocusable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setVisibility(GONE);
 }
 void sync(boolean show,long startedAt){sync(show,startedAt,"listening");}
 void sync(boolean show,long startedAt,String state){
  if(!show){cancelTick();if(getVisibility()!=GONE)setVisibility(GONE);return;}
  ConversationRim.Mode mode=ConversationRim.Mode.of(state);
  if(onset!=startedAt){
   cancelTick();onset=startedAt;flow.reset(age(),mode);
  }else flow.aim(mode,age());
  if(getVisibility()!=VISIBLE)setVisibility(VISIBLE);
  if(!queued)invalidate();
 }
 private long age(){return Math.max(0,SystemClock.uptimeMillis()-onset);}
 private boolean drawable(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE;}
 private void cancelTick(){if(queued){removeCallbacks(tick);queued=false;}}
 @Override protected void onWindowVisibilityChanged(int visibility){
  super.onWindowVisibilityChanged(visibility);
  if(visibility!=VISIBLE)cancelTick();
  else if(drawable())invalidate();
 }
 @Override protected void onDetachedFromWindow(){cancelTick();super.onDetachedFromWindow();}
 @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
  super.onSizeChanged(w,h,oldW,oldH);
  bloom=ridge=null;
 }
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);
  int w=getWidth(),h=getHeight();
  if(!drawable()||w<=0||h<=0)return;
  flow.advance(age());
  int light=flow.ridgeAlpha();
  if(light>0){
   if(ridge==null){bloom=new Layer(w,h,true);ridge=new Layer(w,h,false);}
   rotation.setRotate((float)(360*flow.turn()));
   rotation.postScale(w*.5f,h*.5f);
   rotation.postTranslate(w*.5f,h*.5f);
   bloom.draw(canvas,rotation,flow.bloomAlpha());
   ridge.draw(canvas,rotation,light);
  }
  if(!queued)queued=postDelayed(tick,ConversationRim.FRAME_MS);
 }
 private static final class Layer {
  private final Paint ink=new Paint(Paint.FILTER_BITMAP_FLAG);
  private final SweepGradient sweep;
  private final int w,h,dx,dy;
  Layer(int w,int h,boolean bloom){
   this.w=w;this.h=h;
   int depth=ConversationRim.drawDepth(w,h,bloom);
   dx=Math.min(w/2,depth);dy=Math.min(h/2,depth);
   Bitmap mask=Bitmap.createBitmap(w,h,Bitmap.Config.ALPHA_8);
   int stride=mask.getRowBytes();
   byte[] pixels=new byte[stride*h];
   ConversationRim.fillMask(pixels,stride,w,h,bloom);
   mask.copyPixelsFromBuffer(ByteBuffer.wrap(pixels));
   BitmapShader shape=new BitmapShader(mask,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
   sweep=new SweepGradient(0,0,ConversationRim.colors(bloom),null);
   // Mixed bitmap/sweep shaders work on the LX04's API 27 without a saveLayer.
   ink.setShader(new ComposeShader(shape,sweep,PorterDuff.Mode.SRC_IN));
  }
  void draw(Canvas canvas,Matrix rotation,int alpha){
   if(alpha<=0)return;
   sweep.setLocalMatrix(rotation);
   ink.setAlpha(alpha);
   // Skip the entire central rectangle; the softly shaded edges already fit.
   canvas.drawRect(0,0,w,dy,ink);
   canvas.drawRect(0,h-dy,w,h,ink);
   canvas.drawRect(0,dy,dx,h-dy,ink);
   canvas.drawRect(w-dx,dy,w,h-dy,ink);
  }
 }
}
