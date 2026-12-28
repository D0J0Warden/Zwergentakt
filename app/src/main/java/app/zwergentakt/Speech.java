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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Sprechen statt tippen. Das Zuhören übernimmt die Spracheingabe, die das Handy mitbringt, in ihrem eigenen Fenster.
 * Die App bekommt nur den fertigen Text und keinen Ton.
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

    /** Ohne Spracheingabe auf dem Handy gibt es keinen Knopf. */
    static boolean here(Context c) {
        return intent().resolveActivity(c.getPackageManager()) != null;
    }

    /**
     * Das Feld mit einem Mikrofon daneben.
     * @param list Gesprochenes wird an „und“ getrennt, je Zeile eine Sache
     */
    static View field(MainActivity a, EditText e, boolean list) {
        if (!here(a)) return e;
        LinearLayout row = Ui.row(a);
        row.addView(e, Ui.share(a, 0));
        row.addView(Ui.icon(a, R.drawable.ic_mic, "Sprechen statt tippen", () -> start(a, s -> add(e, s, list))), new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
        return row;
    }

    /** Das Gesprochene kommt ans Ende, was schon da steht, bleibt. */
    private static void add(EditText e, String spoken, boolean list) {
        String old = e.getText().toString().trim(), more = list ? String.join("\n", Team.spoken(spoken, T.lang)) : Team.upper(spoken.trim());
        if (more.isEmpty()) return;
        e.setText(old.isEmpty() ? more : old + (list ? "\n" : " ") + more);
        e.setSelection(e.getText().length());
    }

    private static void start(MainActivity a, Consumer<String> done) {
        android.content.SharedPreferences p = a.getSharedPreferences("speech", Context.MODE_PRIVATE);
        if (p.getBoolean("told", false)) {
            listen(a, done);
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("Sprechen statt tippen"))
                .setMessage(T.t("Das Zuhören übernimmt die Spracheingabe von Handy oder Browser, meist die von Google. Sie kann deine Stimme dafür über das Internet an ihren Anbieter senden. Zwergentakt bekommt nur den fertigen Text und speichert keinen Ton.\n\nPrüfe den Text, bevor du speicherst."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einverstanden"), (d, w) -> {
                    p.edit().putBoolean("told", true).apply();
                    listen(a, done);
                }).show();
    }

    private static void listen(MainActivity a, Consumer<String> done) {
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
