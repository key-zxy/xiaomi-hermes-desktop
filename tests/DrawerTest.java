package local.xiaohe.relay;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
public final class DrawerTest {
 static int n;
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);n++;}
 static void down(DrawerGesture d,float x,float y,boolean face,boolean open){down(d,x,y,face,open,true);}
 static void down(DrawerGesture d,float x,float y,boolean face,boolean open,boolean mayClose){d.down(x,y,face,open,480,mayClose);}
 static DrawerCatalog.Item<String> app(String pkg,String name,String label){return new DrawerCatalog.Item<>(pkg,name,label,label);}
 public static void main(String... args){
  DrawerGesture d=new DrawerGesture(8,45);
  down(d,380,465,true,false);check(d.move(379,420)&&d.up(376,371)==DrawerGesture.OPEN,"up from bottom still works");
  down(d,380,130,true,false);check(d.up(380,43)==DrawerGesture.OPEN,"up from upper screen opens");
  down(d,400,236,true,false);check(d.move(404,208)&&d.up(405,154)==DrawerGesture.OPEN,"up from around the eyes opens");
  down(d,132,286,true,false);check(d.up(128,192)==DrawerGesture.OPEN,"up from left center opens");
  down(d,615,303,true,false);check(d.up(621,219)==DrawerGesture.OPEN,"up from right center opens");
  down(d,400,235,true,false);check(!d.move(275,236)&&d.up(245,237)==DrawerGesture.NONE,"horizontal center does not open");
  down(d,400,235,true,false);check(d.up(400,315)==DrawerGesture.NONE,"down on face does not open");
  down(d,400,235,true,false);d.move(400,207);check(d.up(315,130)==DrawerGesture.NONE,"gesture ending diagonal does not open");
  down(d,400,235,true,false);d.cancel();check(d.up(405,152)==DrawerGesture.NONE,"long press consumes pending drawer swipe");
  down(d,380,465,false,false);check(d.up(380,373)==DrawerGesture.NONE,"other panels never open drawer");
  down(d,380,465,true,false);check(!d.move(300,463)&&d.up(247,382)==DrawerGesture.NONE,"horizontal paging wins from bottom");
  down(d,380,464,true,false);check(d.up(375,442)==DrawerGesture.NONE,"short swipe does not open");
  down(d,380,464,true,false);check(d.up(310,400)==DrawerGesture.NONE,"diagonal does not open");
  down(d,390,18,true,true);check(d.move(390,37)&&d.up(390,92)==DrawerGesture.CLOSE,"down from grabber dismisses");
  down(d,390,210,true,true);check(d.move(390,280)&&d.up(390,310)==DrawerGesture.CLOSE,"swipe down from list top can start anywhere");
  down(d,390,330,true,true);check(d.up(389,422)==DrawerGesture.CLOSE,"bottom of visible list at scroll top dismisses");
  down(d,390,210,true,true,false);check(!d.move(390,280)&&d.up(390,310)==DrawerGesture.NONE,"scrolled list gets whole downward drag even after reaching top");
  down(d,390,210,true,true);check(!d.move(390,155)&&d.up(390,117)==DrawerGesture.NONE,"upward from list top still scrolls");
  down(d,390,210,true,true,false);check(!d.move(390,155)&&d.up(390,117)==DrawerGesture.NONE,"upward in already scrolled list still scrolls");
  down(d,390,210,true,true);check(d.up(390,210)==DrawerGesture.NONE,"catalog tap cannot dismiss");
  down(d,390,210,true,true);check(d.up(303,295)==DrawerGesture.NONE,"diagonal down does not dismiss");
  down(d,390,18,true,true);check(d.up(390,10)==DrawerGesture.NONE,"wrong direction ignored");
  down(d,380,465,true,false);d.cancel();check(d.up(380,373)==DrawerGesture.NONE,"multitouch cancels pending drag");
  down(d,380,465,true,false);check(d.up(380,465)==DrawerGesture.NONE,"tap stays available for UI");
  List<DrawerCatalog.Item<String>> l=DrawerCatalog.order(Arrays.asList(app("z","C","Z"),app("a","B","Alpha"),app("a","A","Alpha"),app("self","A","A"),app("b","B","Beta"),app("c","C","\n"),app("","X","Skip")),"self",Locale.US);
  check(l.size()==4,"exclude self, incomplete and duplicate packages");
  check(l.get(0).pkg.equals("a")&&l.get(0).clazz.equals("A"),"stable alias and order");
  check(l.get(1).pkg.equals("b")&&l.get(2).label.equals("c")&&l.get(3).pkg.equals("z"),"labels and missing-label fallback");
  check(app("a","A","Foo\nBar").label.equals("Foo Bar"),"single-line label safety");
  System.out.println("PASS "+n+" app drawer assertions");
 }
}
