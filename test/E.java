package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Abendschläfchen, die zur Nacht werden. Wer früher einschläft, wacht nach der Rechnung bis zu 45 Minuten früher auf als sonst. */
public class E {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static final LocalDate DAY = LocalDate.of(2026, 12, 26);
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static long t(int day, int h, int m) {
        return SleepMath.at(DAY.plusDays(day), h * 60 + m, Z);
    }

    static String c(long t) {
        return t == 0 ? "-" : Instant.ofEpochMilli(t).atZone(Z).toLocalTime().toString();
    }

    /** Zehn Tage mit einem Abendschläfchen von 45 Minuten um 17 Uhr. */
    static List<SleepMath.Sleep> days() {
        List<SleepMath.Sleep> l = new ArrayList<>();
        for (int d = -10; d < 0; d++) {
            l.add(new SleepMath.Sleep(t(d, 9, 0), t(d, 10, 0)));
            l.add(new SleepMath.Sleep(t(d, 13, 0), t(d, 14, 15)));
            l.add(new SleepMath.Sleep(t(d, 17, 0), t(d, 17, 45)));
            l.add(new SleepMath.Sleep(t(d, 20, 0), t(d + 1, 6, 30)));
        }
        l.add(new SleepMath.Sleep(t(0, 9, 0), t(0, 10, 0)));
        l.add(new SleepMath.Sleep(t(0, 13, 0), t(0, 14, 15)));
        return l;
    }

    public static void main(String[] a) {
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = DAY.minusDays(240).toEpochDay();
        List<SleepMath.Sleep> l = days();
        SleepMath.Sleep x = new SleepMath.Sleep(t(0, 17, 30), 0);
        l.add(x);

        SleepMath.Forecast g = SleepMath.forecast(l, s, t(0, 17, 50), Z);
        ok(!SleepMath.isNight(x, s, Z) && c(g.wakeAt).equals("18:15") && c(g.through).compareTo("05:30") > 0 && c(g.through).compareTo("07:00") < 0, "Anfangs Schläfchen, wach " + c(g.wakeAt) + " oder " + c(g.through));
        g = SleepMath.forecast(l, s, t(0, 18, 45), Z);
        ok(SleepMath.isNight(x, s, Z) && g.through == 0 && g.wakeAt > t(1, 5, 30) && g.wakeAt < t(1, 7, 0) && g.wakeBy == 0, "Länger als sonst: Nacht bis " + c(g.wakeAt));
        ok(g.plan.get(0).from > t(1, 7, 0) && !g.plan.get(0).night, "Danach geht es morgens weiter " + c(g.plan.get(0).from));
        ok(Stats.today(l, s, t(1, 2, 0), Z).equals(DAY), "Nach Mitternacht läuft noch derselbe Tag");

        x.end = t(0, 18, 50);
        g = SleepMath.forecast(l, s, t(0, 19, 0), Z);
        ok(!SleepMath.isNight(x, s, Z) && !g.nightWaking && !g.plan.isEmpty() && g.plan.get(0).night, "Doch aufgewacht: wieder Schläfchen, Nacht folgt");
        x.end = t(0, 20, 29);
        ok(!SleepMath.isNight(x, s, Z), "Kurz vor der Grenze Schläfchen");
        x.end = t(1, 6, 10);
        Stats.Day d = Stats.days(l, s, t(1, 8, 0), Z, DAY, 1).get(0);
        ok(SleepMath.isNight(x, s, Z) && d.bed == x.start && d.napCount == 2 && d.night == x.end - x.start && d.complete, "Durchgeschlafen: zählt als Nacht ab 17:30");
        g = SleepMath.forecast(l, s, t(1, 6, 30), Z);
        ok(!g.plan.isEmpty() && !g.plan.get(0).night && !g.nightWaking, "Nächster Tag beginnt normal, müde " + c(g.plan.get(0).from));
        x.end = t(0, 22, 0);
        ok(SleepMath.forecast(l, s, t(0, 22, 10), Z).nightWaking, "Um 22 Uhr wach ist nächtliches Aufwachen");
        l.add(new SleepMath.Sleep(t(0, 22, 20), 0));
        g = SleepMath.forecast(l, s, t(0, 23, 0), Z);
        d = Stats.days(l, s, t(0, 23, 0), Z, DAY, 1).get(0);
        ok(g.wakeAt > t(1, 5, 30) && d.bed == x.start && d.nightParts == 2, "Zweiter Teil gehört zur selben Nacht, wach " + c(g.wakeAt));

        l = days();
        x = new SleepMath.Sleep(t(0, 15, 0), 0);
        l.add(x);
        g = SleepMath.forecast(l, s, t(0, 17, 30), Z);
        ok(!SleepMath.isNight(x, s, Z) && g.through == 0, "Ab 15 Uhr begonnen bleibt es ein Schläfchen");
        l = new ArrayList<>();
        x = new SleepMath.Sleep(t(0, 18, 0), 0);
        l.add(x);
        g = SleepMath.forecast(l, s, t(0, 20, 30), Z);
        ok(SleepMath.isNight(x, s, Z) && c(g.wakeAt).equals("06:30"), "Ohne eigene Einträge spätestens eine Stunde nach der Bettzeit");
        System.out.println("Fehler: " + f);
    }
}
