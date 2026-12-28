package android.graphics;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

public class Path {
    public enum Direction {
        CW, CCW
    }

    JSObject path = make();

    @JSBody(script = "return new Path2D();")
    private static native JSObject make();

    @JSBody(params = {"p", "x", "y"}, script = "p.moveTo(x, y);")
    private static native void move(JSObject p, float x, float y);

    @JSBody(params = {"p", "x", "y"}, script = "p.lineTo(x, y);")
    private static native void line(JSObject p, float x, float y);

    @JSBody(params = "p", script = "p.closePath();")
    private static native void close(JSObject p);

    @JSBody(params = {"p", "x", "y", "w", "h", "a", "b", "c", "d"}, script = "p.roundRect(x, y, w, h, [a, b, c, d]);")
    private static native void round(JSObject p, float x, float y, float w, float h, float a, float b, float c, float d);

    public void reset() {
        path = make();
    }

    public void moveTo(float x, float y) {
        move(path, x, y);
    }

    public void lineTo(float x, float y) {
        line(path, x, y);
    }

    public void close() {
        close(path);
    }

    /** radii: je Ecke zwei gleiche Werte, links oben beginnend im Uhrzeigersinn. */
    public void addRoundRect(float l, float t, float r, float b, float[] radii, Direction d) {
        round(path, l, t, r - l, b - t, radii[0], radii[2], radii[4], radii[6]);
    }

    public void addRoundRect(RectF r, float x, float y, Direction d) {
        round(path, r.left, r.top, r.width(), r.height(), x, x, x, x);
    }
}
