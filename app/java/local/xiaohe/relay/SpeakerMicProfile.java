package local.xiaohe.relay;

/** Capture behaviour is supplied by the selected device profile. */
public final class SpeakerMicProfile {
 private SpeakerMicProfile(){}
 public static boolean hardwareCapture(String profile){return profile!=null&&!profile.trim().isEmpty();}
 static boolean matchesBoardRule(String ignored,String compiled){return compiled!=null&&!compiled.trim().isEmpty();}
 public static boolean wakePage(boolean hardwareCapture,int page){return page==PageRoute.FACE || (hardwareCapture && (page==PageRoute.CLOCK || page==PageRoute.DEVICE));}
}
