package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Schaltet die Mitteilung mit Tasten ein, die gekoppelte Uhren vom Handy übernehmen. Dafür braucht es keine App auf der Uhr. */
final class WatchForm {
    private WatchForm() {}

    static void show(MainActivity a) {
        LinearLayout box = a.life.form();
        boolean on = a.store.watch;
        box.addView(Ui.text(a, T.t("Eine Mitteilung zeigt, ob dein Kind schläft oder wach ist. Auf der Uhr tippst du darin auf „Eingeschlafen“ oder „Aufgewacht“. „Vor 10 Min“ hilft, wenn du später daran denkst."), 16, Ui.TEXT));
        box.addView(Ui.text(a, T.t("Das geht mit Uhren, die Mitteilungen vom Handy mit Tasten anzeigen, zum Beispiel mit Wear OS. Erlaube in der App deiner Uhr Mitteilungen von Zwergentakt. Auf der Uhr selbst musst du nichts installieren, das Handy muss aber verbunden sein."), 15, Ui.DIM), Ui.full(a, 12));
        box.addView(Ui.text(a, T.t("Bei mehreren Kindern bekommt jedes seine eigene Mitteilung, solange ihr den Schlaf eintragt. Wischst du sie weg, kommt sie beim nächsten Eintrag oder beim Öffnen der App wieder."), 15, Ui.DIM), Ui.full(a, 12));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Smartwatch")).setView(s).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(on ? T.t("Ausschalten") : T.t("Einschalten"), (d, w) -> {
                    a.store.watch = !on;
                    a.changed();
                    SleepNote.all(a);
                    if (!on) a.askNotifications();
                }).show();
    }
}
