package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/** Geburtstage: eingetragene der Familie und die der Kinder aus deren Profil. Ohne Oberfläche, siehe DatesPage. */
final class Birthdays {
    static final String NAME = "Geburtstag";
    /** So viele Tage vorher lässt sich erinnern. Am Tag selbst um neun, vorher am Abend. */
    static final int[] LEADS = {0, 1, 3, 7, 14};
    private static final int MORNING = 9;
    /** Ohne bekanntes Jahr steht der Tag in einem Schaltjahr, damit es auch den 29. Februar gibt. */
    static final int NO_YEAR = 2000;

    private Birthdays() {}

    static boolean is(Thing t) {
        return t.kind.equals(Thing.BIRTH);
    }

    static boolean year(Thing t) {
        return t.state == 0;
    }

    /** Der Geburtstag in diesem Jahr. Wer am 29. Februar geboren ist, feiert sonst am 28. */
    static long in(long born, int year) {
        return LocalDate.ofEpochDay(born).withYear(year).toEpochDay();
    }

    static long next(long born, long today) {
        int y = LocalDate.ofEpochDay(today).getYear();
        long d = in(born, y);
        return Math.max(born, d < today ? in(born, y + 1) : d);
    }

    static int age(long born, long day) {
        return LocalDate.ofEpochDay(day).getYear() - LocalDate.ofEpochDay(born).getYear();
    }

    static List<Integer> leads(Thing t) {
        List<Integer> l = new ArrayList<>();
        int i = t.log.indexOf('\n');
        for (String s : (i < 0 ? t.log : t.log.substring(0, i)).split(",")) if (s.matches("\\d{1,2}")) l.add(Integer.parseInt(s));
        return l;
    }

    static String note(Thing t) {
        int i = t.log.indexOf('\n');
        return i < 0 ? "" : t.log.substring(i + 1);
    }

    static void details(Thing t, Collection<Integer> leads, String note) {
        List<String> l = new ArrayList<>();
        for (int x : new TreeSet<>(leads)) l.add(x + "");
        t.log = String.join(",", l) + "\n" + note;
    }

    /** „wird 7“, ohne bekanntes Jahr leer. */
    static String turns(long born, boolean year, long day) {
        int n = age(born, day);
        return !year || n < 0 ? "" : n == 0 ? T.t("Tag der Geburt") : n == 1 ? T.t("wird 1 Jahr alt") : T.t("wird {0} Jahre alt", n);
    }

    /** Alle Geburtstage dieser Ablage in einem Zeitraum. name = Kind, null = Familie. */
    static List<Dates.Row> rows(Store s, String name, long from, long to, ZoneId z) {
        List<Dates.Row> l = new ArrayList<>();
        if (name != null) {
            if (s.hasBirthDay) add(l, s, null, name, s.settings.birthDay, true, "", from, to, z);
            return l;
        }
        if (s.rights != null && !s.sees(Rights.FAMILY_DATES)) return l;
        // Eine Notiz kann ein Geschenk verraten.
        for (Thing t : s.things) if (is(t)) add(l, s, t, t.title, t.at, year(t), s.role == Role.CHILD ? "" : note(t), from, to, z);
        return l;
    }

    private static void add(List<Dates.Row> l, Store s, Thing t, String name, long born, boolean year, String note, long from, long to, ZoneId z) {
        for (int y = LocalDate.ofEpochDay(from).getYear(), end = LocalDate.ofEpochDay(to).getYear(); y <= end; y++) {
            long d = in(born, y);
            if (d < from || d > to || year && d < born) continue;
            String turns = turns(born, year, d);
            l.add(new Dates.Row(s, t, Dates.start(d, z), true, name, NAME, turns + (turns.isEmpty() || note.isEmpty() ? "" : "\n") + note, Collections.singletonList(name), false));
        }
    }

    static List<Alarm> alarms(Thing t, long now, ZoneId z) {
        List<Alarm> l = new ArrayList<>();
        long today = Instant.ofEpochMilli(now).atZone(z).toLocalDate().toEpochDay();
        for (int before : leads(t)) {
            long d = next(t.at, today);
            for (int i = 0; i < 2; i++) {
                long when = SleepMath.at(LocalDate.ofEpochDay(d - before), (before == 0 ? MORNING : Life.EVENING) * 60, z);
                if (when > now) {
                    String turns = turns(t.at, year(t), d);
                    Alarm a = new Alarm(when, T.t("Geburtstag: {0}", t.title), (before == 0 ? T.t("Heute") : before == 1 ? T.t("Morgen") : T.t("In {0} Tagen", before)) + (turns.isEmpty() ? "" : ", " + turns), false, "");
                    a.open = 71;
                    l.add(a);
                    break;
                }
                d = next(t.at, d + 1);
            }
        }
        return l;
    }

    /** Aus „Oma hat Geburtstag“ oder „Geburtstag von Oma“ wird „Oma“. */
    static String name(String text) {
        String w = "(?iu)(?<!\\p{L})(?:der )?(?:geburtstag|" + java.util.regex.Pattern.quote(T.t(NAME)) + ")(?: von)?(?!\\p{L})";
        return text.replaceAll(w, " ").replaceAll("(?iu)(?<!\\p{L})(?:hat|ist)(?!\\p{L})", " ").replaceAll("\\s+", " ").replaceAll("^[\\s,.:]+|[\\s,.:]+$", "").trim();
    }

    static boolean heard(String text) {
        String s = text.toLowerCase(java.util.Locale.ROOT);
        return (s.matches("(?su).*\\bgeburtstag\\b.*") || s.contains(T.t(NAME).toLowerCase(java.util.Locale.ROOT))) && !s.contains("geburtstagsfeier") && !s.contains("geburtstagsparty");
    }
}
