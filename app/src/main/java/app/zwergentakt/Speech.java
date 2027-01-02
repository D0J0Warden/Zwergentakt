package app.zwergentakt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Sprechen statt tippen. Das Zuhören übernimmt die Spracherkennung, die das Handy mitbringt, siehe Hear.
 * Die App bekommt nur den fertigen Text und keinen Ton. Geht das nicht, bleibt das Fenster der Spracheingabe.
 */
final class Speech {
    /** Sprache für die Spracheingabe, in der Reihenfolge von T.CODES. */
    private static final String[] TAGS = {"de-DE", "en-US", "fr-FR", "es-ES", "it-IT", "pl-PL", "cs-CZ", "nl-NL", "pt-PT", "tr-TR", "uk-UA", "ru-RU", "ar-EG"};
    /** Wartet auf den Text, solange das Fenster der Spracheingabe offen ist. */
    private static Consumer<String> waiting;

    private Speech() {}

    private static Intent intent() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag());
    }

    static String tag() {
        // Spricht das Handy dieselbe Sprache wie die App, passt auch die Region, etwa Österreich.
        java.util.Locale own = java.util.Locale.getDefault();
        return own.getLanguage().equals(T.lang) && !own.getCountry().isEmpty() ? own.getLanguage() + "-" + own.getCountry() : TAGS[Arrays.asList(T.CODES).indexOf(T.lang)];
    }

    private static boolean window(Context c) {
        return intent().resolveActivity(c.getPackageManager()) != null;
    }

    /** Ob irgendein Weg da ist: Zuhören in der App oder das Fenster der Spracheingabe. */
    static boolean here(Context c) {
        return !Switches.off(c, Switches.MIC) && (Hear.here(c) || window(c));
    }

    /**
     * Das Feld mit einem Mikrofon daneben.
     * @param list Gesprochenes wird getrennt, je Zeile eine Sache, siehe Say
     */
    static View field(MainActivity a, EditText e, boolean list) {
        if (!here(a)) return e;
        LinearLayout box = Ui.column(a), row = Ui.row(a);
        row.addView(e, Ui.share(a, 0));
        TextView info = Ui.text(a, "", 13, Ui.DIM);
        info.setVisibility(View.GONE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        p.setMarginStart(Ui.dp(a, 8));
        row.addView(mic(a, 48, "Sprechen statt tippen", info, () -> e.getText().toString().trim(), (old, s) -> {
            boolean rows = (e.getInputType() & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
            String more = list ? String.join("\n", Say.things(s, T.lang)) : Team.upper(rows ? s.trim() : Say.flat(s));
            if (more.isEmpty()) return;
            e.setText(old.isEmpty() ? more : old + (list ? "\n" : " ") + more);
            e.setSelection(e.getText().length());
        }, null), p);
        box.addView(row);
        box.addView(info);
        return box;
    }

    /**
     * Ein Mikrofon, das zuhört, solange es rot ist.
     * @param before was schon da steht, gefragt bei jedem Start
     * @param live bekommt das und dazu alles Gesagte seit dem Start
     * @param done läuft bei jeder Pause und am Ende, null = nichts
     */
    static Mic mic(MainActivity a, int size, String name, TextView info, Supplier<String> before, BiConsumer<String, String> live, Runnable done) {
        return mic(a, size, name, info, before, live, done, () -> {});
    }

    /** @param no läuft, wenn jemand das Zuhören oder das Mikrofon ablehnt. Gefragt wird beim nächsten Mal wieder */
    static Mic mic(MainActivity a, int size, String name, TextView info, Supplier<String> before, BiConsumer<String, String> live, Runnable done, Runnable no) {
        Mic[] m = {null};
        m[0] = new Mic(a, size, name, () -> {
            Talk t = now != null && now.mic == m[0] ? now : null;
            if (t != null && m[0].state() == Mic.ON) t.pause();
            else ready(a, () -> {
                if (now != null && now.mic != m[0]) now.end();
                Talk n = now != null ? now : new Talk(a, m[0], info, before, live, done);
                now = n;
                n.listen();
            }, no);
        });
        return m[0];
    }

    /** Beendet das Zuhören, etwa wenn die App in den Hintergrund geht. */
    static void leave() {
        if (now != null) now.end();
    }

    private static final class Talk {
        final MainActivity a;
        final Mic mic;
        final TextView info;
        final Supplier<String> before;
        final BiConsumer<String, String> live;
        final Runnable done;
        Hear hear;
        /** Weiter getippt, während das Anhalten noch lief. */
        boolean again;

        Talk(MainActivity a, Mic mic, TextView info, Supplier<String> before, BiConsumer<String, String> live, Runnable done) {
            this.a = a;
            this.mic = mic;
            this.info = info;
            this.before = before;
            this.live = live;
            this.done = done;
            mic.gone(this::end);
        }

        void listen() {
            if (hear != null) {
                // Der letzte Satz ist noch unterwegs, danach geht es weiter.
                again = true;
                return;
            }
            String old = before.get();
            if (!Hear.here(a)) {
                fallback(old);
                return;
            }
            state(Mic.ON);
            Hear[] mine = {null};
            mine[0] = hear = new Hear(a, s -> live.accept(old, s), (s, good) -> {
                hear = null;
                if (now != this) return;
                state(Mic.PAUSED);
                boolean on = again;
                again = false;
                if (!good) fallback(old);
                else {
                    if (done != null) done.run();
                    if (on && now == this) listen();
                }
            });
            if (Quiet.on(a)) watch(mine[0]);
        }

        /** Sagt niemand mehr etwas, macht das Mikrofon von selbst Pause. */
        private void watch(Hear h) {
            mic.postDelayed(() -> {
                if (hear != h || now != this || mic.state() != Mic.ON) return;
                if (android.os.SystemClock.elapsedRealtime() - h.heard >= Quiet.PAUSE) pause();
                else watch(h);
            }, 250);
        }

        void pause() {
            again = false;
            state(Mic.PAUSED);
            if (hear != null) hear.stop();
        }

        /** Ohne eigenes Zuhören bleibt das Fenster der Spracheingabe. */
        private void fallback(String old) {
            end();
            open(a, s -> {
                live.accept(old, s);
                if (done != null) done.run();
            });
        }

        private void state(int s) {
            mic.state(s);
            info.setText(s == Mic.ON ? T.t("Sprich jetzt. Ein Tipp auf das Mikrofon macht eine Pause.") : T.t("Pause. Ein Tipp auf das Mikrofon macht weiter."));
            info.setVisibility(s == Mic.OFF ? View.GONE : View.VISIBLE);
        }

        void end() {
            if (now == this) now = null;
            if (hear != null) hear.drop();
            hear = null;
            state(Mic.OFF);
        }
    }

    private static Talk now;

    /** Beim ersten Mal erklären, dann das Mikrofon erlauben, danach geht es ohne weiteren Tipp los. */
    private static void ready(MainActivity a, Runnable then, Runnable no) {
        android.content.SharedPreferences p = a.getSharedPreferences("speech", Context.MODE_PRIVATE);
        Runnable go = () -> {
            // Das Fenster der Spracheingabe braucht das Recht nicht.
            if (Hear.here(a)) Voice.allow(a, then, no);
            else then.run();
        };
        if (p.getBoolean("told", false)) {
            go.run();
            return;
        }
        new Popup(a).setTitle(T.t("Sprechen statt tippen"))
                .setMessage(T.t("Das Zuhören übernimmt die Spracheingabe von Handy oder Browser, meist die von Google. Sie kann deine Stimme dafür über das Internet an ihren Anbieter senden. Zwergentakt bekommt nur den fertigen Text und speichert keinen Ton.\n\nPrüfe den Text, bevor du speicherst."))
                .setOnCancelListener(d -> no.run()).setNegativeButton(T.t("Abbrechen"), (d, w) -> no.run()).setPositiveButton(T.t("Einverstanden"), (d, w) -> {
                    p.edit().putBoolean("told", true).apply();
                    go.run();
                }).show();
    }

    private static void open(MainActivity a, Consumer<String> done) {
        if (!window(a)) {
            failed(a);
            return;
        }
        waiting = done;
        try {
            a.startActivityForResult(intent(), MainActivity.SPEECH);
        } catch (ActivityNotFoundException | SecurityException e) {
            failed(a);
        }
    }

    static void failed(MainActivity a) {
        waiting = null;
        a.toast(T.t("Die Spracheingabe ist hier gerade nicht verfügbar."));
    }

    /** Antwort der Spracheingabe, data ist bei Abbruch leer. */
    static void result(int result, Intent data) {
        Consumer<String> done = waiting;
        waiting = null;
        List<String> l = result == Activity.RESULT_OK && data != null ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        if (done != null && l != null && !l.isEmpty()) done.accept(l.get(0));
    }
}
