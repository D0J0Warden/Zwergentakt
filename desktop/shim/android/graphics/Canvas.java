package android.graphics;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

public class Canvas {
    private final JSObject c;
    private int depth;

    /** element ist ein canvas. */
    public Canvas(JSObject element) {
        c = context(element);
    }

    public Canvas(Bitmap b) {
        this(b.canvas());
    }

    @JSBody(params = "e", script = "return e.getContext('2d', {willReadFrequently: false});")
    private static native JSObject context(JSObject e);

    private void ink(Paint p) {
        String color = Css.color(p.color);
        Js.set(c, "fillStyle", color);
        Js.set(c, "strokeStyle", color);
        Js.set(c, "lineWidth", Math.max(p.stroke, 0.5));
        Js.set(c, "lineCap", p.cap == Paint.Cap.ROUND ? "round" : p.cap == Paint.Cap.SQUARE ? "square" : "butt");
        Js.set(c, "lineJoin", "round");
    }

    public JSObject context() {
        return c;
    }

    public int save() {
        Js.call(c, "save");
        return ++depth;
    }

    public void restore() {
        Js.call(c, "restore");
        depth--;
    }

    public void restoreToCount(int n) {
        while (depth >= n) restore();
    }

    @JSBody(params = {"c", "x", "y"}, script = "c.translate(x, y);")
    private static native void translate(JSObject c, float x, float y);

    public void translate(float x, float y) {
        translate(c, x, y);
    }

    @JSBody(params = {"c", "x", "y"}, script = "c.scale(x, y);")
    private static native void scale(JSObject c, float x, float y);

    public void scale(float x, float y) {
        scale(c, x, y);
    }

    @JSBody(params = {"c", "a"}, script = "c.rotate(a * Math.PI / 180);")
    private static native void rotate(JSObject c, float a);

    public void rotate(float degrees) {
        rotate(c, degrees);
    }

    public void rotate(float degrees, float x, float y) {
        translate(x, y);
        rotate(degrees);
        translate(-x, -y);
    }

    @JSBody(params = {"c", "x", "y", "w", "h"}, script = "c.beginPath(); c.rect(x, y, w, h); c.clip();")
    private static native void clip(JSObject c, float x, float y, float w, float h);

    public boolean clipRect(float l, float t, float r, float b) {
        clip(c, l, t, r - l, b - t);
        return true;
    }

    public boolean clipRect(int l, int t, int r, int b) {
        return clipRect((float) l, t, r, b);
    }

    @JSBody(params = {"c", "p"}, script = "c.clip(p);")
    private static native void clip(JSObject c, JSObject p);

    public boolean clipPath(Path p) {
        clip(c, p.path);
        return true;
    }

    @JSBody(params = {"c", "color"}, script = "c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.fillStyle = color; c.fillRect(0, 0, c.canvas.width, c.canvas.height); c.restore();")
    private static native void flood(JSObject c, String color);

    public void drawColor(int color) {
        flood(c, Css.color(color));
    }

    @JSBody(params = {"c", "p", "fill"}, script = "if (fill) c.fill(p); else c.stroke(p);")
    private static native void path(JSObject c, JSObject p, boolean fill);

    public void drawPath(Path p, Paint q) {
        ink(q);
        path(c, p.path, q.style != Paint.Style.STROKE);
    }

    @JSBody(params = {"c", "x", "y", "w", "h", "fill"}, script = "if (fill) c.fillRect(x, y, w, h); else c.strokeRect(x, y, w, h);")
    private static native void rect(JSObject c, float x, float y, float w, float h, boolean fill);

    public void drawRect(float l, float t, float r, float b, Paint p) {
        ink(p);
        rect(c, l, t, r - l, b - t, p.style != Paint.Style.STROKE);
    }

    public void drawRect(RectF r, Paint p) {
        drawRect(r.left, r.top, r.right, r.bottom, p);
    }

    @JSBody(params = {"c", "x", "y", "w", "h", "r", "fill"}, script = "c.beginPath(); c.roundRect(x, y, Math.max(0, w), Math.max(0, h), Math.max(0, Math.min(r, w / 2, h / 2))); if (fill) c.fill(); else c.stroke();")
    private static native void round(JSObject c, float x, float y, float w, float h, float r, boolean fill);

    public void drawRoundRect(float l, float t, float r, float b, float rx, float ry, Paint p) {
        ink(p);
        round(c, l, t, r - l, b - t, rx, p.style != Paint.Style.STROKE);
    }

    public void drawRoundRect(RectF r, float rx, float ry, Paint p) {
        drawRoundRect(r.left, r.top, r.right, r.bottom, rx, ry, p);
    }

    @JSBody(params = {"c", "x", "y", "r", "fill"}, script = "c.beginPath(); c.arc(x, y, Math.max(0, r), 0, 2 * Math.PI); if (fill) c.fill(); else c.stroke();")
    private static native void circle(JSObject c, float x, float y, float r, boolean fill);

    public void drawCircle(float x, float y, float r, Paint p) {
        ink(p);
        circle(c, x, y, r, p.style != Paint.Style.STROKE);
    }

    @JSBody(params = {"c", "x", "y", "rx", "ry", "from", "sweep", "fill"}, script = "c.beginPath(); c.ellipse(x, y, rx, ry, 0, from * Math.PI / 180, (from + sweep) * Math.PI / 180, sweep < 0); if (fill) c.fill(); else c.stroke();")
    private static native void arc(JSObject c, float x, float y, float rx, float ry, float from, float sweep, boolean fill);

    public void drawArc(RectF r, float from, float sweep, boolean center, Paint p) {
        ink(p);
        arc(c, r.centerX(), r.centerY(), r.width() / 2, r.height() / 2, from, sweep, p.style != Paint.Style.STROKE);
    }

    public void drawArc(float l, float t, float r, float b, float from, float sweep, boolean center, Paint p) {
        drawArc(new RectF(l, t, r, b), from, sweep, center, p);
    }

    @JSBody(params = {"c", "a", "b", "x", "y"}, script = "c.beginPath(); c.moveTo(a, b); c.lineTo(x, y); c.stroke();")
    private static native void line(JSObject c, float a, float b, float x, float y);

    public void drawLine(float a, float b, float x, float y, Paint p) {
        ink(p);
        line(c, a, b, x, y);
    }

    @JSBody(params = {"c", "s", "x", "y", "font", "align"}, script = "c.font = font; c.textAlign = align; c.textBaseline = 'alphabetic'; var m = /[A-Za-z\\u00c0-\\u08ff]/.exec(s); c.direction = m && /[\\u0590-\\u08ff]/.test(m[0]) ? 'rtl' : 'ltr'; c.fillText(s, x, y);")
    private static native void text(JSObject c, String s, float x, float y, String font, String align);

    public void drawText(String s, float x, float y, Paint p) {
        ink(p);
        text(c, s, x, y, p.font(), p.align == Paint.Align.CENTER ? "center" : p.align == Paint.Align.RIGHT ? "right" : "left");
    }

    @JSBody(params = {"c", "i", "a", "b", "w", "h", "x", "y", "u", "v"}, script = "c.imageSmoothingQuality = 'high'; try { c.drawImage(i, a, b, w, h, x, y, u, v); } catch (e) {}")
    private static native void image(JSObject c, JSObject i, float a, float b, float w, float h, float x, float y, float u, float v);

    public void drawBitmap(Bitmap b, float x, float y, Paint p) {
        image(c, b.element(), 0, 0, b.sourceWidth(), b.sourceHeight(), x, y, b.getWidth(), b.getHeight());
    }

    public void drawBitmap(Bitmap b, Rect from, RectF to, Paint p) {
        float k = b.sourceWidth() / (float) b.getWidth();
        if (from == null) from = new Rect(0, 0, b.getWidth(), b.getHeight());
        image(c, b.element(), from.left * k, from.top * k, from.width() * k, from.height() * k, to.left, to.top, to.width(), to.height());
    }
}
