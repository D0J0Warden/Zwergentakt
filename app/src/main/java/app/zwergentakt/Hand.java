package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Übergabe von Kindern an Babysitter, Tagesmutter und Co. Jede Betreuung hat eine eigene gemeinsame Datei mit einem Auszug, den die Eltern festlegen.
 * Eltern bieten an, die Betreuung bestätigt. Zurückgeben bestätigen die Eltern, zurücknehmen können sie jederzeit. Danach verschwinden die Kinder vom Handy der Betreuung.
 */
final class Hand {
    /** Bei den Eltern, angeboten, übernommen, soll zurück. */
    static final int HOME = 0, OFFERED = 1, WITH = 2, RETURNING = 3;
    static final String DIARY = "diary", DATES = "dates", SCHOOL = "school", CHORES = "chores";
    static final String[] AREAS = {DIARY, SCHOOL, CHORES, DATES};
    static final String[] NAMES = {"Schlaf, Essen und Tagebuch", "Kita, Schule und Hausaufgaben", "Aufgaben und To-dos", "Termine, Krankheit und Medikamente"};
    /** Was bei einer neuen Betreuung schon ausgewählt ist. */
    static final List<String> USUAL = Arrays.asList(DIARY, SCHOOL, CHORES);
    /** So viele Tage zurück bekommt die Betreuung Schlaf und Tagebuch. */
    private static final int DAYS = 7;

    private Hand() {}

    static Thing make(String who, String parents) {
        Thing t = new Thing();
        t.kind = Thing.CARE;
        t.id = "care-" + Circle.newSlot();
        t.title = who;
        t.text = parents;
        t.at = System.currentTimeMillis();
        return t;
    }

    static Thing of(List<Thing> things) {
        for (Thing t : things) if (t.kind.equals(Thing.CARE)) return t;
        return null;
    }

    private static String line(Thing t, String key) {
        for (String s : t.log.split("\n")) if (s.startsWith(key + "=")) return s.substring(key.length() + 1);
        return "";
    }

    /** Namen der Kinder zum Anzeigen, auch bevor die Betreuung sie übernommen hat. */
    static String kids(Thing t) {
        return line(t, "kids");
    }

    static Set<String> areas(Thing t) {
        Set<String> l = new HashSet<>(Arrays.asList(line(t, "areas").split(",")));
        l.retainAll(Arrays.asList(AREAS));
        return l;
    }

    static void set(Thing t, List<String> kids, Collection<String> areas) {
        List<String> on = new ArrayList<>(Arrays.asList(AREAS));
        on.retainAll(areas);
        t.log = "kids=" + String.join(", ", kids).replace('\n', ' ') + "\nareas=" + String.join(",", on);
    }

    /** Stellt den Stand um. Auch bei falsch gehender Uhr ist er neuer als der alte. */
    static void step(Thing t, int state) {
        t.state = state;
        t.at = Math.max(System.currentTimeMillis(), t.at + 1);
    }

    private static android.content.SharedPreferences prefs(android.content.Context c) {
        return c.getSharedPreferences("hands", android.content.Context.MODE_PRIVATE);
    }

    /** Merkt sich, dass die Änderung von diesem Handy kam: Darüber braucht es keine Benachrichtigung. */
    static void moved(android.content.Context c, Thing t, boolean here) {
        if (here) prefs(c).edit().putLong(t.id, t.at).apply();
    }

    static boolean moved(android.content.Context c, Thing t) {
        return prefs(c).getLong(t.id, 0) == t.at;
    }

    /** Was die Betreuung selbst umstellen darf: annehmen, ablehnen, zurückgeben und sich dabei umentscheiden. */
    static boolean may(Thing before, Thing after) {
        if (before == null || after == null || !before.title.equals(after.title) || !before.text.equals(after.text) || !before.log.equals(after.log)) return false;
        int from = before.state, to = after.state;
        return from == to || from == OFFERED && (to == WITH || to == HOME) || from == WITH && to == RETURNING || from == RETURNING && to == WITH;
    }

    /** Ob die Kinder gerade auf dem Handy der Betreuung sein sollen. */
    static boolean there(Thing t) {
        return t != null && (t.state == WITH || t.state == RETURNING);
    }

    private static final Set<Integer> SICK = new HashSet<>(Arrays.asList(Rights.SICK, Rights.TEMPERATURE, Rights.MEDICINE));

    /** Zu welchem Teil der Übergabe eine Kategorie aus Rights gehört, leer = wird nie übergeben. */
    private static String share(int area) {
        switch (Rights.AREAS.get(area).old) {
            case "sleep":
                return DIARY;
            case "dates":
                // Gewicht, Zähne und erste Male stehen im Tagebuch.
                return area == Rights.GROWTH || area == Rights.TEETH || area == Rights.MILESTONE ? DIARY : DATES;
            case "school":
                return SCHOOL;
            case "chores":
                return CHORES;
            default:
                return "";
        }
    }

    /** Die Rechte der Betreuung in diesen Kindern. */
    static Rights rights(Set<String> areas) {
        Rights r = new Rights();
        for (int i = 0; i < r.levels.length; i++) {
            String share = share(i);
            r.set(i, !areas.contains(share) ? Rights.HIDE : !share.equals(DATES) || SICK.contains(i) && areas.contains(DIARY) ? Rights.EDIT : Rights.SEE);
        }
        return r;
    }

    // ---------------------------------------------------------------- Was in die Datei kommt

    /** Diese Arten gehören immer nur den Eltern, auch wenn ihr Bereich dabei ist. */
    private static final Set<String> KEEP = new HashSet<>(Arrays.asList(Thing.EVENING, Thing.DUE, Thing.PAPER, Thing.PASS, Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE, Thing.CHECK, Thing.TREAT, Thing.PAUSE));

    static boolean gives(Set<String> areas, Thing t) {
        if (t.kind.equals(Thing.INFO)) return true;
        if (KEEP.contains(t.kind) || Homes.KINDS.contains(t.kind)) return false;
        // Wer abholen darf und wann die Kita zu ist, gehört zum Bereich Kita.
        return areas.contains(share(Rights.area(t)));
    }

    /** day = heutiger Tag, damit beide Handys denselben Auszug bilden. */
    static boolean gives(Set<String> areas, Event e, long from) {
        boolean sick = e.type == Event.MEDICINE || e.type == Event.SICK || e.type == Event.TEMPERATURE;
        return areas.contains(sick ? DATES : DIARY) && e.at >= from;
    }

    static boolean gives(Set<String> areas, SleepMath.Sleep s, long from) {
        return areas.contains(DIARY) && (s.end == 0 || s.end >= from);
    }

    static boolean gives(Set<String> areas, Appointment a, long today) {
        return areas.contains(DATES) && a.at >= today;
    }

    static long from(long today) {
        return today - DAYS * SleepMath.DAY;
    }

    /** Was die Betreuung nicht ändert, nehmen die Eltern auch nicht aus der Datei an. */
    static boolean takes(Set<String> areas, String kind) {
        Thing t = new Thing();
        t.kind = kind;
        return !kind.equals(Thing.INFO) && !kind.equals(Thing.PICKUP) && gives(areas, t);
    }

    // ---------------------------------------------------------------- Spiegel in der Familie

    /** Der Stand steht auch in der Familie, damit der andere Elternteil ihn sieht und die Kinder zurücknehmen kann. Das Neuere gewinnt. true, wenn sich eine Seite geändert hat. */
    static boolean mirror(Thing care, List<Thing> family) {
        Thing m = null;
        for (Thing t : family) if (t.kind.equals(Thing.CARE) && t.id.equals(care.id)) m = t;
        if (m == null) {
            family.add(copy(care));
            return true;
        }
        if (m.at > care.at) {
            care.state = m.state;
            care.at = m.at;
        }
        String before = m.content();
        m.title = care.title;
        m.text = care.text;
        m.log = care.log;
        m.state = care.state;
        m.at = care.at;
        return !m.content().equals(before);
    }

    private static Thing copy(Thing t) {
        Thing x = new Thing();
        x.kind = t.kind;
        x.id = t.id;
        x.title = t.title;
        x.text = t.text;
        x.log = t.log;
        x.state = t.state;
        x.at = t.at;
        return x;
    }
}
