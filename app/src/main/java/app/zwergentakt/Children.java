package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Die Kinder auf diesem Handy. Jedes hat eigene Einträge und gehört zu mindestens einer Familie, siehe Homes. */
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

    /** Ohne die Kinder, die nur zur Betreuung hier sind: Sie gehören nicht in die Sicherung. */
    static java.util.List<Integer> own(Context c) {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        for (int id : ids(c)) if (!Homes.guest(c, id)) l.add(id);
        return l;
    }

    /** Was in eine Sicherung darf: nur Kinder, bei denen dieses Handy die Rolle Eltern hat. */
    static java.util.List<Integer> saved(Context c) {
        java.util.List<Integer> l = own(c);
        l.removeIf(id -> Sync.role(c, id) != Role.PARENT);
        return l;
    }

    /** Ob dieses Handy ganze Familien sichern und einlesen darf, alle anderen sichern nur Eigenes, siehe Own. Ein neues Handy ohne Familie darf es, damit ein Umzug geht. */
    static boolean saves(Context c) {
        if (!own(c).isEmpty()) return !saved(c).isEmpty();
        boolean any = false;
        for (int f : Homes.ids(c)) {
            if (Sync.role(c, f) == Role.PARENT) return true;
            any = true;
        }
        return !any;
    }

    /** Ein leerer Platz, etwa auf einem neuen Handy, sonst -1. */
    static int blank(Context c) {
        for (int id : ids(c)) if (!Sync.active(c, id) && !new Store(c, id).hasBirthDay) return id;
        return -1;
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
        for (int f : Homes.all(c, id)) Sync.stop(c, f, id);
        Media.forget(c, id);
        l.remove(id + "");
        ids(c, l);
        SharedPreferences p = c.getSharedPreferences(file("zwergentakt", id), Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        // In der Datei des ersten Kindes stehen auch die Angaben zum Handy.
        for (String k : p.getAll().keySet()) if (!java.util.Arrays.asList("timer", "volume", "loop", "youTubeApp", "tubeMusic", "soundAgain", "favorites", "home", "nightFields", "simple", "autoMenu", "diary", "shown", "hidden", "allAges", "track", "trackKita", "need", "sleepNote", "watch", "phases", "deepNote", "asks", "asksOff", "moodAsks", "moodOff", "lang", "letters", "lastSound", "videos", "tags", "me").contains(k)) e.remove(k);
        e.apply();
        select(c, active(c));
    }

    /** Entfernt ein Kind nach der Betreuung. War es das einzige, bleibt ein leerer Platz. */
    static void leave(Context c, int id) {
        if (id < 0) return;
        if (!Homes.guest(c, id)) {
            // Das Kind gehört hier auch zur Familie und bleibt, nur die Betreuung endet.
            for (int f : Homes.cares(c)) Homes.part(c, f, id);
            return;
        }
        if (!several(c)) {
            append(c);
            Homes.settle(c);
        }
        for (int f : Homes.all(c, id)) Homes.part(c, f, id);
        remove(c, id);
    }

    // ---------------------------------------------------------------- Sicherung

    /** Einstellungen dieses Handys: Ablage, Schlüssel und ein Wert der erlaubten Art. */
    private static final Object[][] PHONE = {
            {"zwergentakt", "timer", 0}, {"zwergentakt", "volume", 0}, {"zwergentakt", "loop", true}, {"zwergentakt", "youTubeApp", true}, {"zwergentakt", "tubeMusic", true},
            {"zwergentakt", "soundAgain", true}, {"zwergentakt", "favorites", ""}, {"zwergentakt", "home", ""}, {"zwergentakt", "nightFields", ""}, {"zwergentakt", "simple", true}, {"zwergentakt", "autoMenu", true}, {"zwergentakt", "diary", ""}, {"zwergentakt", "shown", ""}, {"zwergentakt", "hidden", ""}, {"zwergentakt", "allAges", true}, {"zwergentakt", "track", ""}, {"zwergentakt", "trackKita", true}, {"zwergentakt", "need", ""},
            {"zwergentakt", "sleepNote", true}, {"zwergentakt", "watch", true}, {"zwergentakt", "phases", true}, {"zwergentakt", "deepNote", false}, {"zwergentakt", "asks", true}, {"zwergentakt", "moodAsks", true}, {"zwergentakt", "lang", ""}, {"zwergentakt", "letters", 0}, {"zwergentakt", "lastSound", 0},
            {"ritual", "steps", ""}, {"light", "color", 0}, {"light", "bright", 0}, {"light", "power", 0}, {"light", "minutes", 0}};

    static JSONObject phone(Context c) throws JSONException {
        JSONObject o = new JSONObject();
        for (Object[] k : PHONE) {
            Object v = c.getSharedPreferences((String) k[0], Context.MODE_PRIVATE).getAll().get(k[1]);
            if (v != null) o.put(k[0] + "." + k[1], v);
        }
        return o;
    }

    /** Fehlt in Sicherungen bis Version 1.20, dann bleiben die Einstellungen. Werte der falschen Art werden übergangen. */
    static void phone(Context c, JSONObject o) {
        for (Object[] k : PHONE) {
            Object v = o == null ? null : o.opt(k[0] + "." + k[1]);
            if (v == null || v.getClass() != k[2].getClass()) continue;
            SharedPreferences.Editor e = c.getSharedPreferences((String) k[0], Context.MODE_PRIVATE).edit();
            if (v instanceof Integer) e.putInt((String) k[1], (Integer) v);
            else if (v instanceof Boolean) e.putBoolean((String) k[1], (Boolean) v);
            else e.putString((String) k[1], (String) v);
            e.apply();
        }
        // Eine Sicherung bis 6.0 kennt die Frage nach der Kita noch nicht.
        if (o != null && o.has("zwergentakt.track") && !o.has("zwergentakt.trackKita")) c.getSharedPreferences("zwergentakt", Context.MODE_PRIVATE).edit().remove("trackKita").apply();
    }

    /** Für Eltern alles, für alle anderen nur Eigenes. */
    static String backup(Context c) {
        return saves(c) ? full(c) : Own.backup(c);
    }

    /** Alle Kinder und die Einstellungen in einer Datei. */
    static String full(Context c) {
        if (!saves(c)) throw new IllegalStateException("Nur Eltern");
        java.util.List<Integer> ids = saved(c);
        // Nur Kinder in Betreuung auf dem Handy: Dann stehen nur Familie und Einstellungen in der Sicherung.
        if (ids.isEmpty()) {
            ids.add(append(c));
            Homes.settle(c);
        }
        try {
            JSONObject o = new JSONObject(new Store(c, ids.get(0)).backup()).put("phone", phone(c)).put("homes", Homes.backup(c));
            Own.attach(c, o);
            if (ids.size() == 1) return o.toString(1);
            JSONArray others = new JSONArray();
            for (int i = 1; i < ids.size(); i++) others.put(new JSONObject(new Store(c, ids.get(i)).backup()));
            return o.put("others", others).toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nur dieses Kind, ohne Familie und Einstellungen des Handys. Auch zum Weitergeben. */
    static String single(Context c, int id) {
        return new Store(c, id).backup();
    }

    // ---------------------------------------------------------------- Sicherung einlesen

    /** Ein Kind in einer Sicherung. */
    static final class Saved {
        final String text, name;
        /** Das Kind auf diesem Handy, das ersetzt würde, -1 = kommt dazu. */
        final int id;
        /** Stelle in der Sicherung. */
        int place;

        Saved(String text, String name, int id, int place) {
            this.place = place;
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
        Homes.check(o.optJSONArray("homes"));
        o.remove("homes");
        o.remove("own");
        java.util.List<Saved> out = new java.util.ArrayList<>();
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (JSONObject k : kids) {
            Store.check(k.toString());
            int id = same(c, k.optString("name").trim(), k.getLong("birthDay"), used);
            used.add(id);
            out.add(new Saved(k.toString(), k.optString("name").trim(), id, out.size()));
        }
        // Ein Kind ohne Geburtstag ist nur ein leerer Platz, etwa auf einem neuen Handy.
        for (int id : own(c)) {
            if (new Store(c, id).hasBirthDay || Sync.active(c, id)) continue;
            for (int i = 0; i < out.size(); i++) {
                if (out.get(i).id >= 0) continue;
                out.set(i, new Saved(out.get(i).text, out.get(i).name, id, i));
                break;
            }
        }
        return out;
    }

    static int same(Context c, String name, long birthDay, java.util.Set<Integer> used) {
        int found = -1;
        for (int id : own(c)) {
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
        JSONObject o = new JSONObject(text);
        JSONArray others = o.optJSONArray("others");
        int[] places = new int[1 + (others == null ? 0 : others.length())];
        java.util.Arrays.fill(places, -1);
        int first = -1;
        // Erst die Familien, dann die neuen Kinder.
        Homes.ids(c);
        for (Saved k : kids) {
            int id = k.id < 0 ? append(c) : k.id;
            new Store(c, id).restore(k.text);
            places[k.place] = id;
            if (first < 0) first = id;
        }
        if (o.has("homes")) Homes.restore(c, o.getJSONArray("homes"), places);
        else for (Saved k : kids) {
            // Bis Version 4.1 stand die Familie als Profilname und mit ihren Einträgen beim Kind.
            int id = places[k.place];
            String label = Homes.clean(new JSONObject(k.text).optString("group"));
            if (Homes.of(c, id).isEmpty() && !label.isEmpty()) {
                int home = -1;
                for (int f : Homes.ids(c)) if (Homes.called(c, f).equals(label) && !Sync.active(c, f)) home = f;
                Homes.join(c, home < 0 ? Homes.add(c, label) : home, id, Circle.newSlot());
            }
            Homes.settle(c);
            Homes.collect(c, new Store(c, id), Homes.of(c, id).get(0));
        }
        Own.restore(c, o, false);
        if (phone) phone(c, o.optJSONObject("phone"));
        if (first >= 0) select(c, first);
    }
}
