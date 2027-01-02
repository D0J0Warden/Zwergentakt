package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.TreeSet;

/** Derselbe Inhalt ergibt auf jedem Gerät dieselbe Prüfsumme, egal in welcher Reihenfolge und Zahlenart er ankommt. Ohne Android-Klassen. */
final class Canon {
    private final java.io.ByteArrayOutputStream sum = new java.io.ByteArrayOutputStream();

    private Canon() {}

    static byte[] hash(Object o) {
        Canon c = new Canon();
        c.add(o);
        return Pact.hash(c.sum.toByteArray());
    }

    /** Art und Länge stehen davor, damit sich nichts verschieben lässt. */
    private void text(char kind, String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        sum.write(kind);
        for (int i = 24; i >= 0; i -= 8) sum.write(b.length >> i);
        sum.write(b, 0, b.length);
    }

    private void add(Object o) {
        if (o == null || o == JSONObject.NULL) text('0', "");
        else if (o instanceof JSONObject) {
            JSONObject x = (JSONObject) o;
            TreeSet<String> keys = new TreeSet<>();
            for (Iterator<String> i = x.keys(); i.hasNext(); ) keys.add(i.next());
            text('{', keys.size() + "");
            for (String k : keys) {
                text('k', k);
                add(x.opt(k));
            }
        } else if (o instanceof JSONArray) {
            JSONArray x = (JSONArray) o;
            text('[', x.length() + "");
            // Listen von Einträgen haben keine feste Reihenfolge, im Format .zwergenfile stehen sie nach Jahren.
            java.util.List<byte[]> rows = new java.util.ArrayList<>();
            for (int i = 0; i < x.length(); i++) if (x.opt(i) instanceof JSONObject || x.opt(i) instanceof JSONArray) rows.add(hash(x.opt(i)));
            else add(x.opt(i));
            rows.sort((a, b) -> {
                for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return Integer.compare(a[i] & 255, b[i] & 255);
                return 0;
            });
            for (byte[] r : rows) sum.write(r, 0, r.length);
        } else if (o instanceof Number) {
            double d = ((Number) o).doubleValue();
            // 2 und 2.0 sind dasselbe, je nach Weg kommt das eine oder andere an.
            boolean whole = o instanceof Long || o instanceof Integer || o instanceof Short || d == Math.rint(d) && Math.abs(d) < 1e15;
            text('n', whole ? ((Number) o).longValue() + "" : Double.toString(d));
        } else if (o instanceof Boolean) text('b', o.toString());
        else text('s', o.toString());
    }
}
