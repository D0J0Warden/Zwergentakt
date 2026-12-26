package app.zwergentakt;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** Eine fällige Erinnerung. Ohne Android-Klassen, damit sich die Termine auf dem PC testen lassen. */
final class Alarm {
    static final int[] LEADS = {-1, 0, 30, 120, 1440};
    static final String[] LEAD_NAMES = {"Keine", "Zur Zeit", "30 Min", "2 Std", "1 Tag"};
    static final String[] REPEATS = {"Einmalig", "Täglich", "Wöchentlich", "Monatlich"};

    final long at;
    final String title, text;
    /** Klingelt wie ein Wecker, sonst nur eine Benachrichtigung. */
    final boolean loud;
    /** Kennung des Medikaments, das mit einem Tipp wieder eingetragen werden kann, sonst leer. */
    final String medicine;
    /** Kind, zu dem die Erinnerung gehört. */
    int child;
    /** Seite, die sich beim Antippen öffnet, 0 = Heute. */
    int open;
    /** Auf diesem Handy selbst gestellt, klingelt auch im Arbeitsmodus. */
    boolean own;

    Alarm(long at, String title, String text, boolean loud, String medicine) {
        this.at = at;
        this.title = title;
        this.text = text;
        this.loud = loud;
        this.medicine = medicine;
    }

    /** Beginn des nächsten Termins nach t; bei einmaligen Terminen immer deren Zeit. */
    static long next(Appointment a, long t, ZoneId z) {
        if (a.repeat == 0 || a.at > t) return a.at;
        ZonedDateTime first = Instant.ofEpochMilli(a.at).atZone(z);
        long days = Math.max(0, (t - a.at) / SleepMath.DAY);
        long n = a.repeat == 1 ? days : a.repeat == 2 ? days / 7 : days / 31;
        for (; ; n++) {
            ZonedDateTime d = a.repeat == 1 ? first.plusDays(n) : a.repeat == 2 ? first.plusWeeks(n) : first.plusMonths(n);
            if (d.toInstant().toEpochMilli() > t) return d.toInstant().toEpochMilli();
        }
    }

    /** Alle Erinnerungen nach dem Zeitpunkt after, je Termin nur die nächste. */
    static List<Alarm> upcoming(List<Appointment> dates, List<Event> events, long after, ZoneId z) {
        List<Alarm> out = new ArrayList<>();
        for (Appointment a : dates) {
            if (a.cancelled != 0 || a.remind < 0) continue;
            long lead = a.remind * SleepMath.MIN, start = next(a, after + lead, z);
            if (start - lead <= after) continue;
            out.add(new Alarm(start - lead, Visit.label(a.title), (a.remind == 0 ? T.t("Jetzt") : a.remind == 1440 ? T.t("Morgen um {0} Uhr", clock(start, z)) : T.t("Um {0} Uhr", clock(start, z)))
                    + (a.note.isEmpty() ? "" : ", " + a.note), a.loud, ""));
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            // Nur die letzte Gabe jedes Medikaments zählt.
            if (e.type != Event.MEDICINE || !seen.add(e.text) || e.again == 0) continue;
            long at = e.at + e.again * 60 * SleepMath.MIN;
            if (at > after) out.add(new Alarm(at, e.text, T.t("Letzte Gabe um {0} Uhr", clock(e.at, z)), e.loud, e.id));
        }
        out.sort((x, y) -> Long.compare(x.at, y.at));
        return out;
    }

    private static String clock(long t, ZoneId z) {
        return Instant.ofEpochMilli(t).atZone(z).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }
}
