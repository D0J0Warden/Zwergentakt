package app.zwergentakt;

import java.util.*;

/** Übergabe an Betreuer und Benachrichtigungen, ohne Android. */
public class Hands {
    static int bad;

    static void is(String what, boolean ok) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Thing thing(String kind, String id, String by, long mod) {
        Thing t = new Thing();
        t.kind = kind;
        t.id = id;
        t.title = id;
        t.by = by;
        t.mod = mod;
        return t;
    }

    static Thing copy(Thing t, int state) {
        Thing x = thing(t.kind, t.id, t.by, t.mod);
        x.title = t.title;
        x.text = t.text;
        x.log = t.log;
        x.at = t.at;
        x.state = state;
        return x;
    }

    public static void main(String[] args) throws Exception {
        Thing t = Hand.make("Tanja", "Papa");
        Hand.set(t, Arrays.asList("Mia", "Ben"), Arrays.asList(Hand.CHORES, Hand.DIARY, "fremd"));
        is("Kinder", Hand.kids(t).equals("Mia, Ben"));
        is("Bereiche", Hand.areas(t).equals(new HashSet<>(Arrays.asList(Hand.DIARY, Hand.CHORES))));
        // Wer darf was umstellen?
        int[][] yes = {{1, 2}, {1, 0}, {2, 3}, {3, 2}, {0, 0}}, no = {{0, 1}, {0, 2}, {2, 0}, {3, 0}, {2, 1}};
        for (int[] s : yes) is("darf " + s[0] + s[1], Role.may(Role.CARER, "Tanja", copy(t, s[0]), copy(t, s[1])));
        for (int[] s : no) is("darf nicht " + s[0] + s[1], !Role.may(Role.CARER, "Tanja", copy(t, s[0]), copy(t, s[1])));
        Thing more = copy(t, 2);
        Hand.set(more, Arrays.asList("Mia"), Arrays.asList(Hand.AREAS));
        is("Bereiche nur Eltern", !Role.may(Role.CARER, "Tanja", copy(t, 1), more));
        is("Löschen nur Eltern", !Role.may(Role.CARER, "Tanja", t, null));
        is("Eltern dürfen alles", Role.may(Role.PARENT, "Papa", copy(t, 2), copy(t, 0)));
        // Was geht hinaus?
        Set<String> all = new HashSet<>(Arrays.asList(Hand.AREAS)), none = Collections.emptySet();
        is("Notfallkarte immer", Hand.gives(none, thing(Thing.INFO, "0", "", 0)));
        is("Notfallkarte kommt nicht zurück", !Hand.takes(all, Thing.INFO) && !Hand.takes(all, Thing.PICKUP));
        for (String k : new String[] {Thing.MONEY, Thing.WISH, Thing.MEMORY, Thing.PIN, Thing.POLL, Thing.SHOP, Thing.JOB, Thing.PERSON, Thing.KEY, Thing.EVENING, Thing.DUE, Thing.PAPER, Thing.PASS, Thing.MIDWIFE, Thing.QUESTION, Thing.CARE, Thing.HOBBY}) is("bleibt bei den Eltern: " + k, !Hand.gives(all, thing(k, "x", "", 0)));
        is("Hausaufgaben", Hand.gives(new HashSet<>(Arrays.asList(Hand.SCHOOL)), thing(Thing.TASK, "x", "", 0)) && !Hand.gives(new HashSet<>(Arrays.asList(Hand.DIARY)), thing(Thing.TASK, "x", "", 0)));
        Event e = new Event();
        e.type = Event.MEDICINE;
        e.at = 100;
        is("Medikamente nur mit Terminen", !Hand.gives(new HashSet<>(Hand.USUAL), e, 0) && Hand.gives(all, e, 0) && !Hand.gives(all, e, 200));
        Rights r = Hand.rights(new HashSet<>(Hand.USUAL));
        is("Datei einer Betreuung", !Hand.family(Arrays.asList(Hand.make("Oma", "Papa"), thing(Thing.PERSON, "x", "", 0), thing(Thing.RIGHTS, "x", "", 0), thing(Thing.KEY, "x", "", 0))));
        for (String k : new String[] {Thing.ECHO, Thing.SETUP, Thing.PIN, Thing.HOME}) is("Datei einer Familie mit Betreuung: " + k, Hand.family(Arrays.asList(Hand.make("Oma", "Papa"), thing(Thing.PERSON, "x", "", 0), thing(k, "x", "", 0))));
        is("Familie und Betreuung: die höhere Stufe gilt", new Rights().with(Arrays.asList(r)).levels[Rights.SLEEP] == Rights.EDIT && new Rights().with(Arrays.asList(r)).levels[Rights.BOARD] == Rights.SEE);
        is("Betreuung erlaubt nichts zusätzlich", new Rights().with(Arrays.asList(Hand.rights(new HashSet<>()))) == null);
        is("Rechte", r.levels[Rights.SLEEP] == Rights.EDIT && r.levels[Rights.HOMEWORK] == Rights.EDIT && r.levels[Rights.DATES] == Rights.HIDE && r.levels[Rights.MONEY] == Rights.HIDE && r.levels[Rights.BOARD] == Rights.HIDE);
        // Spiegel in der Familie
        List<Thing> family = new ArrayList<>();
        Hand.step(t, Hand.WITH);
        is("neu im Spiegel", Hand.mirror(t, family) && family.size() == 1 && family.get(0).state == Hand.WITH);
        is("nichts Neues", !Hand.mirror(t, family));
        Hand.step(family.get(0), Hand.HOME);
        Hand.mirror(t, family);
        is("Zurücknehmen vom anderen Elternteil", t.state == Hand.HOME && t.at == family.get(0).at);
        Hand.step(t, Hand.OFFERED);
        is("neuer Stand geht hinaus", Hand.mirror(t, family) && family.get(0).state == Hand.OFFERED);
        // Benachrichtigungen
        long now = 100 * SleepMath.DAY;
        List<Thing> l = new ArrayList<>(Arrays.asList(thing(Thing.PIN, "neu", "Mama", now), thing(Thing.PIN, "bekannt", "Mama", now), thing(Thing.PIN, "eigen", "Papa", now), thing(Thing.PIN, "alt", "Mama", now - 3 * SleepMath.DAY),
                thing(Thing.POLL, "Ausflug?", "Mama", now), thing(Thing.SHOP, "Milch", "Mama", now), thing(Thing.SHOP, "Brot", "Mama", now), thing(Thing.JOB, "Müll", "Mama", now)));
        Map<String, List<String>> n = Team.fresh(l, new HashSet<>(Arrays.asList("bekannt")), "Papa", null, now);
        is("Pinnwand", n.get(Thing.PIN).equals(Arrays.asList("Mama: neu")));
        is("Abstimmung", n.get(Thing.POLL).equals(Arrays.asList("Mama: Ausflug?")));
        is("Einkauf", n.get(Thing.SHOP).equals(Arrays.asList("Milch", "Brot")) && n.size() == 3);
        Rights hide = Rights.standard(Role.CARER);
        hide.levels[Rights.SHOP] = Rights.HIDE;
        is("Ausgeblendetes meldet sich nicht", !Team.fresh(l, Collections.emptySet(), "Papa", hide, now).containsKey(Thing.SHOP));
        System.out.println("Fehler: " + bad);
    }
}
