package local.xiaohe.relay;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** Android-free policy: zero passive starts, visible owner only, stale callbacks never close a later turn. */
public final class DeviceVoiceGateTest {
    static int count;
    static void ok(boolean result) { ++count; if (!result) throw new AssertionError("check " + count); }
    public static void main(String[] args) throws Exception {
        DeviceVoiceGate<Object> gate = new DeviceVoiceGate<>();
        Object a = new Object(), b = new Object();
        for (int flags = 0; flags < 32; ++flags) {
            boolean visible=(flags&1)!=0, configured=(flags&2)!=0, allowed=(flags&4)!=0, muted=(flags&8)!=0, mic=(flags&16)!=0;
            boolean valid=visible && configured && allowed && !muted && mic;
            ok(gate.acquire(a, visible, configured, allowed, muted, mic)==valid);
            ok(gate.owns(a)==valid);
            ok(gate.release(a)==valid);
        }
        ok(!gate.acquire(null,true,true,true,false,true));
        ok(!gate.release(null));
        ok(gate.acquire(a,true,true,true,false,true));
        ok(!gate.acquire(b,true,true,true,false,true));
        ok(gate.release(a));
        ok(gate.acquire(b,true,true,true,false,true));
        ok(!gate.release(a) && gate.owns(b));
        ok(gate.release(b) && gate.current()==null);
        for(int api=27;api<=36;++api){
            ok(!DeviceVoiceGate.speakerBoot(false,api));
            ok(DeviceVoiceGate.speakerBoot(true,api)==(api<30));
        }
        AtomicInteger winners = new AtomicInteger(); CountDownLatch start = new CountDownLatch(1);
        Thread[] stale=new Thread[8];
        for(int i=0;i<stale.length;i++){ stale[i]=new Thread(()->{
            try{start.await();}catch(InterruptedException e){throw new AssertionError(e);}
            if(gate.acquire(new Object(),true,true,true,false,true))winners.incrementAndGet();
        }); stale[i].start(); }
        start.countDown(); for(Thread t:stale)t.join(); ok(winners.get()==1);
        System.out.println("DeviceVoiceGateTest: "+count+" checks passed");
    }
}
