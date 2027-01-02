package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Verschlüsselte Datei nach dem Vorbild von Passwortmanagern: Ein zufälliger Schlüssel verschlüsselt den Inhalt (AES-256-GCM).
 * Dieser Schlüssel liegt selbst verschlüsselt in der Datei, einmal je Schloss: Passwort, Einladungscode oder „offen“.
 * Das offene Schloss kennt jede Zwergentakt-App. Es verhindert nur, dass der Inhalt lesbar in der Datei steht.
 */
final class Vault {
    static final String PASSWORD = "password", CODE = "code", OPEN = "open";
    /** Bis Dateiversion 5 stand alles lesbar da. Ältere Apps bitten bei 6 um ein Update und lassen die Datei in Ruhe. */
    private static final int VERSION = 6;
    private static final int ROUNDS = 600_000, MOST = 5_000_000;
    private static final int CODE_LENGTH = 20;
    private static final String LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final Pattern GROUPS = Pattern.compile("(?<![A-Z0-9])[2-9A-HJ-NP-Z]{4}(?:-[2-9A-HJ-NP-Z]{4}){4}(?![A-Z0-9])");
    private static final SecureRandom RANDOM = new SecureRandom();

    private Vault() {}

    /** Es fehlt ein Passwort oder Einladungscode. */
    static final class Locked extends Exception {
        final boolean password, code;

        Locked(boolean password, boolean code) {
            this.password = password;
            this.code = code;
        }
    }

    /** Ein Schloss mit dem Schlüssel, der es öffnet. */
    static final class Lock {
        final String type;
        final byte[] salt, key;
        final int rounds;

        Lock(String type, byte[] salt, int rounds, byte[] key) {
            this.type = type;
            this.salt = salt;
            this.rounds = rounds;
            this.key = key;
        }
    }

    // ---------------------------------------------------------------- Schlösser

    /** Rechnet mit Absicht lange, damit Ausprobieren teuer ist. Nicht auf dem Hauptthread aufrufen. */
    static Lock password(String password) {
        byte[] salt = random(16);
        return new Lock(PASSWORD, salt, ROUNDS, stretch(password, salt, ROUNDS));
    }

    static Lock code(String code) {
        byte[] salt = random(16);
        return new Lock(CODE, salt, 0, mac(code, salt));
    }

    static Lock open() {
        byte[] salt = random(16);
        return new Lock(OPEN, salt, 0, mac(OPEN, salt));
    }

    /** So steht das Schlüsselpaar eines Geräts unter den bekannten Codes, nur im Speicher der App. */
    private static final String PAIR = "paar ";
    static final String OWN = "own", INVITE = "invite";

    static String pair(byte[][] pair) {
        return PAIR + text(pair[0]);
    }

    /** Schloss für ein Gerät: Zumachen kann es jeder, aufmachen nur der geheime Schlüssel dazu. */
    static Lock own(byte[] pub) throws GeneralSecurityException {
        byte[][] once = Curve.pair();
        return new Lock(OWN, once[1], 0, Pact.derive(Pact.shared(once, pub), once[1], "Datei"));
    }

    /** Dasselbe für eine offene Einladung. box enthält deren geheimen Schlüssel, und den öffnet der Code. */
    static Lock invite(byte[] pub, byte[] box) throws GeneralSecurityException {
        Lock l = own(pub);
        return new Lock(INVITE, Pact.join(l.salt, box), 0, l.key);
    }

    private static byte[] own(byte[] priv, byte[] once) throws GeneralSecurityException {
        return Pact.derive(Pact.shared(new byte[][] {priv}, once), once, "Datei");
    }

    /** Verschlossen mit einem Einladungscode: Zufall und Inhalt. */
    static byte[] box(String code, byte[] data) throws GeneralSecurityException {
        byte[] salt = random(16);
        return Pact.join(salt, encrypt(mac(code, salt), new byte[12], data));
    }

    /** null = falscher Code. */
    static byte[] unbox(String code, byte[] box) {
        if (box.length < 32) return null;
        try {
            return decrypt(mac(code, Arrays.copyOf(box, 16)), new byte[12], Arrays.copyOfRange(box, 16, box.length));
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    static byte[] stretch(String password, byte[] salt, int rounds) {
        // Dasselbe Zeichen kann je nach Tastatur verschieden gespeichert sein, etwa ä.
        char[] p = java.text.Normalizer.normalize(password, java.text.Normalizer.Form.NFC).toCharArray();
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(p, salt, rounds, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Genügt für Einladungscodes, weil sie zufällig und lang genug sind. */
    private static byte[] mac(String secret, byte[] salt) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return m.doFinal(salt);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- Einladungscode

    /** Neuer Einladungscode aus fünf Gruppen, knapp 100 Bit Zufall. */
    static String newCode() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            if (i > 0 && i % 4 == 0) b.append('-');
            b.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        }
        return b.toString();
    }

    /** Findet den Code in einer Eingabe oder kopierten Nachricht, null = keiner. */
    static String readCode(String text) {
        String t = text.toUpperCase(Locale.ROOT);
        Matcher m = GROUPS.matcher(t);
        if (m.find()) return m.group();
        t = t.replaceAll("[^A-Z0-9]", "");
        if (!t.matches("[2-9A-HJ-NP-Z]{" + CODE_LENGTH + "}")) return null;
        return t.replaceAll("(.{4})(?=.)", "$1-");
    }

    // ---------------------------------------------------------------- Datei

    static boolean sealed(String text) {
        if (Zwergenfile.is(text)) return true;
        try {
            return new JSONObject(text).has("vault");
        } catch (JSONException e) {
            return false;
        }
    }

    /** app ist die Kennung der Datei, damit ältere Apps sie erkennen. */
    static String seal(String app, String text, List<Lock> locks) {
        return seal(app, text, locks, 1);
    }

    /** kind 2: gemeinsame Datei ab Version 5.0. Ältere Apps bitten dann um ein Update, statt nach einem Code zu fragen. */
    static String seal(String app, String text, List<Lock> locks, int kind) {
        if (locks.isEmpty()) throw new IllegalArgumentException("Kein Schloss");
        try {
            byte[] key = random(32), iv = random(12);
            return head(app, VERSION, kind, locks, key).put("iv", text(iv)).put("data", text(crypt(Cipher.ENCRYPT_MODE, key, iv, zip(text)))).toString();
        } catch (JSONException | GeneralSecurityException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Der lesbare Teil: für wen die Datei ist und je Schloss der Schlüssel, damit verschlüsselt. */
    static JSONObject head(String app, int version, int kind, List<Lock> locks, byte[] key) throws JSONException, GeneralSecurityException {
        if (locks.isEmpty()) throw new IllegalArgumentException("Kein Schloss");
        JSONArray l = new JSONArray();
        for (Lock x : locks) {
            byte[] v = random(12);
            l.put(new JSONObject().put("type", x.type).put("salt", text(x.salt)).put("rounds", x.rounds).put("iv", text(v))
                    .put("key", text(crypt(Cipher.ENCRYPT_MODE, x.key, v, key))));
        }
        return new JSONObject().put("app", app).put("version", version).put("vault", kind).put("locks", l);
    }

    static byte[] encrypt(byte[] key, byte[] iv, byte[] data) throws GeneralSecurityException {
        return crypt(Cipher.ENCRYPT_MODE, key, iv, data);
    }

    static byte[] decrypt(byte[] key, byte[] iv, byte[] data) throws GeneralSecurityException {
        return crypt(Cipher.DECRYPT_MODE, key, iv, data);
    }

    /** Prüfsumme eines Fachs. */
    static byte[] mark(byte[] data) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec("zwergenfile".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return m.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Öffnet mit allem, was dieses Handy schon kennt. Dateien von früher stehen lesbar da und kommen unverändert zurück. */
    static String open(String text, Collection<String> codes, Lock password) throws JSONException, Locked {
        return open(text, codes, password, null);
    }

    /** Öffnet mit einer Eingabe. Rechnet bei Passwörtern lange. */
    static String open(String text, String typed) throws JSONException, Locked {
        String code = readCode(typed);
        return open(text, code == null ? java.util.Collections.emptyList() : java.util.Collections.singleton(code), null, typed);
    }

    private static String open(String text, Collection<String> codes, Lock password, String typed) throws JSONException, Locked {
        boolean parts = Zwergenfile.is(text);
        JSONObject o = parts ? Zwergenfile.head(text) : new JSONObject(text);
        if (!o.has("vault")) return text;
        if (o.getInt("vault") > (parts ? 4 : 2)) throw new JSONException("Neuere Version");
        boolean askPassword = false, askCode = false;
        try {
            JSONArray locks = o.getJSONArray("locks");
            for (int i = 0; i < locks.length(); i++) {
                JSONObject l = locks.getJSONObject(i);
                String type = l.getString("type");
                byte[] salt = bytes(l, "salt"), key = null;
                if (type.equals(OPEN)) {
                    key = unlock(l, mac(OPEN, salt));
                } else if (type.equals(CODE)) {
                    askCode = true;
                    for (String c : codes) if (key == null && !c.isEmpty()) key = unlock(l, mac(c, salt));
                } else if (type.equals(OWN)) {
                    askCode = true;
                    for (String c : codes) if (key == null && c.startsWith(PAIR)) key = unlock(l, own(Base64.getDecoder().decode(c.substring(PAIR.length())), salt));
                } else if (type.equals(INVITE)) {
                    askCode = true;
                    for (String c : codes) {
                        byte[] priv = key != null || c.isEmpty() || c.startsWith(PAIR) ? null : unbox(c, Arrays.copyOfRange(salt, 64, salt.length));
                        if (priv != null) key = unlock(l, own(Arrays.copyOf(priv, 32), Arrays.copyOf(salt, 64)));
                    }
                } else if (type.equals(PASSWORD)) {
                    askPassword = true;
                    int rounds = l.getInt("rounds");
                    if (rounds < 1 || rounds > MOST) throw new JSONException("Beschädigt");
                    if (password != null && Arrays.equals(salt, password.salt) && rounds == password.rounds) key = unlock(l, password.key);
                    if (key == null && typed != null && !typed.isEmpty()) key = unlock(l, stretch(typed, salt, rounds));
                }
                if (key != null) return parts ? Zwergenfile.open(text, o, key) : unzip(crypt(Cipher.DECRYPT_MODE, key, bytes(o, "iv"), bytes(o, "data")));
            }
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            throw new JSONException("Beschädigt");
        }
        if (!askPassword && !askCode) throw new JSONException("Beschädigt");
        throw new Locked(askPassword, askCode);
    }

    /** null = falscher Schlüssel. */
    private static byte[] unlock(JSONObject lock, byte[] key) throws JSONException, GeneralSecurityException {
        try {
            return crypt(Cipher.DECRYPT_MODE, key, bytes(lock, "iv"), bytes(lock, "key"));
        } catch (AEADBadTagException e) {
            return null;
        }
    }

    private static byte[] crypt(int mode, byte[] key, byte[] iv, byte[] data) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        return c.doFinal(data);
    }

    static byte[] random(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }

    static String text(byte[] b) {
        return Base64.getEncoder().encodeToString(b);
    }

    private static byte[] bytes(JSONObject o, String name) throws JSONException {
        return Base64.getDecoder().decode(o.getString(name));
    }

    static byte[] zip(String s) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(s.getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    static String unzip(byte[] b) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(b))) {
            byte[] part = new byte[16384];
            for (int n; (n = z.read(part)) > 0; ) out.write(part, 0, n);
        }
        return out.toString("UTF-8");
    }
}
