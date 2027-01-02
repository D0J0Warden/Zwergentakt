package app.zwergentakt;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Papierkorb: Gelöschtes bleibt 30 Tage auf diesem Handy, je Kind oder Familie eine kleine Datei. In die gemeinsame Datei kommt davon nichts. */
final class Trash {
    static final int DAYS = 30;
    /** Bei mehr fallen die ältesten heraus. */
    private static final int MOST = 500;
    static final String SLEEPS = "sleeps", EVENTS = "events", DATES = "appointments", STOCK = "stock", THINGS = "things";
    /** Angaben über fremde Kinder sind sofort weg, wenn eine Organisation sie löscht. Dazu Verwaltung der Familie und Stimmen. Das löscht die App oft von selbst, zurückholen ergäbe keinen Sinn. */
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList(Thing.VOTE, Thing.ROLE, Thing.RIGHTS, Thing.HOME, Thing.PERSON, Thing.KEY, Thing.CARE, Thing.ECHO, Thing.SETUP, Thing.CHECK, Thing.FIRST, Thing.LAND,
            Thing.ORG, Thing.GROUP, Thing.PUPIL, Thing.SHEET, Thing.REPLY, Thing.LINK, Thing.RETURN, Thing.ASK));

    private Trash() {}

    private static File file(Context c, int id) {
        return new File(c.getFilesDir(), "papierkorb/" + id + ".json");
    }

    /** Die neuesten zuletzt. Jeder Eintrag: s = Bereich, o = Inhalt, id, t = wann gelöscht. */
    static synchronized JSONArray read(Context c, int id) {
        File f = file(c, id);
        JSONArray out = new JSONArray();
        if (!f.exists()) return out;
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            Media.pipe(in, b);
            JSONArray all = new JSONArray(b.toString("UTF-8"));
            long from = System.currentTimeMillis() - DAYS * SleepMath.DAY;
            for (int i = 0; i < all.length(); i++) if (all.getJSONObject(i).getLong("t") > from) out.put(all.get(i));
        } catch (IOException | JSONException e) {
            // Eine beschädigte Datei darf die App nicht aufhalten.
        }
        return out;
    }

    private static void write(Context c, int id, JSONArray all) {
        File f = file(c, id);
        if (all.length() == 0) {
            f.delete();
            return;
        }
        f.getParentFile().mkdirs();
        File part = new File(f.getPath() + ".neu");
        try {
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(all.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            part.renameTo(f);
        } catch (IOException e) {
            // Kein Platz mehr: Dann bleibt der Papierkorb, wie er war.
        }
    }

    /** Ein Eintrag im Format der Ablage, null = gehört nicht hinein. */
    static JSONObject entry(String section, Object o) throws JSONException {
        String id = o instanceof JSONArray ? ((JSONArray) o).optString(3) : ((JSONObject) o).optString("id");
        // Ein aufgehobenes Häkchen ist nichts Verlorenes.
        if (section.equals(EVENTS) && Done.marked(((JSONObject) o).optString("note"))) return null;
        if (id.isEmpty() || section.equals(THINGS) && SKIP.contains(((JSONObject) o).optString("kind"))) return null;
        return new JSONObject().put("s", section).put("id", id).put("t", System.currentTimeMillis()).put("o", o);
    }

    static synchronized void add(Context c, int id, List<JSONObject> list) {
        if (list.isEmpty()) return;
        try {
            JSONArray old = read(c, id), all = new JSONArray();
            Set<String> fresh = new HashSet<>();
            for (JSONObject x : list) fresh.add(x.getString("id"));
            int skip = Math.max(0, old.length() + list.size() - MOST);
            for (int i = skip; i < old.length(); i++) if (!fresh.contains(old.getJSONObject(i).getString("id"))) all.put(old.get(i));
            for (JSONObject x : list) all.put(x);
            write(c, id, all);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nimmt einen Eintrag heraus, item == null leert alles. */
    static synchronized void drop(Context c, int id, String item) {
        JSONArray all = new JSONArray();
        if (item != null) {
            JSONArray old = read(c, id);
            for (int i = 0; i < old.length(); i++) if (!old.optJSONObject(i).optString("id").equals(item)) all.put(old.optJSONObject(i));
        }
        write(c, id, all);
    }

    /** Nimmt heraus, was zutrifft. Gefragt wird mit dem Inhalt, Schlaf hat dabei keinen. */
    static synchronized void drop(Context c, int id, java.util.function.Predicate<JSONObject> gone) {
        JSONArray old = read(c, id), all = new JSONArray();
        for (int i = 0; i < old.length(); i++) {
            JSONObject o = old.optJSONObject(i).optJSONObject("o");
            if (o == null || !gone.test(o)) all.put(old.optJSONObject(i));
        }
        write(c, id, all);
    }

    /** Deren Fotos und Aufnahmen bleiben so lange liegen. */
    static Set<String> ids(Context c, int id) {
        Set<String> out = new HashSet<>();
        JSONArray all = read(c, id);
        for (int i = 0; i < all.length(); i++) out.add(all.optJSONObject(i).optString("id"));
        return out;
    }

    static void forget(Context c, int id) {
        file(c, id).delete();
    }
}
