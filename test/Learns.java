package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Lernt die App aus den Antworten der Eltern das Richtige, und ohne Antworten nichts? */
public class Learns {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static int fails;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) fails++;
    }

    static long t(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m).atZone(Z).toInstant().toEpochMilli();
    }

    static SleepMath.Sleep sleep(long from, long to) {
        SleepMath.Sleep s = new SleepMath.Sleep(from, to);
        s.id = "s" + from;
        return s;
    }

    static SleepMath.Settings baby() {
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = LocalDate.of(2026, 6, 20).toEpochDay();
        s.wish = false;
        return s;
    }

    /** Zwei Wochen mit drei Schläfchen. */
    static List<SleepMath.Sleep> days(int nap) {
        List<SleepMath.Sleep> l = new ArrayList<>();
        for (int d = 6; d < 20; d++) {
            for (int h : new int[] {9, 12, 15}) l.add(sleep(t(d, h, 0), t(d, h, 0) + nap * SleepMath.MIN));
            l.add(sleep(t(d, 19, 30), t(d + 1, 6, 30)));
        }
        return l;
    }

    public static void main(String[] args) {
        SleepMath.Settings s = baby();
        List<SleepMath.Sleep> l = days(60);
        List<Thing> none = new ArrayList<>(), things = new ArrayList<>();
        long now = t(20, 8, 0);
        Learn.apply(none, l, s, now, Z);
        ok(s.scale == 1 && s.later == 0, "ohne Antworten bleibt der Durchschnitt");

        // Ein Kind, dessen Tiefschlaf ein Zehntel des Zyklus später beginnt.
        Random r = new Random(4);
        int n = 0;
        for (SleepMath.Sleep x : l) {
            Phases real = new Phases(SleepMath.age(s, x.start, Z), SleepMath.isNight(x, s, Z), 1, .125);
            long at = x.start + (5 + r.nextInt(50)) * SleepMath.MIN;
            things.add(Learn.answer(Learn.DEEP, real.deep(at - x.start) ? Learn.IS_DEEP : Learn.IS_LIGHT, x, s, at, Z));
            if (++n == 3) {
                Learn.apply(things, l, s, now, Z);
                ok(s.scale == 1 && s.later == 0, "drei Antworten reichen noch nicht");
            }
        }
        Learn.apply(things, l, s, now, Z);
        ok(s.later >= .05 && s.later <= .2 && Math.abs(s.scale - 1) <= .1, "späterer Tiefschlaf erkannt: " + s.later + " / " + s.scale);
        int[] h = Learn.hits(things, now);
        ok(h[1] == n && h[0] < n, "Trefferquote " + h[0] + " von " + h[1]);
        int before = 0, after = 0;
        for (SleepMath.Sleep x : l) for (int m = 5; m < 60; m += 3) {
            boolean night = SleepMath.isNight(x, s, Z), real = new Phases(6, night, 1, .125).deep(m * SleepMath.MIN);
            if (new Phases(6, night).deep(m * SleepMath.MIN) == real) before++;
            if (new Phases(6, night, s).deep(m * SleepMath.MIN) == real) after++;
        }
        ok(after > before, "Schätzung wird besser: " + before + " auf " + after);

        // Widersprüchliche Antworten dürfen nichts verbiegen.
        List<Thing> noise = new ArrayList<>();
        for (SleepMath.Sleep x : l) noise.add(Learn.answer(Learn.DEEP, r.nextInt(2), x, s, x.start + (5 + r.nextInt(50)) * SleepMath.MIN, Z));
        Learn.apply(noise, l, s, now, Z);
        ok(Math.abs(s.later) <= .15 && Math.abs(s.scale - 1) <= .15, "Zufall bleibt in Grenzen: " + s.later + " / " + s.scale);

        // Geweckte Schläfchen: Die Hälfte endete nach 30 statt 60 Minuten.
        List<SleepMath.Sleep> cut = days(60);
        List<Thing> woken = new ArrayList<>();
        int k = 0;
        for (SleepMath.Sleep x : cut) if (!SleepMath.isNight(x, s, Z) && k++ % 5 != 0) {
            x.end = x.start + 30 * SleepMath.MIN;
            woken.add(Learn.answer(Learn.WOKE, Learn.WOKEN, x, s, x.end + 1, Z));
        }
        cut.add(sleep(t(20, 9, 0), 0));
        Learn.apply(none, cut, s, t(20, 9, 1), Z);
        long plain = SleepMath.forecast(cut, s, t(20, 9, 1), Z).wakeAt - t(20, 9, 0);
        Learn.apply(woken, cut, s, t(20, 9, 1), Z);
        long smart = SleepMath.forecast(cut, s, t(20, 9, 1), Z).wakeAt - t(20, 9, 0);
        ok(plain == 30 * SleepMath.MIN && smart == 60 * SleepMath.MIN, "geweckte zählen nicht: " + plain / SleepMath.MIN + " auf " + smart / SleepMath.MIN);

        // Überdreht heißt: künftig etwas früher.
        List<SleepMath.Sleep> full = days(60);
        List<Thing> wired = new ArrayList<>();
        for (SleepMath.Sleep x : full) if (!SleepMath.isNight(x, s, Z)) wired.add(Learn.answer(Learn.SETTLE, Learn.WIRED, x, s, x.end + 1, Z));
        Learn.apply(none, full, s, now, Z);
        long usual = SleepMath.forecast(full, s, t(20, 6, 31), Z).plan.get(0).at;
        Learn.apply(wired, full, s, now, Z);
        long sooner = SleepMath.forecast(full, s, t(20, 6, 31), Z).plan.get(0).at;
        ok(sooner < usual && usual - sooner <= 20 * SleepMath.MIN, "überdreht: " + (usual - sooner) / SleepMath.MIN + " Minuten früher");

        // Wann wird gefragt?
        SleepMath.Settings a = baby();
        List<SleepMath.Sleep> one = new ArrayList<>(Arrays.asList(sleep(t(20, 9, 0), 0)));
        ok(Learn.ask(none, one, a, true, t(20, 9, 1), Z) == null, "nicht gleich nach dem Einschlafen");
        ok(Learn.DEEP.equals(Learn.ask(none, one, a, true, t(20, 9, 12), Z)), "im Schlaf nach der Tiefe");
        ok(Learn.ask(none, one, a, false, t(20, 9, 12), Z) == null, "ohne Schätzung keine Frage dazu");
        List<Thing> done = new ArrayList<>(Arrays.asList(Learn.answer(Learn.DEEP, 0, one.get(0), a, t(20, 9, 12), Z)));
        ok(Learn.ask(done, one, a, true, t(20, 9, 20), Z) == null, "nur einmal je Schlaf");
        one.get(0).end = t(20, 10, 0);
        ok(Learn.WOKE.equals(Learn.ask(done, one, a, true, t(20, 10, 1), Z)), "danach nach dem Aufwachen");
        done.add(Learn.answer(Learn.WOKE, 0, one.get(0), a, t(20, 10, 1), Z));
        ok(Learn.ask(done, one, a, true, t(20, 10, 2), Z) == null, "höchstens zwei am Tag");
        one.add(sleep(t(21, 12, 0), t(21, 13, 0)));
        ok(Learn.SETTLE.equals(Learn.ask(done, one, a, true, t(21, 13, 5), Z)), "abwechselnd nach dem Einschlafen");
        ok(Learn.ask(done, one, a, true, t(21, 15, 0), Z) == null, "später nicht mehr");

        // Stimmung nach zu wenig Schlaf
        List<SleepMath.Sleep> little = days(60), fine = days(60);
        ok(Learn.unusual(none, fine, baby(), t(20, 8, 0), Z) == 0, "passender Schlaf: keine Frage");
        for (SleepMath.Sleep x : little) if (x.end > t(19, 23, 0)) x.start = t(19, 23, 0);
        long slept = Learn.unusual(none, little, baby(), t(20, 8, 0), Z);
        ok(slept == 630 * SleepMath.MIN, "zu wenig Schlaf erkannt: " + slept / SleepMath.MIN);
        ok(Learn.unusual(none, little, baby(), t(20, 21, 0), Z) == 0, "abends und nachts keine Frage");
        Thing mood = Learn.mood(4, slept, baby(), t(20, 8, 0), Z);
        List<Thing> told = new ArrayList<>(Arrays.asList(mood));
        ok(Learn.unusual(told, little, baby(), t(20, 9, 0), Z) == 0 && Learn.open(told, t(20, 8, 5)) == mood, "einmal am Tag, dann nach dem Grund");
        mood.log = Learn.REASONS[0];
        int[] sums = Learn.moods(told, 1, 0);
        ok(Learn.open(told, t(20, 8, 5)) == null && sums[0] == 1 && sums[4] == 1 && sums[5] == 1 && Learn.moods(told, 2, 0)[0] == 0, "Auswertung nach zu wenig Schlaf");
        ok(Learn.ask(told, one, a, true, t(21, 13, 5), Z) != null, "zählt nicht als Schlaffrage");

        long start = System.nanoTime();
        Learn.apply(none, l, s, now, Z);
        double[] v = Learn.review(l, s, now, Z);
        ok(v[1] > 30 && v[3] > 30 && v[0] < 20 && v[2] < 15, "Rückblick: " + Arrays.toString(v) + ", " + (System.nanoTime() - start) / 1000000 + " ms");
        System.out.println("Fehler: " + fails);
    }
}
