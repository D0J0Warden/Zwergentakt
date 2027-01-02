package app.zwergentakt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** Fragt, ob Aufnahmen zu Text werden sollen: einmal vor der ersten Aufnahme und wenn jemand den Text einer fertigen möchte. */
final class ScribeForm {
    private ScribeForm() {}

    /** Vor einer Aufnahme. then läuft immer, auch bei Nein. */
    static void first(Activity a, Runnable then) {
        SharedPreferences p = a.getSharedPreferences("speech", Context.MODE_PRIVATE);
        if (p.contains("scribe") || Scribe.modes(a).isEmpty()) {
            then.run();
            return;
        }
        ask(a, true, then);
    }

    /** Für eine fertige Aufnahme. then läuft nur, wenn das Mitschreiben an ist. */
    static void need(Activity a, Runnable then) {
        if (Scribe.mode(a) != Scribe.OFF) then.run();
        else ask(a, false, then);
    }

    /**
     * Abbrechen führt zurück, und beim nächsten Mal wird wieder gefragt. Gemerkt wird nur eine Wahl.
     * @param plain ob sich auch ohne Text aufnehmen lässt
     */
    private static void ask(Activity a, boolean plain, Runnable then) {
        List<Integer> modes = Scribe.modes(a);
        boolean phone = modes.contains(Scribe.PHONE), net = modes.contains(Scribe.NET);
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(Ui.text(a, T.t("Soll die App deine Aufnahmen auch als Text aufschreiben? Das kannst du jederzeit in den Einstellungen ändern.") + (phone ? "\n\n" + T.t("„Auf dem Handy“ verschickt nichts.") : "")
                        + (net ? "\n\n" + T.t("Das Umwandeln übernimmt die Spracherkennung von Handy oder Browser, meist die von Google. Sie kann deine Aufnahme dafür über das Internet an ihren Anbieter senden. Nimm andere nur auf, wenn alle zugestimmt haben.") : ""), 15, Ui.TEXT));
        AlertDialog[] d = {null};
        if (phone) choice(a, box, d, "Auf dem Handy", Scribe.PHONE, then);
        if (net) choice(a, box, d, phone ? "Auch über das Internet" : "Einverstanden", Scribe.NET, then);
        if (plain) choice(a, box, d, "Nur aufnehmen, ohne Text", Scribe.OFF, then);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(T.t("Aufnahmen mitschreiben")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static void choice(Activity a, LinearLayout box, AlertDialog[] d, String name, int mode, Runnable then) {
        box.addView(Ui.button(a, T.t(name), false, v -> {
            d[0].dismiss();
            Scribe.mode(a, mode);
            then.run();
        }), Ui.full(a, box.getChildCount() == 1 ? 16 : 8));
    }
}
