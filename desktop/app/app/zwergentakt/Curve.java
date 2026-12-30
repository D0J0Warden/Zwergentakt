package app.zwergentakt;

import java.math.BigInteger;

/** P-256 am Computer: Im Browser gibt es die Klassen von Android nicht. Rechnet in Jacobi-Koordinaten nach SEC 1. */
final class Curve {
    private static final BigInteger P = Pact.P, N = new BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551", 16),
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

    /** k mal der Punkt. Rechnet bei jedem Bit dieselben Schritte. */
    private static BigInteger[] times(BigInteger k, BigInteger x, BigInteger y) {
        BigInteger[] point = {x, y, BigInteger.ONE}, sum = null;
        for (int i = 255; i >= 0; i--) {
            if (sum != null) sum = twice(sum);
            BigInteger[] more = sum == null ? point : plus(sum, point);
            if (k.testBit(i)) sum = more;
        }
        BigInteger z = sum[2].modInverse(P), zz = z.multiply(z).mod(P);
        return new BigInteger[] {sum[0].multiply(zz).mod(P), sum[1].multiply(zz).mod(P).multiply(z).mod(P)};
    }

    private static BigInteger[] twice(BigInteger[] p) {
        BigInteger zz = p[2].multiply(p[2]).mod(P), yy = p[1].multiply(p[1]).mod(P), s = p[0].multiply(yy).shiftLeft(2).mod(P);
        BigInteger m = p[0].subtract(zz).multiply(p[0].add(zz)).multiply(BigInteger.valueOf(3)).mod(P);
        BigInteger x = m.multiply(m).subtract(s.shiftLeft(1)).mod(P);
        return new BigInteger[] {x, m.multiply(s.subtract(x)).subtract(yy.multiply(yy).shiftLeft(3)).mod(P), p[1].multiply(p[2]).shiftLeft(1).mod(P)};
    }

    /** q hat z = 1. Unterhalb der Ordnung trifft die Summe nie auf denselben Punkt, außer beim allerletzten Schritt mit N selbst. */
    private static BigInteger[] plus(BigInteger[] p, BigInteger[] q) {
        BigInteger zz = p[2].multiply(p[2]).mod(P), h = q[0].multiply(zz).subtract(p[0]).mod(P), r = q[1].multiply(zz).mod(P).multiply(p[2]).subtract(p[1]).mod(P);
        BigInteger hh = h.multiply(h).mod(P), hhh = hh.multiply(h).mod(P), v = p[0].multiply(hh).mod(P);
        BigInteger x = r.multiply(r).subtract(hhh).subtract(v.shiftLeft(1)).mod(P);
        return new BigInteger[] {x, r.multiply(v.subtract(x)).subtract(p[1].multiply(hhh)).mod(P), p[2].multiply(h).mod(P)};
    }
}
