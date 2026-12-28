package android.graphics.drawable;

import android.graphics.Canvas;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

/** Ein Symbol aus res/drawable, beim Bauen nach SVG umgewandelt (icons.js). */
public class Vector extends Drawable {
    private final String name;

    public Vector(String name) {
        this.name = name;
    }

    @JSBody(params = {"el", "name"}, script = "el.innerHTML = icons[name].svg;")
    private static native void put(JSObject el, String name);

    @JSBody(params = {"c", "name", "x", "y", "w", "h", "tint"}, script = "var i = icons[name], s = Math.min(w / i.w, h / i.h); c.save(); c.translate(x + (w - i.w * s) / 2, y + (h - i.h * s) / 2); c.scale(s, s); c.translate(-i.x, -i.y);"
            + "i.paths.forEach(function(p) { var q = new Path2D(p.d); c.globalAlpha = p.a; if (p.f) { c.fillStyle = tint || p.f; c.fill(q, p.r); } if (p.s) { c.strokeStyle = tint || p.s; c.lineWidth = p.w; c.lineCap = p.c; c.lineJoin = 'round'; c.stroke(q); } }); c.restore();")
    private static native void paint(JSObject c, String name, int x, int y, int w, int h, String tint);

    @Override
    public void style(JSObject el) {
        show(el);
    }

    @Override
    public void show(JSObject el) {
        put(el, name);
        if (tint != 0) {
            Js.css(el, "--tint", Css.color(tint));
            Js.mark(el, "tinted", true);
        }
    }

    @Override
    public void draw(Canvas c) {
        paint(c.context(), name, left, top, right - left, bottom - top, tint == 0 ? "" : Css.color(tint));
    }
}
