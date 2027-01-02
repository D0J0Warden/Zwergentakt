package app.zwergentakt;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;

import java.util.List;

/** Alle Einschränkungen auf einer Seite, dazu das Fenster hinter dem Fragezeichen am Rand mit dem Guide. */
final class LimitsPage {
    static final String NAME = "Was geht wo?";

    private LimitsPage() {}

    static void draw(MainActivity a, LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, NAME, T.t("Was je nach Fassung, Gerät, Rolle oder Übertragung nicht oder nur unter einer Bedingung geht. Auf den Seiten selbst zeigt dir das Fragezeichen am rechten Rand, was dort wichtig ist: ziehen und antippen."));
        int group = -1;
        for (Limits.Row r : Limits.ROWS) {
            if (r.group != group) page.addView(Ui.title(a, T.t(Limits.GROUPS[group = r.group])));
            a.start.fold(page, r.emoji, T.t(r.title), T.t(r.text));
        }
    }

    static boolean has(MainActivity a, int tab) {
        // Der Guide passt überall.
        return true;
    }

    private static List<Limits.Row> rows(int tab) {
        return Limits.at(tab, SyncCorner.here(), Edition.medical);
    }

    /** Das Fenster zur gezeigten Seite. */
    static void show(MainActivity a) {
        int tab = a.tab;
        List<Limits.Row> l = rows(tab);
        StartPage.OPEN.clear();
        boolean spots = a.spots.can(tab);
        LinearLayout box = a.life.form();
        for (Limits.Row r : l) {
            // Eine einzige Erklärung braucht keinen Tipp extra.
            if (l.size() == 1) a.start.point(box, r.emoji, T.t(r.title), T.t(r.text));
            else a.start.fold(box, r.emoji, T.t(r.title), T.t(r.text));
        }
        AlertDialog[] d = {null};
        if (spots) button(a, box, d, "❓  " + T.t("Diese Seite erklären"), () -> a.spots.page(tab, null));
        String topic = a.start.tour.name(tab);
        if (topic != null) button(a, box, d, Look.mark("Guide") + T.t("Im Guide: {0}", topic), () -> a.start.topic(tab));
        button(a, box, d, Look.mark("Guide") + T.t("Ganzen Guide öffnen"), a.start::again);
        if (tab != MainActivity.LIMITS) button(a, box, d, Look.mark(NAME) + T.t("Alle Einschränkungen ansehen"), () -> a.open(MainActivity.LIMITS));
        if (AwakeForm.here() && l.stream().anyMatch(r -> r.title.equals("Erinnerungen") || r.title.equals("Neues kommt nicht sofort an"))) button(a, box, d, Look.mark(AwakeForm.NAME) + T.t(AwakeForm.NAME), () -> AwakeForm.show(a));
        // Vorlesehilfen erreichen das Zahnrad der Leiste nur hier.
        if (a.allowed(MainActivity.SETTINGS)) button(a, box, d, Look.mark("Einstellungen") + T.t("Einstellungen zu dieser Seite"), a.settings::choose);
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(T.t(l.isEmpty() ? "Hilfe zu dieser Seite" : "Gut zu wissen")).setView(scroll).setPositiveButton(T.t("Schließen"), null).show();
    }

    private static void button(MainActivity a, LinearLayout box, AlertDialog[] d, String text, Runnable go) {
        box.addView(Ui.button(a, text, false, v -> {
            d[0].dismiss();
            go.run();
        }), Ui.full(a, 8));
    }
}
