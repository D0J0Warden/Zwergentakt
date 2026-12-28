package android.widget;

import android.content.Context;
import android.view.View;

import web.Js;

public class NumberPicker extends View {
    public interface OnValueChangeListener {
        void onValueChange(NumberPicker p, int before, int now);
    }

    public interface Formatter {
        String format(int value);
    }

    private int min, max, value;
    private String[] names;

    public NumberPicker(Context c) {
        super(c, "input", false);
        Js.set(el, "type", "number");
        Js.mark(el, "number", true);
        Js.on(el, "change", e -> {
            value = Math.max(min, Math.min(max, (int) Js.num(el, "value")));
            Js.set(el, "value", value + "");
        });
        setValue(0);
    }

    @Override
    protected boolean input() {
        return true;
    }

    public void setMinValue(int v) {
        min = v;
        Js.set(el, "min", v + "");
        if (value < v) setValue(v);
    }

    public void setMaxValue(int v) {
        max = v;
        Js.set(el, "max", v + "");
    }

    public void setValue(int v) {
        value = v;
        Js.set(el, "value", v + "");
    }

    public int getValue() {
        return Math.max(min, Math.min(max, (int) Js.num(el, "value")));
    }

    public void setDisplayedValues(String[] s) {
        names = s;
    }

    public void setWrapSelectorWheel(boolean on) {}

    public void setFormatter(Formatter f) {}

    public void setOnValueChangedListener(OnValueChangeListener l) {
        Js.on(el, "input", e -> l.onValueChange(this, value, getValue()));
    }
}
