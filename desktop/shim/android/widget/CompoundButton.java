package android.widget;

import android.content.Context;

import org.teavm.jso.JSObject;

import web.Js;

public abstract class CompoundButton extends TextView {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(CompoundButton b, boolean on);
    }

    private final JSObject box;
    private OnCheckedChangeListener listener;

    CompoundButton(Context c) {
        super(c);
        Js.mark(el, "check", true);
        box = Js.make("input");
        Js.set(box, "type", "checkbox");
        Js.add(el, box, 0);
        Js.on(box, "click", e -> {
            stopOnly(e);
            changed();
        });
        Js.on(el, "click", e -> {
            setChecked(!isChecked());
        });
    }

    @org.teavm.jso.JSBody(params = "e", script = "e.stopPropagation();")
    private static native void stopOnly(JSObject e);

    private void changed() {
        if (listener != null) listener.onCheckedChanged(this, isChecked());
    }

    public boolean isChecked() {
        return Js.is(box, "checked");
    }

    public void setChecked(boolean on) {
        if (on == isChecked()) return;
        Js.set(box, "checked", on);
        changed();
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        listener = l;
    }

    public void setButtonTintList(android.content.res.ColorStateList l) {}

    @Override
    public void setContentDescription(CharSequence s) {
        Js.attr(box, "aria-label", s == null ? null : s.toString());
    }
}
