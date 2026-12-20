package local.xiaohe.relay;
/** Deterministic layout contract; no claim to be a physical screen or an acoustic test. */
public final class DeviceViewportTest {
 private static int count;
 private static void ok(boolean condition,String message){if(!condition)throw new AssertionError(message);count++;}
 private static void tall(int width,int height,float density,float fontScale){
  DeviceViewport f=new DeviceViewport(width,height,density,18*density*fontScale);
  ok(f.portrait,"dedicated tall face stage");
  // FaceScene extremes: 96 design units offset, 39 half-width and up to 30 in a glance.
  ok((96+39+30)*f.faceScale<width/2f,"both eyes within horizontal safe area");
  ok(61*f.faceScale<f.eyeY&&f.eyeY+61*f.faceScale<height*.54f,"eye group and subtitles separated");
  ok(f.captionWidth>0&&f.captionWidth<width,"caption has horizontal gutters");
  ok(f.captionTextPx>=15*density,"device subtitle remains readable");
  ok(f.captionEnd>height*.53f+f.captionTextPx,"at least one caption line visible");
  ok(f.captionEnd+20*f.markScale<f.markY,"signal sits below subtitle and never overlays text");
  ok(f.markY+24*f.markScale<height,"signal always above the actions");
 }
 public static void main(String... args){
  tall(1200,2200,3f,1f);                       // Xiaomi 14-like available portrait pane
  tall(1080,1800,2.75f,1.35f);                 // large text
  tall(320,510,1f,1f);                         // compact device
  tall(900,1200,1.5f,1f);                      // tablet/windowed
  tall(420,520,1.25f,1f);                      // short portrait pane
  ok(!new DeviceViewport(800,480,1f,18).portrait,"HardwareProfile keeps 800×480 original stage");
  ok(!new DeviceViewport(2140,820,3,54).portrait,"landscape device follows original wide stage");
  ok(!new DeviceViewport(400,400,1,18).portrait,"square scene safely fits existing stage");
  DeviceViewport hi=new DeviceViewport(1200,2200,3,54);
  ok(270*hi.faceScale/1200f>.54f,"resting eyes fill over half the device width, not a letterbox");
  System.out.println("PASS "+count+" device/portrait viewport assertions");
 }
}
