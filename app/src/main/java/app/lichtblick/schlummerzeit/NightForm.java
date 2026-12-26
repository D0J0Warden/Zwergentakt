package app.lichtblick.schlummerzeit;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Auswahl und Reihenfolge der großen Felder im Nachtmodus. */
final class NightForm {
    static final int MOST = 5;
    /** Die Schlüssel stehen in gespeicherten Daten und bleiben fest. */
    static final String SLEEP = "sleep", MILK = "milk", BOTTLE = "bottle", NURSING = "nursing", FOOD = "food", WET = "wet", FULL = "full",
            DIAPER = "diaper", VOICE = "voice", MUSIC = "music", LIGHT = "light";
    private static final String[] KEYS = {SLEEP, MILK, BOTTLE, NURSING, FOOD, WET, FULL, DIAPER, VOICE, MUSIC, LIGHT},
            NAMES = {"Eingeschlafen, Aufgewacht", "Stillen oder Flasche, wie zuletzt", "Flasche", "Stillen", "Essen", "Windel nass", "Windel voll",
                    "Windel ohne Angabe", "Sprachnotiz", "Musik an und aus", "Nachtlicht"};

    private NightForm() {}

    static void show(Context c, Runnable done) {
        List<String> fields = new ArrayList<>(new Store(c).night);
        fields.retainAll(Arrays.asList(KEYS));
        LinearLayout box = Ui.column(c);
        int pad = Ui.dp(c, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(box);
        draw(c, box, fields);
        new AlertDialog.Builder(c).setTitle(T.t("Felder im Nachtmodus")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    // Frisch laden: Inzwischen kann der Abgleich etwas geändert haben.
                    Store s = new Store(c);
                    s.night.clear();
                    s.night.addAll(fields);
                    s.save();
                    done.run();
                }).show();
    }

    private static void draw(Context c, LinearLayout box, List<String> fields) {
        box.removeAllViews();
        box.addView(Ui.text(c, T.t("Bis zu {0} Felder. Mit den Pfeilen änderst du die Reihenfolge.", MOST), 14, Ui.DIM));
        OrderForm.rows(c, box, fields, k -> NAMES[Arrays.asList(KEYS).indexOf(k)], 1, () -> draw(c, box, fields));
        if (fields.size() >= MOST) return;
        box.addView(Ui.button(c, T.t("Feld hinzufügen"), false, v -> {
            List<String> keys = new ArrayList<>(), names = new ArrayList<>();
            for (int i = 0; i < KEYS.length; i++) {
                if (fields.contains(KEYS[i])) continue;
                keys.add(KEYS[i]);
                names.add(NAMES[i]);
            }
            new AlertDialog.Builder(c).setTitle(T.t("Feld hinzufügen")).setItems(T.all(names.toArray(new String[0])), (d, i) -> {
                fields.add(keys.get(i));
                draw(c, box, fields);
            }).show();
        }), Ui.full(c, 12));
    }
}
