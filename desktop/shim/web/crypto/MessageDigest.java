package web.crypto;

/** SHA-256 nach FIPS 180-4. */
public final class MessageDigest {
    private static final int[] K = {
        0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5, 0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
        0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da, 0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85, 0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3, 0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2};
    static final int[] START = {0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19};

    private MessageDigest() {}

    public static MessageDigest getInstance(String name) throws NoSuchAlgorithmException {
        if (!name.equals("SHA-256")) throw new NoSuchAlgorithmException();
        return new MessageDigest();
    }

    public static boolean isEqual(byte[] a, byte[] b) {
        if (a.length != b.length) return false;
        int d = 0;
        for (int i = 0; i < a.length; i++) d |= a[i] ^ b[i];
        return d == 0;
    }

    private static final int[] W = new int[64];

    /** Ein Block aus 16 Zahlen. */
    static void block(int[] h, int[] m, int at) {
        int[] w = W, k = K;
        for (int i = 0; i < 16; i++) w[i] = m[at + i];
        for (int i = 16; i < 64; i++) {
            int x = w[i - 15], y = w[i - 2];
            w[i] = w[i - 16] + ((x >>> 7 | x << 25) ^ (x >>> 18 | x << 14) ^ x >>> 3) + w[i - 7] + ((y >>> 17 | y << 15) ^ (y >>> 19 | y << 13) ^ y >>> 10);
        }
        int a = h[0], b = h[1], c = h[2], d = h[3], e = h[4], f = h[5], g = h[6], j = h[7];
        for (int i = 0; i < 64; i++) {
            int t = j + ((e >>> 6 | e << 26) ^ (e >>> 11 | e << 21) ^ (e >>> 25 | e << 7)) + (e & f ^ ~e & g) + k[i] + w[i];
            int u = ((a >>> 2 | a << 30) ^ (a >>> 13 | a << 19) ^ (a >>> 22 | a << 10)) + (a & b ^ a & c ^ b & c);
            j = g;
            g = f;
            f = e;
            e = d + t;
            d = c;
            c = b;
            b = a;
            a = t + u;
        }
        h[0] += a;
        h[1] += b;
        h[2] += c;
        h[3] += d;
        h[4] += e;
        h[5] += f;
        h[6] += g;
        h[7] += j;
    }

    /** Füllt auf und rechnet weiter. before = schon verarbeitete Bytes. */
    static int[] rest(int[] h, byte[] b, int before) {
        int blocks = (b.length + 8) / 64 + 1;
        int[] m = new int[blocks * 16];
        for (int i = 0; i < b.length; i++) m[i >> 2] |= (b[i] & 255) << 24 - 8 * (i & 3);
        m[b.length >> 2] |= 0x80 << 24 - 8 * (b.length & 3);
        long bits = (before + (long) b.length) * 8;
        m[m.length - 2] = (int) (bits >>> 32);
        m[m.length - 1] = (int) bits;
        for (int i = 0; i < blocks; i++) block(h, m, i * 16);
        return h;
    }

    static byte[] bytes(int[] h) {
        byte[] out = new byte[h.length * 4];
        for (int i = 0; i < out.length; i++) out[i] = (byte) (h[i >> 2] >>> 24 - 8 * (i & 3));
        return out;
    }

    public byte[] digest(byte[] b) {
        return bytes(rest(START.clone(), b, 0));
    }
}
