package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Was bei einem Termin ansteht, etwa eine U-Untersuchung und mehrere Impfungen zusammen. Alles steht mit „ + “ getrennt im Titel.
 * So bleibt der Termin auch auf Handys mit älteren Versionen lesbar und beim Abgleich vollständig.
 */
final class Visit {
    static final String VACCINE = "Impfung: ";
    private static final String AND = " + ";

    private Visit() {}

    /** Ein Vorschlag für den Termin. */
    static final class Option {
        /** Name im Titel und Kennung zum Abhaken. */
        final String name, key;
        /** Passt gut zum Tag. Sonst nur möglich, etwa zum Nachholen. */
        final boolean due;

        Option(String name, String key, boolean due) {
            this.name = name;
            this.key = key;
            this.due = due;
        }
    }

    static List<String> parts(String title) {
        List<String> l = new ArrayList<>();
        for (String s : title.split(" \\+ ")) if (!s.trim().isEmpty() && !l.contains(s.trim())) l.add(s.trim());
        return l;
    }

    static String title(Collection<String> parts) {
        return String.join(AND, parts);
    }

    static boolean has(String title, String part) {
        return parts(title).contains(part);
    }

    static int checkup(String part) {
        return Arrays.asList(Guide.CHECKUPS).indexOf(part);
    }

    /** U-Untersuchung oder Impfung, also nichts frei Eingetragenes. */
    static boolean known(String part) {
        return checkup(part) >= 0 || part.startsWith(VACCINE);
    }

    /** Kurzer Name einer Impfung ohne die Aufzählung in Klammern. */
    static String brief(String part) {
        String s = T.t(part.startsWith(VACCINE) ? part.substring(VACCINE.length()) : part);
        return s.replaceAll(" \\(.*?\\)", "");
    }

    /** Überschrift zum Anzeigen, etwa „U5, 3 Impfungen“. */
    static String label(String title) {
        List<String> parts = parts(title), out = new ArrayList<>();
        int vaccines = 0;
        String one = "";
        for (String p : parts) {
            if (p.startsWith(VACCINE)) {
                vaccines++;
                one = p;
            } else out.add(T.t(p));
        }
        if (vaccines == 1) out.add(T.t(VACCINE + "x").replaceAll("x$", "") + brief(one));
        else if (vaccines > 1) out.add(T.t("{0} Impfungen", vaccines));
        return String.join(", ", out);
    }

    /** Die einzelnen Impfungen, wenn die Überschrift nur ihre Zahl nennt, sonst leer. */
    static String detail(String title) {
        List<String> l = new ArrayList<>();
        for (String p : parts(title)) if (p.startsWith(VACCINE)) l.add(brief(p));
        return l.size() < 2 ? "" : String.join("\n", l);
    }

    /** Kennungen zum Abhaken von allem, was in diesem Termin steckt. */
    static Set<String> keys(String title, SleepMath.Settings s) {
        Set<String> keys = new LinkedHashSet<>();
        List<String> parts = parts(title);
        for (String p : parts) if (checkup(p) >= 0) keys.add(p);
        for (Vaccines.Dose d : Vaccines.of(s)) if (parts.contains(VACCINE + d.name)) keys.add(d.key);
        return keys;
    }

    /** Wann diese Untersuchung oder Impfung schon geplant ist, sonst 0. */
    static long planned(String part, List<Appointment> dates, Appointment except, long now) {
        for (Appointment t : dates) if (t != except && t.cancelled == 0 && t.at > now && has(t.title, part)) return t.at;
        return 0;
    }

    /**
     * Vorschläge für einen Termin an diesem Tag: was dann laut Kalender möglich, noch nicht erledigt und nicht anders geplant ist.
     * @param except dieser Termin wird gerade bearbeitet
     */
    static List<Option> options(SleepMath.Settings s, Set<String> done, List<Appointment> dates, Appointment except, LocalDate day, long now, ZoneId z) {
        List<Option> l = new ArrayList<>();
        LocalDate birth = LocalDate.ofEpochDay(s.birthDay);
        boolean next = false;
        for (int i = 0; i < Guide.CHECKUPS.length; i++) {
            String name = Guide.CHECKUPS[i];
            int phase = Guide.phase(i, birth, day);
            if (phase == 4 || done.contains(name) || planned(name, dates, except, now) != 0) continue;
            // Dazu die nächste, wenn sie in den kommenden drei Monaten beginnt. Der Termin rückt dann in ihren Zeitraum.
            boolean soon = phase == 0 && !next && !Guide.checkup(i, birth)[0].isAfter(day.plusMonths(3));
            if (phase == 0) next = true;
            if (phase > 0 || soon) l.add(new Option(name, name, true));
        }
        Set<String> series = new LinkedHashSet<>();
        for (Vaccines.Dose d : Vaccines.of(s)) {
            if (done.contains(d.key) || day.isBefore(d.from) || d.until != null && day.isAfter(d.until)) continue;
            String name = VACCINE + d.name, kind = d.key.replaceAll("[0-9e]$", "");
            long at = planned(name, dates, except, now);
            boolean due = !d.from.plusMonths(2).isBefore(day);
            // Zwei Dosen derselben Impfung gehören nie in einen Termin.
            if (at != 0) {
                if (day.isBefore(Instant.ofEpochMilli(at).atZone(z).toLocalDate().plusWeeks(4))) series.add(kind);
                continue;
            }
            if (due && !series.add(kind)) continue;
            l.add(new Option(name, d.key, due));
        }
        return l;
    }

    /** Vergangene Termine der letzten 30 Tage, bei denen noch etwas abzuhaken ist. */
    static List<Appointment> open(List<Appointment> dates, Set<String> done, SleepMath.Settings s, long now) {
        List<Appointment> l = new ArrayList<>();
        for (Appointment t : dates) {
            if (t.cancelled == 0 && t.repeat == 0 && t.at < now && t.at > now - 30 * SleepMath.DAY && !done.containsAll(keys(t.title, s))) l.add(t);
        }
        return l;
    }
}
