package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

/** Hinweis auf einen Notfall-Patch: die Datei release/notfall.json im Repository. Ohne schweren Fehler steht darin nur {}. */
final class Notice {
    /** Neue Version, älteste betroffene Version und Prüfsumme der APK. */
    final String version, since, sum;
    private final JSONObject reason;

    private Notice(JSONObject o) throws JSONException {
        version = Version.of(o.getString("version"));
        since = Version.of(o.getString("since"));
        sum = o.getString("sha256");
        if (!sum.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("sha256");
        reason = o.getJSONObject("reason");
        reason.getString("de");
    }

    /** null = gerade kein Notfall. */
    static Notice of(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        return o.length() == 0 ? null : new Notice(o);
    }

    /** Betroffen sind nur Versionen ab der genannten und vor der neuen. */
    boolean hits(String mine) {
        try {
            return Version.compare(mine, since) >= 0 && Version.compare(mine, version) < 0;
        } catch (IllegalArgumentException e) {
            // Unbekannte Schreibweise auf einem anderen Handy.
            return false;
        }
    }

    /** Grund in der Sprache der App, sonst Englisch, sonst Deutsch. */
    String reason(String language) {
        String s = reason.optString(language, reason.optString("en", reason.optString("de")));
        return s.length() > 400 ? s.substring(0, 400) : s;
    }
}
