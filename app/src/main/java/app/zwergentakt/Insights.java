package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Vergleicht Nächte miteinander: Wann schläft dieses Kind am längsten am Stück? Und braucht es noch alle Schläfchen? */
final class Insights {
    static final int DAYS = 60;
    /** So viele Nächte braucht jede Seite eines Vergleichs. */
    static final int EACH = 7;
    /** Kleinere Unterschiede und solche, die gut Zufall sein können, werden nicht gezeigt. */
    private static final double MINUTES = 20, SURE = 2.8;

    static final class Finding {
        final String title, text;

        Finding(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }

    private static final class Night {
        double longest, wake, bed, naps;
        boolean music, knowsWake;
    }

    private Insights() {}

    static List<Finding> of(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        List<Night> nights = nights(sleeps, s, now, z);
        List<Finding> out = new ArrayList<>();
        List<Double> wake = new ArrayList<>(), all = new ArrayList<>();
        for (Night n : nights) {
            if (!n.knowsWake) continue;
            wake.add(n.wake);
            all.add(n.longest);
        }
        halves(out, wake, all, T.t("Wachzeit vor der Nacht"), T.t("nach einer längeren Wachzeit (ab %s)"), T.t("nach einer kürzeren Wachzeit (unter %s)"), false);
        List<Double> bed = new ArrayList<>(), naps = new ArrayList<>();
        all = new ArrayList<>();
        for (Night n : nights) {
            bed.add(n.bed);
            naps.add(n.naps);
            all.add(n.longest);
        }
        halves(out, bed, all, T.t("Bettzeit"), T.t("bei späterer Bettzeit (ab %s Uhr)"), T.t("bei früherer Bettzeit (vor %s Uhr)"), true);
        halves(out, naps, all, T.t("Schlaf am Tag"), T.t("nach mehr Tagschlaf (ab %s)"), T.t("nach weniger Tagschlaf (unter %s)"), false);
        List<Double> with = new ArrayList<>(), without = new ArrayList<>();
        for (Night n : nights) (n.music ? with : without).add(n.longest);
        compare(out, T.t("Musik beim Einschlafen"), with, without, T.t("mit Musik oder Geräusch aus der App"), T.t("ohne Musik"));
        return out;
    }

    static int count(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        return nights(sleeps, s, now, z).size();
    }

    private static List<Night> nights(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        List<Night> out = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS)) {
            if (!d.complete || s.sickAt(d.bed)) continue;
            Night n = new Night();
            n.longest = d.longest / (double) SleepMath.MIN;
            n.naps = d.naps / (double) SleepMath.MIN;
            // Ab Mittag gezählt, damit Mitternacht kein Sprung ist.
            n.bed = (SleepMath.minuteOfDay(d.bed, z) + 720) % 1440;
            for (int i = 0; i < sleeps.size(); i++) {
                if (sleeps.get(i).start != d.bed) continue;
                n.music = !sleeps.get(i).sound.isEmpty();
                if (i > 0 && sleeps.get(i - 1).end != 0) {
                    n.wake = (d.bed - sleeps.get(i - 1).end) / (double) SleepMath.MIN;
                    // Längere Lücken sind vergessene Schläfchen.
                    n.knowsWake = n.wake <= 12 * 60;
                }
            }
            out.add(n);
        }
        return out;
    }

    /** Teilt die Nächte an der Mitte des Merkmals in zwei Gruppen. */
    private static void halves(List<Finding> out, List<Double> by, List<Double> value, String title, String high, String low, boolean clock) {
        if (by.size() < 2 * EACH) return;
        double middle = SleepMath.median(new ArrayList<>(by));
        List<Double> a = new ArrayList<>(), b = new ArrayList<>();
        for (int i = 0; i < by.size(); i++) (by.get(i) >= middle ? a : b).add(value.get(i));
        int m = (int) Math.round(middle);
        String at = clock ? String.format(T.locale(), "%02d:%02d", (m + 720) % 1440 / 60, m % 60) : span(m);
        compare(out, title, a, b, String.format(high, at), String.format(low, at));
    }

    private static void compare(List<Finding> out, String title, List<Double> a, List<Double> b, String nameA, String nameB) {
        if (a.size() < EACH || b.size() < EACH) return;
        double d = mean(a) - mean(b), error = Math.sqrt(variance(a) / a.size() + variance(b) / b.size());
        if (Math.abs(d) < MINUTES || Math.abs(d) < SURE * error) return;
        List<Double> more = d > 0 ? a : b, less = d > 0 ? b : a;
        out.add(new Finding(title, T.t("Am längsten am Stück schlief dein Baby {0}: im Mittel {1}, {2} waren es {3}. Aus {4} Nächten.", d > 0 ? nameA : nameB, span(Math.round(mean(more))), d > 0 ? nameB : nameA, span(Math.round(mean(less))), a.size() + b.size())));
    }

    private static String span(long minutes) {
        return minutes < 60 ? T.t("{0} Min", minutes) : String.format(T.locale(), T.t("%d:%02d Std"), minutes / 60, minutes % 60);
    }

    private static double mean(List<Double> v) {
        double s = 0;
        for (double x : v) s += x;
        return s / v.size();
    }

    private static double variance(List<Double> v) {
        double m = mean(v), s = 0;
        for (double x : v) s += (x - m) * (x - m);
        return s / (v.size() - 1);
    }

    // ---------------------------------------------------------------- Weniger Schläfchen

    /** Übliches Alter in Monaten für den Wechsel auf 2, 1 und 0 Schläfchen: {Schläfchen danach, von, bis}. */
    private static final int[][] CHANGES = {{2, 6, 10}, {1, 12, 24}, {0, 30, 72}};
    private static final int LOOK = 10;

    /** Zahl der Schläfchen, auf die das Kind gerade wechselt, oder -1. */
    static int fewerNaps(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        double months = SleepMath.age(s, now, z);
        List<Stats.Day> days = new ArrayList<>();
        LocalDate today = Stats.dayOf(now, s, z);
        for (Stats.Day d : Stats.days(sleeps, s, now, z, today, LOOK + 1)) if (d.complete && !s.sickAt(d.bed)) days.add(d);
        if (days.size() < 7) return -1;
        for (int[] c : CHANGES) {
            if (months < c[1] || months > c[2]) continue;
            int fewer = 0, usual = 0;
            for (Stats.Day d : days) {
                if (d.napCount == c[0]) fewer++;
                else if (d.napCount == c[0] + 1) usual++;
            }
            // Mal so, mal so: Das ist der Wechsel. Ist er vorbei, braucht es keinen Hinweis mehr.
            if (fewer >= 3 && usual >= 2 && fewer + usual >= days.size() - 1) return c[0];
        }
        return -1;
    }

    /** Wie viel mehr Schlaf als an den Tagen davor in den letzten 24 Stunden zusammenkam, 0 = nichts Auffälliges oder zu wenige Einträge. */
    static long more(List<SleepMath.Sleep> sleeps, long now) {
        List<Double> days = new ArrayList<>();
        for (int d = 1; d <= 14; d++) {
            long to = now - d * SleepMath.DAY, slept = SleepMath.slept(sleeps, to - SleepMath.DAY, to, now);
            // An Tagen mit so wenig Schlaf fehlen Einträge.
            if (slept >= 6 * 60 * SleepMath.MIN) days.add((double) slept);
        }
        if (days.size() < 5) return 0;
        double extra = SleepMath.lastDay(sleeps, now) - mean(days);
        return extra >= Math.max(2 * 60 * SleepMath.MIN, 2 * Math.sqrt(variance(days))) ? (long) extra : 0;
    }

    /**
     * Rückblick auf Tage mit deutlich mehr Schlaf als davor, die neuesten zuerst: {Beginn, Ende, höchstens so viel mehr}.
     * Bei Babys fallen sie oft mit einem Wachstumsschub zusammen, siehe Growth.SPURT. Tage aus except (von, bis) bleiben draußen.
     */
    static List<long[]> peaks(List<SleepMath.Sleep> sleeps, List<long[]> except, long now) {
        List<long[]> out = new ArrayList<>();
        long[] open = null;
        for (int i = 0; i < 60; i++) {
            long to = now - i * SleepMath.DAY, from = to - SleepMath.DAY, more = more(sleeps, to);
            for (long[] x : except) if (x[0] < to && (x[1] == 0 || x[1] > from)) more = 0;
            if (more == 0) {
                open = null;
                continue;
            }
            if (open == null) out.add(open = new long[] {from, to, 0});
            open[0] = from;
            open[2] = Math.max(open[2], more);
        }
        return out;
    }

    /** Wie lange das Kind schon am Stück schläft, wenn es in zwei Wochen nie so lange war, sonst 0. */
    static long longest(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        if (sleeps.isEmpty()) return 0;
        SleepMath.Sleep last = sleeps.get(sleeps.size() - 1);
        if (last.end != 0) return 0;
        boolean night = SleepMath.isNight(last, s, z);
        long max = 0;
        int n = 0;
        for (SleepMath.Sleep x : sleeps) {
            if (x == last || x.end == 0 || x.start < now - 14 * SleepMath.DAY || SleepMath.isNight(x, s, z) != night) continue;
            max = Math.max(max, x.end - x.start);
            n++;
        }
        return n >= 5 && now - last.start >= max + 45 * SleepMath.MIN ? now - last.start : 0;
    }
}
