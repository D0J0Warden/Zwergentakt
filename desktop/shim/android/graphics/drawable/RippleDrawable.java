package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.graphics.Canvas;

import org.teavm.jso.JSObject;

/** Die Welle beim Antippen macht das Stylesheet. */
public class RippleDrawable extends Drawable {
    private final Drawable d;

    public RippleDrawable(ColorStateList c, Drawable content, Drawable mask) {
        d = content;
    }

    public Drawable getDrawable(int i) {
        return d;
    }

    @Override
    public void style(JSObject el) {
        if (d != null) d.style(el);
    }

    @Override
    public void show(JSObject el) {
        if (d != null) d.show(el);
    }

    @Override
    public void draw(Canvas c) {
        if (d != null) d.draw(c);
    }
}
