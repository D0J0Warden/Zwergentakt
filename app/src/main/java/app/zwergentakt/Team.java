package app.zwergentakt;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Rechnet für Pinnwand, Aufgabenverteilung und Abstimmungen. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Team {
    private Team() {}

    // ---------------------------------------------------------------- Aufgabenverteilung

    /** Alle, die sich abwechseln, in ihrer Reihenfolge. Leer = wer gerade Zeit hat. */
    static List<String> people(Thing job) {
        return Life.lines(job.text);
    }

    /** Wer jetzt dran ist, leer = wer gerade Zeit hat. Mit jedem Abhaken ist die nächste Person dran. */
    static String turn(Thing job, long day) {
        List<String> l = people(job);
        if (l.isEmpty()) return "";
        // Gerade abgehakt: noch zeigen, wer es war.
        int n = job.count - (Life.ticked(job, day) ? 1 : 0);
        return l.get(Math.floorMod(n, l.size()));
    }

    /** Gibt die Aufgabe an die nächste Person weiter, ohne sie abzuhaken. */
    static void skip(Thing job, long day) {
        List<String> l = people(job);
        if (l.size() < 2) return;
        // Nur die beiden tauschen, danach geht es in der alten Reihenfolge weiter.
        int n = Math.floorMod(job.count - (Life.ticked(job, day) ? 1 : 0), l.size()), next = (n + 1) % l.size();
        String x = l.get(n);
        l.set(n, l.get(next));
        l.set(next, x);
        job.text = String.join("\n", l);
    }

    static boolean mine(Thing job, String me, long day) {
        return !me.isEmpty() && turn(job, day).equalsIgnoreCase(me);
    }

    // ---------------------------------------------------------------- Abstimmungen

    static List<String> options(Thing poll) {
        return Life.lines(poll.text);
    }

    /** Beendet von Hand oder nach dem letzten Tag. */
    static boolean closed(Thing poll, long today) {
        return poll.state == 1 || poll.at > 0 && today > poll.at;
    }

    /** Je Person eine Stimme mit fester Kennung, damit zwei Handys sie nicht doppelt anlegen. */
    static String voteId(Thing poll, String who) {
        return "vote-" + poll.id + "-" + who.trim().toLowerCase(java.util.Locale.ROOT);
    }

    static Thing vote(List<Thing> all, Thing poll, String who) {
        String id = voteId(poll, who);
        for (Thing t : all) if (t.id.equals(id)) return t;
        return null;
    }

    /** Wer für welche Möglichkeit ist, in der Reihenfolge der Möglichkeiten. */
    static Map<String, List<String>> result(List<Thing> all, Thing poll) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        List<String> names = options(poll);
        for (String n : names) out.put(n, new ArrayList<>());
        for (Thing t : all) if (t.kind.equals(Thing.VOTE) && t.title.equals(poll.id) && t.state >= 0 && t.state < names.size()) out.get(names.get(t.state)).add(t.text);
        return out;
    }

    /** Die Möglichkeiten mit den meisten Stimmen, mehrere bei Gleichstand, leer ohne Stimmen. */
    static List<String> winners(Map<String, List<String>> result) {
        int most = 1;
        for (List<String> l : result.values()) most = Math.max(most, l.size());
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : result.entrySet()) if (e.getValue().size() == most) out.add(e.getKey());
        return out;
    }

    /** Löscht eine Abstimmung mit allen Stimmen. */
    static void drop(List<Thing> all, String poll) {
        all.removeIf(t -> t.id.equals(poll) || t.kind.equals(Thing.VOTE) && t.title.equals(poll));
    }

    // ---------------------------------------------------------------- Pinnwand

    /** Angeheftete zuerst, dann die neuesten. Abgelaufene fehlen. */
    static List<Thing> pins(List<Thing> all, long today) {
        List<Thing> l = Life.of(all, Thing.PIN);
        l.removeIf(t -> t.value > 0 && t.value < today);
        l.sort((x, y) -> x.state != y.state ? y.state - x.state : Long.compare(y.at, x.at));
        return l;
    }

    /** Was ein Abgleich neu gebracht hat, je Art die Zeilen für die Benachrichtigung. known: Kennungen von vorher. */
    static java.util.Map<String, List<String>> fresh(List<Thing> things, java.util.Set<String> known, String me, Rights rights, long now) {
        java.util.Map<String, List<String>> out = new java.util.HashMap<>();
        for (Thing t : things) {
            boolean kind = t.kind.equals(Thing.PIN) && t.count == 0 || t.kind.equals(Thing.POLL) && t.count == 0 && t.state == 0 || t.kind.equals(Thing.SHOP) && t.state == 0;
            // Beim ersten Abgleich kommt vieles auf einmal, das nicht neu ist.
            if (!kind || known.contains(t.id) || t.mod < now - 2 * SleepMath.DAY || !me.isEmpty() && t.by.equals(me) || rights != null && rights.level(t.kind) == Rights.HIDE) continue;
            out.computeIfAbsent(t.kind, x -> new ArrayList<>()).add(t.kind.equals(Thing.SHOP) || t.by.isEmpty() ? t.title : t.by + ": " + t.title);
        }
        return out;
    }
}
