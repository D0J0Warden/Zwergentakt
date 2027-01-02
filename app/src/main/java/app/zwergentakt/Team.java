package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Rechnet für Pinnwand, Aufgabenverteilung und Abstimmungen. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Team {
    private Team() {}

    // ---------------------------------------------------------------- Aufgabenverteilung

    /** Aufteilung in Thing.state: im Wechsel, irgendjemand aus der Liste, feste Wochentage je Person. */
    static final int TURNS = 0, ANYONE = 1, FIXED = 2;

    /** Alle aus der Liste, in ihrer Reihenfolge. Leer = wer gerade Zeit hat. */
    static List<String> people(Thing job) {
        List<String> l = new ArrayList<>();
        for (String s : Life.lines(job.text)) l.add(s.split("\t", 2)[0].trim());
        return l;
    }

    /** Je Person ihre Wochentage, Montag = Bit 0. Nur bei fester Aufteilung gefüllt. */
    static Map<String, Integer> days(Thing job) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (job.state != FIXED) return out;
        for (String s : Life.lines(job.text)) {
            String[] p = s.split("\t", 2);
            int bits = 0;
            try {
                if (p.length > 1) bits = Integer.parseInt(p[1].trim()) & 127;
            } catch (NumberFormatException e) {
                // Unlesbare Tage zählen wie keine.
            }
            out.put(p[0].trim(), bits);
        }
        return out;
    }

    /** Setzt feste Tage und damit auch den Rhythmus. Personen ohne Tag bleiben in der Liste. Ohne einen einzigen Tag gilt „irgendjemand“. */
    static void fix(Thing job, Map<String, Integer> days) {
        int all = 0;
        List<String> l = new ArrayList<>();
        for (Map.Entry<String, Integer> e : days.entrySet()) {
            all |= e.getValue();
            l.add(e.getKey() + "\t" + e.getValue());
        }
        job.state = all == 0 ? ANYONE : FIXED;
        job.text = String.join("\n", all == 0 ? new ArrayList<>(days.keySet()) : l);
        Life.rhythm(job, all == 0 ? Life.DAILY : Life.WEEKDAYS, all);
    }

    /** Wer an diesem Tag dran ist, mehrere heißt: eine Person davon reicht. Leer = wer gerade Zeit hat. */
    static List<String> turn(Thing job, long day) {
        List<String> l = people(job);
        if (l.isEmpty() || job.state == ANYONE) return l;
        if (job.state == FIXED) {
            int bit = 1 << java.time.LocalDate.ofEpochDay(day).getDayOfWeek().getValue() - 1;
            List<String> out = new ArrayList<>();
            for (Map.Entry<String, Integer> e : days(job).entrySet()) if ((e.getValue() & bit) != 0) out.add(e.getKey());
            return out;
        }
        // Gerade abgehakt: noch zeigen, wer es war.
        int n = job.count - (Life.ticked(job, day) ? 1 : 0);
        return java.util.Collections.singletonList(l.get(Math.floorMod(n, l.size())));
    }

    /** Ob sich eine Person diesmal vertreten lassen kann. */
    static boolean swaps(Thing job) {
        return job.state == TURNS && people(job).size() > 1;
    }

    /** Gibt die Aufgabe an die nächste Person weiter, ohne sie abzuhaken. */
    static void skip(Thing job, long day) {
        if (!swaps(job)) return;
        List<String> l = people(job);
        // Nur die beiden tauschen, danach geht es in der alten Reihenfolge weiter.
        int n = Math.floorMod(job.count - (Life.ticked(job, day) ? 1 : 0), l.size()), next = (n + 1) % l.size();
        String x = l.get(n);
        l.set(n, l.get(next));
        l.set(next, x);
        job.text = String.join("\n", l);
    }

    static boolean mine(Thing job, String me, long day) {
        if (me.isEmpty()) return false;
        for (String s : turn(job, day)) if (s.equalsIgnoreCase(me)) return true;
        return false;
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

    // ---------------------------------------------------------------- Einkaufslisten

    /** Je Liste, was offen ist, dahinter was seit since gekauft wurde. Leere Listen fehlen. */
    static Map<String, List<Thing>> goods(List<Thing> all, long since) {
        Map<String, List<Thing>> out = new LinkedHashMap<>();
        // Die Listen behalten ihren Platz, auch wenn auf einer gerade das Letzte abgehakt wurde.
        for (Thing t : Life.of(all, Thing.SHOP)) if (t.state == 0 || t.at >= since) out.computeIfAbsent(t.log, x -> new ArrayList<>()).add(t);
        for (List<Thing> l : out.values()) l.sort((x, y) -> x.state - y.state);
        return out;
    }

    /** Ob andere etwas aufgeschrieben haben, das dieses Handy noch nicht gezeigt hat. */
    static boolean newGoods(List<Thing> all, java.util.Set<String> seen, String me) {
        for (Thing t : all) if (t.kind.equals(Thing.SHOP) && t.state == 0 && !seen.contains(t.id) && !t.by.equals(me)) return true;
        return false;
    }

    /** So viele Tage bleibt Gekauftes im Verlauf. */
    static final int HISTORY = 14;

    /** Hakt ab oder nimmt den Haken zurück. Mit dem letzten offenen Punkt ist der Einkauf abgeschlossen und kommt in den Verlauf. */
    static void buy(List<Thing> all, Thing t, String me, long now) {
        t.state = 1 - t.state;
        t.at = now;
        t.text = t.state == 1 ? me : "";
        t.value = 0;
        if (t.state == 0) return;
        for (Thing x : all) if (x.kind.equals(Thing.SHOP) && x.log.equals(t.log) && x.state == 0) return;
        close(all, t.log);
    }

    /** Alles Abgehakte einer Liste kommt in den Verlauf, auch wenn noch etwas offen ist. */
    static void close(List<Thing> all, String list) {
        for (Thing x : all) if (x.kind.equals(Thing.SHOP) && x.log.equals(list) && x.state == 1) x.value = 1;
    }

    /** Was vor heute abgehakt wurde, gehört auch ohne Abschließen in den Verlauf. */
    static boolean past(Thing t, long today, java.time.ZoneId zone) {
        return t.state == 1 && (t.value == 1 || day(t, zone) < today);
    }

    private static long day(Thing t, java.time.ZoneId zone) {
        return java.time.Instant.ofEpochMilli(t.at).atZone(zone).toLocalDate().toEpochDay();
    }

    /** Der Verlauf: je Liste und Tag ein Einkauf, der neueste zuerst. */
    static List<List<Thing>> trips(List<Thing> all, long today, java.time.ZoneId zone) {
        Map<String, List<Thing>> out = new LinkedHashMap<>();
        List<Thing> l = Life.of(all, Thing.SHOP);
        l.removeIf(t -> !past(t, today, zone) || day(t, zone) < today - HISTORY);
        l.sort((x, y) -> Long.compare(y.at, x.at));
        for (Thing t : l) out.computeIfAbsent(day(t, zone) + "|" + t.log, x -> new ArrayList<>()).add(t);
        return new ArrayList<>(out.values());
    }

    /** Alles, was nach seiner Zeit gelöscht wird: alte Einkäufe und abgelaufene Sprachnachrichten. */
    static List<Thing> stale(List<Thing> all, long today, java.time.ZoneId zone) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : all) if (voice(t) && t.value > 0 && t.value < today || t.kind.equals(Thing.SHOP) && t.state == 1 && day(t, zone) < today - HISTORY) l.add(t);
        return l;
    }

    // ---------------------------------------------------------------- Pinnwand

    /** Angeheftete zuerst, dann die neuesten. Abgelaufene fehlen. */
    static List<Thing> pins(List<Thing> all, long today) {
        List<Thing> l = Life.of(all, Thing.PIN);
        l.removeIf(t -> t.value > 0 && t.value < today);
        l.sort((x, y) -> x.state != y.state ? y.state - x.state : Long.compare(y.at, x.at));
        return l;
    }

    /** Noch offen an Pinnwand, bei Abstimmungen oder auf der Einkaufsliste. */
    static boolean current(Thing t) {
        return t.kind.equals(Thing.PIN) && t.count == 0 || t.kind.equals(Thing.POLL) && t.count == 0 && t.state == 0 || t.kind.equals(Thing.SHOP) && t.state == 0 || t.kind.equals(Thing.ASK) && t.state == Asks.OPEN;
    }

    /** Was ein Abgleich neu gebracht hat, je Art die Zeilen für die Benachrichtigung. known: Kennungen von vorher. */
    static java.util.Map<String, List<String>> fresh(List<Thing> things, java.util.Set<String> known, String me, Rights rights, long now) {
        java.util.Map<String, List<String>> out = new java.util.HashMap<>();
        for (Thing t : things) {
            // Beim ersten Abgleich kommt vieles auf einmal, das nicht neu ist.
            if (!current(t) || known.contains(t.id) || t.mod < now - 2 * SleepMath.DAY || !me.isEmpty() && t.by.equals(me) || rights != null && rights.level(t) == Rights.HIDE) continue;
            out.computeIfAbsent(t.kind, x -> new ArrayList<>()).add(t.kind.equals(Thing.ASK) ? Asks.ask(t) : t.kind.equals(Thing.SHOP) || t.by.isEmpty() ? t.title : t.by + ": " + t.title);
        }
        return out;
    }

    // ---------------------------------------------------------------- Gesprochenes

    /** „und“ und „oder“ in der Reihenfolge von T.CODES, sie trennen gesprochene Listen. */
    private static final String[] AND = {"und|oder", "and|or", "et|ou", "y|e|o|u", "e|ed|o", "i|oraz|lub|albo", "a|nebo", "en|of", "e|ou", "ve|veya", "і|й|та|або", "и|или", "و|أو|ثم"};

    /** Aus „Milch und zwei Brote, Butter“ werden drei Zeilen. */
    static List<String> spoken(String s, String lang) {
        List<String> out = new ArrayList<>();
        String and = "(?:" + AND[Math.max(0, Arrays.asList(T.CODES).indexOf(lang))] + ")\\s+";
        for (String x : s.split("(?iu)\\s*(?:[,;،]\\s+|\\n\\s*)(?:" + and + ")?|\\s+" + and)) {
            String t = upper(x.trim());
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    static String upper(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(T.locale()) + s.substring(1);
    }

    /** So viele Sprachnachrichten hängen höchstens gleichzeitig, denn jedes Handy lädt die ganze Familiendatei. Abgelaufene werden deshalb auch gelöscht, siehe stale. */
    static final int VOICES = 5;

    // ---------------------------------------------------------------- Von einer Familie zur anderen

    /** Ein Termin als Nachricht. log = „@Zeit, Tabulator, Name im Kalender“, ältere Apps zeigen einfach den Text. */
    static Thing invite(String text, long at, String title, long day) {
        Thing t = new Thing();
        t.kind = Thing.PIN;
        t.title = text;
        t.log = "@" + at + "\t" + title.replaceAll("\\s+", " ");
        t.value = day;
        return t;
    }

    /** Dieselbe Nachricht für eine andere Familie. Wer sie dort oben anheftet, entscheidet sie selbst. */
    static Thing forward(Thing pin) {
        Thing t = new Thing();
        t.kind = Thing.PIN;
        t.title = pin.title;
        t.text = pin.text;
        t.value = pin.value;
        t.log = pin.log;
        reporter(t, "");
        return t;
    }

    private static String[] dated(Thing pin) {
        String[] p = pin.log.split("\t", 3);
        return p.length > 1 && p[0].matches("@\\d{1,15}") ? p : null;
    }

    /** Wann der Termin in dieser Nachricht ist, 0 = keiner. */
    static long date(Thing pin) {
        String[] p = dated(pin);
        return p == null ? 0 : Long.parseLong(p[0].substring(1));
    }

    static String dateTitle(Thing pin) {
        String[] p = dated(pin);
        return p == null ? "" : p[1];
    }

    /** Wer die Nachricht gemeldet hat. Es steht hinter dem Termin, falls es einen gibt. */
    static String reporter(Thing pin) {
        String[] p = dated(pin);
        return p == null ? pin.log : p.length > 2 ? p[2] : "";
    }

    static void reporter(Thing pin, String who) {
        String[] p = dated(pin);
        pin.log = p == null ? who : p[0] + "\t" + p[1] + (who.isEmpty() ? "" : "\t" + who);
    }

    static boolean voice(Thing pin) {
        return pin.kind.equals(Thing.PIN) && !pin.text.isEmpty();
    }
}
