package app.zwergentakt;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * Einträge der anderen Kinder und der Familien, nur zum Ansehen. Im Browser kostet das Einlesen viel mehr als auf dem Handy, deshalb bleibt ein Stand liegen, bis sich an ihm etwas ändert.
 * Wer etwas ändern will, nimmt weiter new Store. Welche Stellen hier lesen, steht in adapt.py.
 */
final class Shelf {
    private static final Map<Integer, Store> STORES = new HashMap<>();
    private static final Map<Integer, String> SIGNS = new HashMap<>();

    private Shelf() {}

    static Store at(Context c, int id) {
        String sign = sign(c, id);
        Store s = STORES.get(id);
        if (s != null && sign.equals(SIGNS.get(id))) return s;
        s = new Store(c, id);
        STORES.put(id, s);
        // Erst danach, denn beim Einlesen kann das Handy seine eigene Kennung anlegen.
        SIGNS.put(id, sign(c, id));
        if (STORES.size() > 12) {
            STORES.keySet().retainAll(java.util.Collections.singleton(id));
            SIGNS.keySet().retainAll(STORES.keySet());
        }
        return s;
    }

    private static web.Prefs file(Context c, int id) {
        return (web.Prefs) c.getSharedPreferences(Children.file("zwergentakt", id), Context.MODE_PRIVATE);
    }

    private static String sign(Context c, int id) {
        return file(c, id).version() + " " + file(c, 0).settings() + " " + Sync.role(c, id) + " " + Sync.rights(c, id);
    }
}
