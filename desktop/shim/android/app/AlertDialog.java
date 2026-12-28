package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Fenster in der Mitte mit Titel, Inhalt und bis zu drei Knöpfen. */
public class AlertDialog extends Dialog {
    private final LinearLayout panel, body, bar;
    private TextView message;
    private final Button[] buttons = new Button[3];

    protected AlertDialog(Context c) {
        super(c);
        panel = column(c);
        web.Js.mark(panel.el, "panel", true);
        web.Js.attr(panel.el, "role", "dialog");
        ScrollView s = new ScrollView(c);
        body = column(c);
        s.addView(body);
        panel.addView(s, new LinearLayout.LayoutParams(-1, -2));
        web.Js.css(s.el, "flex", "0 1 auto");
        bar = new LinearLayout(c);
        web.Js.mark(bar.el, "bar", true);
        panel.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        veil.addView(panel, new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.CENTER));
        // Reihenfolge wie bei Android: links der dritte Knopf, dann Abbrechen, dann Speichern.
        for (int which : new int[] {BUTTON_NEUTRAL, BUTTON_NEGATIVE, BUTTON_POSITIVE}) {
            Button b = new Button(c);
            b.setVisibility(View.GONE);
            buttons[-1 - which] = b;
            bar.addView(b, new LinearLayout.LayoutParams(-2, -2));
            if (which == BUTTON_NEUTRAL) web.Js.css(b.el, "margin-inline-end", "auto");
        }
    }

    private static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(CharSequence s, int size, int color) {
        TextView t = new TextView(context);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setText(s);
        return t;
    }

    public void setTitle(CharSequence s) {
        TextView t = text(s, 20, 0xFFEEF2FA);
        web.Js.mark(t.el, "title", true);
        panel.addView(t, 0, new LinearLayout.LayoutParams(-1, -2));
    }

    public void setMessage(CharSequence s) {
        if (message == null) {
            message = text(s, 16, 0xFFD5DCEC);
            message.setPadding(24, 4, 24, 8);
            message.setTextIsSelectable(true);
            body.addView(message, 0, new LinearLayout.LayoutParams(-1, -2));
        } else message.setText(s);
    }

    public void setView(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        body.addView(v, p);
    }

    public void setButton(int which, CharSequence s, DialogInterface.OnClickListener l) {
        Button b = buttons[-1 - which];
        b.setText(s);
        b.setVisibility(View.VISIBLE);
        b.setOnClickListener(v -> {
            if (l != null) l.onClick(this, which);
            dismiss();
        });
    }

    public Button getButton(int which) {
        return buttons[-1 - which];
    }

    void items(CharSequence[] names, int chosen, boolean[] on, DialogInterface.OnClickListener l, DialogInterface.OnMultiChoiceClickListener many) {
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TextView t;
            if (on != null) {
                CheckBox b = new CheckBox(context);
                b.setChecked(on[i]);
                b.setTextSize(17);
                b.setTextColor(0xFFEEF2FA);
                b.setText(names[i]);
                b.setOnCheckedChangeListener((x, v) -> {
                    on[k] = v;
                    if (many != null) many.onClick(this, k, v);
                });
                t = b;
            } else {
                t = text((chosen == -1 ? "" : chosen == i ? "●  " : "○  ") + names[i], 17, 0xFFEEF2FA);
                t.setOnClickListener(v -> {
                    if (l != null) l.onClick(this, k);
                    if (chosen == -1) dismiss();
                });
            }
            t.setPadding(24, 13, 24, 13);
            body.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    public static class Builder {
        private final AlertDialog d;

        public Builder(Context c) {
            d = new AlertDialog(c);
        }

        public Builder(Context c, int theme) {
            this(c);
        }

        public Context getContext() {
            return d.context;
        }

        public Builder setTitle(CharSequence s) {
            if (s != null) d.setTitle(s);
            return this;
        }

        public Builder setMessage(CharSequence s) {
            if (s != null) d.setMessage(s);
            return this;
        }

        public Builder setView(View v) {
            d.setView(v);
            return this;
        }

        public Builder setPositiveButton(CharSequence s, DialogInterface.OnClickListener l) {
            d.setButton(BUTTON_POSITIVE, s, l);
            return this;
        }

        public Builder setNegativeButton(CharSequence s, DialogInterface.OnClickListener l) {
            d.setButton(BUTTON_NEGATIVE, s, l);
            return this;
        }

        public Builder setNeutralButton(CharSequence s, DialogInterface.OnClickListener l) {
            d.setButton(BUTTON_NEUTRAL, s, l);
            return this;
        }

        public Builder setItems(CharSequence[] names, DialogInterface.OnClickListener l) {
            d.items(names, -1, null, l, null);
            return this;
        }

        public Builder setSingleChoiceItems(CharSequence[] names, int chosen, DialogInterface.OnClickListener l) {
            d.items(names, Math.max(chosen, -2) == -1 ? -2 : chosen, null, l, null);
            return this;
        }

        public Builder setMultiChoiceItems(CharSequence[] names, boolean[] on, DialogInterface.OnMultiChoiceClickListener l) {
            d.items(names, 0, on == null ? new boolean[names.length] : on, null, l);
            return this;
        }

        public Builder setCancelable(boolean on) {
            d.setCancelable(on);
            return this;
        }

        public Builder setOnDismissListener(DialogInterface.OnDismissListener l) {
            d.setOnDismissListener(l);
            return this;
        }

        public Builder setOnCancelListener(DialogInterface.OnCancelListener l) {
            d.setOnCancelListener(l);
            return this;
        }

        public AlertDialog create() {
            return d;
        }

        public AlertDialog show() {
            d.show();
            return d;
        }
    }
}
