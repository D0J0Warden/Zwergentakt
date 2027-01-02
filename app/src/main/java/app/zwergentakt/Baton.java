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
 * Jeder Code gilt eine Stunde und nur einmal. Mit jeder Rückgabe bekommt die Betreuung ein neues Schlüsselpaar, das alte verschwindet: Ein abfotografierter Code lässt sich danach auch mit ihrem Handy nicht mehr öffnen.
 * Die Schlüssel der Eltern stehen beim Eintrag der Betreuung in der Familie, damit auch der andere Elternteil die Rückgabe lesen kann.
 */
final class Baton {
    static final char KEY = 'K', GIVE = 'B', BACK = 'R';
    private static final int MOST = 16_000_000, KIDS = 20;
    /** Zeilen im Eintrag: Weg, Schlüssel der anderen Seite, eigenes Paar, Plätze der Kinder, Kennung und Beginn der Übergabe. */
    private static final String WAY = "way", TO = "to", PRIVATE = "priv", PUBLIC = "pub", SLOTS = "slots", TURN = "turn", SINCE = "since",
            NEXT_PRIVATE = "npriv", NEXT_PUBLIC = "npub", WAS = "was", DONE = "done", MISSED = "missed", ROLLS = "rolls";
    /** So lange gilt ein Code, und so weit dürfen die Uhren zweier Handys auseinandergehen. */
    static final long VALID = 60 * 60_000, SKEW = 10 * 60_000;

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

    /** Beginnt eine neue Übergabe. Eine frühere ohne Rückgabe bleibt gemerkt, deren Einträge dürfen noch einmal kommen. */
    static void begin(Thing t) {
        String old = turn(t);
        if (!old.isEmpty() && !old.equals(Hand.line(t, DONE))) {
            List<String> l = missed(t);
            l.remove(old);
            l.add(old);
            Hand.line(t, MISSED, String.join(",", l.subList(Math.max(0, l.size() - 5), l.size())));
        }
        turn(t, fresh());
    }

    private static List<String> missed(Thing t) {
        List<String> l = new ArrayList<>(java.util.Arrays.asList(Hand.line(t, MISSED).split(",")));
        l.removeIf(String::isEmpty);
        return l;
    }

    /** Ob die Eltern auf diese Rückgabe noch warten. Nach dem Einlesen ist Schluss, sonst könnte das andere Handy jederzeit weiterschreiben. */
    static boolean awaited(Thing t, Load l) {
        return l.turn.equals(turn(t)) && !l.turn.equals(Hand.line(t, DONE)) || missed(t).contains(l.turn);
    }

    /** Die Rückgabe ist eingelesen: Sie gilt kein zweites Mal, und die nächste Übergabe geht an das neue Paar der Betreuung. */
    static void redeem(Thing t, Load l) {
        List<String> m = missed(t);
        if (m.remove(l.turn)) Hand.line(t, MISSED, String.join(",", m));
        if (l.turn.equals(turn(t))) Hand.line(t, DONE, l.turn);
        if (Pact.valid(l.next) && java.util.Arrays.equals(l.from, to(t))) {
            Hand.line(t, WAS, Hand.line(t, TO));
            connect(t, l.next);
        }
    }

    /** Nimmt vom Eintrag des anderen Elternteils, was sich durch dessen Übergabe oder Rückgabe geändert hat. */
    static void follow(Thing t, Thing other) {
        for (String k : new String[] {TO, WAS, TURN, DONE, MISSED}) if (!Hand.line(other, k).isEmpty() || k.equals(MISSED) && !Hand.line(t, k).isEmpty()) Hand.line(t, k, Hand.line(other, k));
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

    /** Auf dem Handy der Betreuung: mit diesem Paar hat sich die Übergabe geöffnet, alle anderen verschwinden. */
    static void own(Thing t, byte[][] pair, boolean rolls) {
        Hand.line(t, PRIVATE, Place.text(pair[0]));
        Hand.line(t, PUBLIC, Place.text(pair[1]));
        Hand.line(t, NEXT_PRIVATE, "");
        Hand.line(t, NEXT_PUBLIC, "");
        Hand.line(t, ROLLS, rolls ? "1" : "");
    }

    private static byte[][] next(Thing t) {
        return new byte[][] {Place.bytes(Hand.line(t, NEXT_PRIVATE)), Place.bytes(Hand.line(t, NEXT_PUBLIC))};
    }

    /** Alle Paare, die auf dem Handy der Betreuung gerade gelten. */
    static List<byte[][]> pairs(Thing t) {
        List<byte[][]> l = new ArrayList<>();
        if (own(t)) l.add(keys(t));
        if (Pact.valid(next(t)[1])) l.add(next(t));
        return l;
    }

    /** Die Eltern haben die Rückgabe: Der Schlüssel, mit dem sich die Übergabe öffnen ließ, ist danach weg. */
    static void forget(Thing t) {
        if (Hand.line(t, ROLLS).equals("1") && Pact.valid(next(t)[1])) own(t, next(t), true);
    }

    /** In einer lesbaren Kopie steht kein geheimer Schlüssel. */
    static String open(String log) {
        StringBuilder b = new StringBuilder();
        for (String s : log.split("\n")) if (!s.startsWith(PRIVATE + "=") && !s.startsWith(PUBLIC + "=") && !s.startsWith(NEXT_PRIVATE + "=") && !s.startsWith(NEXT_PUBLIC + "=")) b.append(b.length() == 0 ? "" : "\n").append(s);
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
        /** Nächster Schlüssel der Betreuung, leer = keiner. */
        final byte[] next;
        /** Wann der Code entstand und bis wann er gilt, 0 = aus einer App, die das noch nicht kennt. */
        final long at, until;
        final String id, turn, who, parents, names, areas;
        final Map<String, String> kids = new TreeMap<>();

        private Load(Pact.Gift g) throws JSONException, Pact.Wrong {
            from = g.family;
            next = Place.bytes(g.data.optString("next"));
            at = g.data.optLong("at");
            until = g.data.optLong("until");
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

        /** Ohne Zeit von einer älteren App, sonst nur im eigenen Zeitraum. Die Zeit ist mitverschlüsselt und lässt sich nicht ändern. */
        boolean fresh(long now) {
            return at > 0 && until - at <= VALID && now >= at - SKEW && now <= until + SKEW;
        }
    }

    private static JSONObject pack(Thing t, Map<String, String> kids, long at) throws JSONException {
        JSONObject k = new JSONObject();
        for (Map.Entry<String, String> e : kids.entrySet()) k.put(e.getKey(), new JSONObject(e.getValue()));
        return new JSONObject().put("id", t.id).put("turn", turn(t)).put("kids", k).put("at", at).put("until", at + VALID);
    }

    /** Für die Betreuung. Nur ihr Handy kann es öffnen. */
    static byte[] give(Thing t, Map<String, String> kids, long at) throws GeneralSecurityException {
        try {
            return Pact.give(to(t), pair(t), pack(t, kids, at).put("who", t.title).put("parents", t.text).put("names", Hand.kids(t)).put("areas", String.join(",", Hand.areas(t))));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Zurück an die Eltern. t ist der Eintrag auf dem Handy der Betreuung. */
    static byte[] back(Thing t, byte[][] mine, Map<String, String> kids, long at) throws GeneralSecurityException {
        try {
            JSONObject o = pack(t, kids, at);
            if (Hand.line(t, ROLLS).equals("1")) {
                if (!Pact.valid(next(t)[1])) {
                    byte[][] k = Curve.pair();
                    Hand.line(t, NEXT_PRIVATE, Place.text(k[0]));
                    Hand.line(t, NEXT_PUBLIC, Place.text(k[1]));
                }
                o.put("next", Place.text(next(t)[1]));
            }
            return Pact.give(to(t), mine, o);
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
            return l.id.equals(t.id) && (java.util.Arrays.equals(l.from, to(t)) || java.util.Arrays.equals(l.from, Place.bytes(Hand.line(t, WAS)))) ? l : null;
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
