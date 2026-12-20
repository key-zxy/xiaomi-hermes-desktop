package local.xiaohe.relay;

/** Bounded UI state names from the relay. Status does not grant or execute any tools. */
public final class VoicePhase {
 private VoicePhase(){}
 public static boolean processing(String s){
  return "transcribing".equals(s)||"thinking".equals(s)||"tool".equals(s);
 }
 static boolean recognized(String s){
  return processing(s)||"listening".equals(s)||"speaking".equals(s)||"standby".equals(s)||"timeout".equals(s)
      ||"other_device_responded".equals(s);
 }
 static boolean interruptible(String s){return processing(s)||"speaking".equals(s);}
}
