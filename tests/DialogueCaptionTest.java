package local.xiaohe.relay;
final class DialogueCaptionTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 public static void main(String[] a){
  DialogueCaption c=new DialogueCaption();
  c.update(DialogueCaption.USER,"今天天气很好",10);
  check(c.side==1 && c.shown().equals("今天"),"right entry and natural character order");
  c.advance(130);
  check(c.shown().equals("今天天气很好"),"incremental preview");
  c.update(DialogueCaption.USER,"今天温度很高",135);
  check(c.shown().equals("今天"),"replace incorrect suffix");
  c.advance(260);
  check(c.shown().equals("今天温度很高"),"final settles");
  c.update(DialogueCaption.REPLY,"是的，今天很暖☀️",280);
  c.advance(330);
  check(c.side==-1 && c.shown().isEmpty(),"left entry waits for audio");
  c.progress(0,30000,false);
  c.advance(380);
  check(c.shown().isEmpty(),"buffered audio cannot advance caption");
  c.progress(9500,30000,false);
  c.advance(430);
  check(c.shown().startsWith("是的")&&!c.shown().equals(c.text),"audio-clock flow");
  String paused=c.shown();c.advance(560);
  check(paused.equals(c.shown()),"no fabricated progress during starvation");
  c.progress(9500,40000,false);
  c.advance(580);
  check(paused.equals(c.shown()),"extra queued packets alone cannot advance caption");
  c.progress(9500,40000,true); // The simulated remaining duration has arrived.
  c.advance(590);
  check(c.shown().equals(paused),"audio end cannot advance the caption before playback");
  c.progress(23000,40000,true);
  c.advance(595);
  check(c.shown().length()>paused.length() && c.shown().length()<c.text.length(),"fit remaining caption to playback drain without finishing early");
  c.drained(600);
  check(c.shown().equals(c.text),"show whole answer after playback");
  c.advance(2901);
  check(c.shown().isEmpty(),"caption expires");
  c.update(DialogueCaption.USER,"你好😀",3000);c.advance(3100);
  check(c.shown().equals("你好😀"),"unicode code point boundary");
  System.out.println("14 caption presentation checks passed");
 }
}
