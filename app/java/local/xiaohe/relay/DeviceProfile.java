package local.xiaohe.relay;

import android.content.Context;

/** The classic LX04 APK intentionally keeps its original firmware behavior. */
public final class DeviceProfile {
 private DeviceProfile(){}
 // Do not use the package check below for microphones: the universal APK can run on the same LX04.
 public static boolean lx04Hardware(){
  return SpeakerMicProfile.lx04(android.os.Build.MANUFACTURER,android.os.Build.MODEL,android.os.Build.DEVICE);
 }
 public static boolean speakerMicrophone(Context context){return isLx04(context)||lx04Hardware();}
 public static boolean isLx04(Context context){
  return "local.xiaohe.relay".equals(context.getPackageName());
 }
}
