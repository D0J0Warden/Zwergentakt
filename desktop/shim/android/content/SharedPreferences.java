package android.content;

import java.util.Map;
import java.util.Set;

public interface SharedPreferences {
    Map<String, ?> getAll();

    boolean contains(String key);

    String getString(String key, String other);

    int getInt(String key, int other);

    long getLong(String key, long other);

    float getFloat(String key, float other);

    boolean getBoolean(String key, boolean other);

    Set<String> getStringSet(String key, Set<String> other);

    Editor edit();

    interface Editor {
        Editor putString(String key, String v);

        Editor putInt(String key, int v);

        Editor putLong(String key, long v);

        Editor putFloat(String key, float v);

        Editor putBoolean(String key, boolean v);

        Editor putStringSet(String key, Set<String> v);

        Editor remove(String key);

        Editor clear();

        boolean commit();

        void apply();
    }
}
