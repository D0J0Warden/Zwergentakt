package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Der Bogen aus Strichen: links das Aufwachen, die langen Striche rechts sind das Schlaffenster, der hellste ist jetzt. */
public class ArcView extends View {
    private static final int TICKS = 61;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String small = "", big = "", below = "";
    private float progress = -1, windowFrom = 1, windowTo = 1;
    private boolean asleep;
    /** Schätzung für den laufenden Schlaf, null = keine. */
    private Phases phases;
    private List<long[]> spans;
    /** Zeitraum des Bogens, start == 0 zeigt keine Uhrzeiten. */
    private long start, total, now;
    /** Mitten der schon gezeichneten Uhrzeiten. */
    private final List<float[]> taken = new ArrayList<>();

    public ArcView(Context c) {
        super(c);
    }

    /** Ein Bogen ohne Zeitraum, nur mit Text. */
    void show(String small, String big, String below) {
        this.small = small;
        this.big = big;
        this.below = below;
        setContentDescription(small + " " + big + ". " + below);
        invalidate();
    }

    /** Der Bogen reicht von start über total Millisekunden; from == to bedeutet: kein Fenster. */
    void range(long start, long total, long now, long from, long to, boolean asleep) {
        this.start = start;
        this.total = Math.max(total, now - start);
        this.now = now;
        this.asleep = asleep;
        progress = (now - start) / (float) this.total;
        windowFrom = (from - start) / (float) this.total;
        windowTo = (to - start) / (float) this.total;
        invalidate();
    }

    /** Zeichnet den bisherigen Schlaf nach geschätzten Phasen: lang und kräftig ist Tiefschlaf. */
    void phases(Phases p) {
        phases = p;
        invalidate();
    }

    /** Ein ganzer Tag: spans sind die Schlafzeiten {von, bis}. */
    void day(long start, long total, List<long[]> spans) {
        this.start = start;
        this.total = total;
        this.spans = spans;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(Math.min(width / 2f - 38 * d, 230 * d) + 74 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, sp = getResources().getDisplayMetrics().scaledDensity;
        // Außen herum bleibt Platz für die Uhrzeiten.
        float r = getHeight() - 74 * d, cx = getWidth() / 2f, cy = 22 * d + r;
        paint.setStrokeCap(Paint.Cap.ROUND);
        int mark = progress < 0 ? -1 : Math.round(Math.min(1, progress) * (TICKS - 1));
        if (spans != null) dayTicks(c, cx, cy, r, d);
        else for (int i = 0; i < TICKS; i++) {
            float at = i / (float) (TICKS - 1), length = 12 * d;
            int color = Ui.RAISED;
            if (windowTo > windowFrom && at >= windowFrom && at <= windowTo) {
                length = 24 * d;
                color = Ui.ACCENT;
            } else if (i <= mark) {
                color = asleep ? Ui.SLEEP : Ui.DIM;
                if (phases != null) {
                    if (phases.deep((long) (at * total))) length = 20 * d;
                    else color = Ui.LIGHT_SLEEP;
                }
            }
            if (i == mark) {
                length = 34 * d;
                color = Ui.TEXT;
            }
            double a = Math.PI * (1 + at);
            float x = (float) Math.cos(a), y = (float) Math.sin(a);
            paint.setStrokeWidth((i == mark ? 4.5f : 3.5f) * d);
            paint.setColor(color);
            // Alle Striche beginnen außen und wachsen nach innen.
            c.drawLine(cx + x * (r - 3 * d), cy + y * (r - 3 * d), cx + x * (r - length), cy + y * (r - length), paint);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        if (start != 0) times(c, cx, cy, r, d, sp);
        label(c, small, cx, cy - r * 0.44f, 16 * sp, Ui.DIM, 2 * (float) Math.sqrt(Math.max(1, (r - 34 * d) * (r - 34 * d) - r * r * 0.25f)) - 8 * d, Typeface.DEFAULT);
        label(c, big, cx, cy - r * 0.09f, 46 * sp, Ui.TEXT, r * 1.4f, Ui.HEAD);
        label(c, below, cx, cy + 44 * d, 17 * sp, Ui.ACCENT, getWidth(), Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    /** Ein Strich je Viertelstunde, lang und farbig heißt Schlaf. */
    private void dayTicks(Canvas c, float cx, float cy, float r, float d) {
        int n = 96;
        paint.setStrokeWidth(3 * d);
        for (int i = 0; i < n; i++) {
            long from = start + total * i / n, to = start + total * (i + 1) / n, slept = 0;
            for (long[] s : spans) slept += Math.max(0, Math.min(to, s[1]) - Math.max(from, s[0]));
            boolean on = slept * 2 >= to - from;
            double a = Math.PI * (1 + (i + 0.5) / n);
            float x = (float) Math.cos(a), y = (float) Math.sin(a), length = (on ? 24 : 10) * d;
            paint.setColor(on ? Ui.SLEEP : Ui.RAISED);
            c.drawLine(cx + x * (r - 3 * d), cy + y * (r - 3 * d), cx + x * (r - length), cy + y * (r - length), paint);
        }
    }

    private void times(Canvas c, float cx, float cy, float r, float d, float sp) {
        taken.clear();
        paint.setTextSize(13 * sp);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        // Der Beginn steht unter dem linken Fuß, dort stört er keine andere Zeit.
        paint.setColor(Ui.DIM);
        c.drawText(Ui.clock(start), cx - r + 9 * d, cy + 20 * d, paint);
        if (windowTo > windowFrom) {
            time(c, start + (long) (windowFrom * total), windowFrom, Ui.ACCENT, cx, cy, r, d, sp);
            time(c, start + (long) (windowTo * total), windowTo, Ui.ACCENT, cx, cy, r, d, sp);
        }
        if (spans == null) time(c, now, progress, Ui.TEXT, cx, cy, r, d, sp);
        paint.setTypeface(Typeface.DEFAULT);
        int step = total <= 150 * SleepMath.MIN ? 30 : total <= 6 * 60 * SleepMath.MIN ? 60 : spans == null ? 120 : 180;
        ZonedDateTime t = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).truncatedTo(ChronoUnit.HOURS);
        while (true) {
            t = t.plusMinutes(step);
            long at = t.toInstant().toEpochMilli();
            if (at > start + total) break;
            if (at > start) time(c, at, (at - start) / (float) total, Ui.DIM, cx, cy, r, d, sp);
        }
    }

    /** Zeichnet eine Uhrzeit außen an den Bogen, wenn dort noch Platz ist. */
    private void time(Canvas c, long t, float at, int color, float cx, float cy, float r, float d, float sp) {
        double a = Math.PI * (1 + at);
        String s = Ui.clock(t);
        float half = paint.measureText(s) / 2, ux = (float) Math.cos(a), uy = (float) Math.sin(a);
        float x = cx + ux * (r + 6 * d + half), y = cy + uy * (r + 6 * d + 6 * sp);
        for (float[] o : taken) if (Math.abs(o[0] - x) < 2 * half + 6 * d && Math.abs(o[1] - y) < 15 * sp) return;
        // Links unten steht schon der Beginn.
        if (ux < 0 && y > cy - 4 * d) return;
        taken.add(new float[] {x, y});
        paint.setColor(color);
        c.drawText(s, Math.max(half, Math.min(getWidth() - half, x)), y + 4.5f * sp, paint);
    }

    private void label(Canvas c, String s, float x, float y, float size, int color, float max, Typeface font) {
        paint.setTypeface(font);
        paint.setTextSize(size);
        float w = paint.measureText(s);
        if (w > max) paint.setTextSize(size * max / w);
        paint.setColor(color);
        c.drawText(s, x, y, paint);
    }
}
