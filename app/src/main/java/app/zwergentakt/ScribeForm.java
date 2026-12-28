package app.zwergentakt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;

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
        ask(a, () -> {
            Scribe.mode(a, Scribe.OFF);
            then.run();
        }, then);
    }

    /** Für eine fertige Aufnahme. then läuft nur, wenn das Mitschreiben an ist. */
    static void need(Activity a, Runnable then) {
        if (Scribe.mode(a) != Scribe.OFF) then.run();
        else ask(a, () -> {}, then);
    }

    private static void ask(Activity a, Runnable no, Runnable yes) {
        List<Integer> modes = Scribe.modes(a);
        boolean phone = modes.contains(Scribe.PHONE), net = modes.contains(Scribe.NET);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Aufnahmen mitschreiben"))
                .setMessage(T.t("Soll die App deine Aufnahmen auch als Text aufschreiben? Das kannst du jederzeit in den Einstellungen ändern.") + (phone ? "\n\n" + T.t("„Auf dem Handy“ verschickt nichts.") : "")
                        + (net ? "\n\n" + T.t("Das Umwandeln übernimmt die Spracherkennung von Handy oder Browser, meist die von Google. Sie kann deine Aufnahme dafür über das Internet an ihren Anbieter senden. Nimm andere nur auf, wenn alle zugestimmt haben.") : ""))
                .setCancelable(false).setNegativeButton(T.t("Nein"), (d, w) -> no.run());
        if (phone) b.setPositiveButton(T.t("Auf dem Handy"), (d, w) -> set(a, Scribe.PHONE, yes));
        if (net && phone) b.setNeutralButton(T.t("Auch über das Internet"), (d, w) -> set(a, Scribe.NET, yes));
        else if (net) b.setPositiveButton(T.t("Einverstanden"), (d, w) -> set(a, Scribe.NET, yes));
        b.show();
    }

    private static void set(Activity a, int mode, Runnable then) {
        Scribe.mode(a, mode);
        then.run();
    }
}
