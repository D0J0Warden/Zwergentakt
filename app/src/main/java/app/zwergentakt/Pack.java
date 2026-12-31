package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Packt JSON so klein, dass möglichst viel in einen QR-Code passt. Der Inhalt bleibt dabei genau derselbe.
 * Gleich gebaute Einträge stehen als Tabelle spaltenweise: Zeiten als Abstand zur Zeile davor, Kennungen als Byte,
 * Wörter beim zweiten Mal nur noch als Nummer. Danach läuft alles durch Deflate.
 */
final class Pack {
    /** Kennen beide Geräte schon. Nur hinten anhängen, die Nummern sind Teil des Formats. */
    private static final String[] WORDS = {"", "id", "mod", "by", "at", "kind", "title", "text", "log", "value", "count", "state", "type", "end", "note", "again", "loud", "app", "version", "sleeps", "events",
            "appointments", "checkups", "stock", "things", "gone", "profile", "name", "birthDay", "dueDay", "bed", "morning", "turn", "kids", "who", "parents", "names", "areas", "remind", "leads", "repeat", "cancelled",
            "Zwergentakt-Familie", "Papa", "Mama", "Oma", "Opa", "diary,school,chores", "diary,school,chores,dates", "potty", "meal", "task", "habit", "info", "chore", "reward", "routine", "pack", "pickup", "closed", "school", "land", "tile"};
    private static final int NULL = 0, NO = 1, YES = 2, WHOLE = 3, BROKEN = 4, TEXT = 5, OBJECT = 6, LIST = 7, TABLE = 8, ROWS = 9;
    /** Spalten: verschiedene Werte, ganze Zahlen, Wörter, Kennungen, Ja und Nein. */
    private static final int MIXED = 0, NUMBERS = 1, STRINGS = 2, IDS = 3, FLAGS = 4;
    private static final int LITERAL = 0, STEPS = 1, KNOWN = 2, DEEP = 40, CELLS = 6_000_000;
    private static final long[] UNITS = {1, 1000, 60_000};

    private Pack() {}

    static byte[] write(JSONObject o) {
        Writer w = new Writer();
        try {
            w.value(o);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        Deflater d = new Deflater(9, true);
        d.setInput(w.out.toByteArray());
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[8192];
        while (!d.finished()) out.write(part, 0, d.deflate(part));
        d.end();
        return out.toByteArray();
    }

    /** most: so viele Byte höchstens, damit ein kleiner Code nicht den Speicher füllt. */
    static JSONObject read(byte[] b, int most) throws JSONException {
        Inflater z = new Inflater(true);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            // Das Byte am Ende verlangt Inflater ohne Kopf.
            z.setInput(Arrays.copyOf(b, b.length + 1));
            byte[] part = new byte[8192];
            while (!z.finished()) {
                int n = z.inflate(part);
                if (n == 0 && !z.finished()) throw new JSONException("Unvollständig");
                out.write(part, 0, n);
                if (out.size() > most) throw new JSONException("Zu groß");
            }
            Object o = new Reader(out.toByteArray(), most).value(0);
            if (o instanceof JSONObject) return (JSONObject) o;
        } catch (DataFormatException | IndexOutOfBoundsException | IllegalArgumentException e) {
            // Beschädigt, siehe unten.
        } finally {
            z.end();
        }
        throw new JSONException("Beschädigt");
    }

    private static List<String> keys(JSONObject o) {
        // Sortiert, damit derselbe Inhalt immer gleich gepackt ist.
        TreeSet<String> l = new TreeSet<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) l.add(i.next());
        return new ArrayList<>(l);
    }

    private static boolean whole(Object v) {
        return v instanceof Integer || v instanceof Long;
    }

    /** Kennungen: gleich viele Zeichen von 0 bis f, auf Wunsch mit einer Tilde davor. */
    private static boolean id(String s) {
        int from = s.startsWith("~") ? 1 : 0, n = s.length() - from;
        if (n < 6 || n > 16) return false;
        for (int i = from; i < s.length(); i++) if ("0123456789abcdef".indexOf(s.charAt(i)) < 0) return false;
        return true;
    }

    private static final class Writer {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private final Map<String, Integer> known = new HashMap<>();

        Writer() {
            for (String s : WORDS) known.put(s, known.size());
        }

        void number(long n) {
            while ((n & ~127L) != 0) {
                out.write((int) (n & 127 | 128));
                n >>>= 7;
            }
            out.write((int) n);
        }

        void signed(long n) {
            number(n << 1 ^ n >> 63);
        }

        void text(String s) {
            Integer k = known.get(s);
            if (k != null) {
                number(k + KNOWN);
                return;
            }
            known.put(s, known.size());
            long[] steps = steps(s);
            if (steps != null) {
                out.write(STEPS);
                number(steps.length);
                long last = 0;
                for (long x : steps) {
                    signed(x - last);
                    last = x;
                }
                return;
            }
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            out.write(LITERAL);
            number(b.length);
            out.write(b, 0, b.length);
        }

        /** Listen wie „20758,20759“, zum Beispiel die Tage einer Gewohnheit. null = etwas anderes. */
        private static long[] steps(String s) {
            if (s.indexOf(',') < 0) return null;
            String[] p = s.split(",", -1);
            long[] l = new long[p.length];
            for (int i = 0; i < p.length; i++) {
                if (!p[i].matches("0|[1-9][0-9]{0,14}")) return null;
                l[i] = Long.parseLong(p[i]);
            }
            return l;
        }

        void value(Object v) throws JSONException {
            if (v == null || v == JSONObject.NULL) out.write(NULL);
            else if (v instanceof Boolean) out.write((Boolean) v ? YES : NO);
            else if (whole(v)) {
                out.write(WHOLE);
                signed(((Number) v).longValue());
            } else if (v instanceof Number) {
                out.write(BROKEN);
                text(v.toString());
            } else if (v instanceof JSONObject) {
                JSONObject o = (JSONObject) v;
                List<String> keys = keys(o);
                out.write(OBJECT);
                number(keys.size());
                for (String k : keys) {
                    text(k);
                    value(o.get(k));
                }
            } else if (v instanceof JSONArray) list((JSONArray) v);
            else {
                out.write(TEXT);
                text(v.toString());
            }
        }

        private void list(JSONArray a) throws JSONException {
            int n = a.length(), wide = -1;
            boolean objects = n > 1, rows = n > 1;
            for (int i = 0; i < n; i++) {
                Object x = a.get(i);
                objects &= x instanceof JSONObject;
                rows &= x instanceof JSONArray && ((JSONArray) x).length() > 0 && (wide < 0 || wide == ((JSONArray) x).length());
                if (rows) wide = ((JSONArray) x).length();
            }
            if (objects) {
                Map<String, Object[]> cols = new LinkedHashMap<>();
                for (int i = 0; i < n; i++) for (String k : keys(a.getJSONObject(i))) cols.computeIfAbsent(k, x -> new Object[n])[i] = a.getJSONObject(i).get(k);
                out.write(TABLE);
                number(n);
                number(cols.size());
                for (Map.Entry<String, Object[]> e : cols.entrySet()) {
                    text(e.getKey());
                    boolean all = true;
                    for (Object x : e.getValue()) all &= x != null;
                    out.write(all ? 1 : 0);
                    List<Object> l = new ArrayList<>();
                    int bits = 0;
                    for (int i = 0; i < n; i++) {
                        Object x = e.getValue()[i];
                        if (x != null) {
                            l.add(x);
                            bits |= 1 << (i & 7);
                        }
                        if (!all && ((i & 7) == 7 || i == n - 1)) {
                            out.write(bits);
                            bits = 0;
                        }
                    }
                    column(l);
                }
            } else if (rows) {
                out.write(ROWS);
                number(n);
                number(wide);
                for (int c = 0; c < wide; c++) {
                    List<Object> l = new ArrayList<>();
                    for (int i = 0; i < n; i++) l.add(a.getJSONArray(i).get(c));
                    column(l);
                }
            } else {
                out.write(LIST);
                number(n);
                for (int i = 0; i < n; i++) value(a.get(i));
            }
        }

        private void column(List<Object> l) throws JSONException {
            boolean numbers = true, strings = true, ids = true, flags = true;
            long unit = 0;
            for (Object x : l) {
                numbers &= whole(x);
                strings &= x instanceof String;
                ids &= x instanceof String && id((String) x) && ((String) x).length() == ((String) l.get(0)).length() && ((String) x).startsWith("~") == ((String) l.get(0)).startsWith("~");
                flags &= x instanceof Boolean;
            }
            if (numbers) {
                int u = UNITS.length - 1;
                while (u > 0 && !divides(l, UNITS[u])) u--;
                unit = UNITS[u];
                out.write(NUMBERS);
                out.write(u);
                long last = 0;
                for (Object x : l) {
                    long v = ((Number) x).longValue() / unit;
                    signed(v - last);
                    last = v;
                }
            } else if (flags) {
                out.write(FLAGS);
                for (Object x : l) out.write((Boolean) x ? 1 : 0);
            } else if (ids) {
                String first = (String) l.get(0);
                int from = first.startsWith("~") ? 1 : 0;
                out.write(IDS);
                out.write(first.length() - from << 1 | from);
                for (Object x : l) {
                    String s = ((String) x).substring(from);
                    if (s.length() % 2 == 1) s += "0";
                    for (int i = 0; i < s.length(); i += 2) out.write(Integer.parseInt(s.substring(i, i + 2), 16));
                }
            } else if (strings) {
                out.write(STRINGS);
                for (Object x : l) text((String) x);
            } else {
                out.write(MIXED);
                for (Object x : l) value(x);
            }
        }

        private static boolean divides(List<Object> l, long unit) {
            for (Object x : l) if (((Number) x).longValue() % unit != 0) return false;
            return true;
        }
    }

    private static final class Reader {
        private final byte[] in;
        private final int most;
        private final List<String> known = new ArrayList<>(Arrays.asList(WORDS));
        private int at, cells;
        private long signs;

        Reader(byte[] in, int most) {
            this.in = in;
            this.most = most;
        }

        private int next() {
            return in[at++] & 255;
        }

        private long number() {
            long n = 0;
            for (int s = 0; s < 64; s += 7) {
                int b = next();
                n |= (long) (b & 127) << s;
                if (b < 128) return n;
            }
            throw new IllegalArgumentException();
        }

        private long signed() {
            long n = number();
            return n >>> 1 ^ -(n & 1);
        }

        /** Eine Anzahl. Wenige Byte dürfen keine riesige Tabelle ergeben. */
        private int many() {
            long n = number();
            if (n < 0 || n > CELLS || (cells += (int) n) > CELLS) throw new IllegalArgumentException();
            return (int) n;
        }

        private String text() {
            long k = number();
            if (k >= KNOWN) return used(known.get((int) Math.min(k - KNOWN, Integer.MAX_VALUE)));
            String s;
            if (k == STEPS) {
                StringBuilder b = new StringBuilder();
                long last = 0;
                for (int n = many(), i = 0; i < n; i++) b.append(i == 0 ? "" : ",").append(last += signed());
                s = b.toString();
            } else {
                long n = number();
                if (n < 0 || n > in.length - at) throw new IllegalArgumentException();
                s = new String(in, at, (int) n, StandardCharsets.UTF_8);
                at += (int) n;
            }
            known.add(s);
            return used(s);
        }

        /** Auch wiederholte Wörter zählen, sonst würde aus wenig sehr viel. */
        private String used(String s) {
            if ((signs += s.length()) > 4L * most) throw new IllegalArgumentException();
            return s;
        }

        Object value(int deep) throws JSONException {
            if (deep > DEEP) throw new IllegalArgumentException();
            int type = next();
            switch (type) {
                case NULL:
                    return JSONObject.NULL;
                case NO:
                case YES:
                    return type == YES;
                case WHOLE:
                    return whole(signed());
                case BROKEN:
                    return Double.parseDouble(text());
                case TEXT:
                    return text();
                case OBJECT: {
                    JSONObject o = new JSONObject();
                    for (int n = many(), i = 0; i < n; i++) {
                        String k = text();
                        o.put(k, value(deep + 1));
                    }
                    return o;
                }
                case LIST: {
                    JSONArray a = new JSONArray();
                    for (int n = many(), i = 0; i < n; i++) a.put(value(deep + 1));
                    return a;
                }
                case TABLE: {
                    int n = many(), cols = many();
                    JSONObject[] rows = new JSONObject[n];
                    for (int i = 0; i < n; i++) rows[i] = new JSONObject();
                    for (int c = 0; c < cols; c++) {
                        String k = text();
                        List<Integer> here = new ArrayList<>();
                        boolean all = next() == 1;
                        for (int i = 0, bits = 0; i < n; i++) {
                            if (!all && (i & 7) == 0) bits = next();
                            if (all || (bits >> (i & 7) & 1) != 0) here.add(i);
                        }
                        List<Object> l = column(here.size(), deep);
                        for (int i = 0; i < l.size(); i++) rows[here.get(i)].put(k, l.get(i));
                    }
                    JSONArray a = new JSONArray();
                    for (JSONObject o : rows) a.put(o);
                    return a;
                }
                case ROWS: {
                    int n = many(), wide = many();
                    JSONArray[] rows = new JSONArray[n];
                    for (int i = 0; i < n; i++) rows[i] = new JSONArray();
                    for (int c = 0; c < wide; c++) {
                        List<Object> l = column(n, deep);
                        for (int i = 0; i < n; i++) rows[i].put(l.get(i));
                    }
                    JSONArray a = new JSONArray();
                    for (JSONArray x : rows) a.put(x);
                    return a;
                }
                default:
                    throw new IllegalArgumentException();
            }
        }

        private static Object whole(long n) {
            if (n == (int) n) return (int) n;
            return n;
        }

        private List<Object> column(int n, int deep) throws JSONException {
            if ((cells += n) > CELLS) throw new IllegalArgumentException();
            List<Object> l = new ArrayList<>();
            int type = next();
            if (type == NUMBERS) {
                long unit = UNITS[next()], last = 0;
                for (int i = 0; i < n; i++) l.add(whole((last += signed()) * unit));
            } else if (type == FLAGS) {
                for (int i = 0; i < n; i++) l.add(next() == 1);
            } else if (type == IDS) {
                int head = next(), size = head >> 1;
                for (int i = 0; i < n; i++) {
                    StringBuilder b = new StringBuilder();
                    for (int k = 0; k < size; k += 2) {
                        int x = next();
                        b.append(Character.forDigit(x >> 4, 16)).append(Character.forDigit(x & 15, 16));
                    }
                    l.add((head & 1) == 1 ? "~" + b.substring(0, size) : b.substring(0, size));
                }
            } else if (type == STRINGS) {
                for (int i = 0; i < n; i++) l.add(text());
            } else if (type == MIXED) {
                for (int i = 0; i < n; i++) l.add(value(deep + 1));
            } else throw new IllegalArgumentException();
            return l;
        }
    }
}
