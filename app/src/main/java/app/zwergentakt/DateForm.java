package app.zwergentakt;

import android.app.DatePickerDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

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
    private final TextView start, end, whole;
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
        start = Ui.button(a, "", false, v -> start());
        end = Ui.button(a, "", false, v -> end());
        whole = Ui.button(a, T.t("Ganzer Tag"), false, v -> whole());
        view.addView(start);
        LinearLayout row = Ui.row(a);
        row.addView(end, Ui.share(a, 0));
        row.addView(whole, Ui.share(a, 6));
        view.addView(row, Ui.full(a, 6));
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
        start.setText(timing.whole ? day(local(at[0]).toLocalDate()) : a.more.when(at[0]));
        Ui.select(whole, timing.whole);
        boolean set = timing.span > 0;
        long last = Dates.end(timing, at[0], a.zone);
        end.setText(!set ? T.t("Ende hinzufügen") : timing.whole ? T.t("Bis {0}", day(LocalDate.ofEpochDay(Dates.last(timing, at[0], a.zone))))
                : T.t("Bis {0}", Dates.last(timing, at[0], a.zone) == Dates.epoch(at[0], a.zone) ? T.t("{0} Uhr", Ui.clock(last)) : a.more.when(last)));
        Ui.select(end, set);
        skips();
    }

    private void start() {
        Consumer<LocalDateTime> done = t -> {
            at[0] = millis(t);
            show();
            changed.run();
        };
        if (timing.whole) pick(local(at[0]).toLocalDate(), d -> done.accept(d.atTime(Dates.MORNING)));
        else a.pickTime(at[0], true, x -> {
            clock = local(x).toLocalTime();
            done.accept(local(x));
        });
    }

    private void pick(LocalDate c, Consumer<LocalDate> done) {
        new DatePickerDialog(a, (w, y, m, d) -> done.accept(LocalDate.of(y, m + 1, d)), c.getYear(), c.getMonthValue() - 1, c.getDayOfMonth()).show();
    }

    private void whole() {
        timing.whole = !timing.whole;
        LocalDate d = local(at[0]).toLocalDate();
        timing.span -= timing.span % 1440;
        at[0] = millis(d.atTime(timing.whole ? Dates.MORNING : clock));
        show();
        changed.run();
    }

    private void end() {
        if (timing.span == 0) choose();
        else new Popup(a).setItems(new String[] {T.t("Ende ändern"), T.t("Ohne Ende")}, (d, i) -> {
            if (i == 0) choose();
            else {
                timing.span = 0;
                show();
            }
        }).show();
    }

    private void choose() {
        LocalDateTime from = local(at[0]);
        if (timing.whole) pick(from.toLocalDate().plusDays(Math.max(1, timing.span / 1440)), d -> span(ChronoUnit.DAYS.between(from.toLocalDate(), d) * 1440, 0));
        else a.pickTime(millis(from.plusMinutes(timing.span == 0 ? 60 : timing.span)), true, x -> span(ChronoUnit.MINUTES.between(from, local(x)), 1));
    }

    private void span(long minutes, int least) {
        if (minutes < least) a.toast(T.t("Das Ende muss nach dem Beginn liegen."));
        else if (minutes > Appointment.LONGEST) a.toast(T.t("Länger als ein Jahr geht nicht."));
        else {
            timing.span = (int) minutes;
            show();
        }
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
