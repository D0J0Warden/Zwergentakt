package android.view;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

/** Eine Ansicht ist hier ein HTML-Element. Eigene Ansichten der App zeichnen in ein canvas darin. */
public class View {
    public static final int FOCUS_DOWN = 130;
    public static final int VISIBLE = 0, INVISIBLE = 4, GONE = 8, NO_ID = -1;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO = 2, OVER_SCROLL_NEVER = 2, ACCESSIBILITY_LIVE_REGION_POLITE = 1;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS = 4, IMPORTANT_FOR_ACCESSIBILITY_YES = 1;
    public static final int TEXT_ALIGNMENT_VIEW_START = 5, LAYOUT_DIRECTION_LTR = 0, LAYOUT_DIRECTION_RTL = 1, TEXT_DIRECTION_LTR = 3;
    public static final int SYSTEM_UI_FLAG_FULLSCREEN = 4, SYSTEM_UI_FLAG_HIDE_NAVIGATION = 2, SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 4096,
            SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN = 1024, SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION = 512, SYSTEM_UI_FLAG_LAYOUT_STABLE = 256;

    public interface OnClickListener {
        void onClick(View v);
    }

    public interface OnLongClickListener {
        boolean onLongClick(View v);
    }

    public interface OnTouchListener {
        boolean onTouch(View v, MotionEvent e);
    }

    public interface OnFocusChangeListener {
        void onFocusChange(View v, boolean on);
    }

    public interface OnApplyWindowInsetsListener {
        WindowInsets onApplyWindowInsets(View v, WindowInsets in);
    }

    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0, EXACTLY = 1 << 30, AT_MOST = 2 << 30;

        public static int getSize(int spec) {
            return spec & 0x3FFFFFFF;
        }

        public static int getMode(int spec) {
            return spec & ~0x3FFFFFFF;
        }

        public static int makeMeasureSpec(int size, int mode) {
            return size & 0x3FFFFFFF | mode;
        }
    }

    public final JSObject el;
    private final Context context;
    private final boolean custom;
    ViewGroup.LayoutParams params;
    ViewGroup parent;
    private JSObject canvas;
    private OnClickListener click;
    private int visibility, width, height, id = NO_ID;
    private boolean waiting;
    protected int left, top, right, bottom;
    private Object tag;
    protected Drawable background;

    public View(Context c) {
        this(c, "div", true);
    }

    protected View(Context c, String element, boolean custom) {
        context = c;
        this.custom = custom;
        el = Js.make(element);
        Js.mark(el, "v", true);
        if (!custom) return;
        Js.sized(el, this::measure);
        for (String s : new String[] {"pointerdown", "pointermove", "pointerup", "pointercancel"}) Js.on(el, s, this::touched);
    }

    // ---------------------------------------------------------------- Zeichnen

    private void measure() {
        width = (int) Js.num(el, "clientWidth");
        if (width <= 0) return;
        int fixed = params == null ? -2 : params.height;
        height = 0;
        onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), fixed > 0 ? MeasureSpec.makeMeasureSpec(fixed, MeasureSpec.EXACTLY) : 0);
        if (fixed == -2 && height > 0) Js.css(el, "height", height + "px");
        else height = (int) Js.num(el, "clientHeight");
        onSizeChanged(width, height, 0, 0);
        paint();
    }

    private void paint() {
        waiting = false;
        if (!custom || width <= 0) return;
        height = (int) Js.num(el, "clientHeight");
        if (height <= 0) return;
        if (canvas == null) {
            canvas = Js.make("canvas");
            Js.mark(canvas, "paint", true);
            Js.add(el, canvas, 0);
        }
        double r = Js.ratio();
        Js.set(canvas, "width", Math.round(width * r));
        Js.set(canvas, "height", Math.round(height * r));
        Canvas c = new Canvas(canvas);
        c.scale((float) r, (float) r);
        onDraw(c);
    }

    protected void onDraw(Canvas c) {}

    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h));
    }

    protected final void setMeasuredDimension(int w, int h) {
        height = h;
    }

    protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {}

    public void invalidate() {
        if (waiting || !custom) return;
        waiting = true;
        Js.later(this::paint, 0);
    }

    public void postInvalidate() {
        invalidate();
    }

    public void postInvalidateOnAnimation() {
        Js.later(this::invalidate, 16);
    }

    public void postInvalidateDelayed(long ms) {
        Js.later(this::invalidate, ms);
    }

    public void requestLayout() {
        if (parent != null) parent.place(this);
        if (custom) Js.later(this::measure, 0);
    }

    // ---------------------------------------------------------------- Berühren

    private boolean pressed;

    private void touched(JSObject e) {
        String type = Js.get(e, "type");
        int action = type.equals("pointerdown") ? 0 : type.equals("pointerup") ? 1 : type.equals("pointercancel") ? 3 : 2;
        if (action == 0) pressed = true;
        if (action == 0 && hold) Js.grab(el, e);
        if (!pressed) return;
        if (action == 1 || action == 3) pressed = false;
        MotionEvent m = new MotionEvent(action, (float) Js.num(e, "offsetX"), (float) Js.num(e, "offsetY"));
        if (touch == null || !touch.onTouch(this, m)) onTouchEvent(m);
    }

    private boolean hold;

    /** Der Rand gehört dieser Ansicht: Im Browser heißt das, dass ein Zug auch neben ihr weiterzählt und nichts anderes auslöst. */
    public void setSystemGestureExclusionRects(java.util.List<android.graphics.Rect> l) {
        hold = true;
        Js.css(el, "touch-action", "none");
    }

    private OnTouchListener touch;

    public void setOnTouchListener(OnTouchListener l) {
        touch = l;
    }

    public boolean onTouchEvent(MotionEvent e) {
        return false;
    }

    public boolean performClick() {
        if (click == null) return false;
        click.onClick(this);
        return true;
    }

    public void setOnClickListener(OnClickListener l) {
        click = l;
        Js.mark(el, "tap", l != null);
        if (l == null) Js.unclick(el);
        else {
            if (!input()) Js.attr(el, "role", "button");
            Js.click(el, e -> performClick());
        }
    }

    /** Eingabefelder behalten ihre eigene Rolle. */
    protected boolean input() {
        return false;
    }

    public void setOnLongClickListener(OnLongClickListener l) {
        Js.hold(el, e -> l.onLongClick(this));
    }

    public void setClickable(boolean on) {
        // Fängt Tipps nur ab. Aufleuchten darf so eine Fläche nicht, sie enthält oft die ganze Bedienung.
        if (on && click == null) Js.hush(el);
    }

    public boolean performHapticFeedback(int kind) {
        return false;
    }

    // ---------------------------------------------------------------- Aussehen

    public void setPadding(int l, int t, int r, int b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
        Js.css(el, "padding", t + "px " + r + "px " + b + "px " + l + "px");
    }

    public void setPaddingRelative(int s, int t, int e, int b) {
        left = s;
        top = t;
        right = e;
        bottom = b;
        Js.css(el, "padding", t + "px 0 " + b + "px 0");
        Js.css(el, "padding-inline", s + "px " + e + "px");
    }

    public int getPaddingLeft() {
        return left;
    }

    public int getPaddingTop() {
        return top;
    }

    public int getPaddingRight() {
        return right;
    }

    public int getPaddingBottom() {
        return bottom;
    }

    public void setBackgroundColor(int color) {
        Js.css(el, "background", Css.color(color));
    }

    public void setBackground(Drawable d) {
        background = d;
        if (d == null) Js.css(el, "background", "none");
        else d.style(el);
    }

    public void setBackgroundResource(int id) {
        setBackground(context.getDrawable(id));
    }

    public Drawable getBackground() {
        return background;
    }

    public void setAlpha(float a) {
        Js.css(el, "opacity", a + "");
    }

    public void setVisibility(int v) {
        visibility = v;
        Js.mark(el, "gone", v == GONE);
        Js.css(el, "visibility", v == INVISIBLE ? "hidden" : "");
    }

    public int getVisibility() {
        return visibility;
    }

    public void setMinimumHeight(int h) {
        Js.css(el, "min-height", h + "px");
    }

    public void setMinimumWidth(int w) {
        Js.css(el, "min-width", w + "px");
    }

    public void setClipToOutline(boolean on) {
        Js.css(el, "overflow", on ? "hidden" : "visible");
    }

    public void setRotation(float degrees) {
        Js.css(el, "rotate", degrees + "deg");
    }

    public void setTranslationX(float x) {
        Js.css(el, "translate", x == 0 ? "" : x + "px");
    }

    public int getLayoutDirection() {
        return Js.rtl(el) ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR;
    }

    public boolean isShown() {
        return getWidth() > 0;
    }

    /** Ein Fenster darüber zählt wie unter Android. */
    public boolean hasWindowFocus() {
        return Js.alone();
    }

    public void setElevation(float e) {}

    public void setKeepScreenOn(boolean on) {}

    public void setSystemUiVisibility(int flags) {}

    public void setFitsSystemWindows(boolean on) {}

    public void setOverScrollMode(int mode) {}

    public void setLayoutDirection(int d) {
        Js.attr(el, "dir", d == LAYOUT_DIRECTION_RTL ? "rtl" : "ltr");
    }

    public void setTextDirection(int d) {
        Js.attr(el, "dir", d == TEXT_DIRECTION_LTR ? "ltr" : "auto");
    }

    public void setSelected(boolean on) {
        Js.attr(el, "aria-pressed", on ? "true" : null);
    }

    public void setEnabled(boolean on) {
        Js.mark(el, "off", !on);
        Js.set(el, "disabled", !on);
    }

    public boolean isEnabled() {
        return !Js.is(el, "disabled");
    }

    // ---------------------------------------------------------------- Vorlesen

    private CharSequence description;

    public CharSequence getContentDescription() {
        return description;
    }

    public void setContentDescription(CharSequence s) {
        description = s;
        Js.attr(el, "aria-label", s == null ? null : s.toString());
    }

    public void setTooltipText(CharSequence s) {
        Js.attr(el, "title", s == null ? null : s.toString());
    }

    public void setImportantForAccessibility(int mode) {
        Js.attr(el, "aria-hidden", mode == IMPORTANT_FOR_ACCESSIBILITY_NO || mode == IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS ? "true" : null);
    }

    public void setAccessibilityHeading(boolean on) {
        Js.attr(el, "role", on ? "heading" : null);
    }

    public void setAccessibilityLiveRegion(int mode) {
        Js.attr(el, "aria-live", mode == 0 ? null : "polite");
    }

    public void announceForAccessibility(CharSequence s) {}

    // ---------------------------------------------------------------- Lage und Umgebung

    public final Context getContext() {
        return context;
    }

    public Resources getResources() {
        return context.getResources();
    }

    public ViewGroup.LayoutParams getLayoutParams() {
        return params;
    }

    public void setLayoutParams(ViewGroup.LayoutParams p) {
        params = p;
        if (parent != null) parent.place(this);
    }

    public final ViewParent getParent() {
        return parent;
    }

    public final int getWidth() {
        return (int) Js.num(el, "offsetWidth");
    }

    public final int getHeight() {
        return (int) Js.num(el, "offsetHeight");
    }

    public final int getMeasuredHeight() {
        return getHeight();
    }

    public final int getMeasuredWidth() {
        return getWidth();
    }

    public void getLocationInWindow(int[] p) {
        p[0] = (int) Js.place(el, "left");
        p[1] = (int) Js.place(el, "top");
    }

    public boolean hasOnClickListeners() {
        return click != null;
    }

    public final int getLeft() {
        return (int) Js.num(el, "offsetLeft");
    }

    public final int getTop() {
        return (int) Js.num(el, "offsetTop");
    }

    public final int getScrollX() {
        return (int) Js.num(el, "scrollLeft");
    }

    public final int getScrollY() {
        return (int) Js.num(el, "scrollTop");
    }

    public void scrollTo(int x, int y) {
        Js.scroll(el, x, y, false);
    }

    public boolean isAttachedToWindow() {
        return Js.is(el, "isConnected");
    }

    public android.os.IBinder getWindowToken() {
        return null;
    }

    public boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public boolean postDelayed(Runnable r, long ms) {
        Js.later(r::run, ms);
        return true;
    }

    public boolean removeCallbacks(Runnable r) {
        return true;
    }

    public boolean requestFocus() {
        Js.call(el, "focus");
        return true;
    }

    public void clearFocus() {
        Js.call(el, "blur");
    }

    public void setFocusable(boolean on) {}

    public void setFocusableInTouchMode(boolean on) {}

    public void setOnFocusChangeListener(OnFocusChangeListener l) {
        Js.on(el, "focus", e -> l.onFocusChange(this, true));
        Js.on(el, "blur", e -> l.onFocusChange(this, false));
    }

    /** Im Fenster gibt es keine Ränder von Kamera oder Navigationsleiste. */
    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener l) {}

    public void setTag(Object o) {
        tag = o;
    }

    public Object getTag() {
        return tag;
    }

    public void setId(int i) {
        id = i;
    }

    public int getId() {
        return id;
    }

    public interface OnLayoutChangeListener {
        void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob);
    }

    /** Im Browser ordnet CSS die Knöpfe an. */
    public void addOnLayoutChangeListener(OnLayoutChangeListener l) {
    }

    public void removeOnLayoutChangeListener(OnLayoutChangeListener l) {
    }

    public int getMinimumHeight() {
        return 0;
    }

    public View getRootView() {
        return this;
    }
}
