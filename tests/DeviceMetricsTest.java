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
  String good="HardwareProfileR1\ncpu 10 0 10 70 10 0 0 0\nmtktscpu\n57300\n";
  RootMetrics.Reading first=RootMetrics.parse(good,1000);
  RootMetrics.Reading second=RootMetrics.parse(good.replace("10 0 10 70 10","20 0 10 75 15"),2500);
  check(first!=null&&first.celsius==57.3d,"CPU thermal sensor and counters");
  check(second!=null&&RootMetrics.display(first,second).cpu==50,"direct all-core interval");
  check(RootMetrics.display(null,second).cpu<0&&RootMetrics.display(second,first).cpu<0,"exclude first sample and reversed clock");
  check(RootMetrics.parse(good.replace("mtktscpu","mtktsAP"),1000)==null&&RootMetrics.parse(good.replace("57300","0"),1000)==null,"never substitute other sensors or disabled output");
  check(RootMetrics.parse(good.replace("57300","125001"),1000)==null&&RootMetrics.parse(good.replace("cpu ","cpu0 "),1000)==null,"invalid temperature and per-core data rejected");
  check(RootMetrics.parse(good+"extra",1000)==null&&RootMetrics.parse(String.join("",java.util.Collections.nCopies(16,good)),1000)==null,"reject additional or oversized response");
  check(RootMetrics.display(first,second).fresh(22500)&&!RootMetrics.display(first,second).fresh(22501),"only fresh direct readings displayed");
  check(RootMetrics.display(first,RootMetrics.parse(good,25000)).cpu<0,"re-prime CPU after stale cadence");
  System.out.println("PASS "+n+" device metric assertions");
 }
}
