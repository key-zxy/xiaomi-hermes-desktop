package local.xiaohe.relay;

/** The capture profile is a property of the hardware, not of the installed package. */
public final class SpeakerMicProfile {
 private SpeakerMicProfile(){}
 public static boolean lx04(String manufacturer,String model,String device){
  return "xiaomi".equalsIgnoreCase(manufacturer)
      && ("LX04".equalsIgnoreCase(model) || "mi_lx04".equalsIgnoreCase(device));
 }
 static boolean matchesBoardRule(String stock,String compiled){
  // A custom pronunciation with the same printed label must not be silently substituted.
  int threshold=stock==null?-1:stock.lastIndexOf(" #0.04 @");
  return threshold>0 && (stock.substring(0,threshold)+stock.substring(threshold+6)).equals(compiled);
 }
 public static boolean wakePage(boolean lx04,int page){
  return page==PageRoute.FACE || (lx04 && (page==PageRoute.CLOCK || page==PageRoute.DEVICE));
 }
}
