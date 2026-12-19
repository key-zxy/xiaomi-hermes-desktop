package local.xiaohe.relay;
public final class SwipeRouteTest {
 static int count;
 static void eq(boolean b,String why){if(!b)throw new AssertionError(why);count++;}
 public static void main(String... args){
  SwipeRoute s=new SwipeRoute(9,56);
  s.down(190,20,true);eq(s.move(176,21,true,true),"face left intercept");eq(s.up(117,30,true,true)==SwipeRoute.LEFT,"face left opens config");
  s.down(20,20,true);eq(s.move(55,21,true,false),"config right intercept");eq(s.up(85,25,true,false)==SwipeRoute.RIGHT,"config right returns home");
  s.down(130,10,true);eq(!s.move(175,10,false,true),"device right unclaimed");eq(s.up(210,10,false,true)==0,"device right does not route");
  s.down(210,10,true);eq(s.up(120,11,true,false)==0,"settings left does not route");
  s.down(210,10,true);eq(s.up(145,11,true,true)==SwipeRoute.LEFT,"middle page may go left");
  s.down(150,10,true);eq(s.up(220,11,true,true)==SwipeRoute.RIGHT,"middle page may go right");
  s.down(210,10,true);eq(s.up(160,13,false,true)==0,"short swipe won't route");
  s.down(210,10,true);eq(!s.move(205,40,true,false),"vertical scroll unclaimed");eq(s.up(310,42,true,false)==0,"keep vertical scroll ownership");
  s.down(20,10,false);eq(!s.move(90,10,true,false)&&s.up(130,10,true,false)==0,"edit field is excluded");
  s.down(220,0,true);s.move(145,3,false,true);s.cancel();eq(s.up(140,3,false,true)==0,"cancel/multitouch cannot navigate");
  s.down(210,10,true);eq(s.up(208,12,false,true)==0,"tap won't navigate");
  s.down(210,10,true);eq(s.up(142,77,false,true)==0,"diagonal does not jump pages");
  s.down(210,10,true);s.move(110,10,false,true);eq(s.up(192,10,false,true)==0,"cancel by returning near start before release");
  System.out.println("PASS "+count+" gesture assertions");
 }
}
