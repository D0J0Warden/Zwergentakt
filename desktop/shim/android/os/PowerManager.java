package android.os;

public final class PowerManager {
    public static final int SCREEN_DIM_WAKE_LOCK = 6, ACQUIRE_CAUSES_WAKEUP = 1 << 28, PARTIAL_WAKE_LOCK = 1;

    public final class WakeLock {
        public void acquire(long ms) {}

        public void release() {}
    }

    public WakeLock newWakeLock(int flags, String tag) {
        return new WakeLock();
    }
}
