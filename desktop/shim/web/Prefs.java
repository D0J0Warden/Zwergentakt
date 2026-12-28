package web;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Einstellungsdatei. Je Wert steht die Art dabei, damit getAll dieselben Klassen liefert wie auf dem Handy. */
public final class Prefs implements SharedPreferences {
    private final String name;
    private final Map<String, Object> all = new LinkedHashMap<>();

    public Prefs(String name) {
        this.name = name;
        String s = Js.kept(name);
        if (s == null) return;
        try {
            JSONObject o = new JSONObject(s);
            for (String k : o.keySet()) {
                JSONArray v = o.getJSONArray(k);
                switch (v.getString(0)) {
                    case "s": all.put(k, v.getString(1)); break;
                    case "i": all.put(k, Integer.parseInt(v.getString(1))); break;
                    case "l": all.put(k, Long.parseLong(v.getString(1))); break;
                    case "f": all.put(k, Float.parseFloat(v.getString(1))); break;
                    case "b": all.put(k, v.getString(1).equals("true")); break;
                    default:
                        Set<String> set = new HashSet<>();
                        for (int i = 1; i < v.length(); i++) set.add(v.getString(i));
                        all.put(k, set);
                }
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Einstellungen unlesbar: " + name);
        }
    }

    private void write() {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, Object> e : all.entrySet()) {
            Object v = e.getValue();
            JSONArray a = new JSONArray();
            if (v instanceof Set) {
                a.put("t");
                for (Object x : (Set<?>) v) a.put((String) x);
            } else a.put(v instanceof String ? "s" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : "b").put(String.valueOf(v));
            try {
                o.put(e.getKey(), a);
            } catch (JSONException x) {
                throw new IllegalStateException(x);
            }
        }
        Js.keep(name, o.toString());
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
            if (clear) all.clear();
            for (Map.Entry<String, Object> e : changes.entrySet()) {
                if (e.getValue() == null) all.remove(e.getKey());
                else all.put(e.getKey(), e.getValue());
            }
            write();
            return true;
        }

        @Override
        public void apply() {
            commit();
        }
    }
}
