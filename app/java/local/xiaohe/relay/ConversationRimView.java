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
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import java.nio.ByteBuffer;

/** Drawn inside the Activity; no touch/focus surface or overlay window. */
final class ConversationRimView extends View {
 private final Matrix rotation=new Matrix();
 private final ConversationRim.Flow flow=new ConversationRim.Flow();
 private Layer bloom,ridge;
 private final Handler main=new Handler(Looper.getMainLooper());
 private int sizeEpoch,failedEpoch=-1;
 private boolean building;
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
 @Override protected void onDetachedFromWindow(){cancelTick();dropLayers();super.onDetachedFromWindow();}
 @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
  super.onSizeChanged(w,h,oldW,oldH);
  dropLayers();
 }
 private void dropLayers(){sizeEpoch++;failedEpoch=-1;bloom=ridge=null;}
 private void ensureLayers(int w,int h){
  if(ridge!=null||building||failedEpoch==sizeEpoch)return;
  RimMaskRaster raster=RimMaskRaster.fit(w,h);
  if(!raster.scaled()){
   // In particular the 800x480 panel retains its original pixels and first-frame timing.
   try{Layer b=new Layer(raster,true),r=new Layer(raster,false);bloom=b;ridge=r;}
   catch(OutOfMemoryError unavailable){failedEpoch=sizeEpoch;} // the face and voice still work
   return;
  }
  // Build at most one pair at a time. A fold/rotation can supersede it without
  // ever flashing stale geometry. Idle/mute does not schedule or poll a worker.
  final int epoch=sizeEpoch;
  building=true;
  Thread worker=new Thread(()->{
   Layer soft=null,sharp=null;
   try{soft=new Layer(raster,true);sharp=new Layer(raster,false);}
   catch(OutOfMemoryError unavailable){/* suppress decoration, never the session */}
   final Layer b=soft,r=sharp;
   main.post(()->{
    building=false;
    if(epoch==sizeEpoch&&isAttachedToWindow()){
     if(r==null)failedEpoch=epoch;
     else{bloom=b;ridge=r;}
    }
    if(drawable())invalidate();
   });
  },"XiaoheRimMask");
  worker.start();
 }
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);
  int w=getWidth(),h=getHeight();
  if(!drawable()||w<=0||h<=0)return;
  flow.advance(age());
  int light=flow.ridgeAlpha();
  if(light>0&&ridge==null)ensureLayers(w,h);
  if(light>0&&ridge!=null){
   rotation.setRotate((float)(360*flow.turn()));
   rotation.postScale(w*.5f,h*.5f);
   rotation.postTranslate(w*.5f,h*.5f);
   bloom.draw(canvas,rotation,flow.bloomAlpha());
   ridge.draw(canvas,rotation,light);
  }
  if(failedEpoch!=sizeEpoch&&!queued)queued=postDelayed(tick,ConversationRim.FRAME_MS);
 }
 private static final class Layer {
  private final Paint ink=new Paint(Paint.FILTER_BITMAP_FLAG);
  private final SweepGradient sweep;
  private final int w,h,dx,dy;
  Layer(RimMaskRaster raster,boolean bloom){
   w=raster.viewW;h=raster.viewH;
   int rw=raster.maskW,rh=raster.maskH;
   int depth=ConversationRim.drawDepth(rw,rh,bloom);
   // One bilinear texel of clearance avoids clipping the diffuse rounded corner.
   int margin=raster.scaled()?1:0;
   dx=Math.min(w/2,RimMaskRaster.span(depth+margin,w,rw));
   dy=Math.min(h/2,RimMaskRaster.span(depth+margin,h,rh));
   Bitmap mask=Bitmap.createBitmap(rw,rh,Bitmap.Config.ALPHA_8);
   int stride=mask.getRowBytes();
   byte[] pixels=new byte[stride*rh];
   ConversationRim.fillMask(pixels,stride,rw,rh,bloom);
   mask.copyPixelsFromBuffer(ByteBuffer.wrap(pixels));
   BitmapShader shape=new BitmapShader(mask,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
   if(raster.scaled()){
    Matrix stretch=new Matrix();stretch.setScale(w/(float)rw,h/(float)rh);
    shape.setLocalMatrix(stretch);
   }
   sweep=new SweepGradient(0,0,ConversationRim.colors(bloom),null);
   // Mixed bitmap/sweep shaders work on the HardwareProfile's API 27 without a saveLayer.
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

/** Pure raster sizing shared with the hardware-independent regression. */
final class RimMaskRaster {
 static final int MAX_TEXELS=800*480,MAX_EDGE=1024;
 final int viewW,viewH,maskW,maskH;
 private RimMaskRaster(int w,int h,int mw,int mh){viewW=w;viewH=h;maskW=mw;maskH=mh;}
 static RimMaskRaster fit(int w,int h){
  if(w<=0||h<=0)throw new IllegalArgumentException("positive view size required");
  double f=Math.min(1,Math.min(MAX_EDGE/(double)Math.max(w,h),Math.sqrt(MAX_TEXELS/((double)w*h))));
  return new RimMaskRaster(w,h,Math.max(1,(int)Math.floor(w*f)),Math.max(1,(int)Math.floor(h*f)));
 }
 boolean scaled(){return maskW!=viewW||maskH!=viewH;}
 static int span(int source,int view,int mask){return (int)Math.ceil(source*(double)view/mask);}
}
