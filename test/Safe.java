package app.zwergentakt;

import java.util.*;

/** Verschlüsselte Dateien: Schlösser, Einladungscodes, alte Dateien und Beschädigungen. */
public class Safe {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static String tries(String text, String typed) {
        try {
            return Vault.open(text, typed);
        } catch (Vault.Locked e) {
            return "zu " + e.password + e.code;
        } catch (org.json.JSONException e) {
            return "kaputt " + e.getMessage();
        }
    }

    public static void main(String[] x) throws Exception {
        List<String> none = Collections.emptyList();
        Store s = Family.n();
        s.hasBirthDay = true;
        s.name = "Mia Übergeheim 🌙";
        s.save();
        String plain = s.backup();
        Vault.Lock pw = Vault.password("Zwölf rote Äpfel");
        String a = Vault.seal(Store.APP, plain, Arrays.asList(pw));
        ok(!a.contains("Mia") && !a.contains("birthDay") && Vault.sealed(a) && !Vault.sealed(plain), "Nichts lesbar in der Datei");
        ok(tries(a, "Zwölf rote Äpfel").equals(plain) && tries(a, "Zwo\u0308lf rote A\u0308pfel").equals(plain), "Passwort, auch mit zerlegten Umlauten");
        ok(tries(a, "zwölf rote Äpfel").equals("zu truefalse") && tries(a, "").equals("zu truefalse"), "Falsches Passwort");
        ok(Vault.open(a, none, pw).equals(plain), "Gespeicherter Schlüssel");
        ok(!a.equals(Vault.seal(Store.APP, plain, Arrays.asList(pw))), "Jedes Mal anders verschlüsselt");
        String o = Vault.seal(Store.APP, plain, Arrays.asList(Vault.open()));
        ok(!o.contains("Mia") && Vault.open(o, none, null).equals(plain), "Ohne Passwort");
        ok(Vault.open(plain, none, null).equals(plain), "Alte Sicherung bleibt lesbar");
        Store old = Family.n();
        boolean refused = false;
        try {
            old.restore(a);
        } catch (org.json.JSONException e) {
            refused = true;
        }
        ok(refused, "Ohne Entschlüsseln wird nichts eingelesen");

        String c1 = Vault.newCode(), c2 = Vault.newCode();
        ok(!c1.equals(c2) && c1.equals(Vault.readCode(c1)) && c1.equals(Vault.readCode(c1.toLowerCase().replace("-", " "))), "Code eintippen");
        ok(c1.equals(Vault.readCode("Einladungscode für Zwergentakt: " + c1 + "\nBis gleich")), "Code aus einer Nachricht");
        ok(Vault.readCode("") == null && Vault.readCode("ABCD-EFGH") == null && Vault.readCode(c1 + "2") == null, "Falsche Codes");
        String two = Vault.seal(Store.APP, plain, Arrays.asList(Vault.code(c1), Vault.code(c2)));
        ok(tries(two, c2).equals(plain) && Vault.open(two, Arrays.asList("x", c1), null).equals(plain) && tries(two, Vault.newCode()).equals("zu falsetrue"), "Mehrere Codes");
        boolean asks = false;
        try {
            Vault.open(two, Collections.singleton(""), null);
        } catch (Vault.Locked e) {
            asks = e.code;
        }
        ok(asks, "Noch kein Code auf diesem Handy");
        String fam = Vault.seal(Store.APP + Store.FAMILY, s.share(), Arrays.asList(Vault.code(c1)));
        Store b = Family.n();
        String msg = "";
        try {
            b.merge(fam);
        } catch (org.json.JSONException e) {
            msg = e.getMessage();
        }
        ok(msg.equals("Neuere Version") && b.name.isEmpty(), "Handys vor 3.2 bitten um ein Update und ändern nichts");
        b.merge(Vault.open(fam, Collections.singleton(c1), null));
        ok(b.name.equals(s.name), "Gemeinsames Profil entschlüsselt");

        org.json.JSONObject j = new org.json.JSONObject(o);
        String d = j.getString("data");
        j.put("data", (d.charAt(0) == 'A' ? "B" : "A") + d.substring(1));
        ok(tries(j.toString(), "").startsWith("kaputt"), "Beschädigter Inhalt");
        ok(tries(a.substring(0, a.length() / 2), "x").startsWith("kaputt"), "Halbe Datei");
        ok(tries(new org.json.JSONObject(o).put("vault", 2).toString(), "").equals("kaputt Neuere Version"), "Spätere Form");
        System.out.println("Fehler: " + f);
    }
}
