package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.List;

/** Perzentilenkurven als ruhiger Hintergrund, darauf die eigenen Messwerte. */
public class GrowthView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind, sex;
    /** {Alter in Monaten, Wert}. */
    private final List<double[]> own;
    private final double to;
    private double low, high;

    GrowthView(Context c, int kind, int sex, List<double[]> own, double age) {
        super(c);
        this.kind = kind;
        this.sex = sex;
        this.own = own;
        to = Math.min(60, Math.max(6, Math.ceil((age + 1.5) / 3) * 3));
        low = Growth.value(kind, sex, 0, Growth.Z[0]);
        high = Growth.value(kind, sex, to, Growth.Z[4]);
        for (double[] p : own) {
            low = Math.min(low, p[1]);
            high = Math.max(high, p[1]);
        }
        double pad = (high - low) * 0.05;
        low = Math.max(0, low - pad);
        high += pad;
        setContentDescription(T.t("Wachstumskurve. Die eigenen Werte stehen darunter als Liste."));
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 260));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, sp = getResources().getDisplayMetrics().scaledDensity;
        float left = 34 * d, right = getWidth() - 34 * d, top = 10 * d, bottom = getHeight() - 26 * d;
        paint.setTextSize(12 * sp);
        double span = high - low, step = span > 40 ? 10 : span > 16 ? 5 : span > 7 ? 2 : 1;
        for (double v = Math.ceil(low / step) * step; v <= high; v += step) {
            float y = y(v, top, bottom);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.RAISED);
            c.drawRect(left, y - d / 2, right, y + d / 2, paint);
            paint.setColor(Ui.DIM);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(Event.number(v), 0, y + 4 * d, paint);
        }
        int months = to <= 12 ? 2 : to <= 24 ? 4 : 12;
        paint.setTextAlign(Paint.Align.CENTER);
        for (int m = 0; m <= to; m += months) c.drawText(m + "", left + (float) (m / to) * (right - left), getHeight() - 6 * d, paint);
        for (int i = 0; i < Growth.Z.length; i++) {
            Path p = new Path();
            for (int k = 0; k <= 120; k++) {
                double m = to * k / 120;
                float x = left + (right - left) * k / 120, y = y(Growth.value(kind, sex, m, Growth.Z[i]), top, bottom);
                if (k == 0) p.moveTo(x, y);
                else p.lineTo(x, y);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(i == 2 ? 2 * d : 1.2f * d);
            paint.setColor(i == 2 ? 0xFF8C9ABB : 0xFF53617F);
            c.drawPath(p, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.DIM);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText("P" + Growth.LINES[i], right + 5 * d, y(Growth.value(kind, sex, to, Growth.Z[i]), top, bottom) + 4 * d, paint);
        }
        Path line = new Path();
        for (int i = 0; i < own.size(); i++) {
            float x = x(own.get(i)[0], left, right), y = y(own.get(i)[1], top, bottom);
            if (i == 0) line.moveTo(x, y);
            else line.lineTo(x, y);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        paint.setColor(Ui.ACCENT);
        c.drawPath(line, paint);
        paint.setStyle(Paint.Style.FILL);
        for (double[] p : own) {
            float x = x(p[0], left, right), y = y(p[1], top, bottom);
            paint.setColor(Ui.BG);
            c.drawCircle(x, y, 6.5f * d, paint);
            paint.setColor(Ui.ACCENT);
            c.drawCircle(x, y, 4.5f * d, paint);
        }
    }

    private float x(double month, float left, float right) {
        return left + (float) (month / to) * (right - left);
    }

    private float y(double v, float top, float bottom) {
        return bottom - (float) ((v - low) / (high - low)) * (bottom - top);
    }
}
