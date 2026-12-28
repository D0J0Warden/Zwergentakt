package android.graphics.drawable;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;

import org.teavm.jso.JSObject;

import web.Js;

public class BitmapDrawable extends Drawable {
    private final Bitmap b;
    private boolean smooth = true;

    public BitmapDrawable(Resources r, Bitmap b) {
        this.b = b;
    }

    public void setFilterBitmap(boolean on) {
        smooth = on;
    }

    @Override
    public void style(JSObject el) {
        show(el);
    }

    @Override
    public void show(JSObject el) {
        Js.set(el, "innerHTML", "");
        JSObject e = b.element();
        if (!smooth) Js.css(e, "image-rendering", "pixelated");
        Js.add(el, e, -1);
    }

    @Override
    public void draw(Canvas c) {
        c.drawBitmap(b, null, new RectF(left, top, right, bottom), null);
    }
}
