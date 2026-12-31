package app.zwergentakt;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

final class StatsPage {
    private static final DateTimeFormatter SHORT = T.date("EE d.M.");
    /** Steht auch bei den Wachstumskurven. */
    static String support() {
        return T.t("Nur Richtwerte. Jedes Kind ist anders, nehmt die Zahlen nicht zu ernst.");
    }

    private final MainActivity a;
    private int range = 7, picked = -1;

    StatsPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        long now = System.currentTimeMillis();
        SleepMath.Settings s = a.store.settings;
        LocalDate today = Stats.dayOf(now, s, a.zone);
        List<Stats.Day> days = Stats.days(a.store.seenSleeps(), s, now, a.zone, today, range);
        boolean sleep = a.store.tracks(Track.SLEEP);

        page.addView(Ui.head(a, T.t("Statistik"), 26));
        LinearLayout row = Ui.row(a);
        for (int r : new int[] {7, 14, 30}) {
            TextView b = Ui.button(a, T.t("{0} Tage", r), false, v -> {
                range = r;
                picked = -1;
                a.render();
            });
            Ui.select(b, r == range);
            row.addView(b, Ui.share(a, r == 7 ? 0 : 8));
        }
        page.addView(row, Ui.full(a, 14));
        page.addView(Ui.text(a, support(), 14, Ui.DIM), Ui.full(a, 10));

        if (sleep) sleep(page, days, today, now, s);
        boolean any = care(page, now, s);
        if (sleep) more(page, days, today, now, s);
        else if (!any) page.addView(Ui.text(a, T.t("Hier erscheint eine Auswertung, sobald ihr Mahlzeiten, Windeln oder Medikamente eintragt."), 15, Ui.DIM), Ui.full(a, 20));
        if (a.store.months() >= 0 && a.store.months() < 60 && !sleep && a.tracked("Gewicht")) page.addView(Ui.button(a, T.t("Wachstumskurven"), false, v -> a.open(MainActivity.GROWTH)), Ui.full(a, 16));
    }

    private void sleep(LinearLayout page, List<Stats.Day> days, LocalDate today, long now, SleepMath.Settings s) {
        Stats.Average avg = Stats.average(days, a.zone);
        Stats.Average before = Stats.average(Stats.days(a.store.seenSleeps(), s, now, a.zone, today.minusDays(range), range), a.zone);
        if (picked < 0 || picked >= range) picked = range - 1;
        int[] need = SleepMath.dailySleep(SleepMath.age(s, now, a.zone));
        if (!a.store.sleeps.isEmpty()) {
            long total = SleepMath.lastDay(a.store.sleeps, now);
            page.addView(Ui.text(a, T.t("Gesamtschlaf der letzten 24 Stunden"), 15, Ui.DIM), Ui.full(a, 20));
            page.addView(Ui.head(a, Ui.slept(total), 40));
            String compare = total < need[0] * 60 * SleepMath.MIN ? T.t("Weniger als die empfohlenen ") : total > need[1] * 60 * SleepMath.MIN
                    ? T.t("Mehr als die empfohlenen ") : T.t("Im empfohlenen Bereich von ");
            page.addView(Ui.text(a, total < SleepMath.MIN ? T.t("In den letzten 24 Stunden ist kein Schlaf eingetragen. Empfohlen sind {0} bis {1} Stunden.", need[0], need[1]) : SleepMath.fullDay(a.store.sleeps, now) ? T.t("{0} bis {1} Stunden", compare + need[0], need[1])
                    : T.t("Die Einträge reichen noch keine 24 Stunden zurück. Empfohlen sind {0} bis {1} Stunden.", need[0], need[1]), 14, Ui.DIM));
            if (total >= SleepMath.MIN) page.addView(Ui.button(a, T.t("So wurde gezählt"), false, v -> counted(a)), Ui.full(a, 12));
        }
        if (avg == null) {
            page.addView(Ui.text(a, T.t("Für Durchschnitte braucht es mindestens einen Tag mit eingetragener Nacht. Du kannst vergangene Tage schnell nachtragen."), 15, Ui.DIM), Ui.full(a, 16));
            page.addView(Ui.button(a, T.t("Tage nachtragen"), true, v -> a.open(MainActivity.CATCH_UP)), Ui.full(a, 12));
        }

        boolean none = true;
        for (Stats.Day d : days) none &= d.night + d.naps == 0;
        if (none) {
            page.addView(Ui.title(a, T.t("Schlaf der letzten {0} Tage", range)));
            page.addView(Ui.text(a, T.t("Keine Daten"), 15, Ui.DIM));
            return;
        }
        LinearLayout legend = Ui.row(a);
        legend(legend, StatsView.NIGHT, T.t("Nacht"));
        legend(legend, StatsView.NAP, T.t("Schläfchen"));
        legend(legend, StatsView.NEED, T.t("Empfohlen"));
        page.addView(legend, Ui.full(a, 18));
        TextView detail = Ui.text(a, describe(days.get(picked)), 15, Ui.TEXT);
        page.addView(new StatsView(a, days, need, picked, i -> {
            picked = i;
            detail.setText(describe(days.get(i)));
        }), Ui.full(a, 8));
        page.addView(detail, Ui.full(a, 8));

        if (avg != null) {
            page.addView(Ui.title(a, T.t("Im Durchschnitt")));
            value(page, T.t("Gesamtschlaf in 24 Stunden"), Ui.span(avg.total));
            String trend = trend(avg, before);
            if (!trend.isEmpty()) page.addView(Ui.text(a, trend, 14, Ui.DIM), Ui.full(a, 6));
            value(page, T.t("Nachtschlaf"), Ui.slept(avg.night));
            value(page, T.t("Längster Schlaf am Stück"), Ui.slept(avg.longest));
            value(page, T.t("Nachts wach"), T.t("{0} Mal", number(avg.wakings)));
            value(page, T.t("Schläfchen"), avg.naps < SleepMath.MIN ? T.t("Keine Daten") : T.t("{0} am Tag, zusammen {1}", number(avg.napCount), Ui.span(avg.naps)));
            if (a.store.phases) {
                long ten = 10 * SleepMath.MIN;
                value(page, T.t("Tiefschlaf, geschätzt"), T.t("etwa {0}", Ui.span(Math.round(avg.deep / (double) ten) * ten)));
                value(page, T.t("Leichter Schlaf, geschätzt"), T.t("etwa {0}", Ui.span(Math.round((avg.total - avg.deep) / (double) ten) * ten)));
            }
            page.addView(Ui.button(a, T.t("Wie genau ist die Vorhersage?"), false, v -> AskCard.review(a)), Ui.full(a, 8));
            value(page, T.t("Bettzeit"), T.t("{0} Uhr", Ui.clockOf(avg.bed)));
            value(page, T.t("Aufgewacht"), T.t("{0} Uhr", Ui.clockOf(avg.morning)));
            SleepMath.Wakes w = SleepMath.wakes(a.store.sleeps, s, now, a.zone, SleepMath.range(SleepMath.age(s, now, a.zone)));
            String[] names = {T.t("Wach bis zum ersten Schläfchen"), T.t("Wach zwischen Schläfchen"), T.t("Wach vor der Nacht")};
            for (int i = 0; i < 3; i++) {
                if (w.slot.get(i).size() >= 3) {
                    value(page, names[i], Ui.span(Math.round(SleepMath.median(new java.util.ArrayList<>(w.slot.get(i)))) * SleepMath.MIN));
                }
            }
            page.addView(Ui.text(a, T.t("{0}, heute zählt noch nicht mit. Wachzeiten sind mittlere Werte der letzten {1} Tage.", avg.days == 1 ? T.t("Aus 1 Tag mit eingetragener Nacht") : T.t("Aus {0} Tagen mit eingetragener Nacht", avg.days), SleepMath.DAYS_USED), 14, Ui.DIM), Ui.full(a, 10));
        }
    }

    /** Trinken, Windeln und Medikamente. false: dazu gibt es nichts. */
    private boolean care(LinearLayout page, long now, SleepMath.Settings s) {
        java.util.Map<LocalDate, Double> ml = Feeding.ml(a.store.seenEvents(), a.zone);
        double sum = 0;
        int bottles = 0, meals = 0, mealDays = 0, diapers = 0, diaperDays = 0, foods = 0, foodDays = 0;
        for (int i = 1; i <= range; i++) {
            LocalDate d = LocalDate.now(a.zone).minusDays(i);
            long start = d.atStartOfDay(a.zone).toInstant().toEpochMilli(), end = d.plusDays(1).atStartOfDay(a.zone).toInstant().toEpochMilli() - 1;
            if (ml.containsKey(d)) {
                sum += ml.get(d);
                bottles++;
            }
            int eaten = 0;
            for (Event e : a.store.seenEvents()) if (e.type == Event.FOOD && e.at >= start && e.at <= end) eaten++;
            foods += eaten;
            if (eaten > 0) foodDays++;
            int n = Feeding.meals(a.store.seenEvents(), start, end).size(), w = 0;
            for (Event e : a.store.seenEvents()) if (e.type == Event.DIAPER && e.at >= start && e.at <= end) w++;
            meals += n;
            diapers += w;
            if (n > 0) mealDays++;
            if (w > 0) diaperDays++;
        }
        // Was nicht festgehalten wird, steht auch hier nicht.
        boolean drink = a.tracked("Flasche");
        if (!drink) mealDays = bottles = 0;
        if (!a.tracked("Essen")) foodDays = 0;
        if (!a.tracked("Windel")) diaperDays = 0;
        if (mealDays + diaperDays + foodDays > 0) {
            page.addView(Ui.title(a, drink && a.tracked("Windel") ? T.t("Trinken und Windeln am Tag") : T.t("Im Durchschnitt")));
            if (mealDays > 0) value(page, T.t("Mahlzeiten"), number(meals / (double) mealDays));
            if (bottles > 0) value(page, T.t("Aus der Flasche"), T.t("{0} ml", Math.round(sum / bottles)));
            Feeding f = Feeding.of(a.store.seenEvents(), s, now, a.zone);
            if (drink && f.gap > 0) value(page, T.t("Üblicher Abstand"), Ui.span(f.gap));
            if (foodDays > 0) value(page, T.t("Essen"), number(foods / (double) foodDays));
            if (diaperDays > 0) value(page, T.t("Windeln"), number(diapers / (double) diaperDays));
        }

        java.util.Map<String, Integer> given = new java.util.TreeMap<>();
        long from = LocalDate.now(a.zone).minusDays(range - 1).atStartOfDay(a.zone).toInstant().toEpochMilli();
        for (Event e : a.store.seenEvents()) if (e.type == Event.MEDICINE && e.at >= from && !e.text.isEmpty()) given.merge(e.text, 1, Integer::sum);
        if (!a.tracked("Medikament")) given.clear();
        if (!given.isEmpty()) {
            page.addView(Ui.title(a, T.t("Medikamente der letzten {0} Tage", range)));
            for (java.util.Map.Entry<String, Integer> g : given.entrySet()) value(page, g.getKey(), T.t("{0} Mal", g.getValue()));
        }
        return mealDays + diaperDays + foodDays > 0 || !given.isEmpty();
    }

    /** Stimmung, Zusammenhänge und die einzelnen Tage. */
    private void more(LinearLayout page, List<Stats.Day> days, LocalDate today, long now, SleepMath.Settings s) {
        page.addView(Ui.title(a, T.t("Stimmung nach dem Schlaf")));
        long from = today.minusDays(range - 1).atStartOfDay(a.zone).toInstant().toEpochMilli();
        boolean any = false;
        for (int m = 1; m < Mood.NAMES.length; m++) {
            long[] n = Mood.count(a.store.sleeps, m, from, s, a.zone);
            if (n[0] == 0) continue;
            any = true;
            value(page, Mood.EMOJI[m] + "  " + T.t(Mood.NAMES[m]), T.t("{0} Mal{1}", n[0], n[1] == 0 ? "" : T.t(", Schläfchen im Schnitt {0}", Ui.span(n[2]))));
        }
        page.addView(Ui.text(a, any ? T.t("So siehst du, nach welcher Schlafdauer dein Baby gut gelaunt aufwacht.")
                : T.t("Tippe nach dem Aufwachen auf der Seite Heute eine Stimmung an, dann erscheint hier die Auswertung."), 14, Ui.DIM), Ui.full(a, 8));

        String few = AskCard.moods(a, 1, from), many = AskCard.moods(a, 2, from);
        if (!few.isEmpty() || !many.isEmpty()) {
            page.addView(Ui.title(a, T.t("Stimmung an ungewöhnlichen Tagen")));
            if (!few.isEmpty()) page.addView(Ui.text(a, T.t("Weniger Schlaf als empfohlen: {0}", few), 15, Ui.TEXT), Ui.full(a, 6));
            if (!many.isEmpty()) page.addView(Ui.text(a, T.t("Mehr Schlaf als empfohlen: {0}", many), 15, Ui.TEXT), Ui.full(a, 6));
        }

        page.addView(Ui.title(a, T.t("Was beim Schlafen hilft")));
        List<Insights.Finding> found = Insights.of(a.store.sleeps, s, now, a.zone);
        for (Insights.Finding f : found) {
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            box.addView(Ui.text(a, f.title, 16, Ui.ACCENT));
            box.addView(Ui.text(a, f.text, 15, Ui.TEXT), Ui.full(a, 2));
            page.addView(box, Ui.full(a, 6));
        }
        int nights = Insights.count(a.store.sleeps, s, now, a.zone);
        page.addView(Ui.text(a, !found.isEmpty() ? T.t("Verglichen werden die letzten {0} Tage ohne Krankheit. Das ist ein Zusammenhang und kein Beweis, probiert es einfach aus.", Insights.DAYS)
                : nights < 2 * Insights.EACH ? T.t("Ab {0} eingetragenen Nächten vergleicht die App Wachzeit, Bettzeit, Tagschlaf und Musik. Bisher sind es {1}.", 2 * Insights.EACH, nights)
                : T.t("In {0} Nächten zeigt sich bisher kein klarer Unterschied bei Wachzeit, Bettzeit, Tagschlaf oder Musik.", nights), 14, Ui.DIM), Ui.full(a, 8));

        boolean none = true;
        for (Stats.Day d : days) none &= d.night + d.naps == 0;
        if (none) return;
        page.addView(Ui.title(a, T.t("Schlafzeiten der letzten 7 Tage")));
        page.addView(new WeekView(a, a.store.sleeps, s));

        page.addView(Ui.title(a, T.t("Tag für Tag")));
        for (int i = days.size() - 1; i >= 0; i--) {
            Stats.Day d = days.get(i);
            if (d.night + d.naps == 0) value(page, d.date.format(SHORT) + (sick(d.date) ? T.t(", krank") : ""), T.t("Keine Daten"));
            else value(page, d.date.format(SHORT) + (sick(d.date) ? T.t(", krank") : ""), Ui.slept(d.night) + " + " + Ui.slept(d.naps));
        }
        page.addView(Ui.text(a, T.t("Nacht + Schläfchen"), 14, Ui.DIM), Ui.full(a, 8));
    }

    /** Zeigt je Eintrag, was davon in die letzten 24 Stunden fällt, damit sich die Summe mit dem Tagebuch vergleichen lässt. */
    static void counted(MainActivity a) {
        long now = System.currentTimeMillis(), from = now - SleepMath.DAY, sum = 0, all = 0;
        StringBuilder b = new StringBuilder(T.t("Gezählt wird genau von {0} bis {1}. Schlaf davor zählt nicht mit.", a.stamp(from), a.stamp(now)));
        List<SleepMath.Part> parts = SleepMath.parts(SleepMath.counted(a.store.sleeps), from, now, now);
        for (SleepMath.Part p : parts) {
            long whole = p.counted + p.before + p.twice;
            sum += p.counted;
            all += whole;
            b.append("\n\n").append(p.sleep.end == 0 ? T.t("{0} bis jetzt", a.stamp(p.sleep.start)) : a.stamp(p.sleep.start) + " – " + Ui.clock(p.sleep.end)).append("\n");
            if (p.counted == whole) b.append(Ui.span(whole));
            else b.append(T.t("{0} von {1}", Ui.span(p.counted), Ui.span(whole)));
            if (p.before > 0) b.append(T.t(", {0} liegen vor dem Zeitraum", Ui.span(p.before)));
            if (p.twice > 0) b.append(T.t(", {0} stehen schon in einem anderen Eintrag", Ui.span(p.twice)));
        }
        b.append("\n\n").append(T.t("Zusammen: {0}", Ui.span(sum)));
        if (all - sum >= SleepMath.MIN) b.append("\n").append(T.t("Alle Einträge in voller Länge: {0}", Ui.span(all)));
        new android.app.AlertDialog.Builder(a).setTitle(T.t("So wurde gezählt")).setMessage(b).setPositiveButton(T.t("Gut"), null).show();
    }

    private String trend(Stats.Average now, Stats.Average before) {
        // Unter drei Tagen wäre der Vergleich Zufall.
        if (before == null || before.days < 3 || now.days < 3) return "";
        long d = (now.total - before.total) / SleepMath.MIN;
        if (Math.abs(d) < 10) return T.t("Etwa gleich wie in den {0} Tagen davor", range);
        String more = Ui.span(Math.abs(d) * SleepMath.MIN);
        return d > 0 ? T.t("{0} mehr als in den {1} Tagen davor", more, range) : T.t("{0} weniger als in den {1} Tagen davor", more, range);
    }

    private boolean sick(LocalDate day) {
        long from = day.atStartOfDay(a.zone).toInstant().toEpochMilli(), to = day.plusDays(1).atStartOfDay(a.zone).toInstant().toEpochMilli();
        if (Edition.medical) for (long[] p : a.store.settings.sick) if (p[0] < to && (p[1] == 0 || p[1] > from)) return true;
        return false;
    }

    private static String number(double v) {
        return String.format(T.locale(), "%.1f", v);
    }

    private static String describe(Stats.Day d) {
        if (d.night + d.naps == 0) return T.t("{0}: nichts eingetragen", d.date.format(MainActivity.DAY));
        if (d.naps == 0) return T.t("{0}: {1}\nNacht auf {2}: {3}\nSchläfchen: Keine Daten", d.date.format(MainActivity.DAY), Ui.span(d.night), d.date.plusDays(1).format(T.date("EEEE, d.M.")), Ui.span(d.night));
        return T.t("{0}: {1}\nNacht auf {2}: {3}\n{4} Schläfchen: {5}", d.date.format(MainActivity.DAY), Ui.span(d.night + d.naps), d.date.plusDays(1).format(T.date("EEEE, d.M.")), Ui.slept(d.night), d.napCount, Ui.span(d.naps));
    }

    private void legend(LinearLayout row, int color, String name) {
        View dot = new View(a);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Ui.dp(a, 3));
        dot.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 12), Ui.dp(a, 12));
        p.setMarginEnd(Ui.dp(a, 6));
        row.addView(dot, p);
        TextView t = Ui.text(a, name, 13, Ui.DIM);
        t.setPaddingRelative(0, 0, Ui.dp(a, 16), 0);
        row.addView(t);
    }

    private void value(LinearLayout page, String name, String value) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.addView(Ui.text(a, name, 15, Ui.DIM), Ui.share(a, 0));
        row.addView(Ui.text(a, value, 15, Ui.TEXT));
        page.addView(row, Ui.full(a, 6));
    }
}
