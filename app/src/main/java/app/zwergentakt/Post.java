package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Beta: Post zwischen Familie und Organisation, auch von zu Hause. Ohne Oberfläche und ohne Netz, siehe Cloud, Onion und Mail.
 * Ab Werk aus. Die Organisation richtet einen Weg ein, die Familie stimmt für sich zu. Verschlüsselt ist alles wie in den QR-Codes, siehe Pact.
 * Angenommen wird nur, was von einer Familie kommt, die vor Ort schon einmal ihren Code gezeigt hat.
 */
final class Post {
    /** Größe eines Pakets und so viel Text darin. */
    static final int MOST = 600_000;
    private static final int TEXT = 250_000, LETTERS = 50, SHARD = 200;
    /** So lange liegen Dokumente zum Abholen und unklare Briefe im Eingang. */
    static final long KEEP = 60 * SleepMath.DAY, WAIT = 14 * SleepMath.DAY;

    private Post() {}

    // ---------------------------------------------------------------- Wege

    /** Wege einer Organisation oder das, was eine Familie davon weiß: onion = Adresse ihres Geräts, url, in und out = Ordner in ihrer Cloud, matrix = ihr Konto dort, at = Stand. */
    static JSONObject way(Thing t) {
        JSONObject o = Place.json(t.log).optJSONObject("way");
        return o == null ? new JSONObject() : o;
    }

    static boolean on(JSONObject way) {
        return !onion(way).isEmpty() || cloud(way) || !matrix(way).isEmpty();
    }

    static String onion(JSONObject way) {
        return Onion.valid(way.optString("onion")) ? way.optString("onion") : "";
    }

    static String matrix(JSONObject way) {
        return Matrix.valid(way.optString("matrix")) ? way.optString("matrix") : "";
    }

    static boolean cloud(JSONObject way) {
        return Cloud.valid(way.optString("url")) && way.optString("in").matches(TOKEN) && way.optString("out").matches(TOKEN);
    }

    private static final String TOKEN = "[A-Za-z0-9_-]{4,64}";

    static void onion(Thing org, String address, long now) {
        set(org, now, "onion", address);
    }

    static void matrix(Thing org, String user, long now) {
        set(org, now, "matrix", user);
    }

    static void cloud(Thing org, String url, String in, String out, long now) {
        set(org, now, "url", url, "in", in, "out", out);
    }

    private static void set(Thing org, long now, String... pairs) {
        JSONObject way = way(org);
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1].isEmpty()) way.remove(pairs[i]);
            else Place.put(way, pairs[i], pairs[i + 1]);
        }
        Place.put(way, "at", Math.max(now, way.optLong("at") + 1));
        org.log = Place.put(Place.json(org.log), "way", way).toString();
    }

    /** Die Familie erfährt einen neuen Stand. Ein alter Zettel holt keinen abgeschalteten Weg zurück. */
    static void learn(Thing link, JSONObject way) {
        if (way == null || way.optLong("at") <= way(link).optLong("at")) return;
        JSONObject keep = Place.put(new JSONObject(), "at", way.optLong("at"));
        if (!onion(way).isEmpty()) Place.put(keep, "onion", onion(way));
        if (!matrix(way).isEmpty()) Place.put(keep, "matrix", matrix(way));
        if (cloud(way)) for (String k : new String[] {"url", "in", "out"}) Place.put(keep, k, way.optString(k));
        link.log = Place.put(Place.json(link.log), "way", keep).toString();
    }

    /** Ob die Familie der Post von zu Hause für diese Verbindung zugestimmt hat. */
    static boolean agreed(Thing link) {
        return Place.json(link.log).optBoolean("post");
    }

    static void agree(Thing link, boolean on) {
        link.log = Place.put(Place.json(link.log), "post", on).toString();
    }

    static boolean usable(Thing link) {
        return agreed(link) && on(way(link));
    }

    // ---------------------------------------------------------------- Familie

    /** Ein Brief für den Postausgang. */
    static JSONObject mail(JSONObject data) {
        return Place.put(Place.put(new JSONObject(), "id", Pact.id(Vault.random(16))), "data", data);
    }

    /** Verschlossen, nur für die Organisation: der Ausgang und welche Dokumente schon da sind. */
    static byte[] pack(List<Thing> things, Thing link, List<JSONObject> out) throws GeneralSecurityException {
        JSONObject have = new JSONObject();
        for (Thing t : Life.of(things, Thing.LETTER)) if (Place.detail(t, "link").equals(link.id)) Place.put(have, Place.detail(t, "doc"), t.at);
        JSONObject gone = Place.json(link.log).optJSONObject("gone");
        if (gone != null) for (java.util.Iterator<String> i = gone.keys(); i.hasNext(); ) {
            String doc = i.next();
            Place.put(have, doc, Math.max(gone.optLong(doc), have.optLong(doc)));
        }
        JSONArray mail = new JSONArray();
        for (JSONObject o : out) mail.put(o);
        return Pact.give(Place.other(link), Place.keys(link), Place.put(Place.put(Place.put(new JSONObject(), "post", 1), "have", have), "mail", mail));
    }

    /** Von der Familie gelöscht: kommt nicht wieder, außer die Organisation ändert es. */
    static void hide(Thing link, Thing letter) {
        JSONObject o = Place.json(link.log), gone = o.optJSONObject("gone");
        if (gone == null || gone.length() > 200) gone = new JSONObject();
        link.log = Place.put(o, "gone", Place.put(gone, Place.detail(letter, "doc"), letter.at)).toString();
    }

    private static boolean hidden(Thing link, JSONObject paper) {
        JSONObject gone = Place.json(link.log).optJSONObject("gone");
        return gone != null && gone.optLong(paper.optString("doc"), -1) >= paper.optLong("at");
    }

    /** Eine Datei aus dem Ordner. null = nichts Neues. */
    static Thing fetched(List<Thing> things, Thing link, byte[] raw, long now) throws Pact.Wrong {
        JSONObject o = Pact.open(Place.keys(link), Place.other(link), raw);
        learn(link, o.optJSONObject("way"));
        for (Thing t : Life.of(things, Thing.LETTER)) if (Place.detail(t, "link").equals(link.id) && Place.detail(t, "doc").equals(o.optString("doc")) && t.at >= o.optLong("at")) return null;
        return hidden(link, o) ? null : Place.letter(things, link, o, now);
    }

    static final class News {
        /** Kennungen aus dem Ausgang: angekommen, nicht angenommen. */
        final List<String> got = new ArrayList<>(), refused = new ArrayList<>();
        final List<Thing> letters = new ArrayList<>();
        /** Die Organisation kennt diese Familie noch nicht. */
        boolean unknown, more;
    }

    static News unpack(List<Thing> things, Thing link, byte[] raw, long now) throws Pact.Wrong {
        JSONObject o = Pact.open(Place.keys(link), Place.other(link), raw);
        News n = new News();
        n.unknown = o.optBoolean("unknown");
        n.more = o.optBoolean("more");
        JSONArray got = o.optJSONArray("got"), no = o.optJSONArray("no"), letters = o.optJSONArray("letters");
        for (int i = 0; got != null && i < got.length(); i++) n.got.add(got.optString(i));
        for (int i = 0; no != null && i < no.length(); i++) n.refused.add(no.optString(i));
        learn(link, o.optJSONObject("way"));
        for (int i = 0; letters != null && i < letters.length() && i < LETTERS; i++) if (letters.optJSONObject(i) != null) n.letters.add(Place.letter(things, link, letters.optJSONObject(i), now));
        return n;
    }

    // ---------------------------------------------------------------- Organisation

    static final class Served {
        /** Für die Familie verschlossen, null = nichts zu sagen. */
        byte[] reply;
        final List<Place.Result> results = new ArrayList<>();
        /** Schlüssel der Familie und was sie nach dieser Antwort alles hat, für Post ohne neue Frage. */
        String family = "";
        JSONObject have = new JSONObject();
        /** Der Brief soll noch liegen bleiben, vielleicht kennt ein anderes Gerät im Team die Familie schon. */
        boolean wait;

        boolean changed() {
            for (Place.Result r : results) if (r.what <= Place.Result.BYE) return true;
            return false;
        }
    }

    /** Ein Brief einer Familie, über welchen Weg auch immer. answer = die Familie wartet auf Antwort. */
    static Served serve(List<Thing> things, byte[] raw, boolean answer, long now) throws Pact.Wrong {
        Thing org = Place.org(things);
        Pact.Gift g = Pact.take(Place.keys(org), raw);
        if (g.data.optInt("post") < 1) throw new Pact.Wrong();
        Served s = new Served();
        List<Thing> kids = new ArrayList<>();
        String pub = Place.text(g.family);
        // Der Schlüssel steht wörtlich in den Angaben, so muss nicht jedes Kind gelesen werden.
        for (Thing p : Life.of(things, Thing.PUPIL)) if (p.log.replace("\\/", "/").contains(pub)) kids.add(p);
        JSONObject back = Place.put(new JSONObject(), "way", way(org));
        if (kids.isEmpty()) {
            s.wait = true;
            Place.put(back, "unknown", true);
        } else {
            JSONArray mail = g.data.optJSONArray("mail"), got = new JSONArray(), no = new JSONArray();
            for (int i = 0; mail != null && i < mail.length() && i < LETTERS; i++) {
                JSONObject m = mail.optJSONObject(i), data = m == null ? null : m.optJSONObject("data");
                if (data == null) continue;
                Place.Result r = null;
                try {
                    s.results.add(r = Place.receive(things, g.family, data, now));
                } catch (Pact.Wrong e) {
                    // Dieser eine Brief ist unlesbar.
                }
                boolean open = r == null || r.what == Place.Result.UNKNOWN || r.what == Place.Result.LOCKED;
                s.wait |= open && r != null;
                (open ? no : got).put(m.optString("id"));
            }
            Place.put(Place.put(back, "got", got), "no", no);
            s.family = pub;
            if (g.data.optJSONObject("have") != null) s.have = g.data.optJSONObject("have");
            if (answer) letters(things, org, pub, s.have, back, now);
        }
        try {
            if (answer) s.reply = Pact.send(Place.keys(org), Collections.singletonList(g.family), back);
        } catch (GeneralSecurityException e) {
            throw new Pact.Wrong();
        }
        return s;
    }

    /** Neue Dokumente von sich aus schicken. have wächst dabei. null = nichts Neues. */
    static byte[] push(List<Thing> things, String family, JSONObject have, long now) throws GeneralSecurityException {
        Thing org = Place.org(things);
        JSONObject back = Place.put(new JSONObject(), "way", way(org));
        letters(things, org, family, have, back, now);
        return back.optJSONArray("letters").length() == 0 ? null : Pact.send(Place.keys(org), Collections.singletonList(Place.bytes(family)), back);
    }

    /** Was diese Familie noch nicht hat, Neues zuerst. have wächst um das, was mitgeht. */
    private static void letters(List<Thing> things, Thing org, String pub, JSONObject have, JSONObject back, long now) {
        List<Thing> kids = new ArrayList<>(), all = Life.of(things, Thing.SHEET);
        for (Thing p : Life.of(things, Thing.PUPIL)) if (Place.text(Place.family(p)).equals(pub)) kids.add(p);
        all.sort((x, y) -> Long.compare(y.at, x.at));
        JSONArray out = new JSONArray();
        int size = 0;
        for (Thing t : all) {
            if (t.at < now - KEEP || have.optLong(t.id, -1) >= t.at) continue;
            List<Thing> who = Place.among(kids, t);
            if (who.isEmpty()) continue;
            JSONObject o = Place.paper(org, t, who);
            size += o.toString().length();
            if (size > TEXT || out.length() == LETTERS) {
                Place.put(back, "more", true);
                break;
            }
            out.put(o);
            Place.put(have, t.id, t.at);
        }
        Place.put(back, "letters", out);
    }

    // ---------------------------------------------------------------- Ordner zum Abholen

    /** Ein Dateiname verrät nur Zufall, den Stand und einen von wenigen Stapeln. */
    static final class Stack {
        final Thing sheet;
        final List<byte[]> families;
        final List<Thing> who;

        Stack(Thing sheet, List<byte[]> families, List<Thing> who) {
            this.sheet = sheet;
            this.families = families;
            this.who = who;
        }
    }

    /** Welche Dateien im Ordner liegen sollen. Bei vielen Familien geteilt, damit niemand alles laden muss. */
    static Map<String, Stack> stacks(List<Thing> things, long now) {
        Thing org = Place.org(things);
        byte[] secret = Place.keys(org)[0];
        String way = way(org).toString();
        List<Thing> pupils = Place.pupils(things);
        Map<String, byte[]> keys = new HashMap<>();
        for (Thing p : pupils) keys.put(p.id, Place.family(p));
        Map<String, Stack> m = new LinkedHashMap<>();
        for (Thing t : Life.of(things, Thing.SHEET)) {
            if (t.at < now - KEEP) continue;
            Map<String, byte[]> families = new TreeMap<>();
            List<Thing> who = Place.among(pupils, t);
            for (Thing p : who) if (Pact.valid(keys.get(p.id))) families.put(Place.text(keys.get(p.id)), keys.get(p.id));
            int parts = 1;
            while (families.size() / parts > SHARD) parts *= 2;
            Map<Integer, Map<String, byte[]>> by = new TreeMap<>();
            for (Map.Entry<String, byte[]> f : families.entrySet()) by.computeIfAbsent(part(f.getValue(), parts), k -> new TreeMap<>()).put(f.getKey(), f.getValue());
            for (Map.Entry<Integer, Map<String, byte[]>> x : by.entrySet()) {
                // Ändern sich Text, Empfänger oder Wege, entsteht eine neue Datei. Ohne den Schlüssel sagt der Name nichts.
                String about = t.id + "\n" + t.content() + "\n" + way + "\n" + String.join(",", x.getValue().keySet());
                String name = "z1-" + Pact.id(Pact.join(secret, Pact.hash(about.getBytes(StandardCharsets.UTF_8)))) + "-" + parts + "-" + x.getKey();
                m.put(name, new Stack(t, new ArrayList<>(x.getValue().values()), families.size() == 1 ? who : Collections.emptyList()));
            }
        }
        return m;
    }

    static byte[] seal(List<Thing> things, Stack s) throws GeneralSecurityException {
        Thing org = Place.org(things);
        return Pact.send(Place.keys(org), s.families, Place.paper(org, s.sheet, s.who));
    }

    private static int part(byte[] pub, int parts) {
        byte[] h = Pact.hash(Pact.join("Stapel".getBytes(StandardCharsets.UTF_8), pub));
        return ((h[0] & 255) << 8 | h[1] & 255) & parts - 1;
    }

    /** Ob in dieser Datei etwas für diese Familie sein kann. */
    static boolean mine(String name, Thing link) {
        if (!stack(name)) return false;
        String[] s = name.split("-");
        int parts = Integer.parseInt(s[2]);
        return Integer.bitCount(parts) == 1 && Integer.parseInt(s[3]) == part(Place.keys(link)[1], parts);
    }

    static boolean stack(String name) {
        return name.matches("z1-[0-9a-f]{16}-[0-9]{1,4}-[0-9]{1,4}");
    }

    static String letter() {
        return "p1-" + Pact.id(Vault.random(16)) + Pact.id(Vault.random(16));
    }

    static boolean letter(String name) {
        return name.startsWith("p1-");
    }
}
