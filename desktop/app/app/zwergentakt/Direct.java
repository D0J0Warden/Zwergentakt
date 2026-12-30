package app.zwergentakt;

import java.util.Collections;
import java.util.List;

/** Ein Browser darf keine Verbindung annehmen und keine einfache aufbauen. Hier bleiben die QR-Codes und die gemeinsame Datei. */
final class Direct {
    private Direct() {}

    static boolean can() {
        return false;
    }

    interface Talk {
        byte[] tell() throws Exception;

        void hear(byte[] raw) throws Exception;
    }

    static List<byte[]> addresses() {
        return Collections.emptyList();
    }

    static final class Host implements AutoCloseable {
        Host(List<byte[]> addresses) throws java.io.IOException {}

        byte[] code() {
            return new byte[0];
        }

        boolean open() {
            return false;
        }

        void run(Talk talk) {}

        @Override
        public void close() {}
    }

    static void join(byte[] code, javax.net.SocketFactory network, Talk talk) throws Exception {
        throw new java.io.IOException();
    }
}
