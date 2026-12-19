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
  System.out.println("PASS "+n+" device metric assertions");
 }
}
