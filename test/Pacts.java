package app.zwergentakt;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Austausch zwischen Familie und Organisation: Verschlüsselung, Aufteilen auf QR-Codes und Lesen vom Bild. */
public class Pacts {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static byte[] hex(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    static boolean opens(byte[][] mine, byte[] org, byte[] b) {
        try {
            Pact.open(mine, org, b);
            return true;
        } catch (Pact.Wrong e) {
            return false;
        }
    }

    static boolean takes(byte[][] org, byte[] b) {
        try {
            Pact.take(org, b);
            return true;
        } catch (Pact.Wrong e) {
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        // NIST CAVP, ECC CDH P-256, COUNT = 0.
        byte[] their = hex("700c48f77f56584c5cc632ca65640db91b6bacce3a4df6b42ce7cc838833d287db71e509e3fd9b060ddb20ba5c51dcc5948d46fbf640dfe0441782cab85fa4ac");
        check(Arrays.equals(Curve.secret(hex("7d7dc5f71eb29ddaf80d6214632eeae03d9058af1fb6d22ed80badb62bc1a534"), their), hex("46fc62106420ff012e54a434fbdd2d25ccc5852060561e68040dd7778997bd7b")), "P-256 nach NIST");
        check(Pact.valid(their), "gültiger Punkt");
        byte[] off = their.clone();
        off[63] ^= 1;
        check(!Pact.valid(off) && !Pact.valid(new byte[64]) && !Pact.valid(new byte[10]), "kein Punkt der Kurve");
        // RFC 9285.
        check(Frames.write("Hello!!".getBytes()).equals("%69 VD92EX0") && Frames.write("base-45".getBytes()).equals("UJCLQE7W581") && Arrays.equals(Frames.read("QED8WEX0"), "ietf!".getBytes()), "Base45");
        check(Frames.read("GGW") == null && Frames.read("a00") == null && Frames.read("0") == null, "Base45 beschädigt");

        byte[][] org = Curve.pair(), other = Curve.pair(), fam = Curve.pair(), fam2 = Curve.pair();
        Pact.Org o = Pact.org(Pact.connect(org[1], 2, "Kita Sönnenschein\u202E", ""));
        check(o.name.equals("Kita Sönnenschein") && o.kind == 2 && Arrays.equals(o.pub, org[1]), "Verbindungscode");
        check(Pact.check(org[1]).matches("\\d{4} \\d{4} \\d{4}") && !Pact.check(org[1]).equals(Pact.check(other[1])), "Prüfzahl");

        byte[] gift = Pact.give(org[1], fam, new JSONObject().put("name", "Mila ÄÖ"));
        Pact.Gift g = Pact.take(org, gift);
        check(g.data.getString("name").equals("Mila ÄÖ") && Arrays.equals(g.family, fam[1]), "Übergabe");
        check(!takes(other, gift), "fremde Organisation");
        for (int i : new int[] {0, 9, 80, gift.length - 1}) {
            byte[] x = gift.clone();
            x[i] ^= 1;
            check(!takes(org, x), "verändert an " + i);
        }
        check(!new String(gift, StandardCharsets.ISO_8859_1).contains("Mila"), "nicht lesbar");
        check(!Arrays.equals(gift, Pact.give(org[1], fam, new JSONObject().put("name", "Mila ÄÖ"))), "jedes Mal anders");

        List<byte[]> many = new ArrayList<>();
        for (int i = 0; i < 25; i++) many.add(Curve.pair()[1]);
        many.add(7, fam[1]);
        many.add(fam2[1]);
        String longer = new String(new char[80]).replace("\0", "Liebe Eltern, am Freitag schließen wir früher. ");
        byte[] letter = Pact.send(org, many, new JSONObject().put("text", longer));
        check(Pact.open(fam, org[1], letter).getString("text").equals(longer) && opens(fam2, org[1], letter), "Dokument an alle");
        check(!opens(other, org[1], letter) && !opens(fam, other[1], letter), "nicht für andere");
        byte[] forged = letter.clone();
        forged[forged.length - 1] ^= 1;
        check(!opens(fam, org[1], forged) && !opens(fam, org[1], new byte[0]) && !opens(fam, org[1], new byte[20]), "gefälscht");

        // Eine Familie kennt den Inhaltsschlüssel und tauscht den Inhalt für eine andere aus.
        for (int i = 18; i < 18 + 44 * many.size(); i += 44) {
            byte[] x = letter.clone();
            x[i + 40] ^= 1;
            if (!opens(fam, org[1], x)) forged = null;
        }
        check(forged == null, "Siegel je Familie wird geprüft");

        List<String> codes = Frames.split(Pact.ORG, letter).coarse();
        check(codes.size() > 1 && Frames.split(Pact.ORG, new byte[9_500_000]) == null, "Aufteilen: " + codes.size());
        Codes reader = new Codes();
        // Der größte Inhalt, der noch ein einziger Code ist, muss auch lesbar sein.
        for (int size : new int[] {400, 900, 1200, 1532, 2044}) {
            byte[] full = new byte[size];
            new Random(size).nextBytes(full);
            List<String> one = Frames.split(Pact.ORG, full);
            com.google.zxing.common.BitMatrix q = Codes.screen(one.get(0));
            int n = q.getWidth(), f = 4, wide = (n + 8) * f;
            int[] p = new int[wide * wide];
            Arrays.fill(p, 0xFFFFFFFF);
            for (int y = 0; y < n * f; y++) for (int x = 0; x < n * f; x++) if (q.get(x / f, y / f)) p[(y + 4 * f) * wide + x + 4 * f] = 0xFF000000;
            check(one.size() == 1 && one.get(0).equals(reader.read(p, wide, wide)), "ein voller Code: " + size + " Byte, " + n + " Felder");
        }
        Frames all = new Frames();
        List<String> mixed = new ArrayList<>(codes);
        Collections.shuffle(mixed);
        for (int k = 0; k < mixed.size(); k++) {
            check(all.bytes() == null, "noch nicht fertig");
            com.google.zxing.common.BitMatrix q = Codes.screen(mixed.get(k));
            check(q.getWidth() <= 77, "Code zu fein: " + q.getWidth());
            int n = q.getWidth(), f = 5, size = (n + 8) * f;
            int[] p = new int[size * size];
            Arrays.fill(p, 0xFFFFFFFF);
            for (int y = 0; y < n * f; y++) for (int x = 0; x < n * f; x++) if (q.get(x / f, y / f)) p[(y + 4 * f) * size + x + 4 * f] = 0xFF000000;
            String read = reader.read(p, size, size);
            check(mixed.get(k).equals(read), "vom Bild gelesen");
            check(all.add(read) && !all.add(read) && all.have() == k + 1, "gesammelt");
        }
        check(all.type() == Pact.ORG && Arrays.equals(all.bytes(), letter), "zusammengesetzt");
        check(Arrays.equals(Frames.unpack(Frames.pack('O', letter)), letter), "übergeben");
        Frames two = new Frames();
        two.add(codes.get(0));
        two.add(Frames.split(Pact.FAMILY, gift).get(0));
        check(two.type() == Pact.FAMILY && Arrays.equals(two.bytes(), gift), "neuer Code beginnt von vorn");
        two = new Frames();
        String broken = Frames.split(Pact.FAMILY, gift).get(0);
        two.add(broken.substring(0, 20) + (broken.charAt(20) == '0' ? '1' : '0') + broken.substring(21));
        check(two.bytes() == null && two.have() == 0, "Lesefehler fällt auf");
        for (String s : new String[] {"", "ZT1", "ZT1F:ABCDEF:0:1:00.", "ZT1F:ABCDEF:2:1:00.", "ZT1F:ABCDEF:1:99:00.", "ZT1F:A:1:1:00."}) check(!new Frames().add(s), "Unsinn: " + s);
        System.out.println("Fehler: " + bad);
    }
}
