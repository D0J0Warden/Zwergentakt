package app.zwergentakt;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** Eine fällige Erinnerung. Ohne Android-Klassen, damit sich die Termine auf dem PC testen lassen. */
final class Alarm {
    static final int[] LEADS = {-1, 0, 30, 120, 1440};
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
    /** Nur jetzt von Belang: lautlos, weckt kurz das Display und wird später nicht nachgeholt. */
    boolean glance;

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

    /** So viele Erinnerungen je Termin und so lange vorher gehen höchstens. */
    static final int MOST = 8, LONGEST = 60 * 1440;

    /** Minuten vorher, aufsteigend, leer = keine Erinnerung. */
    static List<Integer> leads(Appointment a) {
        java.util.TreeSet<Integer> l = new java.util.TreeSet<>();
        for (String s : a.leads.isEmpty() ? new String[0] : a.leads.split(",")) l.add(Integer.parseInt(s));
        if (l.isEmpty() && a.remind >= 0) l.add(a.remind);
        return new ArrayList<>(l);
    }

    static void leads(Appointment a, java.util.Collection<Integer> list) {
        java.util.TreeSet<Integer> l = new java.util.TreeSet<>(list);
        a.remind = -1;
        // Ältere Apps erinnern dann wenigstens einmal.
        for (int x : LEADS) if (!l.isEmpty() && x <= l.last()) a.remind = x;
        List<String> text = new ArrayList<>();
        for (int x : l) text.add(x + "");
        a.leads = l.size() == 1 && l.first() == a.remind ? "" : String.join(",", text);
    }

    /** Aus fremden Dateien nur gültige Werte übernehmen. */
    static String clean(String leads) {
        java.util.TreeSet<Integer> l = new java.util.TreeSet<>();
        for (String s : leads.split(",")) if (s.matches("\\d{1,5}") && Integer.parseInt(s) <= LONGEST && l.size() < MOST) l.add(Integer.parseInt(s));
        List<String> text = new ArrayList<>();
        for (int x : l) text.add(x + "");
        return String.join(",", text);
    }

    /** Zeitpunkt der Erinnerung. Ab einem halben Tag zählt die Uhrzeit, sonst wäre sie nach der Zeitumstellung verschoben. */
    static long before(long start, int lead, ZoneId z) {
        if (lead < 720) return start - lead * SleepMath.MIN;
        return Instant.ofEpochMilli(start).atZone(z).toLocalDateTime().minusMinutes(lead).atZone(z).toInstant().toEpochMilli();
    }

    private static long days(long from, long to, ZoneId z) {
        return Instant.ofEpochMilli(to).atZone(z).toLocalDate().toEpochDay() - Instant.ofEpochMilli(from).atZone(z).toLocalDate().toEpochDay();
    }

    /** Text der Erinnerung um at für den Termin um start. */
    private static String when(long at, long start, ZoneId z) {
        long d = days(at, start, z);
        return at == start ? T.t("Jetzt") : d == 0 ? T.t("Um {0} Uhr", clock(start, z)) : d == 1 ? T.t("Morgen um {0} Uhr", clock(start, z)) : T.t("In {0} Tagen um {1} Uhr", d, clock(start, z));
    }

    /** Wie „3 Tage“, „2 Std“ oder „1 Tag, 18:00 Uhr“ vor dem Termin um start. */
    static String name(int lead, long start, ZoneId z) {
        if (lead == 0) return T.t("Zur Zeit");
        long at = before(start, lead, z), d = days(at, start, z);
        if (lead >= 360 && d > 0) {
            String s = d == 1 ? T.t("1 Tag") : T.t("{0} Tage", d);
            return lead % 1440 == 0 ? s : T.t("{0}, {1} Uhr", s, clock(at, z));
        }
        return lead % 60 == 0 ? T.t("{0} Std", lead / 60) : T.t("{0} Min", lead);
    }

    /** Alle Erinnerungen nach dem Zeitpunkt after, je Termin und Vorlauf nur die nächste. */
    static List<Alarm> upcoming(List<Appointment> dates, List<Event> events, long after, ZoneId z) {
        return upcoming(dates, events, new ArrayList<>(), after, z);
    }

    /** Bei Hobbys steht dabei, was noch einzupacken ist. */
    static List<Alarm> upcoming(List<Appointment> dates, List<Event> events, List<Thing> things, long after, ZoneId z) {
        List<Alarm> out = new ArrayList<>();
        for (Appointment a : dates) {
            if (a.cancelled != 0) continue;
            for (int lead : leads(a)) {
                // Etwas früher suchen, weil ein Tag bei der Zeitumstellung 23 oder 25 Stunden hat.
                long start = next(a, after + lead * SleepMath.MIN - 120 * SleepMath.MIN, z);
                while (a.repeat > 0 && before(start, lead, z) <= after) start = next(a, start, z);
                long at = before(start, lead, z);
                if (at <= after) continue;
                Thing hobby = Hobby.of(things, a.title);
                List<String> pack = hobby == null ? new ArrayList<>() : Hobby.missing(hobby, Hobby.day(start, z));
                Alarm x = new Alarm(at, Visit.label(a.title), when(at, start, z) + (a.note.isEmpty() ? "" : ", " + a.note) + (pack.isEmpty() ? "" : ". " + T.t("Einpacken: {0}", String.join(", ", pack))), a.loud, "");
                if (hobby != null) x.open = 45;
                out.add(x);
            }
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            // Nur die letzte Gabe jedes Medikaments zählt.
            if (!Edition.shows(e.type) || e.type != Event.MEDICINE || !seen.add(e.text) || e.again == 0) continue;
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
