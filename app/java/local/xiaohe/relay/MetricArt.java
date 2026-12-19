package local.xiaohe.relay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Quiet native visualizations; empty sensors never masquerade as zero. */
final class MetricArt extends View {
 private static final int[] COLORS={0xffffca8c,0xffa5c2ff,0xffa8d8bd,0xffefaaa0};
 private final int type;
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RectF box=new RectF();
 private final Path path=new Path();
 private final int[] samples=new int[18];
 private int size,start;
 private float sample=Float.NaN;
 MetricArt(Context c,int type){
  super(c);this.type=type;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }
 void sample(float value){
  sample=value;
  if(type==0){
   if(Float.isNaN(value)){size=start=0;}
   else{
    if(size==samples.length){samples[start]=Math.round(value);start=(start+1)%samples.length;}
    else {samples[(start+size)%samples.length]=Math.round(value);size++;}
   }
  }
  invalidate();
 }
 private void stroke(int color,float width){p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
 private void fill(int color){p.setColor(color);p.setStyle(Paint.Style.FILL);}
 private int muted(){return 0xff39343e;}
 private int ink(){return COLORS[type];}
 private float range(float x){return Math.max(0,Math.min(1,x));}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);
  float scale=Math.min(getWidth()/122f,getHeight()/76f);
  if(!(scale>0))return;
  c.save();c.translate((getWidth()-122*scale)*.5f,(getHeight()-76*scale)*.5f);c.scale(scale,scale);
  boolean data=!Float.isNaN(sample);
  switch(type){
   case 0:
    stroke(0xff38333c,1);for(int i=0;i<3;i++)c.drawLine(11,19+i*20,111,19+i*20,p);
    if(data&&size>0){
     path.reset();float x=10,y=0;
     for(int i=0;i<size;i++){
      x=11+i*100f/Math.max(1,size-1);
      if(size==1)x=61;
      y=57-range(samples[(start+i)%samples.length]/100f)*42;
      if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
     }
     if(size>1){stroke(ink(),2.3f);c.drawPath(path,p);}
     fill(ink());c.drawCircle(x,y,3,p);
    }
    break;
   case 1:
    box.set(33,10,89,66);
    for(int i=0;i<20;i++){
     float angle=-90+i*18f;
     stroke(muted(),3);c.drawArc(box,angle+2,12,false,p);
     float frac=data?range(sample/5f-i):0;
     if(frac>0){stroke(ink(),3);c.drawArc(box,angle+2,Math.max(1,12*frac),false,p);}
    }
    stroke(0xff726981,1.6f);c.drawRoundRect(50,33,72,44,3,3,p);
    for(int i=0;i<4;i++)c.drawLine(53+i*5,44,53+i*5,48,p);
    break;
   case 2:
    for(int i=0;i<10;i++){
     float x=15+i*9.5f, height=20+((i%5)==0?9:0);
     fill(muted());c.drawRoundRect(x,53-height,x+5.5f,53,2,2,p);
     float frac=data?range(sample/10f-i):0;
     if(frac>0){fill(ink());c.drawRoundRect(x,53-height*frac,x+5.5f,53,2,2,p);}
    }
    stroke(0xff4c454b,1);c.drawLine(12,63,110,63,p);
    break;
   default:
    stroke(muted(),3);c.drawRoundRect(55,11,69,60,7,7,p);
    fill(muted());c.drawCircle(62,59,11,p);
    for(int i=0;i<4;i++){stroke(muted(),1.5f);c.drawLine(78,17+i*11,85,17+i*11,p);}
    if(data){
     stroke(ink(),4);c.drawLine(62,54,62,54-range((sample-20)/65)*35,p);
     fill(ink());c.drawCircle(62,59,6.5f,p);
    }
  }
  c.restore();
 }
}
