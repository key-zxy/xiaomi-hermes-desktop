/** Process-local touch command tests, no device or microdevice needed. */
public final class SessionControlTapTest {
    static int count;
    static void check(boolean ok,String why) {
        if (!ok) throw new AssertionError(why);
        count++;
    }
    public static void main(String[] args) {
        SessionControl.start();
        check(!SessionControl.stopFromScreenTap(), "idle face tap must start rather than stop");
        SessionControl.request(new String("wake"));
        check(SessionControl.stopFromScreenTap(), "second tap retracts queued wake");
        check(SessionControl.poll() == null, "cancelled wake never reaches capture worker");
        SessionControl.request("wake");
        check("wake".equals(SessionControl.poll()), "ordinary idle tap still wakes");
        SessionControl.active = true;
        SessionControl.request("interrupt");
        check(SessionControl.stopFromScreenTap(), "active second tap requests end");
        SessionControl.request("interrupt");
        check("end".equals(SessionControl.poll()), "end wins over a pending/later media interrupt");
        SessionControl.speaking = true;
        check(SessionControl.stopFromScreenTap() && "end".equals(SessionControl.poll()),
              "speaking uses the same end command that flushes playback");
        SessionControl.clear();
        check(!SessionControl.stopFromScreenTap(), "next tap can start after completion");
        System.out.println("PASS "+count+" touch command checks");
    }
}
