package local.xiaohe.relay;

/** A gesture commits only on release, and a vertical scroll keeps ownership of its stream. */
final class SwipeRoute {
 static final int NONE=0, TO_SETTINGS=-1, TO_FACE=1;
 private final float slop, distance;
 private float x,y;
 private int axis; // 0 undecided, 1 horizontal, -1 vertical
 private boolean active;
 SwipeRoute(float slop,float distance){this.slop=slop;this.distance=distance;}
 void down(float x,float y,boolean eligible){this.x=x;this.y=y;axis=0;active=eligible;}
 boolean move(float x,float y,boolean settings){
  if(!active)return false;
  float dx=x-this.x,dy=y-this.y;
  if(axis==0&&(Math.abs(dx)>slop||Math.abs(dy)>slop)){
   if(Math.abs(dx)>Math.abs(dy)*1.35f)axis=1;
   else if(Math.abs(dy)>=Math.abs(dx)*.94f)axis=-1;
  }
  return axis==1&&(settings?dx>0:dx<0);
 }
 int up(float x,float y,boolean settings){
  float dx=x-this.x;
  int target=move(x,y,settings)&&Math.abs(dx)>=distance&&(Math.abs(dx)>1.15f*Math.abs(y-this.y))?(settings?TO_FACE:TO_SETTINGS):NONE;
  cancel();return target;
 }
 void cancel(){active=false;axis=0;}
}
