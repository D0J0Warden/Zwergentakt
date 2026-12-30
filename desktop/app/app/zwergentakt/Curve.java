package app.zwergentakt;

import java.math.BigInteger;

/** P-256 am Computer: Im Browser gibt es die Klassen von Android nicht. */
final class Curve {
    private static final BigInteger N = new BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551", 16),
            GX = new BigInteger("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296", 16), GY = new BigInteger("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5", 16);

    private Curve() {}

    static byte[][] pair() {
        BigInteger d;
        do {
            d = new BigInteger(1, Vault.random(32));
        } while (d.signum() == 0 || d.compareTo(N) >= 0);
        BigInteger[] q = times(d, GX, GY);
        return new byte[][] {Pact.fixed(d), Pact.join(Pact.fixed(q[0]), Pact.fixed(q[1]))};
    }

    static byte[] secret(byte[] mine, byte[] theirs) {
        return Pact.fixed(times(new BigInteger(1, mine), new BigInteger(1, java.util.Arrays.copyOf(theirs, 32)), new BigInteger(1, java.util.Arrays.copyOfRange(theirs, 32, 64)))[0]);
    }

    /** k mal der Punkt. Das rechnet host.js mit den großen Zahlen des Browsers, in Java dauerte es über eine Sekunde. */
    private static BigInteger[] times(BigInteger k, BigInteger x, BigInteger y) {
        String[] p = web.Js.curve(k.toString(16), x.toString(16), y.toString(16)).split(",");
        return new BigInteger[] {new BigInteger(p[0], 16), new BigInteger(p[1], 16)};
    }
}
