package app.zwergentakt;

import android.app.Activity;
import android.content.Context;

import org.teavm.jso.JSObject;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Hört zu und liefert laufend den Text. Umwandeln übernimmt der Browser, bei Chrome und Edge über das Internet. */
final class Hear {
    private JSObject ear;
    private String text = "";
    private boolean over;
    /** Wann zuletzt etwas zu hören war. */
    long heard = android.os.SystemClock.elapsedRealtime();

    static boolean here(Context c) {
        return web.Js.hears();
    }

    Hear(Activity a, Consumer<String> live, BiConsumer<String, Boolean> done) {
        ear = web.Js.scribe(Speech.tag(), t -> {
            text = Say.parts(t, T.lang);
            heard = android.os.SystemClock.elapsedRealtime();
            if (!over) live.accept(text);
        }, () -> {
            if (over) return;
            over = true;
            done.accept(text, true);
        });
    }

    void stop() {
        web.Js.deaf(ear);
    }

    void drop() {
        over = true;
        web.Js.deaf(ear);
    }
}
