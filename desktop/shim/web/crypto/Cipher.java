package web.crypto;

import java.util.Arrays;

/** AES-256 im Betrieb GCM nach FIPS 197 und NIST SP 800-38D, angehängt sind 16 Byte Prüfsumme. */
public final class Cipher {
    public static final int ENCRYPT_MODE = 1, DECRYPT_MODE = 2;
    private static final int[] S = new int[256], T0 = new int[256];

    static {
        int p = 1, q = 1;
        do {
            p = (p ^ p << 1 ^ (p & 0x80) / 0x80 * 0x11B) & 255;
            q ^= q << 1;
            q ^= q << 2;
            q ^= q << 4;
            q &= 255;
            if ((q & 0x80) != 0) q ^= 0x09;
            int x = q ^ turn(q, 1) ^ turn(q, 2) ^ turn(q, 3) ^ turn(q, 4);
            S[p] = (x ^ 0x63) & 255;
        } while (p != 1);
        S[0] = 0x63;
        for (int i = 0; i < 256; i++) {
            int s = S[i], d = (s << 1 ^ (s >> 7) * 0x11B) & 255;
            T0[i] = d << 24 | s << 16 | s << 8 | s ^ d;
        }
    }

    private static int turn(int x, int n) {
        return (x << n | x >> 8 - n) & 255;
    }

    private int mode, rounds;
    private int[] w;
    private byte[] iv;
    private final int[] hash = new int[4];

    private Cipher() {}

    public static Cipher getInstance(String name) throws NoSuchAlgorithmException {
        if (!name.equals("AES/GCM/NoPadding")) throw new NoSuchAlgorithmException();
        return new Cipher();
    }

    public void init(int mode, SecretKeySpec key, GCMParameterSpec p) {
        this.mode = mode;
        iv = p.iv;
        int nk = key.key.length / 4;
        rounds = nk + 6;
        w = new int[4 * (rounds + 1)];
        for (int i = 0; i < nk; i++) w[i] = word(key.key, 4 * i);
        for (int i = nk, r = 1; i < w.length; i++) {
            int t = w[i - 1];
            if (i % nk == 0) {
                t = sub(t << 8 | t >>> 24) ^ r << 24;
                r = r << 1 ^ (r >> 7) * 0x11B;
            } else if (nk > 6 && i % nk == 4) t = sub(t);
            w[i] = w[i - nk] ^ t;
        }
        int[] h = {0, 0, 0, 0};
        encrypt(h);
        System.arraycopy(h, 0, hash, 0, 4);
        table();
    }

    private static int word(byte[] b, int i) {
        return (b[i] & 255) << 24 | (b[i + 1] & 255) << 16 | (b[i + 2] & 255) << 8 | b[i + 3] & 255;
    }

    private static int sub(int x) {
        return S[x >>> 24] << 24 | S[x >> 16 & 255] << 16 | S[x >> 8 & 255] << 8 | S[x & 255];
    }

    private static int mix(int a, int b, int c, int d) {
        int x = T0[a >>> 24], y = T0[b >> 16 & 255], z = T0[c >> 8 & 255], v = T0[d & 255];
        return x ^ (y >>> 8 | y << 24) ^ (z >>> 16 | z << 16) ^ (v >>> 24 | v << 8);
    }

    private void encrypt(int[] s) {
        int a = s[0] ^ w[0], b = s[1] ^ w[1], c = s[2] ^ w[2], d = s[3] ^ w[3], k = 4;
        for (int r = 1; r < rounds; r++, k += 4) {
            int x = mix(a, b, c, d) ^ w[k], y = mix(b, c, d, a) ^ w[k + 1], z = mix(c, d, a, b) ^ w[k + 2];
            d = mix(d, a, b, c) ^ w[k + 3];
            a = x;
            b = y;
            c = z;
        }
        s[0] = last(a, b, c, d) ^ w[k];
        s[1] = last(b, c, d, a) ^ w[k + 1];
        s[2] = last(c, d, a, b) ^ w[k + 2];
        s[3] = last(d, a, b, c) ^ w[k + 3];
    }

    private static int last(int a, int b, int c, int d) {
        return S[a >>> 24] << 24 | S[b >> 16 & 255] << 16 | S[c >> 8 & 255] << 8 | S[d & 255];
    }

    /** Vielfache des Prüfschlüssels für je vier Bit. */
    private final int[][] many = new int[16][4];

    private void table() {
        int[] v = hash.clone();
        many[8] = v.clone();
        for (int i = 4; i > 0; i >>= 1) {
            half(v);
            many[i] = v.clone();
        }
        for (int i = 2; i < 16; i *= 2) for (int j = 1; j < i; j++) for (int k = 0; k < 4; k++) many[i + j][k] = many[i][k] ^ many[j][k];
    }

    private static void half(int[] v) {
        int low = v[3] & 1;
        v[3] = v[3] >>> 1 | v[2] << 31;
        v[2] = v[2] >>> 1 | v[1] << 31;
        v[1] = v[1] >>> 1 | v[0] << 31;
        v[0] = v[0] >>> 1 ^ (low == 0 ? 0 : 0xE1000000);
    }

    private static final int[] BACK = new int[16];

    static {
        for (int i = 0; i < 16; i++) {
            int[] v = {0, 0, 0, i};
            for (int k = 0; k < 4; k++) half(v);
            BACK[i] = v[0];
        }
    }

    private void multiply(int[] y) {
        int a = 0, b = 0, c = 0, d = 0;
        for (int i = 31; i >= 0; i--) {
            int back = BACK[d & 15];
            d = d >>> 4 | c << 28;
            c = c >>> 4 | b << 28;
            b = b >>> 4 | a << 28;
            a = a >>> 4 ^ back;
            int[] m = many[y[i >> 3] >>> 28 - 4 * (i & 7) & 15];
            a ^= m[0];
            b ^= m[1];
            c ^= m[2];
            d ^= m[3];
        }
        y[0] = a;
        y[1] = b;
        y[2] = c;
        y[3] = d;
    }

    private byte[] sum(byte[] data, int n) {
        int[] y = new int[4];
        for (int i = 0; i < n; i += 16) {
            for (int k = 0; k < 16 && i + k < n; k++) y[k >> 2] ^= (data[i + k] & 255) << 24 - 8 * (k & 3);
            multiply(y);
        }
        y[2] ^= n >>> 29;
        y[3] ^= n << 3;
        multiply(y);
        int[] e = counter(1);
        encrypt(e);
        for (int k = 0; k < 4; k++) y[k] ^= e[k];
        return MessageDigest.bytes(y);
    }

    private int[] counter(int n) {
        return new int[] {word(iv, 0), word(iv, 4), word(iv, 8), n};
    }

    private byte[] stream(byte[] in, int n) {
        byte[] out = new byte[n];
        for (int i = 0, c = 2; i < n; i += 16) {
            int[] e = counter(c++);
            encrypt(e);
            for (int k = 0; k < 16 && i + k < n; k++) out[i + k] = (byte) (in[i + k] ^ e[k >> 2] >>> 24 - 8 * (k & 3));
        }
        return out;
    }

    public byte[] doFinal(byte[] in) throws GeneralSecurityException {
        if (mode == ENCRYPT_MODE) {
            byte[] out = Arrays.copyOf(stream(in, in.length), in.length + 16);
            System.arraycopy(sum(out, in.length), 0, out, in.length, 16);
            return out;
        }
        int n = in.length - 16;
        if (n < 0 || !MessageDigest.isEqual(sum(in, n), Arrays.copyOfRange(in, n, in.length))) throw new AEADBadTagException();
        return stream(in, n);
    }
}
