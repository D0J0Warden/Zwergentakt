package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;

/**
 * Eigene Kacheln: selbst benannte Knöpfe für alles, was die App nicht von sich aus kennt.
 * Ein Eintrag daraus ist eine Notiz, damit ihn auch ältere Versionen im gemeinsamen Profil lesen:
 * note beginnt mit MARK, dahinter stehen Emoji und Name; text ist der ganze Satz „Name: Text“.
 */
final class Tile {
    private static final String MARK = "Kachel|";
    static final String[] EMOJI = {"⭐", "❤️", "📌", "🌳", "🛁", "🍎", "💧", "📖", "🎈", "🚗", "🐶", "🧴"};
    static final int LENGTH = 30;

    private Tile() {}

    static List<Thing> all(List<Thing> things) {
        return Life.of(things, Thing.TILE);
    }

    /** Die Kacheln für die Seite Heute. */
    static List<Thing> home(List<Thing> things) {
        List<Thing> out = new ArrayList<>(all(things));
        out.removeIf(t -> t.state == 1);
        return out;
    }

    /** Ob vor dem Eintragen nach dem Text gefragt wird. */
    static boolean asks(Thing t) {
        return t.count == 1;
    }

    static String emoji(Thing t) {
        return t.log.isEmpty() ? EMOJI[0] : t.log;
    }

    /** Ein Name ohne Zeilenumbrüche und Trennzeichen, höchstens LENGTH Zeichen, ohne ein Emoji zu zerschneiden. */
    static String clean(String name) {
        String s = name.replaceAll("[|\\s]+", " ").trim();
        return s.codePointCount(0, s.length()) <= LENGTH ? s : s.substring(0, s.offsetByCodePoints(0, LENGTH)).trim();
    }

    /** Ein neuer Eintrag aus einer Kachel. */
    static Event event(Thing t, String words, long at) {
        Event e = new Event();
        e.type = Event.NOTE;
        e.at = at;
        e.note = MARK + emoji(t) + "|" + t.title;
        words(e, words);
        return e;
    }

    static boolean is(Event e) {
        return e.type == Event.NOTE && e.note.startsWith(MARK) && e.note.indexOf('|', MARK.length()) > 0;
    }

    static String emoji(Event e) {
        return e.note.substring(MARK.length(), e.note.indexOf('|', MARK.length()));
    }

    static String name(Event e) {
        return e.note.substring(e.note.indexOf('|', MARK.length()) + 1);
    }

    /** Der Text ohne den Namen davor. */
    static String words(Event e) {
        String name = name(e);
        return e.text.equals(name) ? "" : e.text.startsWith(name + ": ") ? e.text.substring(name.length() + 2) : e.text;
    }

    static void words(Event e, String words) {
        String s = words.trim();
        e.text = s.isEmpty() ? name(e) : name(e) + ": " + s;
    }

    /** Alle Einträge einer Kachel. Sie gehören über den Namen dazu, nach dem Umbenennen zählt sie neu. */
    static List<Event> of(Thing t, List<Event> events) {
        List<Event> out = new ArrayList<>();
        for (Event e : events) if (is(e) && name(e).equals(t.title)) out.add(e);
        return out;
    }
}
