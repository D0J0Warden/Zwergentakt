package app.zwergentakt;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;

import javax.crypto.KeyAgreement;

/** Schlüsselpaare auf der Kurve P-256, gerechnet von Android. Am Computer gibt es dafür eine eigene Fassung in desktop/app. */
final class Curve {
    private static final String NAME = "secp256r1";

    private Curve() {}

    /** Privater Schlüssel (32 Byte) und öffentlicher (64 Byte, x und y). */
    static byte[][] pair() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec(NAME));
        KeyPair p = g.generateKeyPair();
        ECPoint w = ((ECPublicKey) p.getPublic()).getW();
        return new byte[][] {Pact.fixed(((ECPrivateKey) p.getPrivate()).getS()), Pact.join(Pact.fixed(w.getAffineX()), Pact.fixed(w.getAffineY()))};
    }

    private static ECParameterSpec curve() throws GeneralSecurityException {
        AlgorithmParameters a = AlgorithmParameters.getInstance("EC");
        a.init(new ECGenParameterSpec(NAME));
        return a.getParameterSpec(ECParameterSpec.class);
    }

    /** Unterschrift nach ECDSA mit SHA-256, r und s zu je 32 Byte. */
    static byte[] sign(byte[] mine, byte[] text) throws GeneralSecurityException {
        java.security.Signature s = java.security.Signature.getInstance("SHA256withECDSA");
        s.initSign(KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, mine), curve())));
        s.update(text);
        // Android liefert DER: 30 Länge 02 Länge r 02 Länge s.
        byte[] d = s.sign();
        int r = 4, n = d[3], k = r + n + 2;
        return Pact.join(Pact.fixed(new BigInteger(java.util.Arrays.copyOfRange(d, r, r + n))), Pact.fixed(new BigInteger(java.util.Arrays.copyOfRange(d, k, k + d[k - 1]))));
    }

    /** Ob die Unterschrift zu diesem Schlüssel gehört. Den Schlüssel prüft vorher Pact.valid. */
    static boolean signed(byte[] pub, byte[] text, byte[] sign) throws GeneralSecurityException {
        if (sign.length != 64) return false;
        byte[] r = new BigInteger(1, java.util.Arrays.copyOf(sign, 32)).toByteArray(), t = new BigInteger(1, java.util.Arrays.copyOfRange(sign, 32, 64)).toByteArray();
        byte[] der = Pact.join(new byte[] {0x30, (byte) (r.length + t.length + 4), 2, (byte) r.length}, r, new byte[] {2, (byte) t.length}, t);
        java.security.Signature s = java.security.Signature.getInstance("SHA256withECDSA");
        ECPoint w = new ECPoint(new BigInteger(1, java.util.Arrays.copyOf(pub, 32)), new BigInteger(1, java.util.Arrays.copyOfRange(pub, 32, 64)));
        s.initVerify(KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(w, curve())));
        s.update(text);
        try {
            return s.verify(der);
        } catch (java.security.SignatureException e) {
            return false;
        }
    }

    /** Das gemeinsame Geheimnis. Den fremden Schlüssel prüft vorher Pact.valid. */
    static byte[] secret(byte[] mine, byte[] theirs) throws GeneralSecurityException {
        AlgorithmParameters a = AlgorithmParameters.getInstance("EC");
        a.init(new ECGenParameterSpec(NAME));
        ECParameterSpec s = a.getParameterSpec(ECParameterSpec.class);
        KeyFactory f = KeyFactory.getInstance("EC");
        ECPoint w = new ECPoint(new BigInteger(1, java.util.Arrays.copyOf(theirs, 32)), new BigInteger(1, java.util.Arrays.copyOfRange(theirs, 32, 64)));
        KeyAgreement k = KeyAgreement.getInstance("ECDH");
        k.init(f.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, mine), s)));
        k.doPhase(f.generatePublic(new ECPublicKeySpec(w, s)), true);
        return k.generateSecret();
    }
}
