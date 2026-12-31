package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;

/** Vorschläge für die Reise-Packliste nach Alter, Dauer, Wetter und Vorhaben. Alles lässt sich danach ändern. */
final class Trip {
    static final int WARM = 0, COLD = 1, BOTH = 2;
    static final String[] WEATHER = {"Warm", "Kalt", "Beides"};
    static final String[] EXTRAS = {"Baden", "Wandern", "Camping", "Mit dem Auto", "Mit Bahn oder Flugzeug"};
    static final int SWIM = 0, HIKE = 1, CAMP = 2, CAR = 3, FLY = 4;
    /** Für alle zusammen, steht so in Thing.text. */
    static final String ALL = "Für alle";
    /** Mehr nimmt niemand mit, dann wird unterwegs gewaschen. */
    static final int CLOTHES = 7;

    private Trip() {}

    static final class Need {
        final String title, who;
        final int count;

        Need(String title, String who, int count) {
            this.title = title;
            this.who = who;
            this.count = count;
        }
    }

    /**
     * Für ein Kind.
     * @param months Alter am ersten Tag, negativ = unbekannt
     * @param diapers Windeln je Tag laut Tagebuch, 0 = unbekannt
     */
    static List<Need> child(String who, double months, int days, int weather, List<Integer> extras, double diapers) {
        List<Need> l = new ArrayList<>();
        int n = Math.max(1, Math.min(days, CLOTHES));
        boolean baby = months >= 0 && months < 12, small = months >= 0 && months < 36, warm = weather != COLD, cold = weather != WARM, swim = extras.contains(SWIM);
        if (baby) {
            add(l, who, "Bodys", n + 2);
            add(l, who, "Strampler oder Hosen", n + 1);
        } else {
            add(l, who, "Unterhosen", small ? n + 2 : n);
            add(l, who, small ? "Bodys oder Unterhemden" : "Unterhemden", n);
            add(l, who, "Lange Hosen", cold ? Math.max(2, (n + 1) / 2) : 1);
        }
        if (warm) {
            add(l, who, "T-Shirts", n);
            if (!baby) add(l, who, "Kurze Hosen, Röcke oder Kleider", Math.max(2, (n + 1) / 2));
            add(l, who, "Sonnenhut", 1);
        }
        if (cold) {
            add(l, who, "Langarmshirts", n);
            add(l, who, "Warme Jacke", 1);
            add(l, who, "Mütze, Schal und Handschuhe", 1);
        }
        add(l, who, "Pullover oder Strickjacke", cold ? 2 : 1);
        add(l, who, "Socken", n);
        add(l, who, "Schlafanzug", days > 4 || small ? 2 : 1);
        if (!baby) add(l, who, "Schuhe zum Wechseln", 1);
        if (!baby) add(l, who, "Regenjacke", 1);
        if (small) {
            add(l, who, "Schlafsack", 1);
            add(l, who, "Windeln", diapers > 0 ? (int) Math.ceil(diapers * (days + 1)) : 1);
            add(l, who, "Feuchttücher", 1);
            add(l, who, "Wickelunterlage", 1);
            add(l, who, "Lätzchen", 2);
        }
        if (baby) {
            add(l, who, "Spucktücher", Math.min(n + 1, 6));
            add(l, who, "Fläschchen, Milchpulver und Bürste, falls nötig", 1);
            add(l, who, "Babyfon", 1);
            add(l, who, "Trage oder Tuch", 1);
        }
        if (months >= 5 && months < 36) add(l, who, "Kinderbesteck und Trinkbecher", 1);
        if (small) add(l, who, "Kinderwagen oder Buggy", 1);
        if (months < 0 || months < 96) add(l, who, "Kuscheltier", 1);
        if (small) add(l, who, "Schnuller, falls nötig", 2);
        add(l, who, "Zahnbürste und Zahnpasta", 1);
        add(l, who, months >= 36 ? "Spiele, Malsachen und Bücher" : "Spielzeug und Bilderbuch", 1);
        if (months >= 72) add(l, who, "Kopfhörer", 1);
        if (swim) {
            add(l, who, "Badesachen", 2);
            if (small) add(l, who, "Schwimmwindeln", Math.min(days, 7));
            add(l, who, "Badeschuhe", 1);
            if (months < 0 || months < 120) add(l, who, "Schwimmhilfe", 1);
        }
        if (extras.contains(HIKE)) {
            add(l, who, small ? "Kraxe oder Trage für unterwegs" : "Feste Schuhe", 1);
            if (!small) add(l, who, "Kleiner Rucksack", 1);
            add(l, who, "Trinkflasche", 1);
        }
        if (extras.contains(CAMP)) {
            if (!small) add(l, who, "Schlafsack", 1);
            add(l, who, "Isomatte oder Reisebett", 1);
            add(l, who, "Gummistiefel", 1);
        }
        if (extras.contains(CAR) && (months < 0 || months < 144)) add(l, who, "Kindersitz", 1);
        return l;
    }

    static List<Need> all(int days, int weather, List<Integer> extras, boolean abroad) {
        List<Need> l = new ArrayList<>();
        add(l, ALL, abroad ? "Ausweise und Reisepässe, auch für die Kinder" : "Ausweise", 1);
        add(l, ALL, "Krankenkassenkarten", 1);
        add(l, ALL, "Geld und Karten", 1);
        add(l, ALL, "Buchungen und Adressen", 1);
        add(l, ALL, "Ladegeräte", 1);
        add(l, ALL, "Pflaster", 1);
        if (Edition.medical) {
            add(l, ALL, "Fieberthermometer und eure Medikamente", 1);
            add(l, ALL, "Impfausweise", 1);
        }
        if (weather != COLD || extras.contains(SWIM)) add(l, ALL, "Sonnencreme", 1);
        if (weather != COLD) add(l, ALL, "Mückenschutz", 1);
        add(l, ALL, "Taschentücher", 1);
        add(l, ALL, "Snacks und Getränke für die Fahrt", 1);
        add(l, ALL, "Beutel für Schmutzwäsche", days > 5 ? 2 : 1);
        if (days > CLOTHES) add(l, ALL, "Waschmittel für unterwegs", 1);
        if (extras.contains(SWIM)) add(l, ALL, "Handtücher", 2);
        if (extras.contains(CAR)) add(l, ALL, "Sonnenschutz für die Autofenster", 1);
        if (extras.contains(FLY)) add(l, ALL, "Tickets", 1);
        if (extras.contains(CAMP)) {
            add(l, ALL, "Zelt, Heringe und Hammer", 1);
            add(l, ALL, "Taschenlampen", 2);
            add(l, ALL, "Kocher, Geschirr und Besteck", 1);
        }
        return l;
    }

    private static void add(List<Need> l, String who, String title, int count) {
        l.add(new Need(title, who, Math.max(1, count)));
    }

    // ---------------------------------------------------------------- Gespeicherte Reisen

    static List<Integer> extras(Thing trip) {
        List<Integer> l = new ArrayList<>();
        for (String s : trip.text.split(",")) if (s.matches("\\d") && Integer.parseInt(s) < EXTRAS.length) l.add(Integer.parseInt(s));
        return l;
    }

    /** Die nächste Reise zuerst, vergangene am Ende. */
    static List<Thing> trips(List<Thing> all, long today) {
        List<Thing> l = Life.of(all, Thing.TRIP);
        l.sort((a, b) -> {
            boolean pa = past(a, today), pb = past(b, today);
            return pa != pb ? pa ? 1 : -1 : pa ? Long.compare(b.at, a.at) : Long.compare(a.at, b.at);
        });
        return l;
    }

    static boolean past(Thing t, long today) {
        return t.at + Math.max(1, t.count) <= today;
    }

    /** Was zu einer Reise gehört, je Person in der Reihenfolge der Liste. Für alle steht vorn. */
    static Map<String, List<Thing>> gear(List<Thing> all, Thing trip) {
        List<Thing> l = Life.of(all, Thing.GEAR);
        l.removeIf(t -> !t.log.equals(trip.id));
        l.sort((a, b) -> a.value != b.value ? Double.compare(a.value, b.value) : a.id.compareTo(b.id));
        Map<String, List<Thing>> m = new TreeMap<>((a, b) -> a.equals(b) ? 0 : a.equals(ALL) ? -1 : b.equals(ALL) ? 1 : a.compareTo(b));
        for (Thing t : l) m.computeIfAbsent(t.text, k -> new ArrayList<>()).add(t);
        return m;
    }

    /** Wie viel schon eingepackt ist: fertig, insgesamt. */
    static int[] done(List<Thing> all, Thing trip) {
        int[] n = new int[2];
        for (Thing t : all) if (t.kind.equals(Thing.GEAR) && t.log.equals(trip.id)) {
            n[1]++;
            if (t.state == 1) n[0]++;
        }
        return n;
    }

    static String name(Thing gear) {
        return (gear.count > 1 ? gear.count + " × " : "") + T.t(gear.title);
    }
}
