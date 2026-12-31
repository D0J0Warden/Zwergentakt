package app.zwergentakt;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bis zu drei Favoriten in der grünen Leiste am linken Rand (HintEdge). Ohne eigene Auswahl sind es die ersten drei mit Stern. */
final class SideStars {
    static final int MOST = 3;
    private static final String KEY = "quick";

    private SideStars() {}

    /** Die Namen der Einträge, höchstens drei. Was die Rolle nicht zeigt oder die Fassung nicht hat, fehlt. */
    static List<String> picks(MainActivity a) {
        String own = HintEdge.prefs(a).getString(KEY, null);
        List<String> l = new ArrayList<>();
        for (String n : own == null ? a.store.favorites : java.util.Arrays.asList(own.split("\n"))) if (!n.isEmpty() && l.size() < MOST && Edition.has(n) && a.sees(n)) l.add(n);
        return l;
    }

    /** Ob hier schon einmal selbst ausgewählt wurde. */
    static boolean own(MainActivity a) {
        return HintEdge.prefs(a).contains(KEY);
    }

    private static void save(MainActivity a, List<String> l) {
        HintEdge.prefs(a).edit().putString(KEY, String.join("\n", l)).apply();
        a.render();
    }

    static String emoji(String name) {
        String m = Look.mark(name).trim();
        return m.isEmpty() ? "⭐" : m;
    }

    static void open(MainActivity a, String name) {
        Runnable r = MorePage.entries(a, new LinkedHashMap<>()).get(name);
        if (r != null) r.run();
        else choose(a);
    }

    static void choose(MainActivity a) {
        choose(a, -1);
    }

    /** slot: der Platz, dessen Favorit getauscht wird, -1 = alle ändern. */
    static void choose(MainActivity a, int slot) {
        List<String> on = picks(a);
        if (slot >= on.size()) slot = -1;
        String old = slot < 0 ? null : on.get(slot);
        AlertDialog[] open = {null};
        LinearLayout box = a.life.form(), rows = Ui.column(a);
        if (old != null) {
            box.addView(Ui.text(a, T.t("Tippe auf den Bereich, der stattdessen in der Leiste stehen soll."), 14, Ui.DIM));
            box.addView(Ui.button(a, T.t("Aus der Leiste nehmen"), false, v -> {
                on.remove(old);
                save(a, on);
                open[0].dismiss();
            }), Ui.full(a, 8));
        } else box.addView(Ui.text(a, T.t("Tippe auf bis zu drei Einträge. Ohne eigene Auswahl stehen hier die ersten drei mit Stern."), 14, Ui.DIM));
        box.addView(rows);
        Map<String, String> topics = new LinkedHashMap<>();
        MorePage.entries(a, topics);
        List<String> names = new ArrayList<>(on);
        if (old == null) for (String n : on) row(a, rows, n, topics.getOrDefault(n, ""), on, null, open);
        // Einzelne Einstellungen sind keine Bereiche.
        List<String> places = new ArrayList<>();
        for (String n : topics.keySet()) if (!topics.get(n).equals("Einstellungen")) places.add(n);
        List<String> often = Often.top(a, places);
        boolean counted = !often.isEmpty();
        if (!counted) often = Often.start(places);
        // Wer einen Speiseplan führt, will ihn meist schnell aufschlagen.
        else if (places.contains("Speiseplan") && !often.contains("Speiseplan") && a.school.planned()) often.add("Speiseplan");
        often.removeAll(names);
        if (!often.isEmpty()) {
            rows.addView(Ui.title(a, T.t(counted ? "Häufig genutzt" : "Vorschläge")));
            if (counted) rows.addView(Ui.text(a, T.t("Gezählt wird nur auf diesem Gerät."), 13, Ui.DIM));
            for (String n : often) row(a, rows, n, topics.get(n), on, old, open);
            names.addAll(often);
        }
        int shown = names.size();
        for (String n : a.store.favorites) if (topics.containsKey(n) && !names.contains(n)) names.add(n);
        // Einzelne Einstellungen wären zu viele, mit Stern stehen sie trotzdem hier. Was im Reiter Orga steht, kommt zuerst.
        for (String n : Menus.ORGA) if (topics.containsKey(n) && !names.contains(n)) names.add(n);
        for (String n : topics.keySet()) if (!topics.get(n).equals("Einstellungen") && !names.contains(n)) names.add(n);
        if (!names.contains("Einstellungen") && topics.containsKey("Einstellungen")) names.add("Einstellungen");
        if (shown > 0 && shown < names.size()) rows.addView(Ui.title(a, T.t("Alle Bereiche")));
        for (String n : names.subList(shown, names.size())) row(a, rows, n, topics.getOrDefault(n, ""), on, old, open);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        AlertDialog d = new Popup(a).setTitle(old == null ? T.t("Favoritenleiste") : T.t("Statt „{0}“", T.t(old))).setView(scroll).setPositiveButton(T.t(old == null ? "Fertig" : "Abbrechen"), null).show();
        open[0] = d;
        d.setOnDismissListener(x -> a.render());
    }

    private static void row(MainActivity a, LinearLayout rows, String name, String topic, List<String> on, String old, AlertDialog[] open) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 16), Ui.dp(a, 9));
        Look.lead(row, Look.sign(a, emoji(name), 40));
        text.addView(Ui.text(a, Beta.name(name), 16, Ui.TEXT));
        if (!topic.isEmpty() && !topic.equals(name)) text.addView(Ui.text(a, T.t(topic), 13, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        TextView mark = Ui.text(a, "", 22, Ui.LIGHT_SLEEP);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark);
        Runnable show = () -> {
            boolean is = on.contains(name);
            mark.setText(is ? "✓" : "○");
            row.setBackground(Ui.box(a, is ? Ui.TODO : Ui.SURFACE, Ui.ROUND));
            row.setContentDescription(T.t(name) + (is ? T.t(", ausgewählt") : ""));
        };
        show.run();
        row.setOnClickListener(v -> {
            if (old != null) {
                on.set(on.indexOf(old), name);
                save(a, on);
                open[0].dismiss();
                a.toast(T.t("{0} steht jetzt in der Leiste.", T.t(name)));
                return;
            }
            if (!on.contains(name) && on.size() >= MOST) {
                a.toast(T.t("Drei passen in die Leiste. Nimm zuerst einen Eintrag heraus."));
                return;
            }
            if (!on.remove(name)) on.add(name);
            show.run();
            save(a, on);
        });
        rows.addView(row, Ui.full(a, 6));
    }
}
