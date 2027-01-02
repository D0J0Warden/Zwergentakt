package android.view;

import web.Js;

/** Helligkeit und Leisten gehören hier dem Betriebssystem. */
public class Window {
    private final View decor;
    private final WindowManager.LayoutParams params = new WindowManager.LayoutParams();

    public Window(View decor) {
        this.decor = decor;
    }

    public View getDecorView() {
        return decor;
    }

    public WindowManager.LayoutParams getAttributes() {
        return params;
    }

    /** Die echte Bildschirmhelligkeit ist vom Browser aus nicht zu ändern. Statt ihrer wird das Bild abgedunkelt, siehe app.css. */
    public void setAttributes(WindowManager.LayoutParams p) {
        if (p.screenBrightness >= 0) Js.css(decor.el, "--dim", String.valueOf(0.6 * (1 - Math.min(1, p.screenBrightness))));
    }

    public void addFlags(int f) {}

    public void clearFlags(int f) {}

    public void setFlags(int f, int mask) {}

    public void setStatusBarColor(int c) {}

    public void setNavigationBarColor(int c) {}

    public void setNavigationBarContrastEnforced(boolean on) {}

    public void setSoftInputMode(int m) {}

    public void setLayout(int w, int h) {}

    public void setBackgroundDrawable(android.graphics.drawable.Drawable d) {}
}
