package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Erledigte To-dos und Aufgaben der Familie im Tagebuch. Gespeichert als Notiz, damit auch ältere Versionen in der gemeinsamen Datei den Eintrag lesen:
 * note beginnt mit HABIT oder JOB, dahinter stehen Kennung, Tag und Name; text ist der Name in der Sprache dieses Handys.
 * Aufgaben liegen bei der Familie, To-dos beim Kind. Was ohne Uhrzeit abgehakt wurde, vor 6.0 oder bei abgeschaltetem Tagebuch, steht nur als Tag in Thing.log.
 */
final class Done {
    private static final String HABIT = "To-do|", JOB = "Aufgabe|";
    /** Event.value: mit Uhrzeit, aus dem Tagebuch genommen, nur der Tag bekannt. */
    static final int TIMED = 0, HIDDEN = 1, UNTIMED = 2;

    private Done() {}

    static boolean marked(String note) {
        return note.startsWith(HABIT) || note.startsWith(JOB);
    }

    static boolean is(Event e) {
        return e.type == Event.NOTE && marked(e.note) && e.note.matches("(?s)[^|]*\\|[^|]*\\|\\d{1,7}\\|.*");
    }

    static boolean job(Event e) {
        return e.note.startsWith(JOB);
    }

    static boolean hidden(Event e) {
        return e.value == HIDDEN && is(e);
    }

    static boolean untimed(Event e) {
        return e.value == UNTIMED && is(e);
    }

    /** Vorschläge der App sind übersetzt, eigene Namen bleiben. */
    static String name(Event e) {
        return T.t(e.note.split("\\|", 4)[3]);
    }

    static String detail(Event e) {
        return T.t(job(e) ? "Aufgabe" : "To-do") + (untimed(e) ? ", " + T.t("ohne Uhrzeit") : "");
    }

    private static String key(Thing t, long day) {
        return (t.kind.equals(Thing.JOB) ? JOB : HABIT) + t.id + "|" + day + "|";
    }

    private static boolean of(Event e, Thing t, long day) {
        return is(e) && e.note.startsWith(key(t, day));
    }

    private static Event event(Thing t, long day, long at, int state) {
        Event e = new Event();
        e.type = Event.NOTE;
        e.at = at;
        e.value = state;
        e.note = key(t, day) + t.title;
        e.text = T.t(t.title);
        return e;
    }

    /** Hakt für heute ab oder wieder auf und führt das Tagebuch mit. on = ob Erledigtes dort stehen soll. */
    static void check(Thing t, List<Event> events, boolean on, long now, ZoneId z) {
        long day = Event.day(now, z).toEpochDay();
        boolean once = Life.rhythm(t) == Life.ONCE, was = once ? !t.log.isEmpty() : Life.done(t, day);
        List<Event> old = old(t, events, z);
        // Ein einmaliges geht auch an einem späteren Tag wieder auf.
        String mine = once ? key(t, 0).replaceFirst("0\\|$", "") : key(t, day);
        Life.check(t, day);
        if (was) events.removeIf(e -> is(e) && e.note.startsWith(mine));
        else if (on) events.add(event(t, day, now, TIMED));
        // Alte Tage fallen aus dem Häkchen heraus und bleiben sonst nicht im Tagebuch.
        if (!once) for (Event e : old) {
            long d = Long.parseLong(e.note.split("\\|", 4)[2]);
            if (d == day || Life.done(t, d)) continue;
            // Auf jedem Handy dieselbe Kennung, sonst stünde der Tag doppelt da.
            e.id = "done-" + t.id + "-" + d;
            events.add(e);
        }
    }

    /** Abgehakte Tage ohne Eintrag im Tagebuch. Sie werden nur gezeigt und nicht gespeichert. */
    static List<Event> old(Thing t, List<Event> events, ZoneId z) {
        List<Event> out = new ArrayList<>();
        Set<String> have = new HashSet<>();
        for (Event e : events) if (is(e)) have.add(e.note.substring(0, e.note.length() - e.note.split("\\|", 4)[3].length()));
        for (String s : t.log.split(",")) {
            if (!s.matches("\\d{1,7}")) continue;
            long day = Long.parseLong(s);
            if (have.add(key(t, day))) out.add(event(t, day, LocalDate.ofEpochDay(day).atStartOfDay(z).toInstant().toEpochMilli(), UNTIMED));
        }
        return out;
    }

    static List<Event> old(List<Thing> things, List<Event> events, ZoneId z) {
        List<Event> out = new ArrayList<>();
        for (Thing t : things) if ((t.kind.equals(Thing.HABIT) || t.kind.equals(Thing.JOB)) && !t.log.isEmpty()) out.addAll(old(t, events, z));
        return out;
    }

    /** Neue Zeit oder aus dem Tagebuch nehmen (at = 0). Verborgen statt gelöscht, sonst käme der Tag aus dem Häkchen zurück. */
    static void change(List<Event> events, Event e, long at) {
        Event x = null;
        // Ein Abgleich kann die Einträge inzwischen ersetzt haben.
        for (Event i : events) if (is(i) && i.note.equals(e.note)) x = i;
        if (x == null) events.add(x = e);
        x.value = at == 0 ? HIDDEN : TIMED;
        if (at != 0) x.at = at;
    }

    /** Alles, was sich zeigen lässt. */
    static List<Event> shown(List<Event> events) {
        boolean any = false;
        for (Event e : events) any |= hidden(e);
        if (!any) return events;
        List<Event> l = new ArrayList<>(events);
        l.removeIf(Done::hidden);
        return l;
    }
}
