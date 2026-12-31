package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;

/**
 * Browser und Windows: sieht auf Wunsch zu den Zeiten aus Checks bei GitHub nach einer neuen Version und holt sie auf einen Tipp.
 * Laden und Prüfen übernimmt host.js, unter Windows zusammen mit windows/src/update.rs.
 */
final class Updates {
    private static final String ABOUT = "Eine neue Version lädt Zwergentakt erst, wenn du es antippst. GitHub sieht dabei wie bei jedem Aufruf die IP-Adresse, Einträge werden nicht übertragen.";
    private static final String HINT = "Höchstens zweimal am Tag. Ist Zwergentakt dann nicht offen, sieht es beim nächsten Öffnen nach.";
    private static boolean running;

    private Updates() {}

    /** Die Web-App aktualisiert sich über worker.js selbst. */
    static boolean here() {
        return web.Js.updates() != web.Js.NEVER;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    private static boolean on(Context c) {
        return prefs(c).getBoolean("on", false);
    }

    private static void turn(MainActivity a, boolean on) {
        prefs(a).edit().putBoolean("on", on).putBoolean("asked", true).remove("looked").apply();
        a.render();
    }

    /** Die gefundene neuere Version, sonst leer. */
    private static String found(Context c) {
        String v = prefs(c).getString("version", "");
        return !v.isEmpty() && Version.compare(v, Names.VERSION) > 0 ? v : "";
    }

    static void plan(Context c) {}

    /** Grund, wenn eine Funktion von außen angehalten ist, siehe Switches. Hier nie. */
    static String paused(Context c, String key) {
        return "";
    }

    static void urgent(MainActivity a) {}

    static void family(MainActivity a, LinearLayout page, int home) {}

    static void card(MainActivity a) {
        BrowserForm.card(a);
        if (!here()) return;
        String v = found(a);
        if (!v.isEmpty()) a.card(T.t("Zwergentakt {0} ist da", v), T.t("Tippe, um das Update zu installieren. Eure Einträge bleiben erhalten."), () -> install(a));
        else if (!prefs(a).getBoolean("asked", false)) a.card(T.t("Nach neuen Versionen sehen?"), T.t("Tippe, um zu wählen, ob Zwergentakt selbst nach neuen Versionen sieht."), () -> offer(a));
        if (on(a) && ChecksForm.due(a, prefs(a).getLong("looked", 0))) check(a, false);
    }

    /** Von selbst sucht die App erst, wenn jemand Ja gesagt hat. Gefragt wird einmal. */
    private static void offer(MainActivity a) {
        new Popup(a).setTitle(T.t("Updates von GitHub"))
                .setMessage(T.t("Soll Zwergentakt einmal am Tag nach einer neuen Version sehen? {0} Ändern kannst du das jederzeit unter „Einstellungen“, „Handy und Geräte“.", T.t(ABOUT)))
                .setNegativeButton(T.t("Nein"), (d, w) -> turn(a, false)).setPositiveButton(T.t("Ja"), (d, w) -> turn(a, true)).show();
    }

    static void settings(MainActivity a, LinearLayout box) {
        BrowserForm.settings(a, box);
        if (!here()) return;
        box.addView(Look.heading(a, "🆕", T.t("Updates von GitHub")), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Täglich nachsehen"), T.t("Aus")}, on(a) ? 0 : 1, i -> turn(a, i == 0)), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t(ABOUT), 14, Ui.DIM), Ui.full(a, 6));
        String v = found(a);
        if (!v.isEmpty()) box.addView(Ui.button(a, T.t("Version {0} installieren", v), true, x -> install(a)), Ui.full(a, 8));
        else box.addView(Ui.button(a, "🔄  " + T.t("Jetzt nach Updates sehen"), false, x -> {
            a.toast(T.t("Sieht bei GitHub nach …"));
            check(a, true);
        }), Ui.full(a, 8));
        if (on(a)) ChecksForm.show(a, box, HINT, () -> {});
    }

    private static void check(MainActivity a, boolean tell) {
        if (running) return;
        running = true;
        prefs(a).edit().putLong("looked", System.currentTimeMillis()).apply();
        web.Js.latest(tag -> {
            running = false;
            String v = "";
            try {
                if (!tag.isEmpty()) v = Version.of(tag);
            } catch (IllegalArgumentException e) {
                // Kein gewöhnlicher Versionsname, dann wie ohne Antwort.
            }
            if (!v.isEmpty()) prefs(a).edit().putString("version", v).apply();
            boolean news = !found(a).isEmpty();
            if (tell) a.toast(news ? T.t("Zwergentakt {0} ist da", found(a)) : v.isEmpty() ? T.t("Das hat nicht geklappt. Versuche es später noch einmal.") : T.t("Du hast schon die neueste Version."));
            if (news) a.render();
        });
    }

    // ---------------------------------------------------------------- Installieren

    private static void install(MainActivity a) {
        int kind = web.Js.updates();
        // Beim zweiten Mal kennt der Browser die Datei schon.
        if (kind == web.Js.KNOWN) load(a);
        else if (kind == web.Js.WINDOWS) ask(a, T.t("Zwergentakt lädt das Update, schließt sich und öffnet sich danach wieder. Windows fragt dabei, ob Änderungen am Computer erlaubt sind. Eure Einträge bleiben erhalten."), T.t("Installieren"));
        else if (kind == web.Js.CHOOSE) ask(a, T.t("Wähle einmal die Datei „{0}“ aus, mit der du Zwergentakt öffnest. Zwergentakt ersetzt sie durch die neue Version und lädt sich neu. Beim nächsten Update reicht ein Tipp. Eure Einträge bleiben erhalten.", web.Js.self()), T.t("Datei auswählen"));
        else ask(a, T.t("Speichere die neue Datei im selben Ordner unter demselben Namen „{0}“ und ersetze die alte, sonst findet der Browser eure Einträge nicht. Erstelle vorher eine Sicherung.", web.Js.self()), T.t("Herunterladen"));
    }

    private static void ask(MainActivity a, String text, String yes) {
        new Popup(a).setTitle(T.t("Zwergentakt {0} ist da", found(a))).setMessage(text)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(yes, (d, w) -> load(a)).show();
    }

    private static void load(MainActivity a) {
        if (running) return;
        running = true;
        web.Js.update(result -> {
            if (result.equals("load")) {
                a.toast(T.t("Das Update wird geladen …"));
                return;
            }
            running = false;
            if (result.equals("other")) a.toast(T.t("Das ist nicht die Datei, mit der Zwergentakt gerade offen ist."));
            else if (result.equals("failed")) failed(a);
        });
    }

    private static void failed(MainActivity a) {
        new Popup(a).setTitle(T.t("Updates von GitHub")).setMessage(T.t("Das Update ließ sich nicht installieren. Du kannst die Datei auch auf GitHub laden."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("GitHub öffnen"), (d, w) -> web.Js.open("https://github.com/D0J0Warden/Zwergentakt/releases/latest")).show();
    }
}
