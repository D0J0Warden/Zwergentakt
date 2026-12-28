package android.widget;

import android.content.Context;

public class HorizontalScrollView extends FrameLayout {
    public HorizontalScrollView(Context c) {
        super(c, "sideways");
    }

    @Override
    protected android.view.ViewGroup.LayoutParams usual() {
        return new LayoutParams(-2, -2);
    }

    public void setHorizontalScrollBarEnabled(boolean on) {}

    public void smoothScrollTo(int x, int y) {
        web.Js.scroll(el, x, y, true);
    }
}
