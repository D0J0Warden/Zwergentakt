package android.graphics.drawable;

import android.graphics.Canvas;

import org.teavm.jso.JSObject;

public abstract class Drawable {
    protected int left, top, right, bottom;
    protected int tint;

    /** Als Hintergrund eines Elements. */
    public abstract void style(JSObject el);

    /** Als Inhalt eines Elements. */
    public abstract void show(JSObject el);

    public abstract void draw(Canvas c);

    public void setBounds(int l, int t, int r, int b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
    }

    public void setTint(int color) {
        tint = color;
    }

    public void setAlpha(int a) {}

    public Drawable mutate() {
        return this;
    }

    public int getIntrinsicWidth() {
        return 24;
    }

    public int getIntrinsicHeight() {
        return 24;
    }
}
