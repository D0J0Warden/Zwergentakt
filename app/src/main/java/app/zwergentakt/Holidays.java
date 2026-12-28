package app.zwergentakt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Schulferien je Bundesland und eigene freie Tage. Die Daten sind amtlich (Kultusministerkonferenz) und fest eingebaut,
 * damit die App dafür nichts abrufen muss. Bewegliche Ferientage legt jede Schule selbst fest, sie werden von Hand eingetragen.
 */
final class Holidays {
    static final String URL = "https://www.kmk.org/service/ferienregelung.html";
    /** Stand der Veröffentlichung. */
    static final String AS_OF = "2025-10-09";
    static final String[] CODES = {"BW", "BY", "BE", "BB", "HB", "HH", "HE", "MV", "NI", "NW", "RP", "SL", "SN", "ST", "SH", "TH"};
    static final String[] NAMES = {"Baden-Württemberg", "Bayern", "Berlin", "Brandenburg", "Bremen", "Hamburg", "Hessen", "Mecklenburg-Vorpommern", "Niedersachsen", "Nordrhein-Westfalen",
            "Rheinland-Pfalz", "Saarland", "Sachsen", "Sachsen-Anhalt", "Schleswig-Holstein", "Thüringen"};
    private static final String KINDS = "HWFOPS";
    private static final String[] TITLES = {"Herbstferien", "Weihnachtsferien", "Winterferien", "Osterferien", "Himmelfahrt und Pfingsten", "Sommerferien"};

    /** Land, dann je Zeitraum die Art (H, W, F, O, P, S) mit erstem und letztem Tag als JJMMTT. Schuljahre 2026/27 und 2027/28. */
    private static final String[] DATA = {
            "BW H261026-261030 H261031 W261223-270109 O270325 O270330-270403 P270518-270529 S270729-270911",
            "BY H261102-261106 W261224-270108 F270208-270212 O270322-270402 P270518-270528 S270802-270913",
            "BE H261019-261031 W261223-270102 F270201-270206 O270322-270402 P270507 P270518-270519 S270701-270814",
            "BB H261019-261030 W261223-270102 F270201-270206 O270322-270403 P270518 S270701-270814",
            "HB H261012-261024 W261223-270109 F270201-270202 O270322-270403 P270507 P270518 S270708-270818",
            "HH H261019-261030 W261221-270101 F270129 O270301-270312 P270507-270514 S270701-270811",
            "HE H261005-261017 W261223-270112 O270322-270402 S270628-270806",
            "MV H261015-261024 W261221-270102 F270208-270219 O270324-270402 P270507 P270514-270518 S270705-270814",
            "NI H261012-261024 W261223-270109 F270201-270202 O270322-270403 P270507 P270518 S270708-270818",
            "NW H261017-261031 W261223-270106 O270322-270403 P270518 S270719-270831",
            "RP H261005-261016 W261223-270108 O270322-270402 S270628-270806",
            "SL H261005-261016 W261221-261231 F270208-270212 O270330-270409 S270628-270806",
            "SN H261012-261024 W261223-270102 F270208-270219 O270326-270402 P270507 P270515-270518 S270710-270820",
            "ST H261019-261030 W261221-270102 F270201-270206 O270322-270327 P270515-270522 S270710-270820",
            "SH H261012-261024 W261221-270106 O270330-270410 P270507 S270703-270814",
            "TH H261012-261024 W261223-270102 F270201-270206 O270322-270403 P270507 S270710-270820",
            "BW H271102-271106 W271223-280108 O280413 O280418-280422 P280606-280617 S280727-280909",
            "BY H271102-271105 W271224-280107 F280228-280303 O280410-280421 P280606-280616 S280731-280911",
            "BE H271011-271023 W271222-271231 F280131-280205 O280410-280422 P280526 P280601-280602 S280701-280812",
            "BB H271011-271023 W271223-271231 F280131-280205 O280410-280422 S280629-280812",
            "HB H271018-271030 W271223-280108 F280131-280201 O280410-280422 P280526 P280606 S280720-280830",
            "HH H271011-271022 W271220-271231 F280128 O280306-280317 P280522-280526 S280703-280811",
            "HE H271004-271016 W271223-280111 O280403-280414 S280703-280811",
            "MV H271014-271023 W271222-280104 F280205-280217 F280218 O280412-280421 P280526 P280602-280606 S280626-280805",
            "NI H271016-271030 W271223-280108 F280131-280201 O280410-280422 P280526 P280606 S280720-280830",
            "NW H271023-271106 W271224-280108 O280410-280422 S280710-280822",
            "RP H271004-271015 W271223-280107 O280410-280421 S280703-280811",
            "SL H271004-271015 W271220-271231 F280221-280229 O280412-280421 S280703-280811",
            "SN H271011-271023 W271223-280101 F280214-280226 O280414-280422 P280526 S280722-280901",
            "ST H271018-271023 W271220-271231 F280207-280212 O280410-280422 P280603-280610 S280722-280901",
            "SH H271011-271023 W271223-280108 O280403-280415 P280526 S280624-280804",
            "TH H271009-271023 W271223-271231 F280207-280212 O280403-280415 P280526 S280722-280901"
    };

    static final class Span {
        final String title;
        /** Erster und letzter Tag. */
        final long from, to;
        /** Der selbst eingetragene Tag dazu, sonst null. */
        final Thing own;

        Span(String title, long from, long to, Thing own) {
            this.title = title;
            this.from = from;
            this.to = to;
            this.own = own;
        }

        boolean has(long day) {
            return day >= from && day <= to;
        }
    }

    private Holidays() {}

    private static long day(String s) {
        return LocalDate.of(2000 + Integer.parseInt(s.substring(0, 2)), Integer.parseInt(s.substring(2, 4)), Integer.parseInt(s.substring(4, 6))).toEpochDay();
    }

    static List<Span> official(String land) {
        List<Span> out = new ArrayList<>();
        for (String line : DATA) {
            String[] parts = line.split(" ");
            if (!parts[0].equals(land)) continue;
            for (int i = 1; i < parts.length; i++) {
                String[] days = parts[i].substring(1).split("-");
                long from = day(days[0]), to = day(days[days.length - 1]);
                int kind = KINDS.indexOf(parts[i].charAt(0));
                // Bayern und Hamburg nennen sie Frühjahrsferien.
                boolean spring = land.equals("BY") && kind == 2 || land.equals("HH") && kind == 3;
                out.add(new Span(from == to ? "Unterrichtsfreier Tag" : spring ? "Frühjahrsferien" : TITLES[kind], from, to, null));
            }
        }
        return out;
    }

    /** Das gewählte Bundesland eines Kindes, leer = keines. */
    static String land(List<Thing> things) {
        for (Thing t : things) if (t.kind.equals(Thing.LAND)) return t.text;
        return "";
    }

    static String name(String land) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(land)) return NAMES[i];
        return "";
    }

    /** Amtliche und eigene freie Tage, die bis dahin noch nicht vorbei sind, nach Beginn. */
    static List<Span> from(List<Thing> things, long day) {
        List<Span> out = official(land(things));
        for (Thing t : things) if (t.kind.equals(Thing.OFF)) out.add(new Span(t.title, t.at, t.at + Math.max(1, t.count) - 1, t));
        out.removeIf(s -> s.to < day);
        out.sort((x, y) -> Long.compare(x.from, y.from));
        return out;
    }

    /** Was an diesem Tag frei macht, sonst null. */
    static Span on(List<Thing> things, long day) {
        for (Span s : from(things, day)) if (s.has(day)) return s;
        return null;
    }

    /** Zeiträume, in denen alle frei haben, als erster und letzter Tag. */
    static List<long[]> common(List<List<Span>> all) {
        List<long[]> out = new ArrayList<>();
        for (int k = 0; k < all.size(); k++) {
            List<long[]> next = new ArrayList<>();
            for (Span s : all.get(k)) {
                if (k == 0) next.add(new long[] {s.from, s.to});
                else for (long[] o : out) if (o[0] <= s.to && s.from <= o[1]) next.add(new long[] {Math.max(o[0], s.from), Math.min(o[1], s.to)});
            }
            out = next;
        }
        out.sort((x, y) -> Long.compare(x[0], y[0]));
        return out;
    }

    /** Letzter Tag, für den es amtliche Daten gibt. */
    static long known() {
        long n = 0;
        for (Span s : official(CODES[0])) n = Math.max(n, s.to);
        return n;
    }

    /** Der erste Schultag nach längeren Ferien, 0 = zu kurz für eine Erinnerung. */
    static long back(Span s) {
        if (s.to - s.from < 4) return 0;
        long d = s.to + 1;
        while (LocalDate.ofEpochDay(d).getDayOfWeek().getValue() >= DayOfWeek.SATURDAY.getValue()) d++;
        return d;
    }
}
