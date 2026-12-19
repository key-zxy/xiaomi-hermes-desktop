import java.awt.*;import java.awt.geom.*;import java.awt.image.*;import java.io.*;import java.nio.charset.StandardCharsets;
/** Replay final geometry from the real FaceScene; no mock animation timings or image assets. */
public final class RenderPreview {
 public static void main(String[] args)throws IOException{
  BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_3BYTE_BGR);Graphics2D g=img.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
  g.setFont(new Font("Noto Sans CJK SC",Font.PLAIN,23));DataInputStream r=new DataInputStream(new BufferedInputStream(System.in));BufferedOutputStream out=new BufferedOutputStream(System.out);
  int op;while((op=r.read())!=-1)switch(op){
   case 1:g.setColor(new Color((int)r.readFloat()));g.fillRect(0,0,800,480);break;
   case 3:{float y=r.readFloat();g.setColor(new Color((int)r.readFloat()));String line=new String(r.readNBytes(r.readInt()),StandardCharsets.UTF_8);int width=g.getFontMetrics().stringWidth(line);g.drawString(line,400-width*.5f,y);break;}
   case 6:{double x=r.readFloat(),y=r.readFloat(),w=r.readFloat(),h=r.readFloat(),rad=r.readFloat();g.setColor(new Color((int)r.readFloat()));g.fill(new RoundRectangle2D.Double(x-w/2,y-h/2,w,h,rad*2,rad*2));break;}
   case 7:out.write(((DataBufferByte)img.getRaster().getDataBuffer()).getData());break;
   default:throw new IOException("Unknown draw command: "+op);
  }out.flush();g.dispose();
 }
}
