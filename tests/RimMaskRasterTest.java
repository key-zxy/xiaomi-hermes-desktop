package local.xiaohe.relay;

/** Run on the JVM; exercises the same virtual mask geometry used by the Android shader. */
public class RimMaskRasterTest {
 static int checks;
 static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 public static void main(String[] args){
  int[][] sizes={{800,480},{300,180},{1200,2670},{2670,1200},{1440,3200},{3200,1440},{3840,2160},{2208,1840},{1,4096}};
  for(int[] v:sizes){
   int w=v[0],h=v[1];RimMaskRaster r=RimMaskRaster.fit(w,h);
   ok(r.maskW>0&&r.maskH>0&&r.maskW<=w&&r.maskH<=h,"never upscale the mask or emit zero");
   ok((long)r.maskW*r.maskH<=RimMaskRaster.MAX_TEXELS,"bounded area");
   ok(Math.max(r.maskW,r.maskH)<=RimMaskRaster.MAX_EDGE,"bounded longest dimension");
   if(w==800||w==300){
    ok(!r.scaled()&&r.maskW==w&&r.maskH==h,"legacy exact size");
    for(boolean soft:new boolean[]{false,true}){
     int depth=ConversationRim.drawDepth(w,h,soft);
     ok(RimMaskRaster.span(depth,w,r.maskW)==depth&&RimMaskRaster.span(depth,h,r.maskH)==depth,"legacy exact corner bounds");
    }
   }else{
    ok(r.scaled(),"large views use a scaled mask");
    if(Math.min(w,h)>1){
     ok(Math.abs(r.maskW/(double)r.maskH-w/(double)h)<.012,"preserve rim aspect ratio");
     for(boolean soft:new boolean[]{false,true}){
      byte[] mask=new byte[r.maskW*r.maskH];
      ConversationRim.fillMask(mask,r.maskW,r.maskW,r.maskH,soft);
      int cx=r.maskW/2,d=ConversationRim.drawDepth(r.maskW,r.maskH,soft),max=0;
      for(int y=0;y<d;y++)max=Math.max(max,mask[y*r.maskW+cx]&255);
      ok(max>(soft?100:140),"edge remains luminous after downsampling");
      ok(mask[0]==0&&mask[(r.maskH/2)*r.maskW+cx]==0,"no fill over content or outside rounded corner");
      int dy=RimMaskRaster.span(d+1,h,r.maskH);
      ok(dy>=d*h/(double)r.maskH&&dy<h/2,"diagonal blur is not clipped or redrawn as full screen");
     }
    }
   }
  }
  RimMaskRaster device=RimMaskRaster.fit(1200,2670);
  System.out.println(checks+" rim raster checks; 1200x2670: "+device.maskW+"x"+device.maskH+" texels per plane");
 }
}
