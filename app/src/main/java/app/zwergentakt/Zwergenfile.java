package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Das Dateiformat .zwergenfile ab Version 6.0 für gemeinsame Dateien und Sicherungen.
 *
 * Aufbau: Kennung, Länge des Kopfes (4 Bytes), Kopf mit den Schlössern wie in Vault, dahinter verschlüsselt das Verzeichnis und die Fächer.
 * Je Kind und Jahr gibt es ein Fach, ältere Jahre liegen zu je fünf zusammen. Jedes Fach ist für sich gepackt und verschlüsselt (AES-256-GCM).
 * Darin stehen gleiche Angaben hintereinander, als CBOR nach RFC 8949. Der Rest der App arbeitet weiter mit dem Inhalt als JSON.
 *
 * Alles hier ist verlustfrei: Jede Angabe, Kennung und Änderungszeit kommt genau so wieder heraus. Nur die Reihenfolge der Einträge ist eine andere.
 */
final class Zwergenfile {
    /** Endung und Art für die Dateiauswahl. Android kennt die Endung nicht und lässt den Namen deshalb in Ruhe. */
    static final String END = ".zwergenfile", TYPE = "application/octet-stream";
    /** Diese Versionsnummer liest das Format als erste. */
    static final int FIRST = 57;
    private static final String MAGIC = "ZWERGENFILE\n";
    private static final int VERSION = 8;
    /** Größer wird keine echte Datei. Eine manipulierte soll das Handy nicht füllen. */
    private static final int MOST = 200_000_000;
    /** Steht im Gerüst dort, wo die Einträge aus den Fächern hinkommen. */
    private static final Object HERE = new Object();
    /** Name des Fachs mit dem Gerüst: alles, was kein Eintrag mit Änderungszeit ist. */
    private static final String FRAME = "";
    /** Bauart einer Liste: Objekte, Schlafzeiten als Feld von Werten, gelöschte Kennungen. */
    private static final int OBJECTS = 0, FIELDS = 1, GONE = 2;
    /** Bauart einer Spalte: beliebige Werte, Abstände zwischen Zahlen, Kennungen zu je acht Bytes. */
    private static final int PLAIN = 0, STEPS = 1, IDS = 2;

    /** Zuletzt gelesene Fächer als fertiger Text. Was sich nicht geändert hat, wird nicht noch einmal entpackt. */
    private static Map<String, Map<String, String>> known = new HashMap<>();

    private Zwergenfile() {}

    /** Im Speicher steht die Datei als Text mit einem Zeichen je Byte, damit alte und neue Dateien denselben Weg gehen. */
    static boolean is(String file) {
        return file.startsWith(MAGIC);
    }

    /** Der Inhalt einer Datei so, wie die App damit arbeitet. */
    static String text(byte[] file) {
        byte[] m = MAGIC.getBytes(StandardCharsets.UTF_8);
        boolean ours = file.length > m.length && Arrays.equals(Arrays.copyOf(file, m.length), m);
        return new String(file, ours ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8);
    }

    static byte[] bytes(String file) {
        return file.getBytes(is(file) ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8);
    }

    // ---------------------------------------------------------------- Verschlüsselte Datei

    static String seal(String app, String json, List<Vault.Lock> locks) {
        return seal(app, json, locks, 3);
    }

    /** kind 4: Familie mit eigenem Schlüssel je Person, siehe Guard. */
    static String seal(String app, String json, List<Vault.Lock> locks, int kind) {
        try {
            byte[] key = Vault.random(32);
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            List<Object> index = new ArrayList<>();
            for (Map.Entry<String, byte[]> p : pack(json).entrySet()) {
                byte[] iv = Vault.random(12), safe = Vault.encrypt(key, iv, deflate(p.getValue()));
                index.add(Arrays.<Object>asList(p.getKey(), (long) safe.length, (long) p.getValue().length, iv, Vault.mark(p.getValue())));
                body.write(safe, 0, safe.length);
            }
            Out list = new Out();
            list.value(index);
            byte[] iv = Vault.random(12), dir = Vault.encrypt(key, iv, deflate(list.bytes()));
            byte[] head = Vault.head(app, VERSION, kind, locks, key).put("iv", Vault.text(iv)).put("dir", dir.length).put("size", list.bytes().length).toString().getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] m = MAGIC.getBytes(StandardCharsets.UTF_8);
            out.write(m, 0, m.length);
            for (int i = 24; i >= 0; i -= 8) out.write(head.length >> i);
            out.write(head, 0, head.length);
            out.write(dir, 0, dir.length);
            byte[] all = body.toByteArray();
            out.write(all, 0, all.length);
            return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
        } catch (JSONException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Der lesbare Kopf mit den Schlössern. */
    static JSONObject head(String file) throws JSONException {
        return new JSONObject(new String(cut(file.getBytes(StandardCharsets.ISO_8859_1), MAGIC.length() + 4, headSize(file)), StandardCharsets.UTF_8));
    }

    private static int headSize(String file) throws JSONException {
        int n = 0, at = MAGIC.length();
        if (file.length() < at + 4) throw new JSONException("Beschädigt");
        for (int i = 0; i < 4; i++) n = n << 8 | file.charAt(at + i) & 255;
        return n;
    }

    private static byte[] cut(byte[] b, int from, int size) throws JSONException {
        if (from < 0 || size < 0 || size > b.length - from) throw new JSONException("Beschädigt");
        return Arrays.copyOfRange(b, from, from + size);
    }

    /** Liest mit dem Schlüssel der Datei den ganzen Inhalt. Fehlt ein Fach oder ist eines verändert, gibt es einen Fehler statt eines halben Standes. */
    static String open(String file, JSONObject head, byte[] key) throws JSONException, GeneralSecurityException {
        try {
            byte[] all = file.getBytes(StandardCharsets.ISO_8859_1);
            int at = MAGIC.length() + 4 + headSize(file), dir = head.getInt("dir");
            byte[] index = inflate(Vault.decrypt(key, java.util.Base64.getDecoder().decode(head.getString("iv")), cut(all, at, dir)), head.getInt("size"));
            at += dir;
            Map<String, Map<String, String>> next = new HashMap<>();
            Map<String, Map<String, String>> parts = new TreeMap<>();
            byte[] frame = null;
            Map<String, Map<String, String>> before = known;
            for (Object o : (List<?>) new In(index).value()) {
                List<?> x = (List<?>) o;
                String name = (String) x.get(0);
                byte[] mark = (byte[]) x.get(4);
                int size = (int) (long) (Long) x.get(1), plain = (int) (long) (Long) x.get(2);
                byte[] safe = cut(all, at, size);
                at += size;
                String same = name + "\n" + Vault.text(mark);
                Map<String, String> part = before.get(same);
                if (part == null) {
                    byte[] data = inflate(Vault.decrypt(key, (byte[]) x.get(3), safe), plain);
                    if (!Arrays.equals(mark, Vault.mark(data))) throw new JSONException("Beschädigt");
                    if (name.equals(FRAME)) {
                        frame = data;
                        continue;
                    }
                    part = rows(data);
                }
                next.put(same, part);
                parts.put(name, part);
            }
            if (frame == null || at != all.length) throw new JSONException("Beschädigt");
            known = next;
            return unpack(frame, parts);
        } catch (DataFormatException | RuntimeException e) {
            throw new JSONException("Beschädigt");
        }
    }

    private static byte[] deflate(byte[] b) {
        Deflater d = new Deflater(9, true);
        d.setInput(b);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[16384];
        while (!d.finished()) out.write(part, 0, d.deflate(part));
        d.end();
        return out.toByteArray();
    }

    private static byte[] inflate(byte[] b, int size) throws DataFormatException, JSONException {
        if (size < 0 || size > MOST) throw new JSONException("Beschädigt");
        // Ohne Kopf braucht das Entpacken laut Android ein Byte mehr.
        Inflater i = new Inflater(true);
        i.setInput(Arrays.copyOf(b, b.length + 1));
        byte[] out = new byte[size];
        int n = 0;
        while (n < size) {
            int k = i.inflate(out, n, size - n);
            if (k <= 0) break;
            n += k;
        }
        i.end();
        if (n != size) throw new JSONException("Beschädigt");
        return out;
    }

    // ---------------------------------------------------------------- Zerlegen in Fächer

    private static final class Row {
        String id = "";
        long mod;
        Map<String, Object> values = new TreeMap<>();
    }

    private static final class Table {
        final String owner, name;
        final int type;
        final List<Row> rows = new ArrayList<>();

        Table(String owner, String name, int type) {
            this.owner = owner;
            this.name = name;
            this.type = type;
        }
    }

    /** Derselbe Inhalt ergibt immer dieselben Fächer, unabhängig von der Reihenfolge der Einträge. */
    static TreeMap<String, byte[]> pack(String json) throws JSONException {
        List<Table> tables = new ArrayList<>();
        Out frame = new Out();
        frame.value(frame(new JSONObject(json), "", tables));
        int now = 0;
        for (Table t : tables) for (Row r : t.rows) now = Math.max(now, year(r.mod));
        TreeMap<String, TreeMap<String, Table>> split = new TreeMap<>();
        for (Table t : tables) for (Row r : t.rows) {
            int y = year(r.mod);
            // Die Jahreszahl steht vorn, damit die Fächer der Reihe nach liegen.
            String part = String.format(java.util.Locale.ROOT, "%05d", y >= now - 1 ? y : y / 5 * 5) + t.owner;
            split.computeIfAbsent(part, k -> new TreeMap<>()).computeIfAbsent(t.name, k -> new Table(t.owner, t.name, t.type)).rows.add(r);
        }
        TreeMap<String, byte[]> out = new TreeMap<>();
        out.put(FRAME, frame.bytes());
        for (Map.Entry<String, TreeMap<String, Table>> p : split.entrySet()) {
            Out o = new Out();
            o.head(4, p.getValue().size());
            for (Table t : p.getValue().values()) table(o, t);
            out.put(p.getKey(), o.bytes());
        }
        return out;
    }

    /** Ob zwei Stände dasselbe enthalten, auch in anderer Reihenfolge. */
    static boolean same(String a, String b) throws JSONException {
        TreeMap<String, byte[]> x = pack(a), y = pack(b);
        if (!x.keySet().equals(y.keySet())) return false;
        for (Map.Entry<String, byte[]> e : x.entrySet()) if (!Arrays.equals(e.getValue(), y.get(e.getKey()))) return false;
        return true;
    }

    private static int year(long mod) {
        return mod <= 0 ? 0 : Math.min(99_999, LocalDate.ofEpochDay(Math.min(mod / SleepMath.DAY, 36_000_000)).getYear());
    }

    private static String path(String owner, String name) {
        return owner + "/" + name.replace("~", "~0").replace("/", "~1");
    }

    /** Das Gerüst ohne die Einträge. Sie kommen nach tables. */
    private static Object frame(Object v, String path, List<Table> tables) throws JSONException {
        if (v instanceof JSONArray) {
            List<Object> l = new ArrayList<>();
            for (int i = 0; i < ((JSONArray) v).length(); i++) l.add(frame(((JSONArray) v).get(i), path(path, i + ""), tables));
            return l;
        }
        if (!(v instanceof JSONObject)) return v;
        JSONObject o = (JSONObject) v;
        TreeMap<String, Object> m = new TreeMap<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) {
            String k = i.next();
            Object x = o.get(k);
            Table t = table(x, path, k);
            if (t != null) tables.add(t);
            m.put(k, t != null ? HERE : frame(x, path(path, k), tables));
        }
        return m;
    }

    private static boolean whole(Object o) {
        return o instanceof Integer || o instanceof Long;
    }

    /** Eine Liste von Einträgen mit Kennung und Änderungszeit, sonst null. */
    private static Table table(Object v, String owner, String name) throws JSONException {
        if (name.equals("gone") && v instanceof JSONObject && ((JSONObject) v).length() > 0) {
            Table t = new Table(owner, name, GONE);
            for (Iterator<String> i = ((JSONObject) v).keys(); i.hasNext(); ) {
                Row r = new Row();
                r.id = i.next();
                Object mod = ((JSONObject) v).get(r.id);
                if (!whole(mod)) return null;
                r.mod = ((Number) mod).longValue();
                r.values.put("id", r.id);
                r.values.put("mod", r.mod);
                t.rows.add(r);
            }
            return sort(t);
        }
        if (!(v instanceof JSONArray) || ((JSONArray) v).length() == 0) return null;
        JSONArray a = (JSONArray) v;
        boolean fields = name.equals("sleeps");
        Table t = new Table(owner, name, fields ? FIELDS : OBJECTS);
        for (int i = 0; i < a.length(); i++) {
            Row r = new Row();
            Object id, mod;
            if (fields) {
                JSONArray x = a.optJSONArray(i);
                if (x == null || x.length() != 7) return null;
                id = x.get(3);
                mod = x.get(4);
                for (int k = 0; k < 7; k++) r.values.put(k + "", tree(x.get(k)));
            } else {
                JSONObject x = a.optJSONObject(i);
                if (x == null) return null;
                id = x.opt("id");
                mod = x.opt("mod");
                for (Iterator<String> k = x.keys(); k.hasNext(); ) {
                    String key = k.next();
                    r.values.put(key, tree(x.get(key)));
                }
            }
            if (!(id instanceof String) || !whole(mod)) return null;
            r.id = (String) id;
            r.mod = ((Number) mod).longValue();
            t.rows.add(r);
        }
        return sort(t);
    }

    private static Object tree(Object v) throws JSONException {
        return v instanceof JSONObject || v instanceof JSONArray ? frame(v, "", null, 0) : v;
    }

    /** Werte innerhalb eines Eintrags bleiben beieinander. */
    private static Object frame(Object v, String path, List<Table> none, int depth) throws JSONException {
        if (depth > 40) throw new JSONException("Beschädigt");
        if (v instanceof JSONArray) {
            List<Object> l = new ArrayList<>();
            for (int i = 0; i < ((JSONArray) v).length(); i++) l.add(frame(((JSONArray) v).get(i), path, none, depth + 1));
            return l;
        }
        if (!(v instanceof JSONObject)) return v;
        TreeMap<String, Object> m = new TreeMap<>();
        for (Iterator<String> i = ((JSONObject) v).keys(); i.hasNext(); ) {
            String k = i.next();
            m.put(k, frame(((JSONObject) v).get(k), path, none, depth + 1));
        }
        return m;
    }

    private static Table sort(Table t) {
        Map<Row, byte[]> twins = new java.util.IdentityHashMap<>();
        t.rows.sort((a, b) -> {
            int c = Long.compare(a.mod, b.mod);
            if (c == 0) c = a.id.compareTo(b.id);
            // Zweimal dieselbe Kennung sollte es nicht geben, die Reihenfolge steht trotzdem fest.
            return c != 0 || a == b ? c : Arrays.toString(twins.computeIfAbsent(a, Zwergenfile::raw)).compareTo(Arrays.toString(twins.computeIfAbsent(b, Zwergenfile::raw)));
        });
        return t;
    }

    private static byte[] raw(Row r) {
        Out o = new Out();
        o.value(new TreeMap<>(r.values));
        return o.bytes();
    }

    // ---------------------------------------------------------------- Spalten

    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[1-9a-f][0-9a-f]{0,15}");

    /** Eine ganze Zahl bleibt dieselbe, auch wenn sie als Kommazahl gelesen wurde. Sonst gälte ein unveränderter Stand als neu. */
    private static Object even(Object v) {
        if (!(v instanceof Number) || whole(v)) return v;
        double d = ((Number) v).doubleValue();
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? (Object) (long) d : v;
    }

    private static void table(Out o, Table t) {
        TreeSet<String> names = new TreeSet<>();
        for (Row r : t.rows) names.addAll(r.values.keySet());
        o.head(4, 4);
        o.value(t.name);
        o.value((long) t.type);
        o.value((long) t.rows.size());
        o.head(4, names.size());
        for (String n : names) {
            List<Object> at = new ArrayList<>(), values = new ArrayList<>();
            long last = 0;
            boolean ids = true, whole = true, big = false;
            for (int i = 0; i < t.rows.size(); i++) {
                if (!t.rows.get(i).values.containsKey(n)) continue;
                Object v = even(t.rows.get(i).values.get(n));
                at.add(i - last);
                last = i;
                values.add(v);
                ids &= v instanceof String && ID.matcher((String) v).matches();
                whole &= whole(v);
                big |= whole(v) && Math.abs(((Number) v).longValue()) > 100_000;
            }
            o.head(4, 4);
            o.value(n);
            if (values.size() == t.rows.size()) o.value(null);
            else o.value(at);
            if (ids) {
                byte[] b = new byte[8 * values.size()];
                for (int i = 0; i < values.size(); i++) {
                    long x = 0;
                    for (char c : ((String) values.get(i)).toCharArray()) x = x << 4 | Character.digit(c, 16);
                    for (int k = 0; k < 8; k++) b[8 * i + k] = (byte) (x >> 56 - 8 * k);
                }
                o.value((long) IDS);
                o.value(b);
            } else if (whole && big) {
                long before = 0;
                for (int i = 0; i < values.size(); i++) {
                    long x = ((Number) values.get(i)).longValue();
                    values.set(i, x - before);
                    before = x;
                }
                o.value((long) STEPS);
                o.value(values);
            } else {
                o.value((long) PLAIN);
                o.value(values);
            }
        }
    }

    /** Die Einträge eines Fachs als JSON ohne die äußeren Klammern, je Liste. */
    private static Map<String, String> rows(byte[] data) throws JSONException {
        Map<String, String> out = new TreeMap<>();
        for (Object o : (List<?>) new In(data).value()) {
            List<?> t = (List<?>) o;
            int type = (int) (long) (Long) t.get(1), n = (int) (long) (Long) t.get(2);
            if (n < 0 || n > data.length) throw new JSONException("Beschädigt");
            List<Map<String, Object>> rows = new ArrayList<>();
            for (int i = 0; i < n; i++) rows.add(new TreeMap<>());
            for (Object c : (List<?>) t.get(3)) {
                List<?> column = (List<?>) c, at = (List<?>) column.get(1);
                List<Object> values = values((int) (long) (Long) column.get(2), column.get(3));
                if (values.size() != (at == null ? n : at.size())) throw new JSONException("Beschädigt");
                long row = 0;
                for (int i = 0; i < values.size(); i++) {
                    row = at == null ? i : row + (Long) at.get(i);
                    rows.get((int) row).put((String) column.get(0), values.get(i));
                }
            }
            StringBuilder b = new StringBuilder();
            for (Map<String, Object> r : rows) {
                if (b.length() > 0) b.append(',');
                if (type == GONE) {
                    b.append(JSONObject.quote((String) r.get("id"))).append(':').append(r.get("mod"));
                } else if (type == FIELDS) {
                    b.append('[');
                    for (int k = 0; k < 7; k++) {
                        if (k > 0) b.append(',');
                        json(b, r.get(k + ""), "", null);
                    }
                    b.append(']');
                } else json(b, r, "", null);
            }
            out.put((String) t.get(0), b.toString());
        }
        return out;
    }

    private static List<Object> values(int type, Object data) throws JSONException {
        if (type == PLAIN) return new ArrayList<>((List<?>) data);
        List<Object> out = new ArrayList<>();
        if (type == STEPS) {
            long x = 0;
            for (Object o : (List<?>) data) out.add(x += (Long) o);
        } else if (type == IDS) {
            byte[] b = (byte[]) data;
            for (int i = 0; i + 8 <= b.length; i += 8) {
                long x = 0;
                for (int k = 0; k < 8; k++) x = x << 8 | b[i + k] & 255;
                out.add(Long.toHexString(x));
            }
        } else throw new JSONException("Neuere Version");
        return out;
    }

    // ---------------------------------------------------------------- Zusammensetzen

    private static String unpack(byte[] frame, Map<String, Map<String, String>> parts) throws JSONException {
        Map<String, StringBuilder> lists = new HashMap<>();
        for (Map.Entry<String, Map<String, String>> p : parts.entrySet()) for (Map.Entry<String, String> t : p.getValue().entrySet()) {
            StringBuilder b = lists.computeIfAbsent(path(p.getKey().substring(5), t.getKey()), k -> new StringBuilder());
            if (b.length() > 0) b.append(',');
            b.append(t.getValue());
        }
        StringBuilder out = new StringBuilder();
        json(out, new In(frame).value(), "", lists);
        if (!lists.isEmpty()) throw new JSONException("Beschädigt");
        return out.toString();
    }

    /** Aus den Fächern wieder der ganze Inhalt, für Prüfungen ohne Verschlüsselung. */
    static String unpack(TreeMap<String, byte[]> packed) throws JSONException {
        Map<String, Map<String, String>> parts = new TreeMap<>();
        for (Map.Entry<String, byte[]> p : packed.entrySet()) if (!p.getKey().equals(FRAME)) parts.put(p.getKey(), rows(p.getValue()));
        return unpack(packed.get(FRAME), parts);
    }

    private static void json(StringBuilder b, Object v, String path, Map<String, StringBuilder> lists) throws JSONException {
        if (v == null) b.append("null");
        else if (v instanceof String) b.append(JSONObject.quote((String) v));
        else if (v instanceof byte[]) b.append(JSONObject.quote(Vault.text((byte[]) v)));
        else if (v instanceof Double) b.append(JSONObject.numberToString((Double) v));
        else if (v instanceof List) {
            b.append('[');
            int i = 0;
            for (Object x : (List<?>) v) {
                if (i > 0) b.append(',');
                json(b, x, lists == null ? "" : path(path, i + ""), lists);
                i++;
            }
            b.append(']');
        } else if (v instanceof Map) {
            b.append('{');
            String comma = "";
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                String name = (String) e.getKey();
                b.append(comma).append(JSONObject.quote(name)).append(':');
                comma = ",";
                String at = lists == null ? "" : path(path, name);
                if (e.getValue() == HERE) {
                    StringBuilder rows = lists == null ? null : lists.remove(at);
                    if (rows == null) throw new JSONException("Beschädigt");
                    // Gelöschte Kennungen sind ein Objekt, alles andere ist eine Liste.
                    boolean object = name.equals("gone");
                    b.append(object ? '{' : '[').append(rows).append(object ? '}' : ']');
                } else json(b, e.getValue(), at, lists);
            }
            b.append('}');
        } else b.append(v);
    }

    // ---------------------------------------------------------------- CBOR nach RFC 8949, nur was hier vorkommt

    private static final class Out {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        byte[] bytes() {
            return out.toByteArray();
        }

        void head(int type, long n) {
            int size = n < 24 ? 0 : n < 0x100 ? 1 : n < 0x10000 ? 2 : n < 0x100000000L ? 4 : 8;
            out.write(type << 5 | (size == 0 ? (int) n : size == 1 ? 24 : size == 2 ? 25 : size == 4 ? 26 : 27));
            for (int i = size - 1; i >= 0; i--) out.write((int) (n >> 8 * i));
        }

        void value(Object v) {
            if (v == null || v == JSONObject.NULL) out.write(0xf6);
            else if (v == HERE) out.write(0xf7);
            else if (v instanceof Boolean) out.write((Boolean) v ? 0xf5 : 0xf4);
            else if (Zwergenfile.whole(v)) number(((Number) v).longValue());
            else if (v instanceof Number) {
                double d = ((Number) v).doubleValue();
                // JSON unterscheidet 5 und 5.0 nicht, dann soll auch dasselbe Fach entstehen.
                if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                    number((long) d);
                    return;
                }
                out.write(0xfb);
                long x = Double.doubleToLongBits(d);
                for (int i = 56; i >= 0; i -= 8) out.write((int) (x >> i));
            } else if (v instanceof byte[]) {
                head(2, ((byte[]) v).length);
                out.write((byte[]) v, 0, ((byte[]) v).length);
            } else if (v instanceof String) {
                byte[] sound = sound((String) v);
                if (sound != null) {
                    // Kennzeichen 22: gehört in Base64 zurückverwandelt.
                    out.write(0xd6);
                    value(sound);
                    return;
                }
                byte[] b = ((String) v).getBytes(StandardCharsets.UTF_8);
                head(3, b.length);
                out.write(b, 0, b.length);
            } else if (v instanceof Map) {
                head(5, ((Map<?, ?>) v).size());
                for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                    value(e.getKey());
                    value(e.getValue());
                }
            } else {
                Collection<?> l = (Collection<?>) v;
                head(4, l.size());
                for (Object x : l) value(x);
            }
        }

        private void number(long n) {
            if (n >= 0) head(0, n);
            else head(1, -1 - n);
        }

        /** Sprachnachrichten stehen in JSON als Base64, hier reichen die Bytes. */
        private static byte[] sound(String s) {
            if (s.length() < 200 || s.length() % 4 != 0) return null;
            for (int i = 0; i < 64; i++) if (s.charAt(i) == ' ' || s.charAt(i) == '\n') return null;
            try {
                byte[] b = java.util.Base64.getDecoder().decode(s);
                return Vault.text(b).equals(s) ? b : null;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private static final class In {
        private final byte[] b;
        private int at, depth;

        In(byte[] b) {
            this.b = b;
        }

        private long number(int info) throws JSONException {
            if (info < 24) return info;
            if (info > 27) throw new JSONException("Beschädigt");
            long n = 0;
            for (int i = 0; i < 1 << info - 24; i++) n = n << 8 | next();
            return n;
        }

        private int next() throws JSONException {
            if (at >= b.length) throw new JSONException("Beschädigt");
            return b[at++] & 255;
        }

        private byte[] take(long n) throws JSONException {
            if (n < 0 || n > b.length - at) throw new JSONException("Beschädigt");
            byte[] x = Arrays.copyOfRange(b, at, at + (int) n);
            at += (int) n;
            return x;
        }

        /** Zahlen als Long oder Double, Bytes, Text, Listen, Karten, true, false, null oder HERE. */
        Object value() throws JSONException {
            int x = next(), type = x >> 5, info = x & 31;
            if (type == 7) {
                if (info == 20 || info == 21) return info == 21;
                if (info == 22) return null;
                if (info == 23) return HERE;
                if (info == 27) return Double.longBitsToDouble(number(27));
                throw new JSONException("Neuere Version");
            }
            long n = number(info);
            if (type == 0) return n;
            if (type == 1) return -1 - n;
            if (type == 2) return take(n);
            if (type == 3) return new String(take(n), StandardCharsets.UTF_8);
            // Jedes Element braucht mindestens ein Byte.
            if (type != 6 && (n < 0 || n > b.length - at) || ++depth > 100) throw new JSONException("Beschädigt");
            Object out;
            if (type == 4) {
                List<Object> l = new ArrayList<>();
                for (long i = 0; i < n; i++) l.add(value());
                out = l;
            } else if (type == 5) {
                Map<String, Object> m = new TreeMap<>();
                for (long i = 0; i < n; i++) {
                    Object k = value();
                    if (!(k instanceof String)) throw new JSONException("Beschädigt");
                    m.put((String) k, value());
                }
                out = m;
            } else {
                if (n != 22) throw new JSONException("Neuere Version");
                out = value();
                if (!(out instanceof byte[])) throw new JSONException("Beschädigt");
                out = Vault.text((byte[]) out);
            }
            depth--;
            return out;
        }
    }
}
