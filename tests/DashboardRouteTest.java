package local.xiaohe.relay;
public final class DashboardRouteTest {
 static final int FACE=PageRoute.FACE,CLOCK=PageRoute.CLOCK,DEVICE=PageRoute.DEVICE,CONFIG=PageRoute.CONFIG;
 private static int n;
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);n++;}
 public static void main(String... args){
  PageRoute device=new PageRoute(DEVICE),clock=new PageRoute(CLOCK),face=new PageRoute(99);
  check(FACE==0&&CLOCK==1&&DEVICE==2&&CONFIG==3,"visible page order");
  check(device.current==DEVICE&&clock.current==CLOCK&&face.current==FACE,"startup presets and invalid preference");
  check(PageRoute.startupPage(0)==DEVICE&&PageRoute.startupPage(1)==CLOCK&&PageRoute.startupPage(2)==FACE,"legacy values still work");
  for(int page:new int[]{DEVICE,CLOCK,FACE})check(PageRoute.startupPage(PageRoute.startupPreference(page))==page,"startup selection round trip");
  check(device.wake(1)==FACE,"kws animates from device to face");
  check(device.current==FACE&&device.origin==DEVICE,"listening/thinking/speaking do not change origin");
  check(device.wake(1)==FACE&&device.origin==DEVICE,"resume does not recapture origin");
  check(device.end(0)==FACE,"old session cannot close a new session");
  check(device.end(1)==DEVICE,"device restored on termination");
  check(device.end(1)==DEVICE,"duplicate end harmless");
  check(clock.wake(1)==FACE&&clock.end(1)==CLOCK,"clock restored on disconnect or explicit end");
  check(clock.wake(2)==FACE&&clock.manual(DEVICE)==DEVICE,"manual override while listening");
  check(clock.wake(2)==DEVICE&&clock.end(2)==DEVICE,"re-attach and end do not override manual navigation");
  check(face.wake(1)==FACE&&face.end(1)==FACE,"don't auto-return if already in voice view");
  check(face.manual(CONFIG)==CONFIG&&face.wake(2)==FACE&&face.end(2)==CONFIG,"preserve live settings origin on wake");
  check(face.wake(1)==CONFIG,"stale wake cannot interrupt settings");
  face.manual(CLOCK);face.wake(3);
  PageRoute recreated=new PageRoute(DEVICE);recreated.restore(face.current,face.origin,face.sessionId());
  check(recreated.wake(3)==FACE&&recreated.end(3)==CLOCK,"recreated activity preserves wake return state");
  System.out.println("PASS "+n+" dashboard route assertions");
 }
}
