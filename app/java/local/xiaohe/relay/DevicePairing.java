package local.xiaohe.relay;

import java.util.Locale;

/** One local pairing secret, two role-scoped credentials. Only derived credentials enter the wire. */
final class DevicePairing {
 final String voice, control;
 private DevicePairing(String voice,String control){this.voice=voice;this.control=control;}
 static DevicePairing resolve(String supplied,String savedVoice,String savedControl){
  String text=supplied==null?"":supplied.trim().toLowerCase(Locale.ROOT);
  if(text.isEmpty()){
   if(savedVoice==null||!savedVoice.matches("[0-9a-f]{64}"))return null;
   return new DevicePairing(savedVoice,savedControl!=null&&savedControl.matches("[0-9a-f]{64}")&&!savedControl.equals(savedVoice)?savedControl:"");
  }
  if(text.matches("[0-9a-f]{64}"))return new DevicePairing(text,"");
  if(!text.matches("xh1_[0-9a-f]{64}"))return null;
  byte[] key=RemoteWire.key(text.substring(4));
  try{
   return new DevicePairing(RemoteWire.mac(key,"xiaohe-device-v2/voice"),RemoteWire.mac(key,"xiaohe-device-v2/control"));
  }catch(Exception fail){throw new IllegalStateException("Platform HMAC unavailable",fail);}
  finally {java.util.Arrays.fill(key,(byte)0);}
 }
}
