package android.view;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import web.Js;

/** Behälter für Ansichten. Wie die Kinder liegen, entscheidet place. */
public abstract class ViewGroup extends View implements ViewParent {
    protected final List<View> children = new ArrayList<>();

    public static class LayoutParams {
        public static final int MATCH_PARENT = -1, WRAP_CONTENT = -2, FILL_PARENT = -1;
        public int width, height;

        public LayoutParams(int w, int h) {
            width = w;
            height = h;
        }
    }

    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin, topMargin, rightMargin, bottomMargin;
        /** Abstände am Anfang und Ende der Zeile, richten sich nach der Schreibrichtung. */
        private int start, end;
        /** Ansicht, zu der die Angaben gehören. Android liest sie erst beim Anordnen, hier wirken sie sofort. */
        private View of;

        private void changed() {
            if (of != null && of.parent != null) of.parent.place(of);
        }

        public MarginLayoutParams(int w, int h) {
            super(w, h);
        }

        public void setMargins(int l, int t, int r, int b) {
            leftMargin = l;
            topMargin = t;
            rightMargin = r;
            bottomMargin = b;
            changed();
        }

        public void setMarginStart(int m) {
            start = m;
            changed();
        }

        public void setMarginEnd(int m) {
            end = m;
            changed();
        }

        public int getMarginStart() {
            return start;
        }

        public int getMarginEnd() {
            return end;
        }
    }

    protected ViewGroup(Context c, String style) {
        super(c, "div", false);
        Js.mark(el, style, true);
    }

    protected abstract LayoutParams usual();

    /** Überträgt Größe und Lage eines Kindes auf sein Element. */
    protected void place(View child) {
        ViewGroup.LayoutParams p = child.getLayoutParams();
        if (!(p instanceof MarginLayoutParams)) return;
        MarginLayoutParams m = (MarginLayoutParams) p;
        m.of = child;
        Js.css(child.el, "margin", m.topMargin + "px " + m.rightMargin + "px " + m.bottomMargin + "px " + m.leftMargin + "px");
        if (m.start != 0) Js.css(child.el, "margin-inline-start", m.start + "px");
        if (m.end != 0) Js.css(child.el, "margin-inline-end", m.end + "px");
    }

    protected void placeAll() {
        for (View v : children) place(v);
    }

    public void addView(View v) {
        addView(v, -1, v.params == null ? usual() : v.params);
    }

    public void addView(View v, int index) {
        addView(v, index, v.params == null ? usual() : v.params);
    }

    public void addView(View v, LayoutParams p) {
        addView(v, -1, p);
    }

    public void addView(View v, int width, int height) {
        LayoutParams p = usual();
        p.width = width;
        p.height = height;
        addView(v, -1, p);
    }

    public void addView(View v, int index, LayoutParams p) {
        if (v.parent != null) throw new IllegalStateException("Ansicht hat schon einen Behälter");
        v.parent = this;
        v.params = p;
        children.add(index < 0 ? children.size() : index, v);
        place(v);
        Js.add(el, v.el, index);
    }

    public void removeView(View v) {
        if (!children.remove(v)) return;
        v.parent = null;
        Js.remove(v.el);
    }

    public void removeViewAt(int i) {
        removeView(children.get(i));
    }

    public void removeAllViews() {
        for (View v : children) {
            v.parent = null;
            Js.remove(v.el);
        }
        children.clear();
    }

    public View getChildAt(int i) {
        return i < 0 || i >= children.size() ? null : children.get(i);
    }

    public int getChildCount() {
        return children.size();
    }

    public int indexOfChild(View v) {
        return children.indexOf(v);
    }

    public void setClipToPadding(boolean on) {}

    public void setClipChildren(boolean on) {}
}
