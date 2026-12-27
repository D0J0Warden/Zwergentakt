package app.zwergentakt;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** Arbeitsmodus: Arbeitstage, Nachtschicht, Ein- und Ausschalten von Hand. */
public class Works {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    /** Tag im Januar 2026, der 5. ist ein Montag. */
    static long t(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 1, day, hour, minute).atZone(Z).toInstant().toEpochMilli();
    }

    public static void main(String[] x) {
        Work w = new Work();
        ok(w.quiet(t(5, 10, 0), Z) == 0 && w.next(t(5, 10, 0), Z) == 0, "Ohne Plan aus");
        w.toggle(t(5, 10, 0), Z);
        ok(w.quiet(t(5, 10, 0), Z) == t(5, 17, 0) && w.next(t(5, 10, 0), Z) == t(5, 17, 0) && w.quiet(t(5, 17, 0), Z) == 0, "Von Hand bis Feierabend");
        w.toggle(t(5, 11, 0), Z);
        ok(w.quiet(t(5, 11, 0), Z) == 0, "Von Hand wieder aus");
        w.toggle(t(5, 21, 0), Z);
        ok(w.quiet(t(5, 21, 0), Z) == t(6, 5, 0), "Abends acht Stunden");
        w = new Work();
        w.toggle(t(5, 6, 0), Z);
        ok(w.quiet(t(5, 6, 0), Z) == t(5, 14, 0), "Nie länger als acht Stunden");

        w = new Work();
        w.plan = true;
        ok(w.quiet(t(5, 7, 59), Z) == 0 && w.quiet(t(5, 8, 0), Z) == t(5, 17, 0) && w.quiet(t(5, 17, 0), Z) == 0, "Montag 8 bis 17 Uhr");
        ok(w.quiet(t(10, 10, 0), Z) == 0 && w.next(t(9, 18, 0), Z) == t(12, 8, 0), "Wochenende frei, weiter am Montag");
        w.toggle(t(5, 12, 0), Z);
        ok(w.quiet(t(5, 12, 0), Z) == 0 && w.quiet(t(5, 16, 59), Z) == 0 && w.quiet(t(6, 9, 0), Z) == t(6, 17, 0), "Heute aus, morgen wieder an");
        w.toggle(t(5, 13, 0), Z);
        ok(w.quiet(t(5, 13, 0), Z) == t(5, 17, 0) && w.until == 0, "Doch wieder an");
        w.toggle(t(5, 18, 0), Z);
        ok(w.quiet(t(5, 18, 0), Z) == t(6, 2, 0), "Nach Feierabend von Hand");

        w = new Work();
        w.plan = true;
        w.days = 1;
        w.from = 22 * 60;
        w.to = 6 * 60;
        ok(w.quiet(t(5, 23, 0), Z) == t(6, 6, 0) && w.quiet(t(6, 5, 0), Z) == t(6, 6, 0) && w.quiet(t(6, 23, 0), Z) == 0 && w.quiet(t(5, 5, 0), Z) == 0, "Nachtschicht gehört zum Montag");
        w.days = 0;
        ok(w.quiet(t(5, 23, 0), Z) == 0 && w.next(t(5, 23, 0), Z) == 0, "Kein Arbeitstag gewählt");
        System.out.println("Fehler: " + f);
    }
}
