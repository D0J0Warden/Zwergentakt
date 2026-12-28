package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Menüs anpassen: nach Alter empfohlen oder selbst gewählt, für Heute, Tagebuch und Orga. */
final class MenuPage {
    private final MainActivity a;
    private int part;

    MenuPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        Store store = a.store;
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Menüs anpassen", T.t("Was auf Heute, im Tagebuch und im Reiter Orga steht. Gilt nur auf diesem Handy. Einträge gehen dabei nie verloren."));

        if (store.hasBirthDay) {
            page.addView(Ui.choice(a, new String[] {T.t("Nach Alter"), T.t("Selbst wählen")}, store.autoMenu ? 0 : 1, i -> {
                if (i == 0) auto();
                else own();
            }), Ui.full(a, 14));
            a.life.hint(page, store.autoMenu ? T.t("Empfehlung für: {0}. Wird dein Kind älter, ändert sich die Auswahl von selbst.", T.t(Menus.STAGES[a.stage()]))
                    : T.t("Die Seiten bleiben so, wie du sie einrichtest. Was nicht mehr zum Alter passt, verschwindet, außer du hast es selbst hinzugefügt."));
        } else a.life.hint(page, T.t("Mit dem Geburtstag passt die App die Menüs auf Wunsch von selbst an das Alter an."));
        page.addView(Ui.button(a, T.t("Was möchtet ihr festhalten?"), false, v -> a.open(MainActivity.TRACK)), Ui.full(a, 10));
        if (!Track.chosen(store.track, store.months()).isEmpty()) a.life.hint(page, TrackPage.state(store));
        page.addView(Ui.button(a, T.t("Welche Bereiche braucht ihr?"), false, v -> a.open(MainActivity.NEED)), Ui.full(a, 10));
        page.addView(Ui.button(a, T.t("Eigene Kacheln"), false, v -> a.open(MainActivity.TILES)), Ui.full(a, 10));
        page.addView(Ui.button(a, T.t("Empfehlung für ein Alter übernehmen"), false, v -> recommend()), Ui.full(a, 10));

        page.addView(Ui.choice(a, new String[] {T.t("Heute"), T.t("Tagebuch"), T.t("Orga")}, part, i -> {
            part = i;
            a.render();
        }), Ui.full(a, 24));
        if (part == 2) orga(page);
        else list(page, part == 0 ? store.today() : store.diary(), part == 0 ? Menus.TODAY : Menus.DIARY);
    }

    private void auto() {
        a.store.autoMenu = true;
        a.store.shown.clear();
        a.store.hidden.clear();
        save();
    }

    private void own() {
        a.store.ownMenu();
        save();
    }

    private void recommend() {
        new AlertDialog.Builder(a).setTitle(T.t("Empfehlung für ein Alter übernehmen")).setItems(T.all(Menus.STAGES), (d, i) -> {
            Store s = a.store;
            s.autoMenu = false;
            Menus.apply(i, s.months(), s.home, s.diary, s.shown, s.hidden);
            a.toast(T.t("Übernommen. Du kannst alles weiter anpassen."));
            save();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void save() {
        a.store.save();
        a.render();
    }

    /** Die Punkte einer Seite zum Ordnen und Entfernen, darunter alles Übrige zum Hinzufügen. */
    private void list(LinearLayout page, List<String> all, String[] known) {
        Store store = a.store;
        List<String> items = new ArrayList<>(), rest = new ArrayList<>();
        for (String name : all) (Arrays.asList(known).contains(name) && !idle(name) && a.fits(name) ? items : rest).add(name);
        if (part == 0) a.life.hint(page, T.t("Knöpfe stehen oben, Karten wie Hinweise und Ablauf darunter."));
        OrderForm.rows(a, page, items, name -> Look.mark(name) + T.t(part == 0 ? name : label(name)), 1, () -> {
            boolean today = part == 0;
            store.ownMenu();
            List<String> own = today ? store.home : store.diary;
            own.clear();
            own.addAll(items);
            own.addAll(rest);
            save();
        });
        List<String> more = new ArrayList<>();
        for (String name : known) if (!items.contains(name) && !idle(name) && a.tracked(name)) more.add(name);
        if (!more.isEmpty()) page.addView(Ui.button(a, T.t("Hinzufügen"), true, v -> add(more)), Ui.full(a, 14));
    }

    /** Was nicht zum Alter passt, steht hinten und ist gekennzeichnet. */
    private void add(List<String> more) {
        List<String> names = new ArrayList<>(more);
        names.sort((x, y) -> Boolean.compare(!a.fits(x), !a.fits(y)));
        String[] text = new String[names.size()];
        for (int i = 0; i < text.length; i++) {
            String name = T.t(part == 0 ? names.get(i) : label(names.get(i)));
            text[i] = a.fits(names.get(i)) ? name : T.t("{0} (eher für ein anderes Alter)", name);
        }
        boolean[] on = new boolean[text.length];
        new AlertDialog.Builder(a).setTitle(T.t("Hinzufügen")).setMultiChoiceItems(text, on, (d, i, set) -> on[i] = set).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    Store store = a.store;
                    store.ownMenu();
                    List<String> own = part == 0 ? store.home : store.diary;
                    for (int i = 0; i < on.length; i++) if (on[i]) store.show(own, names.get(i));
                    save();
                }).show();
    }

    private void orga(LinearLayout page) {
        a.life.hint(page, T.t("Tippe an, was du sehen möchtest. Ausgeblendetes findet die Suche unter „Mehr“ weiterhin."));
        for (String name : Menus.ORGA) {
            if (!a.tracked(name)) continue;
            boolean on = a.inOrga(name);
            a.life.tick(page, T.t(name), Life.fits(name, a.store.months()) || a.store.months() < 0 ? "" : T.t("Eher für ein anderes Alter"), on, () -> {
                Store s = a.store;
                s.ownMenu();
                s.allAges = false;
                s.hidden.remove(name);
                if (on) s.hidden.add(name);
                else if (!a.fits(name)) s.shown.add(name);
                save();
            }, null);
        }
    }

    private boolean idle(String name) {
        return part == 0 && Menus.dormant(name, a.store.simple);
    }

    private String label(String name) {
        return DiaryPage.label(name, a.store);
    }
}
