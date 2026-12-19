package local.xiaohe.relay;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Private, separate pairing key; role separation, sequence, and session nonces bind every MAC. */
final class RemoteWire {
 static final int KIND=10, LIMIT=8192;
 static String hex(byte[] bytes){StringBuilder b=new StringBuilder(bytes.length*2);for(byte n:bytes)b.append(Character.forDigit((n>>>4)&15,16)).append(Character.forDigit(n&15,16));return b.toString();}
 static byte[] key(String hex){if(!hex.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("pairing_key");byte[] b=new byte[32];for(int i=0;i<32;i++)b[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);return b;}
 static String nonce(){byte[] b=new byte[16];new SecureRandom().nextBytes(b);return hex(b);}
 static String mac(byte[] key,String data)throws Exception{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key,"HmacSHA256"));return hex(m.doFinal(data.getBytes(StandardCharsets.UTF_8)));}
 static boolean valid(byte[] key,String data,String proof)throws Exception{return proof.matches("[0-9a-f]{64}")&&MessageDigest.isEqual(mac(key,data).getBytes(StandardCharsets.US_ASCII),proof.getBytes(StandardCharsets.US_ASCII));}
 static byte[] read(DataInputStream in)throws IOException {if(in.readUnsignedByte()!=KIND)throw new IOException("frame_kind");int n=in.readInt();if(n<=0||n>LIMIT)throw new IOException("frame_size");byte[] b=new byte[n];in.readFully(b);return b;}
 static void write(DataOutputStream out,byte[] data)throws IOException{if(data.length<=0||data.length>LIMIT)throw new IOException("frame_size");out.writeByte(KIND);out.writeInt(data.length);out.write(data);out.flush();}
}
