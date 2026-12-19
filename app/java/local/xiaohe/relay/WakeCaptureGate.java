package local.xiaohe.relay;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** Timing policy shared by wake/preview playback and the microphone owner, independent of Android. */
final class WakeCaptureGate {
 static final long TAIL_MS=95;
 static final long SAFE_WAIT_MS=375;
 private WakeCaptureGate(){}
 static boolean quiet(boolean completed,boolean started,long finishedAtMs,long nowMs){
  return completed&&(!started||nowMs-finishedAtMs>=TAIL_MS);
 }
 static boolean awaitQuiet(BooleanSupplier continueCapture, BooleanSupplier quiet, LongSupplier now,Runnable pause){
  long start=now.getAsLong();
  while(continueCapture.getAsBoolean()&&!quiet.getAsBoolean()&&now.getAsLong()-start<SAFE_WAIT_MS)pause.run();
  return continueCapture.getAsBoolean()&&quiet.getAsBoolean();
 }
}
