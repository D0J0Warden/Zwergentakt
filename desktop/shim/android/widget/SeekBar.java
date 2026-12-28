package android.widget;

import android.content.Context;
import android.view.View;

import web.Js;

public class SeekBar extends View {
    public interface OnSeekBarChangeListener {
        void onProgressChanged(SeekBar s, int value, boolean user);

        void onStartTrackingTouch(SeekBar s);

        void onStopTrackingTouch(SeekBar s);
    }

    public SeekBar(Context c) {
        super(c, "input", false);
        Js.set(el, "type", "range");
        Js.set(el, "value", "0");
        Js.mark(el, "seek", true);
    }

    @Override
    protected boolean input() {
        return true;
    }

    public void setMax(int m) {
        Js.set(el, "max", m + "");
    }

    public void setMin(int m) {
        Js.set(el, "min", m + "");
    }

    public void setProgress(int p) {
        Js.set(el, "value", p + "");
    }

    public int getProgress() {
        return (int) Js.num(el, "value");
    }

    public void setOnSeekBarChangeListener(OnSeekBarChangeListener l) {
        Js.on(el, "pointerdown", e -> l.onStartTrackingTouch(this));
        Js.on(el, "input", e -> l.onProgressChanged(this, getProgress(), true));
        Js.on(el, "change", e -> l.onStopTrackingTouch(this));
    }

    public void setThumbTintList(android.content.res.ColorStateList l) {}

    public void setProgressTintList(android.content.res.ColorStateList l) {}
}
