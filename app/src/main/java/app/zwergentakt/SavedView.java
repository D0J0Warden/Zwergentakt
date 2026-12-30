package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.time.YearMonth;
import java.util.List;

/** Gespartes als Balken, je Monat oder zusammengezählt. Unter der Nulllinie steht, was fehlte. Antippen wählt einen Monat. */
public class SavedView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<YearMonth> months;
    private final long[] cents;
    private final Ui.IntCallback listener;
    private int picked;
    private long top, low, step;

    SavedView(Context c, List<YearMonth> months, long[] cents, int picked, Ui.IntCallback listener) {
        super(c);
        this.months = months;
        this.cents = cents;
        this.picked = picked;
        this.listener = listener;
        long most = 0, least = 0;
        for (long v : cents) {
            most = Math.max(most, v);
            least = Math.min(least, v);
        }
        step = step(most - least);
        top = Math.max(step, (most + step - 1) / step * step);
        low = -((-least + step - 1) / step * step);
        setContentDescription(T.t("Gespartes je Monat als Balken. Der gewählte Monat steht darunter."));
    }

    /** Ein runder Abstand der Linien, etwa vier passen übereinander. */
    static long step(long span) {
        long s = 1000;
        while (true) {
            for (int f : new int[] {1, 2, 5}) if (s * f * 4 >= span) return s * f;
            s *= 10;
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 200));
    }

    private String label(long v) {
        long euro = Math.abs(v) / 100;
        return (v < 0 ? "−" : "") + java.text.NumberFormat.getIntegerInstance(T.locale()).format(euro);
    }

    private float left() {
        paint.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        float w = 0;
        for (long v = low; v <= top; v += step) w = Math.max(w, paint.measureText(label(v)));
        return w + Ui.dp(getContext(), 8);
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, sp = getResources().getDisplayMetrics().scaledDensity;
        float left = left(), right = getWidth(), above = 10 * d, bottom = getHeight() - 24 * d;
        float unit = (bottom - above) / (top - low), zero = above + top * unit;
        paint.setStyle(Paint.Style.FILL);
        for (long v = low; v <= top; v += step) {
            float y = zero - v * unit;
            paint.setColor(v == 0 ? Ui.DIM : Ui.RAISED);
            c.drawRect(left, y - d / 2, right, y + d / 2, paint);
            paint.setColor(Ui.DIM);
            paint.setTextSize(12 * sp);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(label(v), 0, y + 4 * d, paint);
        }
        int n = cents.length;
        float wide = (right - left) / n, width = Math.min(28 * d, wide * 0.68f);
        for (int i = 0; i < n; i++) {
            float x = left + wide * (i + 0.5f), y = zero - cents[i] * unit;
            if (cents[i] != 0) {
                float q = Math.min(4 * d, Math.min(width / 2, Math.abs(y - zero)));
                boolean up = cents[i] > 0;
                Path p = new Path();
                p.addRoundRect(x - width / 2, Math.min(y, zero), x + width / 2, Math.max(y, zero), up ? new float[] {q, q, q, q, 0, 0, 0, 0} : new float[] {0, 0, 0, 0, q, q, q, q}, Path.Direction.CW);
                paint.setColor(up ? Ui.SLEEP : Ui.ACCENT);
                paint.setAlpha(i == picked ? 255 : 150);
                c.drawPath(p, paint);
                paint.setAlpha(255);
            }
            if (n > 6 && i % 2 != (n - 1) % 2) continue;
            paint.setColor(i == picked ? Ui.TEXT : Ui.DIM);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(months.get(i).atDay(1).format(T.date("LLL")).replace(".", ""), x, getHeight() - 6 * d, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float left = left();
            picked = Math.max(0, Math.min(cents.length - 1, (int) ((e.getX() - left) / ((getWidth() - left) / cents.length))));
            invalidate();
            performClick();
            listener.set(picked);
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
