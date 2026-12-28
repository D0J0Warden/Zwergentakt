package android.text;

import android.text.style.ForegroundColorSpan;

import org.teavm.jso.JSObject;

import java.util.ArrayList;
import java.util.List;

import web.Css;
import web.Js;

/** Text mit farbigen Stellen. */
public class SpannableStringBuilder implements Editable {
    private final StringBuilder b = new StringBuilder();
    private final List<Object[]> spans = new ArrayList<>();

    public SpannableStringBuilder() {}

    public SpannableStringBuilder(CharSequence s) {
        b.append(s);
    }

    public SpannableStringBuilder append(CharSequence s) {
        b.append(s);
        return this;
    }

    public SpannableStringBuilder append(char c) {
        b.append(c);
        return this;
    }

    public void setSpan(Object what, int from, int to, int flags) {
        spans.add(new Object[] {what, from, to});
    }

    public void show(JSObject el) {
        Js.set(el, "textContent", "");
        for (int i = 0, next; i < b.length(); i = next) {
            next = b.length();
            Object[] now = null;
            for (Object[] s : spans) {
                if ((Integer) s[1] <= i && (Integer) s[2] > i) now = s;
                if ((Integer) s[1] > i) next = Math.min(next, (Integer) s[1]);
            }
            if (now != null) next = Math.min(next, (Integer) now[2]);
            JSObject e = Js.make("span");
            Js.set(e, "textContent", b.substring(i, next));
            if (now != null && now[0] instanceof ForegroundColorSpan) Js.css(e, "color", Css.color(((ForegroundColorSpan) now[0]).getForegroundColor()));
            Js.add(el, e, -1);
        }
    }

    @Override
    public int length() {
        return b.length();
    }

    @Override
    public char charAt(int i) {
        return b.charAt(i);
    }

    @Override
    public CharSequence subSequence(int a, int z) {
        return b.substring(a, z);
    }

    @Override
    public String toString() {
        return b.toString();
    }
}
