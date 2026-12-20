package local.xiaohe.relay;

/** A user gesture owns one device turn. Never transfer an old grant/callback to a newer turn. */
final class DeviceVoiceGate<T> {
    private T ticket;
    synchronized boolean acquire(T candidate, boolean visible, boolean configured,
                                 boolean allowed, boolean muted, boolean hasMic) {
        if (candidate == null || ticket != null || !visible || !configured || !allowed || muted || !hasMic)
            return false;
        ticket = candidate;
        return true;
    }
    synchronized T current() { return ticket; }
    synchronized boolean owns(T candidate) { return candidate != null && ticket == candidate; }
    synchronized boolean release(T candidate) {
        if (!owns(candidate)) return false;
        ticket = null;
        return true;
    }
    // The dedicated speaker runs Android 8.1. Modern devices must never start a mic at boot.
    static boolean speakerBoot(boolean speakerPackage, int sdk) { return speakerPackage && sdk < 30; }
}
