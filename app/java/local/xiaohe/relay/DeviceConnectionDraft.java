package local.xiaohe.relay;

import java.util.Locale;

/** Never replaces the active config with a partially edited address, port or token. */
final class DeviceConnectionDraft {
 final String host,token;
 final int port;
 private DeviceConnectionDraft(String h,int p,String t){host=h;port=p;token=t;}
 static DeviceConnectionDraft checked(String host,String port,String token,String savedToken){
  host=host.trim();port=port.trim();token=token.trim();if(token.isEmpty())token=savedToken;
  if(!token.matches("[0-9a-fA-F]{64}")||!port.matches("[0-9]{1,5}")||!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return null;
  int p=Integer.parseInt(port);if(p<1||p>65535)return null;
  String[] split=host.split("\\.");int[] octet=new int[4];
  for(int i=0;i<4;i++){octet[i]=Integer.parseInt(split[i]);if(octet[i]>255)return null;}
  if(!(octet[0]==10||octet[0]==172&&octet[1]>=16&&octet[1]<=31||octet[0]==192&&octet[1]==168))return null;
  String normalized=octet[0]+"."+octet[1]+"."+octet[2]+"."+octet[3];
  return new DeviceConnectionDraft(normalized,p,token.toLowerCase(Locale.ROOT));
 }
}
