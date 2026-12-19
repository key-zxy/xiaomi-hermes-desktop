import java.util.Arrays;
public final class LocalBargeTest {
 static int checks=0;
 static void ok(boolean b,String what){if(!b)throw new AssertionError(what);checks++;}
 static short[] frame(int amp,int marker){
  short[] p=new short[640];
  for(int i=0;i<p.length;i+=2){p[i]=(short)(amp*Math.sin(i*.08));p[i+1]=(short)marker;}
  return p;
 }
 static int feed(LocalBarge g,int ms,int amp,long muted,int marker){return g.feed(ms,frame(amp,marker),640,muted);}
 static void armed(LocalBarge g){
  ok(feed(g,0,350,-1,123)==0,"echo alone does not instantly duck");
  ok(feed(g,20,350,-1,123)==0,"sustain rate");
  ok(feed(g,40,350,-1,123)==LocalBarge.DUCK,"ducks to verify independent speech");
 }
 public static void main(String[] args){
  LocalBarge g=new LocalBarge();armed(g);
  for(int t=60;t<240;t+=20)ok(feed(g,t,350,-1,123)!=LocalBarge.CONFIRM,"no actual mute acknowledgement, never send");
  ok(!g.probing()&&g.confirmed().length==0,"expired failed mute leaves no buffer");
  g=new LocalBarge();armed(g);
  int last=0;for(int t=60;t<=340;t+=20){
   int amp=t<200?500:(int)(120*Math.exp(-(t-200)/35.0));
   last=feed(g,t,amp,60,123);
   ok(last!=LocalBarge.CONFIRM,"never interpret a decaying echo tail as speech");
  }
  ok(last==LocalBarge.RESTORE&&g.confirmed().length==0,"false barge restores immediately and discards");
  g=new LocalBarge();armed(g);last=0;int trueAt=0;
  for(int t=60;t<=330;t+=20){
   last=feed(g,t,t<200?500:180,60,t<200?123:321);
   if(last==LocalBarge.CONFIRM){trueAt=t;break;}
  }
  ok(trueAt>=60+LocalBarge.TAIL_MS+40&&trueAt<=250,"stable continuing speech confirmed");
  byte[] clean=g.confirmed();
  ok(clean.length==3840,"all three clean 20ms frames retained");
  for(int i=2;i<clean.length;i+=4)ok((clean[i]&255)==(321&255)&&(clean[i+1]&255)==(321>>>8),"no echo frames are included");
  System.out.println("PASS "+checks+" local guarded-barge assertions");
 }
}
