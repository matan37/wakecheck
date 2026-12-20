package io.github.matan37.wakecheck.watch;

public final class WakeDetector {


    public static final long MIN_SLEEP_MS = 30_000;

    private WakeDetector() {
    }


    public static long sleptMillis(long expectedMs, long actualMs) {
        long extra = actualMs - expectedMs;
        return extra >= MIN_SLEEP_MS ? extra : 0;
    }
}
