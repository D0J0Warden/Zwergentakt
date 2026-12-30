package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;

/** Das Fenster hinter dem Pfeil in der Leiste am Rand: welche Version läuft, woher neue kommen und was neu ist. */
final class NewsForm {
    /** Bei Google Play aktualisiert nur der Store, siehe Updates in dieser Fassung. */
    private static final String STORE = "https://play.google.com/store/apps/details?id=app.zwergentakt";

    private NewsForm() {}

    static void show(MainActivity a) {
        LinearLayout box = a.life.form();
        AlertDialog[] d = {null};
        box.addView(Ui.text(a, T.t("Version {0}", a.version()), 17, Ui.TEXT));
        if (Updates.here()) {
            a.life.hint(box, T.t("Neue Versionen kommen von GitHub. Installiert wird erst, wenn du es antippst."));
            if (a.allowed(MainActivity.SETTINGS)) box.addView(Ui.button(a, "🔄  " + T.t("Nach Updates sehen"), true, v -> {
                d[0].dismiss();
                a.settings.go("Updates von GitHub");
            }), Ui.full(a, 14));
        } else if (!SyncCorner.here()) {
            a.life.hint(box, T.t("Neue Versionen kommen über Google Play."));
            box.addView(Ui.button(a, "🔄  " + T.t("Google Play öffnen"), true, v -> {
                d[0].dismiss();
                a.more.browse(STORE);
            }), Ui.full(a, 14));
        } else a.life.hint(box, T.t("Die Web-App aktualisiert sich beim Öffnen von selbst."));
        box.addView(Ui.button(a, "🆕  " + T.t("Was ist neu?"), false, v -> {
            d[0].dismiss();
            Fresh.all(a);
        }), Ui.full(a, 8));
        d[0] = new Popup(a).setTitle(T.t("Updates und Neues")).setView(box).setPositiveButton(T.t("Schließen"), null).show();
    }
}
