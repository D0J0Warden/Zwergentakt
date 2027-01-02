package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/** Auswahl beim Speichern und Einlesen von Sicherungen. Mit nur einem Kind bleibt es bei einem Tipp. */
final class BackupForm {
    private BackupForm() {}

    /** Ganze Familien sichern nur Eltern. Alle anderen sehen, warum es hier nicht weitergeht. */
    static void admins(MainActivity a, Runnable then) {
        if (Children.saves(a)) ParentLock.guard(a, ParentLock.DATA, then);
        else new Popup(a).setTitle(T.t("Nur für Familienadmins")).setMessage(T.t(WHO)).setPositiveButton(T.t("Gut"), null).show();
    }

    static final String WHO = "Alle Einträge einer Familie sichern nur Familienadmins, also alle mit der Rolle „Eltern“. Nur sie lesen eine solche Sicherung wieder ein und speichern die lesbare Kopie. Alle anderen sichern ihre eigenen Dinge: private Termine, die Einstellungen ihres Handys und im Album Fotos und Aufnahmen zu eigenen Einträgen. Ein neues Handy ohne Familie kann jede Sicherung einlesen.";

    static void save(MainActivity a) {
        if (!Children.saves(a)) {
            new Popup(a).setTitle(T.t("Eigene Sicherung")).setMessage(T.t("Darin stehen deine privaten Termine und die Einstellungen dieses Handys. Die gemeinsamen Einträge liegen in der Familien-Datei, sichern können sie die Eltern."))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> a.saveBackup(-1)).show();
            return;
        }
        if (!Children.several(a)) {
            a.saveBackup(-1);
            return;
        }
        LinearLayout box = a.life.form();
        AlertDialog[] shown = new AlertDialog[1];
        box.addView(Ui.button(a, T.t("Alle Kinder und Einstellungen"), true, v -> {
            shown[0].dismiss();
            a.saveBackup(-1);
        }));
        box.addView(Ui.text(a, T.t("Diese Sicherung ist nur für dich. Lege sie nicht in einen Ordner, den andere sehen.") + (Keys.mixed(a) ? " " + T.t("Ohne eigenes Passwort öffnet sie jeder eurer Einladungscodes.") : ""), 14, Ui.DIM), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Oder nur ein Kind, zum Beispiel zum Weitergeben:"), 15, Ui.TEXT), Ui.full(a, 18));
        for (int id : Children.saved(a)) {
            if (new Store(a, id).hasBirthDay) box.addView(Ui.button(a, T.t("Nur {0}", Children.name(a, id)), false, v -> {
                shown[0].dismiss();
                a.saveBackup(id);
            }), Ui.full(a, 8));
        }
        shown[0] = show(a, T.t("Was möchtest du sichern?"), box).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static AlertDialog.Builder show(MainActivity a, String title, LinearLayout box) {
        ScrollView s = new ScrollView(a);
        s.addView(box);
        return new Popup(a).setTitle(title).setView(s);
    }

    /** Zeigt, was die Sicherung enthält. Kinder, die nicht darin stehen, bleiben unberührt. */
    static void open(MainActivity a, String text) {
        List<Children.Saved> kids;
        try {
            if (Own.is(text)) {
                Own.open(a, text);
                return;
            }
            if (!Children.saves(a)) {
                admins(a, () -> {});
                return;
            }
            kids = Children.read(a, text);
        } catch (org.json.JSONException e) {
            bad(a);
            return;
        }
        LinearLayout box = a.life.form();
        List<CheckBox> checks = new ArrayList<>();
        boolean shared = false;
        for (Children.Saved k : kids) {
            boolean replaces = k.id >= 0 && new Store(a, k.id).hasBirthDay;
            shared |= replaces && Sync.active(a, k.id);
            String name = k.name.isEmpty() ? T.t("Kind") : k.name;
            if (kids.size() == 1) {
                box.addView(Ui.text(a, replaces ? T.t("Die Einträge von {0} auf diesem Handy werden durch die Sicherung ersetzt.", name) : T.t("{0} kommt auf dieses Handy.", name), 16, Ui.TEXT));
                continue;
            }
            CheckBox c = new CheckBox(a);
            c.setText(name + ": " + (replaces ? T.t("wird ersetzt") : T.t("kommt dazu")));
            c.setTextColor(Ui.TEXT);
            c.setTextSize(16);
            c.setMinHeight(Ui.dp(a, 48));
            c.setChecked(true);
            checks.add(c);
            box.addView(c);
        }
        if (Children.several(a) || kids.size() > 1) box.addView(Ui.text(a, T.t("Alle anderen Kinder auf diesem Handy bleiben, wie sie sind."), 14, Ui.DIM), Ui.full(a, 10));
        if (shared) box.addView(Ui.text(a, T.t("Bei geteilten Kindern gleichen sich die Einträge danach mit den anderen Handys ab."), 14, Ui.DIM), Ui.full(a, 8));
        show(a, T.t("Sicherung einlesen?"), box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einlesen"), (d, w) -> {
            List<Children.Saved> chosen = new ArrayList<>();
            for (int i = 0; i < kids.size(); i++) if (checks.isEmpty() || checks.get(i).isChecked()) chosen.add(kids.get(i));
            if (!chosen.isEmpty()) restore(a, text, chosen, chosen.size() == kids.size());
        }).show();
    }

    private static void restore(MainActivity a, String text, List<Children.Saved> kids, boolean all) {
        try {
            Children.restore(a, text, kids, all);
        } catch (org.json.JSONException e) {
            bad(a);
            return;
        }
        a.store = new Store(a);
        a.changed();
        for (int id : Children.ids(a)) if (id != a.store.id) ReminderReceiver.schedule(a, new Store(a, id));
        if (a.tab == MainActivity.START) a.start.loaded();
        a.toast(T.t("{0} Schlafzeiten und {1} Einträge eingelesen", a.store.sleeps.size(), a.store.events.size()));
        VaultForm.restored();
        App.refresh(a);
    }

    private static void bad(MainActivity a) {
        a.toast(T.t("Das ist keine gültige Sicherung. Es wurde nichts geändert."));
    }
}
