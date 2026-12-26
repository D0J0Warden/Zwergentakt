package app.lichtblick.schlummerzeit;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Plan, wer nachts aufsteht. Steht im gemeinsamen Profil auf allen Handys. */
final class DutyPage {
    private static final DateTimeFormatter DAY = T.date("EE d.M.");
    private static final String[] WEEK = {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
    private final MainActivity a;

    DutyPage(MainActivity a) {
        this.a = a;
    }

    /** Eine Zeile für „Heute“ und den Nachtmodus, leer ohne Plan. */
    static String tonight(Store s, java.time.ZoneId z) {
        return s.duty.on() ? T.t("{0} ist heute Nacht dran", s.duty.who(Duty.night(System.currentTimeMillis(), z))) : "";
    }

    void draw(LinearLayout page) {
        Duty d = a.store.duty;
        long today = Duty.night(System.currentTimeMillis(), a.zone);
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Nachtdienst"), 26), Ui.full(a, 16));
        if (!d.on()) {
            page.addView(Ui.text(a, T.t("Teilt die Nächte auf, damit alle einmal durchschlafen. Der Plan erscheint auf „Heute“, im Nachtmodus und über das gemeinsame Profil auch auf den anderen Handys."), 15, Ui.DIM), Ui.full(a, 4));
            page.addView(Ui.button(a, T.t("Namen eintragen"), true, v -> names()), Ui.full(a, 16));
            return;
        }
        page.addView(Ui.text(a, T.t("Tippe auf eine Nacht, um nur diese zu tauschen."), 14, Ui.DIM), Ui.full(a, 4));
        for (long n = today; n < today + 7; n++) {
            long day = n;
            line(page, n == today ? T.t("Heute Nacht") : n == today + 1 ? T.t("Morgen") : LocalDate.ofEpochDay(n).format(DAY), d.who(n) + (d.swapped(n) ? T.t(" (getauscht)") : ""), () -> {
                a.store.duty.swap(day, today);
                a.changed();
            });
        }
        page.addView(Ui.title(a, T.t("Aufteilung")));
        page.addView(Ui.choice(a, new String[] {T.t("Abwechselnd"), T.t("Nach Wochentag")}, d.weekly ? 1 : 0, i -> {
            a.store.duty.weekly = i == 1;
            a.changed();
        }));
        if (d.weekly) {
            for (int i = 0; i < WEEK.length; i++) {
                int k = i;
                line(page, WEEK[i], d.names.get(d.week[i] < d.names.size() ? d.week[i] : 0), () -> {
                    int[] w = a.store.duty.week;
                    w[k] = (w[k] + 1) % a.store.duty.names.size();
                    a.changed();
                });
            }
        }
        page.addView(Ui.button(a, T.t("Namen ändern"), false, v -> names()), Ui.full(a, 16));
    }

    private void line(LinearLayout page, String name, String value, Runnable action) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 15), Ui.dp(a, 16), Ui.dp(a, 15));
        row.addView(Ui.text(a, name, 16, Ui.TEXT), Ui.share(a, 0));
        row.addView(Ui.text(a, value, 16, Ui.ACCENT));
        row.setOnClickListener(v -> action.run());
        page.addView(row, Ui.full(a, 6));
    }

    private void names() {
        List<String> old = a.store.duty.names;
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        List<EditText> fields = new ArrayList<>();
        for (int i = 0; i < Duty.MOST; i++) {
            EditText f = new EditText(a);
            f.setHint(i < 2 ? T.t("Name {0}", i + 1) : T.t("Name {0} (optional)", i + 1));
            f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            f.setSingleLine();
            if (i < old.size()) f.setText(old.get(i));
            fields.add(f);
            box.addView(f);
        }
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Wer teilt sich die Nächte?")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (a.store.duty.on()) b.setNeutralButton(T.t("Plan löschen"), (d, w) -> save(new ArrayList<>()));
        AlertDialog dialog = b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> list = new ArrayList<>();
            for (EditText f : fields) {
                String s = f.getText().toString().trim();
                if (!s.isEmpty()) list.add(s);
            }
            if (list.size() < 2) {
                a.toast(T.t("Bitte trage mindestens zwei Namen ein."));
                return;
            }
            dialog.dismiss();
            save(list);
        });
    }

    private void save(List<String> names) {
        boolean fresh = !a.store.duty.on() && names.size() > 1;
        a.store.duty.set(names, Duty.night(System.currentTimeMillis(), a.zone));
        // Der erste Plan soll ohne weiteren Schritt auf „Heute“ stehen.
        if (fresh && !a.store.home.contains("Nachtdienst")) a.store.home.add(T.t("Nachtdienst"));
        a.changed();
    }
}
