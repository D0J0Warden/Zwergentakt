package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Alle Kinder und mit wem sie geteilt sind. Eine Einladung gilt für alle Kinder, die sich dieselben Personen teilen, etwa in Patchwork-Familien. */
final class FamiliesPage {
    private final MainActivity a;
    /** Die Kinder für die Datei, die gerade ausgesucht wird. */
    private List<Integer> chosen = new ArrayList<>();

    FamiliesPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Kinder und Profile", T.t("Teile ein Kind mit den Personen, die sich darum kümmern. Alle sehen dieselben Einträge, andere Kinder bleiben für sie unsichtbar."));
        for (int id : Sync.circles(a)) circle(page, id);
        for (int id : Children.ids(a)) if (!Sync.active(a, id)) alone(page, id);
        page.addView(Ui.button(a, T.t("Weiteres Kind hinzufügen"), true, v -> a.addChild()), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Einladung annehmen"), false, v -> invited()), Ui.full(a, 10));
        a.life.hint(page, T.t("Hat jemand ein Kind mit dir geteilt? Dann nimm hier die Einladung an."));
        if (Children.several(a)) page.addView(Ui.button(a, T.t("{0} von diesem Handy entfernen", Children.name(a, a.store.id)), false, v -> remove()), Ui.full(a, 18));
    }

    private LinearLayout card(LinearLayout page) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        page.addView(box, Ui.full(a, 10));
        return box;
    }

    /** Kinder mit denselben Personen. */
    private void circle(LinearLayout page, int id) {
        LinearLayout box = card(page), buttons = Ui.row(a);
        String group = Children.group(a, id), people = Sync.people(a, id), wait = Sync.waiting(a, Sync.file(a, id)), stuck = Sync.blocked(a, id);
        if (!group.isEmpty()) box.addView(Ui.text(a, group, 15, Children.color(a, id)));
        box.addView(Ui.head(a, names(Sync.circle(a, id)), 19));
        box.addView(Ui.text(a, people.isEmpty() ? T.t("Noch niemand dabei. Tippe auf „Einladen“.") : T.t("Gemeinsam mit {0}", people), 15, Ui.TEXT), Ui.full(a, 4));
        box.addView(Ui.text(a, stuck.isEmpty() ? Sync.state(a, id) : stuck, 14, stuck.isEmpty() ? Ui.DIM : Ui.ACCENT), Ui.full(a, 4));
        if (!wait.isEmpty()) box.addView(Ui.button(a, T.t("Neu geteilt: {0}. Hinzufügen", wait), true, v -> accept(android.net.Uri.parse(Sync.file(a, id)))), Ui.full(a, 10));
        int role = Sync.role(a, id);
        if (role != Role.PARENT) box.addView(Ui.text(a, T.t("Deine Rolle: {0}", T.t(Role.NAMES[role])), 14, Ui.DIM), Ui.full(a, 4));
        else if (!Sync.locked(a, id)) buttons.addView(Ui.button(a, T.t("Einladen"), false, v -> ParentLock.guard(a, ParentLock.FAMILY, () -> a.more.familyCreated(id))), Ui.share(a, 0));
        buttons.addView(Ui.button(a, T.t("Verwalten"), false, v -> ParentLock.guard(a, ParentLock.FAMILY, () -> a.more.manage(id))), Ui.share(a, buttons.getChildCount() == 0 ? 0 : 8));
        box.addView(buttons, Ui.full(a, 10));
        if (role == Role.PARENT && !people.isEmpty()) box.addView(Ui.button(a, Look.mark("Rollen") + T.t("Rollen"), false, v -> ParentLock.guard(a, ParentLock.FAMILY, () -> a.team.openRoles(id))), Ui.full(a, 8));
    }

    private void alone(LinearLayout page, int id) {
        LinearLayout box = card(page);
        box.addView(Ui.head(a, Children.name(a, id), 19));
        box.addView(Ui.text(a, T.t("Nur auf diesem Handy"), 14, Ui.DIM), Ui.full(a, 4));
        box.addView(Ui.button(a, T.t("Teilen"), false, v -> share(id)), Ui.full(a, 10));
    }

    String names(List<Integer> ids) {
        List<String> l = new ArrayList<>();
        for (int x : ids) l.add(Children.name(a, x));
        return String.join(", ", l);
    }

    // ---------------------------------------------------------------- Teilen

    void share(int id) {
        ParentLock.guard(a, ParentLock.FAMILY, () -> shareForm(id));
    }

    private void shareForm(int id) {
        if (!new Store(a, id).hasBirthDay) {
            invited();
            return;
        }
        LinearLayout box = a.life.form();
        AlertDialog[] shown = new AlertDialog[1];
        boolean known = false;
        for (int with : Sync.circles(a)) {
            if (Sync.locked(a, with)) continue;
            if (!known) box.addView(Ui.text(a, T.t("Mit denselben Personen wie bei:"), 15, Ui.TEXT));
            known = true;
            String people = Sync.people(a, with);
            box.addView(Ui.button(a, names(Sync.circle(a, with)) + (people.isEmpty() ? "" : " (" + people + ")"), true, v -> {
                shown[0].dismiss();
                join(id, with);
            }), Ui.full(a, 8));
        }
        box.addView(Ui.text(a, known ? T.t("Oder mit anderen Personen:") : T.t("So geht es: Du legst eine Datei in Google Drive an und lädst die andere Person ein. Danach gleichen sich eure Handys von selbst ab."), 15, known ? Ui.TEXT : Ui.DIM), Ui.full(a, known ? 18 : 0));
        List<Integer> ids = new ArrayList<>();
        ids.add(id);
        boolean first = true;
        for (int x : Children.ids(a)) {
            if (x == id || Sync.active(a, x) || !new Store(a, x).hasBirthDay) continue;
            if (first) box.addView(Ui.text(a, T.t("Gleich mit teilen:"), 15, Ui.TEXT), Ui.full(a, 12));
            first = false;
            CheckBox c = new CheckBox(a);
            c.setText(Children.name(a, x));
            c.setTextColor(Ui.TEXT);
            c.setTextSize(16);
            c.setMinHeight(Ui.dp(a, 48));
            c.setOnCheckedChangeListener((v, on) -> {
                if (on) ids.add(x);
                else ids.remove((Integer) x);
            });
            box.addView(c);
        }
        EditText me = a.field(T.t("Dein Name, zum Beispiel Mama"), a.store.me);
        box.addView(me, Ui.full(a, 12));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        shown[0] = new AlertDialog.Builder(a).setTitle(T.t("{0} teilen", Children.name(a, id))).setView(scroll)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
                    a.more.rename(me);
                    chosen = ids;
                    a.pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                            .putExtra(Intent.EXTRA_TITLE, "Zwergentakt " + names(ids).replaceAll("[\\\\/:*?\"<>|]", " ") + ".json"), MainActivity.NEW_FAMILY);
                }).show();
    }

    /** Ein weiteres Kind in eine vorhandene Datei, ohne neue Einladung. */
    private void join(int id, int with) {
        Runnable add = () -> {
            Sync.add(a, id, with);
            a.render();
            a.handler.postDelayed(a::syncNow, 300);
            String people = Sync.people(a, with);
            a.toast(people.isEmpty() ? T.t("{0} wird jetzt mit geteilt.", Children.name(a, id)) : T.t("{0} erscheint bald auch bei: {1}", Children.name(a, id), people));
        };
        if (!Sync.older(a, with)) {
            add.run();
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("Erst alle Handys aktualisieren"))
                .setMessage(T.t("Auf einem anderen Handy läuft noch eine ältere Version. Es gleicht erst wieder ab, wenn Zwergentakt dort mindestens Version 3.15 hat. Einträge gehen dabei nicht verloren."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Trotzdem teilen"), (d, w) -> add.run()).show();
    }

    /** Die Datei ist ausgesucht. */
    void created(android.net.Uri uri) {
        if (!Sync.members(a, uri.toString()).isEmpty()) {
            a.toast(T.t("Diese Datei wird schon benutzt."));
            return;
        }
        List<Integer> ids = chosen.isEmpty() ? new ArrayList<>(java.util.Collections.singletonList(a.store.id)) : chosen;
        chosen = new ArrayList<>();
        String code = Vault.newCode();
        for (int i = 0; i < ids.size(); i++) Sync.connect(a, ids.get(i), uri, i == 0 ? Circle.FIRST : Circle.newSlot(), code);
        a.familyReady();
        a.more.familyCreated(ids.get(0));
    }

    // ---------------------------------------------------------------- Einladung annehmen

    void invited() {
        ParentLock.guard(a, ParentLock.FAMILY, () -> {
            LinearLayout box = a.life.form();
            box.addView(Ui.text(a, T.t("1. Öffne die Datei, die für dich freigegeben wurde. In Google Drive liegt sie unter „Für mich freigegeben“.\n2. Scanne den Einladungscode vom anderen Handy oder tippe ihn ein.\n\nDeine bisherigen Einträge bleiben erhalten."), 15, Ui.DIM));
            EditText me = a.field(T.t("Dein Name, zum Beispiel Mama"), a.store.me);
            box.addView(me, Ui.full(a, 12));
            new AlertDialog.Builder(a).setTitle(T.t("Einladung annehmen")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                    .setPositiveButton(T.t("Datei öffnen"), (d, w) -> {
                        a.more.rename(me);
                        a.pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), MainActivity.OPEN_FAMILY);
                    }).show();
        });
    }

    /** Liest die Datei und fragt nur, was sich nicht von selbst ergibt. */
    void accept(android.net.Uri uri) {
        a.toast(T.t("Das gemeinsame Profil wird geladen."));
        new Thread(() -> {
            String text;
            try {
                text = Sync.read(a, uri);
            } catch (java.io.IOException | RuntimeException e) {
                text = null;
            }
            String file = text;
            a.handler.post(() -> {
                if (a.isDestroyed()) return;
                if (file == null) a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
                else VaultForm.openFamily(a, file, (plain, code) -> kids(uri, plain, code));
            });
        }).start();
    }

    private void kids(android.net.Uri uri, String plain, String code) {
        TreeMap<String, String> kids;
        try {
            kids = Circle.read(plain);
            // Prüft vorab, ob sich alles lesen lässt.
            for (String k : kids.values()) Store.checkShared(k);
        } catch (org.json.JSONException e) {
            a.toast("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.") : T.t("Die gewählte Datei ist kein gemeinsames Profil."));
            return;
        }
        if (kids.isEmpty()) {
            a.toast(T.t("Die Datei ist noch leer. Öffne die App zuerst auf dem anderen Handy und warte kurz."));
            return;
        }
        String file = uri.toString();
        kids.keySet().removeIf(slot -> Sync.taken(a, file, slot));
        if (kids.isEmpty()) {
            a.toast(T.t("Dieses gemeinsame Profil ist hier schon eingerichtet."));
            return;
        }
        next(uri, kids, code, new ArrayList<>());
    }

    /** Ein Kind nach dem anderen. */
    private void next(android.net.Uri uri, TreeMap<String, String> kids, String code, List<Integer> done) {
        if (kids.isEmpty()) {
            Sync.welcome(a, uri.toString());
            Children.select(a, done.get(0));
            a.familyReady();
            return;
        }
        String slot = kids.firstKey(), kid = kids.remove(slot);
        int same = Circle.match(a, kid);
        if (same < 0) {
            connect(uri, slot, code, blank(), kids, done);
            return;
        }
        String name = Circle.name(kid), here = Children.name(a, same);
        new AlertDialog.Builder(a).setTitle(T.t("Ist {0} dasselbe Kind?", name.isEmpty() ? T.t("Kind") : name)).setCancelable(false)
                .setMessage(T.t("Auf diesem Handy gibt es schon {0}. Bei demselben Kind werden die Einträge zusammengeführt. Das lässt sich nicht rückgängig machen.", here))
                .setNegativeButton(T.t("Nein, anderes Kind"), (d, w) -> connect(uri, slot, code, -1, kids, done))
                .setPositiveButton(T.t("Ja, zusammenführen"), (d, w) -> connect(uri, slot, code, same, kids, done)).show();
    }

    /** Ein leerer Platz, etwa auf einem neuen Handy, sonst -1. */
    private int blank() {
        for (int id : Children.ids(a)) if (!Sync.active(a, id) && !new Store(a, id).hasBirthDay) return id;
        return -1;
    }

    private void connect(android.net.Uri uri, String slot, String code, int child, TreeMap<String, String> kids, List<Integer> done) {
        int id = child < 0 ? Children.append(a) : child;
        try {
            Sync.connect(a, id, uri, slot, code);
        } catch (SecurityException e) {
            if (child < 0) Children.remove(a, id);
            a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
            return;
        }
        Sync.fresh(a, id);
        // Die Angaben zum Kind kommen aus der Datei.
        new Store(a, id).yieldProfile();
        done.add(id);
        next(uri, kids, code, done);
    }

    private void remove() {
        new AlertDialog.Builder(a).setTitle(T.t("{0} entfernen?", Children.name(a, a.store.id)))
                .setMessage(T.t("Alle Einträge zu diesem Kind werden auf diesem Handy gelöscht. Speichere vorher eine Sicherung, falls du sie noch brauchst. Auf anderen Handys und in der gemeinsamen Datei bleiben sie."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (e, w) -> {
                    int gone = a.store.id;
                    Children.remove(a, gone);
                    SleepNote.cancel(a, gone);
                    a.choose(Children.active(a));
                    ReminderReceiver.schedule(a, a.store);
                }).show();
    }
}
