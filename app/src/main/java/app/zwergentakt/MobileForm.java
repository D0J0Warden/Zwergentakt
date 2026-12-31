package app.zwergentakt;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.provider.Settings;
import android.widget.LinearLayout;

/**
 * Hilft, wenn der Abgleich nur im WLAN klappt. Zwergentakt selbst macht zwischen WLAN und Mobilfunk keinen Unterschied,
 * aber Google Drive und der Datensparmodus von Android können die Datei zurückhalten. Umstellen kann das nur ein Mensch.
 */
final class MobileForm {
    static final String DRIVE = "com.google.android.apps.docs";

    private MobileForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /** Nur auf Geräten mit eigenem Mobilfunk. */
    static boolean here() {
        return true;
    }

    /** Einmal von selbst anbieten, sobald das Handy mit gemeinsamer Datei im Mobilfunk ist. */
    static boolean open(Context c) {
        return !prefs(c).getBoolean("mobile", false) && Sync.any(c) && metered(c);
    }

    /** Mobilfunk oder ein WLAN, das Android als kostenpflichtig kennt, etwa ein Hotspot. */
    static boolean metered(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        return m.getActiveNetwork() != null && m.isActiveNetworkMetered();
    }

    /** Nur wenn Android das Internet wirklich geprüft hat. WLAN ohne Internet zählt nicht. */
    static boolean online(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        android.net.NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork());
        return n != null && n.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    /** Was Android gerade am Übertragen hindert, sonst leer. */
    static String net(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        if (!online(c)) return T.t("Dieses Handy hat gerade kein Internet.");
        if (metered(c) && m.getRestrictBackgroundStatus() == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) return T.t("Der Datensparmodus hält den Abgleich im Hintergrund auf. Was hilft, steht unter „Abgleich im Mobilfunk“.");
        return "";
    }

    static void show(MainActivity a) {
        prefs(a).edit().putBoolean("mobile", true).apply();
        boolean saver = a.getSystemService(ConnectivityManager.class).getRestrictBackgroundStatus() == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED;
        Intent drive = a.getPackageManager().getLaunchIntentForPackage(DRIVE);
        LinearLayout box = a.life.form();
        if (Sync.offline(a)) box.addView(Ui.text(a, T.t("Die gemeinsame Datei ist gerade nicht erreichbar. Hat das Handy Internet?"), 15, Ui.ACCENT), Ui.full(a, 0));
        box.addView(Ui.text(a, T.t("Zwergentakt gleicht im WLAN und im Mobilfunk ab. Die Datei überträgt aber die App eures Speicherorts, zum Beispiel Google Drive, und die wartet oft auf WLAN. Stellt das bitte auf jedem Handy der Familie um:"), 15, Ui.TEXT), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Bei Google Drive geht es so: App öffnen, oben links auf die drei Striche tippen, dann „Einstellungen“. Unter „Datenverbrauch“ den Punkt „Dateien nur über WLAN übertragen“ ausschalten."), 15, Ui.TEXT), Ui.full(a, 12));
        if (drive != null) box.addView(Ui.button(a, T.t("Google Drive öffnen"), true, v -> go(a, drive)), Ui.full(a, 10));
        if (saver) {
            box.addView(Ui.text(a, T.t("Auf diesem Handy ist der Datensparmodus an. Erlaube beiden Apps die uneingeschränkte Datennutzung:"), 15, Ui.TEXT), Ui.full(a, 18));
            box.addView(Ui.button(a, "Zwergentakt", false, v -> data(a, a.getPackageName())), Ui.full(a, 10));
            if (drive != null) box.addView(Ui.button(a, "Google Drive", false, v -> data(a, DRIVE)), Ui.full(a, 8));
        }
        box.addView(Ui.text(a, T.t("Im Mobilfunk spart Zwergentakt Daten: Eigene Einträge gehen gebündelt raus, höchstens einmal pro Minute. Nach Neuem von den anderen sieht die App alle 5 Minuten. Bei geschlossener App überträgt sie die Datei nur, wenn sich etwas geändert hat, sonst höchstens alle 30 Minuten. Wischst du auf einer Seite oben nach unten, gleicht sie sofort ab."), 14, Ui.DIM), Ui.full(a, 18));
        box.addView(Ui.text(a, T.t("Die Uhrzeit des letzten Abgleichs zeigt, wann dieses Handy die Datei zuletzt gelesen und geschrieben hat. Ob der Speicherort, zum Beispiel Google Drive, sie schon hochgeladen hat, erfährt Zwergentakt nicht."), 14, Ui.DIM), Ui.full(a, 10));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new Popup(a).setTitle(T.t("Abgleich im Mobilfunk")).setView(scroll).setPositiveButton(T.t("Fertig"), (d, w) -> a.render()).show();
    }

    private static void data(MainActivity a, String app) {
        go(a, new Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, Uri.parse("package:" + app)));
    }

    static void go(MainActivity a, Intent i) {
        try {
            a.startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            a.toast(T.t("Das lässt sich hier nicht öffnen."));
        }
    }
}
