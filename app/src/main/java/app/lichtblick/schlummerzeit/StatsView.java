package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Schlaf je Tag, Nacht und Schläfchen gestapelt. Antippen wählt einen Tag aus. */
public class StatsView extends View {
    static final int NIGHT = Ui.SLEEP, NAP = Ui.NAP, NEED = 0xFF203058;
    private static final float HOUR = 3_600_000f;

    interface OnDay {
        void pick(int index);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Stats.Day> days;
    private final int[] need;
    private final OnDay listener;
    private int picked;
    private float max = 16;

    StatsView(Context c, List<Stats.Day> days, int[] need, int picked, OnDay listener) {
        super(c);
        this.days = days;
        this.need = need;
        this.picked = picked;
        this.listener = listener;
        for (Stats.Day d : days) max = Math.max(max, (float) Math.ceil((d.night + d.naps) / HOUR / 4) * 4);
        setContentDescription(T.t("Schlaf je Tag, Nacht und Schläfchen. Die Werte stehen darunter als Liste."));
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 210));
    }

    private float left() {
        return 30 * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, sp = getResources().getDisplayMetrics().scaledDensity;
        float left = left(), right = getWidth(), top = 10 * d, bottom = getHeight() - 24 * d;
        float unit = (bottom - top) / max;
        paint.setStyle(Paint.Style.FILL);
        // Empfohlener Bereich als ruhiges Band hinter den Balken.
        paint.setColor(StatsView.NEED);
        c.drawRect(left, bottom - need[1] * unit, right, bottom - need[0] * unit, paint);
        paint.setTextSize(12 * sp);
        for (int h = 0; h <= max; h += 4) {
            paint.setColor(Ui.RAISED);
            c.drawRect(left, bottom - h * unit - d / 2, right, bottom - h * unit + d / 2, paint);
            paint.setColor(Ui.DIM);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(h + "", 0, bottom - h * unit + 4 * d, paint);
        }
        int n = days.size();
        float step = (right - left) / n, width = Math.min(24 * d, step * 0.68f);
        for (int i = 0; i < n; i++) {
            Stats.Day day = days.get(i);
            float x = left + step * (i + 0.5f), a = x - width / 2, b = x + width / 2;
            float night = day.night / HOUR * unit, nap = day.naps / HOUR * unit;
            int alpha = i == picked ? 255 : 190;
            if (night > 0) bar(c, a, bottom - night, b, bottom, nap == 0, NIGHT, alpha, d);
            float gap = night > 0 ? 2 * d : 0;
            if (nap > gap) bar(c, a, bottom - night - nap, b, bottom - night - gap, true, NAP, alpha, d);
            if (n <= 7 || i % (n <= 14 ? 2 : 5) == (n - 1) % (n <= 14 ? 2 : 5)) {
                paint.setColor(i == picked ? Ui.TEXT : Ui.DIM);
                paint.setTextAlign(i == n - 1 && n > 7 ? Paint.Align.RIGHT : Paint.Align.CENTER);
                String label = n <= 7 ? day.date.getDayOfWeek().getDisplayName(TextStyle.SHORT, T.locale()).replace(".", "")
                        : day.date.format(T.date("d.M."));
                c.drawText(label, i == n - 1 && n > 7 ? right : x, getHeight() - 6 * d, paint);
            }
        }
    }

    private void bar(Canvas c, float l, float t, float r, float b, boolean round, int color, int alpha, float d) {
        paint.setColor(color);
        paint.setAlpha(alpha);
        float q = round ? Math.min(4 * d, (r - l) / 2) : 0;
        Path p = new Path();
        p.addRoundRect(l, t, r, b, new float[] {q, q, q, q, 0, 0, 0, 0}, Path.Direction.CW);
        c.drawPath(p, paint);
        paint.setAlpha(255);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) ((e.getX() - left()) / ((getWidth() - left()) / days.size()));
            picked = Math.max(0, Math.min(days.size() - 1, i));
            invalidate();
            performClick();
            listener.pick(picked);
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
