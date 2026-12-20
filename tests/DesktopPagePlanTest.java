package local.xiaohe.relay;

import java.util.Arrays;
import java.util.Collections;
final class DesktopPagePlanTest {
 static int total;
 static void check(boolean ok){if(!ok)throw new AssertionError("assertion "+total);total++;}
 static void order(DesktopPagePlan p,int... expected){check(Arrays.equals(p.order(),expected));}
 public static void main(String[] args){
  DesktopPagePlan p=DesktopPagePlan.defaults(2,PageRoute.CLOCK);
  order(p,0,1,2,3);check(p.get(1).city==2&&p.start==1);
  DesktopPagePlan.Page custom=p.add(DesktopPagePlan.ALL,6);check(custom!=null&&custom.parts==3);
  order(p,0,1,2,10,3);check(p.get(2).parts==DesktopPagePlan.DEVICE);
  p.move(10,-1);order(p,0,1,10,2,3);
  p.move(10,-1);order(p,0,10,1,2,3);
  PageRoute route=new PageRoute(0);route.replace(p.order());
  check(route.neighbor(-1)==PageRoute.NONE&&route.neighbor(1)==10);
  check(route.manual(10)==10&&route.neighbor(1)==1);
  check(route.wake(8)==0&&route.end(8)==10);
  route.wake(9);custom.on=false;p.start=10;p.normalizeStart();route.replace(p.order());
  check(p.start==0&&route.end(9)==0);
  order(p,0,1,2,3);
  p.remove(10);check(p.get(10)==null);
  p.remove(1);check(p.get(1)!=null);
  p.get(1).on=false;p.get(2).on=false;order(p,0,3);
  route.replace(p.order());check(route.neighbor(1)==3&&route.manual(399)==0);
  route.manual(3);check(route.neighbor(1)==PageRoute.NONE);
  DesktopPagePlan q=DesktopPagePlan.restore(Collections.singletonList(new DesktopPagePlan.Page(10," Test ",3,0,99,false)),10,11);
  check(q.start==0&&q.get(10).refresh==4&&"Test".equals(q.get(10).title));
  check(q.add(1,0).id==11);
  for(int i=0;i<12;i++)q.add(1,0);check(q.pages.size()==DesktopPagePlan.LIMIT);
  check(DesktopPagePlan.name("    ","Fallback").equals("Fallback"));
  String key="a".repeat(64);
  DeviceConnectionDraft d=DeviceConnectionDraft.checked("10.0.2.1","18879","",key);
  check(d!=null&&d.token.equals(key)&&d.port==18879);
  check(DeviceConnectionDraft.checked("10.0.2.","18879","",key)==null);
  check(DeviceConnectionDraft.checked("8.8.8.8","18879","",key)==null);
  check(DeviceConnectionDraft.checked("10.0.2.1","65536","",key)==null);
  check(DeviceConnectionDraft.checked("10.0.2.1","18879","partial",key)==null);
  check(DeviceConnectionDraft.checked("10.0.2.1","18879","","")==null);
  System.out.println("PASS "+total+" page composition, swipe/wake and connection guard checks");
 }
}
