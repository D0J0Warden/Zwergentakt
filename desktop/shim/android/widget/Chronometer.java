package android.widget;

import android.content.Context;
import android.os.SystemClock;

public class Chronometer extends TextView {
    private long base = SystemClock.elapsedRealtime();
    private boolean running;

    public Chronometer(Context c) {
        super(c);
    }

    public void setBase(long t) {
        base = t;
        show();
    }

    public void setCountDown(boolean on) {}

    public void setFormat(String s) {}

    public void start() {
        if (!running) {
            running = true;
            tick();
        }
    }

    public void stop() {
        running = false;
    }

    private void tick() {
        if (!running) return;
        show();
        if (isAttachedToWindow()) postDelayed(this::tick, 1000);
        else running = false;
    }

    private void show() {
        long s = Math.max(0, (SystemClock.elapsedRealtime() - base) / 1000), h = s / 3600, m = s / 60 % 60;
        s %= 60;
        setText((h > 0 ? h + ":" + (m < 10 ? "0" : "") : "") + m + ":" + (s < 10 ? "0" : "") + s);
    }
}
