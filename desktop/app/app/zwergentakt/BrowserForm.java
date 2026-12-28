package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;

/** Sagt, womit am Computer alles geht. Fehlt nur, wo sich der Browser gewählte Dateien merken kann. */
final class BrowserForm {
    /** Brave kann es, schaltet es aber von Haus aus ab. Webseiten dürfen diese Adresse nicht öffnen, nur kopieren. */
    private static final String FLAG = "brave://flags/#file-system-access-api";

    private BrowserForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    static void card(MainActivity a) {
        if (web.Js.keeps() || web.Js.apple() || prefs(a).getBoolean("browser", false)) return;
        a.card(T.t("Hier geht nicht alles"), T.t("Tippe, um zu sehen, mit welchem Browser alle Funktionen gehen."), () -> show(a));
    }

    static void settings(MainActivity a, LinearLayout box) {
        if (web.Js.keeps() || web.Js.apple()) return;
        box.addView(Ui.button(a, T.t("Browser für alle Funktionen"), false, v -> show(a)), Ui.full(a, 14));
    }

    static void show(MainActivity a) {
        prefs(a).edit().putBoolean("browser", true).apply();
        String missing = T.t("In diesem Browser fehlen die gemeinsame Datei für die Familie und die automatische Sicherung in einen Ordner. Updates speicherst du von Hand.");
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Browser für alle Funktionen")).setOnDismissListener(d -> a.render());
        if (web.Js.brave()) {
            b.setMessage(missing + "\n\n" + T.t("Brave kann das auch, wenn du es einmal einschaltest: Öffne {0} in einem neuen Tab, stelle „File System Access API“ auf „Enabled“ und starte Brave neu. Danach darf dich jede Webseite fragen, ob sie Dateien öffnen darf. Möchtest du das nicht, nimm Chrome oder Edge.", FLAG))
                    .setNegativeButton(T.t("Schließen"), null).setPositiveButton(T.t("Adresse kopieren"), (d, w) -> {
                        web.Js.copy(FLAG);
                        a.toast(T.t("In die Zwischenablage kopiert"));
                    });
        } else {
            b.setMessage(missing + "\n\n" + T.t("Für den vollen Funktionsumfang öffne Zwergentakt am Computer mit Chrome oder Edge. Brave geht auch, dort ist einmal eine Einstellung nötig. Jeder Browser hat seine eigenen Einträge: Nimm sie mit „Sicherung speichern“ und „Sicherung einlesen“ mit."))
                    .setPositiveButton(T.t("Verstanden"), null);
        }
        b.show();
    }
}
