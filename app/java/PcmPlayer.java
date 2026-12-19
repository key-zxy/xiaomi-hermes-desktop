import android.content.Context;
/** Normal Android service context only; no hidden APIs or privileged shell. */
public final class PcmPlayer {
  static volatile Context appContext;
  public static void initialize(Context c){ appContext=c.getApplicationContext(); }
  public static void context(){ if(appContext==null)throw new IllegalStateException("Application context not initialized"); }
}
