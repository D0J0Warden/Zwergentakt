package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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
        if (Sync.any(a)) page.addView(Ui.button(a, T.t("Von jemand anderem übernehmen"), false, v -> adopt()), Ui.full(a, 10));
        if (!before().isEmpty()) page.addView(Ui.button(a, T.t("Vorherige Einrichtung zurückholen"), false, v -> {
            String log = before();
            keep("");
            take(log);
            a.toast(T.t("Alles ist wieder wie vorher."));
        }), Ui.full(a, 10));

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
        new Popup(a).setTitle(T.t("Empfehlung für ein Alter übernehmen")).setItems(T.all(Menus.STAGES), (d, i) -> {
            Store s = a.store;
            s.autoMenu = false;
            Menus.apply(i, s.months(), s.home, s.diary, s.shown, s.hidden);
            a.toast(T.t("Übernommen. Du kannst alles weiter anpassen."));
            save();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private String before() {
        return a.getSharedPreferences("phone", android.content.Context.MODE_PRIVATE).getString("setupBefore", "");
    }

    private void keep(String log) {
        a.getSharedPreferences("phone", android.content.Context.MODE_PRIVATE).edit().putString("setupBefore", log).apply();
    }

    /** So eingerichtet wie das Handy von jemandem aus der Familie. */
    void adopt() {
        Map<String, String> all = Sync.setups(a);
        if (all.isEmpty()) {
            new Popup(a).setTitle(T.t("Von jemand anderem übernehmen"))
                    .setMessage(T.t("Noch liegt keine Einrichtung von anderen vor. Dafür braucht das andere Handy mindestens Version 5.8 und muss einmal abgeglichen haben."))
                    .setPositiveButton(T.t("Verstanden"), null).show();
            return;
        }
        String[] names = all.keySet().toArray(new String[0]);
        new Popup(a).setTitle(T.t("Von wem übernehmen?")).setItems(names, (d, i) -> confirm(names[i], all.get(names[i]))).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void confirm(String name, String log) {
        new Popup(a).setTitle(T.t("Einrichtung von {0}", name))
                .setMessage(T.t("Heute, Tagebuch und Orga sehen danach auf diesem Handy so aus wie bei {0}. Das gilt für alle Kinder auf diesem Handy. Einträge ändern sich nicht, und du kannst es wieder zurückholen.", name))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), (d, w) -> {
                    Map<String, Integer> sleep = new TreeMap<>();
                    for (int f : Homes.ids(a)) for (int k : Homes.kids(a, f)) sleep.put(Homes.slot(a, f, k), k == a.store.id ? a.store.sleepMode : new Store(a, k).sleepMode);
                    keep(Setup.pack(a.store, sleep));
                    take(log);
                    a.toast(T.t("Übernommen. Du kannst alles weiter anpassen."));
                }).show();
    }

    private void take(String log) {
        if (!Setup.apply(a.store, log)) return;
        a.store.save();
        for (int f : Homes.ids(a)) for (int k : Homes.kids(a, f)) {
            int mode = Setup.sleep(log, Homes.slot(a, f, k));
            if (mode < 0) continue;
            Store s = k == a.store.id ? a.store : new Store(a, k);
            if (s.sleepMode == mode) continue;
            s.sleepMode = mode;
            s.save();
        }
        a.reload();
        a.render();
    }

    private void save() {
        a.store.save();
        a.render();
    }

    /** Die Punkte einer Seite zum Ordnen und Entfernen, darunter alles Übrige zum Hinzufügen. */
    private void list(LinearLayout page, List<String> all, String[] known) {
        Store store = a.store;
        List<String> items = new ArrayList<>(), rest = new ArrayList<>();
        for (String name : all) (Arrays.asList(known).contains(name) && !idle(part, name) && a.fits(name) ? items : rest).add(name);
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
        LinearLayout line = Ui.row(a);
        line.setGravity(android.view.Gravity.END);
        line.addView(a.edit.symbol(R.drawable.ic_add, "Hinzufügen", false, () -> add(part)), a.edit.size(0));
        page.addView(line, Ui.full(a, 10));
    }

    /** Fenster zum Hinzufügen, part = 0 für Heute, 1 für das Tagebuch. Was nicht zum Alter passt, steht hinten und ist gekennzeichnet. */
    void add(int part) {
        List<String> there = part == 0 ? a.store.today() : a.store.diary(), names = new ArrayList<>();
        for (String name : part == 0 ? Menus.TODAY : Menus.DIARY) if (!(there.contains(name) && a.fits(name)) && !idle(part, name) && a.tracked(name)) names.add(name);
        names.sort((x, y) -> Boolean.compare(!a.fits(x), !a.fits(y)));
        String[] text = new String[names.size()];
        for (int i = 0; i < text.length; i++) {
            String name = T.t(part == 0 ? names.get(i) : label(names.get(i)));
            text[i] = a.fits(names.get(i)) ? name : T.t("{0} (eher für ein anderes Alter)", name);
        }
        boolean[] on = new boolean[text.length];
        AlertDialog.Builder b = new Popup(a);
        if (a.store.can(Rights.TILE)) b.setNeutralButton(T.t("Neue Kachel"), (d, w) -> a.tiles.form(null));
        b.setTitle(T.t("Hinzufügen")).setMultiChoiceItems(text, on, (d, i, set) -> on[i] = set).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    Store store = a.store;
                    store.ownMenu();
                    List<String> own = part == 0 ? store.home : store.diary;
                    for (int i = 0; i < on.length; i++) if (on[i]) store.show(own, names.get(i));
                    save();
                }).show();
    }

    /** Ein- und Ausblenden, auch direkt im Reiter Orga. */
    void orga(LinearLayout page) {
        a.life.hint(page, T.t("Tippe an, was du sehen möchtest. Ausgeblendetes findet die Suche unter „Mehr“ weiterhin."));
        List<String> names = new ArrayList<>(Arrays.asList(Menus.ORGA));
        names.sort((x, y) -> Boolean.compare(Beta.is(x), Beta.is(y)));
        boolean beta = false;
        for (String name : names) {
            if (!a.tracked(name)) continue;
            if (Beta.is(name) && !beta) {
                beta = true;
                page.addView(Ui.title(a, T.t(Beta.GROUP)));
            }
            boolean on = a.inOrga(name);
            a.life.tick(page, Beta.name(name), Life.fits(name, a.store.months()) || a.store.months() < 0 ? "" : T.t("Eher für ein anderes Alter"), on, () -> {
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

    private boolean idle(int part, String name) {
        return part == 0 && Menus.dormant(name, a.store.simple);
    }

    private String label(String name) {
        return DiaryPage.label(name, a.store);
    }
}
