package android.os;

/** Uhr ab der Weltzeit, damit gemerkte Zeitpunkte auch nach dem Neuladen der Seite stimmen. */
public final class SystemClock {
    private static final long START = 1_600_000_000_000L;

    private SystemClock() {}

    public static long elapsedRealtime() {
        return System.currentTimeMillis() - START;
    }

    public static long uptimeMillis() {
        return elapsedRealtime();
    }

    public static void sleep(long ms) {}
}
