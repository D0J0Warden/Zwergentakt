package app.zwergentakt;

import android.content.Context;

import java.io.IOException;
import java.util.function.Consumer;

/** Im Browser und unter Windows gibt es die direkte Leitung nicht. */
final class Tor {
    interface Desk {
        byte[] answer(byte[] raw) throws Exception;
    }

    private Tor() {}

    static boolean can() {
        return false;
    }

    static String serve(Context c, Desk desk) throws IOException {
        throw new IOException();
    }

    static int state() {
        return -1;
    }

    static void halt() {}

    static void forget(Context c) {}

    static byte[] ask(Context c, String address, byte[] raw, Consumer<Integer> say) throws IOException {
        throw new IOException();
    }
}
