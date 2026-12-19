package local.xiaohe.relay;

/** Only a vertical swipe starting at the applicable grabber can commit. */
final class DrawerGesture {
 static final int NONE=0,OPEN=1,CLOSE=2;
 private final float slop,distance;
 private float startX,startY;
 private int mode=NONE,axis;
 DrawerGesture(float slop,float distance){this.slop=slop;this.distance=distance;}
 void down(float x,float y,boolean face,boolean open,int height,int bottomZone,int topZone){
  startX=x;startY=y;axis=0;
  mode=!face||height<=0?NONE:open?(y<=topZone?CLOSE:NONE):(y>=height-bottomZone?OPEN:NONE);
 }
 boolean move(float x,float y){
  if(mode==NONE)return false;
  float dx=Math.abs(x-startX),dy=y-startY,vertical=Math.abs(dy);
  if(axis==0&&Math.max(dx,vertical)>slop){
   if(vertical>dx*1.35f)axis=1;
   else if(dx>vertical*1.1f)axis=-1;
  }
  return axis==1&&(mode==OPEN?dy<0:dy>0);
 }
 int up(float x,float y){
  float dx=Math.abs(x-startX),dy=Math.abs(y-startY);
  int result=move(x,y)&&dy>=distance&&dy>1.15f*dx?mode:NONE;
  cancel();return result;
 }
 void cancel(){mode=NONE;axis=0;}
}
