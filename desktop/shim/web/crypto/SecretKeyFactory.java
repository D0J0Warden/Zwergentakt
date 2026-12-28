package web.crypto;

/** PBKDF2 mit HMAC-SHA-256 nach RFC 8018, für höchstens 256 Bit. */
public final class SecretKeyFactory {
    private SecretKeyFactory() {}

    public static SecretKeyFactory getInstance(String name) throws NoSuchAlgorithmException {
        if (!name.equals("PBKDF2WithHmacSHA256")) throw new NoSuchAlgorithmException();
        return new SecretKeyFactory();
    }

    public SecretKeySpec generateSecret(PBEKeySpec p) {
        if (p.bits != 256) throw new IllegalArgumentException();
        Mac m = new Object() {
            Mac make() {
                try {
                    return Mac.getInstance("HmacSHA256");
                } catch (NoSuchAlgorithmException e) {
                    throw new IllegalStateException(e);
                }
            }
        }.make();
        m.init(new SecretKeySpec(p.password, ""));
        byte[] first = java.util.Arrays.copyOf(p.salt, p.salt.length + 4);
        first[first.length - 1] = 1;
        int[] u = m.words(first), out = u.clone();
        for (int i = 1; i < p.rounds; i++) {
            u = m.words(u);
            for (int k = 0; k < 8; k++) out[k] ^= u[k];
        }
        return new SecretKeySpec(MessageDigest.bytes(out), "");
    }
}
