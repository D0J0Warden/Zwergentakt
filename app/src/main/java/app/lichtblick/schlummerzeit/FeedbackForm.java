package app.lichtblick.schlummerzeit;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Freiwillige Rückmeldung von Testern: Die App schreibt nur den Entwurf, abgeschickt wird er selbst im Mailprogramm. */
final class FeedbackForm {
    private static final String TO = "d0j0warden@gmail.com";

    private FeedbackForm() {}

    static void show(MainActivity a) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(Ui.text(a, T.t("Hilf mit, die App zu verbessern. Das ist freiwillig, von allein sendet die App nichts. Dein Mailprogramm öffnet sich mit diesem Text. Du kannst ihn ändern und entscheidest selbst, ob du ihn abschickst. Der Empfänger sieht dabei deine Mailadresse."), 15, Ui.DIM));
        EditText words = new EditText(a);
        words.setHint(T.t("Was gefällt dir, was stört dich? (optional)"));
        words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        words.setMinLines(2);
        box.addView(words, Ui.full(a, 8));
        String numbers = T.t("App {0}, Android {1}, {2} {3}\n{4}", a.version(), Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL, Usage.text(a.store.sleeps, a.store.events, a.store.stock.size(), a.store.hasBirthDay ? a.store.settings : null, Sync.active(a), System.currentTimeMillis(), a.zone));
        box.addView(Ui.text(a, T.t("Diese Statistik kommt in die Mail"), 16, Ui.TEXT), Ui.full(a, 14));
        box.addView(Ui.text(a, numbers, 14, Ui.DIM), Ui.full(a, 4));
        box.addView(Ui.text(a, T.t("Nicht enthalten sind Namen, Geburtstag, Notizen, Krankheiten, Medikamente und Fotos."), 14, Ui.DIM), Ui.full(a, 10));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Rückmeldung zum Testen")).setView(s).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Mail öffnen"), (d, w) -> {
                    String t = words.getText().toString().trim();
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, new String[] {TO})
                            .putExtra(Intent.EXTRA_SUBJECT, "Schlummerzeit " + a.version() + ": Rückmeldung")
                            .putExtra(Intent.EXTRA_TEXT, (t.isEmpty() ? "" : t + "\n\n") + numbers);
                    try {
                        a.startActivity(i);
                    } catch (ActivityNotFoundException e) {
                        a.toast(T.t("Kein Mailprogramm gefunden"));
                    }
                }).show();
    }
}
