package local.xiaohe.relay;

import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Optional, per-session Magisk authorization for fixed local read commands. No policy changes. */
final class RootMetrics {
 private static final String COMMAND="printf 'HardwareProfileR1\\n'; /system/bin/head -n 1 /proc/stat; /system/bin/cat /sys/class/thermal/thermal_zone1/type /sys/class/thermal/thermal_zone1/temp";
 static final int LIMIT=512;
 private static final long FRESH_MS=20_000L;
 static final class Reading {
  final long[] times;
  final double celsius;
  final long when;
  Reading(long[] times,double celsius,long when){this.times=times;this.celsius=celsius;this.when=when;}
 }
 static final class Display {
  final int cpu;
  final double celsius;
  final long when;
  Display(int cpu,double celsius,long when){this.cpu=cpu;this.celsius=celsius;this.when=when;}
  boolean fresh(long now){return now>=when&&now-when<=FRESH_MS;}
 }
 static final class Request {
  private final AtomicBoolean cancelled=new AtomicBoolean();
  private volatile Process child;
  void cancel(){cancelled.set(true);Process p=child;if(p!=null)p.destroy();}
  Reading read(long timeoutMs) throws IOException,InterruptedException{
   if(cancelled.get())throw new IOException("Cancelled");
   Process p=new ProcessBuilder("/sbin/su","-c",COMMAND).redirectErrorStream(true).start();
   child=p;
   long deadline=SystemClock.elapsedRealtime()+timeoutMs;
   try(InputStream stream=p.getInputStream()){
    ByteArrayOutputStream collected=new ByteArrayOutputStream();byte[] buffer=new byte[128];
    while(!cancelled.get()){
     int available;
     while((available=stream.available())>0){
      int n=stream.read(buffer,0,Math.min(buffer.length,available));if(n<0)break;
      if(collected.size()+n>LIMIT)throw new IOException("Unexpected metrics payload length");
      collected.write(buffer,0,n);
     }
     if(p.waitFor(40,TimeUnit.MILLISECONDS)){
      while((available=stream.available())>0){
       int n=stream.read(buffer,0,Math.min(buffer.length,available));if(n<0)break;
       if(collected.size()+n>LIMIT)throw new IOException("Unexpected metrics payload length");
       collected.write(buffer,0,n);
      }
      if(cancelled.get()||p.exitValue()!=0)throw new IOException("Metrics not authorized");
      Reading r=parse(new String(collected.toByteArray(),StandardCharsets.US_ASCII),SystemClock.elapsedRealtime());
      if(r==null)throw new IOException("Unexpected device sensor response");
      return r;
     }
     if(SystemClock.elapsedRealtime()>=deadline)throw new IOException("Metrics request timed out");
    }
    throw new IOException("Cancelled");
   }finally{child=null;p.destroy();}
  }
 }
 static Reading parse(String text,long now){
  if(text==null||text.length()>LIMIT||now<0)return null;
  String[] lines=text.trim().split("\\r?\\n",-1);
  if(lines.length!=4||!"HardwareProfileR1".equals(lines[0])||!"mtktscpu".equals(lines[2])||!lines[3].matches("-?[0-9]{1,6}"))return null;
  long[] times=DeviceMetrics.cpuTimes(lines[1]);if(times==null)return null;
  int milli=Integer.parseInt(lines[3]);
  if(milli<-20_000||milli>125_000||milli==0)return null;
  return new Reading(times,milli/1000d,now);
 }
 static Display display(Reading before,Reading after){
  int cpu=before==null||after.when<=before.when||after.when-before.when>FRESH_MS?-1:DeviceMetrics.busy(before.times,after.times);
  return new Display(cpu,after.celsius,after.when);
 }
}
