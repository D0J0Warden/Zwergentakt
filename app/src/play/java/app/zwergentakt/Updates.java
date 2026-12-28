package app.zwergentakt;

import android.content.Context;
import android.widget.LinearLayout;

/** Bei Google Play aktualisiert nur der Store. Eigene Updates verbietet Google dort, deshalb enthält diese Fassung nichts davon. */
final class Updates {
    private Updates() {}

    static boolean here() {
        return false;
    }

    static void plan(Context c) {}

    static void urgent(MainActivity a) {}

    static void card(MainActivity a) {}

    static void family(MainActivity a, LinearLayout page, int home) {}

    static void settings(MainActivity a, LinearLayout box) {}
}
