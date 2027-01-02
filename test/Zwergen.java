package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.*;

/** Dateiformat .zwergenfile: verlustfrei, immer gleich, erkennt Beschädigungen. */
public class Zwergen {
    static int bad;

    static void check(boolean ok, String name) {
        if (!ok) bad++;
        System.out.println((ok ? "ok " : "FEHLER ") + name);
    }

    /** Einträge als Menge, denn die Reihenfolge darf sich ändern. */
    static Object plain(Object v) {
        if (v instanceof JSONObject) {
            Map<String, Object> m = new TreeMap<>();
            for (String k : ((JSONObject) v).keySet()) m.put(k, plain(((JSONObject) v).get(k)));
            return m;
        }
        if (v instanceof JSONArray) {
            List<Object> l = new ArrayList<>();
            for (Object x : (JSONArray) v) l.add(plain(x));
            boolean rows = !l.isEmpty();
            for (Object x : (JSONArray) v) rows &= x instanceof JSONObject && ((JSONObject) x).has("mod") || x instanceof JSONArray && ((JSONArray) x).length() == 7;
            if (rows) l.sort(Comparator.comparing(Object::toString));
            return l;
        }
        if (v instanceof Number) return ((Number) v).doubleValue() == ((Number) v).longValue() ? (Object) ((Number) v).longValue() : (Object) ((Number) v).doubleValue();
        return v;
    }

    static String word(Random r) {
        String[] w = {"", "Brei", "Größe 74", "„Nudeln“ mit \"Soße\"", "Zeile\nzwei\ttab", "😴 müde", "0123", "abcdef0123456789", "\\ und /", "\u2028", "مرحبا", "person-1f2e", "null", "\u0001"};
        return w[r.nextInt(w.length)];
    }

    static JSONObject row(Random r, long now) {
        JSONObject o = new JSONObject().put("id", r.nextInt(8) == 0 ? "meal-" + r.nextInt(99999) : Long.toHexString(r.nextLong() >>> r.nextInt(60))).put("mod", r.nextInt(20) == 0 ? 0 : now - (long) (r.nextDouble() * r.nextDouble() * 18 * 365 * 86400000L)).put("by", word(r));
        if (r.nextBoolean()) o.put("at", now - r.nextInt(1 << 30) * 100L);
        if (r.nextBoolean()) o.put("text", word(r));
        if (r.nextInt(3) == 0) o.put("value", r.nextInt(3) == 0 ? r.nextInt(900) : r.nextInt(9000) / 100.0);
        if (r.nextInt(4) == 0) o.put("loud", r.nextBoolean());
        if (r.nextInt(9) == 0) o.put("extra", new JSONObject().put("a", new JSONArray().put(1).put("x").put(JSONObject.NULL)).put("id", "7").put("mod", 3));
        if (r.nextInt(30) == 0) o.put("state", -r.nextInt(500000));
        if (r.nextInt(60) == 0) {
            byte[] b = new byte[600 + r.nextInt(900)];
            r.nextBytes(b);
            o.put("text", Base64.getEncoder().encodeToString(b));
        }
        return o;
    }

    static JSONObject kid(Random r, long now, int n) {
        JSONObject o = new JSONObject().put("app", "Zwergentakt-Familie").put("version", 5).put("profile", new JSONObject().put("name", word(r)).put("birthDay", 19000).put("mod", now)).put("checkups", new JSONArray().put(new JSONArray().put("U3").put(true).put(now)));
        for (String t : new String[] {"events", "things", "appointments", "stock"}) {
            JSONArray a = new JSONArray();
            for (int i = r.nextInt(4) == 0 ? n : 0; i < n; i++) a.put(row(r, now));
            o.put(t, a);
        }
        JSONArray s = new JSONArray();
        for (int i = 0; i < n; i++) s.put(new JSONArray().put(now - i * 7200000L).put(i == 0 ? 0 : now - i * 7100000L).put(r.nextInt(4)).put(Long.toHexString(r.nextLong())).put(now - i * 7000000L).put(word(r)).put(-1));
        JSONObject gone = new JSONObject();
        for (int i = 0; i < n / 5; i++) gone.put(Long.toHexString(r.nextLong()), now - i * 1000L);
        return o.put("sleeps", s).put("gone", gone);
    }

    static String message(String file, String code) {
        try {
            Vault.open(file, Collections.singleton(code), null);
            return "auf";
        } catch (Vault.Locked e) {
            return "zu";
        } catch (JSONException e) {
            return e.getMessage();
        }
    }

    static Thing person(String name, String phone, int state, long mod) {
        Thing t = Person.make(name, 0, "");
        t.log = "CODE" + (phone.isEmpty() ? "" : "\n" + phone);
        t.count = state;
        t.mod = mod;
        return t;
    }

    static Phones.Phone phone(String version, int code) {
        Phones.Phone p = new Phones.Phone();
        p.version = version;
        p.code = code;
        return p;
    }

    /** Umgestellt wird erst, wenn alle so weit sind. */
    static void move(long now) {
        Map<String, Phones.Phone> phones = new TreeMap<>();
        Map<String, Integer> known = new TreeMap<>();
        List<Thing> l = new ArrayList<>(Arrays.asList(person("Mama", "me", Person.JOINED, now), person("Kind", "", Person.ALONE, now)));
        check(Move.behind(l, known, phones, "me", now).isEmpty(), "Umstellung: allein sofort");
        l.add(person("Papa", "p", Person.JOINED, now));
        check(Move.behind(l, known, phones, "me", now).equals(Arrays.asList("Papa")), "Umstellung: unbekannte Version wartet");
        phones.put("p", phone("5.8", 56));
        check(Move.behind(l, known, phones, "me", now).equals(Arrays.asList("Papa (Version 5.8)")), "Umstellung: 5.8 wartet");
        phones.clear();
        known.put("p", 56);
        check(!Move.behind(l, known, phones, "me", now).isEmpty(), "Umstellung: 5.8 wartet auch, wenn es sich lange nicht meldet");
        known.put("p", 57);
        check(Move.behind(l, known, phones, "me", now).isEmpty(), "Umstellung: 6.0 genügt");
        phones.put("x", phone("4.1", 47));
        check(Move.behind(l, known, phones, "me", now).size() == 1, "Umstellung: Handy ohne Platz wartet");
        phones.clear();
        l.add(person("Oma", "", Person.INVITED, now));
        check(Move.behind(l, known, phones, "me", now).equals(Arrays.asList("Oma")) && Move.behind(l, known, phones, "me", now + 8 * SleepMath.DAY).isEmpty(), "Umstellung: Eingeladene zählen eine Woche");
        l.add(Person.key("ALT", 2));
        check(!Move.behind(l, known, phones, "me", now + 8 * SleepMath.DAY).isEmpty(), "Umstellung: früherer gemeinsamer Code wartet");
    }

    public static void main(String[] args) throws Exception {
        long now = 1798500000000L;
        boolean same = true, twice = true, stable = true;
        for (int seed = 0; seed < 300; seed++) {
            Random r = new Random(seed);
            JSONObject o = new JSONObject().put("app", "Zwergentakt-Familie").put("version", 7).put("home", kid(r, now, r.nextInt(12))).put("phones", new JSONObject().put("ab", new JSONObject().put("name", "A/b~c").put("at", now)));
            JSONObject kids = new JSONObject();
            for (int k = r.nextInt(4); k > 0; k--) kids.put(r.nextInt(3) == 0 ? "0" : Long.toHexString(r.nextLong()), kid(r, now, r.nextInt(40)));
            o.put("kids", kids);
            if (seed % 5 == 0) o.put("others", new JSONArray().put(kid(r, now, 9)).put(kid(r, now, 3)));
            String json = o.toString(), back = Zwergenfile.unpack(Zwergenfile.pack(json));
            same &= plain(new JSONObject(back)).equals(plain(new JSONObject(json)));
            twice &= Zwergenfile.unpack(Zwergenfile.pack(back)).equals(back) && Zwergenfile.same(json, back);
            // Andere Reihenfolge, gleiche Fächer.
            for (String k : kids.keySet()) {
                List<Object> l = new ArrayList<>(kids.getJSONObject(k).getJSONArray("events").toList());
                Collections.shuffle(l, r);
                kids.getJSONObject(k).put("events", new JSONArray(l));
            }
            stable &= Zwergenfile.same(json, new JSONObject(o.toString()).toString());
        }
        boolean even = true;
        for (long x = 1798918306830L; x < 1798918306850L; x++) even &= Zwergenfile.same("{\"things\":[{\"id\":\"a1\",\"mod\":5,\"value\":" + x + "}]}", "{\"things\":[{\"id\":\"a1\",\"mod\":5,\"value\":" + (double) x + "}]}");
        check(even, "Eine ganze Zahl bleibt dieselbe, auch als Kommazahl geschrieben");
        check(same, "300 zufällige Familien: jede Angabe kommt genau so zurück");
        check(twice, "Noch einmal gepackt ändert sich nichts");
        check(stable, "Andere Reihenfolge ergibt dieselben Fächer");

        String code = Vault.newCode(), other = Vault.newCode(), json = new JSONObject().put("app", "x").put("kids", new JSONObject().put("0", kid(new Random(1), now, 50))).toString();
        List<Vault.Lock> locks = Arrays.asList(Vault.code(other), Vault.code(code));
        String file = Zwergenfile.seal("x", json, locks);
        check(Vault.sealed(file) && Zwergenfile.is(file) && !file.contains("birthDay") && !file.contains(code), "Nichts lesbar in der Datei");
        check(Zwergenfile.same(Vault.open(file, Collections.singleton(code), null), json) && Zwergenfile.same(Vault.open(file, other), json), "Jeder Code öffnet");
        check(message(file, Vault.newCode()).equals("zu"), "Fremder Code öffnet nicht");
        check(Zwergenfile.text(Zwergenfile.bytes(file)).equals(file) && Zwergenfile.text("{\"ä\":1}".getBytes("UTF-8")).equals("{\"ä\":1}"), "Bytes und Text, alt und neu");
        Vault.Lock pw = Vault.password("vier zufällige Wörter hier");
        check(Zwergenfile.same(Vault.open(Zwergenfile.seal("x", json, Arrays.asList(pw)), "vier zufällige Wörter hier"), json), "Mit Passwort");
        int found = 0, tries = 0;
        byte[] b = Zwergenfile.bytes(file);
        Random r = new Random(5);
        for (int i = 0; i < 400; i++) {
            byte[] x = b.clone();
            x[12 + r.nextInt(b.length - 12)] ^= 1 << r.nextInt(8);
            tries++;
            String s;
            try {
                String back = Vault.open(Zwergenfile.text(x), Collections.singleton(code), null);
                // Nur im ungenutzten zweiten Schloss oder der Bezeichnung darf ein Fehler ohne Folgen sein.
                if (Zwergenfile.same(back, json)) found++;
                else System.out.println("FEHLER falscher Inhalt");
            } catch (JSONException | Vault.Locked e) {
                found++;
            }
        }
        check(found == tries, "Beschädigt: nie falscher Inhalt");
        boolean cut = true;
        for (int n : new int[] {12, 13, 16, 40, b.length / 2, b.length - 1}) cut &= message(Zwergenfile.text(Arrays.copyOf(b, n)), code).equals("Beschädigt") || n == 12 || !message(Zwergenfile.text(Arrays.copyOf(b, n)), code).equals("auf");
        check(cut, "Halb übertragene Datei wird abgelehnt");
        move(1_800_000_000_000L);
        System.out.println(bad == 0 ? "ok alles" : "FEHLER " + bad);
    }
}
