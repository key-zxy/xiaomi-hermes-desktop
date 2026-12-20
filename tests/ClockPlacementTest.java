package local.xiaohe.relay;
public final class ClockPlacementTest {
 static int n;
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);n++;}
 public static void main(String... unused){
  int dx=ClockPlacement.center(800,435),dy=ClockPlacement.center(480,168);
  check(dx==182&&dy==156,"digits centered horizontally and vertically on HardwareProfile");
  check(ClockPlacement.suffixLeft(dx,435,15)==632,"suffix does not shift digits");
  check(ClockPlacement.suffixTop(dy,140,20)==276,"smaller suffix uses digits baseline");
  check(ClockPlacement.maxDigitsWidth(800,36,40,15)==618,"reserve suffix and both side margins");
  check(ClockPlacement.maxDigitsWidth(800,36,0,15)==728,"24h mode omits suffix space");
  check(ClockPlacement.fit(171,470,170,618,211)==171,"large clock retained on HardwareProfile");
  check(ClockPlacement.fit(171,470,170,235,211)==85.5f,"narrow panel shrinks numeral measure");
  check(ClockPlacement.fit(171,470,170,618,85)==85.5f,"short panel scales down");
  check(ClockPlacement.maxDigitsWidth(40,36,40,15)==1,"very narrow safe bound");
  System.out.println("PASS "+n+" clock layout assertions");
 }
}
