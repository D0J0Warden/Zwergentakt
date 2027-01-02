package app.zwergentakt;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Die Sicherung für alle, die nicht Eltern sind: nur Eigenes, also private Termine und die Einstellungen dieses Handys. Einlesen ergänzt, es ersetzt nie etwas. */
final class Own {
    private static final String DATES = "own";

    private Own() {}

    private static JSONArray dates(Context c, boolean limited) throws JSONException {
        JSONArray a = new JSONArray();
        for (int id : Children.ids(c)) {
            Store s = new Store(c, id);
            JSONObject o = limited && Asks.free(c, id) ? null : s.secrets();
            if (o != null) a.put(new JSONObject().put("kid", s.name).put("birthDay", s.settings.birthDay).put("more", o));
        }
        for (int f : Homes.ids(c)) {
            JSONObject o = limited && Asks.free(c, f) ? null : new Store(c, f).secrets();
            if (o != null) a.put(new JSONObject().put("home", Homes.called(c, f)).put("more", o));
        }
        return a;
    }

    /** Ob es auf diesem Handy private Termine gibt. */
    static boolean any(Context c) {
        try {
            return dates(c, false).length() > 0;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static String backup(Context c) {
        try {
            return new JSONObject().put("app", Store.APP).put("version", 2).put("phone", Children.phone(c)).put(DATES, dates(c, false)).toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Wer in einer Familie zu den Eltern gehört und in einer anderen nicht, verliert seine privaten Termine dort nicht. */
    static void attach(Context c, JSONObject backup) throws JSONException {
        JSONArray a = dates(c, true);
        if (a.length() > 0) backup.put(DATES, a);
    }

    static boolean is(String text) {
        try {
            JSONObject o = new JSONObject(text);
            return Store.APP.equals(o.optString("app")) && o.has(DATES) && !o.has("birthDay");
        } catch (JSONException e) {
            return false;
        }
    }

    /** {neu, schon da, ohne passendes Kind oder passende Familie}. Bei dry wird nur gezählt. Bei einem Fehler bleibt alles. */
    static int[] restore(Context c, JSONObject o, boolean dry) throws JSONException {
        JSONArray a = o.optJSONArray(DATES);
        int[] n = new int[3];
        // Erst alles prüfen, dann schreiben.
        for (int i = 0; a != null && i < a.length(); i++) Store.secrets(a.getJSONObject(i).getJSONObject("more"));
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            Store in = Store.secrets(x.getJSONObject("more"));
            int id = x.has("home") ? home(c, x.getString("home")) : Children.same(c, x.optString("kid").trim(), x.optLong("birthDay"), new HashSet<>());
            int all = in.appointments.size() + in.things.size();
            if (id < 0) {
                n[2] += all;
                continue;
            }
            Store s = new Store(c, id);
            Set<String> there = new HashSet<>();
            for (Appointment t : s.appointments) there.add(t.id);
            for (Thing t : s.things) there.add(t.id);
            in.appointments.removeIf(t -> there.contains(t.id));
            in.things.removeIf(t -> there.contains(t.id));
            int fresh = in.appointments.size() + in.things.size();
            n[0] += fresh;
            n[1] += all - fresh;
            if (dry || fresh == 0) continue;
            s.appointments.addAll(in.appointments);
            s.things.addAll(in.things);
            s.write();
        }
        return n;
    }

    private static int home(Context c, String name) {
        int only = -1, count = 0;
        for (int f : Homes.ids(c)) {
            if (!name.isEmpty() && Homes.called(c, f).equals(name)) return f;
            only = f;
            count++;
        }
        return count == 1 ? only : -1;
    }

    /** Vorher steht da, was dazukommt. */
    static void open(MainActivity a, String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        int[] n = restore(a, o, true);
        List<String> l = new java.util.ArrayList<>();
        l.add(T.t("Neue private Termine: {0}", n[0]));
        if (n[1] > 0) l.add(T.t("Schon eingetragen: {0}", n[1]));
        if (n[2] > 0) l.add(T.t("Ohne passendes Kind oder passende Familie auf diesem Handy: {0}. Nimm zuerst die Einladung deiner Familie an und lies die Datei danach noch einmal ein.", n[2]));
        l.add(T.t("Dazu kommen deine Einstellungen. Alles andere auf diesem Handy bleibt, wie es ist."));
        new Popup(a).setTitle(T.t("Eigene Sicherung einlesen?")).setMessage(String.join("\n\n", l)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einlesen"), (d, w) -> {
            try {
                restore(a, o, false);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            Children.phone(a, o.optJSONObject("phone"));
            a.store = new Store(a);
            a.changed();
            a.toast(T.t("Eigene Sicherung eingelesen"));
            VaultForm.restored();
            App.refresh(a);
        }).show();
    }

    /** Ob ein Eintrag von dieser Person stammt, für Fotos und Aufnahmen. */
    static Set<String> mine(Store s) {
        Set<String> l = new HashSet<>();
        List<Item> all = new java.util.ArrayList<>(s.appointments);
        all.addAll(s.events);
        all.addAll(s.things);
        for (Item i : all) if (i.secret || !s.me.isEmpty() && i.by.equals(s.me)) l.add(i.id);
        return l;
    }
}
