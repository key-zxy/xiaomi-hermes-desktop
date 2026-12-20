import java.util.Arrays;
import java.util.Random;

/** No Android dependency: native mono/stereo samples and stream timing stay exact. */
public final class PortablePcmTest {
 private static int checks;
 static void ok(boolean x,String msg){checks++;if(!x)throw new AssertionError(msg);}
 static short[] render(short[] input,int hz,int channels,boolean split){
  VoiceInputPcm fmt=new VoiceInputPcm(hz,channels);
  short[] block=new short[640], total=new short[(int)((long)input.length/channels*16000/hz)*2];
  Random rng=new Random(1401);
  int src=0,dst=0;
  while(src<input.length){
   int n=Math.min(input.length-src,split?1+rng.nextInt(57):fmt.maxInputShorts(block.length));
   int count=fmt.convert(Arrays.copyOfRange(input,src,src+n),n,block);
   System.arraycopy(block,0,total,dst,count);src+=n;dst+=count;
  }
  ok(dst==total.length,hz+"/"+channels+" no frame count drift");
  return total;
 }
 public static void main(String[] args){
  Random r=new Random(2026);
  for(int hz:new int[]{16000,44100,48000})for(int ch:new int[]{1,2}) {
   short[] src=new short[hz*ch*2]; for(int i=0;i<src.length;i++)src[i]=(short)r.nextInt();
   short[] out=render(src,hz,ch,true);
   ok(Arrays.equals(out,render(src,hz,ch,false)),hz+"/"+ch+" independent of arbitrary partial/chunked reads");
   if(hz==16000 && ch==2)ok(Arrays.equals(out,src),"HardwareProfile left and right are both bit-exact");
   if(ch==1){boolean eq=true;for(int j=0;j<out.length;j+=2)eq&=out[j]==out[j+1];ok(eq,"mono is mirrored for every frame");}
   for(int i=0;i<src.length;i++)src[i]=(short)(ch==1||i%2==0?-32768:32767);
   short[] dc=render(src,hz,ch,true);
   boolean exact=true;for(int i=0;i<dc.length;i++)exact&=dc[i]==(ch==1||i%2==0?-32768:32767);
   ok(exact,"channel identity and full-scale DC retained without overflow");
  }
  short[] ramp={3,6,9,12,15,18};
  ok(Arrays.equals(render(ramp,48000,1,true),new short[]{6,6,15,15}),"48k integrates each source interval, not every third sample");
  VoiceInputPcm f=new VoiceInputPcm(44100,2);short[] o=new short[8];
  f.convert(new short[]{32767,32767,32767},3,o);f.reset();
  int got=f.convert(new short[]{5,6,5,6,5,6},6,o);
  ok(got==2&&o[0]==5&&o[1]==6,"prewake partial frame and resampler phase never leak across discard");
  System.out.println("PASS "+checks+" portable PCM conversion checks");
 }
}
