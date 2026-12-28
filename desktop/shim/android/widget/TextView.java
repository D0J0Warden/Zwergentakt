package android.widget;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;

import org.teavm.jso.JSObject;

import web.Css;
import web.Js;

/** Text in einem inneren Element, damit er sich in Knöpfen auch senkrecht ausrichten lässt. */
public class TextView extends View {
    public interface OnEditorActionListener {
        boolean onEditorAction(TextView v, int action, android.view.KeyEvent e);
    }

    protected final JSObject inner;
    private CharSequence text = "";
    private int flags, lines;

    public TextView(Context c) {
        super(c, "div", false);
        Js.mark(el, "text", true);
        inner = Js.make("span");
        Js.add(el, inner, -1);
        setTextSize(14);
    }

    /** Für Eingaben: Der Text steht im Element selbst. */
    TextView(Context c, String element) {
        super(c, element, false);
        inner = el;
        setTextSize(16);
    }

    public void setText(CharSequence s) {
        text = s == null ? "" : s;
        if (text instanceof SpannableStringBuilder) ((SpannableStringBuilder) text).show(inner);
        else Js.set(inner, "textContent", text.toString());
    }

    public void setText(int id) {
        setText(getContext().getString(id));
    }

    public CharSequence getText() {
        return text;
    }

    public int length() {
        return getText().length();
    }

    public void setTextSize(float sp) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    }

    public void setTextSize(int unit, float size) {
        Js.css(el, "font-size", (unit == TypedValue.COMPLEX_UNIT_SP ? size * getResources().getConfiguration().fontScale : size) + "px");
    }

    public void setTextColor(int color) {
        Js.css(el, "color", Css.color(color));
    }

    public void setTypeface(Typeface t) {
        if (t != null) Js.css(el, "font-family", t.css());
    }

    public void setTypeface(Typeface t, int style) {
        setTypeface(t);
        Js.css(el, "font-weight", (style & Typeface.BOLD) != 0 ? "700" : "400");
    }

    public void setGravity(int g) {
        Js.css(inner, "text-align", (g & 7) == 3 && (g & Gravity.RELATIVE_LAYOUT_DIRECTION) == 0 ? "left" : Css.align(g));
        String y = Css.down(g);
        Js.css(el, "justify-content", y.isEmpty() ? "flex-start" : y);
    }

    public void setTextAlignment(int a) {}

    public void setMinHeight(int h) {
        Js.css(el, "min-height", h + "px");
    }

    public void setMinWidth(int w) {
        Js.css(el, "min-width", w + "px");
    }

    public void setMinimumWidth(int w) {
        setMinWidth(w);
    }

    public void setHeight(int h) {
        Js.css(el, "height", h + "px");
    }

    public void setMaxLines(int n) {
        lines = n;
        Js.mark(inner, "clamp", true);
        Js.css(inner, "-webkit-line-clamp", n + "");
    }

    public void setLines(int n) {
        setMaxLines(n);
    }

    public void setMinLines(int n) {
        Js.css(inner, "min-height", n * 1.36 + "em");
    }

    public void setSingleLine() {
        setMaxLines(1);
    }

    public void setSingleLine(boolean on) {
        if (on) setMaxLines(1);
    }

    public void setEllipsize(TextUtils.TruncateAt where) {}

    public void setLineSpacing(float add, float times) {
        Js.css(inner, "line-height", 1.36 * times + "");
    }

    public void setLetterSpacing(float em) {
        Js.css(inner, "letter-spacing", em + "em");
    }

    public void setIncludeFontPadding(boolean on) {
        if (!on) Js.css(inner, "line-height", "1.17");
    }

    public void setPaintFlags(int f) {
        flags = f;
        Js.css(inner, "text-decoration", (f & Paint.STRIKE_THRU_TEXT_FLAG) != 0 ? "line-through" : (f & Paint.UNDERLINE_TEXT_FLAG) != 0 ? "underline" : "none");
    }

    public int getPaintFlags() {
        return flags;
    }

    public void setTextIsSelectable(boolean on) {
        Js.css(el, "user-select", on ? "text" : "none");
    }

    public void setAllCaps(boolean on) {}

    public void setFontFeatureSettings(String s) {}

    public void setCompoundDrawablePadding(int p) {}

    public void setMovementMethod(android.text.method.MovementMethod m) {}

    public void setAutoSizeTextTypeWithDefaults(int t) {}
}
