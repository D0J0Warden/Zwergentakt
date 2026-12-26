package app.lichtblick.schlummerzeit;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Abendritual: eigene Schritte zum Abhaken. Gilt für dieses Handy. */
final class Ritual {
    private static final String STEPS = "Wickeln\nSchlafanzug\nVorlesen\nLied singen\nLicht aus";
    /** Die Haken gelten für einen Abend. */
    private static final long EVENING = 8 * 60 * SleepMath.MIN;
    private final MainActivity a;

    Ritual(MainActivity a) {
        this.a = a;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ritual", Context.MODE_PRIVATE);
    }

    private static List<String> list(String s) {
        List<String> l = new ArrayList<>();
        for (String x : s.split("\n")) if (!x.isEmpty()) l.add(x);
        return l;
    }

    private static List<String> steps(Context c) {
        return list(prefs(c).getString("steps", STEPS));
    }

    private static List<String> done(Context c) {
        long ago = System.currentTimeMillis() - prefs(c).getLong("at", 0);
        return ago < 0 || ago > EVENING ? new ArrayList<>() : list(prefs(c).getString("done", ""));
    }

    static String state(Context c) {
        List<String> steps = steps(c), done = done(c);
        done.retainAll(steps);
        return done.isEmpty() ? String.join(", ", T.all(steps.toArray(new String[0]))) : done.size() == steps.size() ? T.t("Alles erledigt") : T.t("{0} von {1} erledigt", done.size(), steps.size());
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Abendritual"), 26), Ui.full(a, 16));
        SleepMath.Forecast f = a.store.hasBirthDay ? a.store.forecast() : null;
        String when = T.t("Jeden Abend dieselben Schritte. Tippe an, was erledigt ist.");
        if (f != null && !f.plan.isEmpty() && f.plan.get(0).night) when = T.t("Müde für die Nacht etwa {0} bis {1}. {2}", Ui.clock(f.plan.get(0).from), Ui.clock(f.plan.get(0).to), when);
        page.addView(Ui.text(a, when, 14, Ui.DIM), Ui.full(a, 4));
        List<String> done = done(a);
        for (String step : steps(a)) {
            boolean on = done.contains(step);
            TextView b = Ui.button(a, (on ? "✓  " : "") + T.t(step), false, v -> {
                if (!done.remove(step)) done.add(step);
                prefs(a).edit().putString("done", String.join("\n", done)).putLong("at", System.currentTimeMillis()).apply();
                a.render();
            });
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), 0);
            b.setMinHeight(Ui.dp(a, 60));
            b.setSelected(on);
            if (on) b.setTextColor(Ui.ACCENT);
            page.addView(b, Ui.full(a, 8));
        }
        LinearLayout row = Ui.row(a);
        boolean plays = SoundService.playing != SoundService.NONE;
        row.addView(Ui.button(a, plays ? T.t("Musik stoppen") : T.t("Musik starten"), false, v -> {
            if (SoundService.playing != SoundService.NONE) SoundService.stop();
            else a.playSound(a.store.lastSound);
        }), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Schritte anpassen"), false, v -> edit()), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 16));
        if (a.store.hasBirthDay && !a.store.asleep()) {
            page.addView(Ui.button(a, T.t("Eingeschlafen"), true, v -> {
                a.fallAsleep();
                a.open(0);
            }), Ui.full(a, 8));
        }
    }

    private void edit() {
        List<String> steps = steps(a);
        LinearLayout box = Ui.column(a), rows = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(rows);
        rows(rows, steps);
        EditText field = new EditText(a);
        field.setHint(T.t("Neuer Schritt"));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.addView(field, Ui.full(a, 12));
        Runnable add = () -> {
            String s = field.getText().toString().trim();
            if (!s.isEmpty() && !steps.contains(s)) steps.add(s);
            field.setText("");
            rows(rows, steps);
        };
        box.addView(Ui.button(a, T.t("Hinzufügen"), false, v -> add.run()), Ui.full(a, 8));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Schritte anpassen")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    // Auch, was noch im Feld steht.
                    add.run();
                    prefs(a).edit().putString("steps", String.join("\n", steps)).apply();
                    a.render();
                }).show();
    }

    private void rows(LinearLayout box, List<String> steps) {
        box.removeAllViews();
        OrderForm.rows(a, box, steps, s -> s, 1, () -> rows(box, steps));
    }
}
