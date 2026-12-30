package app.zwergentakt;

import android.app.Activity;
import android.content.Context;

/** Browser und Windows: keine Sperre. Wer an den Computer kommt, käme auch ohne sie an die Dateien des Browsers. */
final class AppLock {
    static final String NAME = "App-Sperre";

    private AppLock() {}

    static boolean here() {
        return false;
    }

    static String state(Context c) {
        return "";
    }

    static void show(MainActivity a) {}

    static void back(Context c) {}

    static void away() {}

    static void guard(Activity a) {}
}
