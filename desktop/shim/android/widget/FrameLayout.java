package android.widget;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import web.Css;
import web.Js;

/** Kinder liegen übereinander, abgebildet auf ein Raster mit einer Zelle. */
public class FrameLayout extends ViewGroup {
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public int gravity;

        public LayoutParams(int w, int h) {
            super(w, h);
        }

        public LayoutParams(int w, int h, int gravity) {
            super(w, h);
            this.gravity = gravity;
        }
    }

    public FrameLayout(Context c) {
        this(c, "stack");
    }

    FrameLayout(Context c, String style) {
        super(c, style);
    }

    @Override
    protected ViewGroup.LayoutParams usual() {
        return new LayoutParams(-1, -1);
    }

    @Override
    protected void place(View child) {
        super.place(child);
        ViewGroup.LayoutParams p = child.getLayoutParams();
        int g = p instanceof LayoutParams ? ((LayoutParams) p).gravity : 0;
        String x = Css.across(g), y = Css.down(g);
        Js.css(child.el, "justify-self", p.width == -1 ? "stretch" : x.isEmpty() ? "start" : x.replace("flex-", ""));
        Js.css(child.el, "align-self", p.height == -1 ? "stretch" : y.isEmpty() ? "start" : y.replace("flex-", ""));
        Js.css(child.el, "width", p.width >= 0 ? p.width + "px" : "auto");
        Js.css(child.el, "height", p.height >= 0 ? p.height + "px" : "auto");
        // Wie unter Android wird eine Rollfläche nie höher als ihr Platz, sonst ragt sie hinaus und lässt sich nicht rollen.
        if (child instanceof ScrollView && p.height == -2 && p instanceof LayoutParams) Js.css(child.el, "max-height", "calc(100% - " + (((LayoutParams) p).topMargin + ((LayoutParams) p).bottomMargin) + "px)");
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {}
}
