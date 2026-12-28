package app.zwergentakt;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;

/**
 * Hilft, wenn das Handy Zwergentakt oder Google Drive im Hintergrund bremst und Einträge deshalb erst beim nächsten Öffnen ankommen.
 * Die App öffnet nur die Einstellungen. Eine Ausnahme vom Stromsparen fordert sie nicht selbst an, das erlaubt Google Play nur wenigen Apps.
 */
final class AwakeForm {
    private AwakeForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /** Nur auf Handys und Tablets. */
    static boolean here() {
        return true;
    }

    /** Xiaomi, Redmi und Poco erlauben Apps im Hintergrund erst nach dem Umstellen. */
    private static boolean strict() {
        return Build.MANUFACTURER.equalsIgnoreCase("Xiaomi");
    }

    /** Jemand hat der App die Arbeit im Hintergrund in den Einstellungen verboten. */
    static boolean limited(Context c) {
        return Build.VERSION.SDK_INT >= 28 && c.getSystemService(ActivityManager.class).isBackgroundRestricted();
    }

    /** Einmal von selbst anbieten, wo es bekanntermaßen nötig ist. */
    static boolean open(Context c) {
        return !prefs(c).getBoolean("awake", false) && Sync.any(c) && (strict() || limited(c));
    }

    static void show(MainActivity a) {
        prefs(a).edit().putBoolean("awake", true).apply();
        boolean drive = a.getPackageManager().getLaunchIntentForPackage(MobileForm.DRIVE) != null;
        LinearLayout box = a.life.form();
        if (limited(a)) box.addView(Ui.text(a, T.t("Dieses Handy lässt Zwergentakt gerade nicht im Hintergrund arbeiten."), 15, Ui.ACCENT), Ui.full(a, 0));
        box.addView(Ui.text(a, T.t("Zwergentakt gleicht auch ab, wenn die App zu ist. Manche Handys bremsen das, um Strom zu sparen. Dann kommen Einträge erst an, wenn jemand die App öffnet. Das betrifft auch Google Drive, das die Datei überträgt."), 15, Ui.TEXT), Ui.full(a, 8));
        if (strict()) {
            box.addView(Ui.text(a, T.t("Autostart: Schalte in der Liste Zwergentakt und Google Drive ein."), 15, Ui.TEXT), Ui.full(a, 18));
            box.addView(Ui.button(a, T.t("Autostart öffnen"), true, v -> autostart(a)), Ui.full(a, 10));
        }
        box.addView(Ui.text(a, T.t("Akku: Öffne beide Apps hier, tippe auf „Akku“ und wähle „Keine Einschränkungen“ oder „Uneingeschränkt“. Je nach Handy heißt es etwas anders."), 15, Ui.TEXT), Ui.full(a, 18));
        box.addView(Ui.button(a, "Zwergentakt", false, v -> details(a, a.getPackageName())), Ui.full(a, 10));
        if (drive) box.addView(Ui.button(a, "Google Drive", false, v -> details(a, MobileForm.DRIVE)), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Das ist freiwillig und kann etwas mehr Akku brauchen. Am besten stellt ihr es auf allen Handys der Familie um."), 14, Ui.DIM), Ui.full(a, 18));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Abgleich im Hintergrund")).setView(scroll).setPositiveButton(T.t("Fertig"), (d, w) -> a.render()).show();
    }

    /** Die Liste ist eine Seite des Herstellers. Fehlt sie, steht der Schalter meist auch auf der Seite der App. */
    private static void autostart(MainActivity a) {
        try {
            a.startActivity(new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        } catch (ActivityNotFoundException | SecurityException e) {
            details(a, a.getPackageName());
        }
    }

    private static void details(MainActivity a, String app) {
        MobileForm.go(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app)));
    }
}
