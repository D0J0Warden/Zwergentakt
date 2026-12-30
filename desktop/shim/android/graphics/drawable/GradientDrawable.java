package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Paint;

import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

/** Einfarbige Fläche mit runden Ecken und Rand. */
public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0, OVAL = 1;
    private int color, line, lineColor, shape;
    private float radius;
    private float[] radii;

    public void setColor(int c) {
        color = c;
    }

    public enum Orientation {
        LEFT_RIGHT
    }

    private int[] colors;

    public void setOrientation(Orientation o) {}

    /** Verlauf von links nach rechts. */
    public void setColors(int[] c) {
        colors = c;
    }

    public void setCornerRadius(float r) {
        radius = r;
    }

    public void setCornerRadii(float[] r) {
        radii = r;
    }

    public void setShape(int s) {
        shape = s;
    }

    public void setStroke(int w, int c) {
        line = w;
        lineColor = c;
    }

    @Override
    public void style(JSObject el) {
        StringBuilder b = new StringBuilder();
        if (colors != null) for (int c : colors) b.append(',').append(Css.color(c));
        Js.css(el, "background", colors == null ? Css.color(color) : "linear-gradient(to right" + b + ")");
        Js.css(el, "border-radius", shape == OVAL ? "50%" : radii != null ? radii[0] + "px " + radii[2] + "px " + radii[4] + "px " + radii[6] + "px" : radius + "px");
        Js.css(el, "box-shadow", line == 0 ? "none" : "inset 0 0 0 " + line + "px " + Css.color(lineColor));
    }

    @Override
    public void show(JSObject el) {
        style(el);
    }

    @Override
    public void draw(Canvas c) {
        Paint p = new Paint();
        p.setColor(color);
        c.drawRoundRect(left, top, right, bottom, radius, radius, p);
    }
}
