package local.xiaohe.relay;

/** App-independent checks; real microdevice and vendor focus/locking require a device. */
public final class DeviceForegroundWakeTest {
    private static int assertions;
    private static void ok(boolean condition, String why) {
        if (!condition) throw new AssertionError(why);
        assertions++;
    }
    public static void main(String... args) {
        for (int flags=0;flags<32;flags++) {
            ok(ForegroundWakeOptions.allows((flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0,(flags&16)!=0)
                == (flags==31),"all eligibility checks required: "+flags);
        }
        ForegroundWakeOptions a=new ForegroundWakeOptions(" 小赫小赫 ","xiao3 he4 xiao3 he4");
        ok(a.equals(new ForegroundWakeOptions("小赫小赫","xiao3 he4 xiao3 he4")),"same choice need not restart");
        ok(!a.equals(new ForegroundWakeOptions("你好小赫",a.pinyin)),"changed phrase needs new listener");
        ok(!a.equals(new ForegroundWakeOptions(a.phrase,"xiao3 he2 xiao3 he2")),"changed pinyin needs new listener");
        ok(!a.equals(null),"disabled preference has no active choice");

        ForegroundWakeTap touch=new ForegroundWakeTap();
        ok(!touch.request()&&!touch.request(),"taps during preparation wait");
        ok(touch.arm()&&!touch.arm(),"one queued tap reaches the recognizer");
        ok(!touch.takeUnsubmitted(),"already submitted means no fallback replay");
        ok(touch.request(),"ready recognizer gets a new explicit tap directly");
        touch.cancel();
        ok(!touch.request()&&!touch.arm()&&!touch.takeUnsubmitted(),"closed ticket cannot start");
        ForegroundWakeTap noTap=new ForegroundWakeTap();
        ok(!noTap.takeUnsubmitted(),"failed wake preparation never opens tap mic by itself");
        ForegroundWakeTap fallback=new ForegroundWakeTap();
        ok(!fallback.request()&&fallback.takeUnsubmitted()&&!fallback.takeUnsubmitted(),
           "one user-initiated fallback if preparation fails before the first dispatch");
        ForegroundWakeTap left=new ForegroundWakeTap();
        ok(!left.request(),"queue before page resigns");
        left.cancel();
        ok(!left.arm()&&!left.takeUnsubmitted(),"leaving the page invalidates queued gesture");
        System.out.println("PASS "+assertions+" foreground wake policy assertions");
    }
}
