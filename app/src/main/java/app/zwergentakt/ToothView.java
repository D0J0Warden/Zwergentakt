package app.zwergentakt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Set;

/** Das Milchgebiss von vorn. Durchgebrochene Zähne sind hell, die gerade erwarteten umrandet. */
final class ToothView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Set<Integer> there;
    private final double months;
    private final Ui.IntCallback tap;
    private final float[][] at = new float[90][];

    ToothView(Context c, Set<Integer> there, double months, Ui.IntCallback tap) {
        super(c);
        this.there = there;
        this.months = months;
        this.tap = tap;
        setContentDescription(T.t("{0} von 20 Zähnen eingetragen. Alle Zähne stehen auch darunter als Liste.", there.size()));
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * 0.92f));
    }

    @Override
    protected void onDraw(Canvas c) {
        paint(c, paint, getWidth(), getHeight(), there, months, at, Ui.dp(getContext(), 1), new int[] {Ui.TEXT, Ui.RAISED, Ui.ACCENT, Ui.TEXT, Ui.DIM});
    }

    /** colors: Zahn da, Zahn fehlt, erwartet, Schrift, leise Schrift. one ist ein dp in Pixeln. */
    private static void paint(Canvas c, Paint paint, float w, float h, Set<Integer> there, double months, float[][] at, float one, int[] colors) {
        float rx = w * 0.40f, ry = h * 0.40f;
        for (int jaw = 0; jaw < 2; jaw++) {
            int[] row = jaw == 0 ? Teeth.UPPER : Teeth.LOWER;
            for (int i = 0; i < 10; i++) {
                // Gleichmäßig auf einem halben Oval, mit Abstand zum anderen Kiefer.
                double angle = Math.PI * (1 - (i + 0.62) / 10.24);
                float x = w / 2 + rx * (float) Math.cos(angle), up = ry * (float) Math.sin(angle);
                float y = jaw == 0 ? h * 0.47f - up : h * 0.53f + up;
                int t = row[i], kind = t % 10;
                float r = w * (kind >= 4 ? 0.048f : kind == 1 && jaw == 0 ? 0.048f : 0.042f);
                at[t] = new float[] {x, y};
                boolean on = there.contains(t), soon = months >= Teeth.months(t)[0] && months <= Teeth.months(t)[1];
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? colors[0] : colors[1]);
                c.drawRoundRect(x - r, y - r, x + r, y + r, r * 0.7f, r * 0.7f, paint);
                if (!on && soon) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(2 * one);
                    paint.setColor(colors[2]);
                    c.drawRoundRect(x - r, y - r, x + r, y + r, r * 0.7f, r * 0.7f, paint);
                }
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colors[4]);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(14 * one);
        c.drawText(T.t("oben"), w / 2, h * 0.32f, paint);
        c.drawText(T.t("unten"), w / 2, h * 0.71f, paint);
        paint.setTypeface(Ui.HEAD);
        paint.setColor(colors[3]);
        paint.setTextSize(24 * one);
        c.drawText(T.t("{0} von 20", there.size()), w / 2, h * 0.53f, paint);
        paint.setTypeface(null);
    }

    /** Die Übersicht als helles Bild, auch zum Ausdrucken. lines = je Zahn eine Zeile mit Name und Datum, durch Tabulator getrennt. */
    static Bitmap image(String title, String below, Set<Integer> there, double months, List<String> lines) {
        int w = 1080, view = 900, top = 190, high = 58, rows = (lines.size() + 1) / 2, h = top + view + (rows == 0 ? 40 : 60 + rows * high) + 70;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFFFFFFF);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int dark = 0xFF1B2140, grey = 0xFF6A7088;
        words(c, p, title, w / 2f, 86, 50, dark, Paint.Align.CENTER, w - 120, true);
        words(c, p, below, w / 2f, 142, 30, grey, Paint.Align.CENTER, w - 120, false);
        c.save();
        c.translate((w - view / 0.92f) / 2, top);
        paint(c, p, view / 0.92f, view, there, months, new float[90][], 2.6f, new int[] {0xFF2E9C86, 0xFFE4E7F1, 0xFFE0913A, dark, grey});
        c.restore();
        for (int i = 0; i < lines.size(); i++) {
            // Erst die linke Spalte von oben nach unten, dann die rechte.
            boolean right = i >= rows != T.rtl();
            float x = right ? w / 2f + 20 : 60, y = top + view + 90 + i % rows * high;
            String[] s = lines.get(i).split("\t");
            words(c, p, s[0], T.rtl() ? x + 440 : x, y, 25, dark, T.rtl() ? Paint.Align.RIGHT : Paint.Align.LEFT, 295, false);
            words(c, p, s[1], T.rtl() ? x : x + 440, y, 25, grey, T.rtl() ? Paint.Align.LEFT : Paint.Align.RIGHT, 140, false);
        }
        words(c, p, "Zwergentakt", w / 2f, h - 30, 22, grey, Paint.Align.CENTER, w, false);
        return b;
    }

    /** Was nicht in die Breite passt, wird kleiner. */
    private static void words(Canvas c, Paint p, String s, float x, float y, float size, int color, Paint.Align align, float wide, boolean bold) {
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(bold ? Ui.HEAD : null);
        p.setTextAlign(align);
        p.setColor(color);
        p.setTextSize(size);
        float is = p.measureText(s);
        if (is > wide) p.setTextSize(size * wide / is);
        c.drawText(s, x, y, p);
        p.setTypeface(null);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        int best = 0;
        double near = getWidth() * 0.09;
        for (int t = 0; t < at.length; t++) {
            if (at[t] == null) continue;
            double d = Math.hypot(at[t][0] - e.getX(), at[t][1] - e.getY());
            if (d < near) {
                near = d;
                best = t;
            }
        }
        if (best != 0) {
            performClick();
            tap.set(best);
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
