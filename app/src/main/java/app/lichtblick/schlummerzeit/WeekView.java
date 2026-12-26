package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Sieben Tage als Streifen von 0 bis 24 Uhr, Schlaf ist eingefärbt. */
public class WeekView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<SleepMath.Sleep> sleeps;
    private final SleepMath.Settings settings;

    public WeekView(Context c, List<SleepMath.Sleep> sleeps, SleepMath.Settings settings) {
        super(c);
        this.sleeps = sleeps;
        this.settings = settings;
        setContentDescription(T.t("Schlaf der letzten sieben Tage"));
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 7 * 28 + 24));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float sp = getResources().getDisplayMetrics().scaledDensity;
        float left = 34 * d, right = getWidth() - 62 * d;
        ZoneId z = ZoneId.systemDefault();
        long now = System.currentTimeMillis();
        LocalDate today = Stats.today(sleeps, settings, now, z);
        // Wie der Bogen: Eine Zeile reicht von Morgen zu Morgen, so bleibt jede Nacht in einem Stück.
        int hour = settings.morning / 60;
        java.util.List<Stats.Day> days = Stats.days(sleeps, settings, now, z, today, 7);
        paint.setTextSize(13 * sp);
        for (int i = 0; i < 7; i++) {
            LocalDate day = today.minusDays(6 - i);
            long a = SleepMath.at(day, hour * 60, z);
            long b = SleepMath.at(day.plusDays(1), hour * 60, z);
            float top = i * 28 * d + 4 * d, bottom = top + 18 * d;
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setColor(i == 6 ? Ui.TEXT : Ui.DIM);
            c.drawText(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, T.locale()).replace(".", ""), 0, bottom - 4 * d, paint);
            paint.setColor(Ui.RAISED);
            c.drawRoundRect(left, top, right, bottom, 5 * d, 5 * d, paint);
            paint.setColor(Ui.SLEEP);
            for (SleepMath.Sleep s : sleeps) {
                long from = Math.max(s.start, a), to = Math.min(s.end == 0 ? now : s.end, b);
                if (to <= from) continue;
                float x = left + (right - left) * (from - a) / (b - a), y = left + (right - left) * (to - a) / (b - a);
                c.drawRoundRect(x, top, Math.max(y, x + 2 * d), bottom, 4 * d, 4 * d, paint);
            }
            long sum = days.get(i).night + days.get(i).naps;
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setColor(i == 6 ? Ui.TEXT : Ui.DIM);
            c.drawText(sum == 0 ? "–" : Ui.span(sum).replace(" Std", " h"), getWidth(), bottom - 4 * d, paint);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Ui.DIM);
        paint.setTextSize(12 * sp);
        for (int h = 0; h <= 24; h += 6) {
            c.drawText((hour + h - 1) % 24 + 1 + "", left + (right - left) * h / 24, 7 * 28 * d + 15 * d, paint);
        }
    }
}
