package app.zwergentakt;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Direkte Leitung zum Gerät der Organisation über das Tor-Netz. Hier steht, was ohne Android auskommt: Einstellungen, Verbindungsaufbau und Pakete.
 * Die App öffnet dafür keinen Port, sondern nur Dateien in ihrem eigenen Ordner. Verkehr anderer leitet sie nie weiter, siehe native/tor.sh.
 */
final class Onion {
    static final String SOCKS = "s", DOOR = "d", HOME = "h";

    private Onion() {}

    static boolean valid(String address) {
        return address.matches("[a-z2-7]{56}\\.onion");
    }

    /** host = dieses Gerät ist erreichbar. */
    static List<String> settings(File dir, boolean host) {
        List<String> l = new ArrayList<>(Arrays.asList("tor", "--ignore-missing-torrc", "-f", new File(dir, "torrc").getPath(), "--defaults-torrc", new File(dir, "torrc-defaults").getPath(),
                "--quiet", "--RunAsDaemon", "0", "--DataDirectory", new File(dir, "data").getPath(), "--ClientOnly", "1", "--AvoidDiskWrites", "1", "--DormantCanceledByStartup", "1",
                "--SocksPort", "unix:" + new File(dir, SOCKS).getPath()));
        if (host) l.addAll(Arrays.asList("--HiddenServiceDir", new File(dir, HOME).getPath(), "--HiddenServicePort", "80 unix:" + new File(dir, DOOR).getPath(), "--HiddenServiceMaxStreams", "4"));
        return l;
    }

    private static final Pattern PROGRESS = Pattern.compile("BOOTSTRAP PROGRESS=(\\d+)");

    /** Fortschritt in Prozent aus einer Zeile der Steuerung, -1 = etwas anderes. */
    static int progress(String line) {
        Matcher m = PROGRESS.matcher(line);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Die Adresse ist im Netz bekannt, ab jetzt ist das Gerät erreichbar. */
    static boolean known(String line) {
        return line.startsWith("650 HS_DESC UPLOADED");
    }

    /** SOCKS5: bittet Tor um eine Leitung zu dieser Adresse. */
    static void dial(InputStream in, OutputStream out, String address) throws IOException {
        if (!valid(address)) throw new IOException("Adresse");
        DataInputStream d = new DataInputStream(in);
        out.write(new byte[] {5, 1, 0});
        out.flush();
        if (d.readUnsignedShort() != 0x0500) throw new IOException("Tor");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(new byte[] {5, 1, 0, 3, (byte) address.length()});
        b.write(address.getBytes(StandardCharsets.US_ASCII));
        b.write(new byte[] {0, 80});
        out.write(b.toByteArray());
        out.flush();
        byte[] head = new byte[4];
        d.readFully(head);
        if (head[1] != 0) throw new IOException("Nicht erreichbar: " + head[1]);
        d.readFully(new byte[(head[3] == 1 ? 4 : head[3] == 4 ? 16 : d.readUnsignedByte()) + 2]);
    }

    static void write(OutputStream out, byte[] b) throws IOException {
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(b.length);
        d.write(b);
        d.flush();
    }

    static byte[] read(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in);
        int n = d.readInt();
        if (n < 0 || n > Post.MOST) throw new IOException("Zu groß");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] part = new byte[16384];
        while (b.size() < n) {
            int k = d.read(part, 0, Math.min(part.length, n - b.size()));
            if (k < 0) throw new IOException("Abgebrochen");
            b.write(part, 0, k);
        }
        return b.toByteArray();
    }
}
