package app.zwergentakt;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;
import java.util.List;

/** Auswahl, was festgehalten wird. In den Einstellungen und im Guide dieselbe Liste. */
final class TrackPage {
    private final MainActivity a;

    TrackPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Was möchtet ihr festhalten?", hint());
        rows(page);
    }

    static String hint() {
        return T.t("Tippe an, was ihr eintragen möchtet. Alles andere verschwindet aus Heute, Tagebuch, Orga und Statistik. Das gilt nur auf diesem Handy, Einträge gehen nie verloren.");
    }

    /** Die gewählten Bereiche in einem Satz. */
    static String state(Store s) {
        List<String> on = Track.chosen(s.track, s.months());
        return on.isEmpty() ? T.t("Ohne Auswahl ist alles dabei.") : T.t("Festgehalten wird: {0}", String.join(", ", T.all(Track.names(on).toArray(new String[0]))));
    }

    void rows(LinearLayout page) {
        Store s = a.store;
        List<String> on = Track.chosen(s.track, s.months());
        page.addView(Ui.text(a, state(s), 15, Ui.ACCENT), Ui.full(a, 14));
        for (String key : Track.areas(s.months())) {
            int i = Arrays.asList(Track.KEYS).indexOf(key);
            boolean set = on.contains(key);
            row(a, page, Track.EMOJI[i], Track.NAMES[i], Track.TEXTS[i], set, () -> toggle(key));
        }
        if (Track.on(Track.SLEEP, s.track, s.months())) sleep(a, page);
        if (!on.isEmpty()) page.addView(Ui.button(a, T.t("Alles festhalten"), false, v -> {
            a.store.track.clear();
            a.changed();
        }), Ui.full(a, 14));
    }

    /** Eine Zeile zum An- und Abwählen. */
    static void row(MainActivity a, LinearLayout page, String emoji, String name, String about, boolean set, Runnable action) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        row.setBackground(Ui.box(a, set ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
        row.addView(Ui.text(a, emoji, 26, Ui.TEXT), new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
        text.addView(Ui.text(a, T.t(name), 17, Ui.TEXT));
        text.addView(Ui.text(a, T.t(about), 14, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        TextView mark = Ui.text(a, set ? "✓" : "○", 22, set ? Ui.ACCENT : Ui.DIM);
        mark.setPaddingRelative(Ui.dp(a, 10), 0, 0, 0);
        row.addView(mark);
        row.setContentDescription(T.t(name) + ", " + (set ? T.t("An") : T.t("Aus")));
        row.setOnClickListener(v -> action.run());
        page.addView(row, Ui.full(a, 8));
    }

    /** Schlaf nur bei diesem Kind, zum Beispiel aus beim Schulkind und an beim Baby. */
    static void sleep(MainActivity a, LinearLayout page) {
        page.addView(Look.heading(a, "💤", T.t("Schlaf bei {0} festhalten", a.babyName())), Ui.full(a, 18));
        page.addView(Ui.choice(a, new String[] {T.t("Nach Alter"), T.t("An"), T.t("Aus")}, a.store.sleepMode, i -> sleep(a, i)), Ui.full(a, 6));
        page.addView(Ui.text(a, T.t("Nach Alter: Ab 6 Jahren fehlt der Schlaf, wenn zwei Wochen lang keiner eingetragen wurde. Gilt nur für dieses Kind und nur auf diesem Handy, Einträge bleiben erhalten."), 14, Ui.DIM), Ui.full(a, 6));
    }

    static void sleep(MainActivity a, int mode) {
        a.store.sleepMode = mode;
        if (!a.store.tracks(Track.SLEEP) && a.store.asleep()) a.toast(T.t("Der laufende Schlaf läuft weiter. Beenden kannst du ihn im Tagebuch."));
        a.changed();
    }

    /** Auf „Heute“ bei größeren Kindern: ein Tipp blendet Bogen und Schlafknöpfe aus oder wieder ein. */
    static void offer(MainActivity a, LinearLayout page) {
        Store s = a.store;
        if (s.months() < Track.OFFER || s.asleep() || !Track.on(Track.SLEEP, s.track, s.months())) return;
        boolean on = s.tracks(Track.SLEEP);
        page.addView(Ui.button(a, on ? T.t("Schlaf bei {0} ausblenden", a.babyName()) : T.t("Schlaf bei {0} einblenden", a.babyName()), false, v -> {
            sleep(a, on ? Track.SLEEP_OFF : Track.SLEEP_ON);
            if (on) a.toast(T.t("Ausgeblendet. Zurück geht es hier oder in den Einstellungen."));
        }), Ui.full(a, 8));
    }

    private void toggle(String key) {
        Store s = a.store;
        boolean sleep = s.tracks(Track.SLEEP);
        if (!s.track.remove(key)) s.track.add(key);
        // Wer die Kita schon vor dem üblichen Alter wählt, soll sie auch sehen.
        if (key.equals(Track.KITA) && s.track.contains(key)) {
            s.hidden.removeAll(Arrays.asList("Kita", "Speiseplan"));
            if (!Menus.fits("Kita", s.months(), s.shown)) s.shown.add("Kita");
        }
        s.fill();
        if (sleep && !s.tracks(Track.SLEEP) && s.asleep()) a.toast(T.t("Der laufende Schlaf läuft weiter. Beenden kannst du ihn im Tagebuch."));
        a.changed();
    }
}
