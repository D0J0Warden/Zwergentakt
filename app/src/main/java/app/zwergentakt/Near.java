package app.zwergentakt;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Inhalt des einen Codes, der zwei Geräte verbindet, wenn die Angaben selbst nicht in einen Code passen: wo das andere Gerät wartet, siehe Direct,
 * und der Zugang zu dem WLAN, das es nur dafür geöffnet hat, siehe Wlan.
 */
final class Near {
    /** Beide Seiten gleichen sich ab wie im Team. Sonst holt das andere Gerät nur etwas ab. */
    final boolean talk;
    /** Leer = kein eigenes WLAN, dann geht es nur im gemeinsamen. */
    final String ssid, pass;
    /** WPA3 statt WPA2. */
    final boolean sae;
    final byte[] at;

    Near(boolean talk, String ssid, String pass, boolean sae, byte[] at) {
        this.talk = talk;
        this.ssid = ssid;
        this.pass = pass;
        this.sae = sae;
        this.at = at;
    }

    byte[] write() {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write((talk ? 1 : 0) + (sae ? 2 : 0));
        for (String s : new String[] {ssid, pass}) {
            byte[] x = s.getBytes(StandardCharsets.UTF_8);
            b.write(x.length);
            b.write(x, 0, x.length);
        }
        b.write(at, 0, at.length);
        return b.toByteArray();
    }

    static Near read(byte[] b) throws Pact.Wrong {
        if (b.length < 3 || b[0] < 0 || b[0] > 3) throw new Pact.Wrong();
        String[] s = new String[2];
        int i = 1;
        for (int k = 0; k < 2; k++) {
            int n = i < b.length ? b[i++] & 255 : 255;
            if (n > (k == 0 ? 32 : 63) || i + n > b.length) throw new Pact.Wrong();
            s[k] = new String(b, i, n, StandardCharsets.UTF_8);
            i += n;
        }
        // Kürzere nimmt Android nicht an.
        if (!s[0].isEmpty() && s[1].length() < 8) throw new Pact.Wrong();
        return new Near((b[0] & 1) != 0, s[0], s[1], (b[0] & 2) != 0, Arrays.copyOfRange(b, i, b.length));
    }

    /** Abholen: Das andere Gerät bekommt Art und Inhalt und bestätigt mit einer leeren Antwort. */
    static final class Drop implements Direct.Talk {
        private final byte[] out;
        /** Beim Holen: Art und Inhalt, null = noch nichts da. */
        byte[] in;
        boolean told;

        Drop(char type, byte[] raw) {
            out = Pact.join(new byte[] {(byte) type}, raw);
        }

        Drop() {
            out = new byte[0];
        }

        @Override
        public byte[] tell() {
            told = true;
            return out;
        }

        @Override
        public void hear(byte[] raw) {
            in = raw;
        }

        /** Wie Frames.pack. */
        String code() {
            return in == null || in.length < 2 ? "" : Frames.pack((char) (in[0] & 127), Arrays.copyOfRange(in, 1, in.length));
        }
    }
}
