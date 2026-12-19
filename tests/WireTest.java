import java.io.*;import java.net.*;import java.util.*;import java.nio.charset.StandardCharsets;
public final class WireTest {
 static int assertions;static void ok(boolean v){if(!v)throw new AssertionError("case "+assertions);assertions++;}
 static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
 static String json(DataInputStream in,int n)throws Exception{ok(in.readUnsignedByte()==n);return new String(Wire.body(in),StandardCharsets.UTF_8);}
 static void rejects(byte[] b){try{Wire.body(new DataInputStream(new ByteArrayInputStream(b)));throw new AssertionError("accepted malformed frame");}catch(IOException e){assertions++;}}
 public static void main(String[] args)throws Exception{
  ByteArrayOutputStream b=new ByteArrayOutputStream();Wire.send(new DataOutputStream(b),1,new byte[]{3,4,0,0});ok(Arrays.equals(b.toByteArray(),new byte[]{1,0,0,0,4,3,4,0,0}));rejects(new byte[]{0,4,0,1});rejects(new byte[]{-1,-1,-1,-1});rejects(new byte[]{0,0,0,4,1,2});
  try{Wire.send(new DataOutputStream(b),1,new byte[262145]);throw new AssertionError();}catch(IOException expected){assertions++;}
  try(Socket s=new Socket("127.0.0.1",Integer.parseInt(args[0]))){s.setSoTimeout(6000);DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
   Wire.send(out,0,bytes("{\"version\":1,\"rate\":16000,\"channels\":2,\"token\":\"fixture-only\"}"));ok(json(in,3).contains("ready"));ok(json(in,3).contains("listening"));
   for(int j=0;j<2;j++){byte[] voice=new byte[1280];for(int i=0;i<320;i++){short v=(short)(12000*Math.sin((i%80)*Math.PI/40));voice[i*4]=(byte)v;voice[i*4+1]=(byte)(v>>>8);}
    for(int k=0;k<22;k++)Wire.send(out,1,voice);for(int k=0;k<43;k++)Wire.send(out,1,new byte[1280]);boolean heard=false,thinking=false,speaking=false;int seq=0;
    while(seq==0){int kind=in.readUnsignedByte();byte[] tmp=Wire.body(in);String m=new String(tmp,StandardCharsets.UTF_8);if(kind==3){thinking|=m.contains("\"state\": \"thinking\"");speaking|=m.contains("\"state\": \"speaking\"");}else if(kind==2){ok(tmp.length>0&&tmp.length%2==0);heard=true;}else if(kind==5){seq=Integer.parseInt(m.replaceAll("[^0-9]",""));}else throw new AssertionError("unexpected "+kind);}
    ok(heard&&thinking&&speaking);ok(seq==j+1);Wire.send(out,6,bytes("{\"sequence\":"+seq+"}"));ok(json(in,3).contains("listening"));Thread.sleep(320);
   }
   Wire.send(out,7,bytes("{\"command\":\"interrupt\"}"));ok(in.readUnsignedByte()==8&&Wire.body(in).length==0);ok(json(in,3).contains("listening"));
   Wire.send(out,7,bytes("{\"command\":\"end\"}"));ok(in.readUnsignedByte()==9&&Wire.body(in).length==0);
  }
  System.out.println("PASS "+assertions+" checks: bounded wire fields, two full turns, PCM, PLAYED sequence, interrupt, end.");
 }
}
