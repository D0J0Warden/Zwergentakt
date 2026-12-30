package app.zwergentakt;

import java.io.IOException;
import java.util.List;

/** Ein Browser lässt Anfragen an fremde Server wie Cloud oder Matrix nur mit deren Erlaubnis zu. Hier bleiben die QR-Codes. */
final class Http {
    static boolean local;

    private Http() {}

    static boolean can() {
        return false;
    }

    static final class Failed extends IOException {
        final int status;

        Failed(int status) {
            super("Status " + status);
            this.status = status;
        }
    }

    static String path(String s) {
        return s;
    }

    static final class Reply {
        int status;
        byte[] body = new byte[0];
    }

    static Reply send(String method, String address, List<String> headers, byte[] body, int most) throws IOException {
        throw new IOException();
    }
}
