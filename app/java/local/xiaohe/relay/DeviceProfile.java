package local.xiaohe.relay;

import android.content.Context;
import android.content.SharedPreferences;

/** Runtime device profile selected by configuration, never inferred from manufacturer/model. */
public final class DeviceProfile {
 private static final String PREFS="xiaohe_device";
 private DeviceProfile(){}
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
 public static String id(Context c){return prefs(c).getString("profile_id","android");}
 public static boolean speakerMicrodevice(Context c){return prefs(c).getBoolean("hardware_capture",false);}
 public static boolean isSpeakerMode(Context c){return speakerMicrodevice(c);}
 public static boolean hardwareCaptureProfile(){return false;}
 public static boolean isProfile(Context c,String id){return id!=null&&id.equals(id(c));}
}
