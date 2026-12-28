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
    static final int PARENT = 0, CARER = 1, CHILD = 2, VIEWER = 3, OWN = 4;
    static final String[] NAMES = {"Eltern", "Großeltern und Betreuung", "Kind", "Nur ansehen"};
    static final String[] TEXTS = {"Dürfen alles und vergeben die Rollen", "Tragen ein, was im Alltag passiert. Angaben zum Kind, Termine, Notfallkarte und Taschengeld ändern nur Eltern",
            "Sieht nur eine einfache Ansicht mit eigenen Aufgaben, Schule, Pinnwand und Abstimmungen", "Sieht alles, ändert aber nichts"};

    /** Das ändern nur Eltern. */
    private static final Set<String> PARENTS = new HashSet<>(Arrays.asList(Thing.ROLE, Thing.RIGHTS, Thing.HOME, Thing.PERSON, Thing.KEY, Thing.INFO, Thing.MONEY, Thing.ALLOWANCE, Thing.LIMIT, Thing.REWARD, Thing.PICKUP, Thing.SHOT, Thing.PASS,
            Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE, Thing.LAND, Thing.EVENING, Thing.DUE));
    /** Hier hakt ein Kind nur ab. */
    private static final Set<String> TICKS = new HashSet<>(Arrays.asList(Thing.JOB, Thing.CHORE, Thing.HABIT, Thing.HOBBY));

    private Role() {}

    static boolean valid(int role) {
        return role >= PARENT && role <= OWN;
    }

    /** Kennung der Rechte, mit denen Eltern eine feste Rolle für ihre Familie angepasst haben. */
    static String standard(int role) {
        return "rights-" + role;
    }

    /** Die Rechte zu einer Person oder null, wenn die feste Rolle gilt. */
    static Thing rights(List<Thing> things, Thing person) {
        return person.state == PARENT ? null : Rights.of(things, person.state == OWN ? person.text : standard(person.state));
    }

    /** Was am Handy gilt. Wurde die selbst angelegte Rolle gelöscht, bleibt das Ansehen. */
    static int effective(List<Thing> things, Thing person) {
        return rights(things, person) != null ? OWN : person.state == OWN ? VIEWER : person.state;
    }

    static String name(List<Thing> things, Thing person) {
        Thing own = person.state == OWN ? rights(things, person) : null;
        return own != null ? own.title : T.t(NAMES[person.state == OWN ? VIEWER : person.state]);
    }

    /** Je weiter vorn, desto mehr darf die Rolle. Ist ein Kind in mehreren Familien, gilt die stärkste. */
    static int rank(int role) {
        return role == PARENT ? 0 : role == CARER ? 1 : role == OWN ? 2 : role == CHILD ? 3 : 4;
    }

    /** Kennung des Eintrags zu einem Handy. */
    static String id(String phone) {
        return "role-" + phone;
    }

    /** Bis Version 4.1: Rolle für das nächste Handy, das der Einladung folgt. */
    static final String NEXT = "next";

    /** Bis Version 4.1 stand die Rolle je Handy da, jetzt bei der Person. */
    static Thing of(List<Thing> all, String phone) {
        for (Thing t : all) if (t.id.equals(id(phone))) return t;
        return null;
    }

    /** Schlaf, Tagebuch und Vorrat. */
    static boolean diary(int role, Rights own) {
        return role == PARENT || role == CARER || role == OWN && own != null && own.levels[Rights.SLEEP] == Rights.EDIT;
    }

    /**
     * Ob eine Änderung erlaubt ist.
     * @param before null = neu
     * @param after null = gelöscht
     */
    static boolean may(int role, String me, Thing before, Thing after) {
        return may(role, null, me, before, after);
    }

    /** Wie weit eine Rolle bei einer Art von Einträgen geht, siehe Rights. */
    static int level(int role, Rights own, String kind) {
        if (role == PARENT) return Rights.EDIT;
        if (role == VIEWER) return Rights.SEE;
        if (role == OWN) return own == null ? Rights.SEE : own.level(kind);
        if (PARENTS.contains(kind)) return Rights.SEE;
        if (role == CARER || kind.equals(Thing.TASK) || kind.equals(Thing.WISH) || kind.equals(Thing.PIN) || kind.equals(Thing.POLL) || kind.equals(Thing.VOTE)) return Rights.EDIT;
        return TICKS.contains(kind) ? Rights.TICK : Rights.SEE;
    }

    /** own: die Rechte bei einer selbst angelegten Rolle. */
    static boolean may(int role, Rights own, String me, Thing before, Thing after) {
        if (role == PARENT) return true;
        if (role == VIEWER) return false;
        Thing x = after == null ? before : after;
        String kind = x.kind;
        if (kind.equals(Thing.CARE)) return Hand.may(before, after);
        int level = level(role, own, kind);
        if (level < Rights.TICK && !(level == Rights.SEE && kind.equals(Thing.PIN))) return false;
        if (level == Rights.SEE && before == null) return false;
        boolean mine = before == null || !me.isEmpty() && before.by.equals(me);
        switch (kind) {
            case Thing.PIN:
                // Melden darf jeder, sonst nur Eigenes ändern.
                return (mine && level == Rights.EDIT) || after != null && before.count == 0 && after.count == 1 && after.title.equals(before.title);
            case Thing.POLL:
                return mine;
            case Thing.VOTE:
                return me.isEmpty() || x.text.equals(me) || after == null;
            default:
        }
        if (level == Rights.EDIT) return true;
        return TICKS.contains(kind) && before != null && after != null && before.title.equals(after.title) && before.text.equals(after.text) && before.value == after.value && before.state == after.state;
    }

    /** Welche Erinnerungen ein Handy mit dieser Rolle zeigt. */
    static boolean rings(int role, String kind) {
        return rings(role, null, kind);
    }

    static boolean rings(int role, Rights own, String kind) {
        if (role == OWN) return level(role, own, kind) >= Rights.TICK || own != null && kind.equals(Thing.LAND) && own.level(kind) > Rights.HIDE;
        if (kind.equals(Thing.EVENING) || kind.equals(Thing.DUE)) return role == PARENT;
        return role != CHILD || kind.equals(Thing.HABIT) || kind.equals(Thing.TASK) || kind.equals(Thing.JOB) || kind.equals(Thing.LAND);
    }
}
