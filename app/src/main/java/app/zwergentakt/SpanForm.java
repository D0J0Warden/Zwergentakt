package app.zwergentakt;

import android.app.TimePickerDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.function.Consumer;

/** Ein Kalender für Anfang und Ende, darunter die Uhrzeiten. Das Ende ist freiwillig. */
final class SpanForm {
    /** Wann ein Termin ist. Ohne Oberfläche, damit sich das Antippen prüfen lässt. */
    static final class When {
        LocalDate from, to;
        LocalTime start, end;
        boolean whole;
        /** Der nächste Tipp setzt das Ende. */
        boolean open;
        /** Die Uhrzeit am Ende kam nur dazu, weil der Termin über mehrere Tage geht. */
        private boolean lent;

        When(LocalDate from, LocalDate to, LocalTime start, LocalTime end, boolean whole) {
            this.from = from;
            this.to = to;
            this.start = start;
            this.end = end;
            this.whole = whole;
        }

        /** Erster Tipp Anfang, zweiter Ende. Liegt der zweite davor, beginnt die Auswahl dort neu. */
        void tap(LocalDate d) {
            if (open && d.isAfter(from)) {
                // Länger als ein Jahr geht nicht, dann ist es ein neuer Anfang.
                if (d.isAfter(from.plusDays(365))) from = d;
                to = d;
                open = from.equals(d);
            } else {
                open = !(open && d.equals(from));
                from = to = d;
            }
            settle();
        }

        void start(LocalTime t) {
            // Am selben Tag rückt das Ende mit, damit die Dauer bleibt.
            if (end != null && from.equals(to) && end.isAfter(start)) {
                int long_ = end.toSecondOfDay() - start.toSecondOfDay();
                end = LocalTime.ofSecondOfDay(Math.min(t.toSecondOfDay() + long_, 23 * 3600 + 59 * 60));
            }
            start = t;
            if (lent) end = t;
            settle();
        }

        /** null = ohne Ende. */
        void end(LocalTime t) {
            end = t;
            lent = false;
            settle();
        }

        private void settle() {
            if (from.equals(to)) {
                if (lent) end = null;
                lent = false;
                // Bis nach Mitternacht.
                if (!whole && end != null && !end.isAfter(start)) to = from.plusDays(1);
            } else if (end == null) {
                end = start;
                lent = true;
            }
        }

        /** Dauer in Minuten, 0 = ohne Ende. */
        int span() {
            int days = (int) (to.toEpochDay() - from.toEpochDay()) * 1440;
            return whole ? days : end == null ? 0 : days + (end.toSecondOfDay() - start.toSecondOfDay()) / 60;
        }
    }

    private final MainActivity a;
    private final When w;
    private final LinearLayout box;
    private YearMonth month;

    private SpanForm(MainActivity a, When w) {
        this.a = a;
        this.w = w;
        box = Ui.column(a);
        int pad = Ui.dp(a, 16);
        box.setPadding(pad, pad / 2, pad, 0);
        month = YearMonth.from(w.from);
    }

    static void open(MainActivity a, When w, Consumer<When> done) {
        SpanForm f = new SpanForm(a, w);
        f.show();
        ScrollView scroll = new ScrollView(a);
        scroll.addView(f.box);
        new Popup(a).setTitle(T.t("Wann ist der Termin?")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), (d, i) -> done.accept(w)).show();
    }

    private void show() {
        box.removeAllViews();
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)), q = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        row.addView(Ui.icon(a, R.drawable.ic_back, "Voriger Monat", () -> turn(-1)), p);
        String name = month.atDay(1).format(T.date("LLLL yyyy"));
        TextView title = Ui.button(a, name + "  ▾", false, v -> months());
        title.setContentDescription(name + ", " + T.t("Welcher Monat?"));
        row.addView(title, Ui.share(a, 6));
        q.setMarginStart(Ui.dp(a, 6));
        row.addView(Ui.icon(a, R.drawable.ic_next, "Nächster Monat", () -> turn(1)), q);
        box.addView(row);
        days();
        TextView hint = Ui.text(a, w.open ? T.t("Geht es über mehrere Tage? Dann tippe noch den letzten Tag an.") : T.t("Tippe den ersten Tag an, danach den letzten."), 14, Ui.DIM);
        // Immer zwei Zeilen hoch, damit die Knöpfe darunter nicht springen.
        hint.setMinLines(2);
        box.addView(hint, Ui.full(a, 8));
        TextView whole = Ui.button(a, T.t("Ganzer Tag"), false, v -> {
            w.whole = !w.whole;
            w.settle();
            show();
        });
        Ui.select(whole, w.whole);
        if (!w.whole) {
            LinearLayout times = Ui.row(a);
            times.addView(Ui.button(a, T.t("Von {0} Uhr", clock(w.start)), false, v -> time(w.start, w::start)), Ui.share(a, 0));
            TextView end = Ui.button(a, w.end == null ? T.t("Ende (optional)") : T.t("Bis {0} Uhr", clock(w.end)), false, v -> end());
            times.addView(end, Ui.share(a, 6));
            box.addView(times, Ui.full(a, 8));
        }
        box.addView(whole, Ui.full(a, 6));
    }

    private void days() {
        LinearLayout week = Ui.row(a);
        for (DayOfWeek d : DayOfWeek.values()) {
            TextView t = Ui.text(a, d.getDisplayName(TextStyle.SHORT_STANDALONE, T.locale()).replace(".", ""), 12, Ui.DIM);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            week.addView(t, Ui.share(a, 0));
        }
        box.addView(week, Ui.full(a, 6));
        LocalDate d = month.atDay(1).with(DayOfWeek.MONDAY), today = LocalDate.now(a.zone);
        // Immer sechs Zeilen, damit beim Blättern nichts springt.
        for (int k = 0; k < 6; k++) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < 7; i++, d = d.plusDays(1)) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1);
                p.setMargins(Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1));
                row.addView(YearMonth.from(d).equals(month) ? cell(d, today) : new View(a), p);
            }
            box.addView(row);
        }
    }

    private View cell(LocalDate d, LocalDate today) {
        boolean edge = d.equals(w.from) || d.equals(w.to), in = d.isAfter(w.from) && d.isBefore(w.to);
        TextView t = edge || d.equals(today) ? Ui.head(a, d.getDayOfMonth() + "", 16) : Ui.text(a, d.getDayOfMonth() + "", 16, Ui.TEXT);
        t.setTextColor(edge ? Ui.BG : d.equals(today) ? Ui.ACCENT : Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.box(a, edge ? Ui.ACCENT : in ? Ui.RAISED : Ui.SURFACE, 10));
        t.setSelected(edge || in);
        t.setContentDescription(d.format(T.date("EEEE, d. MMMM yyyy")) + (d.equals(w.from) ? ", " + T.t("Erster Tag") : "") + (d.equals(w.to) ? ", " + T.t("Letzter Tag") : ""));
        t.setOnClickListener(v -> {
            w.tap(d);
            show();
        });
        return t;
    }

    private void turn(int by) {
        month = month.plusMonths(by);
        show();
    }

    private void months() {
        YearMonth first = YearMonth.now(a.zone).minusMonths(1);
        String[] names = new String[26];
        for (int i = 0; i < names.length; i++) names[i] = first.plusMonths(i).atDay(1).format(T.date("LLLL yyyy"));
        new Popup(a).setTitle(T.t("Welcher Monat?")).setItems(names, (d, i) -> {
            month = first.plusMonths(i);
            show();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void end() {
        // Über mehrere Tage gehört eine Uhrzeit dazu.
        if (w.end == null || !w.from.equals(w.to)) {
            time(w.end == null ? w.start.isBefore(LocalTime.of(23, 0)) ? w.start.plusHours(1) : LocalTime.of(23, 59) : w.end, w::end);
            return;
        }
        new Popup(a).setItems(new String[] {T.t("Ende ändern"), T.t("Ohne Ende")}, (d, i) -> {
            if (i == 0) time(w.end, w::end);
            else {
                w.end(null);
                show();
            }
        }).show();
    }

    private void time(LocalTime now, Consumer<LocalTime> done) {
        new TimePickerDialog(a, (v, h, m) -> {
            done.accept(LocalTime.of(h, m));
            show();
        }, now.getHour(), now.getMinute(), true).show();
    }

    static String clock(LocalTime t) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
    }
}
