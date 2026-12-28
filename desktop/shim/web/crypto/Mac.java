package web.crypto;

/** HMAC-SHA-256 nach RFC 2104. */
public final class Mac {
    private int[] inner, outer;

    private Mac() {}

    public static Mac getInstance(String name) throws NoSuchAlgorithmException {
        if (!name.equals("HmacSHA256")) throw new NoSuchAlgorithmException();
        return new Mac();
    }

    public void init(SecretKeySpec k) {
        byte[] key = k.key.length > 64 ? MessageDigest.bytes(MessageDigest.rest(MessageDigest.START.clone(), k.key, 0)) : k.key;
        inner = pad(key, 0x36);
        outer = pad(key, 0x5c);
    }

    private static int[] pad(byte[] key, int x) {
        int[] m = new int[16];
        for (int i = 0; i < 64; i++) m[i >> 2] |= ((i < key.length ? key[i] & 255 : 0) ^ x) << 24 - 8 * (i & 3);
        int[] h = MessageDigest.START.clone();
        MessageDigest.block(h, m, 0);
        return h;
    }

    int[] words(byte[] b) {
        return again(MessageDigest.rest(inner.clone(), b, 64));
    }

    /** Dasselbe für genau 32 Byte als acht Zahlen, der schnelle Weg für PBKDF2. */
    int[] words(int[] b) {
        int[] h = inner.clone();
        one(h, b);
        return again(h);
    }

    private int[] again(int[] h) {
        int[] o = outer.clone();
        one(o, h);
        return o;
    }

    private final int[] m = new int[16];

    private void one(int[] h, int[] b) {
        System.arraycopy(b, 0, m, 0, 8);
        m[8] = 0x80000000;
        for (int i = 9; i < 15; i++) m[i] = 0;
        m[15] = 96 * 8;
        MessageDigest.block(h, m, 0);
    }

    public byte[] doFinal(byte[] b) {
        return MessageDigest.bytes(words(b));
    }
}
