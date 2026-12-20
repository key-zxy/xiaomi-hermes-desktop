package local.xiaohe.relay;
final class DevicePairingTest {
 private static int count;
 private static void check(boolean good){if(!good)throw new AssertionError(count);count++;}
 public static void main(String[] args){
  String key="xh1_000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f";
  DevicePairing derived=DevicePairing.resolve(key,"","");
  check(derived.voice.equals("a234e31717248da52f33874ed985e68aaf0a47d0dec3db22898747f14897e4a7"));
  check(derived.control.equals("3ff3f856f3972e40bb853ce7916cb13680b8b7c9974bf1d54299ad4e7527ecad"));
  check(!derived.voice.equals(derived.control));
  DevicePairing saved=DevicePairing.resolve("",derived.voice,derived.control);
  check(saved.voice.equals(derived.voice)&&saved.control.equals(derived.control));
  check(DevicePairing.resolve("",derived.voice,derived.voice).control.isEmpty());
  check(DevicePairing.resolve("dead","","")==null);
  check(DevicePairing.resolve(derived.voice,derived.voice,derived.control).control.isEmpty());
  System.out.println("PASS "+count+" Android/Python pairing compatibility and role isolation checks");
 }
}
