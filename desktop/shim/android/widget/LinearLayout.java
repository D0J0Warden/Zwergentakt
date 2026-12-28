package android.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

/** Zeile oder Spalte, abgebildet auf eine Flexbox. */
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0, VERTICAL = 1;
    private int orientation, gravity = Gravity.START | Gravity.TOP;

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public float weight;
        public int gravity = -1;

        public LayoutParams(int w, int h) {
            super(w, h);
        }

        public LayoutParams(int w, int h, float weight) {
            super(w, h);
            this.weight = weight;
        }
    }

    public LinearLayout(Context c) {
        super(c, "row");
        arrange();
    }

    @Override
    protected ViewGroup.LayoutParams usual() {
        return new LayoutParams(orientation == VERTICAL ? -1 : -2, -2);
    }

    public void setOrientation(int o) {
        orientation = o;
        Js.mark(el, "column", o == VERTICAL);
        arrange();
        placeAll();
    }

    public void setGravity(int g) {
        gravity = g;
        arrange();
        placeAll();
    }

    /** Die Gewichte ergeben sich hier aus den Kindern. */
    public void setWeightSum(float w) {}

    public void setBaselineAligned(boolean on) {}

    private void arrange() {
        boolean v = orientation == VERTICAL;
        String main = v ? Css.down(gravity) : Css.across(gravity), cross = v ? Css.across(gravity) : Css.down(gravity);
        Js.css(el, "justify-content", main.isEmpty() ? "flex-start" : main);
        Js.css(el, "align-items", cross.isEmpty() ? "flex-start" : cross);
    }

    @Override
    protected void place(View child) {
        super.place(child);
        if (!(child.getLayoutParams() instanceof LayoutParams)) return;
        LayoutParams p = (LayoutParams) child.getLayoutParams();
        JSObject e = child.el;
        boolean v = orientation == VERTICAL;
        int along = v ? p.height : p.width, across = v ? p.width : p.height;
        String size = v ? "height" : "width", other = v ? "width" : "height";
        if (p.weight > 0) {
            Js.css(e, "flex", p.weight + " 1 " + (along == -2 ? "auto" : "0px"));
            Js.css(e, size, "auto");
        } else if (along == -1) {
            Js.css(e, "flex", "1 1 100%");
            Js.css(e, size, "auto");
        } else if (along == -2) {
            Js.css(e, "flex", v ? "0 0 auto" : "0 1 auto");
            Js.css(e, size, "auto");
        } else {
            Js.css(e, "flex", "0 0 " + along + "px");
            Js.css(e, size, along + "px");
        }
        String self = p.gravity < 0 ? "" : v ? Css.across(p.gravity) : Css.down(p.gravity);
        Js.css(e, "align-self", across == -1 ? "stretch" : self.isEmpty() ? "auto" : self);
        Js.css(e, other, across >= 0 ? across + "px" : "auto");
    }
}
