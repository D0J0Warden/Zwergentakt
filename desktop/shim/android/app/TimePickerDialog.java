package android.app;

import android.content.Context;
import android.view.View;
import android.widget.TimePicker;

import web.Js;

public class TimePickerDialog extends AlertDialog {
    public interface OnTimeSetListener {
        void onTimeSet(TimePicker p, int hour, int minute);
    }

    private static final class Field extends View {
        Field(Context c) {
            super(c, "input", false);
            Js.set(el, "type", "time");
            Js.mark(el, "date", true);
        }

        @Override
        protected boolean input() {
            return true;
        }
    }

    public TimePickerDialog(Context c, OnTimeSetListener l, int hour, int minute, boolean full) {
        super(c);
        Field f = new Field(c);
        Js.set(f.el, "value", (hour < 10 ? "0" : "") + hour + ":" + (minute < 10 ? "0" : "") + minute);
        setView(f);
        setButton(BUTTON_NEGATIVE, web.Words.cancel, null);
        setButton(BUTTON_POSITIVE, "OK", (d, w) -> {
            String s = Js.get(f.el, "value");
            if (s.length() >= 5) l.onTimeSet(null, Integer.parseInt(s.substring(0, 2)), Integer.parseInt(s.substring(3, 5)));
        });
    }
}
