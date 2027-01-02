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

    /** Nur in der gemeinsamen Datei einer Betreuung stehen ausschließlich diese Arten. */
    private static final Set<String> ONLY = new HashSet<>(Arrays.asList(Thing.CARE, Thing.PERSON, Thing.RIGHTS, Thing.KEY, Thing.ROLE));

    /** Ob das der Inhalt einer Familie ist. Auch sie führt ihre Betreuungen mit, für den anderen Elternteil, ist aber selbst keine. */
    static boolean family(List<Thing> things) {
        for (Thing t : things) if (Homes.KINDS.contains(t.kind) && !ONLY.contains(t.kind)) return true;
        return false;
    }

    static String line(Thing t, String key) {
        for (String s : t.log.split("\n")) if (s.startsWith(key + "=")) return s.substring(key.length() + 1);
        return "";
    }

    /** Setzt eine Zeile, die anderen bleiben. */
    static void line(Thing t, String key, String value) {
        List<String> l = new ArrayList<>(Arrays.asList(t.log.split("\n")));
        String now = key + "=" + value.replace('\n', ' ');
        int at = 0;
        while (at < l.size() && !l.get(at).startsWith(key + "=")) at++;
        if (at < l.size()) l.set(at, now);
        else l.add(now);
        l.removeIf(String::isEmpty);
        t.log = String.join("\n", l);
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
        line(t, "kids", String.join(", ", kids));
        line(t, "areas", String.join(",", on));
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

    /** Bis wann ein Code dieser Betreuung schon eingelesen ist, damit ein älterer nicht noch einmal gilt. back = Rückgabe. */
    static long used(android.content.Context c, String id, boolean back) {
        return prefs(c).getLong((back ? "back-" : "give-") + id, 0);
    }

    static void used(android.content.Context c, String id, boolean back, long at) {
        prefs(c).edit().putLong((back ? "back-" : "give-") + id, at).apply();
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
            r.set(i, !areas.contains(share) ? Rights.HIDE : i != Rights.ABOUT && !share.equals(DATES) || SICK.contains(i) && areas.contains(DIARY) ? Rights.EDIT : Rights.SEE);
        }
        return r;
    }

    // ---------------------------------------------------------------- Was in die Datei kommt

    /** Diese Arten gehören immer nur den Eltern, auch wenn ihr Bereich dabei ist. */
    private static final Set<String> KEEP = new HashSet<>(Arrays.asList(Thing.EVENING, Thing.DUE, Thing.PAPER, Thing.PASS, Thing.GIFT, Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE, Thing.CHECK, Thing.TREAT, Thing.PAUSE));

    static boolean gives(Set<String> areas, Thing t) {
        if (t.kind.equals(Thing.INFO)) return true;
        // Notizen zum Kind geben Eltern einzeln frei.
        if (t.kind.equals(Thing.LIKES) && t.state != AboutPage.SHARED) return false;
        if (KEEP.contains(t.kind) || Homes.KINDS.contains(t.kind)) return false;
        // Wer abholen darf und wann die Kita zu ist, gehört zum Bereich Kita.
        return areas.contains(share(Rights.area(t)));
    }

    /** Erledigtes von früher braucht die Betreuung nicht. Hat sie es gerade erst abgehakt, erfahren es die Eltern noch. */
    static boolean gives(Set<String> areas, Thing t, long from) {
        return gives(areas, t) && !(past(t, from) && (!t.kind.equals(Thing.TASK) || t.mod < from));
    }

    /** Töpfchen, Mahlzeiten und fertige Hausaufgaben aus der Zeit vor from. */
    static boolean past(Thing t, long from) {
        if (t.kind.equals(Thing.POTTY)) return t.at < from;
        boolean day = t.kind.equals(Thing.MEAL) || t.kind.equals(Thing.TASK) && t.count != 0;
        return day && t.at < java.time.Instant.ofEpochMilli(from).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay();
    }

    static boolean sick(int type) {
        return type == Event.MEDICINE || type == Event.SICK || type == Event.TEMPERATURE;
    }

    /** Darauf kann eine Betreuung für ein paar Stunden am ehesten verzichten. */
    static boolean spare(String kind) {
        return kind.equals(Thing.HABIT) || kind.equals(Thing.CHORE) || kind.equals(Thing.REWARD) || kind.equals(Thing.PACK) || kind.equals(Thing.TILE);
    }

    /** day = heutiger Tag, damit beide Handys denselben Auszug bilden. */
    static boolean gives(Set<String> areas, Event e, long from) {
        return areas.contains(sick(e.type) ? DATES : DIARY) && e.at >= from;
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
            // Der andere Elternteil hat per QR-Code übergeben, dann gilt dessen Kennung.
            if (Baton.is(care)) Baton.follow(care, m);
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
