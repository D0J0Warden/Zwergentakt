package app.zwergentakt;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Mehrere Tage zügig nachtragen: Tag wählen, Zeiten eintragen, auf andere Tage übertragen. */
final class CatchUpPage {
    private final MainActivity a;
    private LocalDate day;
    private int from = -1, to;

    CatchUpPage(MainActivity a) {
        this.a = a;
        day = today().minusDays(1);
    }

    /** Nach Mitternacht läuft noch der Tag, an dem die Nacht begann. */
    private LocalDate today() {
        return Stats.today(a.store.sleeps, settings(), System.currentTimeMillis(), a.zone);
    }

    private SleepMath.Settings settings() {
        return a.store.settings;
    }

    private List<SleepMath.Sleep> of(LocalDate d) {
        List<SleepMath.Sleep> out = new ArrayList<>();
        for (SleepMath.Sleep s : a.store.sleeps) {
            if (Stats.dayOf(s.start, settings(), a.zone).equals(d)) out.add(s);
        }
        return out;
    }

    /** Vorschlag für den nächsten Eintrag: nach dem letzten Schlaf des Tages, sonst morgens. */
    private void suggest(List<SleepMath.Sleep> list) {
        if (from >= 0) return;
        int wake = SleepMath.typicalWake(SleepMath.age(settings(), System.currentTimeMillis(), a.zone));
        int start = settings().morning + wake;
        if (!list.isEmpty() && list.get(list.size() - 1).end != 0) {
            SleepMath.Sleep l = list.get(list.size() - 1);
            if (!SleepMath.isNight(l, settings(), a.zone)) start = SleepMath.minuteOfDay(l.end, a.zone) + wake;
        }
        start = start / 5 * 5;
        if (start >= settings().bed - 60) {
            from = settings().bed;
            to = settings().morning;
        } else {
            from = start;
            to = start + 60;
        }
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück zum Tagebuch"), false, v -> a.open(MainActivity.DIARY)));
        LocalDate today = today();
        List<SleepMath.Sleep> list = of(day);
        suggest(list);

        LinearLayout head = Ui.row(a);
        TextView back = Ui.button(a, "‹", false, v -> go(day.minusDays(1)));
        back.setContentDescription(T.t("Tag davor"));
        TextView next = Ui.button(a, "›", false, v -> {
            if (day.isBefore(today)) go(day.plusDays(1));
        });
        next.setContentDescription(T.t("Tag danach"));
        next.setAlpha(day.isBefore(today) ? 1 : 0.35f);
        TextView name = Ui.text(a, TodayPage.name(day, today, MainActivity.DAY), 18, Ui.TEXT);
        name.setGravity(android.view.Gravity.CENTER);
        head.addView(back);
        head.addView(name, Ui.share(a, 8));
        head.addView(next);
        page.addView(head, Ui.full(a, 16));
        a.flip = Slide.flip(() -> go(day.minusDays(1)), day.isBefore(today) ? () -> go(day.plusDays(1)) : null);

        for (SleepMath.Sleep s : list) page.addView(a.sleepRow(s), Ui.full(a, 6));
        if (list.isEmpty()) page.addView(Ui.text(a, T.t("Für diesen Tag ist noch nichts eingetragen."), 15, Ui.DIM), Ui.full(a, 14));

        page.addView(Ui.title(a, T.t("Schlaf hinzufügen")));
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("von {0}", Ui.clockOf(from)), false, v -> pick(from, m -> {
            // Die Dauer bleibt gleich, dann muss meist nur eine Zeit gestellt werden.
            int length = (to - from + 1440) % 1440;
            from = m;
            to = (m + length) % 1440;
        })), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("bis {0}", Ui.clockOf(to)), false, v -> pick(to, m -> to = m)), Ui.share(a, 8));
        page.addView(row);
        page.addView(Ui.button(a, T.t("Hinzufügen"), true, v -> add()), Ui.full(a, 8));
        page.addView(Ui.text(a, T.t("Die Nacht gehört zu dem Abend, an dem sie begann. Endet der Schlaf am nächsten Morgen, erkennt die App das selbst."), 14, Ui.DIM), Ui.full(a, 10));

        page.addView(Ui.text(a, T.t("Schlaf unter 5 Minuten zählt nicht und wird nicht gespeichert."), 14, Ui.DIM), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Tage übertragen")));
        page.addView(Ui.button(a, T.t("Vom Tag davor übernehmen"), false, v -> {
            int n = copy(day.minusDays(1), day);
            a.toast(n == 0 ? T.t("Am Tag davor steht nichts, das hier passt.") : n == 1 ? T.t("1 Eintrag übernommen") : T.t("{0} Einträge übernommen", n));
            done();
        }));
        if (!list.isEmpty()) {
            page.addView(Ui.button(a, T.t("Auf leere Tage übertragen"), false, v -> spread()), Ui.full(a, 8));
        }
        page.addView(Ui.text(a, T.t("Tippe danach auf einzelne Einträge, um sie anzupassen. Je echter die Zeiten, desto besser die Berechnung. Sie nutzt die letzten {0} Tage.", SleepMath.DAYS_USED), 14, Ui.DIM), Ui.full(a, 10));
    }

    private void go(LocalDate d) {
        day = d;
        from = -1;
        a.render();
    }

    private void done() {
        from = -1;
        a.changed();
    }

    private void pick(int current, Ui.IntCallback set) {
        new TimePickerDialog(a, (v, h, m) -> {
            set.set(h * 60 + m);
            a.render();
        }, current / 60, current % 60, true).show();
    }

    private void add() {
        long[] t = Stats.span(day, from, to, settings(), a.zone);
        String problem = a.store.check(null, t[0], t[1]);
        if (problem != null) {
            a.toast(problem);
            return;
        }
        a.store.sleeps.add(new SleepMath.Sleep(t[0], t[1]));
        done();
    }

    /** Kopiert, was passt; Überschneidungen und Zukünftiges bleiben weg. */
    private int copy(LocalDate source, LocalDate target) {
        int n = 0;
        for (SleepMath.Sleep s : of(source)) {
            if (s.end == 0) continue;
            SleepMath.Sleep c = Stats.moved(s, target.toEpochDay() - source.toEpochDay(), a.zone);
            if (a.store.check(null, c.start, c.end) != null) continue;
            a.store.sleeps.add(c);
            n++;
        }
        return n;
    }

    private void spread() {
        int[] spans = {3, 7, 14};
        new Popup(a).setTitle(T.t("Leere Tage füllen"))
                .setItems(new String[] {T.t("Letzte 3 Tage"), T.t("Letzte 7 Tage"), T.t("Letzte 14 Tage")}, (d, i) -> {
                    LocalDate today = today();
                    int filled = 0;
                    for (int k = 1; k <= spans[i]; k++) {
                        LocalDate t = today.minusDays(k);
                        if (of(t).isEmpty() && copy(day, t) > 0) filled++;
                    }
                    a.toast(filled == 0 ? T.t("Es gab keine leeren Tage.") : filled == 1 ? T.t("1 Tag gefüllt") : T.t("{0} Tage gefüllt", filled));
                    done();
                }).show();
    }
}
