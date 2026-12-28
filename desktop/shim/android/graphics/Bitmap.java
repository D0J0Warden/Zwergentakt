package android.graphics;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int32Array;

import java.io.IOException;
import java.io.OutputStream;

import web.Js;

/** Entweder ein canvas oder ein noch unverändertes Foto (img). */
public class Bitmap {
    public enum Config {
        ARGB_8888, RGB_565
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP
    }

    private final JSObject element;
    private final boolean canvas;
    private final int width, height;

    private Bitmap(JSObject element, boolean canvas, int width, int height) {
        this.element = element;
        this.canvas = canvas;
        this.width = width;
        this.height = height;
    }

    public static Bitmap createBitmap(int w, int h, Config c) {
        JSObject e = Js.make("canvas");
        Js.set(e, "width", w);
        Js.set(e, "height", h);
        return new Bitmap(e, true, w, h);
    }

    @JSBody(params = {"e", "p", "w", "h"}, script = "var c = e.getContext('2d'), d = c.createImageData(w, h), t = d.data; for (var i = 0; i < p.length; i++) { var x = p[i]; t[4 * i] = x >> 16 & 255; t[4 * i + 1] = x >> 8 & 255; t[4 * i + 2] = x & 255; t[4 * i + 3] = x >>> 24; } c.putImageData(d, 0, 0);")
    private static native void fill(JSObject e, Int32Array p, int w, int h);

    public static Bitmap createBitmap(int[] pixels, int w, int h, Config c) {
        Bitmap b = createBitmap(w, h, c);
        Int32Array a = new Int32Array(pixels.length);
        for (int i = 0; i < pixels.length; i++) a.set(i, pixels[i]);
        fill(b.element, a, w, h);
        return b;
    }

    public static Bitmap createBitmap(Bitmap s, int x, int y, int w, int h, Matrix m, boolean smooth) {
        int turn = Math.floorMod(Math.round(m.turn), 360), sw = Math.max(1, Math.round(w * m.scale)), sh = Math.max(1, Math.round(h * m.scale));
        boolean side = turn == 90 || turn == 270;
        Bitmap b = createBitmap(side ? sh : sw, side ? sw : sh, null);
        Canvas c = new Canvas(b);
        c.translate(b.width / 2f, b.height / 2f);
        c.rotate(turn);
        c.drawBitmap(s, new Rect(x, y, x + w, y + h), new RectF(-sw / 2f, -sh / 2f, sw / 2f, sh / 2f), null);
        return b;
    }

    public static Bitmap createScaledBitmap(Bitmap s, int w, int h, boolean smooth) {
        Bitmap b = createBitmap(w, h, null);
        new Canvas(b).drawBitmap(s, null, new RectF(0, 0, w, h), null);
        return b;
    }

    /** Foto aus einer Datei, die Größe ist durch sample geteilt. */
    static Bitmap photo(JSObject img, int w, int h, int sample) {
        return new Bitmap(img, false, Math.max(1, w / sample), Math.max(1, h / sample));
    }

    JSObject canvas() {
        if (!canvas) throw new IllegalStateException("nur zum Ansehen");
        return element;
    }

    /** Zum Anzeigen, auch mehrfach. */
    public JSObject element() {
        return element;
    }

    int sourceWidth() {
        return canvas ? width : (int) Math.max(1, Js.num(element, "naturalWidth"));
    }

    int sourceHeight() {
        return canvas ? height : (int) Math.max(1, Js.num(element, "naturalHeight"));
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void recycle() {}

    public boolean isRecycled() {
        return false;
    }

    @JSBody(params = {"e", "x", "y", "w", "h"}, script = "var d = e.getContext('2d').getImageData(x, y, w, h).data, p = new Int32Array(w * h); for (var i = 0; i < p.length; i++) p[i] = d[4 * i + 3] << 24 | d[4 * i] << 16 | d[4 * i + 1] << 8 | d[4 * i + 2]; return p;")
    private static native Int32Array pixels(JSObject e, int x, int y, int w, int h);

    private Bitmap drawn() {
        if (canvas) return this;
        Bitmap b = createBitmap(width, height, null);
        new Canvas(b).drawBitmap(this, null, new RectF(0, 0, width, height), null);
        return b;
    }

    public void getPixels(int[] to, int offset, int stride, int x, int y, int w, int h) {
        Int32Array p = pixels(drawn().element, x, y, w, h);
        for (int r = 0; r < h; r++) for (int i = 0; i < w; i++) to[offset + r * stride + i] = p.get(r * w + i);
    }

    @JSBody(params = {"e", "type", "quality"}, script = "return e.toDataURL(type, quality);")
    private static native String encode(JSObject e, String type, double quality);

    public byte[] encoded(boolean jpeg, int quality) {
        String s = encode(drawn().element, jpeg ? "image/jpeg" : "image/png", quality / 100.0);
        return java.util.Base64.getDecoder().decode(s.substring(s.indexOf(',') + 1));
    }

    public boolean compress(CompressFormat f, int quality, OutputStream out) {
        try {
            out.write(encoded(f == CompressFormat.JPEG, quality));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @JSBody(params = {"img", "h"}, script = "if (img.complete) h(); else { img.onload = h; img.onerror = h; }")
    private static native void loaded(JSObject img, Js.Call h);

    /** Wartet, bis das Foto gelesen ist. Nur in einem Thread. */
    @Async
    static native Integer wait(JSObject img);

    private static void wait(JSObject img, AsyncCallback<Integer> done) {
        loaded(img, () -> done.complete(0));
    }
}
