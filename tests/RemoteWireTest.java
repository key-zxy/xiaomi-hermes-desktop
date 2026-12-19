package local.xiaohe.relay;

import java.io.*;
import java.util.Arrays;

/** JVM check of the exact framing and HMAC bytes used by the Python peer. */
public final class RemoteWireTest {
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] ignored)throws Exception{
  byte[] key=RemoteWire.key("aa".repeat(32));
  String m="server:0123456789abcdef0123456789abcdef:abcdef0123456789abcdef0123456789";
  String mac="cba01c53bb64bc6518cac8a19f8d2f1f7c57483e4bfc8cf78266e85c1a447be6";
  check(RemoteWire.mac(key,m).equals(mac));
  check(RemoteWire.valid(key,m,mac));
  check(!RemoteWire.valid(key,m.replace("server:", "device:"),mac));
  check(!RemoteWire.valid(key,m,mac.substring(0,62)+"zz"));
  check(!RemoteWire.nonce().equals(RemoteWire.nonce()));
  ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] payload={10,20,30};
  RemoteWire.write(new DataOutputStream(b),payload);
  check(Arrays.equals(b.toByteArray(),new byte[]{10,0,0,0,3,10,20,30}));
  check(Arrays.equals(RemoteWire.read(new DataInputStream(new ByteArrayInputStream(b.toByteArray()))),payload));
  try{RemoteWire.read(new DataInputStream(new ByteArrayInputStream(new byte[]{9,0,0,0,1,0})));throw new AssertionError();}catch(IOException expected){}
  try{RemoteWire.write(new DataOutputStream(b),new byte[RemoteWire.LIMIT+1]);throw new AssertionError();}catch(IOException expected){}
  System.out.println("RemoteWire JVM: 9 checks passed");
 }
}
