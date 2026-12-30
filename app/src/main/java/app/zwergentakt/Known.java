package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Was welches Gerät im Team schon hat, damit beim Abgleich per QR-Code nur der Rest übertragen wird.
 * Jede Änderung bekommt vom Gerät, das sie macht, eine laufende Nummer. Ein Stand ist dann nur noch: von jedem Gerät alles bis zu dieser Nummer.
 */
final class Known {
    /** Letzte Fassung eines Eintrags: von welchem Gerät, dessen Nummer und die Zeit der Änderung. */
    private static final class Mark {
        final String by;
        final long n, mod;

        Mark(String by, long n, long mod) {
            this.by = by;
            this.n = n;
            this.mod = mod;
        }
    }

    /** Store hebt Gelöschtes 180 Tage auf. Verschwindet etwas früher, wurde ein alter Stand eingespielt. */
    private static final long KEPT = 170 * SleepMath.DAY;

    private String self = fresh();
    private final Map<String, Mark> marks = new HashMap<>();
    private final TreeMap<String, Long> have = new TreeMap<>();
    private final Map<String, Map<String, Long>> others = new HashMap<>();

    /** Zufällig statt der Gerätekennung: Fängt ein Gerät neu an, zählt es unter neuem Namen und niemand übersieht etwas. */
    private static String fresh() {
        return Long.toString(new java.security.SecureRandom().nextLong() >>> 1, 36);
    }

    static Known read(String s) {
        Known k = new Known();
        try {
            if (s.isEmpty()) return k;
            JSONObject o = new JSONObject(s);
            k.self = o.getString("self");
            k.have.putAll(vector(o.getJSONObject("have")));
            JSONObject x = o.getJSONObject("others");
            for (java.util.Iterator<String> i = x.keys(); i.hasNext(); ) {
                String id = i.next();
                k.others.put(id, vector(x.getJSONObject(id)));
            }
            for (String l : o.getString("marks").split("\n")) if (!l.isEmpty()) {
                String[] p = l.split(" ");
                k.marks.put(p[3], new Mark(p[0], Long.parseLong(p[1]), Long.parseLong(p[2])));
            }
            return k;
        } catch (Exception e) {
            // Dann gilt nichts als bekannt, und es wird einmal alles übertragen.
            return new Known();
        }
    }

    String text() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Mark> e : marks.entrySet()) b.append(e.getValue().by).append(' ').append(e.getValue().n).append(' ').append(e.getValue().mod).append(' ').append(e.getKey()).append('\n');
        JSONObject o = new JSONObject(), x = new JSONObject();
        try {
            for (Map.Entry<String, Map<String, Long>> e : others.entrySet()) x.put(e.getKey(), json(e.getValue()));
            return o.put("self", self).put("have", json(have)).put("others", x).put("marks", b.toString()).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JSONObject json(Map<String, Long> v) throws JSONException {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, Long> e : v.entrySet()) o.put(e.getKey(), (long) e.getValue());
        return o;
    }

    private static Map<String, Long> vector(JSONObject o) throws JSONException {
        Map<String, Long> m = new TreeMap<>();
        for (java.util.Iterator<String> i = o.keys(); i.hasNext(); ) {
            String k = i.next();
            m.put(k, o.getLong(k));
        }
        return m;
    }

    /** Gibt allem, was sich hier geändert hat, die nächste Nummer. mods = Zeit der letzten Änderung oder des Löschens je Kennung. */
    void note(Map<String, Long> mods, long now) {
        for (Map.Entry<String, Mark> e : marks.entrySet()) {
            Long mod = mods.get(e.getKey());
            if (mod == null ? e.getValue().mod > now - KEPT : mod < e.getValue().mod) {
                self = fresh();
                marks.clear();
                have.clear();
                others.clear();
                break;
            }
        }
        marks.keySet().retainAll(mods.keySet());
        long n = have.getOrDefault(self, 0L);
        // In fester Reihenfolge stehen die Nummern gepackt fast umsonst.
        for (Map.Entry<String, Long> e : new TreeMap<>(mods).entrySet()) {
            Mark m = marks.get(e.getKey());
            if (m == null || m.mod != e.getValue()) marks.put(e.getKey(), new Mark(self, ++n, e.getValue()));
        }
        have.put(self, n);
    }

    /** Alles, was jemand mit diesem Stand noch nicht hat. */
    Set<String> since(Map<String, Long> base) {
        Set<String> s = new HashSet<>();
        for (Map.Entry<String, Mark> e : marks.entrySet()) if (e.getValue().n > base.getOrDefault(e.getValue().by, 0L)) s.add(e.getKey());
        return s;
    }

    /** Stand, der für alle diese Personen reicht. Unbekannte zählen nicht mit: Fehlt ihnen etwas, fragt ihr Gerät danach. */
    Map<String, Long> base(Collection<String> people) {
        List<Map<String, Long>> l = new ArrayList<>();
        for (String p : people) if (others.containsKey(p)) l.add(others.get(p));
        if (l.isEmpty()) return Collections.emptyMap();
        int least = Integer.MAX_VALUE;
        int[] lack = new int[l.size()];
        for (int i = 0; i < lack.length; i++) least = Math.min(least, lack[i] = since(l.get(i)).size());
        Map<String, Long> base = null;
        // Wer lange nicht dabei war, soll nicht alle anderen aufhalten.
        for (int i = 0; i < lack.length; i++) if (lack[i] <= Math.max(least, 100)) {
            if (base == null) base = new TreeMap<>(l.get(i));
            else {
                Map<String, Long> x = l.get(i);
                base.keySet().retainAll(x.keySet());
                for (Map.Entry<String, Long> e : base.entrySet()) e.setValue(Math.min(e.getValue(), x.get(e.getKey())));
            }
        }
        return base;
    }

    boolean knows(String person) {
        return others.containsKey(person);
    }

    void forget(String person) {
        others.remove(person);
    }

    // ---------------------------------------------------------------- Beilage zum Stand

    /** Legt dem Stand bei, was er enthält und was dieses Gerät hat. ids = Reihenfolge der Einträge darin. */
    void attach(JSONObject o, List<String> ids, Map<String, Long> base) throws JSONException {
        Map<String, Integer> number = new HashMap<>();
        JSONArray who = new JSONArray();
        StringBuilder b = new StringBuilder();
        long[] last = {0};
        for (String id : ids) {
            Mark m = marks.get(id);
            Integer i = number.get(m.by);
            if (i == null) {
                number.put(m.by, i = who.length());
                who.put(m.by);
            }
            // Abstand zur vorigen Nummer, das packt sich besser.
            b.append(i).append(' ').append(m.n - last[0]).append(',');
            last[0] = m.n;
        }
        o.put("who", who).put("ver", b.toString()).put("base", json(base)).put("have", json(have));
    }

    /** Übernimmt die Nummern aus einem Stand, der schon eingefügt ist. theirs = Zeiten darin in der Reihenfolge der Einträge, mods = Zeiten hier. */
    void take(JSONObject o, String person, Map<String, Long> theirs, Map<String, Long> mods) throws JSONException {
        String[] ver = o.optString("ver").split(",");
        JSONArray who = o.getJSONArray("who");
        Map<String, Long> base = vector(o.getJSONObject("base")), got = vector(o.getJSONObject("have"));
        int i = 0;
        long n = 0;
        for (Map.Entry<String, Long> e : theirs.entrySet()) {
            String[] p = ver[i++].split(" ");
            n += Long.parseLong(p[1]);
            Mark m = marks.get(e.getKey());
            if (e.getValue().equals(mods.get(e.getKey())) && (m == null || m.mod != e.getValue())) marks.put(e.getKey(), new Mark(who.getString(Integer.parseInt(p[0])), n, e.getValue()));
        }
        // Nur lückenlos weiterzählen: Beginnt der Stand später als unserer aufhört, fehlt dazwischen etwas.
        for (Map.Entry<String, Long> e : got.entrySet()) {
            long ours = have.getOrDefault(e.getKey(), 0L);
            if (base.getOrDefault(e.getKey(), 0L) <= ours) have.put(e.getKey(), Math.max(ours, e.getValue()));
        }
        others.put(person, got);
    }

    /** Ob diese Person etwas hat, das hier fehlt. */
    boolean lacks(String person) {
        for (Map.Entry<String, Long> e : others.getOrDefault(person, Collections.emptyMap()).entrySet()) if (e.getValue() > have.getOrDefault(e.getKey(), 0L)) return true;
        return false;
    }

    /** Wie viel dieser Person noch fehlt. */
    int owes(String person) {
        return since(others.getOrDefault(person, Collections.emptyMap())).size();
    }
}
