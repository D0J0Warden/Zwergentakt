package web.crypto;

public class GCMParameterSpec {
    final byte[] iv;

    public GCMParameterSpec(int bits, byte[] iv) {
        if (bits != 128 || iv.length != 12) throw new IllegalArgumentException();
        this.iv = iv.clone();
    }
}
