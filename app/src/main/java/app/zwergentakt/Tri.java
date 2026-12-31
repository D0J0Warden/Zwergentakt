package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Die Dreiecke im Kalender: Die Farbe sagt, für wen etwas ist, die Spitze, was es ist. */
final class Tri extends View {
    /** Spitze oben: Termin, unten: Schule und Kita, zur Seite: Schließtag. */
    static final int UP = 0, DOWN = 1, SIDE = 2;
    /** Hell genug für den dunklen Grund und untereinander gut zu unterscheiden. Gelb bleibt den Geburtstagen. */
    static final int[] COLORS = {0xFF4FC3F7, 0xFFFF8A65, 0xFF81C784, 0xFFF48FB1, 0xFFB39DDB, 0xFFE57373, 0xFF4DD0C4, 0xFFD4E157, 0xFF9FB4FF, 0xFFBC8F6F};
    /** Für alle zusammen. */
    static final int ALL = 0xFFEEF2FA;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, way;

    Tri(Context c, int color, int way) {
        super(c);
        this.color = color;
        this.way = way;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    static int way(Dates.Row r) {
        return r.kind.equals("Schließtage") ? SIDE : r.kind.isEmpty() ? UP : DOWN;
    }

    /** Ein Dreieck mit der Mitte x, y und der halben Seite s. */
    static void draw(Canvas c, Paint paint, float x, float y, float s, int color, int way) {
        Path p = new Path();
        if (way == SIDE) {
            float to = T.rtl() ? -s : s;
            p.moveTo(x - to, y - s);
            p.lineTo(x + to, y);
            p.lineTo(x - to, y + s);
        } else {
            float to = way == UP ? s : -s;
            p.moveTo(x - s, y + to);
            p.lineTo(x, y - to);
            p.lineTo(x + s, y + to);
        }
        p.close();
        paint.setColor(color);
        c.drawPath(p, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        draw(c, paint, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f, color, way);
    }
}
