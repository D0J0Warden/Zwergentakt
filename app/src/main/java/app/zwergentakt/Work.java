package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Arbeitsmodus: Wann dieses Handy still bleibt. Ohne Android-Klassen, damit sich die Zeiten auf dem PC testen lassen. */
final class Work {
    private static final long HOUR = 60 * SleepMath.MIN;

    /** Schaltet sich an den Arbeitstagen selbst ein. */
    boolean plan;
    /** Bit 0 = Montag bis Bit 6 = Sonntag, Minuten seit Mitternacht. Endet die Arbeit vor dem Beginn, dann am nächsten Tag. */
    int days = 31, from = 8 * 60, to = 17 * 60;
    /** Erinnerungen an Medikamente kommen trotzdem. */
    boolean medicine = true;
    /** Von Hand eingeschaltet bis. */
    long until;
    /** Für den laufenden Arbeitstag von Hand ausgeschaltet bis. */
    long off;

    private long start(LocalDate d, ZoneId z) {
        return SleepMath.at(d, from, z);
    }

    private long end(LocalDate d, ZoneId z) {
        return SleepMath.at(to <= from ? d.plusDays(1) : d, to, z);
    }

    private boolean works(LocalDate d) {
        return (days >> d.getDayOfWeek().getValue() - 1 & 1) == 1;
    }

    private static LocalDate date(long t, ZoneId z) {
        return Instant.ofEpochMilli(t).atZone(z).toLocalDate();
    }

    /** Ende der Arbeitszeit, in der t liegt, sonst 0. */
    private long shift(long t, ZoneId z) {
        if (!plan) return 0;
        long end = 0;
        for (LocalDate d = date(t, z).minusDays(1); !d.isAfter(date(t, z)); d = d.plusDays(1)) {
            if (works(d) && start(d, z) <= t && t < end(d, z)) end = end(d, z);
        }
        return end;
    }

    /** Bis wann das Handy still bleibt, 0 = es meldet sich. */
    long quiet(long t, ZoneId z) {
        return Math.max(until > t ? until : 0, t >= off ? shift(t, z) : 0);
    }

    /** Der nächste Wechsel nach t, 0 = keiner. */
    long next(long t, ZoneId z) {
        long end = quiet(t, z);
        if (end > 0 || !plan) return end;
        for (int i = 0; i <= 7; i++) {
            LocalDate d = date(t, z).plusDays(i);
            if (works(d) && start(d, z) > t) return start(d, z);
        }
        return 0;
    }

    /** Ein Tipp: aus oder an. Von Hand endet der Modus zum üblichen Feierabend, spätestens nach acht Stunden, damit ihn niemand vergisst. */
    void toggle(long t, ZoneId z) {
        if (quiet(t, z) > 0) {
            until = 0;
            off = shift(t, z);
            return;
        }
        off = 0;
        if (shift(t, z) > 0) return;
        long end = SleepMath.at(date(t, z), to, z);
        until = end > t && end - t <= 8 * HOUR ? end : t + 8 * HOUR;
    }
}
