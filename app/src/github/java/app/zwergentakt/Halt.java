package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Hält einzelne Funktionen an: die Datei release/schalter.json im Repository. Normalerweise steht darin nur {}.
 * Beispiel: {"mic": {"since": "6.0", "until": "6.0.1", "reason": {"de": "…", "en": "…"}}}. until ist die erste Version, in der alles wieder geht, und darf fehlen.
 */
final class Halt {
    private Halt() {}

    /** Prüft die Datei. Ein Fehler darin darf nichts abschalten. */
    static void check(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        for (java.util.Iterator<String> i = o.keys(); i.hasNext(); ) {
            JSONObject x = o.getJSONObject(i.next());
            Version.of(x.getString("since"));
            if (x.has("until")) Version.of(x.getString("until"));
            x.getJSONObject("reason").getString("de");
        }
    }

    /** Grund, wenn die Funktion in dieser Version angehalten ist, sonst leer. */
    static String reason(String text, String key, String mine, String language) {
        try {
            JSONObject x = new JSONObject(text).optJSONObject(key);
            if (x == null || Version.compare(mine, x.getString("since")) < 0 || x.has("until") && Version.compare(mine, x.getString("until")) >= 0) return "";
            JSONObject r = x.getJSONObject("reason");
            String s = r.optString(language, r.optString("en", r.getString("de"))).trim();
            return s.length() > 300 ? s.substring(0, 300) : s.isEmpty() ? r.getString("de") : s;
        } catch (Exception e) {
            return "";
        }
    }
}
