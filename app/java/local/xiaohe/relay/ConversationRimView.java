package local.xiaohe.relay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Drawn inside the Activity (not a system overlay); has no touch/focus surface. */
final class ConversationRimView extends View {
 private final Paint ink=new Paint(Paint.FILTER_BITMAP_FLAG);
 private final Rect[] src=new Rect[8];
 private final RectF[] dst=new RectF[8];
 private Bitmap tile;
 private long onset;
 ConversationRimView(Context ctx){super(ctx);
  setClickable(false);setFocusable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  setVisibility(GONE);
  for(int i=0;i<8;i++){src[i]=new Rect();dst[i]=new RectF();}
 }
 void sync(boolean show,long startedAt){
  if(!show){if(getVisibility()!=GONE)setVisibility(GONE);return;}
  if(getVisibility()==VISIBLE&&onset==startedAt)return;
  onset=startedAt;setVisibility(VISIBLE);invalidate();
 }
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){
  super.onSizeChanged(w,h,ow,oh);int cap=ConversationRim.CAP;
  float size=cap*Math.min(w/800f,h/480f);
  int[] xs={0,cap,cap+1,ConversationRim.TILE};
  float[] dx={0,size,w-size,w},dy={0,size,h-size,h};int i=0;
  for(int y=0;y<3;y++)for(int x=0;x<3;x++)if(x!=1||y!=1){
   src[i].set(xs[x],xs[y],xs[x+1],xs[y+1]);dst[i].set(dx[x],dy[y],dx[x+1],dy[y+1]);i++;
  }
 }
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);
  if(getVisibility()!=VISIBLE)return;
  if(tile==null){int n=ConversationRim.TILE;int[] pixels=new int[n*n];
   for(int y=0;y<n;y++)for(int x=0;x<n;x++)pixels[y*n+x]=ConversationRim.texel(x,y);
   tile=Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888);
  }
  long age=Math.max(0,SystemClock.uptimeMillis()-onset);
  ink.setAlpha(ConversationRim.alpha(age));
  for(int i=0;i<8;i++)canvas.drawBitmap(tile,src[i],dst[i],ink);
  // The settled rim is entirely static. No animator, polling or idle render loop.
  if(age<ConversationRim.SETTLE_MS)postInvalidateDelayed(Math.min(32,ConversationRim.SETTLE_MS-age));
 }
}
