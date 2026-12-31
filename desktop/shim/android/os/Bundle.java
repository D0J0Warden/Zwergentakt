package android.os;

import java.util.HashMap;
import java.util.Map;

public final class Bundle {
    private final Map<String, Object> all = new HashMap<>();

    public void putInt(String k, int v) {
        all.put(k, v);
    }

    public void putLong(String k, long v) {
        all.put(k, v);
    }

    public void putBoolean(String k, boolean v) {
        all.put(k, v);
    }

    public void putString(String k, String v) {
        all.put(k, v);
    }

    public int getInt(String k) {
        return getInt(k, 0);
    }

    public int getInt(String k, int other) {
        return all.containsKey(k) ? (Integer) all.get(k) : other;
    }

    public long getLong(String k) {
        return all.containsKey(k) ? (Long) all.get(k) : 0;
    }

    public boolean getBoolean(String k) {
        return all.containsKey(k) && (Boolean) all.get(k);
    }

    public String getString(String k) {
        return (String) all.get(k);
    }

    public void putIntArray(String k, int[] v) {
        all.put(k, v);
    }

    public int[] getIntArray(String k) {
        return (int[]) all.get(k);
    }
}
