package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Nachfrage nach einem Termin und das Archiv. */
public class Afters {
    static int bad;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) bad++;
    }

    public static void main(String[] args) {
        ZoneId z = ZoneId.of("Europe/Berlin");
        long now = ZonedDateTime.of(2026, 12, 29, 18, 0, 0, 0, z).toInstant().toEpochMilli(), hour = 3600000L, day = 24 * hour;
        Appointment a = new Appointment();
        a.id = "a1";
        a.title = "Zahnarzt";
        a.at = now - 6 * hour + 1;
        check(!Dates.asks(a, now), "vor sechs Stunden noch nicht");
        a.at = now - 6 * hour;
        check(Dates.asks(a, now), "nach sechs Stunden");
        a.at = now - 14 * day;
        check(!Dates.asks(a, now), "nach zwei Wochen nicht mehr");
        a.at = now - day;
        a.repeat = 2;
        check(!Dates.asks(a, now), "wiederkehrend nicht");
        a.repeat = 0;
        a.cancelled = 1;
        a.who = "Arzt krank";
        Dates.done(a, true);
        check(!Dates.asks(a, now) && a.who.equals("Arzt krank") && !Dates.done(a), "abgesagt bleibt abgesagt");
        a.cancelled = 0;
        Dates.done(a, true);
        check(Dates.done(a) && !Dates.asks(a, now) && a.cancelText().isEmpty(), "erledigt");
        Dates.done(a, false);
        check(!Dates.done(a) && a.who.isEmpty() && Dates.asks(a, now), "doch nicht erledigt");

        Thing t = new Thing();
        t.kind = Thing.DATE;
        t.id = "t1";
        t.title = "Tierpark";
        t.at = now - 7 * hour;
        check(Dates.asks(Dates.plain(t), now), "Termin der Familie");
        Dates.done(t, true);
        check(Dates.done(t) && Dates.done(Dates.plain(t)) && !Dates.asks(Dates.plain(t), now) && Dates.plain(t).cancelled == 0, "Familie erledigt, nicht abgesagt");
        Dates.done(t, false);
        check(t.state == 0, "Familie doch nicht erledigt");
        t.state = 1;
        Dates.done(t, true);
        check(t.state == 1, "Absage der Familie bleibt");
        check(!After.key("t1", 5).equals(After.key("t1", 6)), "verschoben gilt als ungelesen");
        System.out.println("Fehler: " + bad);
    }
}
