package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Verschlüsselter Austausch zwischen Familie und Organisation, nur über QR-Codes. Beide Seiten haben ein Schlüsselpaar (P-256).
 * Lesbar ist allein der Verbindungscode einer Organisation: ihr Name und ihr öffentlicher Schlüssel, nichts über Kinder.
 *
 * Familie an Organisation (F): Kennung der Organisation (8), Einmalschlüssel (64), verschlüsselter Schlüssel der Familie (80), Inhalt.
 * Organisation an Familien (O): Zufall (16), Anzahl (2), je Familie Kennung (4), verpackter Inhaltsschlüssel (32) und Prüfsumme (8), Inhalt.
 * Im Team ohne gemeinsame Datei: Beitritt (J) mit öffentlichem Schlüssel, Kennung und Name des Geräts. Stand (T): Schlüssel der Organisation (64), danach wie O, nur an die Geräte des Teams.
 * Direkt von Gerät zu Gerät (W): nur Zugang, Adresse und Einmalschlüssel, siehe Near und Direct. Übertragen wird derselbe verschlüsselte Inhalt.
 * Inhalte: JSON, gepackt, AES-256-GCM. Schlüssel aus dem gemeinsamen Geheimnis nach HKDF (RFC 5869).
 */
final class Pact {
    static final char CONNECT = 'C', FAMILY = 'F', ORG = 'O', JOIN = 'J', TEAM = 'T', NEAR = 'W';
    static final BigInteger P = new BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16);
    private static final BigInteger B = new BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16);
    private static final int PUBLIC = 64, PLACE = 44, MOST = 400_000, TEAM_MOST = 64_000_000;
    /** Jeder Schlüssel verschlüsselt nur ein einziges Mal, deshalb darf der Startwert fest sein. */
    private static final byte[] ZERO = new byte[12];

    private Pact() {}

    /** Nicht für diese Seite bestimmt oder beschädigt. */
    static final class Wrong extends Exception {}

    static byte[] fixed(BigInteger n) {
        byte[] b = n.toByteArray(), out = new byte[32];
        int from = Math.max(0, b.length - 32), len = b.length - from;
        System.arraycopy(b, from, out, 32 - len, len);
        return out;
    }

    static byte[] join(byte[]... all) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] b : all) out.write(b, 0, b.length);
        return out.toByteArray();
    }

    /** Ob der Schlüssel wirklich ein Punkt der Kurve ist. Ein erfundener könnte sonst etwas über den eigenen verraten. */
    static boolean valid(byte[] pub) {
        if (pub.length != PUBLIC) return false;
        BigInteger x = new BigInteger(1, Arrays.copyOf(pub, 32)), y = new BigInteger(1, Arrays.copyOfRange(pub, 32, 64));
        if (x.compareTo(P) >= 0 || y.compareTo(P) >= 0) return false;
        BigInteger right = x.multiply(x).add(P).subtract(BigInteger.valueOf(3)).multiply(x).add(B).mod(P);
        return y.multiply(y).mod(P).equals(right);
    }

    private static byte[] secret(byte[] mine, byte[] theirs) throws GeneralSecurityException {
        if (!valid(theirs)) throw new GeneralSecurityException("Schlüssel");
        return Curve.secret(mine, theirs);
    }

    /** Nur diese beiden Schlüssel kommen auf dasselbe Geheimnis, zum Nachweis des Absenders. */
    static byte[] shared(byte[][] mine, byte[] other) throws GeneralSecurityException {
        return secret(mine[0], other);
    }

    static byte[] hash(byte[] b) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] mac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key, "HmacSHA256"));
        return m.doFinal(data);
    }

    /** HKDF mit SHA-256, ein Block genügt. */
    static byte[] derive(byte[] secret, byte[] salt, String use) throws GeneralSecurityException {
        return mac(mac(salt, secret), join(use.getBytes(StandardCharsets.UTF_8), new byte[] {1}));
    }

    /** Kurze Kennung eines Schlüssels, auch für feste Eintragsnummern. */
    static String id(byte[] b) {
        StringBuilder s = new StringBuilder();
        byte[] h = hash(b);
        for (int i = 0; i < 8; i++) s.append(Character.forDigit(h[i] >> 4 & 15, 16)).append(Character.forDigit(h[i] & 15, 16));
        return s.toString();
    }

    /** Prüfzahl zum Vergleichen auf beiden Geräten. */
    static String check(byte[] pub) {
        byte[] h = hash(join("Prüfzahl".getBytes(StandardCharsets.UTF_8), pub));
        long n = 0;
        for (int i = 0; i < 6; i++) n = n << 8 | h[i] & 255;
        String s = String.valueOf(n % 1_000_000_000_000L);
        while (s.length() < 12) s = "0" + s;
        return s.substring(0, 4) + " " + s.substring(4, 8) + " " + s.substring(8);
    }

    // ---------------------------------------------------------------- Verbindungscode

    /** way = wie sie sonst noch erreichbar ist, siehe Post, leer = nur vor Ort. Es steht in der zweiten Zeile. */
    static byte[] connect(byte[] pub, int kind, String name, String way) {
        return join(pub, new byte[] {(byte) kind}, (name.replace('\n', ' ') + (way.isEmpty() ? "" : "\n" + way)).getBytes(StandardCharsets.UTF_8));
    }

    static final class Org {
        final byte[] pub;
        final int kind;
        final String name, way;

        Org(byte[] pub, int kind, String name, String way) {
            this.pub = pub;
            this.kind = kind;
            this.name = name;
            this.way = way;
        }
    }

    static Org org(byte[] b) throws Wrong {
        if (b.length < PUBLIC + 2 || b.length > PUBLIC + 1500) throw new Wrong();
        byte[] pub = Arrays.copyOf(b, PUBLIC);
        String[] s = new String(b, PUBLIC + 1, b.length - PUBLIC - 1, StandardCharsets.UTF_8).split("\n", 2);
        String name = clean(s[0], 60);
        if (!valid(pub) || name.isEmpty()) throw new Wrong();
        return new Org(pub, b[PUBLIC], name, s.length > 1 ? s[1] : "");
    }

    /** Ein Gerät, das zum Team möchte. */
    static final class Seat {
        final byte[] pub;
        final String phone, name;

        Seat(byte[] pub, String phone, String name) {
            this.pub = pub;
            this.phone = phone;
            this.name = name;
        }
    }

    static byte[] ask(byte[] pub, String phone, String name) {
        return join(pub, (phone + "\n" + name).getBytes(StandardCharsets.UTF_8));
    }

    static Seat seat(byte[] b) throws Wrong {
        if (b.length < PUBLIC + 3 || b.length > PUBLIC + 400) throw new Wrong();
        byte[] pub = Arrays.copyOf(b, PUBLIC);
        String[] s = new String(b, PUBLIC, b.length - PUBLIC, StandardCharsets.UTF_8).split("\n", 2);
        if (!valid(pub) || s.length != 2 || !s[0].matches("[0-9a-f]{1,16}")) throw new Wrong();
        return new Seat(pub, s[0], clean(s[1], 40).replace('\n', ' '));
    }

    static byte[] team(byte[][] org, List<byte[]> devices, JSONObject data) throws GeneralSecurityException {
        return join(org[1], send(org, devices, data));
    }

    /** Öffentlicher Schlüssel der Organisation, von der ein Stand (T) kommt. */
    static byte[] sender(byte[] b) throws Wrong {
        if (b.length <= PUBLIC || !valid(Arrays.copyOf(b, PUBLIC))) throw new Wrong();
        return Arrays.copyOf(b, PUBLIC);
    }

    static JSONObject hear(byte[][] device, byte[] b) throws Wrong {
        return open(device, sender(b), Arrays.copyOfRange(b, PUBLIC, b.length), TEAM_MOST);
    }

    /** Fremde Texte ohne Steuerzeichen und nicht endlos. Zeilenumbrüche bleiben. */
    static String clean(String s, int most) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < most; i++) {
            char c = s.charAt(i);
            // Unsichtbare Zeichen, die die Schreibrichtung drehen, könnten einen Namen fälschen.
            if (c == '\n' || c >= ' ' && c != 127 && !(c >= 0x202A && c <= 0x202E) && !(c >= 0x2066 && c <= 0x2069)) b.append(c);
        }
        return b.toString().trim();
    }

    // ---------------------------------------------------------------- Familie an Organisation

    static final class Gift {
        final byte[] family;
        final JSONObject data;

        Gift(byte[] family, JSONObject data) {
            this.family = family;
            this.data = data;
        }
    }

    static byte[] give(byte[] org, byte[][] mine, JSONObject data) throws GeneralSecurityException {
        byte[][] once = Curve.pair();
        byte[] tag = Arrays.copyOf(hash(org), 8), first = secret(once[0], org), head = join(tag, once[1]);
        byte[] from = Vault.encrypt(derive(first, head, "Familie"), ZERO, mine[1]);
        byte[] key = derive(join(first, secret(mine[0], org)), head, "Inhalt");
        return join(head, from, Vault.encrypt(key, ZERO, Pack.write(data)));
    }

    static Gift take(byte[][] org, byte[] b) throws Wrong {
        return take(org, b, MOST);
    }

    static Gift take(byte[][] org, byte[] b, int most) throws Wrong {
        int head = 8 + PUBLIC, body = head + PUBLIC + 16;
        try {
            if (b.length <= body || !Arrays.equals(Arrays.copyOf(b, 8), Arrays.copyOf(hash(org[1]), 8))) throw new Wrong();
            byte[] salt = Arrays.copyOf(b, head), first = secret(org[0], Arrays.copyOfRange(b, 8, head));
            byte[] family = Vault.decrypt(derive(first, salt, "Familie"), ZERO, Arrays.copyOfRange(b, head, body));
            // Nur wer den Schlüssel dieser Familie hat, kommt auf dasselbe Geheimnis.
            byte[] key = derive(join(first, secret(org[0], family)), salt, "Inhalt");
            return new Gift(family, Pack.read(Vault.decrypt(key, ZERO, Arrays.copyOfRange(b, body, b.length)), most));
        } catch (GeneralSecurityException | JSONException | IllegalArgumentException e) {
            throw new Wrong();
        }
    }

    // ---------------------------------------------------------------- Organisation an Familien

    static byte[] send(byte[][] org, List<byte[]> families, JSONObject data) throws GeneralSecurityException {
        byte[] salt = Vault.random(16), key = Vault.random(32), body = Vault.encrypt(key, ZERO, Pack.write(data));
        List<byte[]> places = new ArrayList<>();
        for (byte[] f : families) {
            byte[] s = secret(org[0], f), wrap = derive(s, salt, "Schloss").clone();
            for (int i = 0; i < 32; i++) wrap[i] ^= key[i];
            places.add(join(Arrays.copyOf(derive(s, salt, "Kennung"), 4), wrap, Arrays.copyOf(mac(derive(s, salt, "Siegel"), join(wrap, body)), 8)));
        }
        // Die Reihenfolge soll nichts über die Kinder verraten.
        java.util.Collections.shuffle(places, new java.security.SecureRandom());
        byte[] out = join(salt, new byte[] {(byte) (places.size() >> 8), (byte) places.size()});
        return join(out, join(places.toArray(new byte[0][])), body);
    }

    /** Öffnet ein Dokument mit dem eigenen Schlüssel für diese Organisation. */
    static JSONObject open(byte[][] mine, byte[] org, byte[] b) throws Wrong {
        return open(mine, org, b, MOST);
    }

    private static JSONObject open(byte[][] mine, byte[] org, byte[] b, int most) throws Wrong {
        try {
            if (b.length < 18) throw new Wrong();
            int n = (b[16] & 255) << 8 | b[17] & 255, body = 18 + n * PLACE;
            if (n == 0 || b.length <= body) throw new Wrong();
            byte[] salt = Arrays.copyOf(b, 16), s = secret(mine[0], org), tag = Arrays.copyOf(derive(s, salt, "Kennung"), 4), rest = Arrays.copyOfRange(b, body, b.length);
            for (int i = 0; i < n; i++) {
                int at = 18 + i * PLACE;
                if (!Arrays.equals(tag, Arrays.copyOfRange(b, at, at + 4))) continue;
                byte[] wrap = Arrays.copyOfRange(b, at + 4, at + 36), seal = Arrays.copyOf(mac(derive(s, salt, "Siegel"), join(wrap, rest)), 8);
                // Ohne diese Prüfung könnte eine andere Familie, die den Inhalt kennt, ein Dokument fälschen.
                if (!MessageDigest.isEqual(seal, Arrays.copyOfRange(b, at + 36, at + 44))) continue;
                byte[] key = derive(s, salt, "Schloss").clone();
                for (int k = 0; k < 32; k++) key[k] ^= wrap[k];
                return Pack.read(Vault.decrypt(key, ZERO, rest), most);
            }
        } catch (GeneralSecurityException | JSONException | IllegalArgumentException e) {
            // Wie nicht für uns bestimmt.
        }
        throw new Wrong();
    }
}
