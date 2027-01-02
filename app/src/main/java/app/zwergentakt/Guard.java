package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Familiendatei ohne Generalschlüssel, ab Version 6.0.32. Jede Person hat auf ihrem Handy ein eigenes Schlüsselpaar, in der Datei steht nur der öffentliche Teil.
 *
 * Schreiben: Den Grundstand unterschreibt ein Elternteil. Alle anderen lassen ihn, wie er ist, und legen ihre Änderungen unterschrieben daneben (over).
 * Jedes Handy prüft beim Lesen die Unterschrift und ob die Rolle das darf, siehe Store.admit. Eltern übernehmen die Änderungen beim nächsten Abgleich in den Grundstand.
 * Lesen: Was nicht alle sehen dürfen, liegt je Kategorie in einem eigenen verschlüsselten Fach (dark). Die Schlüssel der Fächer bekommt jede Person verschlossen mit ihrem eigenen (ring).
 * Verliert jemand ein Recht oder den Platz, bekommt das Fach einen neuen Schlüssel. Was vorher schon auf dem Handy war, lässt sich nicht zurückholen.
 *
 * Wem zu trauen ist, steht auf jedem Handy in der eigenen Familie. Neue Eltern weist ein Zeugnis (certs) aus, unterschrieben von einem bekannten Elternteil.
 */
final class Guard {
    /** Diese Versionsnummer liest es als erste. */
    static final int FIRST = 61;
    /** So lange gilt eine Einladung. */
    static final long INVITE = 7 * SleepMath.DAY;
    static final String HOME = "home", PARENTS = "eltern", KEY = "guard";
    private static final String PLUS = "+";
    private static final String[] LISTS = {"sleeps", "events", "appointments", "stock", "things", "checkups"};
    /** Termine können zu mehreren Kategorien gehören und sind zu sehen, wenn eine davon zu sehen ist. */
    private static final int[] DATES = {Rights.DATES, Rights.CHECKUPS, Rights.VACCINES};
    private static final Set<String> SHELVES = new TreeSet<>();

    static {
        for (Rights.Area a : Rights.AREAS) SHELVES.add(a.key);
        for (int i = 1; i < 8; i++) {
            Set<Integer> s = new TreeSet<>();
            for (int k = 0; k < 3; k++) if ((i >> k & 1) == 1) s.add(DATES[k]);
            SHELVES.add(shelf(s));
        }
        SHELVES.add(PARENTS);
    }

    private final JSONObject file, g;

    private Guard(JSONObject file, JSONObject g) {
        this.file = file;
        this.g = g;
    }

    /** null = eine Datei ohne diesen Schutz. */
    static Guard read(String plain) throws JSONException {
        if (plain.trim().isEmpty()) return null;
        JSONObject o = new JSONObject(plain), g = o.optJSONObject(KEY);
        if (g == null) return null;
        if (g.getInt("v") > 1) throw new JSONException("Neuere Version");
        return new Guard(o, g);
    }

    // ---------------------------------------------------------------- Fächer

    static String shelf(int area) {
        return Rights.AREAS.get(area).key;
    }

    static String shelf(Set<Integer> areas) {
        List<String> l = new ArrayList<>();
        for (int a : new TreeSet<>(areas)) l.add(shelf(a));
        return String.join(PLUS, l);
    }

    static String shelf(Thing t) {
        // Hier stehen die Schlüssel der Eltern für die Betreuung.
        if (t.kind.equals(Thing.CARE)) return PARENTS;
        return t.own() || t.kind.equals(Thing.RETURN) || Rights.system(t.kind) ? "" : shelf(Rights.area(t));
    }

    private static String shelf(String checkup) {
        return shelf(Visit.checkup(checkup) >= 0 ? Rights.CHECKUPS : Rights.VACCINES);
    }

    static boolean sees(String shelf, int role, Rights rights) {
        if (role == Role.PARENT || shelf == null || shelf.isEmpty()) return true;
        if (shelf.equals(PARENTS)) return false;
        Rights r = Role.allowed(role, rights);
        for (int i = 0; i < r.levels.length; i++) if (r.levels[i] > Rights.HIDE && (PLUS + shelf + PLUS).contains(PLUS + shelf(i) + PLUS)) return true;
        return false;
    }

    private static boolean sees(String shelf, List<Thing> things, Thing person) {
        return sees(shelf, Role.effective(things, person), rights(things, person));
    }

    static Rights rights(List<Thing> things, Thing person) {
        Thing own = Role.rights(things, person);
        return own == null ? null : Rights.read(own.log);
    }

    /** Alle mit Schlüssel: dabei oder eingeladen. */
    private static List<Thing> members(List<Thing> things, long now) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && Pact.valid(Person.pub(t)) && (t.count == Person.JOINED || t.count == Person.INVITED && now < Person.until(t))) l.add(t);
        l.sort((a, b) -> a.id.compareTo(b.id));
        return l;
    }

    // ---------------------------------------------------------------- Unterschriften

    private static byte[] hash(String use, JSONObject o) {
        return Pact.join(use.getBytes(StandardCharsets.UTF_8), Canon.hash(o));
    }

    private static String sign(byte[][] mine, String use, JSONObject o) throws GeneralSecurityException {
        return Vault.text(Curve.sign(mine[0], hash(use, o)));
    }

    private static boolean signed(byte[] pub, String use, JSONObject o, String sign) {
        try {
            return Pact.valid(pub) && Curve.signed(pub, hash(use, o), Place.bytes(sign));
        } catch (Exception e) {
            return false;
        }
    }

    private static JSONObject part(JSONObject from, String... keys) throws JSONException {
        JSONObject o = new JSONObject();
        for (String k : keys) if (from.has(k)) o.put(k, from.get(k));
        return o;
    }

    /** Worunter die Unterschrift des Grundstands steht. */
    private static JSONObject base(JSONObject file, JSONObject g) throws JSONException {
        return part(g, "v", "by", "who", "ring", "dark", "certs").put(HOME, file.opt(HOME)).put("kids", file.opt("kids"));
    }

    private static JSONObject cert(String person, byte[] pub, long at, String by) throws JSONException {
        return new JSONObject().put("p", person).put("k", Vault.text(pub)).put("at", at).put("by", by);
    }

    /** Der Schlüssel eines Elternteils, dem dieses Handy trauen darf, sonst null. root: gilt nur beim Annehmen einer Einladung, solange hier noch niemand bekannt ist. */
    private byte[] parent(Store family, String id, byte[] root, int depth) throws JSONException {
        Thing t = Place.find(family.things, id);
        if (t != null && t.kind.equals(Thing.PERSON) && t.count == Person.JOINED && t.state == Role.PARENT && Pact.valid(Person.pub(t))) return Person.pub(t);
        if (root != null && t == null) for (Thing x : people()) if (x.id.equals(id) && Pact.valid(Person.pub(x)) && Arrays.equals(Arrays.copyOf(Pact.hash(Person.pub(x)), 16), root)) return Person.pub(x);
        JSONObject c = g.optJSONObject("certs") == null ? null : g.getJSONObject("certs").optJSONObject(id);
        // Ein altes Zeugnis hilft niemandem, der seitdem keine Eltern-Rolle mehr hat oder entfernt ist.
        if (c == null || depth > 8 || family.gone(id) || t != null && t.mod >= c.getLong("at")) return null;
        byte[] by = parent(family, c.getString("by"), root, depth + 1), pub = Place.bytes(c.getString("k"));
        return by != null && signed(by, "Zeugnis", cert(id, pub, c.getLong("at"), c.getString("by")), c.getString("s")) ? pub : null;
    }

    /** Ob der Grundstand von Eltern dieser Familie kommt und seitdem niemand etwas daran geändert hat. */
    boolean trusted(Store family, byte[] root) {
        try {
            byte[] pub = parent(family, g.getString("by"), root, 0);
            return pub != null && signed(pub, "Familie", base(file, g), g.getString("sig"));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Die Familie stellt gerade erst um, und dieses Handy kennt den Schlüssel dessen, der es getan hat, noch nicht: Wer neu dazukommt oder als Letzter die neue App hat,
     * zeigt ihn erst in derselben Datei. Dann genügt, dass die Person hier schon als Elternteil steht oder eingeladen ist. Bis dahin durfte ohnehin jeder mit dem Code alles ändern.
     */
    boolean first(Store family) {
        try {
            String id = g.getString("by");
            Thing t = Place.find(family.things, id);
            if (t == null || !t.kind.equals(Thing.PERSON) || t.state != Role.PARENT || family.gone(id) || t.count == Person.JOINED && Pact.valid(Person.pub(t))) return false;
            for (Thing x : people()) if (x.id.equals(id) && x.count == Person.JOINED && x.state == Role.PARENT && Pact.valid(Person.pub(x))) return signed(Person.pub(x), "Familie", base(file, g), g.getString("sig"));
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /** Nach first: Schlüssel, die hier noch fehlen, übernehmen. Sonst ginge einer verloren, wenn die Person hier inzwischen geändert wurde, und sie käme nicht mehr hinein. */
    void adopt(Store family) throws JSONException {
        for (Thing x : people()) {
            Thing t = Place.find(family.things, x.id);
            if (x.count != Person.JOINED || !Pact.valid(Person.pub(x)) || t == null || !t.kind.equals(Thing.PERSON) || Pact.valid(Person.pub(t)) && t.count == Person.JOINED) continue;
            t.log = x.log;
            t.count = x.count;
        }
    }

    /** Die Personen im Grundstand, noch ungeprüft. */
    List<Thing> people() throws JSONException {
        List<Thing> l = new ArrayList<>();
        JSONObject home = file.optJSONObject(HOME);
        JSONArray all = home == null ? null : home.optJSONArray("things"), some = new JSONArray();
        for (int i = 0; all != null && i < all.length(); i++) if (all.getJSONObject(i).optString("kind").equals(Thing.PERSON)) some.put(all.get(i));
        l.addAll(Thing.read(some));
        return l;
    }

    // ---------------------------------------------------------------- Einladung

    /** Eine Einladung, die der Code geöffnet hat. */
    static final class Ticket {
        final String person;
        final byte[] priv, root;

        Ticket(String person, byte[] box) {
            this.person = person;
            priv = Arrays.copyOf(box, 32);
            root = Arrays.copyOfRange(box, 32, 48);
        }

        /** Beweist, dass dieses Handy den Code hatte, ohne ihn zu verraten. */
        JSONObject join(String phone, byte[] pub, String name) throws JSONException, GeneralSecurityException {
            JSONObject o = new JSONObject().put("person", person).put("phone", phone).put("pub", Vault.text(pub));
            return o.put("proof", sign(new byte[][] {priv}, "Beitritt", o)).put("name", name);
        }
    }

    /** null = der Code gehört zu keiner offenen Einladung. */
    Ticket ticket(String code, long now) throws JSONException {
        for (Thing t : people()) {
            if (t.count != Person.INVITED || now >= Person.until(t)) continue;
            byte[] box = Vault.unbox(code, Person.box(t));
            if (box != null && box.length == 48) return new Ticket(t.id, box);
        }
        return null;
    }

    /** Macht aus Codes, die bisher in der Datei standen, Einladungen mit eigenem Schlüsselpaar und aus Personen mit Code solche mit Schlüssel. codes: je Person der Code, nur für Eltern. */
    static void settle(List<Thing> things, byte[][] mine, Map<String, String> codes, long now) throws GeneralSecurityException {
        Set<String> open = new TreeSet<>();
        for (Thing t : things) {
            if (!t.kind.equals(Thing.PERSON)) continue;
            if (t.count == Person.INVITED && !Person.code(t).isEmpty()) {
                byte[][] k = Curve.pair();
                codes.put(t.id, Person.code(t));
                Person.ticket(t, k[1], Vault.box(Person.code(t), Pact.join(k[0], Arrays.copyOf(Pact.hash(mine[1]), 16))), now + INVITE);
            } else if (t.count == Person.JOINED && !Person.code(t).isEmpty()) Person.pair(t, Person.phone(t), Person.pub(t));
            if (t.count == Person.INVITED) open.add(t.id);
        }
        codes.keySet().retainAll(open);
        things.removeIf(t -> t.kind.equals(Thing.KEY));
    }

    /** Je Person ein Schloss. */
    static List<Vault.Lock> locks(List<Thing> things, long now) {
        List<Vault.Lock> l = new ArrayList<>();
        try {
            for (Thing t : members(things, now)) l.add(t.count == Person.JOINED ? Vault.own(Person.pub(t)) : Vault.invite(Person.pub(t), Person.box(t)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
        return l;
    }

    // ---------------------------------------------------------------- Lesen

    /** Die Schlüssel der Fächer, die dieses Handy öffnen darf. */
    Map<String, String> keys(String person, byte[] priv, byte[] pub) {
        Map<String, String> m = new TreeMap<>();
        try {
            JSONObject mine = g.getJSONObject("ring").optJSONObject(person);
            if (mine == null) return m;
            JSONObject o = Pact.take(new byte[][] {priv, pub}, Place.bytes(mine.getString("box"))).data;
            for (Iterator<String> i = o.keys(); i.hasNext(); ) {
                String k = i.next();
                m.put(k, o.getString(k));
            }
        } catch (JSONException | Pact.Wrong e) {
            // Gerade erst dabei: Die Schlüssel kommen mit dem nächsten Abgleich der Eltern.
        }
        return m;
    }

    private static byte[] key(String key, String slot, String shelf) throws GeneralSecurityException {
        return Pact.derive(Place.bytes(key), (slot + "/" + shelf).getBytes(StandardCharsets.UTF_8), "Fach");
    }

    /** null = nicht lesbar. */
    private static String open(Map<String, String> keys, String slot, String shelf, String safe) {
        try {
            byte[] b = Place.bytes(safe);
            return !keys.containsKey(shelf) || b.length < 28 ? null : Vault.unzip(Vault.decrypt(key(keys.get(shelf), slot, shelf), Arrays.copyOf(b, 12), Arrays.copyOfRange(b, 12, b.length)));
        } catch (GeneralSecurityException | java.io.IOException e) {
            return null;
        }
    }

    private static String close(Map<String, String> keys, String slot, String shelf, String text) throws GeneralSecurityException {
        try {
            byte[] iv = Vault.random(12);
            return Vault.text(Pact.join(iv, Vault.encrypt(key(keys.get(shelf), slot, shelf), iv, Vault.zip(text))));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JSONObject section(JSONObject from, String slot) {
        return slot.equals(HOME) ? from.optJSONObject(HOME) : from.optJSONObject("kids") == null ? null : from.optJSONObject("kids").optJSONObject(slot);
    }

    /** Ein Teil der Datei samt allen Fächern, die sich hier öffnen lassen. Leer = gibt es nicht. */
    private static String view(JSONObject from, JSONObject dark, String slot, Map<String, String> keys) throws JSONException {
        JSONObject plain = section(from, slot), d = dark == null ? null : dark.optJSONObject(slot);
        if (plain == null) return "";
        if (d == null || d.length() == 0) return plain.toString();
        JSONObject o = new JSONObject(plain.toString());
        for (Iterator<String> i = d.keys(); i.hasNext(); ) {
            String shelf = i.next(), text = open(keys, slot, shelf, d.getString(shelf));
            if (text == null) continue;
            JSONObject x = new JSONObject(text);
            for (String l : LISTS) for (int k = 0; x.optJSONArray(l) != null && k < x.getJSONArray(l).length(); k++) {
                if (o.optJSONArray(l) == null) o.put(l, new JSONArray());
                o.getJSONArray(l).put(x.getJSONArray(l).get(k));
            }
        }
        return o.toString();
    }

    /** Was dieses Handy vom Grundstand lesen darf. */
    Circle circle(Map<String, String> keys) throws JSONException {
        Circle c = Circle.read(file.toString());
        if (!c.home.isEmpty()) c.home = view(file, g.optJSONObject("dark"), HOME, keys);
        for (String slot : new ArrayList<>(c.kids.keySet())) c.kids.put(slot, view(file, g.optJSONObject("dark"), slot, keys));
        return c;
    }

    // ---------------------------------------------------------------- Änderungen der anderen

    /** Wer gerade dazukommt, ist ab hier dabei. Gilt je Einladung einmal. true = jemand Neues. */
    boolean arrivals(Store family, long now) {
        boolean news = false;
        JSONObject over = g.optJSONObject("over");
        if (over == null) return false;
        for (Iterator<String> i = over.keys(); i.hasNext(); ) {
            String id = i.next();
            JSONObject o = over.optJSONObject(id), j = o == null ? null : o.optJSONObject("join");
            Thing t = Place.find(family.things, id);
            if (j == null || t == null || !t.kind.equals(Thing.PERSON) || !j.optString("person").equals(id)) continue;
            byte[] pub = Place.bytes(j.optString("pub"));
            String phone = j.optString("phone");
            if (!Pact.valid(pub) || !phone.matches("[0-9A-Za-z-]{1,40}")) continue;
            try {
                if (t.count != Person.INVITED || now > Person.until(t) + SleepMath.DAY || !signed(Person.pub(t), "Beitritt", part(j, "person", "phone", "pub"), j.optString("proof"))) continue;
            } catch (JSONException e) {
                continue;
            }
            seat(family.things, t, phone, pub, j.optString("name"));
            news = true;
        }
        return news;
    }

    /** Die Person ist jetzt an diesem Handy. Ein früherer Platz desselben Handys wird frei. */
    static void seat(List<Thing> things, Thing t, String phone, byte[] pub, String name) {
        for (Thing x : things) if (x != t && x.kind.equals(Thing.PERSON) && Person.phone(x).equals(phone)) Person.alone(x);
        Person.pair(t, phone, pub);
        if (t.title.isEmpty()) t.title = Pact.clean(name, 60).replace('\n', ' ');
    }

    /** Der Platz dieses Schlüssels, null = keiner. */
    static Thing mine(List<Thing> things, byte[] pub) {
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && t.count == Person.JOINED && Arrays.equals(Person.pub(t), pub)) return t;
        return null;
    }

    private static JSONObject signedPart(String id, JSONObject o) throws JSONException {
        return part(o, HOME, "kids", "dark", "join").put("p", id);
    }

    /** Ob der Beitrag wirklich von dieser Person kommt. */
    private static boolean genuine(Store family, String id, JSONObject o) throws JSONException {
        Thing t = Place.find(family.things, id);
        return o != null && t != null && t.kind.equals(Thing.PERSON) && t.count == Person.JOINED && signed(Person.pub(t), "Beitrag", signedPart(id, o), o.optString("sig"));
    }

    /** Beiträge, die schon geprüft und geöffnet sind. */
    static final class Over {
        final String person;
        private final JSONObject o;
        private final Map<String, String> keys;
        /** So viele Änderungen waren nicht erlaubt. */
        final int[] refused = new int[1];

        private Over(String person, JSONObject o, Map<String, String> keys) {
            this.person = person;
            this.o = o;
            this.keys = keys;
        }

        /** Was von diesem Beitrag an einem Stand gelten darf, leer = nichts. family nennt Rolle und Rechte. */
        String admitted(Store now, String slot, Store family, long time) throws JSONException {
            Thing t = Place.find(family.things, person);
            String text = view(o, o.optJSONObject("dark"), slot, keys);
            return t == null || text.isEmpty() ? "" : now.admit(text, Role.effective(family.things, t), rights(family.things, t), t.title, time, refused);
        }
    }

    /** me = eigener Platz, den eigenen Beitrag kennt dieses Handy schon. */
    List<Over> overs(Store family, String me, Map<String, String> keys) throws JSONException {
        List<Over> l = new ArrayList<>();
        JSONObject over = g.optJSONObject("over");
        if (over == null) return l;
        for (String id : new TreeSet<>(names(over))) if (!id.equals(me) && genuine(family, id, over.optJSONObject(id))) l.add(new Over(id, over.getJSONObject(id), keys));
        return l;
    }

    private static List<String> names(JSONObject o) {
        List<String> l = new ArrayList<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) l.add(i.next());
        return l;
    }

    // ---------------------------------------------------------------- Schreiben

    /** Teilt einen Stand: Was in ein Fach gehört, kommt nach out, der Rest bleibt. */
    private static JSONObject split(String text, Store store, Set<String> dark, Map<String, JSONObject> out) throws JSONException {
        JSONObject o = new JSONObject(text);
        Map<String, String> at = (store == null ? Store.of(text) : store).shelves();
        for (String l : LISTS) {
            JSONArray a = o.optJSONArray(l), rest = new JSONArray();
            if (a == null) continue;
            for (int i = 0; i < a.length(); i++) {
                String shelf = l.equals("checkups") ? shelf(a.getJSONArray(i).getString(0)) : at.getOrDefault(l.equals("sleeps") ? a.getJSONArray(i).getString(3) : a.getJSONObject(i).getString("id"), "");
                if (!dark.contains(shelf)) rest.put(a.get(i));
                else {
                    if (!out.containsKey(shelf)) out.put(shelf, new JSONObject());
                    if (!out.get(shelf).has(l)) out.get(shelf).put(l, new JSONArray());
                    out.get(shelf).getJSONArray(l).put(a.get(i));
                }
            }
            o.put(l, rest);
        }
        return o;
    }

    /** Verschließt die Fächer. Steht dasselbe schon in der Datei, bleibt es, wie es ist. */
    private static JSONObject shut(Map<String, JSONObject> shelves, JSONObject before, String slot, Map<String, String> keys) throws JSONException, GeneralSecurityException {
        JSONObject out = new JSONObject(), old = before == null ? null : before.optJSONObject(slot);
        for (Map.Entry<String, JSONObject> e : shelves.entrySet()) {
            // Ohne Schlüssel bleibt der Eintrag nur auf diesem Handy.
            if (!keys.containsKey(e.getKey())) continue;
            String safe = old == null ? "" : old.optString(e.getKey()), was = safe.isEmpty() ? null : open(keys, slot, e.getKey(), safe);
            boolean same = was != null && Arrays.equals(Canon.hash(new JSONObject(was)), Canon.hash(e.getValue()));
            out.put(e.getKey(), same ? safe : close(keys, slot, e.getKey(), e.getValue().toString()));
        }
        return out;
    }

    /**
     * Der neue Grundstand, unterschrieben von diesem Elternteil.
     * @param before die gelesene Datei, null = noch keine mit diesem Schutz oder keine, der zu trauen wäre
     * @param full   alles als Circle.write
     * @param stores die Kinder und die Familie auf diesem Handy nach Platz
     * @param keys   die bisherigen Schlüssel der Fächer
     * @param keep   Beiträge, aus denen nicht alles übernommen werden konnte
     */
    static String parents(Guard before, String full, Store family, Map<String, Store> stores, String me, byte[][] mine, Map<String, String> keys, Set<String> keep, long now) throws JSONException, GeneralSecurityException {
        JSONObject file = new JSONObject(full), old = before == null ? new JSONObject() : before.g;
        List<Thing> members = members(family.things, now);
        // Wer welches Fach lesen darf. Fächer für alle gibt es nicht, das steht dann offen in der Datei.
        JSONObject who = new JSONObject(), was = old.optJSONObject("who");
        Map<String, String> next = new TreeMap<>();
        for (String shelf : SHELVES) {
            TreeSet<String> in = new TreeSet<>();
            for (Thing t : members) if (sees(shelf, family.things, t)) in.add(t.id);
            if (in.size() == members.size()) continue;
            who.put(shelf, new JSONArray(in));
            boolean shrunk = !keys.containsKey(shelf) || was == null || was.optJSONArray(shelf) == null;
            for (int i = 0; !shrunk && i < was.getJSONArray(shelf).length(); i++) shrunk = !in.contains(was.getJSONArray(shelf).getString(i));
            next.put(shelf, shrunk ? Vault.text(Vault.random(32)) : keys.get(shelf));
        }
        JSONObject ring = new JSONObject(), rings = old.optJSONObject("ring"), dark = new JSONObject(), certs = new JSONObject(), known = old.optJSONObject("certs");
        for (Thing t : members) {
            JSONObject mineOnly = new JSONObject();
            for (Map.Entry<String, String> k : next.entrySet()) if (sees(k.getKey(), family.things, t)) mineOnly.put(k.getKey(), k.getValue());
            String id = Vault.text(Arrays.copyOf(Canon.hash(new JSONObject().put("k", mineOnly).put("p", Vault.text(Person.pub(t)))), 16));
            JSONObject had = rings == null ? null : rings.optJSONObject(t.id);
            ring.put(t.id, had != null && had.optString("id").equals(id) ? had : new JSONObject().put("id", id).put("box", Vault.text(Pact.give(Person.pub(t), mine, mineOnly))));
            if (t.count != Person.JOINED || t.state != Role.PARENT) continue;
            JSONObject c = known == null ? null : known.optJSONObject(t.id);
            if (c != null && c.optString("k").equals(Vault.text(Person.pub(t))) && c.optLong("at") > t.mod) certs.put(t.id, c);
            else if (!t.id.equals(me)) {
                c = cert(t.id, Person.pub(t), Math.max(now, t.mod + 1), me);
                certs.put(t.id, c.put("s", sign(mine, "Zeugnis", cert(t.id, Person.pub(t), c.getLong("at"), me))));
            }
        }
        List<String> slots = names(file.getJSONObject("kids"));
        slots.add(HOME);
        for (String slot : slots) {
            Map<String, JSONObject> shelves = new TreeMap<>();
            JSONObject rest = split(section(file, slot).toString(), stores.get(slot), next.keySet(), shelves);
            if (slot.equals(HOME)) file.put(HOME, rest);
            else file.getJSONObject("kids").put(slot, rest);
            JSONObject safe = shut(shelves, old.optJSONObject("dark"), slot, next);
            if (safe.length() > 0) dark.put(slot, safe);
        }
        JSONObject g = new JSONObject().put("v", 1).put("by", old.has("by") ? old.getString("by") : me).put("who", who).put("ring", ring).put("dark", dark).put("certs", certs);
        // Hat sich nichts geändert, bleibt auch die Unterschrift. Sonst schrieben zwei Handys abwechselnd.
        boolean same = before != null && Arrays.equals(Canon.hash(base(file, g)), Canon.hash(base(before.file, before.g)));
        g.put("sig", same ? old.getString("sig") : sign(mine, "Familie", base(file, g.put("by", me))));
        JSONObject over = new JSONObject(), all = old.optJSONObject("over");
        for (String id : keep) if (all != null && all.has(id)) over.put(id, all.get(id));
        keys.clear();
        keys.putAll(next);
        return file.put(KEY, g.put("over", over)).toString();
    }

    /**
     * Die Datei mit dem eigenen Beitrag, für alle, die den Grundstand nicht unterschreiben. Er enthält nur, was die anderen auch annehmen.
     * @param join Nachweis, solange der Beitritt noch nicht im Grundstand steht, sonst null
     */
    String add(Store family, Map<String, Store> stores, Thing me, byte[][] mine, Map<String, String> keys, JSONObject join, long now) throws JSONException, GeneralSecurityException {
        int role = Role.effective(family.things, me);
        Rights rights = rights(family.things, me);
        JSONObject all = g.optJSONObject("over"), over = new JSONObject(), old = all == null ? null : all.optJSONObject(me.id);
        for (String id : all == null ? new ArrayList<String>() : names(all)) if (!id.equals(me.id) && genuine(family, id, all.optJSONObject(id))) over.put(id, all.get(id));
        JSONObject own = new JSONObject(), kids = new JSONObject(), dark = new JSONObject();
        Circle base = circle(keys);
        for (Map.Entry<String, Store> e : stores.entrySet()) {
            String slot = e.getKey(), have = slot.equals(HOME) ? base.home : base.kids.get(slot);
            if (have == null || have.isEmpty()) continue;
            Store b = Store.of(have);
            String mineNow = b.admit(e.getValue().beyond(b), role, rights, me.title, now, null);
            if (mineNow.isEmpty()) continue;
            Map<String, JSONObject> shelves = new TreeMap<>();
            JSONObject rest = split(mineNow, null, new LinkedHashSet<>(names(g.getJSONObject("who"))), shelves), safe = shut(shelves, old == null ? null : old.optJSONObject("dark"), slot, keys);
            if (slot.equals(HOME)) own.put(HOME, rest);
            else kids.put(slot, rest);
            if (safe.length() > 0) dark.put(slot, safe);
        }
        if (kids.length() > 0) own.put("kids", kids);
        if (dark.length() > 0) own.put("dark", dark);
        if (join != null) own.put("join", join);
        if (own.length() > 0) {
            boolean same = old != null && Arrays.equals(Canon.hash(signedPart(me.id, old)), Canon.hash(signedPart(me.id, own))) && genuine(family, me.id, old);
            over.put(me.id, own.put("sig", same ? old.getString("sig") : sign(mine, "Beitrag", signedPart(me.id, own))));
        }
        JSONObject out = part(file, "app", "version", HOME, "kids"), h = part(g, "v", "by", "who", "ring", "dark", "certs", "sig");
        return out.put(KEY, h.put("over", over)).toString();
    }

    /** Ob im Grundstand steht, dass dieser Schlüssel zu Eltern gehört. Erst dann nehmen die anderen einen Grundstand von hier an. */
    boolean signs(Thing me, byte[] pub) throws JSONException {
        for (Thing t : people()) if (t.id.equals(me.id)) return t.count == Person.JOINED && t.state == Role.PARENT && me.state == Role.PARENT && Arrays.equals(Person.pub(t), pub);
        return false;
    }

    boolean seated(Thing me, byte[] pub) throws JSONException {
        for (Thing t : people()) if (t.id.equals(me.id)) return t.count == Person.JOINED && Arrays.equals(Person.pub(t), pub);
        return false;
    }
}
