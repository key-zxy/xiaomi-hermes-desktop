import local.xiaohe.relay.FaceScene;
import java.io.*;
/** Same synthetic dialogue, with room for a silent hold, early reply buffering and late follow-up. */
public final class RecordScene implements FaceScene.Paint {
 final DataOutputStream out=new DataOutputStream(new BufferedOutputStream(System.out));
 void op(int n,double...v){try{out.writeByte(n);for(double d:v)out.writeFloat((float)d);}catch(IOException e){throw new UncheckedIOException(e);}}
 public void stage(int rgb){op(1,rgb);}
 public void text(String s,double y,int col){op(3,y,col);try{byte[] b=s.getBytes("UTF-8");out.writeInt(b.length);out.write(b);}catch(IOException e){throw new UncheckedIOException(e);}}
 public void eye(double x,double y,double w,double h,double r,int col){op(6,x,y,w,h,r,col);}
 public void meter(double x,double y,double w,double h,int col){op(6,x,y,w,h,Math.min(w,h)*.5,col);}
 public static void main(String[] args)throws IOException{
  RecordScene r=new RecordScene();FaceScene face=new FaceScene();
  double[] ts={0,2.15,2.67,5.44,7.32,10.44,11.46,12.5};String[] ids={"standby","waking","listening","thinking","speaking","standby","listening","standby"};
  String[] line={"","","","今天要带伞吗？","带一把吧，下午可能有雨。","","",""};
  double[] notes={3.18,3.42,3.88,4.16,4.51,7.54,7.69,7.83,7.67,8.24,8.44,8.64,8.83,9.10,9.38,9.59,9.81};
  int j=0;for(int i=0;i<350;i++){
   double t=i/25.;while(j+1<ts.length&&ts[j+1]<=t)j++;
   double e=0;for(int k=0;k<notes.length;k++){double d=t-notes[k];if(d>=0&&d<.27)e=Math.max(e,Math.sin(Math.PI*d/.27)*(.51+.45*((k*7)%9)/8));}
   face.event(ids[j],line[j],t);face.amplitude(e,t);face.draw(r,t);r.op(7);
  }
  r.out.flush();
 }
}
