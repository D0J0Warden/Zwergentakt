package app.zwergentakt;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Was eine Person im gemeinsamen Profil ändern darf. Die Rolle gehört zum Handy und steht als Thing.ROLE in der gemeinsamen Datei.
 * Die App hält sich daran, verschlüsselt aber nichts: Wer den Einladungscode hat, könnte die Datei auch anders lesen.
 */
final class Role {
    static final int PARENT = 0, CARER = 1, CHILD = 2, VIEWER = 3;
    static final String[] NAMES = {"Eltern", "Großeltern und Betreuung", "Kind", "Nur ansehen"};
    static final String[] TEXTS = {"Dürfen alles und vergeben die Rollen", "Tragen ein, was im Alltag passiert. Angaben zum Kind, Termine, Notfallkarte und Taschengeld ändern nur Eltern",
            "Sieht nur eine einfache Ansicht mit eigenen Aufgaben, Schule, Pinnwand und Abstimmungen", "Sieht alles, ändert aber nichts"};

    /** Das ändern nur Eltern. */
    private static final Set<String> PARENTS = new HashSet<>(Arrays.asList(Thing.ROLE, Thing.INFO, Thing.MONEY, Thing.ALLOWANCE, Thing.LIMIT, Thing.REWARD, Thing.PICKUP, Thing.SHOT, Thing.PASS,
            Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE, Thing.LAND, Thing.EVENING, Thing.DUE));
    /** Hier hakt ein Kind nur ab. */
    private static final Set<String> TICKS = new HashSet<>(Arrays.asList(Thing.JOB, Thing.CHORE, Thing.HABIT, Thing.HOBBY));

    private Role() {}

    static boolean valid(int role) {
        return role >= PARENT && role <= VIEWER;
    }

    /** Kennung des Eintrags zu einem Handy. */
    static String id(String phone) {
        return "role-" + phone;
    }

    /** Rolle für das nächste Handy, das der Einladung folgt. */
    static final String NEXT = "next";

    static Thing of(List<Thing> all, String phone) {
        for (Thing t : all) if (t.id.equals(id(phone))) return t;
        return null;
    }

    /** Schlaf, Tagebuch und Vorrat. */
    static boolean diary(int role) {
        return role == PARENT || role == CARER;
    }

    /**
     * Ob eine Änderung erlaubt ist.
     * @param before null = neu
     * @param after null = gelöscht
     */
    static boolean may(int role, String me, Thing before, Thing after) {
        if (role == PARENT) return true;
        if (role == VIEWER) return false;
        Thing x = after == null ? before : after;
        String kind = x.kind;
        if (PARENTS.contains(kind)) return false;
        boolean own = before == null || !me.isEmpty() && before.by.equals(me);
        switch (kind) {
            case Thing.PIN:
                // Melden darf jeder, sonst nur Eigenes ändern.
                return own || after != null && before.count == 0 && after.count == 1 && after.title.equals(before.title);
            case Thing.POLL:
                return own;
            case Thing.VOTE:
                return me.isEmpty() || x.text.equals(me) || after == null;
            default:
        }
        if (role == CARER) return true;
        if (kind.equals(Thing.TASK) || kind.equals(Thing.WISH)) return true;
        return TICKS.contains(kind) && before != null && after != null && before.title.equals(after.title) && before.text.equals(after.text) && before.value == after.value && before.state == after.state;
    }

    /** Welche Erinnerungen ein Handy mit dieser Rolle zeigt. */
    static boolean rings(int role, String kind) {
        if (kind.equals(Thing.EVENING) || kind.equals(Thing.DUE)) return role == PARENT;
        return role != CHILD || kind.equals(Thing.HABIT) || kind.equals(Thing.TASK) || kind.equals(Thing.JOB) || kind.equals(Thing.LAND);
    }
}
