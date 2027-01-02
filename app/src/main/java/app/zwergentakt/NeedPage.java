package app.zwergentakt;

import android.widget.LinearLayout;

import java.util.Arrays;
import java.util.List;

/** Auswahl, welche Bereiche die Familie nutzt. In den Einstellungen und bei der Einrichtung dieselbe Liste. */
final class NeedPage {
    private final MainActivity a;

    NeedPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Welche Bereiche braucht ihr?", T.t("Tippe an, was ihr nutzen möchtet. Alles andere verschwindet aus Heute und Orga, die Suche unter „Mehr“ findet es weiterhin. Das gilt nur auf diesem Handy, Einträge gehen nie verloren."));
        rows(page);
    }

    /** Die gewählten Bereiche in einem Satz. */
    static String state(Store s) {
        List<String> on = Need.chosen(s.need, s.months());
        return on.isEmpty() ? T.t("Ohne Auswahl ist alles dabei.") : T.t("Ihr nutzt: {0}", String.join(", ", T.all(Need.names(on).toArray(new String[0]))));
    }

    void rows(LinearLayout page) {
        Store s = a.store;
        List<String> on = Need.chosen(s.need, s.months());
        page.addView(Ui.text(a, state(s), 15, Ui.ACCENT), Ui.full(a, 14));
        for (String key : Need.areas(s.months())) {
            int i = Arrays.asList(Need.KEYS).indexOf(key);
            // Was die Rolle dieses Handys nicht zeigt, steht hier nicht zur Wahl.
            boolean any = false;
            for (String name : Need.ITEMS[i]) any |= a.sees(name);
            if (any) TrackPage.row(a, page, Need.EMOJI[i], Need.NAMES[i], Need.TEXTS[i], on.contains(key), () -> {
                if (!a.store.need.remove(key)) {
                    a.store.need.add(key);
                    a.store.hidden.removeAll(Arrays.asList(Need.ITEMS[i]));
                }
                save();
            });
        }
        if (!on.isEmpty()) page.addView(Ui.button(a, T.t("Alles anzeigen"), false, v -> {
            a.store.need.clear();
            for (String[] l : Need.ITEMS) a.store.hidden.removeAll(Arrays.asList(l));
            save();
        }), Ui.full(a, 14));
    }

    private void save() {
        a.store.save();
        a.render();
    }
}
