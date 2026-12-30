package web;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Einstellungsdatei. Je Wert steht die Art dabei, damit getAll dieselben Klassen liefert wie auf dem Handy. */
public final class Prefs implements SharedPreferences {
    private final String name;
    private final Map<String, Object> all = new LinkedHashMap<>();
    private boolean open, gone;
    /** Einträge des Kindes. Alles andere in der Datei sind Einstellungen, siehe settings. */
    private static final Set<String> ENTRIES = new HashSet<>(java.util.Arrays.asList("sleeps", "more", "unseen", "profileMod", "nurseStart", "nurseSince", "nurseLeft", "nurseRight", "nurseIsRight"));
    /** Zählt über alle Dateien, damit eine neu angelegte nie wie eine gelöschte aussieht. */
    private static int count;
    private int version = ++count, settings = version;

    public Prefs(String name) {
        this.name = name;
        String s = Js.kept(name);
        if (s == null) return;
        Js.entries(s, (k, kind, v) -> {
            switch (kind) {
                case "s": all.put(k, v); break;
                case "i": all.put(k, Integer.parseInt(v)); break;
                case "l": all.put(k, Long.parseLong(v)); break;
                case "f": all.put(k, Float.parseFloat(v)); break;
                case "b": all.put(k, v.equals("true")); break;
                default:
                    if (v == null) all.put(k, new HashSet<String>());
                    else stringSet(k).add(v);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Set<String> stringSet(String key) {
        return (Set<String>) all.get(key);
    }

    /** Mehrere Änderungen in einem Schritt werden einmal geschrieben, gleich danach. */
    private void write() {
        if (open) return;
        open = true;
        Js.after(() -> {
            open = false;
            if (!gone) Js.keep(name, text());
        });
    }

    /** Ändert sich mit jeder Änderung an der Datei. */
    public int version() {
        return version;
    }

    /** Ändert sich mit jeder Änderung, die keine Einträge betrifft. */
    public int settings() {
        return settings;
    }

    /** Nach dem Löschen der Datei schreibt nichts mehr nach. */
    public void drop() {
        gone = true;
    }

    private String text() {
        StringBuilder b = new StringBuilder("{");
        for (Map.Entry<String, Object> e : all.entrySet()) {
            Object v = e.getValue();
            if (b.length() > 1) b.append(',');
            b.append(Js.quote(e.getKey())).append(":[");
            if (v instanceof Set) {
                b.append("\"t\"");
                for (Object x : (Set<?>) v) b.append(',').append(Js.quote((String) x));
            } else {
                b.append(v instanceof String ? "\"s\"," : v instanceof Integer ? "\"i\"," : v instanceof Long ? "\"l\"," : v instanceof Float ? "\"f\"," : "\"b\",").append(Js.quote(String.valueOf(v)));
            }
            b.append(']');
        }
        return b.append('}').toString();
    }

    @SuppressWarnings("unchecked")
    private <T> T get(String key, T other) {
        Object v = all.get(key);
        return v == null ? other : (T) v;
    }

    @Override
    public Map<String, ?> getAll() {
        return new HashMap<>(all);
    }

    @Override
    public boolean contains(String key) {
        return all.containsKey(key);
    }

    @Override
    public String getString(String key, String other) {
        return get(key, other);
    }

    @Override
    public int getInt(String key, int other) {
        return get(key, (Integer) other);
    }

    @Override
    public long getLong(String key, long other) {
        return get(key, (Long) other);
    }

    @Override
    public float getFloat(String key, float other) {
        return get(key, (Float) other);
    }

    @Override
    public boolean getBoolean(String key, boolean other) {
        return get(key, (Boolean) other);
    }

    @Override
    public Set<String> getStringSet(String key, Set<String> other) {
        return get(key, other);
    }

    @Override
    public Editor edit() {
        return new Edit();
    }

    private final class Edit implements Editor {
        private final Map<String, Object> changes = new LinkedHashMap<>();
        private boolean clear;

        private Editor put(String key, Object v) {
            changes.put(key, v);
            return this;
        }

        @Override
        public Editor putString(String key, String v) {
            return put(key, v);
        }

        @Override
        public Editor putInt(String key, int v) {
            return put(key, v);
        }

        @Override
        public Editor putLong(String key, long v) {
            return put(key, v);
        }

        @Override
        public Editor putFloat(String key, float v) {
            return put(key, v);
        }

        @Override
        public Editor putBoolean(String key, boolean v) {
            return put(key, v);
        }

        @Override
        public Editor putStringSet(String key, Set<String> v) {
            return put(key, new HashSet<>(v));
        }

        @Override
        public Editor remove(String key) {
            return put(key, null);
        }

        @Override
        public Editor clear() {
            clear = true;
            return this;
        }

        @Override
        public boolean commit() {
            boolean hit = clear && !all.isEmpty(), other = hit;
            if (clear) all.clear();
            for (Map.Entry<String, Object> e : changes.entrySet()) {
                Object was = e.getValue() == null ? all.remove(e.getKey()) : all.put(e.getKey(), e.getValue());
                if (java.util.Objects.equals(was, e.getValue())) continue;
                hit = true;
                other |= !ENTRIES.contains(e.getKey());
            }
            // Was schon so dasteht, muss niemand noch einmal speichern.
            if (!hit) return true;
            version = ++count;
            if (other) settings = version;
            write();
            return true;
        }

        @Override
        public void apply() {
            commit();
        }
    }
}
