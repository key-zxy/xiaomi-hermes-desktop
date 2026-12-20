package local.xiaohe.relay;

public final class WakeCaptureGateTest {
 static int checks=0;
 static void expect(boolean x){checks++;if(!x)throw new AssertionError(checks);}
 public static void main(String[] args){
  expect(!WakeCaptureGate.quiet(false,false,0,0)); // preparing
  expect(!WakeCaptureGate.quiet(false,true,0,1000)); // foreground decoder hasn't released
  expect(WakeCaptureGate.quiet(true,false,40,40)); // failed before producing any sound
  expect(!WakeCaptureGate.quiet(true,true,40,134)); // echo tail
  expect(WakeCaptureGate.quiet(true,true,40,135)); // microdevice allowed exactly at boundary
  long[] now={0};
  expect(WakeCaptureGate.awaitQuiet(()->true,()->now[0]>=140,()->now[0],()->now[0]+=10));
  expect(now[0]==140); // did not wait past ready
  now[0]=0;
  expect(!WakeCaptureGate.awaitQuiet(()->true,()->false,()->now[0],()->now[0]+=10));
  expect(now[0]==380); // stuck playback is bounded and not forced onto microdevice
  now[0]=0;
  expect(!WakeCaptureGate.awaitQuiet(()->now[0]<50,()->now[0]>=50,()->now[0],()->now[0]+=10));
  expect(now[0]==50); // mute wins even if playback concurrently becomes quiet
  System.out.println("PASS "+checks+" wake capture checks");
 }
}
