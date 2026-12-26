package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Die Kinder auf diesem Handy. Jedes hat eigene Einträge und auf Wunsch eine eigene gemeinsame Datei. */
final class Children {
    private Children() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("children", Context.MODE_PRIVATE);
    }

    /** Das erste Kind behält die Namen aus der Zeit, als es nur eines gab. */
    static String file(String base, int id) {
        return id == 0 ? base : base + "_" + id;
    }

    static int[] ids(Context c) {
        String[] p = prefs(c).getString("ids", "0").split(",");
        int[] ids = new int[p.length];
        for (int i = 0; i < p.length; i++) ids[i] = Integer.parseInt(p[i]);
        return ids;
    }

    static boolean several(Context c) {
        return ids(c).length > 1;
    }

    static int active(Context c) {
        int a = prefs(c).getInt("active", 0);
        for (int id : ids(c)) if (id == a) return a;
        return ids(c)[0];
    }

    static void select(Context c, int id) {
        prefs(c).edit().putInt("active", id).apply();
        Store.revision++;
    }

    static String name(Context c, int id) {
        String name = c.getSharedPreferences(file("schlummerzeit", id), Context.MODE_PRIVATE).getString("name", "");
        return name.isEmpty() ? T.t("Kind {0}", id + 1) : name;
    }

    private static void ids(Context c, java.util.List<String> ids) {
        prefs(c).edit().putString("ids", String.join(",", ids)).apply();
    }

    private static java.util.List<String> list(Context c) {
        java.util.List<String> l = new java.util.ArrayList<>();
        for (int id : ids(c)) l.add(id + "");
        return l;
    }

    /** Legt ein leeres Kind an und wählt es aus. */
    static int add(Context c) {
        int id = prefs(c).getInt("next", 1);
        prefs(c).edit().putInt("next", id + 1).apply();
        java.util.List<String> l = list(c);
        l.add(id + "");
        ids(c, l);
        select(c, id);
        return id;
    }

    /** Entfernt ein Kind samt Einträgen von diesem Handy. Das letzte bleibt immer. */
    static void remove(Context c, int id) {
        java.util.List<String> l = list(c);
        if (l.size() < 2) return;
        Sync.stop(c, id);
        Media.forget(c, id);
        l.remove(id + "");
        ids(c, l);
        SharedPreferences p = c.getSharedPreferences(file("schlummerzeit", id), Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        // In der Datei des ersten Kindes stehen auch die Angaben zum Handy.
        for (String k : p.getAll().keySet()) if (!java.util.Arrays.asList("timer", "volume", "loop", "youTubeApp", "tubeMusic", "soundAgain", "favorites", "home", "nightFields", "simple", "sleepNote", "phases", "lang", "letters", "lastSound", "videos", "tags", "me").contains(k)) e.remove(k);
        e.apply();
        select(c, active(c));
    }

    // ---------------------------------------------------------------- Sicherung

    /** Alle Kinder in einer Datei. Bei einem Kind sieht sie aus wie bisher. */
    static String backup(Context c) {
        int[] ids = ids(c);
        String first = new Store(c, ids[0]).backup();
        if (ids.length == 1) return first;
        try {
            JSONObject o = new JSONObject(first);
            JSONArray others = new JSONArray();
            for (int i = 1; i < ids.length; i++) others.put(new JSONObject(new Store(c, ids[i]).backup()));
            return o.put("others", others).toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Namen in einer Sicherung mit mehreren Kindern, sonst leer. */
    static boolean severalIn(String text) {
        try {
            return new JSONObject(text).has("others");
        } catch (JSONException e) {
            return false;
        }
    }

    /** Ersetzt das gewählte Kind oder, bei einer Sicherung mit mehreren, alle Kinder. Bei einem Fehler bleibt alles. */
    static void restore(Context c, String text) throws JSONException {
        JSONArray others = new JSONObject(text).optJSONArray("others");
        if (others == null) {
            new Store(c).restore(text);
            return;
        }
        Store.check(text);
        for (int i = 0; i < others.length(); i++) Store.check(others.getJSONObject(i).toString());
        int[] ids = ids(c);
        for (int i = 1; i < ids.length; i++) remove(c, ids[i]);
        new Store(c, ids[0]).restore(text);
        for (int i = 0; i < others.length(); i++) new Store(c, add(c)).restore(others.getJSONObject(i).toString());
        select(c, ids[0]);
    }
}
