import java.io.*;
/** The shared socket framing used by AudioEndpoint, and the JVM loopback tests. */
public final class Wire {
 public static final int MAX=262144;
 /** The deployed relay accepts at most 80 ms of 16-kHz stereo PCM16 in each INPUT. */
 static final int INPUT_MAX=5120, STEREO_FRAME_BYTES=4;
 public static void sendInput(DataOutputStream out,byte[] pcm)throws IOException {
  if(pcm==null||pcm.length>MAX||pcm.length%STEREO_FRAME_BYTES!=0)throw new IOException("Misaligned stereo PCM");
  // Keep the burst ordered across concurrent PLAYED notifications. No extra byte copies.
  synchronized(out){
   for(int at=0;at<pcm.length;){
    int n=Math.min(INPUT_MAX,pcm.length-at);
    writeFrame(out,1,pcm,at,n);
    at+=n;
   }
   if(pcm.length!=0)out.flush();
  }
 }
 private static void writeFrame(DataOutputStream out,int kind,byte[] bytes,int at,int n)throws IOException{
  out.writeByte(kind);out.writeInt(n);out.write(bytes,at,n);
 }
 public static void send(DataOutputStream out,int kind,byte[] bytes)throws IOException{
  if(kind==1){sendInput(out,bytes);return;}
  if(kind<0||kind>9||bytes==null||bytes.length>MAX)throw new IOException("Invalid outgoing frame");
  synchronized(out){writeFrame(out,kind,bytes,0,bytes.length);out.flush();}
 }
 public static byte[] body(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>MAX)throw new IOException("Invalid frame length");byte[] b=new byte[n];in.readFully(b);return b;}
}
