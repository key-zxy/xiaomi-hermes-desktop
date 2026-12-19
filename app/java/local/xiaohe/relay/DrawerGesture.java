package local.xiaohe.relay;

/** Up anywhere on Xiaohe opens; down closes only if the initial touch is not in a scrolled list. */
final class DrawerGesture {
 static final int NONE=0,OPEN=1,CLOSE=2;
 private final float slop,distance;
 private float startX,startY;
 private int mode=NONE,axis;
 DrawerGesture(float slop,float distance){this.slop=slop;this.distance=distance;}
 void down(float x,float y,boolean face,boolean open,int height,boolean canDismissAtDown){
  startX=x;startY=y;axis=0;
  mode=!face||height<=0||y<0||y>=height?NONE:open?(canDismissAtDown?CLOSE:NONE):OPEN;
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
  int result=move(x,y)&&dy>=distance&&dy>1.35f*dx?mode:NONE;
  cancel();return result;
 }
 void cancel(){mode=NONE;axis=0;}
}
