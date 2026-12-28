package android.widget;

import android.content.Context;

import org.teavm.jso.JSObject;

import web.Js;

public class Toast {
    public static final int LENGTH_SHORT = 0, LENGTH_LONG = 1;
    private static JSObject last;
    private final String text;
    private final int ms;

    private Toast(String text, int ms) {
        this.text = text;
        this.ms = ms;
    }

    public static Toast makeText(Context c, CharSequence s, int length) {
        return new Toast(s.toString(), length == LENGTH_LONG ? 5000 : 2500);
    }

    public void show() {
        if (last != null) Js.remove(last);
        JSObject e = Js.make("div");
        Js.mark(e, "toast", true);
        Js.attr(e, "role", "status");
        Js.set(e, "textContent", text);
        Js.add(Js.body(), e, -1);
        last = e;
        Js.later(() -> Js.remove(e), ms);
    }
}
