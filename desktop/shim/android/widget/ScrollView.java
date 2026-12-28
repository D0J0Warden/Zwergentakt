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

    public void setVerticalScrollBarEnabled(boolean on) {}

    public void smoothScrollTo(int x, int y) {
        web.Js.scroll(el, x, y, true);
    }
}
