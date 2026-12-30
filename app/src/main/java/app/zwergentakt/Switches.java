package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Notschalter: Einzelne Funktionen lassen sich abschalten, ohne dass Einträge verloren gehen.
 * Jede Person kann das selbst tun. In der Fassung von GitHub kann zusätzlich eine kleine Datei eine fehlerhafte Funktion anhalten, siehe Halt und Rescue.
 */
final class Switches {
    static final String MIC = "mic", SCAN = "scan", FILE = "file", SYNC = "sync", TAKE = "take", CALENDAR = "calendar", VIDEO = "video";
    static final String[] KEYS = {MIC, SCAN, FILE, SYNC, TAKE, CALENDAR, VIDEO};
    static final String[] NAMES = {"Sprechen statt tippen und Mitschreiben", "Text aus Bildern lesen", "Familien-Datei auf das neue Format umstellen", "Abgleich mit der Familie", "Inhalte aus anderen Apps annehmen", "Termine in den Handykalender übernehmen", "Einführungsvideo laden"};
    static final String TITLE = "Notschalter";

    private Switches() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("switches", Context.MODE_PRIVATE);
    }

    static boolean off(Context c, String key) {
        return prefs(c).getBoolean("off_" + key, false) || !reason(c, key).isEmpty();
    }

    /** Warum die Funktion von außen angehalten ist, sonst leer. */
    static String reason(Context c, String key) {
        return Updates.paused(c, key);
    }

    /** Ein Hinweis auf „Heute“, solange etwas angehalten ist. */
    static void card(MainActivity a) {
        for (int i = 0; i < KEYS.length; i++) {
            String why = reason(a, KEYS[i]);
            if (!why.isEmpty()) a.card(T.t("Gerade angehalten: {0}", T.t(NAMES[i])), T.t("{0} Eure Einträge sind davon nicht betroffen. Sobald der Fehler behoben ist, geht es von selbst weiter.", why), () -> show(a));
        }
    }

    static void show(MainActivity a) {
        LinearLayout box = a.life.form();
        a.life.hint(box, T.t("Macht eine Funktion Ärger, schalte sie hier ab. Einträge gehen dabei nicht verloren, und du kannst sie jederzeit wieder einschalten."));
        for (int i = 0; i < KEYS.length; i++) {
            String key = KEYS[i], why = reason(a, key);
            CheckBox c = new CheckBox(a);
            c.setText(T.t(NAMES[i]));
            c.setTextColor(Ui.TEXT);
            c.setTextSize(16);
            c.setMinHeight(Ui.dp(a, 48));
            c.setChecked(!off(a, key));
            c.setEnabled(why.isEmpty());
            c.setOnCheckedChangeListener((v, on) -> prefs(a).edit().putBoolean("off_" + key, !on).apply());
            box.addView(c, Ui.full(a, 4));
            if (!why.isEmpty()) box.addView(Ui.text(a, T.t("Angehalten: {0}", why), 14, Ui.ACCENT));
        }
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new Popup(a).setTitle(T.t(TITLE)).setView(s).setPositiveButton(T.t("Fertig"), null).setOnDismissListener(d -> a.render()).show();
    }
}
