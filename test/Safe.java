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

    /** Was dieses Handy sich merkt und womit sich seine Sicherungen auf einem neuen Handy öffnen. */
    static void keys(String plain, Vault.Lock pw, String before) throws Exception {
        android.content.Context c = new android.content.Context(new android.content.SharedPreferences()), fresh = new android.content.Context(new android.content.SharedPreferences());
        ok(!Keys.password(c) && Keys.recovery(c).isEmpty() && same(Keys.open(fresh, Keys.seal(c, plain)), plain), "Anfangs kein Passwort");
        Keys.password(c, pw);
        String code = Keys.recovery(c), file = Keys.seal(c, plain);
        ok(Keys.password(c) && code.equals(Vault.readCode(code)) && !Keys.kept(c), "Passwort gemerkt, Code erzeugt");
        ok(same(tries(file, "Zwölf rote Äpfel"), plain) && same(tries(file, code), plain) && same(Keys.open(c, file), plain), "Sicherung mit Passwort, Code und auf demselben Handy");
        String locked = "";
        try {
            Keys.open(fresh, file);
        } catch (Vault.Locked e) {
            locked = "" + e.password + e.code;
        }
        ok(locked.equals("truetrue"), "Neues Handy fragt");
        Keys.kept(c, true);
        Keys.password(c, Vault.password("ein anderes Passwort"));
        String later = Keys.seal(c, plain);
        ok(Keys.recovery(c).equals(code) && Keys.kept(c) && same(tries(later, code), plain) && tries(later, "Zwölf rote Äpfel").startsWith("zu"), "Neues Passwort, derselbe Code");
        String one = Vault.newCode(), kid = Keys.single(c, plain, one);
        ok(same(tries(kid, one), plain) && tries(kid, code).startsWith("zu"), "Ein Kind zum Weitergeben hat einen eigenen Code");
        Keys.password(c, null);
        ok(!Keys.password(c) && Keys.recovery(c).isEmpty() && !Keys.kept(c) && same(Keys.open(c, file), plain), "Ohne Passwort öffnet dieses Handy weiter ältere Sicherungen");
        ok(same(Keys.open(fresh, Keys.seal(c, plain)), plain), "Bis der Code notiert ist, sperrt sich niemand aus");
        Keys.newRecovery(c);
        Keys.kept(c, true);
        String shut = Keys.seal(c, plain);
        boolean closed = false;
        try {
            Keys.open(fresh, shut);
        } catch (Vault.Locked e) {
            closed = true;
        }
        ok(closed && same(tries(shut, Keys.recovery(c)), plain) && same(Keys.open(c, shut), plain), "Ohne Passwort öffnet nur der notierte Code");
        // Passwort aus Version 3.2: Den Code gibt es erst, wenn er zum ersten Mal angezeigt wird.
        Keys.password(c, pw);
        c.getSharedPreferences("vault", 0).edit().remove("recovery").apply();
        ok(same(tries(Keys.seal(c, plain), "Zwölf rote Äpfel"), plain), "Passwort aus Version 3.2 gilt weiter");
        Keys.newRecovery(c);
        ok(same(tries(Keys.seal(c, plain), Keys.recovery(c)), plain) && !Keys.recovery(c).equals(code), "Code nachträglich");
    }

    /** Im neuen Format darf sich nur die Reihenfolge ändern. */
    static boolean same(String a, String b) {
        try {
            return Zwergenfile.same(a, b);
        } catch (Exception e) {
            return false;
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
        ok(c1.equals(Vault.readCode("👋 Hallo Mama!\n📲 1. App installieren\n▶️ Google Play: https://play.google.com/store/apps/details?id=app.zwergentakt\n📂 3. Datei: Zwergentakt Familie Sommer.zwergenfile\n🔑 4. Diesen Code eingeben: " + c1 + "\n🔒 Nur für dich.")), "Code aus der ganzen Einladung");
        ok(Vault.readCode("") == null && Vault.readCode("ABCD-EFGH") == null && Vault.readCode(c1 + "2") == null, "Falsche Codes");
        String two = Vault.seal(Store.APP, plain, Arrays.asList(Vault.code(c1), Vault.code(c2)));
        ok(tries(two, c2).equals(plain) && Vault.open(two, Arrays.asList("x", c1), null).equals(plain) && tries(two, Vault.newCode()).equals("zu falsetrue"), "Mehrere Codes");
        String puk = Vault.newCode(), both = Vault.seal(Store.APP, plain, Arrays.asList(pw, Vault.code(puk)));
        ok(tries(both, "Zwölf rote Äpfel").equals(plain) && tries(both, puk.toLowerCase()).equals(plain) && tries(both, "Wiederherstellungscode: " + puk + "\n").equals(plain), "Wiederherstellungscode neben dem Passwort");
        ok(tries(both, Vault.newCode()).equals("zu truetrue") && tries(a, puk).equals("zu truefalse"), "Falscher Wiederherstellungscode und Sicherung ohne Code");
        keys(plain, pw, a);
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
        ok(tries(new org.json.JSONObject(o).put("vault", 3).toString(), "").equals("kaputt Neuere Version"), "Spätere Form");
        java.time.LocalDate day = java.time.LocalDate.of(2026, 12, 26);
        List<String> files = new ArrayList<>();
        for (int i = 40; i >= 0; i--) files.add(BackupAge.entry("content://x/" + i, day.minusDays(i)));
        for (int n : BackupAge.DAYS) {
            List<String> left = new ArrayList<>(files);
            left.removeAll(BackupAge.old(files, day, n));
            ok(left.size() == n && BackupAge.uri(left.get(n - 1)).equals("content://x/0"), n + " Tage aufheben");
        }
        ok(BackupAge.old(files.subList(0, 5), day, 7).size() == 2, "Nach langer Pause bleiben drei");
        List<String> plainFiles = BackupAge.dated(Arrays.asList("content://a", "content://b", "content://c", "content://d " + day), day);
        ok(plainFiles.get(0).equals("content://a 2026-12-23") && BackupAge.old(plainFiles, day, 7).isEmpty(), "Liste aus älterer Version");
        System.out.println("Fehler: " + f);
    }
}
