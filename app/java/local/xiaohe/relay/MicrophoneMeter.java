package local.xiaohe.relay;

/** Local display only; never changes the samples, recognizer, or speech endpoint. */
public final class MicrophoneMeter {
 private double floor=8;
 public float level(short[] stereo,int count){
  if(count<4)return 0;
  double sum=0,squares=0;int n=count/2;
  for(int i=0;i<n;i++){
   double value=stereo[i*2]; // same left channel the recognizer uses
   sum+=value;squares+=value*value;
  }
  double mean=sum/n,rms=Math.sqrt(Math.max(0,squares/n-mean*mean));
  // Slowly adapt to quiet room noise without mistaking the beginning of a syllable for a new floor.
  if(rms<=floor*1.55+4)
   floor+=.035*(Math.max(5,Math.min(22,rms))-floor);
  return (float)Math.max(0,Math.min(1,(rms-Math.max(11,1.35*floor+1))/124.0));
 }
}
