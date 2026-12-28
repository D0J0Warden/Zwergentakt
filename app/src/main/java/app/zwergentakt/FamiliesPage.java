package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Alle Kinder mit ihren gemeinsamen Profilen, zum Beispiel für Patchwork-Familien. */
final class FamiliesPage {
    private final MainActivity a;

    FamiliesPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Kinder und Profile", T.t("Jedes Kind kann sein eigenes gemeinsames Profil haben, mit eigenen Personen. Wer bei einem Kind mitmacht, sieht die anderen Kinder nicht. Das hilft zum Beispiel in Patchwork-Familien."));
        for (int id : Children.ids(a)) child(page, id);
        page.addView(Ui.button(a, T.t("Weiteres Kind hinzufügen"), true, v -> a.addChild()), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Weiteres gemeinsames Profil öffnen"), false, v -> a.join()), Ui.full(a, 10));
        a.life.hint(page, T.t("Hat dir jemand ein Profil freigegeben? Öffne die Datei hier. Die App legt dafür ein neues Kind an, deine bisherigen Einträge bleiben getrennt."));
        if (Children.several(a)) {
            a.life.hint(page, T.t("Eine Sicherung enthält alle Kinder. Lege sie deshalb nicht in einen Ordner, den andere sehen."));
            if (Keys.mixed(a)) {
                a.life.hint(page, T.t("Ihr habt mehrere Einladungscodes, und jeder davon öffnet die ganze Sicherung. Mit einem Passwort kannst nur du sie öffnen."));
                page.addView(Ui.button(a, T.t("Passwort für Sicherungen"), false, v -> ParentLock.guard(a, ParentLock.DATA, () -> VaultForm.password(a))), Ui.full(a, 8));
            }
            page.addView(Ui.button(a, T.t("{0} von diesem Handy entfernen", Children.name(a, a.store.id)), false, v -> remove()), Ui.full(a, 18));
        }
    }

    private void child(LinearLayout page, int id) {
        boolean on = id == a.store.id, shared = Sync.active(a, id);
        String group = Children.group(a, id);
        LinearLayout box = Ui.column(a), buttons = Ui.row(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView name = Ui.head(a, Children.name(a, id) + (on ? T.t(" (gewählt)") : ""), 19);
        box.addView(name);
        if (!group.isEmpty()) box.addView(Ui.text(a, group, 15, Children.color(a, id)));
        box.addView(Ui.text(a, shared ? T.t("Gemeinsames Profil") + ": " + Sync.state(a, id) : T.t("Nur auf diesem Handy"), 14, Ui.DIM), Ui.full(a, 4));
        String list = shared ? Sync.list(a, id) : "";
        if (!list.isEmpty()) box.addView(Ui.text(a, list, 14, Ui.TEXT), Ui.full(a, 4));
        TextView share = Ui.button(a, T.t(shared ? "Verwalten" : "Gemeinsam nutzen"), false, v -> {
            if (!on) a.choose(id);
            a.family();
        });
        buttons.addView(share, Ui.share(a, 0));
        buttons.addView(Ui.button(a, T.t("Profilname"), false, v -> rename(id)), Ui.share(a, 8));
        box.addView(buttons, Ui.full(a, 10));
        if (!on) box.setOnClickListener(v -> a.choose(id));
        page.addView(box, Ui.full(a, 10));
    }

    private void rename(int id) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Zum Beispiel: Bei Papa"), Children.group(a, id));
        name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Children.LENGTH)});
        box.addView(name);
        for (String g : Children.groups(a)) {
            if (!g.equals(Children.group(a, id))) box.addView(Ui.button(a, g, false, v -> name.setText(g)), Ui.full(a, 8));
        }
        box.addView(Ui.text(a, T.t("Er steht nur auf diesem Handy unter dem Namen des Kindes. Kinder mit demselben Profilnamen haben dieselbe Farbe und bekommen beim Anlegen denselben Einladungscode."), 14, Ui.DIM), Ui.full(a, 10));
        a.life.show(T.t("Profilname") + ": " + Children.name(a, id), box, () -> {
            Children.group(a, id, LifePage.get(name));
            a.render();
        }, null);
    }

    private void remove() {
        new AlertDialog.Builder(a).setTitle(T.t("{0} entfernen?", Children.name(a, a.store.id)))
                .setMessage(T.t("Alle Einträge zu diesem Kind werden auf diesem Handy gelöscht. Speichere vorher eine Sicherung, falls du sie noch brauchst. Auf anderen Handys und in der gemeinsamen Datei bleiben sie."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (e, w) -> {
                    Children.remove(a, a.store.id);
                    a.choose(Children.active(a));
                    ReminderReceiver.schedule(a, a.store);
                }).show();
    }
}
