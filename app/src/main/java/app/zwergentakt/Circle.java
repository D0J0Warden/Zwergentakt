package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

/**
 * Inhalt einer gemeinsamen Datei: ein oder mehrere Kinder, die sich dieselben Personen teilen.
 * Mit einem Kind sieht sie aus wie bis Version 3.14. Erst ab dem zweiten bekommt sie eine höhere Nummer,
 * dann warten ältere Handys, statt das zweite Kind zu überschreiben.
 */
final class Circle {
    /** Platz des Kindes, mit dem die Datei angelegt wurde. */
    static final String FIRST = "0";
    private static final int VERSION = 6;

    private Circle() {}

    static String newSlot() {
        return Long.toHexString(new java.security.SecureRandom().nextLong());
    }

    /** Platz und Stand je Kind, leer bei einer gerade erst angelegten Datei. */
    static TreeMap<String, String> read(String text) throws JSONException {
        TreeMap<String, String> out = new TreeMap<>();
        if (text.trim().isEmpty()) return out;
        JSONObject o = new JSONObject(text);
        JSONObject kids = o.optJSONObject("kids");
        if (kids == null) {
            // Die Liste der Handys gehört zur Datei, nicht zum Kind.
            o.remove("phones");
            out.put(FIRST, o.toString());
            return out;
        }
        if (!o.optString("app").equals(Store.APP + Store.FAMILY)) throw new JSONException("Fremde Datei");
        if (o.getInt("version") > VERSION) throw new JSONException("Neuere Version");
        for (Iterator<String> i = kids.keys(); i.hasNext(); ) {
            String slot = i.next();
            out.put(slot, kids.getJSONObject(slot).toString());
        }
        return out;
    }

    static String write(TreeMap<String, String> kids) {
        if (kids.size() == 1 && kids.containsKey(FIRST)) return kids.get(FIRST);
        StringBuilder b = new StringBuilder("{\"app\":\"" + Store.APP + Store.FAMILY + "\",\"version\":" + VERSION + ",\"kids\":{");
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

    /** Ein Kind auf diesem Handy ohne gemeinsames Profil, das wohl dasselbe ist, sonst -1. Der gleiche Name zählt vor dem Geburtstag. */
    static int match(android.content.Context c, String kid) {
        JSONObject p = profile(kid);
        if (p == null) return -1;
        int birthday = -1;
        for (int id : Children.ids(c)) {
            if (Sync.active(c, id)) continue;
            Store s = new Store(c, id);
            if (!s.hasBirthDay) continue;
            if (!s.name.trim().isEmpty() && s.name.trim().equalsIgnoreCase(p.optString("name").trim())) return id;
            if (birthday < 0 && s.settings.birthDay == p.optLong("birthDay", SleepMath.NO_DAY)) birthday = id;
        }
        return birthday;
    }
}
