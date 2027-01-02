package app.zwergentakt;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Kalenderdateien nach RFC 5545: ein Termin zum Mitnehmen, denn am Computer gibt es kein Formular eines Kalenders, das sich öffnen ließe (siehe Cal), und fremde Dateien einlesen. */
final class Ics {
    private Ics() {}

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r", "").replace("\n", "\\n");
    }

    /** Zeilen über 75 Byte werden laut RFC 5545 umgebrochen. */
    private static void line(StringBuilder b, String s) {
        int n = 0;
        for (int i = 0; i < s.length(); ) {
            int c = s.codePointAt(i), size = c < 0x80 ? 1 : c < 0x800 ? 2 : c < 0x10000 ? 3 : 4;
            if (n + size > 73) {
                b.append("\r\n ");
                n = 1;
            }
            b.appendCodePoint(c);
            n += size;
            i += Character.charCount(c);
        }
        b.append("\r\n");
    }

    static String ics(String title, long from, long to, boolean all, String place, String note, String rule, long now) {
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"), day = DateTimeFormatter.ofPattern("yyyyMMdd");
        java.util.function.LongFunction<String> t = x -> Instant.ofEpochMilli(x).atOffset(ZoneOffset.UTC).format(all ? day : time);
        String kind = all ? ";VALUE=DATE:" : ":";
        StringBuilder b = new StringBuilder();
        line(b, "BEGIN:VCALENDAR");
        line(b, "VERSION:2.0");
        line(b, "PRODID:-//Zwergentakt//DE");
        line(b, "BEGIN:VEVENT");
        line(b, "UID:" + Long.toHexString(from * 31 + title.hashCode()) + "@zwergentakt");
        line(b, "DTSTAMP:" + Instant.ofEpochMilli(now).atOffset(ZoneOffset.UTC).format(time));
        line(b, "DTSTART" + kind + t.apply(from));
        line(b, "DTEND" + kind + t.apply(to));
        line(b, "SUMMARY:" + escape(title));
        if (!place.isEmpty()) line(b, "LOCATION:" + escape(place));
        if (!note.isEmpty()) line(b, "DESCRIPTION:" + escape(note));
        if (!rule.isEmpty()) line(b, "RRULE:" + rule);
        line(b, "END:VEVENT");
        line(b, "END:VCALENDAR");
        return b.toString();
    }

    static void open(StringBuilder b) {
        line(b, "BEGIN:VCALENDAR");
        line(b, "VERSION:2.0");
        line(b, "PRODID:-//Zwergentakt//DE");
        line(b, "CALSCALE:GREGORIAN");
        line(b, "METHOD:PUBLISH");
    }

    static void close(StringBuilder b) {
        line(b, "END:VCALENDAR");
    }

    /** from und to sind Millisekunden, bei all Tage als epochDay. to ist der erste Tag danach. */
    static void event(StringBuilder b, String id, long from, long to, boolean all, String title, String note, long now) {
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"), day = DateTimeFormatter.ofPattern("yyyyMMdd");
        java.util.function.LongFunction<String> t = x -> all ? LocalDate.ofEpochDay(x).format(day) : Instant.ofEpochMilli(x).atOffset(ZoneOffset.UTC).format(time);
        String kind = all ? ";VALUE=DATE:" : ":";
        line(b, "BEGIN:VEVENT");
        line(b, "UID:" + id.replaceAll("[^A-Za-z0-9-]", "") + "@zwergentakt");
        line(b, "DTSTAMP:" + Instant.ofEpochMilli(now).atOffset(ZoneOffset.UTC).format(time));
        line(b, "DTSTART" + kind + t.apply(from));
        if (to > from) line(b, "DTEND" + kind + t.apply(to));
        line(b, "SUMMARY:" + escape(title));
        if (!note.isEmpty()) line(b, "DESCRIPTION:" + escape(note));
        // Ferien und Geburtstage sollen niemanden als beschäftigt zeigen.
        if (all) line(b, "TRANSP:TRANSPARENT");
        line(b, "END:VEVENT");
    }

    // ---------------------------------------------------------------- Einlesen

    /** So viele Termine übernimmt die App höchstens aus einer Datei, und so weit voraus schreibt sie Wiederholungen aus, die sie nicht als solche kennt. */
    static final int MOST = 500, AHEAD = 2, ENDLESS = 1;

    /** Ein Eintrag der Datei. Kennt die App seine Wiederholung nicht, sind es mehrere Termine. */
    static final class Found {
        String title = "", note = "", place = "", about = "";
        final List<Appointment> dates = new ArrayList<>();
        /** Die Wiederholung geht weiter, als die App sie übernimmt. */
        boolean partly;
    }

    private static final class Event {
        final Map<String, String[]> lines = new HashMap<>();
        final Set<LocalDate> without = new HashSet<>();

        String text(String name) {
            String[] x = lines.get(name);
            return x == null ? "" : unescape(x[1]).trim();
        }
    }

    private static final class When {
        LocalDateTime at;
        boolean whole;
    }

    static boolean is(String text) {
        return text.contains("BEGIN:VCALENDAR") && text.contains("BEGIN:VEVENT");
    }

    /** Alle Termine, die ab today noch kommen oder laufen, nach Beginn. Unlesbares fehlt. */
    static List<Found> read(String text, LocalDate today, ZoneId z) {
        List<Event> events = new ArrayList<>();
        Event now = null;
        int inner = 0;
        for (String line : text.replaceAll("\r\n|\r", "\n").replaceAll("\n[ \t]", "").split("\n")) {
            Matcher m = LINE.matcher(line);
            if (!m.matches()) continue;
            String name = m.group(1).toUpperCase(java.util.Locale.ROOT), params = m.group(2), value = m.group(3);
            if (name.equals("BEGIN") && value.trim().equalsIgnoreCase("VEVENT")) now = new Event();
            else if (now == null) continue;
            else if (name.equals("BEGIN")) inner++;
            else if (name.equals("END") && inner > 0) inner--;
            else if (name.equals("END")) {
                events.add(now);
                now = null;
            } else if (inner > 0) continue;
            else if (name.equals("EXDATE")) for (String v : value.split(",")) {
                When w = when(params, v, z);
                if (w != null) now.without.add(w.at.toLocalDate());
            }
            else now.lines.putIfAbsent(name, new String[] {params, value});
        }
        // Ein verschobenes Mal steht als eigener Eintrag mit derselben Kennung da und fehlt in der Reihe.
        for (Event e : events) {
            String[] moved = e.lines.get("RECURRENCE-ID");
            When w = moved == null ? null : when(moved[0], moved[1], z);
            if (w != null) for (Event x : events) if (x != e && !x.lines.containsKey("RECURRENCE-ID") && x.text("UID").equals(e.text("UID"))) x.without.add(w.at.toLocalDate());
        }
        List<Found> out = new ArrayList<>();
        int n = 0;
        for (Event e : events) {
            if (e.text("STATUS").equalsIgnoreCase("CANCELLED")) continue;
            Found f = found(e, today, z);
            if (f == null) continue;
            f.dates.removeIf(a -> a.repeat == 0 && Dates.last(a, a.at, z) < today.toEpochDay());
            if (f.dates.isEmpty()) continue;
            while (n + f.dates.size() > MOST && !f.dates.isEmpty()) {
                f.dates.remove(f.dates.size() - 1);
                f.partly = true;
            }
            n += f.dates.size();
            if (!f.dates.isEmpty()) out.add(f);
        }
        long from = Dates.start(today.toEpochDay(), z);
        out.sort((x, y) -> Long.compare(Dates.coming(x.dates.get(0), from, z), Dates.coming(y.dates.get(0), from, z)));
        return out;
    }

    private static final Pattern LINE = Pattern.compile("([A-Za-z0-9-]+)((?:;[^\":;]*(?:\"[^\"]*\"[^\":;]*)*)*):(.*)");
    private static final Pattern TIME = Pattern.compile("(\\d{4})(\\d{2})(\\d{2})(?:T(\\d{2})(\\d{2})(\\d{2})?(Z?))?");
    private static final Pattern LENGTH = Pattern.compile("\\+?P(?:(\\d{1,3})W)?(?:(\\d{1,4})D)?(?:T(?:(\\d{1,4})H)?(?:(\\d{1,5})M)?(?:\\d{1,6}S)?)?");
    /** Outlook nennt Zeitzonen anders als der Rest der Welt. */
    private static final String[] ZONES = {"W. Europe Standard Time", "Europe/Berlin", "Romance Standard Time", "Europe/Paris", "Central Europe Standard Time", "Europe/Budapest", "Central European Standard Time", "Europe/Warsaw",
            "GMT Standard Time", "Europe/London", "E. Europe Standard Time", "Europe/Bucharest", "FLE Standard Time", "Europe/Kiev", "GTB Standard Time", "Europe/Athens", "Turkey Standard Time", "Europe/Istanbul", "Russian Standard Time", "Europe/Moscow"};

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                c = s.charAt(++i);
                b.append(c == 'n' || c == 'N' ? '\n' : c);
            } else if (c >= ' ' || c == '\t') b.append(c);
        }
        return b.toString();
    }

    private static ZoneId zone(String params, ZoneId z) {
        Matcher m = Pattern.compile("TZID=\"?([^\";]+)", Pattern.CASE_INSENSITIVE).matcher(params);
        if (!m.find()) return z;
        String id = m.group(1).trim();
        int i = Arrays.asList(ZONES).indexOf(id);
        Matcher tail = Pattern.compile("([A-Z][A-Za-z]+/[A-Za-z_/]+)$").matcher(id);
        try {
            return ZoneId.of(i >= 0 && i % 2 == 0 ? ZONES[i + 1] : tail.find() ? tail.group(1) : id);
        } catch (java.time.DateTimeException e) {
            return z;
        }
    }

    /** Die Zeit an der Uhr dieses Handys, null = nicht zu lesen. */
    private static When when(String params, String value, ZoneId z) {
        Matcher m = TIME.matcher(value.trim());
        if (!m.matches()) return null;
        try {
            When w = new When();
            LocalDate d = LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
            w.whole = m.group(4) == null;
            w.at = w.whole ? d.atStartOfDay() : d.atTime(Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)));
            if (!w.whole) w.at = w.at.atZone(m.group(7).isEmpty() ? zone(params, z) : ZoneOffset.UTC).withZoneSameInstant(z).toLocalDateTime();
            return w;
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }

    private static long length(Event e, When from, ZoneId z) {
        String[] end = e.lines.get("DTEND"), take = e.lines.get("DURATION");
        When to = end == null ? null : when(end[0], end[1], z);
        long n = 0;
        if (to != null) n = ChronoUnit.MINUTES.between(from.at, to.at);
        else if (take != null) {
            Matcher m = LENGTH.matcher(take[1].trim());
            int[] unit = {7 * 1440, 1440, 60, 1};
            if (m.matches()) for (int i = 0; i < 4; i++) if (m.group(i + 1) != null) n += Long.parseLong(m.group(i + 1)) * unit[i];
        }
        // Ganztägiges nennt als Ende den Tag danach.
        if (from.whole) n -= 1440;
        return Math.max(0, Math.min(Appointment.LONGEST, n));
    }

    private static Found found(Event e, LocalDate today, ZoneId z) {
        String[] start = e.lines.get("DTSTART");
        When from = start == null ? null : when(start[0], start[1], z);
        if (from == null) return null;
        Found f = new Found();
        String title = e.text("SUMMARY").replaceAll("\\s+", " "), place = e.text("LOCATION"), about = e.text("DESCRIPTION");
        f.title = title.isEmpty() ? T.t("Termin") : title.length() > 200 ? title.substring(0, 200) : title;
        f.place = place.replaceAll("\\s+", " ");
        f.about = about.length() > 1000 ? about.substring(0, 1000) : about;
        // Manche Kalender wiederholen den Ort in der Beschreibung.
        f.note = place.isEmpty() || about.contains(place) ? about : about.isEmpty() ? place : place + "\n" + about;
        if (f.note.length() > 1000) f.note = f.note.substring(0, 1000) + "…";
        int span = (int) length(e, from, z);
        LocalDate first = from.at.toLocalDate();
        String[] rule = e.lines.get("RRULE");
        if (rule == null) {
            f.dates.add(date(f, from, first, span, z));
            return f;
        }
        Map<String, String> r = new HashMap<>();
        for (String s : rule[1].trim().toUpperCase(java.util.Locale.ROOT).split(";")) if (s.indexOf('=') > 0) r.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        int often = series(r, first);
        if (often > 0) {
            // Mehrere Wochentage werden zu je einer Reihe.
            Set<DayOfWeek> days = new java.util.TreeSet<>();
            for (Object[] d : days(r)) days.add((DayOfWeek) d[1]);
            if (often == 1 || often == 3 || often == Alarm.YEARLY || days.isEmpty()) {
                days.clear();
                days.add(first.getDayOfWeek());
            }
            LocalDate week = first.with(DayOfWeek.MONDAY);
            for (DayOfWeek d : days) {
                LocalDate at = often == 1 || often == 3 || often == Alarm.YEARLY ? first : week.with(d);
                if (at.isBefore(first)) at = at.plusWeeks(often == Alarm.FORTNIGHT ? 2 : 1);
                Appointment a = date(f, from, at, span, z);
                a.repeat = often;
                for (LocalDate x : e.without) a.skips.add(x.toEpochDay());
                Dates.tidy(a, z);
                while (a.skips.size() > Appointment.SKIPS) a.skips.pollFirst();
                f.dates.add(a);
            }
            return f;
        }
        boolean endless = !r.containsKey("UNTIL") && !r.containsKey("COUNT");
        LocalDate last = today.plusYears(endless ? ENDLESS : AHEAD);
        When until = r.containsKey("UNTIL") ? when("", r.get("UNTIL"), z) : null;
        int left = number(r.get("COUNT"), Integer.MAX_VALUE);
        f.partly = endless;
        // Tag für Tag, das genügt für jede übliche Regel. Zwei Generationen reichen.
        for (LocalDate d = first; left > 0 && d.isBefore(first.plusYears(60)); d = d.plusDays(1)) {
            if (until != null && d.isAfter(until.at.toLocalDate())) break;
            if (d.isAfter(last)) {
                f.partly = true;
                break;
            }
            if (!d.equals(first) && !hits(r, first, d)) continue;
            left--;
            if (e.without.contains(d) || d.plusDays(span / 1440 + 1).isBefore(today)) continue;
            f.dates.add(date(f, from, d, span, z));
        }
        return f;
    }

    private static Appointment date(Found f, When from, LocalDate day, int span, ZoneId z) {
        Appointment a = new Appointment();
        a.title = f.title;
        a.note = f.note;
        a.whole = from.whole;
        a.span = span;
        a.at = day.atTime(from.whole ? Dates.MORNING : from.at.toLocalTime()).atZone(z).toInstant().toEpochMilli();
        return a;
    }

    private static int number(String s, int none) {
        return s != null && s.matches("\\d{1,6}") ? Integer.parseInt(s) : none;
    }

    /** BYDAY: {das wievielte Mal, 0 = jedes, Wochentag}. */
    private static List<Object[]> days(Map<String, String> r) {
        List<Object[]> l = new ArrayList<>();
        Matcher m = Pattern.compile("([+-]?\\d{1,2})?(MO|TU|WE|TH|FR|SA|SU)").matcher(r.getOrDefault("BYDAY", ""));
        while (m.find()) l.add(new Object[] {m.group(1) == null ? 0 : Integer.parseInt(m.group(1)), DayOfWeek.of(Arrays.asList("MO", "TU", "WE", "TH", "FR", "SA", "SU").indexOf(m.group(2)) + 1)});
        return l;
    }

    /** Die Nummer aus Alarm.REPEATS, wenn die App diese Regel genau so kennt, sonst 0. */
    private static int series(Map<String, String> r, LocalDate first) {
        for (String k : r.keySet()) if (!Arrays.asList("FREQ", "INTERVAL", "BYDAY", "BYMONTHDAY", "BYMONTH", "WKST").contains(k)) return 0;
        String freq = r.getOrDefault("FREQ", "");
        int every = number(r.get("INTERVAL"), 1);
        boolean days = r.containsKey("BYDAY"), same = r.getOrDefault("BYMONTHDAY", first.getDayOfMonth() + "").equals(first.getDayOfMonth() + ""), month = r.getOrDefault("BYMONTH", first.getMonthValue() + "").equals(first.getMonthValue() + "");
        if (freq.equals("WEEKLY") && !r.containsKey("BYMONTHDAY") && !r.containsKey("BYMONTH")) return every == 1 ? 2 : every == 2 ? Alarm.FORTNIGHT : 0;
        if (days || every != 1) return 0;
        // Den 29. bis 31. gibt es nicht in jedem Monat, dort lassen andere Kalender das Mal weg.
        if (freq.equals("MONTHLY") && same && !r.containsKey("BYMONTH") && first.getDayOfMonth() < 29) return 3;
        if (freq.equals("YEARLY") && same && month) return Alarm.YEARLY;
        return freq.equals("DAILY") && r.keySet().stream().noneMatch(k -> k.startsWith("BY")) ? 1 : 0;
    }

    /** Ob die Regel diesen Tag trifft. */
    private static boolean hits(Map<String, String> r, LocalDate first, LocalDate d) {
        int every = Math.max(1, number(r.get("INTERVAL"), 1));
        List<Object[]> days = days(r);
        String freq = r.getOrDefault("FREQ", "");
        if (r.containsKey("BYMONTH") && !Arrays.asList(r.get("BYMONTH").split(",")).contains(d.getMonthValue() + "")) return false;
        boolean day = days.isEmpty();
        for (Object[] x : days) {
            int n = (Integer) x[0];
            if (d.getDayOfWeek() != x[1]) continue;
            day |= n == 0 || n == (n > 0 ? (d.getDayOfMonth() - 1) / 7 + 1 : -((d.lengthOfMonth() - d.getDayOfMonth()) / 7 + 1));
        }
        List<String> in = r.containsKey("BYMONTHDAY") ? Arrays.asList(r.get("BYMONTHDAY").split(",")) : null;
        boolean date = in == null ? !days.isEmpty() || d.getDayOfMonth() == first.getDayOfMonth() : in.contains(d.getDayOfMonth() + "") || in.contains(d.getDayOfMonth() - d.lengthOfMonth() - 1 + "");
        switch (freq) {
            case "DAILY":
                return ChronoUnit.DAYS.between(first, d) % every == 0 && day;
            case "WEEKLY":
                return ChronoUnit.WEEKS.between(first.with(DayOfWeek.MONDAY), d.with(DayOfWeek.MONDAY)) % every == 0 && (days.isEmpty() ? d.getDayOfWeek() == first.getDayOfWeek() : day);
            case "MONTHLY":
                return ChronoUnit.MONTHS.between(first.withDayOfMonth(1), d.withDayOfMonth(1)) % every == 0 && day && date;
            case "YEARLY":
                return (d.getYear() - first.getYear()) % every == 0 && (r.containsKey("BYMONTH") || d.getMonthValue() == first.getMonthValue()) && day && date;
            default:
                return false;
        }
    }
}
