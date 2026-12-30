package app.zwergentakt;

import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;

/**
 * Hilft, wenn das Handy Zwergentakt oder Google Drive beim Stromsparen bremst: Dann kommen Erinnerungen zu spät und Einträge erst beim nächsten Öffnen.
 * Die App öffnet nur die Einstellungen. Eine Ausnahme vom Stromsparen fordert sie nicht selbst an, das erlaubt Google Play nur wenigen Apps.
 */
final class AwakeForm {
    static final String NAME = "Energiesparen";
    /** Listen der Hersteller: Kennung, dann Paket und Seite im Wechsel. Welche es gibt, hängt vom Handy ab, sonst öffnet sich die Seite der App. */
    private static final String[][] LISTS = {
            {"xiaomi", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
            {"samsung", "com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity", "com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"},
            {"huawei honor", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity", "com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"},
            {"oppo realme oneplus", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity", "com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
            {"vivo", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"}};

    private AwakeForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /** Nur auf Handys und Tablets. */
    static boolean here() {
        return true;
    }

    /** Die Zeile des Herstellers, null = Android bremst dort nicht stärker als üblich. */
    private static String[] list() {
        String maker = Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT);
        for (String[] l : LISTS) if (java.util.Arrays.asList(l[0].split(" ")).contains(maker)) return l;
        return null;
    }

    /** Diese Handys bremsen auch Apps, die täglich benutzt werden. Samsung trifft nur selten genutzte. */
    static boolean strict() {
        return list() != null && !Build.MANUFACTURER.equalsIgnoreCase("samsung");
    }

    /** Jemand hat der App die Arbeit im Hintergrund in den Einstellungen verboten. */
    static boolean limited(Context c) {
        return Build.VERSION.SDK_INT >= 28 && c.getSystemService(ActivityManager.class).isBackgroundRestricted();
    }

    /** Vom Stromsparen ausgenommen. Nachsehen darf jede App. */
    static boolean free(Context c) {
        return !limited(c) && c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    /** Für die Einstellungen. */
    static String state(Context c) {
        return limited(c) ? "Eingeschränkt, bitte umstellen" : free(c) ? "Zwergentakt wird nicht gebremst" : "Falls Erinnerungen oder Einträge zu spät kommen";
    }

    /** Einmal von selbst anbieten, wo es bekanntermaßen nötig ist. */
    static boolean open(Context c) {
        return !prefs(c).getBoolean("awake", false) && (limited(c) || Sync.any(c) && strict() && !free(c));
    }

    static void show(MainActivity a) {
        prefs(a).edit().putBoolean("awake", true).apply();
        LinearLayout box = a.life.form();
        if (limited(a)) say(a, box, 0, "⚠️  " + T.t("Dieses Handy lässt Zwergentakt gerade nicht im Hintergrund arbeiten."), Ui.ACCENT);
        else if (free(a)) say(a, box, 0, "✓  " + T.t("Android bremst Zwergentakt auf diesem Handy nicht."), Ui.SLEEP);
        else say(a, box, 0, T.t("Android spart bei Zwergentakt gerade Strom. Meistens stört das nicht. Kommt etwas zu spät, stelle es um."), Ui.DIM);
        say(a, box, 8, T.t("Manche Handys bremsen Apps, die nicht offen sind, um Strom zu sparen. Dann kommen Erinnerungen zu spät und Einträge der anderen erst, wenn du die App öffnest."), Ui.TEXT);
        say(a, box, 18, T.t("Öffne die Akku-Einstellung und wähle „Uneingeschränkt“ oder „Keine Einschränkungen“. Je nach Handy heißt es etwas anders.") + " " + T.t("Siehst du zuerst die App-Infos, tippe dort auf „Akku“."), Ui.TEXT);
        box.addView(Ui.button(a, T.t("Akku-Einstellung öffnen"), !free(a), v -> battery(a, a.getPackageName())), Ui.full(a, 10));
        if (list() != null) {
            String maker = list()[0];
            say(a, box, 18, maker.equals("samsung") ? T.t("Samsung legt selten genutzte Apps zusätzlich schlafen. Nimm Zwergentakt unter „Akku“ und „Limits für Hintergrundnutzung“ in die Liste der Apps auf, die nie schlafen.")
                    : maker.startsWith("huawei") ? T.t("Huawei und Honor: Schalte beim App-Start die automatische Verwaltung für Zwergentakt aus und erlaube alle drei Punkte.")
                    : T.t("Autostart: Schalte in der Liste Zwergentakt und die App eures Speicherorts ein, zum Beispiel Google Drive."), Ui.TEXT);
            box.addView(Ui.button(a, T.t("Seite des Herstellers öffnen"), strict(), v -> maker(a)), Ui.full(a, 10));
        }
        if (Sync.any(a) && a.getPackageManager().getLaunchIntentForPackage(MobileForm.DRIVE) != null) {
            say(a, box, 18, T.t("Auch die App, die eure gemeinsame Datei überträgt, sollte nicht gebremst werden, zum Beispiel Google Drive."), Ui.TEXT);
            box.addView(Ui.button(a, "Google Drive", false, v -> battery(a, MobileForm.DRIVE)), Ui.full(a, 10));
        }
        say(a, box, 18, T.t("Findest du den Punkt dort nicht, hilft die Liste aller Apps: Wähle oben „Alle Apps“, dann Zwergentakt und „Nicht optimieren“."), Ui.DIM);
        box.addView(Ui.button(a, T.t("Liste aller Apps öffnen"), false, v -> MobileForm.go(a, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))), Ui.full(a, 10));
        say(a, box, 18, T.t("Das ist freiwillig und kann etwas mehr Akku brauchen. Am besten stellt ihr es auf allen Handys der Familie um."), Ui.DIM);
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new Popup(a).setTitle(T.t(NAME)).setView(scroll).setPositiveButton(T.t("Fertig"), (d, w) -> a.render()).show();
    }

    private static void say(MainActivity a, LinearLayout box, int gap, String text, int color) {
        box.addView(Ui.text(a, text, 15, color), Ui.full(a, gap));
    }

    /** Die Liste des Herstellers. Fehlt sie, steht der Schalter meist auch auf der Seite der App. */
    private static void maker(MainActivity a) {
        String[] l = list();
        for (int i = 1; l != null && i < l.length; i += 2) if (start(a, new Intent().setClassName(l[i], l[i + 1]))) return;
        battery(a, a.getPackageName());
    }

    /** Direkt zum Akku dieser App. Kennt das Handy die Seite nicht, geht es zu den App-Infos, dort steht der Akku eine Ebene tiefer. */
    private static void battery(MainActivity a, String app) {
        Uri uri = Uri.parse("package:" + app);
        if (!start(a, new Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", uri))) MobileForm.go(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri));
    }

    private static boolean start(MainActivity a, Intent i) {
        try {
            a.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
