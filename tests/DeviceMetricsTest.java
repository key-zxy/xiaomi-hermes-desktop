package local.xiaohe.relay;
public final class DeviceMetricsTest {
 static int n;
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);n++;}
 public static void main(String[] args){
  long[] a=DeviceMetrics.cpuTimes("cpu  10 0 10 70 10 0 0 0 12 12"), b=DeviceMetrics.cpuTimes("cpu 20 0 10 75 15 0 0 0 15 15");
  check(a[0]==100&&a[1]==80,"ignore duplicate guest time");
  check(DeviceMetrics.busy(a,b)==50,"compute interval load and iowait");
  check(DeviceMetrics.cpuTimes(null)==null&&DeviceMetrics.cpuTimes("cpu0 1 2 3 4")==null,"permission and wrong scope");
  check(DeviceMetrics.cpuTimes("cpu 1 2 3 -4")==null,"invalid input");
  check(DeviceMetrics.busy(b,a)==-1&&DeviceMetrics.busy(b,b)==-1,"counter reset/zero interval unknown");
  check(DeviceMetrics.percent(32,128)==25&&DeviceMetrics.percent(-1,2)==0,"percentage");
  check(DeviceMetrics.celsius("45700")==45.7d&&DeviceMetrics.celsius("52")==52d,"thermal units");
  check(DeviceMetrics.celsius("0")==null&&DeviceMetrics.celsius("999999")==null&&DeviceMetrics.celsius("NaN")==null&&DeviceMetrics.celsius(null)==null,"invalid thermal fallback");
  check(DeviceMetrics.processShare(100,1000,1100,2000,4)==25,"fraction of all four cores");
  check(DeviceMetrics.processShare(100,1000,1600,2000,4)==38,"multithreaded process sample");
  check(DeviceMetrics.processShare(2,1000,1,2000,4)==-1&&DeviceMetrics.processShare(1,2000,2,2000,4)==-1,"reject reset and zero intervals");
  check(DeviceMetrics.processShare(-1,-1,10,1200,4)==-1&&DeviceMetrics.processShare(10,1200,10,2200,4)==0,"first sample and true idle");
  check("1.00 GHz".equals(DeviceMetrics.frequency("1000000"))&&DeviceMetrics.frequency("0")==null&&DeviceMetrics.frequency("x")==null,"frequency is separate from CPU utilization");
  DeviceSnapshot s=DeviceSnapshot.parse("LX04M1 580 702 57300\n",580);
  check(s!=null&&s.uptime==580&&s.cpuTenths==702&&s.cpuMilliC==57300,"ordinary collector snapshot");
  check(DeviceSnapshot.parse("LX04M1 580 702 57300",620)!=null&&DeviceSnapshot.parse("LX04M1 580 702 57300",621)==null,"freshness boundary");
  check(DeviceSnapshot.parse("LX04M1 583 0 -20000",580)!=null&&DeviceSnapshot.parse("LX04M1 584 0 -20000",580)==null,"future tolerance and cold bounds");
  check(DeviceSnapshot.parse("LX04M1 580 1001 57300",580)==null&&DeviceSnapshot.parse("LX04M1 580 1000 125001",580)==null,"reject invalid measurements");
  check(DeviceSnapshot.parse("LX04M1 580 702 57300\nsecond",580)==null&&DeviceSnapshot.parse("LX04M1 580  702 57300",580)==null,"single exact protocol line");
  check(DeviceSnapshot.parse("LX04M1 580 702 57300",32)==null&&DeviceSnapshot.parse(null,580)==null,"reject old monotonic session and missing sample");
  System.out.println("PASS "+n+" device metric assertions");
 }
}
