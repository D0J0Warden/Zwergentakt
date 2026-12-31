package app.zwergentakt;

/** Im Browser gibt es keine eigenen Verbindungen, siehe Direct. */
final class Wlan {
    private Wlan() {}

    static boolean asks(android.content.Context c) {
        return false;
    }

    static void ask(MainActivity a, int code) {}

    static final class Spot implements AutoCloseable {
        final String ssid = "", pass = "";
        final boolean sae = false;

        @Override
        public void close() {}
    }

    static void spot(android.content.Context c, java.util.function.Consumer<Spot> then) {
        then.accept(null);
    }

    static final class Door implements AutoCloseable {
        final javax.net.SocketFactory net = null;

        @Override
        public void close() {}
    }

    static Door door(android.content.Context c, Near near) {
        return null;
    }
}
