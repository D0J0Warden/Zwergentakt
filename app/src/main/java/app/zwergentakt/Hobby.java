package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Rechnet mit Hobbys. Die Termine sind gewöhnliche Termine, die genauso heißen wie das Hobby.
 * So erinnern auch Handys mit älterer App daran. Ohne Android-Klassen, damit es sich auf dem PC testen lässt.
 */
final class Hobby {
    private static final String PACKED = "✓ ";

    private Hobby() {}

    /** Ein Termin eines Hobbys an einem bestimmten Tag. */
    static final class Date {
        final Appointment date;
        final long at;

        Date(Appointment date, long at) {
            this.date = date;
            this.at = at;
        }
    }

    /** Das Hobby mit diesem Namen oder null. */
    static Thing of(List<Thing> all, String name) {
        for (Thing t : all) if (t.kind.equals(Thing.HOBBY) && t.title.equals(name)) return t;
        return null;
    }

    /** „ + “ trennt in Terminen mehrere Anlässe und darf deshalb nicht im Namen stehen. */
    static String name(String s) {
        return s.replaceAll("\\s*\\+\\s*", " & ").trim();
    }

    /** Was gebraucht wird, ohne die Haken. */
    static List<String> needs(Thing t) {
        List<String> l = new ArrayList<>();
        for (String s : Life.lines(t.log)) l.add(plain(s));
        return l;
    }

    private static String plain(String line) {
        return line.startsWith(PACKED) ? line.substring(PACKED.length()) : line;
    }

    /** Was für den Termin an diesem Tag noch nicht eingepackt ist. Haken gelten nur für einen Tag, danach ist alles wieder offen. */
    static List<String> missing(Thing t, long day) {
        List<String> l = new ArrayList<>();
        for (String s : Life.lines(t.log)) if (t.at != day || !s.startsWith(PACKED)) l.add(plain(s));
        return l;
    }

    /** Hakt eine Sache für den Termin an diesem Tag an oder wieder ab. */
    static void pack(Thing t, String need, long day) {
        List<String> open = missing(t, day), l = new ArrayList<>();
        for (String s : needs(t)) l.add(open.contains(s) == s.equals(need) ? PACKED + s : s);
        t.log = String.join("\n", l);
        t.at = day;
    }

    /** Neue Liste, Haken bleiben an dem, was es weiter gibt. */
    static void needs(Thing t, List<String> list) {
        List<String> open = missing(t, t.at), had = needs(t), l = new ArrayList<>();
        for (String s : new java.util.LinkedHashSet<>(list)) l.add(had.contains(s) && !open.contains(s) ? PACKED + s : s);
        t.log = String.join("\n", l);
    }

    /** Alle Termine von Hobbys zwischen zwei Tagen, beide zählen mit, nach Zeit. */
    static List<Date> between(List<Thing> things, List<Appointment> dates, long from, long to, ZoneId z) {
        long start = LocalDate.ofEpochDay(from).atStartOfDay(z).toInstant().toEpochMilli(), end = LocalDate.ofEpochDay(to + 1).atStartOfDay(z).toInstant().toEpochMilli();
        List<Date> l = new ArrayList<>();
        for (Appointment a : dates) {
            if (of(things, a.title) == null) continue;
            long at = Alarm.next(a, start - 1, z);
            while (at >= start && at < end) {
                l.add(new Date(a, at));
                if (a.repeat == 0) break;
                at = Alarm.next(a, at, z);
            }
        }
        l.sort((x, y) -> Long.compare(x.at, y.at));
        return l;
    }

    /** Der nächste Termin dieses Hobbys, der stattfindet, 0 = keiner. */
    static long next(Thing t, List<Appointment> dates, long now, ZoneId z) {
        long best = 0;
        for (Appointment a : dates) {
            if (a.cancelled != 0 || !a.title.equals(t.title)) continue;
            long at = Alarm.next(a, now, z);
            if (at > now && (best == 0 || at < best)) best = at;
        }
        return best;
    }

    static long day(long at, ZoneId z) {
        return Instant.ofEpochMilli(at).atZone(z).toLocalDate().toEpochDay();
    }

    /** Benennt das Hobby samt seinen Terminen um. */
    static void rename(Store s, Thing t, String name) {
        if (!t.title.isEmpty()) for (Appointment a : s.appointments) if (a.title.equals(t.title)) a.title = name;
        t.title = name;
    }
}
