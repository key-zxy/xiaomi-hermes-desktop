package local.xiaohe.relay;

/** A display-only caption. Speech recognition still owns the final utterance. */
final class DialogueCaption {
 static final int USER=1, REPLY=-1;
 int side, visible;
 String text="";
 long entered, tick, hideAt=Long.MAX_VALUE;
 long audioFrames;
 private double credit;
 private int stablePrefix(String next){
  int i=0,limit=Math.min(visible,next.length());
  while(i<limit){
   int a=text.codePointAt(i), b=next.codePointAt(i);
   if(a!=b)break;
   i+=Character.charCount(a);
  }
  return i;
 }
 void update(int direction,String next,long now){
  if(next.isEmpty()){clear();return;}
  if(side!=direction){clear();side=direction;entered=tick=now;}
  if(text.equals(next))return;
  boolean first=text.isEmpty();
  visible=stablePrefix(next);
  text=next;
  // Incoming recognition is already spoken, so show its latest words quickly.
  if(first&&side==USER)visible=text.offsetByCodePoints(0,Math.min(2,text.codePointCount(0,text.length())));
  hideAt=Long.MAX_VALUE;
 }
 void progress(long frames){audioFrames=Math.max(audioFrames,frames);}
 void drained(long now){
  if(side==REPLY){visible=text.length();hideAt=now+2300;}
 }
 void clear(){side=visible=0;text="";audioFrames=0;credit=0;hideAt=Long.MAX_VALUE;}
 void advance(long now){
  if(now>=hideAt){clear();return;}
  if(side==0)return;
  long elapsed=Math.min(150,Math.max(0,now-tick));tick=now;
  if(visible>=text.length())return;
  if(side==USER){
   credit+=elapsed/19.;
  }else if(audioFrames>0){
   // Pace against PCM actually played, not network arrivals or the model's token speed.
   int shown=text.codePointCount(0,visible);
   credit=Math.min(Math.max(0,audioFrames/2800.-shown+1),elapsed/18.+1);
  }else return;
  int add=Math.min((int)credit,text.codePointCount(visible,text.length()));
  if(add>0){visible=text.offsetByCodePoints(visible,add);credit-=add;}
  if(visible==text.length())credit=0;
 }
 double entry(long now){
  double q=Math.max(0,Math.min(1,(now-entered)/230.));return 1-Math.pow(1-q,3);
 }
 String shown(){return text.substring(0,visible);}
}
