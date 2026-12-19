package local.xiaohe.relay;

/** A display-only caption. Speech recognition still owns the final utterance. */
final class DialogueCaption {
 static final int USER=1, REPLY=-1;
 int side, visible;
 String text="";
 long entered, tick, hideAt=Long.MAX_VALUE;
 private static final long FRAMES_PER_UNIT=3450;
 private long played, received, total=-1, anchorFrames;
 private double credit, totalUnits, visibleUnits, anchorUnits;
 private static double weight(int cp){
  if(Character.isWhitespace(cp))return .20;
  switch(Character.getType(cp)){
   case Character.DASH_PUNCTUATION: case Character.START_PUNCTUATION:
   case Character.END_PUNCTUATION: case Character.OTHER_PUNCTUATION:
   case Character.INITIAL_QUOTE_PUNCTUATION: case Character.FINAL_QUOTE_PUNCTUATION:return .48;
   default:return cp<128&&Character.isLetter(cp)?.36:1.;
  }
 }
 private static double units(String value,int end){
  double w=0;for(int at=0;at<end;){int cp=value.codePointAt(at);w+=weight(cp);at+=Character.charCount(cp);}return w;
 }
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
  if(side==REPLY){totalUnits=units(text,text.length());visibleUnits=units(text,visible);}
  // Incoming recognition is already spoken, so show its latest words quickly.
  if(first&&side==USER)visible=text.offsetByCodePoints(0,Math.min(2,text.codePointCount(0,text.length())));
  hideAt=Long.MAX_VALUE;
 }
 void progress(long rendered,long queued,boolean sealed){
  if(side!=REPLY||rendered<0||queued<rendered)return;
  received=Math.max(received,queued);
  if(sealed&&total<0){
   // AUDIO_END tells us the exact utterance length, usually a fraction of a
   // second before the local sound drains. Re-time just the remaining text.
   total=received;anchorFrames=played;anchorUnits=visibleUnits;
  }
  played=Math.max(played,Math.min(rendered,total<0?received:total));
 }
 void drained(long now){
  if(side==REPLY){visible=text.length();hideAt=now+2300;}
 }
 void clear(){side=visible=0;text="";played=received=anchorFrames=0;total=-1;credit=visibleUnits=anchorUnits=totalUnits=0;hideAt=Long.MAX_VALUE;}
 void advance(long now){
  if(now>=hideAt){clear();return;}
  if(side==0)return;
  long elapsed=Math.min(150,Math.max(0,now-tick));tick=now;
  if(visible>=text.length())return;
  if(side==USER){
   credit+=elapsed/19.;
  }else{
   if(played==0)return;
   // No word marks are carried by the PCM stream. Follow the rendered sample
   // count, not the packet arrival or wall clock, and never show the whole
   // line ahead of an unfinished utterance whose total length is unknown.
   double target=total>=0
      ? anchorUnits+(totalUnits-anchorUnits)*(played-anchorFrames)/Math.max(1,total-anchorFrames)
      : Math.min(Math.max(0,totalUnits-weight(text.codePointBefore(text.length()))),played/(double)FRAMES_PER_UNIT);
   while(visible<text.length()){
    int cp=text.codePointAt(visible);double step=weight(cp);
    if(visibleUnits+step>target+1e-6)break;
    visible+=Character.charCount(cp);visibleUnits+=step;
   }
   return;
  }
  int add=Math.min((int)credit,text.codePointCount(visible,text.length()));
  if(add>0){visible=text.offsetByCodePoints(visible,add);credit-=add;}
  if(visible==text.length())credit=0;
 }
 double entry(long now){
  double q=Math.max(0,Math.min(1,(now-entered)/230.));return 1-Math.pow(1-q,3);
 }
 String shown(){return text.substring(0,visible);}
}
