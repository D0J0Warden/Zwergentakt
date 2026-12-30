package app.zwergentakt;

import java.util.Arrays;

/**
 * Teilt Daten auf mehrere QR-Codes auf und setzt sie wieder zusammen, in beliebiger Reihenfolge.
 * Ein Code: „ZT1“, Art, Prüfsumme, Nummer, Anzahl und Inhalt, etwa „ZT1F:K3J9QX:2:5:…“. Nur Zeichen, die ein QR-Code platzsparend ablegt.
 * Bis zur Anzahl trägt jeder Code sein eigenes Stück. Höhere Nummern sind Mischungen aus etwa der Hälfte aller Stücke:
 * Wer Codes verpasst hat, braucht ungefähr so viele Mischungen, wie Stücke fehlen, und muss nicht auf bestimmte warten.
 */
final class Frames {
    static final String START = "ZT1";
    /** Byte je Code: wenige gröbere für eine Handykamera, bei vielen Codes mehr auf einmal. */
    private static final int SMALL = 416, BIG = 896;
    /** Was hier hineinpasst, bleibt ein einziger, sehr feiner Code. Gelesen wird er mit Dense. */
    private static final int ONE = 2048;
    /** So viele Codes bleiben grob. */
    private static final int FEW = 24;
    static final int MOST = 9999;
    /** Die 45 Zeichen, die QR-Codes platzsparend ablegen, siehe RFC 9285. */
    private static final String SIGNS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:", LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private char type;
    private String mark = "";
    private int total, rank, length;
    /** Je Stück eine Zeile, in der es als erstes vorkommt: welche Stücke gemischt sind und ihr Inhalt. */
    private long[][] which = {}, data = {};

    static boolean is(String code) {
        return code.startsWith(START);
    }

    // ---------------------------------------------------------------- Zeichen

    static String write(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 2) {
            boolean two = i + 1 < b.length;
            int n = two ? (b[i] & 255) << 8 | b[i + 1] & 255 : b[i] & 255;
            s.append(SIGNS.charAt(n % 45)).append(SIGNS.charAt(n / 45 % 45));
            if (two) s.append(SIGNS.charAt(n / 2025));
        }
        return s.toString();
    }

    /** null = beschädigt. */
    static byte[] read(String s) {
        if (s.length() % 3 == 1) return null;
        byte[] out = new byte[s.length() / 3 * 2 + s.length() % 3 / 2];
        int at = 0;
        for (int i = 0; i < s.length(); i += 3) {
            boolean two = i + 2 < s.length();
            int x = SIGNS.indexOf(s.charAt(i)), y = SIGNS.indexOf(s.charAt(i + 1)), z = two ? SIGNS.indexOf(s.charAt(i + 2)) : 0, n = x + 45 * y + 2025 * z;
            if (x < 0 || y < 0 || z < 0 || n > (two ? 65535 : 255)) return null;
            if (two) out[at++] = (byte) (n >> 8);
            out[at++] = (byte) n;
        }
        return out;
    }

    private static String mark(char type, byte[] b) {
        byte[] h = Pact.hash(Pact.join(new byte[] {(byte) type}, b));
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 6; i++) s.append(LETTERS.charAt(h[i] & 31));
        return s.toString();
    }

    // ---------------------------------------------------------------- Aufteilen und zusammensetzen

    /** Die Texte der Codes. Jeder entsteht erst, wenn er gebraucht wird. */
    static final class Strip extends java.util.AbstractList<String> {
        static final Strip EMPTY = new Strip('-', new byte[0], 0, 0);
        final char type;
        final byte[] raw;
        private final String mark;
        private final long[][] parts;

        private Strip(char type, byte[] raw, int n, int size) {
            this.type = type;
            this.raw = raw;
            mark = n == 0 ? "" : mark(type, raw);
            parts = new long[n][];
            byte[] all = Arrays.copyOf(Pact.join(new byte[] {(byte) (raw.length >> 24), (byte) (raw.length >> 16), (byte) (raw.length >> 8), (byte) raw.length}, raw), n * size);
            for (int i = 0; i < n; i++) parts[i] = longs(Arrays.copyOfRange(all, i * size, (i + 1) * size));
        }

        @Override
        public int size() {
            return parts.length;
        }

        @Override
        public String get(int i) {
            return code(i + 1, parts[i]);
        }

        /** Der i-te Code beim Zeigen: erst alle Stücke, danach nur noch Mischungen. Ganz kurze Folgen wiederholen sich einfach. */
        String at(int i) {
            int n = parts.length;
            if (i < n || n < 4) return get(i % n);
            long[] sum = new long[parts[0].length], mix = mix(i + 1, n);
            for (int k = 0; k < n; k++) if ((mix[k >> 6] >> (k & 63) & 1) != 0) xor(sum, parts[k]);
            return code(i + 1, sum);
        }

        /** Dasselbe mit gröberen Feldern, für schwache Kameras. */
        Strip coarse() {
            return big() ? cut(type, raw, SMALL) : this;
        }

        boolean big() {
            return parts.length > 0 && parts[0].length * 8 > SMALL;
        }

        /** Der Punkt am Ende schützt ein Leerzeichen davor. */
        private String code(int number, long[] part) {
            return START + type + ":" + mark + ":" + number + ":" + parts.length + ":" + write(bytes(part)) + ".";
        }
    }

    /** null = zu viel. */
    static Strip split(char type, byte[] b) {
        return cut(type, b, b.length + 4 <= ONE ? ONE : (b.length + 4 + SMALL - 1) / SMALL > FEW ? BIG : SMALL);
    }

    private static Strip cut(char type, byte[] b, int size) {
        int all = b.length + 4, n = (all + size - 1) / size;
        return n > MOST ? null : new Strip(type, b, n, ((all + n - 1) / n + 7) / 8 * 8);
    }

    private static long[] longs(byte[] b) {
        long[] l = new long[b.length / 8];
        java.nio.ByteBuffer.wrap(b).asLongBuffer().get(l);
        return l;
    }

    private static byte[] bytes(long[] l) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(l.length * 8);
        b.asLongBuffer().put(l);
        return b.array();
    }

    private static void xor(long[] a, long[] b) {
        for (int i = 0; i < a.length; i++) a[i] ^= b[i];
    }

    /** Welche Stücke in einem Code stecken. Beide Geräte rechnen dasselbe aus (SplitMix64). */
    private static long[] mix(int number, int n) {
        long[] m = new long[(n + 63) / 64];
        if (number <= n) {
            m[number - 1 >> 6] = 1L << (number - 1 & 63);
            return m;
        }
        long x = number * 0x9E3779B97F4A7C15L + n;
        for (int i = 0; i < m.length; i++) {
            long z = x += 0x9E3779B97F4A7C15L;
            z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
            z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
            m[i] = z ^ z >>> 31;
        }
        if (n % 64 != 0) m[m.length - 1] &= (1L << n % 64) - 1;
        return m;
    }

    /** Nimmt einen gelesenen Code auf. true, wenn er etwas Neues brachte. Gehört er zu etwas anderem, beginnt die Sammlung von vorn. */
    boolean add(String code) {
        if (!is(code) || code.length() < 8 || !code.endsWith(".")) return false;
        String[] p = code.substring(0, code.length() - 1).split(":", 5);
        if (p.length != 5 || p[0].length() != 4 || p[1].length() != 6 || !p[2].matches("[0-9]{1,8}") || !p[3].matches("[0-9]{1,4}")) return false;
        int i = Integer.parseInt(p[2]), n = Integer.parseInt(p[3]);
        byte[] b = read(p[4]);
        if (n < 1 || i < 1 || b == null || b.length == 0 || b.length % 8 != 0 || b.length > 2048) return false;
        char t = p[0].charAt(3);
        if (t != type || !p[1].equals(mark) || n != total || b.length != length) {
            type = t;
            mark = p[1];
            length = b.length;
            clear(n);
        }
        if (rank == total) return false;
        long[] m = mix(i, n), d = longs(b);
        for (int w = 0; w < m.length; w++) while (m[w] != 0) {
            int k = w * 64 + Long.numberOfTrailingZeros(m[w]);
            if (which[k] == null) {
                which[k] = m;
                data[k] = d;
                rank++;
                return true;
            }
            xor(m, which[k]);
            xor(d, data[k]);
        }
        return false;
    }

    private void clear(int n) {
        total = n;
        rank = 0;
        which = new long[n][];
        data = new long[n][];
    }

    int total() {
        return total;
    }

    int have() {
        return rank;
    }

    char type() {
        return type;
    }

    /** Das Ganze, null = noch unvollständig oder beschädigt. Dann beginnt die Sammlung von vorn. */
    byte[] bytes() {
        if (total == 0 || rank < total) return null;
        // Von hinten ist jedes Stück schon einzeln da, wenn ein früheres es braucht.
        for (int k = total - 1; k >= 0; k--) for (int j = k + 1; j < total; j++) if ((which[k][j >> 6] >> (j & 63) & 1) != 0) {
            xor(data[k], data[j]);
            which[k][j >> 6] &= ~(1L << (j & 63));
        }
        byte[] all = new byte[total * length];
        for (int k = 0; k < total; k++) System.arraycopy(bytes(data[k]), 0, all, k * length, length);
        int n = java.nio.ByteBuffer.wrap(all).getInt();
        if (n >= 0 && n <= all.length - 4) {
            byte[] b = Arrays.copyOfRange(all, 4, 4 + n);
            if (mark(type, b).equals(mark)) return b;
        }
        clear(total);
        return null;
    }

    /** Für die Übergabe an die Seite: Art und Inhalt in einem Text. */
    static String pack(char type, byte[] b) {
        return type + java.util.Base64.getEncoder().encodeToString(b);
    }

    static byte[] unpack(String s) {
        return java.util.Base64.getDecoder().decode(s.substring(1));
    }
}
