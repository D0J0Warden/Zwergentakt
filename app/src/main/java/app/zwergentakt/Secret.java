package app.zwergentakt;

import android.widget.ImageView;
import android.widget.LinearLayout;

/** Das Schloss am Termin und die Frage, wer ihn sehen darf. Was privat heißt, regelt Store.share. */
final class Secret {
    /** Beschreibt die Symbole, der Guide sucht danach. */
    static final String ON = "Privat: nur auf diesem Handy", OFF = "Für die Familie sichtbar";
    private static final String HINT = "Nur dieses Handy zeigt den Termin und erinnert daran.";

    private Secret() {}

    /** In Formularen. on[0] = nur ich. */
    static void ask(MainActivity a, LinearLayout box, boolean[] on, Runnable then) {
        box.addView(Ui.text(a, T.t("Wer darf den Termin sehen?"), 14, Ui.DIM), Ui.full(a, 12));
        android.widget.TextView hint = Ui.text(a, T.t(HINT), 13, Ui.DIM);
        hint.setVisibility(on[0] ? android.view.View.VISIBLE : android.view.View.GONE);
        box.addView(Ui.choice(a, new String[] {T.t("Die Familie"), "🔒 " + T.t("Nur ich")}, on[0] ? 1 : 0, i -> {
            on[0] = i == 1;
            hint.setVisibility(on[0] ? android.view.View.VISIBLE : android.view.View.GONE);
            if (then != null) then.run();
        }), Ui.full(a, 6));
        box.addView(hint, Ui.full(a, 6));
    }

    static ImageView icon(MainActivity a, int store, Item i) {
        ImageView v = Ui.icon(a, i.secret ? R.drawable.ic_lock : R.drawable.ic_lock_open, i.secret ? ON : OFF, () -> turn(a, store, i));
        v.setImageTintList(android.content.res.ColorStateList.valueOf(i.secret ? Ui.ACCENT : Ui.DIM));
        return v;
    }

    /** Beide Richtungen betreffen die anderen, deshalb fragt die App jedes Mal nach. */
    private static void turn(MainActivity a, int store, Item i) {
        boolean on = !i.secret;
        new Popup(a).setTitle(T.t(on ? "Termin privat machen?" : "Termin für die Familie zeigen?"))
                .setMessage(T.t(on ? "Nur dieses Handy zeigt ihn dann noch, und nur dieses erinnert daran. Haben andere ihn schon, verschwindet er dort beim nächsten Abgleich. Bis zu 30 Tage liegt er bei ihnen noch im Papierkorb." : "Titel, Zeit und Notiz sehen dann alle, die eure Termine sehen dürfen."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t(on ? "Privat machen" : "Für die Familie zeigen"), (d, w) -> {
                    Store s = store == a.store.id ? a.store : new Store(a, store);
                    // Der Abgleich kann den Eintrag inzwischen ersetzt haben.
                    for (Appointment x : s.appointments) if (x.id.equals(i.id)) x.secret = on;
                    for (Thing x : s.things) if (x.id.equals(i.id)) x.secret = on;
                    a.changed(s);
                    a.toast(T.t(on ? "Der Termin ist jetzt privat." : "Der Termin ist jetzt für die Familie sichtbar."));
                }).show();
    }
}
