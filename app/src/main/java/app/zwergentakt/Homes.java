package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Die Familien auf diesem Handy. Pinnwand, Abstimmungen, Aufgaben, Einkauf, Personen und Rollen gehören einer Familie,
 * alles andere einem Kind. Ein Kind kann in mehreren Familien sein, etwa bei Mama und bei Papa.
 * Eine Familie hat eine eigene Ablage wie ein Kind, ihre Nummer liegt über BASE.
 */
final class Homes {
    static final int BASE = 1_000_000;
    static final int LENGTH = 24;
    /** Diese Arten gehören der Familie. Bis Version 4.1 lagen sie beim ersten Kind. */
    static final Set<String> KINDS = new HashSet<>(Arrays.asList(Thing.PIN, Thing.POLL, Thing.VOTE, Thing.JOB, Thing.SHOP, Thing.BIN, Thing.ROLE, Thing.RIGHTS, Thing.PERSON, Thing.HOME, Thing.KEY, Thing.CARE, Thing.ECHO, Thing.SETUP, Thing.TRIP, Thing.GEAR, Thing.DATE, Thing.BIRTH, Thing.BUDGET, Thing.COST, Thing.FIXED, Thing.DINNER, Thing.RECIPE, Thing.TRAIT,
            Thing.ORG, Thing.GROUP, Thing.PUPIL, Thing.SHEET, Thing.REPLY, Thing.LINK, Thing.LETTER));
    private static final int[] COLORS = {0xFF5CCFB8, 0xFF7DB8FF, 0xFFFFD166, 0xFFC9B3FF, 0xFFFF9EC4};

    private Homes() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("homes", Context.MODE_PRIVATE);
    }

    static boolean is(int id) {
        return id >= BASE;
    }

    /** Alle Familien, immer mindestens eine. Betreuungen zählen nicht dazu. */
    static int[] ids(Context c) {
        List<Integer> l = every(c);
        l.removeIf(f -> care(c, f) || org(c, f));
        // Auf dem Handy einer Betreuung oder Organisation gibt es vielleicht noch keine eigene.
        if (l.isEmpty()) l.add(add(c, ""));
        return l.stream().mapToInt(x -> x).toArray();
    }

    /** Familien, Betreuungen und die Organisation. */
    static List<Integer> every(Context c) {
        if (prefs(c).getString("ids", "").isEmpty()) migrate(c);
        return list(c);
    }

    /** Eine Betreuung hat Personen und eine gemeinsame Datei wie eine Familie, aber keine Pinnwand und keine Listen, siehe Hand. */
    static boolean care(Context c, int id) {
        return prefs(c).getBoolean("care_" + id, false);
    }

    static List<Integer> cares(Context c) {
        List<Integer> l = every(c);
        l.removeIf(f -> !care(c, f));
        return l;
    }

    static int addCare(Context c, String name) {
        ids(c);
        int id = BASE + prefs(c).getInt("next", 0);
        prefs(c).edit().putBoolean("care_" + id, true).apply();
        add(c, "");
        if (!name.isEmpty()) prefs(c).edit().putString("name_" + id, clean(name)).apply();
        return id;
    }

    /** Bis zum ersten Stand von 6.0 hielt die App eine Einladung in die Familie für eine Betreuung, sobald die Familie jemanden betreuen ließ. Das wird hier zur Familie. */
    static boolean repair(Context c, int id) {
        if (!care(c, id) || Sync.lent(c, id) || !Hand.family(new Store(c, id).things)) return false;
        prefs(c).edit().remove("care_" + id).putBoolean("repaired_" + id, true).apply();
        StartPage.carer(c, false);
        select(c, id);
        return true;
    }

    /** Sobald die Kinder der richtiggestellten Familie da sind: Der leere Platz des neuen Handys wird nicht mehr gebraucht. */
    static void repaired(Context c, int id, int kid) {
        if (!prefs(c).getBoolean("repaired_" + id, false)) return;
        prefs(c).edit().remove("repaired_" + id).apply();
        int blank = Children.blank(c);
        if (blank < 0) return;
        Children.remove(c, blank);
        Children.select(c, kid);
        tidy(c);
    }

    /** Beta: Eine Organisation teilt sich ihre Datei nur mit eigenen Geräten. Familien kommen nie hinein, siehe Place. */
    static boolean org(Context c, int id) {
        return prefs(c).getBoolean("org_" + id, false);
    }

    /** Die Organisation auf diesem Gerät, -1 = keine. */
    static int org(Context c) {
        for (int f : every(c)) if (org(c, f)) return f;
        return -1;
    }

    static int addOrg(Context c, String name) {
        ids(c);
        int id = BASE + prefs(c).getInt("next", 0);
        prefs(c).edit().putBoolean("org_" + id, true).apply();
        add(c, name);
        return id;
    }

    static boolean several(Context c) {
        return ids(c).length > 1;
    }

    private static void ids(Context c, List<Integer> ids) {
        List<String> l = new ArrayList<>();
        for (int id : ids) l.add(id + "");
        prefs(c).edit().putString("ids", String.join(",", l)).apply();
    }

    private static List<Integer> list(Context c) {
        List<Integer> l = new ArrayList<>();
        for (String s : prefs(c).getString("ids", "").split(",")) if (!s.isEmpty()) l.add(Integer.parseInt(s));
        return l;
    }

    /** Eine neue Familie ohne Kinder, vorerst nur auf diesem Handy. */
    static int add(Context c, String name) {
        int id = BASE + prefs(c).getInt("next", 0);
        List<Integer> l = list(c);
        Set<Integer> used = new HashSet<>();
        for (int f : l) used.add(prefs(c).getInt("tint_" + f, 0));
        int tint = 0;
        while (tint < COLORS.length - 1 && used.contains(tint)) tint++;
        l.add(id);
        prefs(c).edit().putInt("next", id - BASE + 1).putInt("tint_" + id, tint).apply();
        ids(c, l);
        if (!name.trim().isEmpty()) name(c, id, name);
        return id;
    }

    /** Entfernt eine Familie von diesem Handy. Die Kinder und die letzte Familie bleiben. */
    static void remove(Context c, int id) {
        List<Integer> l = list(c);
        if (!care(c, id) && !org(c, id) && ids(c).length < 2) return;
        Sync.leave(c, id);
        l.remove((Integer) id);
        ids(c, l);
        prefs(c).edit().remove("kids_" + id).remove("name_" + id).remove("tint_" + id).remove("care_" + id).remove("org_" + id).apply();
        c.getSharedPreferences(Children.file("zwergentakt", id), Context.MODE_PRIVATE).edit().clear().apply();
        settle(c);
        Store.revision++;
    }

    // ---------------------------------------------------------------- Kinder

    private static JSONObject slots(Context c, int id) {
        try {
            return new JSONObject(prefs(c).getString("kids_" + id, "{}"));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Die Kinder dieser Familie in der Reihenfolge der Kinderleiste. */
    static List<Integer> kids(Context c, int id) {
        every(c);
        JSONObject o = slots(c, id);
        List<Integer> l = new ArrayList<>();
        for (int k : Children.ids(c)) if (o.has(k + "")) l.add(k);
        return l;
    }

    /** Alle Familien eines Kindes. */
    static List<Integer> of(Context c, int child) {
        List<Integer> l = new ArrayList<>();
        for (int f : ids(c)) if (slots(c, f).has(child + "")) l.add(f);
        return l;
    }

    /** Auch die Betreuungen, in denen ein Kind ist. */
    static List<Integer> all(Context c, int child) {
        List<Integer> l = every(c);
        l.removeIf(f -> !slots(c, f).has(child + ""));
        return l;
    }

    /** Ein Kind, das nur zur Betreuung auf diesem Handy ist. */
    static boolean guest(Context c, int child) {
        return of(c, child).isEmpty() && !all(c, child).isEmpty();
    }

    /** Platz des Kindes in der gemeinsamen Datei, siehe Circle. */
    static String slot(Context c, int id, int child) {
        return slots(c, id).optString(child + "", "");
    }

    static void join(Context c, int id, int child, String slot) {
        try {
            prefs(c).edit().putString("kids_" + id, slots(c, id).put(child + "", slot).toString()).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static void part(Context c, int id, int child) {
        JSONObject o = slots(c, id);
        o.remove(child + "");
        prefs(c).edit().putString("kids_" + id, o.toString()).apply();
    }

    /** Kein Kind bleibt ohne Familie. Es kommt in die erste, die niemand sonst sieht. */
    static void settle(Context c) {
        List<Integer> alone = new ArrayList<>();
        for (int k : Children.ids(c)) if (all(c, k).isEmpty()) alone.add(k);
        if (alone.isEmpty()) return;
        int home = -1;
        for (int f : ids(c)) if (home < 0 && !Sync.active(c, f)) home = f;
        if (home < 0) home = add(c, "");
        for (int k : alone) join(c, home, k, Circle.newSlot());
    }

    // ---------------------------------------------------------------- Auswahl, Name und Farbe

    /** Die Familie, die Pinnwand und Co. gerade zeigen. */
    static int current(Context c) {
        int now = prefs(c).getInt("current", -1);
        for (int f : ids(c)) if (f == now) return f;
        List<Integer> l = of(c, Children.active(c));
        return l.isEmpty() ? ids(c)[0] : l.get(0);
    }

    static void select(Context c, int id) {
        prefs(c).edit().putInt("current", id).apply();
    }

    /** Die Familie folgt dem gewählten Kind. Ist es in mehreren, bleibt die Auswahl. */
    static void follow(Context c) {
        List<Integer> l = of(c, Children.active(c));
        if (!l.isEmpty() && !l.contains(current(c))) select(c, l.get(0));
    }

    /** Der eingetragene Name, leer = keiner. */
    static String called(Context c, int id) {
        return prefs(c).getString("name_" + id, "");
    }

    static String name(Context c, int id) {
        String name = called(c, id);
        if (!name.isEmpty()) return name;
        if (!several(c)) return T.t("Unsere Familie");
        List<String> l = new ArrayList<>();
        for (int k : kids(c, id)) l.add(Children.name(c, k));
        return l.isEmpty() ? T.t("Familie {0}", id - BASE + 1) : T.t("Familie von {0}", String.join(", ", l));
    }

    static String clean(String name) {
        String s = name.replaceAll("\\s+", " ").trim();
        return s.codePointCount(0, s.length()) > LENGTH ? s.substring(0, s.offsetByCodePoints(0, LENGTH)).trim() : s;
    }

    /** Der Name steht als Eintrag in der Familie und kommt so auch auf die anderen Handys. */
    static void name(Context c, int id, String name) {
        Store s = new Store(c, id);
        Thing t = named(s);
        if (t == null) {
            t = new Thing();
            t.kind = Thing.HOME;
            t.id = Thing.HOME;
            s.things.add(t);
        }
        t.title = clean(name);
        s.save();
    }

    private static Thing named(Store s) {
        for (Thing t : s.things) if (t.kind.equals(Thing.HOME)) return t;
        return null;
    }

    /** Nach jedem Speichern einer Familie: Der Name wird oft gebraucht, die ganze Ablage dafür nicht jedes Mal gelesen. */
    static void saved(Context c, Store s) {
        Thing t = named(s);
        if (t == null) return;
        String name = clean(t.title);
        if (!name.equals(called(c, s.id))) prefs(c).edit().putString("name_" + s.id, name).apply();
    }

    static int color(Context c, int id) {
        return COLORS[prefs(c).getInt("tint_" + id, 0) % COLORS.length];
    }

    /** Für die Kinderleiste: in welchen Familien ein Kind ist. Leer bei nur einer Familie. */
    static String label(Context c, int child) {
        if (guest(c, child)) return T.t("In Betreuung");
        if (!several(c)) return "";
        List<String> l = new ArrayList<>();
        for (int f : of(c, child)) if (!called(c, f).isEmpty()) l.add(called(c, f));
        return String.join(", ", l);
    }

    /** 0 bei nur einer Familie. */
    static int tint(Context c, int child) {
        if (guest(c, child)) return color(c, all(c, child).get(0));
        List<Integer> l = of(c, child);
        return !several(c) || l.isEmpty() ? 0 : color(c, l.get(0));
    }

    // ---------------------------------------------------------------- Die Person an diesem Handy

    /** Der eigene Platz in einer Familie. Nur ohne gemeinsame Datei legt ihn das Handy selbst an, sonst übernimmt das der Abgleich. */
    static Thing self(Context c, Store home) {
        String phone = Sync.self(c);
        Thing mine = Person.mine(home.things, phone);
        if (mine != null || Sync.active(c, home.id) || Sync.paired(c, home.id)) return mine;
        // Nach dem Einlesen einer Sicherung steht die Person schon da, nur ohne Handy.
        for (Thing t : home.things) if (mine == null && !org(c, home.id) && t.kind.equals(Thing.PERSON) && t.count == Person.ALONE && t.state == Role.PARENT && !home.me.isEmpty() && t.title.equalsIgnoreCase(home.me)) mine = t;
        // Im Team gilt ein eigener Name, der aus der Familie geht dort niemanden etwas an.
        if (mine == null && org(c, home.id)) {
            List<Thing> leads = Person.all(home.things);
            leads.removeIf(t -> t.count != Person.ALONE || t.state != Role.PARENT);
            if (leads.size() == 1) mine = leads.get(0);
        }
        if (mine == null) home.things.add(mine = Person.make(org(c, home.id) ? "" : home.me, Role.PARENT, ""));
        mine.log = "\n" + phone;
        mine.count = Person.JOINED;
        home.write();
        return mine;
    }

    /** Der Name an diesem Handy hat sich geändert. In Familien mit eigenem Namen dort bleibt dieser. */
    static void renamed(Context c, String before, String now) {
        if (now.isEmpty() || now.equals(before)) return;
        for (int f : every(c)) {
            // Im Team einer Organisation gilt ein eigener Name.
            if (org(c, f)) continue;
            Store s = new Store(c, f);
            Thing mine = Person.mine(s.things, Sync.self(c));
            if (mine == null || !mine.title.isEmpty() && !mine.title.equals(before)) continue;
            mine.title = now;
            s.write();
        }
    }

    // ---------------------------------------------------------------- Umstellung von früher

    /** Bis Version 4.1 gab es gemeinsame Dateien und Profilnamen je Kind. Daraus werden Familien. */
    private static void migrate(Context c) {
        SharedPreferences old = c.getSharedPreferences("children", Context.MODE_PRIVATE);
        java.util.Map<String, Integer> shared = new java.util.LinkedHashMap<>(), named = new java.util.LinkedHashMap<>();
        java.util.Map<Integer, String> names = new java.util.LinkedHashMap<>();
        for (int k : Children.ids(c)) {
            SharedPreferences p = c.getSharedPreferences(Children.file("family", k), Context.MODE_PRIVATE);
            String file = p.getString("file", ""), label = old.getString("group_" + k, "");
            Integer id = file.isEmpty() ? named.get(label) : shared.get(file);
            if (id == null) {
                id = add(c, "");
                if (file.isEmpty()) named.put(label, id);
                else {
                    shared.put(file, id);
                    copy(p, c.getSharedPreferences(Children.file("family", id), Context.MODE_PRIVATE));
                }
                if (!label.isEmpty()) names.put(id, label);
            }
            join(c, id, k, file.isEmpty() ? Circle.newSlot() : p.getString("slot", Circle.FIRST));
            p.edit().clear().apply();
            old.edit().remove("group_" + k).remove("tint_" + k).apply();
        }
        // Der Profilname galt nur auf diesem Handy. Geteilt wird er erst, wenn ihn jemand neu eingibt.
        for (java.util.Map.Entry<Integer, String> e : names.entrySet()) {
            if (Sync.active(c, e.getKey())) prefs(c).edit().putString("name_" + e.getKey(), clean(e.getValue())).apply();
            else name(c, e.getKey(), e.getValue());
        }
        for (int f : list(c)) for (int k : kids(c, f)) collect(c, new Store(c, k), f);
    }

    private static void copy(SharedPreferences from, SharedPreferences to) {
        SharedPreferences.Editor e = to.edit();
        for (java.util.Map.Entry<String, ?> x : from.getAll().entrySet()) {
            Object v = x.getValue();
            if (x.getKey().equals("slot")) continue;
            if (v instanceof String) e.putString(x.getKey(), (String) v);
            else if (v instanceof Integer) e.putInt(x.getKey(), (Integer) v);
            else if (v instanceof Long) e.putLong(x.getKey(), (Long) v);
            else if (v instanceof Boolean) e.putBoolean(x.getKey(), (Boolean) v);
        }
        e.apply();
    }

    /** Holt Pinnwand und Co. aus der Ablage eines Kindes in die Familie, etwa nach dem Einlesen einer älteren Sicherung. */
    static boolean collect(Context c, Store kid, int home) {
        Store s = new Store(c, home);
        if (!collect(kid, s)) return false;
        s.write();
        kid.write();
        return true;
    }

    static boolean collect(Store kid, Store home) {
        List<Thing> move = new ArrayList<>();
        for (Thing t : kid.things) if (KINDS.contains(t.kind)) move.add(t);
        if (move.isEmpty()) return false;
        kid.things.removeAll(move);
        Set<String> have = new LinkedHashSet<>(home.removed());
        for (Thing t : home.things) have.add(t.id);
        for (Thing t : move) if (have.add(t.id)) home.things.add(t);
        return true;
    }

    // ---------------------------------------------------------------- Sicherung

    /** Je Familie Name, Kinder und Einträge. index nennt die Stelle eines Kindes in der Sicherung. Codes und Handys bleiben draußen. */
    static JSONArray backup(Context c) throws JSONException {
        JSONArray a = new JSONArray();
        List<Integer> all = Children.saved(c);
        List<Integer> homes = new ArrayList<>();
        // In Familien ohne die Rolle Eltern sichert dieses Handy nichts.
        for (int f : ids(c)) if (Sync.role(c, f) == Role.PARENT) homes.add(f);
        // Das Team hat die Daten der Organisation nur auf dem Gerät, sichern dürfen sie Admins.
        if (org(c) >= 0 && Sync.role(c, org(c)) == Role.PARENT) homes.add(org(c));
        for (int f : homes) {
            JSONArray kids = new JSONArray();
            for (int i = 0; i < all.size(); i++) if (slots(c, f).has(all.get(i) + "")) kids.put(i);
            List<Thing> l = new ArrayList<>();
            Store s = new Store(c, f);
            // Eine Sicherung darf nicht verraten, was die Rolle verbirgt: Wieder eingelesen gälte sie nicht mehr.
            for (Thing t : s.things) if (!s.hides(t.kind) && !t.kind.equals(Thing.KEY) && !t.kind.equals(Thing.CARE) && !t.own()) l.add(t.kind.equals(Thing.PERSON) ? Person.bare(t) : t);
            JSONObject o = new JSONObject().put("kids", kids).put("things", Thing.json(l));
            a.put(org(c, f) ? o.put("org", true) : o);
        }
        return a;
    }

    /** kids: Nummern der eingelesenen Kinder, -1 = nicht eingelesen. */
    static void restore(Context c, JSONArray homes, int[] kids) throws JSONException {
        for (int i = 0; homes != null && i < homes.length(); i++) {
            JSONObject o = homes.getJSONObject(i);
            List<Thing> things = Thing.read(o.optJSONArray("things"));
            JSONArray in = o.optJSONArray("kids");
            List<Integer> mine = new ArrayList<>();
            for (int k = 0; in != null && k < in.length(); k++) if (in.getInt(k) >= 0 && in.getInt(k) < kids.length && kids[in.getInt(k)] >= 0) mine.add(kids[in.getInt(k)]);
            if (mine.isEmpty() && in != null && in.length() > 0) continue;
            boolean org = o.optBoolean("org");
            int home = org ? org(c) : same(c, things, mine);
            // Geteilte Familien gleichen sich über ihre Datei ab, dort ist der Stand neuer.
            if (home >= 0 && (Sync.active(c, home) || Sync.paired(c, home))) continue;
            if (home < 0) home = org ? addOrg(c, "") : add(c, "");
            for (int k : mine) {
                if (!slots(c, home).has(k + "")) join(c, home, k, Circle.newSlot());
            }
            Store s = new Store(c, home);
            s.things.clear();
            s.things.addAll(things);
            if (org) Place.repair(s.things);
            s.write();
        }
        settle(c);
        tidy(c);
    }

    /** Die Familie auf diesem Handy, zu der ein Eintrag der Sicherung gehört, sonst -1. */
    private static int same(Context c, List<Thing> things, List<Integer> kids) {
        String name = "";
        for (Thing t : things) if (t.kind.equals(Thing.HOME)) name = clean(t.title);
        for (int f : ids(c)) if (!name.isEmpty() && called(c, f).equals(name)) return f;
        for (int f : ids(c)) if (!kids.isEmpty() && new HashSet<>(kids(c, f)).equals(new HashSet<>(kids)) && (name.isEmpty() || called(c, f).isEmpty())) return f;
        return -1;
    }

    /** Wirft einen Fehler, wenn sich die Familien einer Sicherung nicht einlesen ließen. */
    static void check(JSONArray homes) throws JSONException {
        for (int i = 0; homes != null && i < homes.length(); i++) Thing.read(homes.getJSONObject(i).optJSONArray("things"));
    }

    /** Entfernt leere Familien ohne Namen, die beim Einlesen oder Annehmen einer Einladung übrig bleiben. */
    static void tidy(Context c) {
        for (int f : ids(c)) {
            boolean used = Sync.active(c, f) || !called(c, f).isEmpty();
            for (Thing t : new Store(c, f).things) used |= !t.kind.equals(Thing.PERSON) && !t.own();
            // Alle Kinder stehen auch in einer anderen Familie.
            for (int k : kids(c, f)) used |= of(c, k).size() < 2;
            if (!used) remove(c, f);
        }
    }
}
