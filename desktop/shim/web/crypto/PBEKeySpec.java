package web.crypto;

public class PBEKeySpec {
    final byte[] password, salt;
    final int rounds, bits;

    public PBEKeySpec(char[] p, byte[] salt, int rounds, int bits) {
        password = new String(p).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        this.salt = salt.clone();
        this.rounds = rounds;
        this.bits = bits;
    }
}
