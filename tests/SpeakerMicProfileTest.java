package local.xiaohe.relay;
public final class SpeakerMicProfileTest {
 static int n; static void verify(boolean x){if(!x)throw new AssertionError(n);n++;}
 public static void main(String[] ignored){
  verify(SpeakerMicProfile.lx04("XiaoMi","LX04","mi_lx04"));
  verify(SpeakerMicProfile.lx04("Xiaomi","Other","mi_lx04"));
  verify(!SpeakerMicProfile.lx04("Xiaomi","23127PN0CC","houji"));
  verify(!SpeakerMicProfile.lx04(null,"LX04","mi_lx04"));
  verify(!SpeakerMicProfile.lx04("other","LX04",null));
  String base="x iao3 h e4 x iao3 h e4";
  verify(SpeakerMicProfile.matchesBoardRule(base+" #0.04 @xhxh",base+" @xhxh"));
  verify(!SpeakerMicProfile.matchesBoardRule(base+" #0.04 @xhxh",base+" @other"));
  verify(!SpeakerMicProfile.matchesBoardRule(base+" #0.04 @xhxh","z "+base+" @xhxh"));
  verify(!SpeakerMicProfile.matchesBoardRule(base+" @xhxh",base+" @xhxh"));
  verify(!SpeakerMicProfile.matchesBoardRule(null,base+" @xhxh"));
  for(int p:new int[]{PageRoute.FACE,PageRoute.CLOCK,PageRoute.DEVICE,PageRoute.CONFIG,PageRoute.NONE,20}){
   verify(SpeakerMicProfile.wakePage(false,p)==(p==PageRoute.FACE));
   verify(SpeakerMicProfile.wakePage(true,p)==(p==PageRoute.FACE||p==PageRoute.CLOCK||p==PageRoute.DEVICE));
  }
  System.out.println("PASS "+n+" generic wake hardware/page checks");
 }
}
