package app.zwergentakt;

import android.content.Context;

/**
 * Merkt, wann niemand mehr spricht. Dafür genügt die Lautstärke, der Inhalt spielt keine Rolle.
 * Gemessen wird gegen das Grundrauschen, damit ein Lüfter nicht als Stimme zählt und eine leise Stimme nicht als Stille.
 */
final class Quiet {
    /** So lange darf es still sein. */
    static final int PAUSE = 5000;
    /** Lautstärken von 0 bis 32767. Leiser als LEAST ist nie eine Stimme. */
    private static final int LEAST = 600;
    private static final double OVER = 2.5, RISE = 1.02;

    /** Der Tipp auf den Knopf und das Anspringen des Mikrofons sind keine Stimme. */
    private static final int CLICK = 500;

    private double floor = LEAST / OVER;
    private long last, start;
    /** Ob überhaupt schon jemand zu hören war. */
    private boolean any;

    Quiet(long now) {
        again(now);
    }

    static boolean on(Context c) {
        return c.getSharedPreferences("speech", Context.MODE_PRIVATE).getBoolean("quiet", true);
    }

    static void on(Context c, boolean on) {
        c.getSharedPreferences("speech", Context.MODE_PRIVATE).edit().putBoolean("quiet", on).apply();
    }

    /** Etwa zehnmal in der Sekunde mit dem lautesten Ton seit dem letzten Mal. */
    void level(int peak, long now) {
        if (now - start < CLICK) return;
        // Das Grundrauschen steigt nur langsam mit, in jeder kurzen Sprechpause fällt es wieder.
        if (peak > Math.max(LEAST, floor * OVER)) word(now);
        floor = Math.max(1, Math.min(peak, floor * RISE));
    }

    /** Es wurde etwas gesagt. */
    void word(long now) {
        any = true;
        last = now;
    }

    /** Nach einer Pause von Hand beginnt das Warten von vorn. */
    void again(long now) {
        last = start = now;
    }

    boolean any() {
        return any;
    }

    /** Ganze Sekunden bis zum Ende, 0 = es ist lange genug still. */
    int left(long now) {
        return (int) Math.max(0, (PAUSE - (now - last) + 999) / 1000);
    }
}
