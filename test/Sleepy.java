package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Hinweis bei ungewöhnlich viel Schlaf. */
public class Sleepy {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static int f;

    static void ok(boolean b, String what) {
        if (!b) {
            f++;
            System.out.println("FEHLER " + what);
        }
    }

    static SleepMath.Sleep sleep(LocalDate d, int from, int minutes) {
        long at = SleepMath.at(d, from, Z);
        return new SleepMath.Sleep(at, at + minutes * SleepMath.MIN);
    }

    /** Zehn Tage mit Nacht ab 19 Uhr und zwei Schläfchen, etwas schwankend. */
    static List<SleepMath.Sleep> days(LocalDate end, int days) {
        List<SleepMath.Sleep> l = new ArrayList<>();
        for (int i = days; i > 0; i--) {
            LocalDate d = end.minusDays(i);
            l.add(sleep(d, 9 * 60, 60 + i % 3 * 15));
            l.add(sleep(d, 14 * 60, 90 - i % 2 * 20));
            l.add(sleep(d, 19 * 60, 660 + i % 4 * 10));
        }
        return l;
    }

    public static void main(String[] a) {
        SleepMath.Settings s = new SleepMath.Settings();
        LocalDate today = LocalDate.of(2026, 12, 28);
        long evening = SleepMath.at(today, 20 * 60, Z);
        List<SleepMath.Sleep> l = days(today, 10);
        l.add(sleep(today, 9 * 60, 70));
        l.add(sleep(today, 14 * 60, 80));
        ok(Insights.more(l, evening) == 0, "gewöhnlicher Tag");
        ok(Insights.longest(l, s, evening, Z) == 0, "wach");
        l.set(l.size() - 1, sleep(today, 13 * 60, 270));
        long more = Insights.more(l, evening);
        ok(more > 2 * 60 * SleepMath.MIN && more < 5 * 60 * SleepMath.MIN, "langer Tag: " + more / SleepMath.MIN);
        ok(Insights.more(l.subList(l.size() - 8, l.size()), evening) == 0, "zu wenige Tage");

        l = days(today, 10);
        SleepMath.Sleep nap = sleep(today, 14 * 60, 0);
        nap.end = 0;
        l.add(nap);
        ok(Insights.longest(l, s, nap.start + 100 * SleepMath.MIN, Z) == 0, "Schläfchen etwas länger");
        ok(Insights.longest(l, s, nap.start + 140 * SleepMath.MIN, Z) == 140 * SleepMath.MIN, "Schläfchen viel länger");
        ok(Insights.longest(new ArrayList<>(), s, evening, Z) == 0 && Insights.more(new ArrayList<>(), evening) == 0, "ohne Einträge");

        l = days(today, 30);
        l.add(sleep(today.minusDays(10), 11 * 60, 150));
        l.sort((x, y) -> Long.compare(x.start, y.start));
        List<long[]> p = Insights.peaks(l, new ArrayList<>(), evening);
        ok(p.size() == 1 && p.get(0)[0] < SleepMath.at(today.minusDays(10), 12 * 60, Z) && p.get(0)[1] > SleepMath.at(today.minusDays(10), 12 * 60, Z), "ein Schub: " + p.size());
        ok(Insights.peaks(l, java.util.Collections.singletonList(new long[] {SleepMath.at(today.minusDays(11), 0, Z), 0}), evening).isEmpty(), "krank zählt nicht");
        System.out.println("Fehler: " + f);
    }
}
