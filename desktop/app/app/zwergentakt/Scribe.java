package app.zwergentakt;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.teavm.jso.JSObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Schreibt eine Aufnahme mit. Das Umwandeln übernimmt der Browser, bei Chrome und Edge über das Internet. */
final class Scribe {
    static final int OFF = 0, PHONE = 1, NET = 2;
    /** Die Erkennung hört selbst zu, sie bekommt keinen Ton von der Aufnahme. */
    static final boolean FED = false;

    private final Consumer<String> live;
    private String text = "";
    private Consumer<String> done;
    private JSObject ear;
    private boolean over;

    private Scribe(Consumer<String> live) {
        this.live = live;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("speech", Context.MODE_PRIVATE);
    }

    static boolean here() {
        return web.Js.hears();
    }

    static List<Integer> modes(Context c) {
        return here() ? Arrays.asList(OFF, NET) : Collections.emptyList();
    }

    static int mode(Context c) {
        return here() ? prefs(c).getInt("scribe", OFF) : OFF;
    }

    static void mode(Context c, int mode) {
        prefs(c).edit().putInt("scribe", mode).apply();
    }

    static Scribe start(Activity a, Consumer<String> live) {
        if (mode(a) == OFF) return null;
        Scribe s = new Scribe(live);
        s.ear = web.Js.scribe(Speech.tag(), t -> {
            s.text = t;
            if (!s.over) s.live.accept(s.text());
        }, () -> {
            s.over = true;
            if (s.done != null) s.done.accept(s.text());
        });
        return s;
    }

    /** Nur auf dem Handy, siehe FED. */
    static Scribe read(Activity a, java.io.File file, Consumer<String> live, Consumer<Scribe> done) {
        throw new IllegalStateException();
    }

    String text() {
        return Team.upper(text.trim());
    }

    void hear(short[] s) {}

    void finish(Consumer<String> done) {
        if (over) done.accept(text());
        else {
            this.done = done;
            web.Js.deaf(ear);
        }
    }

    void cancel() {
        done = null;
        if (!over) web.Js.deaf(ear);
    }

    String problem() {
        return "";
    }
}
