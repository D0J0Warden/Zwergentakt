package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Die eingerichteten Seiten eines Handys zum Übernehmen: was auf Heute, im Tagebuch und im Reiter Orga steht und was festgehalten wird.
 * Jedes Handy legt nur seine eigene Einrichtung in die gemeinsame Datei, als Thing.SETUP mit log = Zeilen aus Schlüssel und Werten, getrennt durch Tabulatoren.
 */
final class Setup {
    private static final String ID = "setup-", SLEEP = "sleep:";

    private Setup() {}

    /** sleep: je Kind sein Platz in der Familie und die Wahl aus Track.sleeps. */
    static String pack(Store s, Map<String, Integer> sleep) {
        StringBuilder b = new StringBuilder();
        line(b, "auto", Collections.singletonList(s.autoMenu ? "1" : "0"));
        line(b, "simple", Collections.singletonList(s.simple ? "1" : "0"));
        line(b, "all", Collections.singletonList(s.allAges ? "1" : "0"));
        line(b, "home", s.home);
        line(b, "diary", s.diary);
        line(b, "shown", s.shown);
        line(b, "hidden", s.hidden);
        line(b, "track", s.track);
        line(b, "need", s.need);
        for (Map.Entry<String, Integer> k : new TreeMap<>(sleep).entrySet()) line(b, SLEEP + k.getKey(), Collections.singletonList(k.getValue() + ""));
        return b.toString();
    }

    private static void line(StringBuilder b, String key, List<String> values) {
        b.append(b.length() == 0 ? "" : "\n").append(key);
        for (String v : values) b.append('\t').append(v);
    }

    private static Map<String, List<String>> read(String log) {
        Map<String, List<String>> m = new TreeMap<>();
        for (String l : log.split("\n")) {
            List<String> x = new ArrayList<>(Arrays.asList(l.split("\t")));
            m.put(x.remove(0), x);
        }
        return m;
    }

    /** Übernimmt alles bis auf den Schlaf je Kind. false, wenn der Text keine Einrichtung ist, dann bleibt alles wie es war. */
    static boolean apply(Store s, String log) {
        Map<String, List<String>> m = read(log);
        if (!m.containsKey("home") || !m.containsKey("diary")) return false;
        s.autoMenu = on(m, "auto");
        s.simple = on(m, "simple");
        s.allAges = on(m, "all");
        fill(s.home, m.get("home"));
        fill(s.diary, m.get("diary"));
        fill(s.shown, m.get("shown"));
        fill(s.hidden, m.get("hidden"));
        fill(s.track, m.get("track"));
        fill(s.need, m.get("need"));
        return true;
    }

    private static boolean on(Map<String, List<String>> m, String key) {
        return m.containsKey(key) && m.get(key).contains("1");
    }

    private static void fill(List<String> to, List<String> from) {
        to.clear();
        if (from != null) to.addAll(from);
    }

    /** Die Wahl zum Schlaf bei einem Kind, -1 = nicht dabei. */
    static int sleep(String log, String slot) {
        List<String> x = slot.isEmpty() ? null : read(log).get(SLEEP + slot);
        int i = x == null ? -1 : Arrays.asList(Track.BY_AGE + "", Track.SLEEP_ON + "", Track.SLEEP_OFF + "").indexOf(String.join("", x));
        return i < 0 ? -1 : new int[] {Track.BY_AGE, Track.SLEEP_ON, Track.SLEEP_OFF}[i];
    }

    /** Legt die eigene Einrichtung ab. Ohne Änderung bleibt der Eintrag gleich und die Datei muss nicht noch einmal übertragen werden. */
    static void publish(List<Thing> things, String self, String log) {
        for (Thing t : things) if (t.kind.equals(Thing.SETUP) && t.id.equals(ID + self)) {
            t.log = log;
            return;
        }
        Thing t = new Thing();
        t.kind = Thing.SETUP;
        t.id = ID + self;
        t.log = log;
        things.add(t);
    }

    /** Einrichtungen der anderen: Name und Text. phones: Namen der anderen Handys nach Kennung. */
    static Map<String, String> others(List<Thing> things, Map<String, String> phones) {
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<String, String> p : phones.entrySet()) {
            for (Thing t : things) if (t.kind.equals(Thing.SETUP) && t.id.equals(ID + p.getKey()) && read(t.log).containsKey("home")) {
                Thing person = Person.mine(things, p.getKey());
                String name = person == null || person.title.isEmpty() ? p.getValue() : person.title, free = name;
                for (int i = 2; out.containsKey(free); i++) free = name + " " + i;
                out.put(free, t.log);
            }
        }
        return out;
    }
}
