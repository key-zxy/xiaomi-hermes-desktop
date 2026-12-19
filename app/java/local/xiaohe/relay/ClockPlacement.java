package local.xiaohe.relay;

/** Positions the actual clock digits at screen centre, independent of a 12h suffix. */
final class ClockPlacement {
 private ClockPlacement(){}
 static int center(int outer,int inner){return Math.max(0,(outer-inner)/2);}
 static int maxDigitsWidth(int screen,int safeEdge,int suffixWidth,int suffixGap){
  int reserve=safeEdge+(suffixWidth>0?suffixWidth+suffixGap:0);
  return Math.max(1,screen-reserve*2);
 }
 static int suffixLeft(int digitsLeft,int digitsWidth,int gap){return digitsLeft+digitsWidth+gap;}
 static int suffixTop(int digitsTop,int digitsBaseline,int suffixBaseline){
  return Math.max(0,digitsTop+digitsBaseline-suffixBaseline);
 }
 static float fit(float nominal,float baseWidth,float baseHeight,int maxWidth,int maxHeight){
  if(!(baseWidth>0)||!(baseHeight>0))return nominal;
  return Math.max(1f,nominal*Math.min(1f,Math.min(maxWidth/baseWidth,maxHeight/baseHeight)));
 }
}
