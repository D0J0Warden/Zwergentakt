package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

/**
 * Inhalt einer gemeinsamen Datei: eine Familie mit ihren Kindern.
 * Bis Version 4.1 standen darin nur die Kinder, was zur Familie gehört, lag beim ersten. Ältere Handys lassen die neue Datei in Ruhe und bitten um ein Update.
 */
final class Circle {
    /** Platz des Kindes, mit dem die Datei früher angelegt wurde. */
    static final String FIRST = "0";
    private static final int VERSION = 7;

    /** Platz und Stand je Kind. */
    final TreeMap<String, String> kids = new TreeMap<>();
    /** Pinnwand, Personen und alles andere der Familie, leer in Dateien bis Version 4.1. */
    String home = "";

    static String newSlot() {
        return Long.toHexString(new java.security.SecureRandom().nextLong());
    }

    /** Leer bei einer gerade erst angelegten Datei. */
    static Circle read(String text) throws JSONException {
        Circle out = new Circle();
        if (text.trim().isEmpty()) return out;
        JSONObject o = new JSONObject(text);
        JSONObject kids = o.optJSONObject("kids"), home = o.optJSONObject("home");
        if (kids == null) {
            // Die Liste der Handys gehört zur Datei, nicht zum Kind.
            o.remove("phones");
            out.kids.put(FIRST, o.toString());
            return out;
        }
        if (!o.optString("app").equals(Store.APP + Store.FAMILY)) throw new JSONException("Fremde Datei");
        if (o.getInt("version") > VERSION) throw new JSONException("Neuere Version");
        for (Iterator<String> i = kids.keys(); i.hasNext(); ) {
            String slot = i.next();
            out.kids.put(slot, kids.getJSONObject(slot).toString());
        }
        if (home != null) out.home = home.toString();
        return out;
    }

    String write() {
        StringBuilder b = new StringBuilder("{\"app\":\"" + Store.APP + Store.FAMILY + "\",\"version\":" + VERSION + ",\"home\":" + home + ",\"kids\":{");
        String comma = "";
        for (Map.Entry<String, String> k : kids.entrySet()) {
            b.append(comma).append(JSONObject.quote(k.getKey())).append(':').append(k.getValue());
            comma = ",";
        }
        return b.append("}}").toString();
    }

    static String name(String kid) {
        JSONObject p = profile(kid);
        return p == null ? "" : p.optString("name");
    }

    private static JSONObject profile(String kid) {
        try {
            return new JSONObject(kid).optJSONObject("profile");
        } catch (JSONException e) {
            return null;
        }
    }

    /** Ein Kind auf diesem Handy, das nicht zu dieser Familie gehört und wohl dasselbe ist, sonst -1. Der gleiche Name zählt vor dem Geburtstag. */
    static int match(android.content.Context c, int home, String kid) {
        JSONObject p = profile(kid);
        if (p == null) return -1;
        int birthday = -1;
        for (int id : Children.ids(c)) {
            if (!Homes.slot(c, home, id).isEmpty()) continue;
            Store s = new Store(c, id);
            if (!s.hasBirthDay) continue;
            if (!s.name.trim().isEmpty() && s.name.trim().equalsIgnoreCase(p.optString("name").trim())) return id;
            if (birthday < 0 && s.settings.birthDay == p.optLong("birthDay", SleepMath.NO_DAY)) birthday = id;
        }
        return birthday;
    }

    /** Dasselbe Kind aus einer gemeinsamen Familie auf diesem Handy, sonst -1. Name und Geburtstag müssen stimmen, weil hier niemand gefragt wird. */
    static int same(android.content.Context c, int home, String kid) {
        JSONObject p = profile(kid);
        if (p == null || p.optString("name").trim().isEmpty()) return -1;
        for (int id : Children.ids(c)) {
            boolean shared = false;
            for (int f : Homes.of(c, id)) shared |= Sync.active(c, f);
            if (!shared || !Homes.slot(c, home, id).isEmpty()) continue;
            Store s = new Store(c, id);
            if (s.hasBirthDay && s.name.trim().equalsIgnoreCase(p.optString("name").trim()) && s.settings.birthDay == p.optLong("birthDay", SleepMath.NO_DAY)) return id;
        }
        return -1;
    }
}
