package app.lichtblick.schlummerzeit;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Krankheit in einem kurzen Formular: Tage, Symptome, höchste Temperatur und Maßnahmen. */
final class SickForm {
    private static final DateTimeFormatter DAY = T.date("d.M."), LONG = T.date("EEEE, d. MMMM");

    private SickForm() {}

    /** Zum Beispiel „seit 24.12.“ oder „22.12. bis 24.12., 3 Tage“. */
    static String span(Event e, ZoneId z) {
        LocalDate first = Event.day(e.at, z);
        if (e.end == 0) return T.t("seit {0}", first.format(DAY));
        int n = e.days(e.end, z);
        return n == 1 ? T.t("am {0}", first.format(DAY)) : T.t("{0} bis {1}, {2} Tage", first.format(DAY), first.plusDays(n - 1).format(DAY), n);
    }

    /** Antippen wählt an und ab. Was nicht unter den Vorschlägen steht, landet im Textfeld. */
    static final class Chips {
        final Set<String> on = new LinkedHashSet<>();
        final String[] names;
        final EditText other;

        Chips(MainActivity a, LinearLayout box, String title, String[] names, String saved, String hint) {
            this.names = names;
            List<String> known = Arrays.asList(names), rest = new ArrayList<>();
            for (String s : saved.split(", ")) {
                if (known.contains(s)) on.add(s);
                else if (!s.isEmpty()) rest.add(s);
            }
            box.addView(Ui.text(a, title, 16, Ui.TEXT), Ui.full(a, 18));
            for (int i = 0; i < names.length; i += 3) {
                LinearLayout row = Ui.row(a);
                for (int j = i; j < i + 3; j++) {
                    String n = names[j];
                    TextView b = Ui.button(a, n, false, null);
                    b.setTextSize(14);
                    b.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
                    Ui.select(b, on.contains(n));
                    b.setOnClickListener(v -> {
                        if (!on.remove(n)) on.add(n);
                        Ui.select(b, on.contains(n));
                    });
                    row.addView(b, Ui.share(a, j == i ? 0 : 6));
                }
                box.addView(row, Ui.full(a, 6));
            }
            other = new EditText(a);
            other.setHint(T.t(hint));
            other.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            other.setText(String.join(", ", rest));
            box.addView(other, Ui.full(a, 4));
        }

        String text() {
            List<String> l = new ArrayList<>();
            for (String n : names) if (on.contains(n)) l.add(n);
            String s = other.getText().toString().trim();
            if (!s.isEmpty()) l.add(s);
            return String.join(", ", l);
        }
    }

    /** old == null legt einen neuen Eintrag an. */
    static void show(MainActivity a, Event old) {
        ZoneId z = a.zone;
        long now = System.currentTimeMillis();
        LocalDate today = LocalDate.now(z);
        LocalDate[] first = {old == null ? today : Event.day(old.at, z)};
        // 0 = dauert an, sonst Anzahl der Tage.
        int[] days = {old == null || old.end == 0 ? 0 : old.days(now, z)};
        int before = days[0];
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView from = Ui.button(a, "", false, null), over = Ui.button(a, "", false, null), count = Ui.text(a, "", 16, Ui.TEXT);
        count.setGravity(android.view.Gravity.CENTER);
        TextView less = Ui.button(a, "−", false, null), more = Ui.button(a, "+", false, null);
        less.setContentDescription(T.t("Ein Tag weniger"));
        more.setContentDescription(T.t("Ein Tag mehr"));
        LinearLayout stepper = Ui.row(a);
        stepper.addView(less, new LinearLayout.LayoutParams(Ui.dp(a, 64), LinearLayout.LayoutParams.WRAP_CONTENT));
        stepper.addView(count, Ui.share(a, 0));
        stepper.addView(more, new LinearLayout.LayoutParams(Ui.dp(a, 64), LinearLayout.LayoutParams.WRAP_CONTENT));
        Runnable show = () -> {
            int most = (int) (today.toEpochDay() - first[0].toEpochDay()) + 1;
            days[0] = Math.min(days[0], most);
            from.setText(T.t("Erster Tag: {0}", most == 1 ? T.t("heute") : most == 2 ? T.t("gestern") : first[0].format(LONG)));
            over.setText(days[0] == 0 ? T.t("Wieder gesund") : T.t("Doch noch krank"));
            int n = days[0] == 0 ? most : days[0];
            count.setText(days[0] == 0 ? T.t("{0}. Tag, dauert an", n) : n == 1 ? T.t("1 Tag krank") : T.t("{0} Tage krank", n));
        };
        // Solange es dauert, verschieben die Tasten den Beginn, danach das Ende.
        less.setOnClickListener(v -> {
            if (days[0] > 1) days[0]--;
            else if (days[0] == 0 && first[0].isBefore(today)) first[0] = first[0].plusDays(1);
            show.run();
        });
        more.setOnClickListener(v -> {
            if (days[0] > 0) days[0]++;
            else first[0] = first[0].minusDays(1);
            show.run();
        });
        over.setOnClickListener(v -> {
            days[0] = days[0] == 0 ? Integer.MAX_VALUE : 0;
            show.run();
        });
        from.setOnClickListener(v -> a.pickDay(first[0].toEpochDay(), now, d -> {
            first[0] = LocalDate.ofEpochDay(d);
            show.run();
        }, null));
        show.run();
        box.addView(stepper);
        box.addView(from, Ui.full(a, 8));
        box.addView(over, Ui.full(a, 8));

        Chips symptoms = new Chips(a, box, T.t("Symptome"), Event.SYMPTOMS, old == null ? "" : old.text, T.t("Anderes Symptom (optional)"));
        box.addView(Ui.text(a, T.t("Höchste Temperatur"), 16, Ui.TEXT), Ui.full(a, 18));
        EditText hot = new EditText(a);
        hot.setHint(T.t("in °C (optional)"));
        hot.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        hot.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789,."));
        if (old != null && old.value > 0) hot.setText(Event.number(old.value));
        box.addView(hot);
        Chips measures = new Chips(a, box, T.t("Maßnahmen"), Event.MEASURES, old == null ? "" : old.note, T.t("Andere Maßnahme (optional)"));
        PhotoField photo = new PhotoField(a, old);
        box.addView(photo.view, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Solange dein Kind krank ist, rechnet die App mit etwas kürzeren Wachzeiten."), 14, Ui.DIM), Ui.full(a, 10));

        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Krankheit")).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            a.store.events.remove(old);
            a.changed();
        });
        AlertDialog dialog = b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Event e = new Event();
            e.type = Event.SICK;
            e.text = symptoms.text();
            e.note = measures.text();
            String t = hot.getText().toString().trim().replace(',', '.');
            double[] limit = Event.LIMITS[Event.TEMPERATURE];
            try {
                e.value = t.isEmpty() ? 0 : Double.parseDouble(t);
            } catch (NumberFormatException x) {
                e.value = -1;
            }
            if (e.value != 0 && (e.value < limit[0] || e.value > limit[1])) {
                a.toast(T.t("Bitte prüfe die Temperatur, erwartet sind 34 bis 43 Grad."));
                return;
            }
            if (e.text.isEmpty() && e.value == 0) {
                a.toast(T.t("Bitte wähle ein Symptom oder trage die Temperatur ein."));
                return;
            }
            // Unveränderte Tage behalten ihre genaue Zeit aus älteren Versionen.
            boolean same = old != null && Event.day(old.at, z).equals(first[0]);
            e.at = same ? old.at : first[0].atStartOfDay(z).toInstant().toEpochMilli();
            if (days[0] > 0) {
                e.end = same && days[0] == before ? old.end
                        : Math.max(e.at + SleepMath.MIN, Math.min(now, first[0].plusDays(days[0]).atStartOfDay(z).toInstant().toEpochMilli()));
            }
            if (old != null) {
                e.id = old.id;
                e.mod = old.mod;
                e.by = old.by;
            }
            // Beim neuen Eintrag zählt eine schon gemessene höhere Temperatur mit.
            if (old == null) for (Event m : a.store.events) {
                if (m.type == Event.TEMPERATURE && m.at >= e.at && (e.end == 0 || m.at < e.end)) e.value = Math.max(e.value, m.value);
            }
            a.store.events.remove(old);
            a.store.events.add(e);
            dialog.dismiss();
            a.changed();
            photo.save(e);
            a.render();
            if (e.end == 0 && e.value > (old == null ? 0 : old.value)) a.diary.fever(e.value);
        });
    }
}
