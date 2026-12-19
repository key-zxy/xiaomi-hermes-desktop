import java.io.*;
/** The shared socket framing used by AudioEndpoint, and the JVM loopback tests. */
public final class Wire {
 public static final int MAX=262144;
 public static void send(DataOutputStream out,int kind,byte[] bytes)throws IOException{
  if(kind<0||kind>9||bytes==null||bytes.length>MAX)throw new IOException("Invalid outgoing frame");synchronized(out){out.writeByte(kind);out.writeInt(bytes.length);out.write(bytes);out.flush();}
 }
 public static byte[] body(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>MAX)throw new IOException("Invalid frame length");byte[] b=new byte[n];in.readFully(b);return b;}
}
