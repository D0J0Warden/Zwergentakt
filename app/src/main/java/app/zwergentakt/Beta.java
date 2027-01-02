package app.zwergentakt;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;
import java.util.List;

/** Bereiche in Erprobung. Gespeichert bleibt der Name ohne Zusatz, sonst gingen Sterne und Kacheln verloren. Place.NAME trägt den Zusatz schon immer selbst. */
final class Beta {
    private static final List<String> ALL = Arrays.asList("Vorrat und Inventar", "Kaufratgeber", "Betreuung", "Budgetplaner", "Zeitumstellung und Reise", "Album", DinnerPage.NAME, BinPage.NAME);
    static final String MARK = " (Beta)";
    /** So heißt der Reiter unter „Orga“, in dem sie alle stehen. */
    static final String GROUP = "Beta-Module";

    private Beta() {}

    static boolean is(String name) {
        return ALL.contains(name) || name.equals(Place.NAME) || name.equals(Place.FAMILY);
    }

    /** Der Name in der Sprache der App, wenn nötig mit Zusatz. */
    static String name(String name) {
        return T.t(name) + (ALL.contains(name) ? MARK : "");
    }

    /** Der Hinweis unter der Überschrift der Seite. */
    static void note(MainActivity a, LinearLayout page, String name) {
        if (!ALL.contains(name)) return;
        TextView t = Ui.text(a, "🧪  " + T.t("Beta-Version") + ". " + T.t("Dieser Bereich ist noch in Erprobung. Prüfe Wichtiges bitte selbst noch einmal."), 14, Ui.ACCENT);
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        t.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        page.addView(t, Ui.full(a, 10));
    }
}
