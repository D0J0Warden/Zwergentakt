package android.widget;

import android.content.Context;
import android.view.View;

import web.Js;

public class DatePicker extends View {
    public DatePicker(Context c) {
        super(c, "input", false);
        Js.set(el, "type", "date");
        Js.mark(el, "date", true);
    }

    @Override
    protected boolean input() {
        return true;
    }

    private static String day(long t) {
        return java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString();
    }

    public void setMinDate(long t) {
        Js.set(el, "min", day(t));
    }

    public void setMaxDate(long t) {
        Js.set(el, "max", day(t));
    }

    public String value() {
        return Js.get(el, "value");
    }

    public void value(String s) {
        Js.set(el, "value", s);
    }
}
