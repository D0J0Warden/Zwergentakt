package app.zwergentakt;

import java.io.IOException;

/** Ein Browser lässt fremde Seiten nicht lesen. Hier bleibt der kopierte Text. */
final class WebPage {
    private WebPage() {}

    static boolean can() {
        return false;
    }

    static String load(String link) throws IOException {
        throw new IOException("Browser");
    }
}
