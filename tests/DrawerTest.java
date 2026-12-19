package local.xiaohe.relay;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
public final class DrawerTest {
 static int n;
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);n++;}
 static void down(DrawerGesture d,float x,float y,boolean face,boolean open){d.down(x,y,face,open,480,80,46);}
 static DrawerCatalog.Item<String> app(String pkg,String name,String label){return new DrawerCatalog.Item<>(pkg,name,label,label);}
 public static void main(String... args){
  DrawerGesture d=new DrawerGesture(8,45);
  down(d,380,465,true,false);check(d.move(379,420)&&d.up(376,371)==DrawerGesture.OPEN,"up from bottom only");
  down(d,380,130,true,false);check(d.up(380,43)==DrawerGesture.NONE,"mid-screen never opens");
  down(d,380,465,false,false);check(d.up(380,373)==DrawerGesture.NONE,"other panels never open drawer");
  down(d,380,465,true,false);check(!d.move(300,463)&&d.up(247,382)==DrawerGesture.NONE,"horizontal paging wins from bottom");
  down(d,380,464,true,false);check(d.up(375,442)==DrawerGesture.NONE,"short swipe does not open");
  down(d,380,464,true,false);check(d.up(310,400)==DrawerGesture.NONE,"diagonal does not open");
  down(d,390,18,true,true);check(d.move(390,37)&&d.up(390,92)==DrawerGesture.CLOSE,"down from grabber dismisses");
  down(d,390,210,true,true);check(!d.move(390,280)&&d.up(390,310)==DrawerGesture.NONE,"list scroll doesn't dismiss");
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
