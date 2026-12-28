package web.crypto;

public class SecretKeySpec {
    final byte[] key;

    public SecretKeySpec(byte[] key, String kind) {
        this.key = key.clone();
    }

    public byte[] getEncoded() {
        return key.clone();
    }
}
