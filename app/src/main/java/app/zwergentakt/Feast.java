package app.zwergentakt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Die Feiertage in Deutschland, je Jahr und Bundesland berechnet, damit die App dafür nichts abrufen muss.
 * Oster- und Pfingstsonntag sind nur in Brandenburg gesetzlich, stehen aber überall, weil sie ohnehin Sonntage sind.
 */
final class Feast {
    static final String NAME = "Feiertage";
    /** Wahl je Handy: wie bei den Schulferien der Kinder, nur bundesweite, keine. Sonst ein Kürzel aus Holidays. */
    static final String AUTO = "", NATION = "DE", NONE = "-";

    static final class Day {
        final String name;
        /** Gilt nur in manchen Gemeinden des Landes. */
        final boolean partly;

        Day(String name, boolean partly) {
            this.name = name;
            this.partly = partly;
        }
    }

    private Feast() {}

    /** Ostersonntag nach der Formel von Gauß in der Fassung von Lichtenberg. */
    static LocalDate easter(int year) {
        int k = year / 100, m = 15 + (3 * k + 3) / 4 - (8 * k + 13) / 25, s = 2 - (3 * k + 3) / 4, a = year % 19, d = (19 * a + m) % 30, r = (d + a / 11) / 29;
        int og = 21 + d - r, sz = 7 - (year + year / 4 + s) % 7;
        return LocalDate.of(year, 3, 1).plusDays(og + 7 - (og - sz) % 7 - 1);
    }

    private static boolean in(String land, String lands) {
        return !land.isEmpty() && (" " + lands + " ").contains(" " + land + " ");
    }

    private static void put(Map<Long, Day> m, LocalDate d, String name, boolean partly) {
        m.putIfAbsent(d.toEpochDay(), new Day(name, partly));
    }

    /** @param land Kürzel aus Holidays, leer = nur was überall gilt */
    static Map<Long, Day> year(String land, int y) {
        Map<Long, Day> m = new TreeMap<>();
        LocalDate easter = easter(y);
        put(m, LocalDate.of(y, 1, 1), "Neujahr", false);
        if (in(land, "BW BY ST")) put(m, LocalDate.of(y, 1, 6), "Heilige Drei Könige", false);
        if (in(land, "BE") || in(land, "MV") && y >= 2023) put(m, LocalDate.of(y, 3, 8), "Internationaler Frauentag", false);
        put(m, easter.minusDays(2), "Karfreitag", false);
        put(m, easter, "Ostersonntag", false);
        put(m, easter.plusDays(1), "Ostermontag", false);
        put(m, LocalDate.of(y, 5, 1), "Tag der Arbeit", false);
        // Zwei Tage, die Berlin nur einmal frei gibt.
        if (in(land, "BE") && y == 2025) put(m, LocalDate.of(y, 5, 8), "80. Jahrestag der Befreiung", false);
        if (in(land, "BE") && y == 2028) put(m, LocalDate.of(y, 6, 17), "75. Jahrestag des Volksaufstands", false);
        put(m, easter.plusDays(39), "Christi Himmelfahrt", false);
        put(m, easter.plusDays(49), "Pfingstsonntag", false);
        put(m, easter.plusDays(50), "Pfingstmontag", false);
        if (in(land, "BW BY HE NW RP SL SN TH")) put(m, easter.plusDays(60), "Fronleichnam", in(land, "SN TH"));
        if (in(land, "BY")) put(m, LocalDate.of(y, 8, 8), "Augsburger Friedensfest", true);
        if (in(land, "SL BY")) put(m, LocalDate.of(y, 8, 15), "Mariä Himmelfahrt", in(land, "BY"));
        if (in(land, "TH")) put(m, LocalDate.of(y, 9, 20), "Weltkindertag", false);
        put(m, LocalDate.of(y, 10, 3), "Tag der Deutschen Einheit", false);
        if (in(land, "BB HB HH MV NI SN ST SH TH")) put(m, LocalDate.of(y, 10, 31), "Reformationstag", false);
        if (in(land, "BW BY NW RP SL")) put(m, LocalDate.of(y, 11, 1), "Allerheiligen", false);
        // Der Mittwoch vor dem 23. November.
        if (in(land, "SN")) put(m, LocalDate.of(y, 11, 23).with(TemporalAdjusters.previous(DayOfWeek.WEDNESDAY)), "Buß- und Bettag", false);
        put(m, LocalDate.of(y, 12, 25), "1. Weihnachtstag", false);
        put(m, LocalDate.of(y, 12, 26), "2. Weihnachtstag", false);
        return m;
    }

    /** Ob an dem Tag im ganzen Land frei ist. Ohne Bundesland weiß die App es nicht. */
    static Day on(String land, long day) {
        Day d = land.isEmpty() ? null : year(land, LocalDate.ofEpochDay(day).getYear()).get(day);
        return d == null || d.partly ? null : d;
    }

    /** Die Feiertage eines Zeitraums, übersetzt. Gilt einer nicht in allen Ländern, steht dabei, in welchen. */
    static Map<Long, Day> between(Collection<String> lands, long from, long to) {
        Map<Long, Day> out = new TreeMap<>();
        for (int y = LocalDate.ofEpochDay(from).getYear(); y <= LocalDate.ofEpochDay(to).getYear(); y++) {
            Map<Long, List<String>> where = new TreeMap<>();
            Map<Long, Day> days = new TreeMap<>();
            for (String land : lands) for (Map.Entry<Long, Day> e : year(land, y).entrySet()) {
                if (e.getKey() < from || e.getKey() > to) continue;
                where.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(Holidays.name(land));
                Day old = days.get(e.getKey());
                if (old == null || old.partly) days.put(e.getKey(), e.getValue());
            }
            for (Map.Entry<Long, Day> e : days.entrySet()) {
                Day d = e.getValue();
                List<String> l = where.get(e.getKey());
                String s = T.t(d.name);
                if (l.size() < lands.size()) s += " (" + String.join(", ", l) + ")";
                out.put(e.getKey(), new Day(d.partly ? T.t("{0}, nicht überall", s) : s, d.partly));
            }
        }
        return out;
    }
}
