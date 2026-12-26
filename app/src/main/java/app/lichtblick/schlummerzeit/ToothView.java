package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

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
        float w = getWidth(), h = getHeight(), rx = w * 0.40f, ry = h * 0.40f;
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
                paint.setColor(on ? Ui.TEXT : Ui.RAISED);
                c.drawRoundRect(x - r, y - r, x + r, y + r, r * 0.7f, r * 0.7f, paint);
                if (!on && soon) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Ui.dp(getContext(), 2));
                    paint.setColor(Ui.ACCENT);
                    c.drawRoundRect(x - r, y - r, x + r, y + r, r * 0.7f, r * 0.7f, paint);
                }
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.DIM);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Ui.dp(getContext(), 14));
        c.drawText(T.t("oben"), w / 2, h * 0.32f, paint);
        c.drawText(T.t("unten"), w / 2, h * 0.71f, paint);
        paint.setTypeface(Ui.HEAD);
        paint.setColor(Ui.TEXT);
        paint.setTextSize(Ui.dp(getContext(), 24));
        c.drawText(T.t("{0} von 20", there.size()), w / 2, h * 0.53f, paint);
        paint.setTypeface(null);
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
