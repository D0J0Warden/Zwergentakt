package app.lichtblick.schlummerzeit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Was beim Weinen geholfen hat. Gespeichert als Notiz, damit auch ältere Versionen im gemeinsamen Profil den Eintrag lesen:
 * note beginnt mit MARK, dahinter stehen die Versuche; value sagt, ob es half.
 */
final class Calm {
    static final String NAME = "Weinen";
    private static final String MARK = "Weinen|";
    private static final int HELPED = 1, FAILED = 2;
    static final String[] WAYS = {"Tragen", "Wiegen", "Singen", "Trinken", "Schnuller", "Musik", "Neue Windel", "Frische Luft", "Hinlegen"};

    private Calm() {}

    /** Ergebnis für eine Sache, die probiert wurde. */
    static final class Way {
        final String name;
        int helped, tried;

        Way(String name) {
            this.name = name;
        }

        /** Wenige Versuche zählen vorsichtiger, sonst stünde einmal probiert immer ganz oben. */
        double score() {
            return (helped + 1.0) / (tried + 2.0);
        }
    }

    static boolean is(Event e) {
        return e.type == Event.NOTE && e.note.startsWith(MARK);
    }

    static boolean helped(Event e) {
        return e.value == HELPED;
    }

    static String ways(Event e) {
        return e.note.substring(MARK.length());
    }

    static void set(Event e, String ways, boolean helped) {
        e.type = Event.NOTE;
        e.note = MARK + ways;
        e.value = helped ? HELPED : FAILED;
        e.text = (helped ? "Geholfen hat: " : "Nicht geholfen hat: ") + ways;
    }

    /** Das Hilfreichste zuerst. */
    static List<Way> rank(List<Event> events) {
        Map<String, Way> all = new LinkedHashMap<>();
        for (Event e : events) {
            if (!is(e)) continue;
            for (String s : ways(e).split(",")) {
                String name = s.trim();
                if (name.isEmpty()) continue;
                Way w = all.computeIfAbsent(name, Way::new);
                w.tried++;
                if (helped(e)) w.helped++;
            }
        }
        List<Way> out = new ArrayList<>(all.values());
        out.sort((a, b) -> Double.compare(b.score(), a.score()));
        return out;
    }
}
