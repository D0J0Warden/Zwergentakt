package android.widget;

import android.content.Context;

/** Kommt nur unter Dialogen vor. */
public class Button extends TextView {
    public Button(Context c) {
        super(c);
        web.Js.mark(el, "action", true);
        setTextColor(0xFFFF9B7A);
        setGravity(android.view.Gravity.CENTER);
    }
}
