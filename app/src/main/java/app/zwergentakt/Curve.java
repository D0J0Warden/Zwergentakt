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
