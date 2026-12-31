package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Betreuung ganz ohne Datei: Übergabe und Rückgabe als verschlüsselte QR-Codes von Bildschirm zu Kamera, siehe Hand und Pact.
 * Betreuung zeigt einmal ihren Schlüssel (K), Eltern zeigen die Übergabe (B), am Ende zeigt die Betreuung die Rückgabe (R).
 * Die Schlüssel der Eltern stehen beim Eintrag der Betreuung in der Familie, damit auch der andere Elternteil die Rückgabe lesen kann.
 */
final class Baton {
    static final char KEY = 'K', GIVE = 'B', BACK = 'R';
    private static final int MOST = 16_000_000, KIDS = 20;
    /** Zeilen im Eintrag: Weg, Schlüssel der anderen Seite, eigenes Paar, Plätze der Kinder, Kennung und Beginn der Übergabe. */
    private static final String WAY = "way", TO = "to", PRIVATE = "priv", PUBLIC = "pub", SLOTS = "slots", TURN = "turn", SINCE = "since";

    private Baton() {}

    /** Ob diese Betreuung nur mit QR-Codes läuft. */
    static boolean is(Thing t) {
        return t != null && Hand.line(t, WAY).equals("qr");
    }

    static void start(Thing t) {
        Hand.line(t, WAY, "qr");
    }

    /** Der Schlüssel der anderen Seite, leer = noch nicht verbunden. */
    static byte[] to(Thing t) {
        return Place.bytes(Hand.line(t, TO));
    }

    static boolean ready(Thing t) {
        return Pact.valid(to(t));
    }

    static void connect(Thing t, byte[] pub) {
        Hand.line(t, TO, Place.text(pub));
    }

    /** Kennung der laufenden Übergabe. Eine ältere Rückgabe beendet damit keine neue. */
    static String turn(Thing t) {
        return Hand.line(t, TURN);
    }

    static void turn(Thing t, String turn) {
        Hand.line(t, TURN, turn);
    }

    /** Seit wann die Kinder bei der Betreuung sind, für den Umfang der Rückgabe. 0 = unbekannt, dann kommt alles zurück. */
    static long since(Thing t) {
        String s = Hand.line(t, SINCE);
        return s.matches("\\d{1,15}") ? Long.parseLong(s) : 0;
    }

    static void since(Thing t, long at) {
        Hand.line(t, SINCE, at + "");
    }

    static byte[][] keys(Thing t) {
        return new byte[][] {Place.bytes(Hand.line(t, PRIVATE)), Place.bytes(Hand.line(t, PUBLIC))};
    }

    static boolean own(Thing t) {
        byte[][] k = keys(t);
        return k[0].length > 0 && k[1].length > 0;
    }

    /** Fehlt das Paar, zum Beispiel nach dem Einlesen einer lesbaren Kopie, entsteht ein neues. */
    private static byte[][] pair(Thing t) throws GeneralSecurityException {
        if (!own(t)) {
            byte[][] k = Curve.pair();
            Hand.line(t, PRIVATE, Place.text(k[0]));
            Hand.line(t, PUBLIC, Place.text(k[1]));
        }
        return keys(t);
    }

    /** In einer lesbaren Kopie steht kein geheimer Schlüssel. */
    static String open(String log) {
        StringBuilder b = new StringBuilder();
        for (String s : log.split("\n")) if (!s.startsWith(PRIVATE + "=") && !s.startsWith(PUBLIC + "=")) b.append(b.length() == 0 ? "" : "\n").append(s);
        return b.toString();
    }

    /** Platz in der Übergabe und Plätze desselben Kindes in den Familien. */
    static Map<String, String> slots(Thing t) {
        Map<String, String> m = new TreeMap<>();
        for (String s : Hand.line(t, SLOTS).split(",")) {
            int i = s.indexOf(':');
            if (i > 0) m.merge(s.substring(0, i), s.substring(i + 1), (a, b) -> a + "|" + b);
        }
        return m;
    }

    static void slots(Thing t, Map<String, String> slots) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : slots.entrySet()) b.append(b.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue());
        Hand.line(t, SLOTS, b.toString());
    }

    // ---------------------------------------------------------------- Übergabe

    static final class Load {
        /** Schlüssel der Seite, von der es kommt. */
        final byte[] from;
        final String id, turn, who, parents, names, areas;
        final Map<String, String> kids = new TreeMap<>();

        private Load(Pact.Gift g) throws JSONException, Pact.Wrong {
            from = g.family;
            id = g.data.getString("id");
            turn = g.data.getString("turn");
            who = Pact.clean(g.data.optString("who"), 60).replace('\n', ' ');
            parents = Pact.clean(g.data.optString("parents"), 60).replace('\n', ' ');
            names = Pact.clean(g.data.optString("names"), 300).replace('\n', ' ');
            areas = g.data.optString("areas");
            JSONObject k = g.data.getJSONObject("kids");
            for (Iterator<String> i = k.keys(); i.hasNext(); ) {
                String slot = i.next();
                if (!slot.matches("[0-9A-Za-z-]{1,40}")) throw new Pact.Wrong();
                kids.put(slot, k.getJSONObject(slot).toString());
            }
            if (!id.matches("care-[0-9A-Za-z-]{1,40}") || !turn.matches("[0-9a-f]{1,32}") || kids.isEmpty() || kids.size() > KIDS) throw new Pact.Wrong();
        }
    }

    private static JSONObject pack(Thing t, Map<String, String> kids) throws JSONException {
        JSONObject k = new JSONObject();
        for (Map.Entry<String, String> e : kids.entrySet()) k.put(e.getKey(), new JSONObject(e.getValue()));
        return new JSONObject().put("id", t.id).put("turn", turn(t)).put("kids", k);
    }

    /** Für die Betreuung. Nur ihr Handy kann es öffnen. */
    static byte[] give(Thing t, Map<String, String> kids) throws GeneralSecurityException {
        try {
            return Pact.give(to(t), pair(t), pack(t, kids).put("who", t.title).put("parents", t.text).put("names", Hand.kids(t)).put("areas", String.join(",", Hand.areas(t))));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Zurück an die Eltern. t ist der Eintrag auf dem Handy der Betreuung. */
    static byte[] back(Thing t, byte[][] mine, Map<String, String> kids) throws GeneralSecurityException {
        try {
            return Pact.give(to(t), mine, pack(t, kids));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Load read(byte[][] mine, byte[] raw) throws Pact.Wrong {
        try {
            return new Load(Pact.take(mine, raw, MOST));
        } catch (JSONException e) {
            throw new Pact.Wrong();
        }
    }

    /** Die Rückgabe zu dieser Betreuung, null = gehört nicht dazu. */
    static Load read(Thing t, byte[] raw) {
        if (!is(t) || !own(t) || !ready(t)) return null;
        try {
            Load l = read(keys(t), raw);
            return l.id.equals(t.id) && java.util.Arrays.equals(l.from, to(t)) ? l : null;
        } catch (Pact.Wrong e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- Klein genug für einen Code

    /** Zeichen einer kurzen Kennung nach der Tilde. */
    private static final int SHORT = 6;

    /**
     * Macht den Auszug für die Betreuung kleiner. Auf ihrem Handy genügen kurze Kennungen und Änderungszeiten auf die Minute, abgerundet, damit jede neue Änderung gewinnt.
     * ids: alle Kennungen bei den Eltern, damit eine kurze eindeutig bleibt. from: Älteres Erledigtes und Gelöschtes fällt weg.
     */
    static String slim(String text, java.util.Set<String> ids, long from) throws JSONException {
        return slim(text, ids, from, from, false);
    }

    /** Gekürzt, damit ein Code genügt: Schlaf und Tagebuch erst ab since, Krankheit und Medikamente bleiben ganz. core: ohne Gewohnheiten, Sterne, Packliste und Kacheln. */
    static String slim(String text, java.util.Set<String> ids, long from, long since, boolean core) throws JSONException {
        Map<String, Integer> many = new java.util.HashMap<>();
        for (String id : ids) if (id.length() > SHORT) many.merge(id.substring(0, SHORT), 1, Integer::sum);
        JSONObject o = new JSONObject(text);
        List<JSONArray> sleeps = new ArrayList<>();
        JSONArray s = o.getJSONArray("sleeps");
        for (int i = 0; i < s.length(); i++) {
            JSONArray x = s.getJSONArray(i);
            if (x.getLong(1) == 0 || x.getLong(1) >= since) sleeps.add(x.put(3, brief(x.getString(3), many)).put(4, floor(x.getLong(4))));
        }
        sleeps.sort((a, b) -> Long.compare(a.optLong(0), b.optLong(0)));
        List<JSONObject> events = rows(o.getJSONArray("events"), "type"), things = rows(o.getJSONArray("things"), "kind");
        events.removeIf(x -> x.optLong("at") < since && !Hand.sick(x.optInt("type")));
        for (JSONObject x : events) x.put("id", brief(x.getString("id"), many)).put("mod", floor(x.getLong("mod")));
        for (java.util.Iterator<JSONObject> i = things.iterator(); i.hasNext(); ) {
            JSONObject x = i.next();
            Thing t = new Thing();
            t.kind = x.getString("kind");
            t.at = x.getLong("at");
            t.count = x.optInt("count");
            if (Hand.past(t, since) || core && Hand.spare(t.kind)) i.remove();
            // Auf andere Arten beziehen sich Einträge mit ihrer Kennung, zum Beispiel Häkchen auf die Gewohnheit.
            else x.put("id", t.kind.equals(Thing.POTTY) || t.kind.equals(Thing.MEAL) || t.kind.equals(Thing.TASK) ? brief(x.getString("id"), many) : x.getString("id")).put("mod", floor(x.getLong("mod")));
        }
        JSONObject gone = o.getJSONObject("gone"), left = new JSONObject();
        for (Iterator<String> i = gone.keys(); i.hasNext(); ) {
            String id = i.next();
            if (gone.getLong(id) >= from) left.put(brief(id, many), gone.getLong(id));
        }
        return o.put("sleeps", new JSONArray(sleeps)).put("events", new JSONArray(events)).put("things", new JSONArray(things)).put("gone", left).toString();
    }

    private static long floor(long at) {
        return at / 60_000 * 60_000;
    }

    /** Gleiches nebeneinander packt sich kleiner. */
    private static List<JSONObject> rows(JSONArray a, String kind) throws JSONException {
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.getJSONObject(i));
        l.sort((x, y) -> {
            int c = x.optString(kind).compareTo(y.optString(kind));
            return c != 0 ? c : Long.compare(x.optLong("at"), y.optLong("at"));
        });
        return l;
    }

    private static String brief(String id, Map<String, Integer> many) {
        return id.matches("[0-9a-f]{12,16}") && many.getOrDefault(id.substring(0, SHORT), 0) <= 1 ? "~" + id.substring(0, SHORT) : id;
    }

    /** Setzt für kurze Kennungen wieder die ganzen ein, soweit dieses Gerät sie kennt. */
    static String widen(String text, java.util.Set<String> ids) throws JSONException {
        Map<String, String> full = new java.util.HashMap<>();
        for (String id : ids) if (id.matches("[0-9a-f]{12,16}")) full.merge("~" + id.substring(0, SHORT), id, (a, b) -> "");
        JSONObject o = new JSONObject(text);
        JSONArray s = o.getJSONArray("sleeps");
        for (int i = 0; i < s.length(); i++) s.getJSONArray(i).put(3, whole(s.getJSONArray(i).getString(3), full));
        for (String part : new String[] {"events", "things"}) {
            JSONArray a = o.getJSONArray(part);
            for (int i = 0; i < a.length(); i++) a.getJSONObject(i).put("id", whole(a.getJSONObject(i).getString("id"), full));
        }
        JSONObject gone = o.getJSONObject("gone"), left = new JSONObject();
        for (Iterator<String> i = gone.keys(); i.hasNext(); ) {
            String id = i.next();
            left.put(whole(id, full), gone.getLong(id));
        }
        return o.put("gone", left).toString();
    }

    private static String whole(String id, Map<String, String> full) {
        String f = full.getOrDefault(id, "");
        return f.isEmpty() ? id : f;
    }

    static String fresh() {
        return Long.toHexString(new java.security.SecureRandom().nextLong());
    }
}
