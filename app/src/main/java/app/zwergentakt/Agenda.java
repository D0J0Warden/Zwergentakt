package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Der Kalender zum Mitnehmen: die Zeilen für die Tabelle und für das PDF (AgendaPdf). */
final class Agenda {
    static final int DATE = 0, SCHOOL = 1, CLOSED = 2, BIRTH = 3, FREE = 4, BIN = 5, FEAST = 6;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy"), TIME = DateTimeFormatter.ofPattern("HH:mm");

    static final class Line {
        final int type;
        /** Der erste und der letzte Tag. */
        final long from;
        long to;
        /** Bei ganzen Tagen leer. */
        final String time;
        /** Uhrzeit des Endes, sonst leer. */
        String until = "";
        private long start;
        final String title, kind, note;
        String who;
        /** Eigene Farbe auf dem Papier, 0 = die der Art. */
        int color;
        private final Object item;
        /** Beginn und Ende in Millisekunden, 0 = ganze Tage. Gleich = ohne Ende. */
        private long begin, end;

        Line(int type, long from, long to, String time, String title, String kind, String who, String note, Object item) {
            this.type = type;
            this.from = from;
            this.to = to;
            this.time = time;
            this.title = title;
            this.kind = kind;
            this.who = who;
            this.note = note;
            this.item = item;
        }

        boolean on(long day) {
            return day >= from && day <= to;
        }
    }

    private Agenda() {}

    /**
     * @param rows nach Tag geordnet, siehe DatesPage.span
     * @param free Ferien und freie Tage je Kind, siehe DatesPage.free
     * @param notes ob Orte und Notizen mitgehen. Sie können etwas verraten, etwa ein Geschenk
     */
    static List<Line> lines(List<Dates.Row> rows, List<Object[]> free, long from, long to, boolean notes, ZoneId z) {
        List<Line> l = new ArrayList<>();
        for (Object[] f : free) {
            Holidays.Span s = (Holidays.Span) f[0];
            String title = T.t(s.title), who = (String) f[1];
            Line same = null;
            for (Line x : l) if (x.title.equals(title) && x.from == Math.max(from, s.from) && x.to == Math.min(to, s.to)) same = x;
            if (same != null) same.who += ", " + who;
            else l.add(new Line(FREE, Math.max(from, s.from), Math.min(to, s.to), "", title, T.t("Schulferien"), who, "", null));
        }
        for (Dates.Row r : rows) {
            long day = r.epoch(z);
            // Jeder Tag eines Termins ist eine eigene Zeile, hier wird er wieder einer.
            Line whole = null;
            if (r.date != null) for (Line x : l) if (x.item == r.item && x.start == r.start) whole = x;
            if (whole != null) {
                whole.to = day;
                continue;
            }
            if (r.kind.equals(Birthdays.NAME)) {
                Thing t = (Thing) r.item;
                String turns = t == null ? r.below : Birthdays.turns(t.at, Birthdays.year(t), day);
                String note = !notes ? turns : r.below.replace("\n", ", ");
                l.add(new Line(BIRTH, day, day, "", r.title, T.t(Birthdays.NAME), "", note, null));
                continue;
            }
            // Was das Handy verlässt, verrät von einem privaten Termin nur die Zeit.
            if (r.item != null && r.item.secret) {
                l.add(timed(new Line(DATE, day, day, r.day ? "" : clock(r.at, z), T.t(Dates.PRIVATE), T.t("Termin"), "", "", r.item), r, z));
                continue;
            }
            int type = r.kind.equals("Schließtage") ? CLOSED : r.kind.isEmpty() ? DATE : SCHOOL;
            // Mehrere Schließtage hintereinander sind ein Eintrag.
            Line last = null;
            if (type == CLOSED) for (Line x : l) if (x.item == r.item && x.to == day - 1) last = x;
            if (last != null) {
                last.to = day;
                continue;
            }
            String who = r.who.isEmpty() ? T.t("Alle") : String.join(", ", r.who);
            l.add(timed(new Line(type, day, day, r.day ? "" : clock(r.at, z), r.title + (r.off ? " (" + T.t("Abgesagt") + ")" : ""), T.t(r.kind.isEmpty() ? "Termin" : r.kind), who, notes ? r.below.replace("\n", ", ") : "", r.item), r, z));
        }
        l.sort((x, y) -> x.from != y.from ? Long.compare(x.from, y.from) : x.time.compareTo(y.time));
        return l;
    }

    /** Das Essen zu Hause als ganze Tage dazu, nach Tag einsortiert. */
    static void meals(List<Line> l, List<Thing> meals) {
        for (Thing t : meals) l.add(new Line(DATE, t.at, t.at, "", T.t(DinnerPage.SLOTS[DinnerPage.slot(t)]) + ": " + t.title, T.t(DinnerPage.NAME), "", "", t));
        l.sort((x, y) -> x.from != y.from ? Long.compare(x.from, y.from) : x.time.compareTo(y.time));
    }

    /** Was die Müllabfuhr wann holt, als ganze Tage dazu. */
    static void bins(List<Line> l, List<Thing> bins, long from, long to) {
        for (java.util.Map.Entry<Long, List<Thing>> e : Bins.ahead(bins, from, (int) (to - from) + 1).entrySet()) for (Thing t : e.getValue()) {
            Line x = new Line(BIN, e.getKey(), e.getKey(), "", Bins.label(t), T.t("Müllabfuhr"), "", Bins.note(t, e.getKey()).replace("\n", "; "), t);
            x.color = Bins.PRINT[Bins.kind(t)];
            l.add(x);
        }
        l.sort((x, y) -> x.from != y.from ? Long.compare(x.from, y.from) : x.time.compareTo(y.time));
    }

    /** Feiertage als ganze Tage dazu. Was nicht überall gilt, färbt den Tag auf dem Papier nicht. */
    static void feasts(List<Line> l, java.util.Map<Long, Feast.Day> days) {
        for (java.util.Map.Entry<Long, Feast.Day> e : days.entrySet()) {
            Line x = new Line(FEAST, e.getKey(), e.getKey(), "", e.getValue().name, T.t("Feiertag"), "", "", null);
            if (e.getValue().partly) x.color = 0xFF5E6670;
            l.add(x);
        }
        l.sort((x, y) -> x.from != y.from ? Long.compare(x.from, y.from) : x.time.compareTo(y.time));
    }

    private static String clock(long t, ZoneId z) {
        return java.time.Instant.ofEpochMilli(t).atZone(z).format(TIME);
    }

    private static Line timed(Line x, Dates.Row r, ZoneId z) {
        x.start = r.start;
        if (r.date != null ? !r.date.whole : !r.day) {
            x.begin = r.date != null ? r.start : r.at;
            x.end = r.date != null ? Dates.end(r.date, r.start, z) : x.begin;
        }
        if (r.date != null && !r.date.whole && r.date.span > 0) x.until = clock(Dates.end(r.date, r.start, z), z);
        return x;
    }

    /** Für andere Kalender. Private Termine fehlen ganz, auch ihre Zeit. */
    static String ics(List<Line> l, long now) {
        StringBuilder b = new StringBuilder();
        Ics.open(b);
        for (Line x : l) {
            Item i = x.item instanceof Item ? (Item) x.item : null;
            if (i != null && i.secret) continue;
            // Dieselbe Kennung bei jedem Export, damit ein zweites Einlesen nichts verdoppelt.
            String id = (i == null || i.id.isEmpty() ? Integer.toHexString((x.kind + x.title).hashCode()) : i.id) + "-" + (x.begin == 0 ? x.from : x.begin / 60_000);
            String note = x.type == DATE || x.type == BIRTH ? x.note : x.kind + (x.note.isEmpty() ? "" : ": " + x.note);
            boolean named = !x.who.isEmpty() && !x.who.equals(T.t("Alle"));
            Ics.event(b, id, x.begin == 0 ? x.from : x.begin, x.begin == 0 ? x.to + 1 : x.end, x.begin == 0, x.type == BIRTH ? T.t("Geburtstag: {0}", x.title) : named ? x.title + " (" + x.who + ")" : x.title, note, now);
        }
        Ics.close(b);
        return b.toString();
    }

    static String csv(List<Line> l) {
        StringBuilder b = new StringBuilder("\uFEFF" + T.t("Von;Bis;Uhrzeit;Titel;Art;Für;Notiz") + "\r\n");
        for (Line x : l) {
            b.append(LocalDate.ofEpochDay(x.from).format(DAY)).append(';').append(LocalDate.ofEpochDay(x.to).format(DAY)).append(';').append(x.time).append(x.until.isEmpty() ? "" : "–" + x.until);
            for (String s : new String[] {x.title, x.kind, x.who, x.note}) b.append(';').append(Csv.quote(s));
            b.append("\r\n");
        }
        return b.toString();
    }
}
