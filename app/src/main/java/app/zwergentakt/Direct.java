package app.zwergentakt;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.net.SocketFactory;

/**
 * Direkt von Gerät zu Gerät im selben WLAN, ohne Server und ohne Internet. Der QR-Code trägt nur Adresse, Port und einen Einmalschlüssel.
 * Übertragen wird derselbe verschlüsselte Stand wie in den Codes, siehe Pact. Wer mitliest, sieht nur Zufall.
 */
final class Direct {
    private static final int TOKEN = 32, MOST = 64_000_000, PATIENCE = 60_000, TRY = 3_000, LOOK = 1_500;

    private Direct() {}

    /** Im Browser gibt es das nicht. */
    static boolean can() {
        return true;
    }

    /** Was die Seiten einander schicken. */
    interface Talk {
        /** Der nächste Stand für das andere Gerät, leer = fertig. */
        byte[] tell() throws Exception;

        void hear(byte[] raw) throws Exception;
    }

    /** Eigene Adressen im WLAN oder im eigenen Hotspot. Nie die des Mobilfunks. */
    static List<byte[]> addresses() {
        List<byte[]> l = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || !n.getName().matches("(s?wlan|ap|eth|en|wl)[0-9a-z_]*")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress() && l.size() < 4) l.add(a.getAddress());
            }
        } catch (IOException | RuntimeException e) {
            // Dann ist keins da.
        }
        return l;
    }

    /** Das Gerät, das den Code zeigt. */
    static final class Host implements AutoCloseable {
        private final ServerSocket server;
        private final byte[] token = Vault.random(TOKEN);
        private final byte[] code;

        Host(List<byte[]> addresses) throws IOException {
            server = new ServerSocket(0, 4);
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            b.write(token);
            b.write(server.getLocalPort() >> 8);
            b.write(server.getLocalPort());
            for (byte[] a : addresses) b.write(a);
            code = b.toByteArray();
        }

        byte[] code() {
            return code;
        }

        boolean open() {
            return !server.isClosed();
        }

        /** Wartet auf ein Gerät, das den Code gescannt hat, bis jemand schließt. Andere werden abgewiesen. */
        void run(Talk talk) throws Exception {
            while (true) {
                try (Socket s = server.accept()) {
                    s.setSoTimeout(5_000);
                    byte[] got = new byte[TOKEN];
                    DataInputStream in = new DataInputStream(s.getInputStream());
                    try {
                        in.readFully(got);
                    } catch (IOException e) {
                        continue;
                    }
                    if (!MessageDigest.isEqual(got, token)) continue;
                    s.setSoTimeout(PATIENCE);
                    DataOutputStream out = new DataOutputStream(s.getOutputStream());
                    // Beim zweiten Mal bekommt das andere Gerät, was laut seiner Antwort noch fehlt.
                    for (int i = 0; i < 3; i++) {
                        byte[] mine = talk.tell();
                        write(out, mine);
                        if (mine.length == 0) return;
                        byte[] theirs = read(in);
                        if (theirs.length == 0) {
                            write(out, new byte[0]);
                            return;
                        }
                        talk.hear(theirs);
                    }
                    write(out, new byte[0]);
                    return;
                }
            }
        }

        @Override
        public void close() {
            try {
                server.close();
            } catch (IOException e) {
                // Schon zu.
            }
        }
    }

    /** Ob das andere Gerät im selben WLAN erreichbar ist. Übertragen wird dabei nichts. */
    static boolean reach(byte[] code, SocketFactory network) {
        try (Socket s = open(code, network, LOOK)) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Das Gerät, das den Code gescannt hat. */
    static void join(byte[] code, SocketFactory network, Talk talk) throws Exception {
        try (Socket s = open(code, network, TRY)) {
            s.setSoTimeout(PATIENCE);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.write(code, 0, TOKEN);
            out.flush();
            for (byte[] b; (b = read(in)).length > 0; ) {
                talk.hear(b);
                write(out, talk.tell());
            }
        }
    }

    private static Socket open(byte[] code, SocketFactory network, int wait) throws Exception {
        if (code.length < TOKEN + 6 || code.length > TOKEN + 18 || (code.length - TOKEN - 2) % 4 != 0) throw new Pact.Wrong();
        int port = (code[TOKEN] & 255) << 8 | code[TOKEN + 1] & 255;
        IOException last = new IOException();
        for (int i = TOKEN + 2; i < code.length; i += 4) {
            InetAddress to = InetAddress.getByAddress(Arrays.copyOfRange(code, i, i + 4));
            // Ein gefälschter Code soll das Gerät nirgendwo ins Internet schicken.
            if (!to.isSiteLocalAddress() && !to.isLoopbackAddress()) throw new Pact.Wrong();
            Socket s = network.createSocket();
            try {
                s.connect(new InetSocketAddress(to, port), wait);
                return s;
            } catch (IOException e) {
                s.close();
                last = e;
            }
        }
        throw last;
    }

    private static void write(DataOutputStream out, byte[] b) throws IOException {
        out.writeInt(b.length);
        out.write(b);
        out.flush();
    }

    private static byte[] read(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > MOST) throw new IOException("Zu groß");
        // Erst mit den Daten wachsen, nicht nach der Ankündigung.
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        while (b.size() < n) {
            int k = in.read(part, 0, Math.min(part.length, n - b.size()));
            if (k < 0) throw new IOException("Abgebrochen");
            b.write(part, 0, k);
        }
        return b.toByteArray();
    }
}
