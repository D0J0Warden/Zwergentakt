package android.app;

import android.content.Context;
import android.widget.DatePicker;

public class DatePickerDialog extends AlertDialog {
    public interface OnDateSetListener {
        void onDateSet(DatePicker p, int year, int month, int day);
    }

    private final DatePicker picker;

    public DatePickerDialog(Context c, OnDateSetListener l, int year, int month, int day) {
        super(c);
        picker = new DatePicker(c);
        picker.value(java.time.LocalDate.of(year, month + 1, day).toString());
        setView(picker);
        setButton(BUTTON_NEGATIVE, web.Words.cancel, null);
        setButton(BUTTON_POSITIVE, "OK", (d, w) -> {
            String s = picker.value();
            if (s.isEmpty()) return;
            java.time.LocalDate x = java.time.LocalDate.parse(s);
            l.onDateSet(picker, x.getYear(), x.getMonthValue() - 1, x.getDayOfMonth());
        });
    }

    public DatePicker getDatePicker() {
        return picker;
    }
}
