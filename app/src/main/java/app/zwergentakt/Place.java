package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Beta: Kitas, Schulen und andere Organisationen. Ohne Oberfläche, siehe PlacePage (Organisation) und LinkPage (Familie).
 * Zwischen beiden Seiten wandern nur die verschlüsselten Pakete aus Pact: als QR-Codes und auf Wunsch beider Seiten auch von zu Hause, siehe Post.
 */
final class Place {
    static final String NAME = "Organisation (Beta)", FAMILY = "Kita und Schule per QR-Code (Beta)";
    static final String[] KINDS = {"Kita", "Tagespflege", "Schule", "Hort", "Verein", "Andere Organisation"};
    static final String[] EMOJI = {"🧸", "🏡", "🏫", "🎒", "⚽", "🏢"};

    /** Icons für Gruppen und Klassen. */
    static final String[] ICONS = {"🐞", "🐝", "🦋", "🐸", "🦊", "🐻", "🐰", "🦔", "🐭", "🦁", "🐘", "🐧", "🐟", "🦉", "🐥", "🐌", "🌻", "🌳", "🍎", "🌈", "☀️", "🌙", "⭐", "⛵", "🚂", "🚀", "🎨", "🎵", "⚽", "📚"};
    private static final String GROUP_ID = "group-";

    /** Arten von Dokumenten. Die Nummer steht in gespeicherten Daten. */
    static final int LETTER = 0, DATE = 1, CLOSED = 2, CONSENT = 3, BRING = 4, MEALS = 5, DAY = 6, INFO = 7;
    static final String[] TYPES = {"Elternbrief", "Termin", "Schließtage", "Einverständnis", "Mitbringliste", "Speiseplan", "Tagesbericht", "Information"};
    static final String[] SIGNS = {"✉️", "📅", "🚪", "✍️", "🎒", "🍝", "📝", "ℹ️"};
    /** Ein Anfang zum Ausfüllen. */
    static final String[] TEXTS = {"Liebe Eltern,\n\n\n\nViele Grüße\nEuer Team", "Ort: \nBitte mitbringen: ", "An diesen Tagen haben wir geschlossen. Eine Notbetreuung gibt es:",
            "Ich bin damit einverstanden, dass mein Kind …", "Bitte bis dahin mitbringen:\n• \n• ", "Montag: \nDienstag: \nMittwoch: \nDonnerstag: \nFreitag: ", "Gegessen: \nGeschlafen: \nGespielt: \nBesonderes: ", ""};

    static final int YES = 1, NO = 2;
    private static final int LONG = 4000, SHORT = 120, FACTS = 60;

    private Place() {}

    /** Gehört in die Ablage einer Organisation. */
    static boolean staff(String kind) {
        return kind.equals(Thing.GROUP) || kind.equals(Thing.PUPIL) || kind.equals(Thing.SHEET) || kind.equals(Thing.REPLY);
    }

    // ---------------------------------------------------------------- Berechtigungen

    /** Rechte im Team, je ein Bit. Bei der Person als Zahl in text, leer = TEAM. Admins (Role.PARENT) dürfen alles und verwalten allein das Team. */
    static final int DETAILS = 1, SCAN = 2, SORT = 4, GROUPS = 8, WRITE = 16, ERASE = 32, ALL = 63, TEAM = DETAILS | SCAN | SORT | WRITE;
    /** In der Reihenfolge der Bits. */
    static final String[] RIGHTS = {"Angaben der Kinder ansehen", "Codes der Familien scannen", "Kinder den Gruppen zuordnen", "Gruppen anlegen und ändern", "Dokumente schreiben und ändern", "Kinder und Dokumente löschen"};
    /** Erst mit so vielen Admins nimmt eine Organisation Kinder auf. Fällt einer aus, kommt der andere noch an alles heran. */
    static final int ADMINS = 2;

    /** person null = noch nicht im Team. */
    static int rights(Thing person) {
        if (person == null) return 0;
        if (person.state == Role.PARENT) return ALL;
        if (person.text.isEmpty()) return TEAM;
        try {
            return Integer.parseInt(person.text) & ALL;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean may(int rights, Thing before, Thing after) {
        Thing x = after == null ? before : after;
        boolean groups = (rights & GROUPS) != 0;
        if (x.kind.equals(Thing.GROUP)) return groups;
        if (after == null) return (rights & ERASE) != 0;
        if (x.kind.equals(Thing.REPLY)) return (rights & SCAN) != 0;
        // Wird eine Gruppe gelöscht, stehen im Dokument danach die Kinder.
        if (x.kind.equals(Thing.SHEET)) return (rights & WRITE) != 0 || groups && before != null && before.title.equals(after.title) && before.text.equals(after.text) && before.count == after.count && before.state == after.state;
        if (before == null) return (rights & SCAN) != 0;
        boolean moved = !before.text.equals(after.text), told = !before.log.equals(after.log) || !before.title.equals(after.title) || before.count != after.count || before.at != after.at;
        return (!moved || groups || (rights & SORT) != 0) && (!told || (rights & SCAN) != 0);
    }

    /** Jeder darf sich im Team selbst umbenennen, sonst aber nichts an seinem Platz ändern. */
    static boolean renames(Thing before, Thing after, String phone) {
        if (before == null || after == null || !Person.phone(before).equals(phone) || phone.isEmpty()) return false;
        return before.id.equals(after.id) && before.state == after.state && before.count == after.count && before.text.equals(after.text) && before.log.equals(after.log);
    }

    /** Admins mit eigenem Gerät. Eine offene Einladung zählt noch nicht. */
    static int admins(List<Thing> things) {
        int n = 0;
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && t.state == Role.PARENT && t.count == Person.JOINED) n++;
        return n;
    }

    static boolean ready(List<Thing> things) {
        return admins(things) >= ADMINS;
    }

    static JSONObject json(String s) {
        try {
            return s.isEmpty() ? new JSONObject() : new JSONObject(s);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static JSONObject put(JSONObject o, String key, Object value) {
        try {
            return o.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static String text(byte[] b) {
        return Base64.getEncoder().encodeToString(b);
    }

    static byte[] bytes(String s) {
        try {
            return Base64.getDecoder().decode(s);
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    static Thing make(String kind, String id, String title) {
        Thing t = new Thing();
        t.kind = kind;
        t.id = id;
        t.title = title;
        return t;
    }

    static Thing find(List<Thing> things, String id) {
        for (Thing t : things) if (t.id.equals(id)) return t;
        return null;
    }

    // ---------------------------------------------------------------- Organisation

    static Thing org(List<Thing> things) {
        for (Thing t : things) if (t.kind.equals(Thing.ORG)) return t;
        return null;
    }

    static Thing create(String name, int kind, long now) throws GeneralSecurityException {
        byte[][] keys = Curve.pair();
        Thing t = make(Thing.ORG, Thing.ORG, Pact.clean(name, 60));
        t.state = kind;
        t.at = now;
        t.log = put(put(new JSONObject(), "priv", text(keys[0])), "pub", text(keys[1])).toString();
        return t;
    }

    /** Die lesbare Kopie enthält weder fremde Kinder noch geheime Schlüssel: Die Organisation fehlt ganz, einer Familie fehlen die Verbindungen. */
    static String plain(String backup) {
        return without(backup, true);
    }

    /** Ohne eigenes Passwort könnten andere die Sicherung öffnen. Angaben über fremde Kinder gehören dann nicht hinein. */
    static String closed(String backup) {
        return backup.contains("\"org\"") ? without(backup, false) : backup;
    }

    private static String without(String backup, boolean links) {
        try {
            JSONObject o = new JSONObject(backup);
            JSONArray homes = o.optJSONArray("homes"), left = new JSONArray();
            for (int i = 0; homes != null && i < homes.length(); i++) {
                JSONObject home = homes.getJSONObject(i);
                if (home.optBoolean("org")) continue;
                JSONArray all = home.optJSONArray("things"), keep = new JSONArray();
                for (int k = 0; links && all != null && k < all.length(); k++) {
                    JSONObject t = all.getJSONObject(k);
                    if (t.optString("kind").equals(Thing.CARE)) t.put("log", Baton.open(t.optString("log")));
                }
                for (int k = 0; all != null && k < all.length(); k++) if (!links || !all.getJSONObject(k).optString("kind").equals(Thing.LINK)) keep.put(all.getJSONObject(k));
                left.put(home.put("things", keep));
            }
            return (homes == null ? o : o.put("homes", left)).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Was seit einem Jahr niemand erneuert hat: Kinder und Dokumente, die vielleicht nicht mehr gebraucht werden. */
    static List<Thing> old(List<Thing> things, long now) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : pupils(things)) if (t.at < now - YEAR) l.add(t);
        for (Thing t : Life.of(things, Thing.SHEET)) if (Math.max(t.at, t.mod) < now - YEAR) l.add(t);
        return l;
    }

    static final long YEAR = 365 * SleepMath.DAY;

    /** Nach dem Einlesen einer lesbaren Kopie fehlt der Schlüssel. Mit einem neuen verbinden sich die Familien noch einmal. */
    static void repair(List<Thing> things) {
        Thing t = org(things);
        if (t == null || !t.log.isEmpty()) return;
        try {
            t.log = create(t.title, t.state, t.at).log;
        } catch (GeneralSecurityException e) {
            // Ohne Schlüssel bleibt die Liste lesbar, nur der Austausch geht nicht.
        }
    }

    /** Schlüsselpaar einer Organisation oder einer Verbindung. */
    static byte[][] keys(Thing t) {
        JSONObject o = json(t.log);
        return new byte[][] {bytes(o.optString("priv")), bytes(o.optString("pub"))};
    }

    static Frames.Strip code(Thing org) {
        return Frames.split(Pact.CONNECT, Pact.connect(keys(org)[1], org.state, org.title, Post.on(Post.way(org)) ? Post.way(org).toString() : ""));
    }

    // ---------------------------------------------------------------- Team ohne gemeinsame Datei

    /**
     * Was die anderen Geräte im Team noch nicht haben, dazu, was dieses hat. from = Kennung der eigenen Person, only = nur für diese Person, leer = alle.
     * Leer = kein anderes Gerät.
     */
    static byte[] stand(Store s, Known known, String from, String only) throws GeneralSecurityException {
        return stand(s, known, from, only, (o, people) -> {});
    }

    private static byte[] stand(Store s, Known known, String from, String only, Extra extra) throws GeneralSecurityException {
        List<byte[]> to = new ArrayList<>();
        List<Thing> people = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (Thing t : s.things) if (t.kind.equals(Thing.PERSON) && t.count == Person.JOINED && !t.id.equals(from) && (only.isEmpty() || only.equals(t.id)) && Pact.valid(Person.pub(t))) {
            to.add(Person.pub(t));
            ids.add(t.id);
            people.add(t);
        }
        if (to.isEmpty()) return new byte[0];
        known.note(s.mods(), System.currentTimeMillis());
        java.util.Map<String, Long> base = known.base(ids);
        try {
            JSONObject all = new JSONObject(s.part(known.since(base))), o = put(put(put(new JSONObject(), "v", 2), "from", from), "sum", s.sum());
            known.attach(o, new ArrayList<>(Store.mods(all).keySet()), base);
            put(o, "all", all);
            extra.add(o, people);
            return Pact.team(keys(org(s.things)), to, o);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** So lange gilt ein gezeigter Code von Familie oder Team. */
    static final long VALID = 60 * 60_000;

    private static byte[] seal(byte[][] mine, byte[] other, byte[] org, JSONObject o) throws GeneralSecurityException {
        JSONObject x = put(put(put(put(new JSONObject(), "from", o.optString("from")), "at", o.optLong("at")), "sum", o.optString("sum")), "all", o.opt("all"));
        return Arrays.copyOf(Pact.derive(Pact.join(Pact.shared(mine, other), Canon.hash(x)), org, "Stand"), 16);
    }

    /**
     * Ein Stand, von dem jedes Gerät prüfen kann, wer ihn zeigt. Den Schlüssel der Organisation kennt auch ein entferntes Gerät noch, den eines anderen Geräts nicht.
     * mine = Paar dieses Geräts.
     */
    static byte[] stand(Store s, Known known, String from, String only, byte[][] mine, long now) throws GeneralSecurityException {
        return stand(s, known, from, only, (o, people) -> {
            put(o, "at", now);
            JSONObject seals = new JSONObject();
            for (Thing t : people) put(seals, t.id, text(seal(mine, Person.pub(t), keys(org(s.things))[1], o)));
            put(o, "seals", seals);
        });
    }

    /** Ob der Stand wirklich vom Gerät einer Person aus unserem Team kommt. Mit einem neuen Schlüssel der Organisation muss es ein Admin sein. me = Kennung der eigenen Person. */
    static boolean proven(List<Thing> things, JSONObject o, byte[] org, byte[][] mine, String me, long now) {
        Thing from = find(things, o.optString("from"));
        if (from == null || !from.kind.equals(Thing.PERSON) || from.count != Person.JOINED || !Pact.valid(Person.pub(from))) return false;
        if (!Arrays.equals(org, keys(org(things))[1]) && from.state != Role.PARENT) return false;
        long at = o.optLong("at");
        if (now > at + VALID + Baton.SKEW || now < at - Baton.SKEW) return false;
        JSONObject seals = o.optJSONObject("seals");
        try {
            return seals != null && java.security.MessageDigest.isEqual(bytes(seals.optString(me)), seal(mine, Person.pub(from), org, o));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Neues Schlüsselpaar, nachdem ein Gerät das Team verlassen hat. Mit dem alten lässt sich danach nichts Neues mehr lesen, und die Familien scannen den Verbindungscode noch einmal. */
    static void renew(List<Thing> things) throws GeneralSecurityException {
        Thing t = org(things);
        byte[][] k = Curve.pair();
        t.log = put(put(json(t.log), "priv", text(k[0])), "pub", text(k[1])).toString();
    }

    /** Eine Verbindung dieser Familie, die zu derselben Organisation mit einem früheren Schlüssel gehören könnte. */
    static Thing former(List<Thing> things, Pact.Org o) {
        for (Thing t : Life.of(things, Thing.LINK)) if (Arrays.equals(other(t), o.pub)) return null;
        for (Thing t : Life.of(things, Thing.LINK)) if (t.title.trim().equalsIgnoreCase(o.name.trim())) return t;
        return null;
    }

    /** Dieselbe Organisation hat einen neuen Schlüssel. Kinder, Dokumente und der eigene Schlüssel bleiben, damit sie die Familie wiedererkennt. */
    static void relink(Thing link, Pact.Org o) {
        link.text = text(o.pub);
        if (!o.way.isEmpty()) Post.learn(link, json(o.way));
    }

    /** Ergänzt einen Stand für die Geräte, die ihn bekommen. */
    interface Extra {
        void add(JSONObject o, List<Thing> people) throws GeneralSecurityException;
    }

    /** Dasselbe als Codes. Leere Folge = kein anderes Gerät, null = zu viel. */
    static Frames.Strip team(Store s, Known known, String from, String only) throws GeneralSecurityException {
        byte[] b = stand(s, known, from, only);
        return b.length == 0 ? Frames.Strip.EMPTY : Frames.split(Pact.TEAM, b);
    }

    /** Fügt einen Stand aus dem Team ein. Wie viele Einträge darin waren. */
    static int hear(Store s, Known known, JSONObject o) throws JSONException {
        String from = o.optString("from");
        JSONObject all = o.getJSONObject("all");
        java.util.Map<String, Long> theirs = Store.mods(all);
        try {
            known.note(s.mods(), System.currentTimeMillis());
            s.merge(all.toString());
            s.write();
            known.take(o, from, theirs, s.mods());
        } catch (RuntimeException e) {
            throw new JSONException("ver");
        }
        // Stimmt trotz lückenloser Nummern etwas nicht überein, beginnt der Abgleich mit dieser Person von vorn.
        if (!known.lacks(from) && known.owes(from) == 0 && !s.sum().equals(o.optString("sum"))) known.forget(from);
        return theirs.size();
    }

    // ---------------------------------------------------------------- Verbindung der Familie

    /** Öffentlicher Schlüssel der Organisation. */
    static byte[] other(Thing link) {
        return bytes(link.text);
    }

    /** Neue Verbindung oder die schon vorhandene. Jede hat ein eigenes Schlüsselpaar, damit sich Familien nicht wiedererkennen lassen. */
    static Thing link(List<Thing> things, Pact.Org o, long now) throws GeneralSecurityException {
        String id = "link-" + Pact.id(o.pub);
        Thing t = find(things, id);
        if (t == null) {
            byte[][] keys = Curve.pair();
            t = make(Thing.LINK, id, o.name);
            t.text = text(o.pub);
            t.log = put(put(new JSONObject(), "priv", text(keys[0])), "pub", text(keys[1])).toString();
            t.at = now;
            things.add(t);
        }
        if (!o.way.isEmpty()) Post.learn(t, json(o.way));
        t.title = o.name;
        t.state = o.kind >= 0 && o.kind < KINDS.length ? o.kind : KINDS.length - 1;
        return t;
    }

    /** Eine Angabe, die sich einzeln auswählen lässt. */
    static final class Fact {
        final String key, name, text;
        /** Gesundheit: nur in der vollständigen Fassung. */
        final boolean health;

        Fact(String key, String name, String text, boolean health) {
            this.key = key;
            this.name = name;
            this.text = text;
            this.health = health;
        }
    }

    /** Was beim letzten Mal zu einem Kind übergeben wurde, null = noch nichts. */
    static Set<String> given(Thing link, String child) {
        JSONObject o = json(link.log).optJSONObject("gave");
        JSONArray a = o == null ? null : o.optJSONArray(child);
        if (a == null) return null;
        Set<String> s = new LinkedHashSet<>();
        for (int i = 0; i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    static void given(Thing link, String child, Collection<String> keys) {
        JSONObject o = json(link.log), gave = o.optJSONObject("gave");
        if (gave == null) gave = new JSONObject();
        if (keys == null) gave.remove(child);
        else put(gave, child, new JSONArray(keys));
        link.log = put(o, "gave", gave).toString();
    }

    /** Unter diesem Namen kennt die Organisation ein Kind, leer = wie in der Familie. */
    static String alias(Thing link, String child) {
        JSONObject o = json(link.log).optJSONObject("names");
        return o == null ? "" : o.optString(child);
    }

    static void alias(Thing link, String child, String name) {
        JSONObject o = json(link.log), names = o.optJSONObject("names");
        link.log = put(o, "names", put(names == null ? new JSONObject() : names, child, name)).toString();
    }

    private static JSONObject parcel(String child, long now) {
        return put(put(put(new JSONObject(), "v", 1), "child", child), "at", now);
    }

    /** born = Tag oder SleepMath.NO_DAY. */
    static JSONObject gift(String child, String name, long born, List<Fact> facts, String note, long now) {
        JSONObject o = put(parcel(child, now), "name", name);
        if (born != SleepMath.NO_DAY) put(o, "born", born);
        JSONArray a = new JSONArray();
        for (Fact f : facts) a.put(put(put(put(new JSONObject(), "n", f.name), "t", f.text), "h", f.health ? 1 : 0));
        put(o, "facts", a);
        if (!note.isEmpty()) put(o, "note", note);
        return o;
    }

    static JSONObject answer(String child, String name, String doc, int state, String text, long now) {
        return put(put(put(put(parcel(child, now), "name", name), "doc", doc), "answer", state), "text", text);
    }

    /** Bitte, alles zu diesem Kind zu löschen. */
    static JSONObject bye(String child, String name, long now) {
        return put(put(parcel(child, now), "name", name), "bye", true);
    }

    static Frames.Strip seal(Thing link, JSONObject data) throws GeneralSecurityException {
        return Frames.split(Pact.FAMILY, Pact.give(other(link), keys(link), data));
    }

    // ---------------------------------------------------------------- Organisation empfängt

    /** Was nach dem Einlesen zu sagen ist. */
    static final class Result {
        static final int NEW = 0, UPDATED = 1, ANSWER = 2, BYE = 3, OLD = 4, UNKNOWN = 5, LOCKED = 6, LATE = 7;
        final int what;
        final Thing pupil, extra;

        Result(int what, Thing pupil, Thing extra) {
            this.what = what;
            this.pupil = pupil;
            this.extra = extra;
        }
    }

    static Result receive(List<Thing> things, byte[] raw, long now) throws Pact.Wrong {
        Pact.Gift g = Pact.take(keys(org(things)), raw);
        // Ein abfotografierter Code bringt später nichts mehr, auch kein gelöschtes Kind zurück. Post von zu Hause kommt auf einem anderen Weg und darf länger dauern.
        if (!g.data.optString("child").isEmpty() && now > g.data.optLong("at") + VALID + Baton.SKEW) return new Result(Result.LATE, null, null);
        return receive(things, g.family, g.data, now);
    }

    /** family = Schlüssel, mit dem der Inhalt nachweislich verschlüsselt war. */
    static Result receive(List<Thing> things, byte[] family, JSONObject o, long now) throws Pact.Wrong {
        String child = o.optString("child");
        if (child.isEmpty() || o.optInt("v") < 1) throw new Pact.Wrong();
        String id = "pupil-" + Pact.id(Pact.join(family, child.getBytes(StandardCharsets.UTF_8)));
        Thing p = find(things, id);
        long at = Math.min(o.optLong("at"), now);
        if (o.has("answer") || o.optBoolean("bye")) {
            if (p == null) return new Result(Result.UNKNOWN, null, null);
            if (o.optBoolean("bye")) {
                if (p.at > at) return new Result(Result.OLD, p, null);
                p.count = 1;
                p.at = at;
                return new Result(Result.BYE, p, null);
            }
            Thing doc = find(things, o.optString("doc"));
            if (doc == null || !doc.kind.equals(Thing.SHEET)) return new Result(Result.UNKNOWN, p, null);
            String rid = "reply-" + Pact.id((doc.id + "\n" + id).getBytes(StandardCharsets.UTF_8));
            Thing r = find(things, rid);
            if (r != null && r.at >= at) return new Result(Result.OLD, p, r);
            if (r == null) things.add(r = make(Thing.REPLY, rid, id));
            r.log = doc.id;
            r.state = o.optInt("answer") == YES ? YES : NO;
            r.text = Pact.clean(o.optString("text"), LONG);
            r.at = at;
            return new Result(Result.ANSWER, p, r);
        }
        String name = Pact.clean(o.optString("name"), SHORT).replace('\n', ' ');
        if (name.isEmpty()) throw new Pact.Wrong();
        if (p != null && p.at >= at) return new Result(Result.OLD, p, null);
        boolean fresh = p == null;
        if (fresh && !ready(things)) return new Result(Result.LOCKED, null, null);
        if (fresh) things.add(p = make(Thing.PUPIL, id, name));
        p.title = name;
        p.at = at;
        p.count = 0;
        JSONArray in = o.optJSONArray("facts"), facts = new JSONArray();
        for (int i = 0; in != null && i < in.length() && i < FACTS; i++) {
            JSONObject f = in.optJSONObject(i);
            if (f == null) continue;
            facts.put(put(put(put(new JSONObject(), "n", Pact.clean(f.optString("n"), SHORT)), "t", Pact.clean(f.optString("t"), LONG)), "h", f.optInt("h")));
        }
        JSONObject keep = put(put(new JSONObject(), "pub", text(family)), "facts", facts);
        if (o.has("born")) put(keep, "born", o.optLong("born"));
        String note = Pact.clean(o.optString("note"), LONG);
        if (!note.isEmpty()) put(keep, "note", note);
        p.log = keep.toString();
        return new Result(fresh ? Result.NEW : Result.UPDATED, p, null);
    }

    static List<Fact> facts(Thing pupil) {
        List<Fact> l = new ArrayList<>();
        JSONArray a = json(pupil.log).optJSONArray("facts");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject f = a.optJSONObject(i);
            if (f != null) l.add(new Fact("", f.optString("n"), f.optString("t"), f.optInt("h") != 0));
        }
        return l;
    }

    static String note(Thing pupil) {
        return json(pupil.log).optString("note");
    }

    static long born(Thing pupil) {
        return json(pupil.log).optLong("born", SleepMath.NO_DAY);
    }

    static byte[] family(Thing pupil) {
        return bytes(json(pupil.log).optString("pub"));
    }

    static List<Thing> pupils(List<Thing> things) {
        List<Thing> l = Life.of(things, Thing.PUPIL);
        l.sort((x, y) -> x.title.compareToIgnoreCase(y.title));
        return l;
    }

    static List<Thing> groups(List<Thing> things) {
        List<Thing> l = Life.of(things, Thing.GROUP);
        l.sort((x, y) -> order(x.title).compareToIgnoreCase(order(y.title)));
        return l;
    }

    /** Klasse 2 steht vor Klasse 10. */
    private static String order(String name) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < name.length(); ) {
            int end = i;
            while (end < name.length() && Character.isDigit(name.charAt(end))) end++;
            for (int k = end - i; end > i && k < 8; k++) b.append('0');
            b.append(name, i, Math.max(end, i + 1));
            i = Math.max(end, i + 1);
        }
        return b.toString();
    }

    /** Alle Kinder nach Kennung der Gruppe, leer = ohne. Ein Durchgang, auch bei Tausenden. */
    static java.util.Map<String, List<Thing>> sorted(List<Thing> things) {
        java.util.Map<String, List<Thing>> m = new java.util.HashMap<>();
        m.put("", new ArrayList<>());
        for (Thing g : Life.of(things, Thing.GROUP)) m.put(g.id, new ArrayList<>());
        for (Thing p : pupils(things)) m.getOrDefault(p.text, m.get("")).add(p);
        return m;
    }

    /** Die Kinder einer Gruppe, null = alle ohne Gruppe. */
    static List<Thing> members(List<Thing> things, Thing group) {
        return sorted(things).get(group == null ? "" : group.id);
    }

    /** Die Gruppe eines Kindes, null = keine. Auch wenn ein anderes Gerät sie inzwischen gelöscht hat. */
    static Thing group(List<Thing> things, Thing pupil) {
        Thing g = pupil.text.isEmpty() ? null : find(things, pupil.text);
        return g != null && g.kind.equals(Thing.GROUP) ? g : null;
    }

    static String label(Thing group) {
        return group.text + " " + group.title;
    }

    /** Neue Gruppe, id leer, oder eine vorhandene ändern. kids = Kennungen aller, die danach dazugehören. null = der Name ist schon vergeben. */
    static Thing group(List<Thing> things, String id, String name, String icon, Collection<String> kids) {
        for (Thing g : groups(things)) if (!g.id.equals(id) && g.title.equalsIgnoreCase(name)) return null;
        Thing g = find(things, id);
        if (g == null) things.add(g = make(Thing.GROUP, id.isEmpty() ? GROUP_ID + Circle.newSlot() : id, name));
        g.title = name;
        g.text = icon;
        Set<String> ids = new java.util.HashSet<>(kids);
        for (Thing p : pupils(things)) {
            if (ids.contains(p.id)) p.text = g.id;
            else if (p.text.equals(g.id)) p.text = "";
        }
        return g;
    }

    /** Die Kinder bleiben und sind danach ohne Gruppe. Dokumente für die Gruppe bleiben bei denen, die zuletzt dazugehörten. */
    static void ungroup(List<Thing> things, Thing group) {
        List<String> ids = new ArrayList<>();
        for (Thing p : members(things, group)) {
            ids.add(p.id);
            p.text = "";
        }
        for (Thing t : Life.of(things, Thing.SHEET)) if (to(t).equals("g:" + group.id)) details(t, "p:" + String.join(",", ids), day(t), until(t));
        things.removeIf(t -> t.id.equals(group.id));
    }

    /** In frühen Testfassungen stand beim Kind und im Dokument der Name der Gruppe. Daraus wird auf jedem Gerät dieselbe Gruppe. */
    static void tidy(List<Thing> things) {
        for (Thing p : Life.of(things, Thing.PUPIL)) if (!p.text.isEmpty() && !p.text.startsWith(GROUP_ID)) {
            String id = GROUP_ID + Pact.id(p.text.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            if (find(things, id) == null) things.add(make(Thing.GROUP, id, p.text));
            Thing g = find(things, id);
            if (g.text.isEmpty()) g.text = ICONS[0];
            for (Thing t : Life.of(things, Thing.SHEET)) if (to(t).equalsIgnoreCase("g:" + p.text)) details(t, "g:" + id, day(t), until(t));
            p.text = id;
        }
    }

    /** Mit einem Kind verschwinden seine Antworten. Dokumente nur für dieses Kind gehen ebenfalls. */
    static void remove(List<Thing> things, Thing pupil) {
        things.removeIf(t -> t.id.equals(pupil.id) || t.kind.equals(Thing.REPLY) && t.title.equals(pupil.id) || t.kind.equals(Thing.SHEET) && to(t).equals("p:" + pupil.id));
    }

    // ---------------------------------------------------------------- Dokumente

    /** Für wen: leer = alle, „g:“ mit der Kennung einer Gruppe oder „p:“ mit Kennungen, durch Komma getrennt. */
    static String to(Thing sheet) {
        return json(sheet.log).optString("to");
    }

    /** Tag oder bei einem Termin der Zeitpunkt, 0 = ohne. */
    static long day(Thing t) {
        return json(t.log).optLong("day");
    }

    /** Letzter Tag, 0 = nur einer. */
    static long until(Thing t) {
        return json(t.log).optLong("until");
    }

    static void details(Thing sheet, String to, long day, long until) {
        JSONObject o = json(sheet.log);
        put(o, "to", to);
        put(o, "day", day);
        sheet.log = put(o, "until", until > day ? until : 0).toString();
    }

    static List<Thing> addressees(List<Thing> things, Thing sheet) {
        return among(pupils(things), sheet);
    }

    /** Wie addressees, wenn die Kinder schon sortiert vorliegen. */
    static List<Thing> among(List<Thing> pupils, Thing sheet) {
        String to = to(sheet);
        List<Thing> l = new ArrayList<>(pupils);
        Set<String> ids = to.startsWith("p:") ? new java.util.HashSet<>(Arrays.asList(to.substring(2).split(","))) : Collections.emptySet();
        // Wer um Löschung gebeten hat, bekommt nichts mehr.
        l.removeIf(p -> p.count == 1);
        if (to.startsWith("g:")) l.removeIf(p -> !p.text.equals(to.substring(2)));
        if (to.startsWith("p:")) l.removeIf(p -> !ids.contains(p.id));
        return l;
    }

    static Frames.Strip publish(List<Thing> things, Thing sheet) throws GeneralSecurityException {
        return publish(things, sheet, "");
    }

    /** Die Codes für ein Dokument. group = nur für diese Gruppe, leer = für alle, an die es geht. Leere Folge = niemand da, null = zu lang. */
    static Frames.Strip publish(List<Thing> things, Thing sheet, String group) throws GeneralSecurityException {
        Thing org = org(things);
        List<Thing> pupils = addressees(things, sheet);
        if (!group.isEmpty()) pupils.removeIf(p -> !p.text.equals(group));
        List<byte[]> families = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Thing p : pupils) {
            byte[] f = family(p);
            if (Pact.valid(f) && seen.add(text(f))) families.add(f);
        }
        if (families.isEmpty()) return Frames.Strip.EMPTY;
        // Namen stehen nur dabei, wenn eine einzige Familie das Dokument öffnen kann.
        return Frames.split(Pact.ORG, Pact.send(keys(org), families, paper(org, sheet, families.size() == 1 ? pupils : Collections.emptyList())));
    }

    /** Ein Dokument, wie es die Familie bekommt. */
    static JSONObject paper(Thing org, Thing sheet, List<Thing> who) {
        JSONObject o = put(put(put(put(new JSONObject(), "v", 1), "doc", sheet.id), "type", sheet.state), "title", sheet.title);
        put(put(put(o, "text", sheet.text), "at", sheet.at), "from", org.title);
        if (day(sheet) != 0) put(o, "day", day(sheet));
        if (until(sheet) != 0) put(o, "until", until(sheet));
        if (sheet.count == 1) put(o, "ask", true);
        if (Post.way(org).length() > 0) put(o, "way", Post.way(org));
        if (!who.isEmpty()) {
            JSONArray names = new JSONArray();
            for (Thing p : who) names.put(p.title);
            put(o, "who", names);
        }
        return o;
    }

    static List<Thing> replies(List<Thing> things, Thing sheet) {
        List<Thing> l = Life.of(things, Thing.REPLY);
        l.removeIf(r -> !r.log.equals(sheet.id));
        return l;
    }

    // ---------------------------------------------------------------- Familie empfängt

    /** Ein Dokument für eine der Verbindungen dieser Familie. Dasselbe noch einmal ersetzt den alten Stand und behält die Antwort. */
    static Thing letter(List<Thing> things, byte[] raw, long now) throws Pact.Wrong {
        for (Thing link : Life.of(things, Thing.LINK)) {
            JSONObject o;
            try {
                o = Pact.open(keys(link), other(link), raw);
            } catch (Pact.Wrong e) {
                continue;
            }
            return letter(things, link, o, now);
        }
        throw new Pact.Wrong();
    }

    /** o kam nachweislich von der Organisation dieser Verbindung. */
    static Thing letter(List<Thing> things, Thing link, JSONObject o, long now) throws Pact.Wrong {
        String doc = o.optString("doc"), title = Pact.clean(o.optString("title"), SHORT).replace('\n', ' ');
        if (doc.isEmpty() || title.isEmpty() || o.optInt("v") < 1) throw new Pact.Wrong();
        String id = "letter-" + Pact.id((link.id + "\n" + doc).getBytes(StandardCharsets.UTF_8));
        long at = Math.min(o.optLong("at"), now);
        if (o.has("way")) Post.learn(link, o.optJSONObject("way"));
        Thing t = find(things, id);
        if (t != null && t.at > at) return t;
        if (t == null) things.add(t = make(Thing.LETTER, id, title));
        t.title = title;
        t.text = Pact.clean(o.optString("text"), LONG);
        t.at = at;
        int type = o.optInt("type");
        JSONObject keep = put(put(put(new JSONObject(), "link", link.id), "doc", doc), "type", type >= 0 && type < TYPES.length ? type : INFO);
        for (String k : new String[] {"day", "until"}) if (o.optLong(k) != 0) put(keep, k, o.optLong(k));
        if (o.optBoolean("ask")) put(keep, "ask", true);
        List<String> who = new ArrayList<>();
        JSONArray names = o.optJSONArray("who");
        for (int i = 0; names != null && i < names.length() && i < 10; i++) who.add(Pact.clean(names.optString(i), SHORT));
        put(keep, "who", String.join(", ", who));
        t.log = keep.toString();
        return t;
    }

    static int type(Thing letter) {
        return json(letter.log).optInt("type", INFO);
    }

    static boolean asks(Thing letter) {
        return json(letter.log).optBoolean("ask");
    }

    static String detail(Thing letter, String key) {
        return json(letter.log).optString(key);
    }

    static List<Thing> letters(List<Thing> things) {
        List<Thing> l = Life.of(things, Thing.LETTER);
        l.sort((x, y) -> Long.compare(y.at, x.at));
        return l;
    }

    /** Dokumente, die noch eine Antwort brauchen. */
    static int open(List<Thing> things) {
        int n = 0;
        for (Thing t : Life.of(things, Thing.LETTER)) if (asks(t) && t.state == 0) n++;
        return n;
    }
}
