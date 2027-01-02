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

    /** Unterschrift nach ECDSA mit SHA-256, wie auf Android. */
    static byte[] sign(byte[] mine, byte[] text) {
        BigInteger z = new BigInteger(1, Pact.hash(text)), d = new BigInteger(1, mine), r, s;
        do {
            BigInteger k;
            do {
                k = new BigInteger(1, Vault.random(32));
            } while (k.signum() == 0 || k.compareTo(N) >= 0);
            r = times(k, GX, GY)[0].mod(N);
            s = k.modInverse(N).multiply(z.add(r.multiply(d))).mod(N);
        } while (r.signum() == 0 || s.signum() == 0);
        return Pact.join(Pact.fixed(r), Pact.fixed(s));
    }

    static boolean signed(byte[] pub, byte[] text, byte[] sign) {
        if (sign.length != 64) return false;
        BigInteger r = new BigInteger(1, java.util.Arrays.copyOf(sign, 32)), s = new BigInteger(1, java.util.Arrays.copyOfRange(sign, 32, 64));
        if (r.signum() == 0 || s.signum() == 0 || r.compareTo(N) >= 0 || s.compareTo(N) >= 0) return false;
        BigInteger w = s.modInverse(N), u = new BigInteger(1, Pact.hash(text)).multiply(w).mod(N), v = r.multiply(w).mod(N), p = Pact.P;
        BigInteger[] b = times(v, new BigInteger(1, java.util.Arrays.copyOf(pub, 32)), new BigInteger(1, java.util.Arrays.copyOfRange(pub, 32, 64)));
        if (u.signum() == 0) return b[0].mod(N).equals(r);
        BigInteger[] a = times(u, GX, GY);
        BigInteger m;
        if (!a[0].equals(b[0])) m = b[1].subtract(a[1]).multiply(b[0].subtract(a[0]).mod(p).modInverse(p)).mod(p);
        else if (a[1].equals(b[1])) m = a[0].multiply(a[0]).multiply(BigInteger.valueOf(3)).subtract(BigInteger.valueOf(3)).multiply(a[1].shiftLeft(1).modInverse(p)).mod(p);
        else return false;
        return m.multiply(m).subtract(a[0]).subtract(b[0]).mod(p).mod(N).equals(r);
    }

    /** k mal der Punkt. Das rechnet host.js mit den großen Zahlen des Browsers, in Java dauerte es über eine Sekunde. */
    private static BigInteger[] times(BigInteger k, BigInteger x, BigInteger y) {
        String[] p = web.Js.curve(k.toString(16), x.toString(16), y.toString(16)).split(",");
        return new BigInteger[] {new BigInteger(p[0], 16), new BigInteger(p[1], 16)};
    }
}
