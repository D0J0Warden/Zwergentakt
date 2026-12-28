package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;

/** Erklärt der Web-App, wie sie auf den Startbildschirm kommt. Auf Android gibt es das nicht, dort ist sie schon eine App. */
final class HomeForm {
    /** Wo die Web-App gerade läuft. NONE: schon eingerichtet oder gar nicht von einer Webseite geöffnet. */
    static final int NONE = 0, APPLE = 1, READY = 2, OTHER = 3;

    static final String LIMITS = "Auf iPhone und iPad gibt es noch keinen Abgleich mit der Familie und keine Erinnerungen, solange die App zu ist.";

    private HomeForm() {}

    static int place() {
        return NONE;
    }

    /** Auch noch, wenn sie schon auf dem Startbildschirm liegt. */
    static boolean apple() {
        return false;
    }

    /** Der Browser fragt selbst nach. Geht nur bei READY. */
    private static void install() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /** Einmal von selbst anbieten. */
    static boolean open(Context c) {
        return place() != NONE && !prefs(c).getBoolean("home", false);
    }

    static void show(MainActivity a) {
        prefs(a).edit().putBoolean("home", true).apply();
        int place = place();
        if (place == READY) {
            install();
            a.render();
            return;
        }
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, place == APPLE ? T.t("1. Tippe in Safari auf Teilen, das Quadrat mit dem Pfeil nach oben.\n2. Wähle „Zum Home-Bildschirm“ und tippe auf „Hinzufügen“.\n3. Öffne Zwergentakt ab jetzt über das neue Symbol.")
                : T.t("Öffne das Menü des Browsers und wähle „Zum Startbildschirm hinzufügen“ oder „App installieren“."), 15, Ui.TEXT), Ui.full(a, 0));
        if (place == APPLE) {
            box.addView(Ui.text(a, T.t("Einträge aus Safari wandern nicht mit. Hast du hier schon etwas eingetragen, speichere vorher eine Sicherung und lies sie danach in der neuen App ein."), 15, Ui.ACCENT), Ui.full(a, 14));
            box.addView(Ui.text(a, T.t(LIMITS), 14, Ui.DIM), Ui.full(a, 14));
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Auf den Startbildschirm")).setView(scroll).setPositiveButton(T.t("Fertig"), (d, w) -> a.render()).show();
    }
}
