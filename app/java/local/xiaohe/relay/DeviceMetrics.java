package local.xiaohe.relay;

import android.app.ActivityManager;
import android.content.Context;
import android.os.HardwarePropertiesManager;
import android.os.Process;
import android.os.SystemClock;
import android.os.Environment;
import android.os.StatFs;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Best effort, no root or shell. Process CPU is explicitly labeled, battery is not a SoC sensor. */
final class DeviceMetrics {
 final String cpu, cpuDetail, memory, memoryDetail, storage, storageDetail, temperature, temperatureDetail;
 final int cpuPercent, memoryPercent, storagePercent;
 private DeviceMetrics(String cpu,String cpuDetail,int cp,String memory,String md,int mp,String storage,String sd,int sp,String temp,String td){
  this.cpu=cpu;this.cpuDetail=cpuDetail;cpuPercent=cp;this.memory=memory;memoryDetail=md;memoryPercent=mp;
  this.storage=storage;storageDetail=sd;storagePercent=sp;this.temperature=temp;this.temperatureDetail=td;
 }
 static final class Reader {
  private long[] prior;
  private long lastWall=-1,lastCpu=-1;
  DeviceMetrics sample(Context context) {
   int cp=-1,mp=-1,sp=-1;
   String ram="—", ramD="无法读取系统内存",disk="—",diskD="无法读取内部储存",temp="—",tempD="系统未开放芯片传感器";
   long[] times=cpuTimes(read("/proc/stat"));if(times!=null&&prior!=null)cp=busy(prior,times);prior=times;
   int cores=Math.max(1,Runtime.getRuntime().availableProcessors());
   long wall=SystemClock.elapsedRealtime(), self=Process.getElapsedCpuTime();
   int appCPU=processShare(lastCpu,lastWall,self,wall,cores);lastCpu=self;lastWall=wall;
   String cpuD=cp>=0?"系统负载 · "+cores+" 核":"正在采样";
   String cpu=cp>=0?cp+"%":"—";
   if(times==null){
    if(appCPU>=0){cp=appCPU;cpu=cp+"%";cpuD="小赫进程 · 占 "+cores+" 核总容量";}
    else{
     String freq=frequency(read("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"));
     if(freq!=null){cpu=freq;cpuD="第 1 核实时频率 · 非负载";}
     else cpuD=lastCpu>=0?"小赫进程 · 正在采样":"系统负载不可读";
    }
   }
   try{
    ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
    ((ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(info);
    if(info.totalMem>0){mp=percent(info.totalMem-info.availMem,info.totalMem);ram=mp+"%";ramD=amount(info.availMem)+" 可用 / "+amount(info.totalMem);}
   }catch(RuntimeException ignored){}
   try{
    StatFs fs=new StatFs(Environment.getDataDirectory().getAbsolutePath());long total=fs.getTotalBytes(),available=fs.getAvailableBytes();
    if(total>0){sp=percent(total-available,total);disk=sp+"%";diskD=amount(available)+" 可用 / "+amount(total);}
   }catch(RuntimeException ignored){}
   try{
    File[] zones=new File("/sys/class/thermal").listFiles((d,n)->n.matches("thermal_zone[0-9]+"));
    double max=-100;boolean found=false;
    if(zones!=null)for(File f:zones){
     String kind=read(new File(f,"type").getPath());
     if(kind==null||!kind.toLowerCase(Locale.ROOT).matches(".*(cpu|soc|mtktscpu|ap-thermal).*"))continue;
     Double value=celsius(read(new File(f,"temp").getPath()));if(value!=null){found=true;max=Math.max(max,value);}
    }
    if(found){temp=Math.round(max)+" °C";tempD="CPU / SoC 传感器最高值";}
   }catch(RuntimeException ignored){}
   if("—".equals(temp))try{
    HardwarePropertiesManager h=(HardwarePropertiesManager)context.getSystemService(Context.HARDWARE_PROPERTIES_SERVICE);
    if(h!=null){
     float[] sensors=h.getDeviceTemperatures(HardwarePropertiesManager.DEVICE_TEMPERATURE_CPU,HardwarePropertiesManager.TEMPERATURE_CURRENT);
     double top=-100;
     if(sensors!=null)for(float sensor:sensors)if(sensor>=-20f&&sensor<=125f&&sensor!=0f)top=Math.max(top,sensor);
     if(top>=-20){temp=Math.round(top)+" °C";tempD="Android CPU 温度";}
    }
   }catch(RuntimeException ignored){}
   DeviceSnapshot sample=readSnapshot(context,wall/1000);
   if(sample!=null){
    cp=(sample.cpuTenths+5)/10;
    cpu=String.format(Locale.ROOT,"%.1f%%",sample.cpuTenths/10d);
    cpuD="整机负载 · LX04 只读采样";
    temp=String.format(Locale.ROOT,"%.1f °C",sample.cpuMilliC/1000d);
    tempD="CPU 芯片 · LX04 只读采样";
   }
   return new DeviceMetrics(cpu,cpuD,cp,ram,ramD,mp,disk,diskD,sp,temp,tempD);
  }
 }
 private static DeviceSnapshot readSnapshot(Context context,long seconds){
  try{
   File dir=context.getExternalFilesDir(null);if(dir==null)return null;
   File file=new File(dir,DeviceSnapshot.FILE_NAME);if(!file.isFile()||file.length()>DeviceSnapshot.LIMIT)return null;
   byte[] bytes=new byte[DeviceSnapshot.LIMIT+1];int len=0;
   try(FileInputStream in=new FileInputStream(file)){int n;while(len<bytes.length&&(n=in.read(bytes,len,bytes.length-len))>0)len+=n;}
   if(len>DeviceSnapshot.LIMIT)return null;
   return DeviceSnapshot.parse(new String(bytes,0,len,StandardCharsets.US_ASCII),seconds);
  }catch(Exception ignored){return null;}
 }
 private static String read(String path){try(BufferedReader r=new BufferedReader(new FileReader(path))){return r.readLine();}catch(Exception e){return null;}}
 static long[] cpuTimes(String line){
  if(line==null)return null;String[] p=line.trim().split("\\s+");
  if(p.length<5||!"cpu".equals(p[0]))return null;
  try{
   long total=0,idle=0;for(int i=1;i<Math.min(p.length,9);i++){long n=Long.parseLong(p[i]);if(n<0)return null;
    total=Math.addExact(total,n);if(i==4||i==5)idle=Math.addExact(idle,n);}
   return new long[]{total,idle};
  }catch(RuntimeException e){return null;}
 }
 static int busy(long[] before,long[] after){
  long total=after[0]-before[0],idle=after[1]-before[1];return total>0&&idle>=0&&idle<=total?percent(total-idle,total):-1;
 }
 static int processShare(long lastCpu,long lastWall,long cpu,long wall,int cores){
  if(lastCpu<0||lastWall<0||cpu<lastCpu||wall<=lastWall||cores<1)return -1;
  return (int)Math.round(100d*Math.min(1d,(cpu-lastCpu)/((double)(wall-lastWall)*cores)));
 }
 static String frequency(String value){
  if(value==null)return null;
  try{long khz=Long.parseLong(value.trim());return khz>=100_000&&khz<=10_000_000?String.format(Locale.ROOT,"%.2f GHz",khz/1_000_000d):null;}
  catch(NumberFormatException e){return null;}
 }
 static int percent(long used,long total){return total<=0?-1:(int)Math.round(100d*Math.min(total,Math.max(0,used))/total);}
 static Double celsius(String value){
  if(value==null)return null;
  try {double x=Double.parseDouble(value.trim());if(Math.abs(x)>=1000)x/=1000;return x< -20||x>125||x==0||Double.isNaN(x)?null:x;}
  catch(NumberFormatException e){return null;}
 }
 private static String amount(long n){double gb=n/1073741824d;return gb>=1?String.format(Locale.ROOT,"%.1f GiB",gb):Math.round(n/1048576d)+" MiB";}
}
