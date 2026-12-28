package app.zwergentakt;

import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Kacheln direkt auf der Seite hinzufügen und entfernen, auf Heute und im Tagebuch. Im Reiter Orga lassen sich Punkte ein- und ausblenden. */
final class TileEdit {
    private final MainActivity a;
    /** Auf der gezeigten Seite entfernt ein Tipp gerade die Kachel. */
    private boolean on;

    TileEdit(MainActivity a) {
        this.a = a;
    }

    boolean on() {
        return on;
    }

    void stop() {
        on = false;
    }

    private void set(boolean to) {
        if (to) ParentLock.guard(a, ParentLock.SETTINGS, () -> {
            on = true;
            a.render();
        });
        else {
            on = false;
            a.render();
        }
    }

    /** Die Knöpfe unter den Kacheln. part wie in MenuPage. */
    void bar(LinearLayout page, int part) {
        if (on) hint(page, T.t("Tippe an, was weg soll. Einträge bleiben erhalten."));
        LinearLayout row = Ui.row(a);
        TextView add = Ui.button(a, "＋  " + T.t("Hinzufügen"), false, v -> ParentLock.guard(a, ParentLock.SETTINGS, () -> a.menus.add(part)));
        TextView edit = Ui.button(a, on ? "✓  " + T.t("Fertig") : "✕  " + T.t("Entfernen"), false, v -> set(!on));
        for (TextView b : new TextView[] {add, edit}) {
            // Nur ein Rand, damit die Knöpfe nicht wie Kacheln zum Eintragen aussehen.
            b.setBackground(outline(Ui.BG, on && b == edit ? Ui.ACCENT : Ui.RAISED));
            b.setTextColor(on && b == edit ? Ui.ACCENT : Ui.DIM);
        }
        add.setContentDescription(T.t("Hinzufügen"));
        edit.setContentDescription(T.t(on ? "Fertig" : "Entfernen"));
        row.addView(add, Ui.share(a, 0));
        row.addView(edit, Ui.share(a, 8));
        page.addView(row, Ui.full(a, 8));
        if (on && Sync.any(a)) page.addView(Ui.button(a, T.t("Von jemand anderem übernehmen"), false, v -> a.menus.adopt()), Ui.full(a, 8));
    }

    /** Für den Reiter Orga: ein Knopf, der die Liste zum Ein- und Ausblenden zeigt und wieder schließt. */
    void toggle(LinearLayout page) {
        TextView b = Ui.button(a, on ? "✓  " + T.t("Fertig") : "✎  " + T.t("Hinzufügen und entfernen"), false, v -> set(!on));
        b.setBackground(outline(Ui.BG, on ? Ui.ACCENT : Ui.RAISED));
        b.setTextColor(on ? Ui.ACCENT : Ui.DIM);
        page.addView(b, Ui.full(a, 12));
    }

    private void hint(LinearLayout page, String text) {
        Store s = a.store;
        page.addView(Ui.text(a, text + (s.autoMenu && s.hasBirthDay ? " " + T.t("Danach gilt deine Auswahl und nicht mehr die Empfehlung zum Alter.") : ""), 14, Ui.DIM), Ui.full(a, 8));
    }

    private android.graphics.drawable.Drawable outline(int fill, int line) {
        android.graphics.drawable.RippleDrawable box = Ui.box(a, fill, Ui.ROUND);
        ((GradientDrawable) box.getDrawable(0)).setStroke(Ui.dp(a, 1.5f), line);
        return box;
    }

    /** Eine Kachel, die ein Tipp von der Seite nimmt. */
    TextView remove(String name, String words, boolean today) {
        TextView b = tile("✕  " + words, () -> {
            Store s = a.store;
            s.ownMenu();
            (today ? s.home : s.diary).remove(name);
            s.save();
            a.render();
        });
        b.setContentDescription(T.t("{0} entfernen", words));
        return b;
    }

    /** Eigene Kacheln gehören der ganzen Familie, deshalb öffnet ein Tipp erst das Fenster zum Ändern. */
    TextView own(Thing t) {
        TextView b = tile("✎  " + t.title, () -> a.tiles.form(t));
        b.setContentDescription(T.t("{0} ändern", t.title));
        return b;
    }

    private TextView tile(String text, Runnable action) {
        TextView b = Ui.button(a, text, false, v -> action.run());
        b.setBackground(outline(Ui.SURFACE, Ui.ACCENT));
        b.setMinHeight(Ui.dp(a, 56));
        b.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
        return b;
    }
}
