package app.zwergentakt;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZoneId;

/** Speichert und zeigt den Arbeitsmodus. Er gilt nur auf diesem Handy, auch nicht in Sicherungen oder im gemeinsamen Profil. */
final class WorkMode {
    private WorkMode() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("work", Context.MODE_PRIVATE);
    }

    static Work load(Context c) {
        SharedPreferences p = prefs(c);
        Work w = new Work();
        w.plan = p.getBoolean("plan", w.plan);
        w.days = p.getInt("days", w.days);
        w.from = p.getInt("from", w.from);
        w.to = p.getInt("to", w.to);
        w.medicine = p.getBoolean("medicine", w.medicine);
        w.until = p.getLong("until", 0);
        w.off = p.getLong("off", 0);
        return w;
    }

    private static void save(Context c, Work w) {
        prefs(c).edit().putBoolean("plan", w.plan).putInt("days", w.days).putInt("from", w.from).putInt("to", w.to)
                .putBoolean("medicine", w.medicine).putLong("until", w.until).putLong("off", w.off).apply();
    }

    /** Bis wann dieses Handy still bleibt, 0 = es meldet sich. */
    static long quiet(Context c) {
        return load(c).quiet(System.currentTimeMillis(), ZoneId.systemDefault());
    }

    static String state(Context c) {
        long end = quiet(c);
        if (end > 0) return T.t("Eingeschaltet bis {0} Uhr", Ui.clock(end));
        Work w = load(c);
        return w.plan && w.days != 0 ? T.t("{0}, {1} bis {2} Uhr", days(w), Ui.clockOf(w.from), Ui.clockOf(w.to)) : T.t("Dieses Handy bei der Arbeit still halten");
    }

    /** Verpasstes kommt nach dem Ausschalten gesammelt. */
    private static void apply(MainActivity a, Work w) {
        save(a, w);
        for (int id : Children.ids(a)) ReminderReceiver.schedule(a, id == a.store.id ? a.store : new Store(a, id));
        Reminders.missed(a);
        a.render();
    }

    static void toggle(MainActivity a) {
        Work w = load(a);
        w.toggle(System.currentTimeMillis(), a.zone);
        apply(a, w);
    }

    private static String day(int i) {
        // Der 1. Januar 2024 war ein Montag.
        return LocalDate.of(2024, 1, 1 + i).format(T.date("EE")).replace(".", "");
    }

    private static String days(Work w) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((w.days >> i & 1) == 0) continue;
            int last = i;
            while (last < 6 && (w.days >> last + 1 & 1) == 1) last++;
            if (s.length() > 0) s.append(", ");
            s.append(day(i));
            if (last > i) s.append(last > i + 1 ? "–" : ", ").append(day(last));
            i = last;
        }
        return s.toString();
    }

    static void show(MainActivity a) {
        Work w = load(a);
        LinearLayout box = Ui.column(a), times = Ui.column(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), 0);
        box.addView(Ui.text(a, T.t("Erinnerungen und Wecker aus Terminen und Einträgen bleiben auf diesem Handy still. Andere Handys melden sich weiter. Danach siehst du gesammelt, was war."), 14, Ui.DIM));
        box.addView(Ui.text(a, T.t("An Arbeitstagen von selbst einschalten"), 15, Ui.TEXT), Ui.full(a, 14));
        Runnable[] draw = new Runnable[1];
        box.addView(Ui.choice(a, new String[] {T.t("Aus"), T.t("An")}, w.plan ? 1 : 0, i -> {
            w.plan = i == 1;
            draw[0].run();
        }), Ui.full(a, 6));
        box.addView(times);
        draw[0] = () -> {
            times.removeAllViews();
            if (!w.plan) return;
            LinearLayout week = Ui.row(a);
            for (int i = 0; i < 7; i++) {
                int bit = 1 << i;
                TextView b = Ui.button(a, day(i), false, v -> {
                    w.days ^= bit;
                    draw[0].run();
                });
                b.setPadding(0, 0, 0, 0);
                b.setTextSize(14);
                b.setMaxLines(1);
                Ui.select(b, (w.days & bit) != 0);
                week.addView(b, Ui.share(a, i == 0 ? 0 : 4));
            }
            times.addView(week, Ui.full(a, 8));
            LinearLayout row = Ui.row(a);
            row.addView(Ui.button(a, T.t("Von {0}", Ui.clockOf(w.from)), false, v -> pick(a, w.from, m -> {
                w.from = m;
                draw[0].run();
            })), Ui.share(a, 0));
            row.addView(Ui.button(a, T.t("Bis {0}", Ui.clockOf(w.to)), false, v -> pick(a, w.to, m -> {
                w.to = m;
                draw[0].run();
            })), Ui.share(a, 8));
            times.addView(row, Ui.full(a, 8));
            if (w.to <= w.from) times.addView(Ui.text(a, T.t("Endet am nächsten Tag."), 14, Ui.DIM), Ui.full(a, 6));
        };
        draw[0].run();
        if (Edition.medical) {
            box.addView(Ui.text(a, T.t("An Medikamente trotzdem erinnern"), 15, Ui.TEXT), Ui.full(a, 14));
            box.addView(Ui.choice(a, new String[] {T.t("Nein"), T.t("Ja")}, w.medicine ? 1 : 0, i -> w.medicine = i == 1), Ui.full(a, 6));
        }
        box.addView(Ui.text(a, T.t("Wecker, die du selbst auf diesem Handy stellst, klingeln immer."), 14, Ui.DIM), Ui.full(a, 10));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Arbeitsmodus")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, x) -> {
                    // Neue Zeiten gelten gleich, auch wenn heute schon ausgeschaltet wurde.
                    w.off = 0;
                    apply(a, w);
                }).show();
    }

    private static void pick(MainActivity a, int minutes, java.util.function.IntConsumer done) {
        new TimePickerDialog(a, (v, h, m) -> done.accept(h * 60 + m), minutes / 60, minutes % 60, true).show();
    }
}
