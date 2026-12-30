package app.zwergentakt;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Speisepläne über mehrere Wochen oder einen ganzen Monat: Wochentage oben, Wochen untereinander, oder ein Kalenderblatt mit Tageszahlen.
 * Heraus kommt ein Text mit Wochentag und Datum vor jedem Gericht, den Split versteht und der sich noch ändern lässt.
 */
final class Meals {
    private static final Pattern DATE = Pattern.compile("(?<![\\d.,])([0-3]?\\d)\\. ?([01]?\\d)(?:\\.|(?= ?(?:-|–|bis)))(?: ?(20\\d\\d|\\d\\d(?![\\d.:])))?(?!\\d)");
    private static final Pattern WEEK = Pattern.compile("(?iu)(?<!\\p{L})(?:KW|Kalenderwoche)[ .:]{0,2}([0-5]?\\d)(?!\\d)");
    private static final Pattern SPAN = Pattern.compile("(?iu)(?:(?:Speisen?plan|Essensplan|Menüplan|Wochenplan)[ \\t]+)?(?:Woche[ \\t]+)?(?:(?:vom|von|für)[ \\t]+)?(?:(?<![\\d.])([0-3]?\\d)\\. ?([01]?\\d)\\.? ?(20\\d\\d|\\d\\d(?!\\d|\\.))?\\s*(?:bis(?: zum)?|-|–|—)\\s*([0-3]?\\d)\\. ?([01]?\\d)(?!\\d)\\.?(?: ?(20\\d\\d|\\d\\d(?!\\d)))?|(?:KW|Kalenderwoche)[ .:]{0,2}([0-5]?\\d)(?!\\d))");
    private static final String MONTH = "(?iu)(?<!\\p{L})(januar|jänner|februar|märz|april|mai|juni|juli|august|september|oktober|november|dezember)(?!\\p{L})(?:[ \\t]*(20\\d\\d))?";
    private static final List<String> MONTHS = java.util.Arrays.asList("januar", "februar", "märz", "april", "mai", "juni", "juli", "august", "september", "oktober", "november", "dezember");

    private Meals() {}

    // ---------------------------------------------------------------- Tabellen auf einem Foto

    /** Zwei Durchgänge, je Tag zählt der mit mehr Wörtern. null = keine Tabelle mit mehreren Wochen. */
    static String best(List<PassReader.Line> one, List<PassReader.Line> two, Sheet sheet, LocalDate today) {
        Map<LocalDate, String> a = plan(two, sheet, today), b = plan(one, sheet, today);
        // Wer deutlich weniger Tage gefunden hat, hat die Wochen nicht richtig getrennt.
        if (b.size() * 4 < a.size() * 3) return text(a);
        if (a.size() * 4 < b.size() * 3) return text(b);
        for (Map.Entry<LocalDate, String> e : b.entrySet()) if (letters(e.getValue()) > letters(a.getOrDefault(e.getKey(), "")) + 2) a.put(e.getKey(), e.getValue());
        return a.isEmpty() ? null : text(a);
    }

    private static int letters(String s) {
        int n = 0;
        Matcher m = Pattern.compile("\\p{L}\\p{Ll}{2,}").matcher(s);
        while (m.find()) n += m.end() - m.start();
        return n;
    }

    static String text(Map<LocalDate, String> plan) {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<LocalDate, String> e : plan.entrySet()) s.append(s.length() == 0 ? "" : "\n").append(name(e.getKey())).append('\n').append(e.getValue());
        return s.toString();
    }

    private static final class Week {
        LocalDate monday;
        int top, bottom;
    }

    static Map<LocalDate, String> plan(List<PassReader.Line> lines, Sheet sheet, LocalDate today) {
        List<PassReader.Line> days = new ArrayList<>(), all = Split.named(lines, days);
        List<List<PassReader.Line>> heads = Split.heads(days);
        Map<LocalDate, String> out = new TreeMap<>();
        if (heads.isEmpty()) return out;
        int high = height(all);
        level(all, heads.get(0), sheet);
        StringBuilder text = new StringBuilder();
        for (PassReader.Line x : all) text.append(x.text).append('\n');
        LocalDate month = month(text.toString(), today);
        for (int b = 0; b < heads.size(); b++) {
            List<PassReader.Line> head = heads.get(b);
            int top = 0, end = Integer.MAX_VALUE;
            for (PassReader.Line x : head) top = Math.max(top, x.bottom);
            if (b + 1 < heads.size()) for (PassReader.Line x : heads.get(b + 1)) end = Math.min(end, x.top);
            int n = head.size(), gap = (center(head.get(n - 1)) - center(head.get(0))) / (n - 1), edge = center(head.get(0)) - gap / 2;
            int[] week = new int[n];
            LocalDate named = null;
            for (int i = 0; i < n; i++) {
                week[i] = weekday(head.get(i).text);
                List<LocalDate> d = dates(head.get(i).text, today);
                if (named == null && !d.isEmpty()) named = d.get(0).with(DayOfWeek.MONDAY);
            }
            List<PassReader.Line> side = new ArrayList<>(), inside = new ArrayList<>();
            for (PassReader.Line x : all) {
                if (head.contains(x) || Split.middle(x) < top || Split.middle(x) >= end) continue;
                if (center(x) < edge) side.add(x);
                else if (center(x) < center(head.get(n - 1)) + gap * 0.75 && x.right - x.left < 1.3 * gap) inside.add(x);
            }
            // Was unter der letzten Linie steht, sind Erklärungen.
            List<Week> weeks = weeks(side, today);
            int foot = -1;
            if (sheet != null) for (PassReader.Line x : head) foot = Math.max(foot, sheet.last(center(x), top + high));
            if (foot > (weeks.isEmpty() ? top : weeks.get(weeks.size() - 1).bottom)) {
                int under = foot;
                inside.removeIf(x -> Split.middle(x) > under);
                fill(weeks, top, foot);
            } else fill(weeks, top, 0);
            if (weeks.isEmpty() && cells(out, inside, head, week, gap, month, high, sheet, today)) continue;
            if (weeks.isEmpty()) {
                // Die Woche steht über ihrer Kopfzeile oder in ihr.
                if (named == null) {
                    int from = b == 0 ? 0 : heads.get(b - 1).get(0).bottom;
                    for (PassReader.Line x : all) if (x.top >= from && x.bottom <= head.get(0).top + high) for (LocalDate d : dates(x.text, today)) {
                        // Von „4.1. bis 8.1.“ zählt der erste Tag, von mehreren Zeilen die letzte.
                        named = d.with(DayOfWeek.MONDAY);
                        break;
                    }
                }
                if (named == null) continue;
                Week w = new Week();
                w.monday = named;
                w.top = top;
                w.bottom = top;
                weeks.add(w);
            }
            for (int k = 0; k < weeks.size(); k++) {
                Week w = weeks.get(k);
                int from = k == 0 ? top : border(weeks.get(k - 1), w, side, sheet, high), to;
                if (k + 1 < weeks.size()) to = border(w, weeks.get(k + 1), side, sheet, high);
                else {
                    // Unter der letzten Woche folgen oft Erklärungen. Sie ist etwa so hoch wie die anderen.
                    int rule = sheet == null || side.isEmpty() ? -1 : sheet.rule(center(side.get(0)), w.bottom, Integer.MAX_VALUE);
                    to = rule >= 0 ? rule : k == 0 ? end : Math.min(end, from + (from - top) / k * 11 / 10);
                }
                for (int i = 0; i < n; i++) {
                    if (week[i] == 0) continue;
                    List<PassReader.Line> mine = new ArrayList<>();
                    for (PassReader.Line x : inside) if (Split.middle(x) >= from && Split.middle(x) < to && column(x, head) == i) mine.add(x);
                    put(out, w.monday.plusDays(week[i] - 1), join(mine, high, sheet));
                }
            }
        }
        return out;
    }

    /** Rückt schräg fotografierte Zeilen gerade. Maß ist die Zeile mit den Wochentagen. */
    private static void level(List<PassReader.Line> all, List<PassReader.Line> head, Sheet sheet) {
        PassReader.Line a = head.get(0), b = head.get(head.size() - 1);
        double slope = (Split.middle(b) - Split.middle(a)) / (double) Math.max(1, center(b) - center(a));
        if (Math.abs(slope) < 0.004) slope = 0;
        int base = center(a);
        if (sheet != null) sheet.lean(slope, base);
        for (PassReader.Line x : all) {
            int by = (int) (slope * (center(x) - base));
            x.top -= by;
            x.bottom -= by;
        }
        all.sort((x, y) -> x.top != y.top ? x.top - y.top : x.left - y.left);
    }

    private static void put(Map<LocalDate, String> out, LocalDate day, String s) {
        if (!s.isEmpty()) out.merge(day, s, (a, b) -> a + "\n" + b);
    }

    private static String name(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, T.locale()) + ", " + String.format(Locale.ROOT, "%02d.%02d.%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    /** Übliche Höhe einer Zeile. */
    private static int height(List<PassReader.Line> l) {
        List<Integer> h = new ArrayList<>();
        for (PassReader.Line x : l) if (x.text.matches(".*\\p{L}{4}.*")) h.add(x.bottom - x.top);
        java.util.Collections.sort(h);
        return h.isEmpty() ? 20 : Math.max(8, h.get(h.size() / 2));
    }

    private static int center(PassReader.Line x) {
        return (x.left + x.right) / 2;
    }

    private static int column(PassReader.Line x, List<PassReader.Line> head) {
        int best = 0;
        for (int i = 1; i < head.size(); i++) if (Math.abs(center(x) - center(head.get(i))) < Math.abs(center(x) - center(head.get(best)))) best = i;
        return best;
    }

    private static int weekday(String s) {
        String t = s.toLowerCase(Locale.ROOT).replaceAll("^\\P{L}+", "");
        for (Map.Entry<String, Integer> e : Split.weekdays().entrySet()) if (t.startsWith(e.getKey())) return e.getValue();
        int i = t.length() < 2 ? -1 : "modimidofrsaso".indexOf(t.substring(0, 2));
        return i < 0 || i % 2 > 0 ? 0 : i / 2 + 1;
    }

    /** Die Wochen aus der Spalte ganz links. Was nah beieinander liegt, etwa „04.01. bis“ und „08.01.“, gehört zusammen. */
    private static List<Week> weeks(List<PassReader.Line> side, LocalDate today) {
        List<Week> out = new ArrayList<>();
        for (PassReader.Line x : side) for (LocalDate d : dates(x.text, today)) {
            LocalDate monday = d.with(DayOfWeek.MONDAY);
            Week last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && !monday.isAfter(last.monday)) continue;
            Week w = new Week();
            w.monday = monday;
            w.top = x.top;
            w.bottom = x.bottom;
            out.add(w);
        }
        return out;
    }

    /** Eine Beschriftung war nicht zu lesen: Bei gleich hohen Zeilen ergibt sich ihre Woche aus den anderen. */
    private static void fill(List<Week> l, int top, int foot) {
        int step = Integer.MAX_VALUE;
        for (int i = 1; i < l.size(); i++) if (l.get(i).monday.equals(l.get(i - 1).monday.plusDays(7))) step = Math.min(step, l.get(i).top - l.get(i - 1).top);
        if (step == Integer.MAX_VALUE) return;
        for (int i = 1; i < l.size(); i++) {
            Week a = l.get(i - 1), b = l.get(i);
            if (b.monday.isAfter(a.monday.plusDays(7)) && b.top - a.top > 1.6 * step) l.add(i, next(a, step, 1));
        }
        while (l.get(0).top - top > 1.2 * step) l.add(0, next(l.get(0), step, -1));
        while (foot - l.get(l.size() - 1).top > 1.6 * step && l.size() < 8) l.add(next(l.get(l.size() - 1), step, 1));
    }

    private static Week next(Week a, int step, int by) {
        Week w = new Week();
        w.monday = a.monday.plusDays(7 * by);
        w.top = a.top + by * step;
        w.bottom = a.bottom + by * step;
        return w;
    }

    /** Wo die nächste Woche anfängt: an der Linie dazwischen, sonst in der Mitte zwischen den Beschriftungen. */
    private static int border(Week a, Week b, List<PassReader.Line> side, Sheet sheet, int high) {
        int rule = sheet == null ? -1 : sheet.rule(center(side.get(0)), a.bottom + 1, b.top);
        return rule >= 0 ? rule : (a.top + b.top) / 2;
    }

    /** Ein Kalenderblatt: In jedem Feld steht zuerst der Tag. Der Wochentag der Spalte muss dazu passen, sonst war es eine andere Zahl. */
    private static boolean cells(Map<LocalDate, String> out, List<PassReader.Line> l, List<PassReader.Line> head, int[] week, int gap, LocalDate month, int high, Sheet sheet, LocalDate today) {
        List<PassReader.Line> marks = new ArrayList<>();
        List<LocalDate> on = new ArrayList<>();
        List<String> rest = new ArrayList<>();
        int wrong = 0;
        for (PassReader.Line x : l) {
            int col = column(x, head);
            Matcher m = DATE.matcher(x.text);
            LocalDate d = null;
            String left = "";
            if (m.lookingAt()) {
                d = date(m.group(1), m.group(2), m.group(3), today);
                left = x.text.substring(m.end());
            } else if (month != null && (m = Pattern.compile("^([0-3]?\\d)(?:\\.|(?=\\s|$))").matcher(x.text)).find()) {
                int n = Integer.parseInt(m.group(1));
                if (n > 0 && n <= month.lengthOfMonth()) d = month.withDayOfMonth(n);
                left = x.text.substring(m.end());
            }
            if (d == null) continue;
            if (d.getDayOfWeek().getValue() != week[col]) {
                wrong++;
                continue;
            }
            marks.add(x);
            on.add(d);
            rest.add(left.trim());
        }
        if (marks.size() < 5 || wrong > marks.size()) return false;
        // Eine Zahl war nicht zu lesen: Ihr Feld ergibt sich aus den anderen derselben Woche.
        Map<LocalDate, PassReader.Line> lead = new TreeMap<>();
        for (int i = 0; i < marks.size(); i++) lead.putIfAbsent(on.get(i).with(DayOfWeek.MONDAY), marks.get(i));
        for (Map.Entry<LocalDate, PassReader.Line> e : lead.entrySet()) for (int c = 0; c < head.size(); c++) {
            LocalDate d = e.getKey().plusDays(week[c] - 1);
            if (week[c] == 0 || on.contains(d)) continue;
            PassReader.Line x = new PassReader.Line();
            x.left = head.get(c).left;
            x.right = head.get(c).right;
            x.top = e.getValue().top;
            x.bottom = e.getValue().bottom;
            marks.add(x);
            on.add(d);
            rest.add("");
        }
        for (int i = 0; i < marks.size(); i++) {
            PassReader.Line m = marks.get(i);
            int to = Integer.MAX_VALUE;
            for (PassReader.Line x : marks) if (x.top > m.bottom + high) to = Math.min(to, x.top - high / 3);
            // Unter der letzten Woche folgen oft Erklärungen.
            if (to == Integer.MAX_VALUE) {
                int first = marks.get(0).top, rows = (int) Math.max(1, java.time.temporal.ChronoUnit.WEEKS.between(on.get(0).with(DayOfWeek.MONDAY), on.get(i).with(DayOfWeek.MONDAY)));
                if (m.top > first + high) to = m.top + (m.top - first) / rows - high / 3;
            }
            List<PassReader.Line> mine = new ArrayList<>();
            if (!rest.get(i).isEmpty()) {
                PassReader.Line r = new PassReader.Line();
                r.text = rest.get(i);
                r.left = m.left;
                r.right = m.right;
                r.top = m.top;
                r.bottom = m.bottom;
                mine.add(r);
            }
            for (PassReader.Line x : l) if (x != m && !marks.contains(x) && Split.middle(x) > m.top - high / 2 && Split.middle(x) < to && column(x, head) == column(m, head)) mine.add(x);
            put(out, on.get(i), join(mine, high, sheet));
        }
        return true;
    }

    /** Die Zeilen eines Feldes. Was direkt untereinander steht, ist ein Gericht, nach einer Linie oder einem Abstand kommt die Beilage. */
    private static String join(List<PassReader.Line> l, int high, Sheet sheet) {
        l.sort((a, b) -> Math.abs(Split.middle(a) - Split.middle(b)) < high / 2 ? a.left - b.left : a.top - b.top);
        StringBuilder b = new StringBuilder();
        PassReader.Line last = null;
        for (PassReader.Line x : l) {
            String t = x.text.trim().replace('\u201a', ',');
            boolean near = last != null && Split.middle(x) - Split.middle(last) < 1.8 * high;
            // Bildchen und Stempel ergeben nur einzelne Zeichen.
            if (!word(t) && !(near && t.matches("(?u)(?:mit|und|in|an|auf|dazu|&|" + CODE + "[,;/+.]" + LIST + ")[ ,.]*"))) continue;
            boolean line = sheet != null && sheet.rule(center(last == null ? x : last), last == null ? 0 : Split.middle(last), last == null ? 0 : Split.middle(x)) >= 0;
            // „mit“ oder „und“ am Rand der Zeile heißt: Es geht weiter, auch wenn die Höhen unsauber gelesen sind.
            boolean on = near && !line || last != null && Split.middle(x) - Split.middle(last) < 3 * high && (t.matches("(?u)(?:mit|und|in|an|auf|dazu|oder|&)(?!\\p{L}).*") || last.text.matches("(?u).*(?<!\\p{L})(?:mit|und|in|an|auf|dazu|oder|&)\\s*"));
            b.append(last == null ? "" : on ? " " : "\n").append(t);
            last = x;
        }
        // Getrennte Wörter wieder zusammen: „Kar- toffeln“, aber „Hähnchen-Geschnetzeltes“.
        return b.toString().replaceAll("(?<=\\p{L})- (?=\\p{Lu})", "-").replaceAll("(?<=\\p{Ll})- (?!und |oder |bzw)(?=\\p{Ll})", "");
    }

    /** Ob das ein Wort ist und nicht nur ein Rest von einem Bildchen oder Stempel. */
    private static boolean word(String s) {
        if (s.matches("(?u).*(?<!\\p{L})\\p{Lu}\\p{Ll}{2}(?!\\p{L}).*")) return true;
        return s.matches("(?u).*\\p{L}\\p{Ll}{3}.*");
    }

    // ---------------------------------------------------------------- Zeiten

    static LocalDate date(String d, String m, String y, LocalDate today) {
        try {
            LocalDate x = LocalDate.of(y == null ? today.getYear() : Integer.parseInt(y) % 100 + 2000, Integer.parseInt(m), Integer.parseInt(d));
            // Ohne Jahr gilt der Tag, der näher liegt.
            return y == null && x.isBefore(today.minusDays(60)) ? x.plusYears(1) : x;
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static LocalDate week(int k, LocalDate today) {
        if (k < 1 || k > 53) return null;
        LocalDate x = today.with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, 1).plusWeeks(k - 1).with(DayOfWeek.MONDAY);
        return x.isBefore(today.minusDays(60)) ? today.plusWeeks(26).with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, 1).plusWeeks(k - 1).with(DayOfWeek.MONDAY) : x;
    }

    private static List<LocalDate> dates(String s, LocalDate today) {
        List<LocalDate> l = new ArrayList<>();
        Matcher m = DATE.matcher(s);
        while (m.find()) {
            LocalDate d = date(m.group(1), m.group(2), m.group(3), today);
            if (d != null) l.add(d);
        }
        // Eine Eins liest die Texterkennung leicht als Buchstaben.
        if (l.isEmpty() && (m = Pattern.compile("(?iu)^\\W*k[wv][ .:]{0,2}([\\dil|sobz]{1,2})\\W*$").matcher(s)).find()) {
            String n = m.group(1).toLowerCase(Locale.ROOT).replaceAll("[il|]", "1").replace('s', '5').replace('o', '0').replace('b', '8').replace('z', '2');
            LocalDate d = week(Integer.parseInt(n), today);
            if (d != null) l.add(d);
        }
        if (l.isEmpty() && (m = WEEK.matcher(s)).find()) {
            LocalDate d = week(Integer.parseInt(m.group(1)), today);
            if (d != null) l.add(d);
        }
        return l;
    }

    /** Der Monat aus der Überschrift, sonst aus dem ersten Datum, null = keiner. */
    private static LocalDate month(String s, LocalDate today) {
        Matcher m = Pattern.compile(MONTH).matcher(s);
        if (m.find()) {
            String name = m.group(1).toLowerCase(Locale.ROOT);
            return date("1", (name.equals("jänner") ? 0 : MONTHS.indexOf(name)) + 1 + "", m.group(2), today);
        }
        List<LocalDate> l = dates(s, today);
        return l.isEmpty() ? null : l.get(0).withDayOfMonth(1);
    }

    /** Ein Stück Text und der Montag seiner Woche, null = keiner genannt. */
    static final class Piece {
        final String text;
        final LocalDate monday;
        /** Ob danach weitere Wochen ohne eigenes Datum folgen können. */
        final boolean more;

        Piece(String text, LocalDate monday, boolean more) {
            this.text = text;
            this.monday = monday;
            this.more = more;
        }
    }

    /** Teilt „Woche vom 4.1. bis 8.1. … Woche vom 11.1. bis 15.1. …“ und „KW 1 … KW 2 …“ in Wochen. */
    static List<Piece> pieces(String s, LocalDate monday, LocalDate today) {
        s = numbered(s, today);
        List<Piece> out = new ArrayList<>();
        Matcher m = SPAN.matcher(s);
        int from = 0;
        LocalDate now = monday;
        boolean more = false;
        while (m.find()) {
            LocalDate a = m.group(7) != null ? week(Integer.parseInt(m.group(7)), today) : date(m.group(1), m.group(2), m.group(3) == null ? m.group(6) : m.group(3), today);
            LocalDate b = m.group(7) != null || a == null ? a : date(m.group(4), m.group(5), m.group(6), today);
            if (a == null) continue;
            // „28.12. bis 8.1.2027“ beginnt im Jahr davor.
            if (b != null && a.isAfter(b)) a = a.minusYears(1);
            out.add(new Piece(s.substring(from, m.start()), now, more));
            from = m.end();
            now = a.with(DayOfWeek.MONDAY);
            more = b != null && b.toEpochDay() - a.toEpochDay() > 7;
        }
        out.add(new Piece(s.substring(from), now, more));
        return out;
    }

    /** Tabellen ohne die Überschrift: Steht der Monat oder die Woche nur dort, kommt beides wieder davor. */
    static String titled(String text, List<PassReader.Line> lines, LocalDate today) {
        if (!dates(text, today).isEmpty()) return text;
        for (PassReader.Line x : lines) {
            Matcher m = SPAN.matcher(x.text);
            if (m.find()) return m.group() + "\n" + text;
        }
        for (PassReader.Line x : lines) {
            Matcher m = Pattern.compile(MONTH).matcher(x.text);
            if (m.find()) return m.group() + "\n" + text;
        }
        return text;
    }

    /** „Mo 4 Nudeln“ in einem Plan für „Januar 2027“ bekommt ein ganzes Datum. */
    private static String numbered(String s, LocalDate today) {
        LocalDate month = month(s, today);
        if (month == null) return s;
        Matcher m = Pattern.compile("(?m)^[ \\t]*(\\p{L}{2,10})[.,]?[ \\t]+([0-3]?\\d)\\.?(?=[ \\t:]|$)").matcher(s);
        StringBuffer b = new StringBuffer();
        int n = 0;
        while (m.find()) {
            int day = Integer.parseInt(m.group(2)), week = weekday(m.group(1));
            if (week == 0 || day < 1 || day > month.lengthOfMonth() || month.withDayOfMonth(day).getDayOfWeek().getValue() != week) continue;
            m.appendReplacement(b, Matcher.quoteReplacement(name(month.withDayOfMonth(day))));
            n++;
        }
        return n < 3 ? s : m.appendTail(b).toString();
    }

    // ---------------------------------------------------------------- Kürzel

    private static final String CODE = "(?:[A-Z56$][A-Zl.]{0,2}\\d{0,2}|[a-r]\\d?|\\d{1,2}[a-z]?)", LIST = CODE + "(?:[ ]?[,;/+.][ ]?" + CODE + ")*";

    /** Ob im Text Kürzel für Allergene stehen, etwa „GL1,LC,ME“ oder „(A,C,G)“. Erst dann dürfen sie weg. */
    static boolean coded(String s) {
        Matcher m = Pattern.compile("(?<![\\p{L}\\d])[A-Z]{1,2}\\d{0,2} ?, ?[A-Z]{1,2}\\d{0,2}(?![\\p{L}\\d])|\\((?:[a-rA-R]|\\d{1,2})\\d?(?: ?[,;/] ?(?:[a-rA-R]|\\d{1,2})\\d?)*\\)").matcher(s);
        int n = 0;
        while (m.find()) n++;
        return n >= 2;
    }

    /** Das Gericht ohne die Kürzel für Allergene und Zusatzstoffe. */
    static String plain(String s) {
        String end = "(?![\\p{L}\\d])", old = s;
        // Beim Lesen klebt „EI und“ leicht zusammen.
        String t = s.replace('\u201a', ',').replaceAll("(?<=[ ,])E[lI](?=(?:und|mit)(?!\\p{L}))", "EI ")
                .replaceAll("\\s*[(\\[]\\s*" + LIST + "[ ,.]*[)\\]]", "")
                // Mehrere hintereinander.
                .replaceAll("[ ,]*(?<![\\p{L}\\d])[A-Z56$][A-Zl.]{0,2}\\d{0,2}(?:[ ]?[,;/+.][ ]?" + "(?:[A-Z56$][A-Zl.]{0,2}\\d{0,2}|\\d{1,2}))+" + end, "")
                // Ein einzelnes: zwei große Buchstaben, dahinter vielleicht eine Zahl.
                .replaceAll("[ ,]*(?<![\\p{L}\\d-])(?!TK)(?:[A-Z]{2}\\d{0,2}|[A-Z]\\d|E[lI])" + end, "")
                // Zahlen hinter einem Wort, aber nicht „2 Eier“.
                .replaceAll("(?<=\\p{Ll}{3})\\d{1,2}(?:[,/]\\d{1,2})*" + end, "").replaceAll("[ ,]+\\d{1,2}(?:[ ]?[,/][ ]?\\d{1,2})*(?=\\s*(?:[,.\\n]|$))", "");
        if (t.equals(old)) return s;
        return t.replaceAll(",(?=[ \\n]*(?:mit|und|&|oder)(?!\\p{L}))", "").replaceAll("[ \\t]+", " ").replaceAll(" +(?=[,.\\n])", "").replaceAll(",(?=[.])|(?<=\\p{L}{3})[.](?=\\n|$)", "").replaceAll("[ ,]+(?=\\n|$)", "").replaceAll(",(?:\\s*,)+", ",").trim();
    }
}
