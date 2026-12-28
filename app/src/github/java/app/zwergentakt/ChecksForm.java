package app.zwergentakt;

import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.ZoneId;

/** Einstellung, wann die App bei GitHub nachsieht. Gilt für Updates und auf dem Handy auch für den Notfall-Patch. */
final class ChecksForm {
    private ChecksForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    static int[] times(Context c) {
        return Checks.of(prefs(c).getString("times", ""));
    }

    static boolean due(Context c, long looked) {
        return Checks.due(looked, System.currentTimeMillis(), times(c), ZoneId.systemDefault());
    }

    static void show(MainActivity a, LinearLayout box, String hint, Runnable changed) {
        int[] t = times(a);
        box.addView(Ui.text(a, T.t("Wann nachsehen?"), 16, Ui.TEXT), Ui.full(a, 14));
        for (int i = 0; i < t.length; i++) {
            int k = i;
            LinearLayout row = Ui.row(a);
            row.addView(Ui.button(a, "🕗  " + T.t("Täglich um {0} Uhr", clock(t[i])), false, v -> pick(a, t, k, t[k], changed)), Ui.share(a, 0));
            if (t.length > 1) {
                TextView off = Ui.button(a, "✕", false, v -> set(a, Checks.with(t, k, -1), changed));
                off.setContentDescription(T.t("Uhrzeit entfernen"));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 56), LinearLayout.LayoutParams.WRAP_CONTENT);
                p.setMarginStart(Ui.dp(a, 8));
                row.addView(off, p);
            }
            box.addView(row, Ui.full(a, 6));
        }
        if (t.length < 2) box.addView(Ui.button(a, T.t("Zweite Uhrzeit hinzufügen"), false, v -> pick(a, t, 1, t[0] == Checks.MORNING ? Checks.EVENING : Checks.MORNING, changed)), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t(hint), 14, Ui.DIM), Ui.full(a, 6));
    }

    private static String clock(int minutes) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private static void pick(MainActivity a, int[] t, int i, int start, Runnable changed) {
        new TimePickerDialog(a, (v, h, m) -> set(a, Checks.with(t, i, h * 60 + m), changed), start / 60, start % 60, true).show();
    }

    private static void set(MainActivity a, String times, Runnable changed) {
        prefs(a).edit().putString("times", times).apply();
        changed.run();
        a.render();
    }
}
