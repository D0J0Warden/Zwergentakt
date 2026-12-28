package android.widget;

import android.content.Context;

public class ScrollView extends FrameLayout {
    public ScrollView(Context c) {
        super(c, "scroll");
    }

    @Override
    protected android.view.ViewGroup.LayoutParams usual() {
        return new LayoutParams(-1, -2);
    }

    public void setFillViewport(boolean on) {
        web.Js.mark(el, "fill", on);
    }

    /** Nur nach unten. */
    public boolean fullScroll(int direction) {
        web.Js.scroll(el, 0, 1 << 24, false);
        return true;
    }

    public void setVerticalScrollBarEnabled(boolean on) {}

    public void smoothScrollTo(int x, int y) {
        web.Js.scroll(el, x, y, true);
    }
}
