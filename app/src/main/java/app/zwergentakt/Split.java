package app.zwergentakt;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Teilt einen gesprochenen oder fotografierten Text nach festen Regeln in einzelne Einträge: nach Tagen, Fächern und Schulstunden.
 * Es rechnet kein Sprachmodell mit. Alles sind Vorschläge, gespeichert wird erst nach dem Prüfen, siehe Capture.
 */
final class Split {
    /** Was der Text enthält. NOTE liegt in der Vergangenheit, alles andere in der Zukunft. */
    static final int MEAL = 0, SCHOOL = 1, TASK = 2, EXAM = 3, CLOSED = 4, NOTE = 5, DATE = 6, DUE = 7;
    static final long NONE = Long.MIN_VALUE;

    /** Ein Vorschlag. day = epochDay, bei SCHOOL der Wochentag 1 bis 7, NONE = nicht erkannt. */
    static final class Part {
        long day;
        String text, more;
        /** Bei EXAM die Art aus Exams.NAMES ab 1, bei CLOSED die Zahl der Tage. */
        int type;

        Part(long day, String text, String more, int type) {
            this.day = day;
            this.text = text;
            this.more = more;
            this.type = type;
        }
    }

    /** Heute, morgen, übermorgen, gestern, vorgestern in der Reihenfolge von T.CODES. */
    private static final String[][] NEAR = {{"heute", "morgen", "übermorgen", "gestern", "vorgestern"}, {"today", "tomorrow", "day after tomorrow", "yesterday", "day before yesterday"},
            {"aujourd'hui", "demain", "après-demain", "hier", "avant-hier"}, {"hoy", "mañana", "pasado mañana", "ayer", "anteayer"}, {"oggi", "domani", "dopodomani", "ieri", "l'altro ieri"},
            {"dzisiaj", "jutro", "pojutrze", "wczoraj", "przedwczoraj"}, {"dnes", "zítra", "pozítří", "včera", "předevčírem"}, {"vandaag", "morgen", "overmorgen", "gisteren", "eergisteren"},
            {"hoje", "amanhã", "depois de amanhã", "ontem", "anteontem"}, {"bugün", "yarın", "öbür gün", "dün", "evvelsi gün"}, {"сьогодні", "завтра", "післязавтра", "вчора", "позавчора"},
            {"сегодня", "завтра", "послезавтра", "вчера", "позавчера"}, {"اليوم", "غدًا", "بعد غد", "أمس", "أول أمس"}};
    private static final int[] BY = {0, 1, 2, -1, -2};
    private static final String[] SHORT = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
    /** Steht vor oder zwischen Tagen und gehört nicht zum Eintrag. */
    private static final String LEAD = "(?:(?:bis|zum|am|ab|für|von|vom|den|dem|der|und|dann|danach|also|gibt|es|nächsten|nächste|nächster|kommenden|kommende|by|on|for|until|the|next|and|then|pour|le|el|para|il|per|voor|op|na|do)\\b\\s*)*";
    /** Fächer, an denen ein Text ohne Satzzeichen zerfällt. Lesen und Schreiben fehlen bei Hausaufgaben, dort sind sie meist Tätigkeiten. */
    private static final List<String> SUBJECTS = Arrays.asList("Mathematik", "Mathe", "Deutsch", "Englisch", "Französisch", "Latein", "Spanisch", "Italienisch", "Russisch", "Türkisch", "Sachunterricht", "Sachkunde", "HSU", "Schulgarten", "Sport",
            "Schwimmen", "Kunst", "Musik", "Religion", "Ethik", "Werken", "Biologie", "Bio", "Physik", "Chemie", "Geschichte", "Erdkunde", "Geografie", "Geographie", "Politik", "Sozialkunde", "Gemeinschaftskunde", "Wirtschaft",
            "Informatik", "Technik", "Förderunterricht", "Klassenrat", "Hauswirtschaft", "Textilgestaltung", "Naturwissenschaften", "Philosophie", "Chor", "Freistunde", "Freiarbeit", "Wochenplan",
            "Maths", "Math", "English", "German", "French", "Spanish", "Science", "History", "Geography", "Art", "Music", "Biology", "Physics", "Chemistry");
    private static final String[] MONTHS = {"januar|jänner|january", "februar|february", "märz|maerz|march", "april", "mai|may", "juni|june", "juli|july", "august", "september", "oktober|october", "november", "dezember|december"};

    private Split() {}

    // ---------------------------------------------------------------- Tage finden

    private static final class Mark {
        final int from, to;
        final long day;
        /** Wochentag 1 bis 7, 0 = nur als Datum genannt. */
        final int week;

        Mark(int from, int to, long day, int week) {
            this.from = from;
            this.to = to;
            this.day = day;
            this.week = week;
        }
    }

    static Map<String, Integer> weekdays() {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Locale l : new Locale[] {T.locale(), Locale.GERMAN, Locale.ENGLISH})
            for (DayOfWeek d : DayOfWeek.values()) m.putIfAbsent(d.getDisplayName(TextStyle.FULL_STANDALONE, l).toLowerCase(Locale.ROOT).replaceAll("[’ʼ]", "'"), d.getValue());
        m.put("sonnabend", 6);
        return m;
    }

    private static String quoted(Collection<String> words) {
        List<String> l = new ArrayList<>(words);
        // Das längere zuerst, sonst träfe „morgen“ schon in „übermorgen“.
        l.sort((a, b) -> b.length() - a.length());
        StringBuilder b = new StringBuilder();
        for (String s : l) b.append(b.length() == 0 ? "" : "|").append(Pattern.quote(s));
        return b.toString();
    }

    /**
     * Alle Tage im Text in ihrer Reihenfolge. „Montag, den 12.1.“ ist einer.
     * @param monday erster Tag der gemeinten Woche, null = der nächste passende Tag
     */
    private static List<Mark> marks(String s, LocalDate today, LocalDate monday, boolean past) {
        List<Mark> found = new ArrayList<>();
        String low = s.toLowerCase(Locale.ROOT).replaceAll("[’ʼ]", "'"), edge = "(?<![\\p{L}\\d])", end = "(?![\\p{L}\\d])";
        if (low.length() != s.length()) low = s;
        Map<String, Integer> week = weekdays();
        // „montags“ und „Montagnachmittag“ zählen auch, „Freitags“ ebenso.
        Matcher m = Pattern.compile(edge + "(" + quoted(week.keySet()) + ")(?:s|e|abend|morgen|nachmittag|mittag|früh)?" + end).matcher(low);
        while (m.find()) found.add(new Mark(m.start(), m.end(), day(week.get(m.group(1)), today, monday, past), week.get(m.group(1))));
        // Kurzformen nur am Anfang einer Zeile, sonst wäre jedes „so“ ein Sonntag.
        m = Pattern.compile("(?m)^[ \\t]*(Mo|Di|Mi|Do|Fr|Sa|So|MO|DI|MI|DO|FR|SA|SO)(?=[ .:,\\t-]|$)\\.?").matcher(s);
        while (m.find()) {
            int d = Arrays.asList(SHORT).indexOf(m.group(1).charAt(0) + m.group(1).substring(1).toLowerCase(Locale.ROOT)) + 1;
            found.add(new Mark(m.start(1), m.end(), day(d, today, monday, past), d));
        }
        m = Pattern.compile("(?<![\\d.,])([0-3]?\\d)\\. ?([01]?\\d)\\.(?: ?(20\\d\\d|\\d\\d(?![\\d.:])))?(?!\\d)").matcher(s);
        while (m.find()) date(found, m.start(), m.end(), m.group(1), m.group(2), m.group(3), today, past);
        for (int i = 0; i < MONTHS.length; i++) {
            m = Pattern.compile("(?<!\\d)([0-3]?\\d)\\.? ?(?:" + MONTHS[i] + ")" + end + "(?: (20\\d\\d))?").matcher(low);
            while (m.find()) date(found, m.start(), m.end(), m.group(1), i + 1 + "", m.group(2), today, past);
        }
        int lang = Math.max(0, Arrays.asList(T.CODES).indexOf(T.lang));
        Map<String, Integer> near = new LinkedHashMap<>();
        for (int k = 0; k < BY.length; k++) {
            near.put(NEAR[lang][k], BY[k]);
            near.putIfAbsent(NEAR[0][k], BY[k]);
        }
        m = Pattern.compile(edge + "(" + quoted(near.keySet()) + ")" + end).matcher(low);
        while (m.find()) {
            // „Guten Morgen“ und „am Morgen“ sind kein Tag.
            String before = low.substring(0, m.start());
            if (m.group(1).equals("morgen") && before.matches("(?s).*\\b(am|guten|jeden|heute|gestern|diesen|dem|des)\\s+")) continue;
            found.add(new Mark(m.start(), m.end(), today.toEpochDay() + near.get(m.group(1)), 0));
        }
        found.sort((a, b) -> a.from != b.from ? a.from - b.from : b.to - a.to);
        List<Mark> out = new ArrayList<>();
        for (Mark x : found) {
            Mark last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && x.from < last.to) continue;
            // Wochentag und Datum direkt nebeneinander: Das Datum ist genauer.
            if (last != null && last.week > 0 && x.week == 0 && s.substring(last.to, x.from).matches("[\\s,.(]*(?:(?:den|dem|der|the|le|el)\\s+)?")) {
                out.set(out.size() - 1, new Mark(last.from, x.to, x.day, last.week));
                continue;
            }
            if (last != null && last.week == 0 && x.week > 0 && s.substring(last.to, x.from).matches("[\\s,.(]*")) {
                out.set(out.size() - 1, new Mark(last.from, x.to, last.day, x.week));
                continue;
            }
            out.add(x);
        }
        return out;
    }

    private static long day(int week, LocalDate today, LocalDate monday, boolean past) {
        if (monday != null) return monday.toEpochDay() + week - 1;
        int by = week - today.getDayOfWeek().getValue();
        return today.toEpochDay() + (past ? by > 0 ? by - 7 : by : by <= 0 ? by + 7 : by);
    }

    private static void date(List<Mark> found, int from, int to, String d, String m, String y, LocalDate today, boolean past) {
        try {
            int year = y == null ? today.getYear() : Integer.parseInt(y) % 100 + 2000;
            LocalDate x = LocalDate.of(year, Integer.parseInt(m), Integer.parseInt(d));
            // Ohne Jahr gilt der Tag, der näher liegt.
            if (y == null && !past && x.isBefore(today.minusDays(60))) x = x.plusYears(1);
            if (y == null && past && x.isAfter(today)) x = x.minusYears(1);
            found.add(new Mark(from, to, x.toEpochDay(), 0));
        } catch (DateTimeException e) {
            // Etwa „45.13.“, dann war es kein Datum.
        }
    }

    // ---------------------------------------------------------------- Aufteilen

    /** @param known Fächer, die schon im Stundenplan stehen */
    static List<Part> parts(String text, int kind, LocalDate today, LocalDate monday, Collection<String> known) {
        List<Part> l = cut(text, kind, today, monday, known);
        // Der Punkt am Ende des Satzes gehört nicht zum Namen eines Eintrags.
        if (kind != NOTE) for (Part p : l) if (p.text.matches("(?s).*\\p{L}{4}\\.")) p.text = p.text.substring(0, p.text.length() - 1);
        return l;
    }

    private static List<Part> cut(String text, int kind, LocalDate today, LocalDate monday, Collection<String> known) {
        String s = text.replace('\u00a0', ' ').replace("\r", "").replaceAll("[ \\t]+", " ").trim();
        if (s.isEmpty()) return new ArrayList<>();
        switch (kind) {
            case SCHOOL:
                return school(s, today, known);
            case TASK:
            case EXAM:
                return tasks(s, kind, today, known);
            case CLOSED:
                return closed(s, today);
            case DATE:
            case DUE:
                return dates(s, today);
            default:
                return days(s, kind, today, monday);
        }
    }

    /** Vor jedem Tag beginnt etwas Neues. */
    private static List<Part> days(String s, int kind, LocalDate today, LocalDate monday) {
        Map<Long, Part> out = new LinkedHashMap<>();
        if (kind == MEAL) {
            boolean coded = Meals.coded(s);
            for (Meals.Piece p : Meals.pieces(s, monday, today)) meals(out, p, today, coded);
        } else {
            List<Mark> marks = marks(s, today, monday, kind == NOTE);
            String first = marks.isEmpty() ? s : s.substring(0, marks.get(0).from);
            if (!clean(first).isEmpty() && (marks.isEmpty() || kind == NOTE)) put(out, today.toEpochDay(), first, kind);
            for (int i = 0; i < marks.size(); i++) {
                String part = s.substring(marks.get(i).to, i + 1 < marks.size() ? marks.get(i + 1).from : s.length());
                if (!clean(part).isEmpty()) put(out, marks.get(i).day, part, kind);
            }
        }
        List<Part> l = new ArrayList<>(out.values());
        l.sort((a, b) -> Long.compare(a.day, b.day));
        return l;
    }

    /** Eine Woche oder mehrere. Vor dem ersten Tag steht nur eine Überschrift. */
    private static void meals(Map<Long, Part> out, Meals.Piece p, LocalDate today, boolean coded) {
        List<Mark> marks = marks(p.text, today, p.monday, false);
        if (marks.isEmpty() && out.isEmpty() && !clean(p.text).isEmpty()) put(out, p.monday != null ? Math.max(p.monday.toEpochDay(), today.toEpochDay()) : today.toEpochDay(), coded ? Meals.plain(p.text) : p.text, MEAL);
        int more = 0, last = 0;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < marks.size(); i++) {
            Mark m = marks.get(i);
            long day = m.day;
            // Fängt es nach dem Donnerstag oder Freitag wieder vorn an, ist die nächste Woche gemeint.
            if (p.monday != null && m.week > 0 && m.day == p.monday.toEpochDay() + m.week - 1) {
                if (m.week < last && last >= 4 && (p.more || seen.size() >= 4)) {
                    more += 7;
                    seen.clear();
                }
                last = m.week;
                seen.add(m.week);
                day += more;
            }
            String part = p.text.substring(m.to, i + 1 < marks.size() ? marks.get(i + 1).from : p.text.length());
            if (coded) part = Meals.plain(part);
            if (!clean(part).isEmpty()) put(out, day, part, MEAL);
        }
    }

    private static void put(Map<Long, Part> out, long day, String text, int kind) {
        String t = kind == NOTE ? clean(text) : clean(text.replaceAll("\\s*\\n\\s*", ", ").replaceAll(",(\\s*,)+", ","));
        Part p = out.get(day);
        if (p == null) out.put(day, new Part(day, t, "", 0));
        else p.text += (kind == NOTE ? "\n" : ", ") + t;
    }

    /** Wörter und Satzzeichen am Rand, die nur zum Tag gehörten. */
    static String clean(String s) {
        String t = s.trim(), old;
        do {
            old = t;
            t = t.replaceAll("^[\\s,.;:|–—•*=-]+", "").replaceAll("[\\s,;:|–—•*=-]+$", "").replaceAll("(?iu)^" + LEAD, "").replaceAll("(?iu)\\s+(?:und|and|dann|am|bis|bis zum|für|ab|den|by|on|for|until)$", "").trim();
        } while (!t.equals(old));
        return Team.upper(t);
    }

    /** Fächer im Text, längere zuerst, jeweils als ganzes Wort und großgeschrieben. */
    private static Pattern subjects(Collection<String> known) {
        List<String> all = new ArrayList<>(SUBJECTS);
        for (String k : known) if (k.trim().length() > 1 && Character.isLetter(k.trim().charAt(0)) && !all.contains(k.trim())) all.add(k.trim());
        return Pattern.compile("(?<![\\p{L}\\d-])(?:" + quoted(all) + ")(?![\\p{L}\\d])");
    }

    // ---------------------------------------------------------------- Stundenplan

    private static final String ORDER = "(?:erste|zweite|dritte|vierte|fünfte|sechste|siebte|achte|neunte|zehnte|first|second|third|fourth|fifth|sixth)n?";

    private static List<Part> school(String s, LocalDate today, Collection<String> known) {
        List<Part> out = new ArrayList<>();
        List<Mark> marks = marks(s, today, null, false);
        marks.removeIf(m -> m.week == 0);
        for (int i = 0; i < marks.size(); i++) {
            List<String> hours = hours(s.substring(marks.get(i).to, i + 1 < marks.size() ? marks.get(i + 1).from : s.length()), known);
            if (hours.isEmpty()) continue;
            Part same = null;
            for (Part p : out) if (p.day == marks.get(i).week) same = p;
            if (same == null) out.add(new Part(marks.get(i).week, String.join("\n", hours), "", 0));
            else same.text += "\n" + String.join("\n", hours);
        }
        out.sort((a, b) -> Long.compare(a.day, b.day));
        return out;
    }

    static List<String> hours(String s, Collection<String> known) {
        List<String> out = new ArrayList<>();
        Pattern subject = subjects(known);
        String t = s.replaceAll("\\d{1,2}[:.]\\d{2}(?: ?(?:Uhr|h))?(?: ?(?:-|–|bis) ?\\d{1,2}[:.]\\d{2}(?: ?(?:Uhr|h))?)?", "\n")
                .replaceAll("(?iu)\\b" + ORDER + "(?: (?:stunde|lesson|hour))?\\b", "\n").replaceAll("(?iu)(?<!\\d)\\d{1,2}\\.? ?(?:stunde|std\\.?)", "\n").replaceAll("(?m)(?<![\\p{L}\\d])\\d{1,2}[.)](?= |$)", "\n");
        for (String x : t.split("(?iu)[,;\\n|/]+|\\s+(?:und dann|dann|danach|anschließend|und|then|and)\\s+")) {
            boolean twice = x.matches("(?iu).*\\b(?:doppelstunde|zwei stunden|2 stunden|double)\\b.*");
            String y = clean(x.replaceAll("(?iu)\\b(?:doppelstunde|zwei stunden|2 stunden|double|eine stunde|haben wir|hat|gibt es|stunden?)\\b", " ").replaceAll("\\s+", " "));
            if (y.isEmpty() || y.matches("\\d+")) continue;
            List<String> now = new ArrayList<>();
            Matcher m = subject.matcher(y);
            int from = 0;
            while (m.find()) {
                if (m.start() == 0) continue;
                now.add(clean(y.substring(from, m.start())));
                from = m.start();
            }
            now.add(clean(y.substring(from)));
            now.removeIf(String::isEmpty);
            out.addAll(now);
            if (twice && !now.isEmpty()) out.add(now.get(now.size() - 1));
        }
        return out;
    }

    // ---------------------------------------------------------------- Hausaufgaben und Prüfungen

    private static final String[] TYPES = {"klassenarbeit|schulaufgabe|klausur|schularbeit|arbeit", "test|vokabeltest|lernkontrolle|ex|quiz", "referat|vortrag|presentation", "mündliche prüfung|mündliche|oral exam", "abschlussprüfung|abitur|final exam"};

    private static List<Part> tasks(String s, int kind, LocalDate today, Collection<String> known) {
        List<Part> out = new ArrayList<>();
        Matcher m = subjects(known).matcher(s);
        List<Integer> cuts = new ArrayList<>();
        while (m.find()) {
            // „in Mathe eine Arbeit“ fängt schon beim „in“ an.
            int at = m.start();
            Matcher in = Pattern.compile("(?iu)\\b(?:in|für|im fach)\\s+$").matcher(s.substring(0, at));
            if (in.find()) at = in.start();
            // Zweimal dasselbe Fach kurz hintereinander, etwa „Deutsch, Deutschheft“, trennt der reguläre Ausdruck schon.
            cuts.add(at);
        }
        String head = "";
        List<String> chunks = new ArrayList<>();
        if (cuts.isEmpty()) {
            chunks.addAll(Arrays.asList(s.split("\\n+|;\\s*|(?<=[\\p{L})]{3})[.!]\\s+|(?iu),?\\s+und dann\\s+")));
        } else {
            head = s.substring(0, cuts.get(0));
            // Vor dem ersten Fach kann der Tag für alle stehen oder auch eine eigene Aufgabe.
            for (int i = 0; i < cuts.size(); i++) chunks.add(s.substring(cuts.get(i), i + 1 < cuts.size() ? cuts.get(i + 1) : s.length()));
        }
        long carry = NONE;
        List<Mark> before = marks(head, today, null, false);
        if (!before.isEmpty()) carry = before.get(before.size() - 1).day;
        if (!head.isEmpty()) {
            String rest = without(head, before);
            if (rest.split("\\s+").length > 2) out.add(part(rest, before.isEmpty() ? NONE : carry, kind));
        }
        for (int i = 0; i < chunks.size(); i++) {
            String c = chunks.get(i);
            List<Mark> marks = marks(c, today, null, false);
            long day = marks.isEmpty() ? carry : marks.get(0).day;
            // „Mathe Seite 3. Für Freitag: Deutsch …“: Der Tag am Ende gehört zum nächsten Fach.
            if (!marks.isEmpty()) {
                Mark last = marks.get(marks.size() - 1);
                boolean opens = i + 1 < chunks.size() && c.substring(last.to).matches(before.isEmpty() ? "\\s*:\\s*" : "[\\s:]*");
                if (opens) {
                    if (marks.size() == 1) day = carry;
                    carry = last.day;
                }
            }
            String t = without(c, marks);
            if (!t.isEmpty()) out.add(part(t, day, kind));
        }
        return out;
    }

    /** Der Text ohne die Tage und die Wörter, die nur dazu gehören. */
    private static String without(String s, List<Mark> marks) {
        StringBuilder b = new StringBuilder();
        int from = 0;
        for (Mark x : marks) {
            b.append(s.substring(from, x.from).replaceAll("(?iu)[\\s,]*\\b(?:bis\\s+zum|bis|zum|am|für\\s+den|für|den|ab|kommenden|nächsten|by|on|for|until|next)\\s*$", "")
                    .replaceAll("(?iu)[\\s,]*\\b(?:bis|zum|am|für|by|until)\\s*$", "")).append(' ');
            from = x.to;
        }
        return clean(b.append(s.substring(from)).toString().replaceAll("\\s*\\n\\s*", " ").replaceAll("\\s+", " ").replaceAll(" ([,.;:])", "$1"));
    }

    private static Part part(String t, long day, int kind) {
        if (kind == TASK) return new Part(day, t.replaceFirst("(?iu)^(?:in|im fach)\\s+(?=\\p{Lu})", ""), "", 0);
        int type = 1;
        String rest = t, topics = "";
        // Alles nach „Thema“ oder dem Doppelpunkt ist zu lernen.
        Matcher m = Pattern.compile("(?iu)\\s*(?:\\b(?:die\\s+)?them(?:a|en)(?:\\s+(?:ist|sind))?\\b\\s*:?|:|\\bwir müssen lernen\\b|\\bzu lernen(?:\\s+(?:ist|sind))?\\b|\\büber\\b|\\btopics?\\b\\s*:?)\\s*").matcher(t);
        if (m.find() && m.start() > 0 && m.end() < t.length()) {
            rest = t.substring(0, m.start());
            topics = String.join("\n", Team.spoken(clean(t.substring(m.end())).replaceAll("[.]\\s+", ", ").replaceAll("[.]$", ""), "de"));
        }
        for (int i = TYPES.length - 1; i >= 0; i--) {
            Matcher x = Pattern.compile("(?iu)(?<!\\p{L})(?:(?:eine|einen|ein|die|den|der|a|an)\\s+)?(" + TYPES[i] + ")(?!\\p{L})").matcher(rest);
            if (!x.find()) continue;
            type = i + 1;
            String left = clean((rest.substring(0, x.start()) + " " + rest.substring(x.end())).replaceAll("\\s+", " "));
            if (!left.isEmpty()) rest = left;
            break;
        }
        rest = clean(rest.replaceAll("(?iu)^(?:wir\\s+)?(?:schreiben|schreibt|haben|hat)\\s+(?:wir\\s+)?", "").replaceAll("(?iu)\\s+(?:schreiben|schreibt|haben|hat)(?:\\s+wir)?$", "").replaceFirst("(?iu)^(?:in|im fach)\\s+(?=\\p{Lu})", ""));
        return new Part(day, rest, topics, type);
    }

    // ---------------------------------------------------------------- Schließtage, Termine und Fristen

    /** „24.12. bis 2.1. Weihnachtsferien, 30. Mai Brückentag“. */
    private static List<Part> closed(String s, LocalDate today) {
        List<Part> out = new ArrayList<>();
        List<Mark> marks = marks(s, today, null, false);
        // Der Grund steht entweder immer vor oder immer hinter dem Tag. Das entscheidet der erste Eintrag.
        boolean before = !marks.isEmpty() && s.substring(0, marks.get(0).from).split("\n").length <= 1 && clean(s.substring(0, marks.get(0).from).replaceAll("(?iu)\\b(?:schließtage?|geschlossen|die kita|kita|ist|hat|zu|vom|am)\\b", " ")).length() > 2;
        int from = 0;
        for (int i = 0; i < marks.size(); i++) {
            Mark a = marks.get(i), b = a;
            if (i + 1 < marks.size() && s.substring(a.to, marks.get(i + 1).from).matches("(?iu)\\s*(?:-|–|—|bis(?:\\s+(?:zum|einschließlich|inklusive))?|to|until)\\s*")) b = marks.get(++i);
            String why = before ? s.substring(from, a.from) : s.substring(b.to, i + 1 < marks.size() ? marks.get(i + 1).from : s.length());
            from = b.to;
            why = clean(why.replaceAll("(?iu)\\b(?:ist die kita|die kita|kita|bleibt|geschlossen|schließtage?|wegen|vom)\\b", " ").replaceAll("\\s+", " "));
            long end = b.day < a.day ? LocalDate.ofEpochDay(b.day).plusYears(1).toEpochDay() : b.day;
            out.add(new Part(a.day, why, "", (int) Math.min(120, end - a.day + 1)));
        }
        return out;
    }

    /** Je Zeile oder Satz mit einem Tag ein Eintrag. */
    private static List<Part> dates(String s, LocalDate today) {
        List<Part> out = new ArrayList<>();
        String[] lines = s.split("\\n+|;\\s*|(?<=\\p{L}{3})[.!?]\\s+");
        for (String line : lines) {
            List<Mark> marks = marks(line, today, null, false);
            if (marks.isEmpty()) {
                // Ohne eigenen Tag gehört der Satz zum Eintrag davor.
                if (out.isEmpty()) out.add(new Part(NONE, clean(line), "", 0));
                else if (!clean(line).isEmpty()) out.get(out.size() - 1).more += (out.get(out.size() - 1).more.isEmpty() ? "" : "\n") + clean(line);
                continue;
            }
            for (int i = 0; i < marks.size(); i++) {
                // Mehrere Tage in einem Satz: jeder mit dem, was danach kommt.
                String c = marks.size() == 1 ? line : line.substring(i == 0 ? 0 : marks.get(i).from, i + 1 < marks.size() ? marks.get(i + 1).from : line.length());
                String t = without(c, marks(c, today, null, false));
                Part p = out.isEmpty() ? null : out.get(out.size() - 1);
                if (p != null && p.day == NONE) {
                    // Die Überschrift davor.
                    out.remove(p);
                    p.day = marks.get(i).day;
                    if (!t.isEmpty()) p.more += (p.more.isEmpty() ? "" : "\n") + t;
                    out.add(p);
                } else if (!t.isEmpty()) out.add(new Part(marks.get(i).day, t, "", 0));
            }
        }
        out.removeIf(p -> p.text.isEmpty());
        return out;
    }

    /** Uhrzeit wie „19 Uhr“ oder „18:30“ in Minuten, -1 = keine. */
    static int time(String s) {
        Matcher m = Pattern.compile("(?iu)(?<![\\d.,:])([01]?\\d|2[0-3])(?:(?::|\\.)([0-5]\\d)(?![\\d.])(?: ?uhr)?| ?uhr(?: ?([0-5]\\d))?)").matcher(s);
        if (!m.find()) return -1;
        String minutes = m.group(2) != null ? m.group(2) : m.group(3);
        return Integer.parseInt(m.group(1)) * 60 + (minutes == null ? 0 : Integer.parseInt(minutes));
    }

    // ---------------------------------------------------------------- Text aus Bildern

    /** Wie viele verschiedene Tage im Text stehen. */
    static int days(String s) {
        java.util.Set<Long> l = new java.util.HashSet<>();
        for (Mark m : marks(s, LocalDate.now(), null, false)) l.add(m.day);
        return l.size();
    }

    /**
     * Erkannte Zeilen als Text. Stehen die Wochentage nebeneinander, liest die App spaltenweise, stehen sie links untereinander, zeilenweise.
     * So wird aus einer Tabelle ein Text, den parts versteht.
     */
    static String table(List<PassReader.Line> lines) {
        List<PassReader.Line> days = new ArrayList<>(), l = named(lines, days);
        List<List<PassReader.Line>> heads = heads(days);
        if (!heads.isEmpty()) return columns(l, heads.get(0));
        if (days.size() >= 3) {
            int left = Integer.MAX_VALUE;
            for (PassReader.Line x : days) left = Math.min(left, x.left);
            int edge = left;
            days.removeIf(x -> x.left > edge + 4 * (x.bottom - x.top));
            if (days.size() >= 3) return rows(l, days);
        }
        return reading(l);
    }

    /** Die Zeilen in Lesereihenfolge. In days kommen die, in denen nur ein Wochentag steht. */
    static List<PassReader.Line> named(List<PassReader.Line> lines, List<PassReader.Line> days) {
        // Schmale Spalten kleben beim Lesen aneinander: „DonnerstagFreitag“.
        for (PassReader.Line x : lines) x.text = x.text.replaceAll("(?<=\\p{Ll})(?=(?:Montag|Dienstag|Mittwoch|Donnerstag|Freitag|Samstag|Sonntag)(?!\\p{L}))", " ");
        List<PassReader.Line> l = new ArrayList<>();
        for (PassReader.Line x : lines) if (!x.text.trim().isEmpty() && x.right > x.left) l.addAll(apart(x));
        Pattern day = Pattern.compile("(?iu)^\\W*(?:(?:" + quoted(weekdays().keySet()) + ")|(?-i:Mo|Di|Mi|Do|Fr|MO|DI|MI|DO|FR))(?![\\p{L}]).{0,14}$");
        for (PassReader.Line x : l) if (day.matcher(x.text.toLowerCase(Locale.ROOT).replaceAll("[’ʼ]", "'")).find() || day.matcher(x.text).find()) days.add(x);
        l.sort((a, b) -> a.top != b.top ? a.top - b.top : a.left - b.left);
        return l;
    }

    /** Alle Kopfzeilen, in denen mindestens drei Wochentage nebeneinander stehen, von oben nach unten. */
    static List<List<PassReader.Line>> heads(List<PassReader.Line> days) {
        List<List<PassReader.Line>> out = new ArrayList<>();
        List<PassReader.Line> left = new ArrayList<>(days);
        while (!left.isEmpty()) {
            PassReader.Line first = left.get(0);
            List<PassReader.Line> row = new ArrayList<>();
            for (PassReader.Line x : left) if (Math.abs(middle(x) - middle(first)) < 1.5 * (first.bottom - first.top) + Math.abs(x.left - first.left) * 0.03) row.add(x);
            if (row.isEmpty()) row.add(first);
            left.removeAll(row);
            if (row.size() < 3) continue;
            row.sort((a, b) -> a.left - b.left);
            out.add(row);
        }
        out.sort((a, b) -> a.get(0).top - b.get(0).top);
        return out;
    }

    static int middle(PassReader.Line x) {
        return (x.top + x.bottom) / 2;
    }

    /** „Montag Dienstag Mittwoch“ ohne große Lücken kommt als eine Zeile. Die Plätze der Wörter sind dann geschätzt. */
    private static List<PassReader.Line> apart(PassReader.Line x) {
        List<PassReader.Line> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?iu)(?<!\\p{L})(?:" + quoted(weekdays().keySet()) + ")(?!\\p{L})").matcher(x.text);
        List<Integer> at = new ArrayList<>();
        while (m.find()) at.add(m.start());
        if (at.size() < 2) {
            out.add(x);
            return out;
        }
        double wide = (x.right - x.left) / (double) x.text.length();
        if (at.get(0) > 0 && !x.text.substring(0, at.get(0)).trim().isEmpty()) at.add(0, 0);
        for (int i = 0; i < at.size(); i++) {
            int from = at.get(i), to = i + 1 < at.size() ? at.get(i + 1) : x.text.length();
            PassReader.Line n = new PassReader.Line();
            n.text = x.text.substring(from, to).trim();
            n.left = x.left + (int) (from * wide);
            n.right = n.left + (int) (n.text.length() * wide);
            n.top = x.top;
            n.bottom = x.bottom;
            out.add(n);
        }
        return out;
    }

    private static String columns(List<PassReader.Line> all, List<PassReader.Line> heads) {
        heads.sort((a, b) -> a.left - b.left);
        List<StringBuilder> text = new ArrayList<>();
        int gap = (heads.get(heads.size() - 1).left - heads.get(0).left) / (heads.size() - 1), bottom = 0;
        for (PassReader.Line h : heads) {
            text.add(new StringBuilder(h.text));
            bottom = Math.max(bottom, h.bottom);
        }
        int[] last = new int[heads.size()];
        for (PassReader.Line x : all) {
            if (x.top < bottom - (x.bottom - x.top) / 2 || heads.contains(x)) continue;
            int best = -1;
            // Texte beginnen in ihrer Spalte links oder stehen darin mittig.
            for (int i = 0; i < heads.size(); i++) if (best < 0 || off(x, heads.get(i)) < off(x, heads.get(best))) best = i;
            // Links davon stehen nur Stunden und Uhrzeiten.
            if (x.right < heads.get(0).left || off(x, heads.get(best)) > 0.75 * gap) continue;
            // Direkt darunter geht derselbe Eintrag weiter, mit Abstand beginnt ein neuer.
            boolean on = last[best] > 0 && x.top - last[best] < 0.35 * (x.bottom - x.top);
            text.get(best).append(on ? " " : "\n").append(x.text.trim());
            last[best] = x.bottom;
        }
        StringBuilder b = new StringBuilder();
        for (StringBuilder s : text) b.append(b.length() == 0 ? "" : "\n").append(s);
        return b.toString();
    }

    private static int off(PassReader.Line x, PassReader.Line head) {
        return Math.min(Math.abs(x.left - head.left), Math.abs(x.left + x.right - head.left - head.right) / 2);
    }

    private static String rows(List<PassReader.Line> all, List<PassReader.Line> days) {
        days.sort((a, b) -> a.top - b.top);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < days.size(); i++) {
            PassReader.Line d = days.get(i);
            int high = d.bottom - d.top;
            // Der Name des Tages steht oben oder in der Mitte seiner Zeile. Näher am Tag heißt: gehört dazu.
            List<PassReader.Line> mine = new ArrayList<>();
            for (PassReader.Line x : all) {
                if (days.contains(x) || middle(x) < days.get(0).top - 2 * high) continue;
                int at = 0;
                for (int k = 1; k < days.size(); k++) if (Math.abs(middle(x) - middle(days.get(k))) < Math.abs(middle(x) - middle(days.get(at))) || middle(x) >= days.get(k).top - high / 3) at = k;
                if (at == i) mine.add(x);
            }
            b.append(b.length() == 0 ? "" : "\n").append(d.text.trim());
            String rest = reading(mine);
            if (!rest.isEmpty()) b.append('\n').append(rest);
        }
        return b.toString();
    }

    /** Was auf einer Höhe steht, gehört in eine Zeile, von links nach rechts. */
    private static String reading(List<PassReader.Line> all) {
        List<PassReader.Line> l = new ArrayList<>(all);
        StringBuilder b = new StringBuilder();
        while (!l.isEmpty()) {
            PassReader.Line first = l.get(0);
            List<PassReader.Line> row = new ArrayList<>();
            for (PassReader.Line x : l) if (Math.abs(middle(x) - middle(first)) < 0.6 * (first.bottom - first.top)) row.add(x);
            if (row.isEmpty()) row.add(first);
            l.removeAll(row);
            row.sort((x, y) -> x.left - y.left);
            StringBuilder line = new StringBuilder();
            for (PassReader.Line x : row) line.append(line.length() == 0 ? "" : " ").append(x.text.trim());
            b.append(b.length() == 0 ? "" : "\n").append(line);
        }
        return b.toString();
    }
}
