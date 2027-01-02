package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Beginn, Ende und Wiederholung im Formular eines Termins. Das Seltene steht für sich in more. */
final class DateForm {
    /** So stehen die Nummern aus Alarm.REPEATS im Formular. */
    private static final int[] ORDER = {0, 1, 2, Alarm.FORTNIGHT, 3, Alarm.YEARLY};
    /** Kürzester Abstand zweier Male in Tagen, nach Nummer. */
    private static final int[] APART = {0, 1, 7, 28, 14, 365};
    /** So viele Male stehen zum Ausfallen zur Wahl. */
    private static final int OFFER = 8;

    final LinearLayout view, more;
    /** Dauer, ganzer Tag, Wiederholung und Ausfälle. */
    final Appointment timing = new Appointment();
    private final MainActivity a;
    private final long[] at;
    private final Runnable changed;
    private final TextView when;
    private final LinearLayout skips;
    private LocalTime clock;

    /** at gehört dem Formular, changed läuft nach jeder Änderung des Beginns. */
    DateForm(MainActivity a, long[] at, Appointment from, Runnable changed) {
        this.a = a;
        this.at = at;
        this.changed = changed;
        if (from != null) timing.timing(from);
        LocalTime t = local(at[0]).toLocalTime();
        clock = timing.whole ? LocalTime.of(10, 0) : t;
        view = Ui.column(a);
        more = Ui.column(a);
        skips = Ui.column(a);
        when = Ui.button(a, "", false, v -> choose());
        view.addView(when);
        String[] names = new String[ORDER.length];
        int now = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = T.t(Alarm.REPEATS[ORDER[i]]);
            if (ORDER[i] == timing.repeat) now = i;
        }
        more.addView(Ui.text(a, T.t("Wiederholen"), 14, Ui.DIM));
        more.addView(Ui.grid(a, names, now, i -> {
            timing.repeat = ORDER[i];
            skips();
        }), Ui.full(a, 6));
        more.addView(skips);
        show();
    }

    private LocalDateTime local(long t) {
        return Instant.ofEpochMilli(t).atZone(a.zone).toLocalDateTime();
    }

    private long millis(LocalDateTime t) {
        return t.atZone(a.zone).toInstant().toEpochMilli();
    }

    private static String day(LocalDate d) {
        return d.format(T.date("EE")) + ", " + d.format(T.date("d.M.yyyy"));
    }

    /** Auch nach einer Änderung von außen, etwa über „Morgen“. */
    void show() {
        LocalDate first = local(at[0]).toLocalDate(), last = LocalDate.ofEpochDay(Dates.last(timing, at[0], a.zone));
        String text;
        if (timing.whole) text = (first.equals(last) ? day(first) : T.t("{0} bis {1}", day(first), day(last))) + "\n" + T.t("Ganzer Tag");
        else if (timing.span == 0) text = a.more.when(at[0]);
        else {
            long end = Dates.end(timing, at[0], a.zone);
            text = first.equals(last) ? day(first) + "\n" + T.t("{0} bis {1} Uhr", Ui.clock(at[0]), Ui.clock(end)) : T.t("{0} bis {1}", a.more.when(at[0]), a.more.when(end));
        }
        when.setText("📅  " + text);
        when.setContentDescription(text + ", " + T.t("Tag und Uhrzeit ändern"));
        skips();
    }

    private void choose() {
        LocalDateTime from = local(at[0]), to = from.plusMinutes(timing.span);
        SpanForm.open(a, new SpanForm.When(from.toLocalDate(), to.toLocalDate(), timing.whole ? clock : from.toLocalTime(), timing.whole || timing.span == 0 ? null : to.toLocalTime(), timing.whole), w -> {
            clock = w.start;
            timing.whole = w.whole;
            timing.span = Math.min(Appointment.LONGEST, w.span());
            at[0] = millis(w.from.atTime(w.whole ? Dates.MORNING : w.start));
            show();
            changed.run();
        });
    }

    // ---------------------------------------------------------------- Ausfallen lassen

    private Appointment series() {
        Appointment t = new Appointment();
        t.at = at[0];
        t.timing(timing);
        return t;
    }

    private void skips() {
        skips.removeAllViews();
        if (timing.repeat == 0) return;
        long today = LocalDate.now(a.zone).toEpochDay();
        for (long d : new ArrayList<>(timing.skips)) if (d >= today) {
            TextView b = Ui.button(a, T.t("Fällt aus am {0}", day(LocalDate.ofEpochDay(d))) + "  ✕", false, v -> {
                timing.skips.remove(d);
                skips();
            });
            b.setContentDescription(T.t("Fällt aus am {0}", day(LocalDate.ofEpochDay(d))) + ", " + T.t("Rückgängig"));
            skips.addView(b, Ui.full(a, 6));
        }
        skips.addView(Ui.button(a, T.t("Einmal ausfallen lassen"), false, v -> {
            Appointment t = series();
            List<Long> days = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (long x = Alarm.next(t, System.currentTimeMillis(), a.zone); days.size() < OFFER; x = Alarm.next(t, x, a.zone)) {
                days.add(Dates.epoch(x, a.zone));
                names.add(day(LocalDate.ofEpochDay(Dates.epoch(x, a.zone))));
            }
            new Popup(a).setTitle(T.t("Welches Mal fällt aus?")).setItems(names.toArray(new String[0]), (d, i) -> {
                timing.skips.add(days.get(i));
                skips();
            }).setNegativeButton(T.t("Abbrechen"), null).show();
        }), Ui.full(a, 6));
    }

    /** Was noch nicht stimmt, sonst leer. */
    String problem() {
        return timing.repeat > 0 && timing.span + (timing.whole ? 1440 : 0) > APART[timing.repeat] * 1440 ? T.t("Der Termin dauert länger als der Abstand bis zum nächsten Mal.") : "";
    }

    /** Für das Speichern, ohne Ausfälle, die nicht mehr passen. */
    Appointment done() {
        Appointment t = series();
        Dates.tidy(t, a.zone);
        return t;
    }

    /** Ein Knopf „Mehr“, hinter dem das Seltene steht. open = gleich offen, weil dort schon etwas eingetragen ist. */
    static void fold(MainActivity a, LinearLayout box, LinearLayout rest, boolean open) {
        TextView b = Ui.button(a, "", false, null);
        Runnable show = () -> b.setText(rest.getVisibility() == View.VISIBLE ? T.t("Weniger anzeigen") : T.t("Mehr: Wiederholen, Erinnern, Notiz"));
        rest.setVisibility(open ? View.VISIBLE : View.GONE);
        b.setOnClickListener(v -> {
            rest.setVisibility(rest.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            show.run();
        });
        show.run();
        box.addView(b, Ui.full(a, 12));
        box.addView(rest);
    }
}
