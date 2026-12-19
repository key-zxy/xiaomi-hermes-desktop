package local.xiaohe.relay;

import java.util.Locale;

/** One local pairing secret, two role-scoped credentials. Only derived credentials enter the wire. */
final class PhonePairing {
 final String voice, control;
 private PhonePairing(String voice,String control){this.voice=voice;this.control=control;}
 static PhonePairing resolve(String supplied,String savedVoice,String savedControl){
  String text=supplied==null?"":supplied.trim().toLowerCase(Locale.ROOT);
  if(text.isEmpty()){
   if(savedVoice==null||!savedVoice.matches("[0-9a-f]{64}"))return null;
   return new PhonePairing(savedVoice,savedControl!=null&&savedControl.matches("[0-9a-f]{64}")&&!savedControl.equals(savedVoice)?savedControl:"");
  }
  if(text.matches("[0-9a-f]{64}"))return new PhonePairing(text,"");
  if(!text.matches("xh1_[0-9a-f]{64}"))return null;
  byte[] key=RemoteWire.key(text.substring(4));
  try{
   return new PhonePairing(RemoteWire.mac(key,"xiaohe-phone-v1/voice"),RemoteWire.mac(key,"xiaohe-phone-v1/control"));
  }catch(Exception fail){throw new IllegalStateException("Platform HMAC unavailable",fail);}
  finally {java.util.Arrays.fill(key,(byte)0);}
 }
}
