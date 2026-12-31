package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Welche Bereiche dieses Handy oft öffnet, damit sie in der Auswahl der Favoriten vorn stehen. Die Zahlen verlassen das Gerät nicht. */
final class Often {
    /** So viele stehen vorn. Ab TIMES gilt etwas als häufig, bei FULL wird halbiert, damit Neues nach vorn kommen kann. */
    private static final int FIRST = 6, TIMES = 2, FULL = 60;
    /** Solange noch nichts gezählt ist. */
    private static final String[] START = {"Alle Termine", "Speiseplan", "Einkaufslisten", "To-do-Liste", "Familienpinnwand", "Notfallkarte", "Nachtlicht"};

    private Often() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("often", Context.MODE_PRIVATE);
    }

    static void used(Context c, String name) {
        SharedPreferences p = prefs(c);
        int n = p.getInt(name, 0) + 1;
        SharedPreferences.Editor e = p.edit();
        if (n >= FULL) {
            for (String k : p.getAll().keySet()) e.putInt(k, p.getInt(k, 0) / 2);
            n /= 2;
        }
        e.putInt(name, n).apply();
    }

    /** Das Häufigste zuerst, nur was in names steht. */
    static List<String> top(Context c, Collection<String> names) {
        SharedPreferences p = prefs(c);
        List<String> l = new ArrayList<>();
        for (String n : names) if (p.getInt(n, 0) >= TIMES) l.add(n);
        l.sort((x, y) -> p.getInt(y, 0) - p.getInt(x, 0));
        return l.size() > FIRST ? new ArrayList<>(l.subList(0, FIRST)) : l;
    }

    static List<String> start(Collection<String> names) {
        List<String> l = new ArrayList<>();
        for (String n : START) if (names.contains(n)) l.add(n);
        return l;
    }
}
