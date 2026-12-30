package app.zwergentakt;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Ein Termin als Kalenderdatei nach RFC 5545. Am Computer gibt es kein Formular eines Kalenders, das sich öffnen ließe, siehe Cal. */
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
}
