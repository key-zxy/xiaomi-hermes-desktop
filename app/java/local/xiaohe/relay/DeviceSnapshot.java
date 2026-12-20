package local.xiaohe.relay;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Display-only, optional output of the locally authorized HardwareProfile read-only sampler. */
final class DeviceSnapshot {
 static final String FILE_NAME="hardware-profile-metrics-v1.txt";
 static final int LIMIT=128;
 private static final Pattern LINE=Pattern.compile("HardwareProfileM1 ([0-9]{1,14}) ([0-9]{1,4}) (-?[0-9]{1,6})(?:\\r?\\n)?");
 final long uptime;
 final int cpuTenths,cpuMilliC;
 private DeviceSnapshot(long uptime,int cpuTenths,int cpuMilliC){this.uptime=uptime;this.cpuTenths=cpuTenths;this.cpuMilliC=cpuMilliC;}
 static DeviceSnapshot parse(String line,long now){
  if(line==null||line.length()>LIMIT||now<0)return null;
  Matcher fields=LINE.matcher(line);if(!fields.matches())return null;
  long uptime=Long.parseLong(fields.group(1));
  int load=Integer.parseInt(fields.group(2)),temp=Integer.parseInt(fields.group(3));
  if(uptime==0||uptime-now>3||now-uptime>40||load>1000||temp< -20_000||temp>125_000)return null;
  return new DeviceSnapshot(uptime,load,temp);
 }
}
