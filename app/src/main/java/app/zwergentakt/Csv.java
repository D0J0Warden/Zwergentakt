package app.zwergentakt;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Alle Einträge als Tabelle, mit Semikolon und BOM, damit deutsches Excel sie direkt öffnet. */
final class Csv {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private Csv() {}

    static String write(List<SleepMath.Sleep> sleeps, List<Event> events, List<Appointment> dates, SleepMath.Settings s, ZoneId z) {
        List<Object[]> rows = new ArrayList<>();
        for (SleepMath.Sleep x : sleeps) {
            rows.add(new Object[] {x.start, (SleepMath.isNight(x, s, z) ? T.t("Nachtschlaf") : T.t("Schläfchen")) + ";" + time(x.start, z) + ";"
                    + time(x.end, z) + ";" + (x.end == 0 ? "" : (x.end - x.start) / SleepMath.MIN) + ";;;"
                    + (x.mood == 0 ? "" : quote(T.t("Stimmung: {0}", T.t(Mood.NAMES[x.mood]))))});
        }
        for (Event e : events) {
            rows.add(new Object[] {e.at, T.t(Event.NAMES[e.type]) + ";" + time(e.at, z) + ";" + time(e.end, z) + ";;"
                    + (Event.LIMITS[e.type] == null && e.type != Event.SICK || e.value == 0 ? "" : Event.number(e.value)) + ";"
                    + Event.UNITS[e.type == Event.SICK && e.value > 0 ? Event.TEMPERATURE : e.type] + ";" + quote(e.type == Event.TOOTH ? Teeth.name(e.text) : Done.untimed(e) ? e.text + ", " + T.t("ohne Uhrzeit") : Tile.is(e) || Done.is(e) ? e.text : e.type != Event.SICK || e.note.isEmpty() ? T.list(e.text) : T.t("{0}. Maßnahmen: {1}", T.list(e.text), e.note))});
        }
        for (Appointment d : dates) {
            String text = d.title.replace(" + ", ", ") + (d.cancelled == 0 ? "" : ". " + d.cancelText()) + (d.note.isEmpty() ? "" : ". " + d.note);
            rows.add(new Object[] {d.at, "Termin;" + time(d.at, z) + ";" + (d.span == 0 && !d.whole ? "" : time(Dates.end(d, d.at, z), z)) + ";;;;" + quote(text)});
        }
        Collections.sort(rows, (a, b) -> Long.compare((Long) a[0], (Long) b[0]));
        StringBuilder b = new StringBuilder("\uFEFF" + T.t("Art;Beginn;Ende;Dauer in Minuten;Wert;Einheit;Text") + "\r\n");
        for (Object[] r : rows) b.append(r[1]).append("\r\n");
        return b.toString();
    }

    private static String time(long t, ZoneId z) {
        return t == 0 ? "" : Instant.ofEpochMilli(t).atZone(z).format(TIME);
    }

    static String quote(String s) {
        // Tabellenprogramme würden Text, der so beginnt, als Formel ausführen.
        if (s.matches("(?s)^[=+\\-@\\t\\r].*")) s = "'" + s;
        return s.isEmpty() ? "" : "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
