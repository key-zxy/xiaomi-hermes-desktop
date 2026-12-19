package local.xiaohe.relay;
public final class DashboardRouteTest {
 private static int n;
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);n++;}
 public static void main(String... args){
  PageRoute device=new PageRoute(PageRoute.DEVICE), clock=new PageRoute(PageRoute.CLOCK), face=new PageRoute(99);
  check(device.current==0&&clock.current==1&&face.current==2,"startup presets and invalid preference");
  check(device.wake(1)==2,"kws animates from device to face");
  // Presentation states are deliberately not represented in PageRoute.
  check(device.current==2&&device.origin==0,"listening/thinking/speaking do not change origin");
  check(device.wake(1)==2&&device.origin==0,"resume does not recapture origin");
  check(device.end(0)==2,"old session cannot close a new session");
  check(device.end(1)==0,"device restored on termination");
  check(device.end(1)==0,"duplicate end harmless");
  check(clock.wake(1)==2&&clock.end(1)==1,"clock restored on disconnect or explicit end");
  check(clock.wake(2)==2&&clock.manual(0)==0,"manual override while listening");
  check(clock.wake(2)==0&&clock.end(2)==0,"re-attach and end do not override manual navigation");
  check(face.wake(1)==2&&face.end(1)==2,"don't auto-return if already in voice view");
  check(face.manual(3)==3&&face.wake(2)==2&&face.end(2)==3,"preserve live settings origin on wake");
  check(face.wake(1)==3,"stale wake cannot interrupt settings");
  face.manual(1);face.wake(3);
  PageRoute recreated=new PageRoute(PageRoute.DEVICE);recreated.restore(face.current,face.origin,face.sessionId());
  check(recreated.wake(3)==2&&recreated.end(3)==1,"recreated activity preserves wake return state");
  System.out.println("PASS "+n+" dashboard route assertions");
 }
}
