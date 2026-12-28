package app.zwergentakt;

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
        String name = c.getSharedPreferences(file("zwergentakt", id), Context.MODE_PRIVATE).getString("name", "");
        return name.isEmpty() ? T.t("Kind {0}", id + 1) : name;
    }

    // ---------------------------------------------------------------- Profilname

    static final int LENGTH = 24;
    /** Je Profilname eine Farbe. Sie bleibt, auch wenn andere Kinder dazukommen oder wegfallen. */
    private static final int[] COLORS = {0xFF5CCFB8, 0xFF7DB8FF, 0xFFFFD166, 0xFFC9B3FF, 0xFFFF9EC4};

    /** Freiwilliger Name des Profils, zum Beispiel „Bei Papa“. Nur auf diesem Handy. */
    static String group(Context c, int id) {
        return prefs(c).getString("group_" + id, "");
    }

    static void group(Context c, int id, String name) {
        String s = name.replaceAll("\\s+", " ").trim();
        if (s.codePointCount(0, s.length()) > LENGTH) s = s.substring(0, s.offsetByCodePoints(0, LENGTH)).trim();
        SharedPreferences.Editor e = prefs(c).edit();
        if (s.isEmpty()) e.remove("group_" + id).remove("tint_" + id);
        else if (!s.equals(group(c, id))) e.putString("group_" + id, s).putInt("tint_" + id, tint(c, id, s));
        e.apply();
    }

    /** Dieselbe Farbe wie andere Kinder mit diesem Namen, sonst die erste freie. */
    private static int tint(Context c, int child, String name) {
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (int id : ids(c)) {
            if (id == child || group(c, id).isEmpty()) continue;
            int i = prefs(c).getInt("tint_" + id, 0);
            if (group(c, id).equals(name)) return i;
            used.add(i);
        }
        for (int i = 0; i < COLORS.length; i++) if (!used.contains(i)) return i;
        return used.size() % COLORS.length;
    }

    static java.util.List<String> groups(Context c) {
        java.util.Set<String> all = new java.util.LinkedHashSet<>();
        for (int id : ids(c)) if (!group(c, id).isEmpty()) all.add(group(c, id));
        return new java.util.ArrayList<>(all);
    }

    /** 0 ohne Profilnamen. */
    static int color(Context c, int id) {
        return group(c, id).isEmpty() ? 0 : COLORS[prefs(c).getInt("tint_" + id, 0) % COLORS.length];
    }

    private static JSONObject backup(Context c, int id) throws JSONException {
        JSONObject o = new JSONObject(new Store(c, id).backup());
        return group(c, id).isEmpty() ? o : o.put("group", group(c, id));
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
        int id = append(c);
        select(c, id);
        return id;
    }

    /** Legt ein leeres Kind an, das gewählte bleibt. */
    static int append(Context c) {
        int id = prefs(c).getInt("next", 1);
        prefs(c).edit().putInt("next", id + 1).apply();
        java.util.List<String> l = list(c);
        l.add(id + "");
        ids(c, l);
        return id;
    }

    /** Entfernt ein Kind samt Einträgen von diesem Handy. Das letzte bleibt immer. */
    static void remove(Context c, int id) {
        java.util.List<String> l = list(c);
        if (l.size() < 2) return;
        Sync.stop(c, id);
        Media.forget(c, id);
        group(c, id, "");
        l.remove(id + "");
        ids(c, l);
        SharedPreferences p = c.getSharedPreferences(file("zwergentakt", id), Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        // In der Datei des ersten Kindes stehen auch die Angaben zum Handy.
        for (String k : p.getAll().keySet()) if (!java.util.Arrays.asList("timer", "volume", "loop", "youTubeApp", "tubeMusic", "soundAgain", "favorites", "home", "nightFields", "simple", "autoMenu", "diary", "shown", "hidden", "allAges", "track", "sleepNote", "watch", "phases", "deepNote", "asks", "asksOff", "moodAsks", "moodOff", "lang", "letters", "lastSound", "videos", "tags", "me").contains(k)) e.remove(k);
        e.apply();
        select(c, active(c));
    }

    // ---------------------------------------------------------------- Sicherung

    /** Einstellungen dieses Handys: Ablage, Schlüssel und ein Wert der erlaubten Art. */
    private static final Object[][] PHONE = {
            {"zwergentakt", "timer", 0}, {"zwergentakt", "volume", 0}, {"zwergentakt", "loop", true}, {"zwergentakt", "youTubeApp", true}, {"zwergentakt", "tubeMusic", true},
            {"zwergentakt", "soundAgain", true}, {"zwergentakt", "favorites", ""}, {"zwergentakt", "home", ""}, {"zwergentakt", "nightFields", ""}, {"zwergentakt", "simple", true}, {"zwergentakt", "autoMenu", true}, {"zwergentakt", "diary", ""}, {"zwergentakt", "shown", ""}, {"zwergentakt", "hidden", ""}, {"zwergentakt", "allAges", true}, {"zwergentakt", "track", ""},
            {"zwergentakt", "sleepNote", true}, {"zwergentakt", "watch", true}, {"zwergentakt", "phases", true}, {"zwergentakt", "deepNote", false}, {"zwergentakt", "asks", true}, {"zwergentakt", "moodAsks", true}, {"zwergentakt", "lang", ""}, {"zwergentakt", "letters", 0}, {"zwergentakt", "lastSound", 0},
            {"ritual", "steps", ""}, {"light", "color", 0}, {"light", "bright", 0}, {"light", "power", 0}, {"light", "minutes", 0}};

    private static JSONObject phone(Context c) throws JSONException {
        JSONObject o = new JSONObject();
        for (Object[] k : PHONE) {
            Object v = c.getSharedPreferences((String) k[0], Context.MODE_PRIVATE).getAll().get(k[1]);
            if (v != null) o.put(k[0] + "." + k[1], v);
        }
        return o;
    }

    /** Fehlt in Sicherungen bis Version 1.20, dann bleiben die Einstellungen. Werte der falschen Art werden übergangen. */
    private static void phone(Context c, JSONObject o) {
        for (Object[] k : PHONE) {
            Object v = o == null ? null : o.opt(k[0] + "." + k[1]);
            if (v == null || v.getClass() != k[2].getClass()) continue;
            SharedPreferences.Editor e = c.getSharedPreferences((String) k[0], Context.MODE_PRIVATE).edit();
            if (v instanceof Integer) e.putInt((String) k[1], (Integer) v);
            else if (v instanceof Boolean) e.putBoolean((String) k[1], (Boolean) v);
            else e.putString((String) k[1], (String) v);
            e.apply();
        }
    }

    /** Alle Kinder und die Einstellungen in einer Datei. */
    static String backup(Context c) {
        int[] ids = ids(c);
        try {
            JSONObject o = backup(c, ids[0]).put("phone", phone(c));
            if (ids.length == 1) return o.toString(1);
            JSONArray others = new JSONArray();
            for (int i = 1; i < ids.length; i++) others.put(backup(c, ids[i]));
            return o.put("others", others).toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nur dieses Kind, ohne die Einstellungen des Handys. Auch zum Weitergeben. */
    static String single(Context c, int id) {
        try {
            JSONObject o = backup(c, id);
            // Der Profilname gilt nur auf diesem Handy.
            o.remove("group");
            return o.toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- Sicherung einlesen

    /** Ein Kind in einer Sicherung. */
    static final class Saved {
        final String text, name;
        /** Das Kind auf diesem Handy, das ersetzt würde, -1 = kommt dazu. */
        final int id;

        Saved(String text, String name, int id) {
            this.text = text;
            this.name = name;
            this.id = id;
        }
    }

    /** Alle Kinder einer Sicherung. Dasselbe Kind ist, wer den Namen hat, oder ohne Namen den Geburtstag. Wirft einen Fehler, wenn sich eines nicht einlesen ließe. */
    static java.util.List<Saved> read(Context c, String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        JSONArray others = o.optJSONArray("others");
        java.util.List<JSONObject> kids = new java.util.ArrayList<>();
        kids.add(o);
        for (int i = 0; others != null && i < others.length(); i++) kids.add(others.getJSONObject(i));
        o.remove("others");
        java.util.List<Saved> out = new java.util.ArrayList<>();
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (JSONObject k : kids) {
            Store.check(k.toString());
            int id = same(c, k.optString("name").trim(), k.getLong("birthDay"), used);
            used.add(id);
            out.add(new Saved(k.toString(), k.optString("name").trim(), id));
        }
        // Ein Kind ohne Geburtstag ist nur ein leerer Platz, etwa auf einem neuen Handy.
        for (int id : ids(c)) {
            if (new Store(c, id).hasBirthDay || Sync.active(c, id)) continue;
            for (int i = 0; i < out.size(); i++) {
                if (out.get(i).id >= 0) continue;
                out.set(i, new Saved(out.get(i).text, out.get(i).name, id));
                break;
            }
        }
        return out;
    }

    private static int same(Context c, String name, long birthDay, java.util.Set<Integer> used) {
        int found = -1;
        for (int id : ids(c)) {
            Store s = new Store(c, id);
            if (used.contains(id) || !s.hasBirthDay) continue;
            String here = s.name.trim();
            boolean day = s.settings.birthDay == birthDay;
            if (!name.isEmpty() && here.equalsIgnoreCase(name)) {
                if (day) return id;
                if (found < 0) found = id;
            } else if (day && (name.isEmpty() || here.isEmpty()) && found < 0) found = id;
        }
        return found;
    }

    /** Liest alle Kinder einer Sicherung ein. */
    static void restore(Context c, String text) throws JSONException {
        restore(c, text, read(c, text), true);
    }

    /** Ersetzt oder ergänzt die gewählten Kinder. Alle anderen auf diesem Handy bleiben, wie sie sind. Bei einem Fehler bleibt alles. */
    static void restore(Context c, String text, java.util.List<Saved> kids, boolean phone) throws JSONException {
        int first = -1;
        for (Saved k : kids) {
            int id = k.id < 0 ? append(c) : k.id;
            new Store(c, id).restore(k.text);
            // Im gemeinsamen Profil gilt der Name, den die Kinder dort haben.
            if (!Sync.active(c, id)) group(c, id, new JSONObject(k.text).optString("group"));
            if (first < 0) first = id;
        }
        if (phone) phone(c, new JSONObject(text).optJSONObject("phone"));
        if (first >= 0) select(c, first);
    }
}
