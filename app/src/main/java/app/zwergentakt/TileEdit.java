package app.zwergentakt;

import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Kacheln direkt auf der Seite hinzufügen und entfernen, auf Heute und im Tagebuch. Im Reiter Orga lassen sich Punkte ein- und ausblenden. Die Knöpfe dazu sind nur Symbole, der Guide erklärt sie. */
final class TileEdit {
    /** Kennzeichen, damit der Guide diese Symbole nicht mit den Sternen verwechselt. */
    static final Object SYMBOL = "symbol";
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
        if (on) hint(page, T.t("Tippe an, was weg soll. Einträge bleiben erhalten. Mit dem Häkchen bist du fertig."));
        LinearLayout row = Ui.row(a);
        row.setGravity(android.view.Gravity.END);
        row.addView(symbol(R.drawable.ic_add, "Hinzufügen", false, () -> ParentLock.guard(a, ParentLock.SETTINGS, () -> a.menus.add(part))), size(0));
        row.addView(symbol(on ? R.drawable.ic_check : R.drawable.ic_remove, on ? "Fertig" : "Entfernen", on, () -> set(!on)), size(8));
        page.addView(row, Ui.full(a, 8));
        if (on && Sync.any(a)) page.addView(Ui.button(a, T.t("Von jemand anderem übernehmen"), false, v -> a.menus.adopt()), Ui.full(a, 8));
    }

    /** Für den Reiter Orga: neben der Überschrift ein Knopf, der die Liste zum Ein- und Ausblenden zeigt und wieder schließt. */
    void toggle(LinearLayout page, TextView head) {
        LinearLayout row = Ui.row(a);
        row.addView(head, Ui.share(a, 0));
        row.addView(symbol(on ? R.drawable.ic_check : R.drawable.ic_edit, on ? "Fertig" : "Hinzufügen und entfernen", on, () -> set(!on)), size(8));
        page.addView(row);
    }

    /** Nur ein Zeichen mit Rand, damit es nicht wie eine Kachel zum Eintragen aussieht. Vorlesehilfen und langes Drücken nennen den Namen. */
    ImageView symbol(int image, String name, boolean lit, Runnable action) {
        ImageView i = Ui.icon(a, image, name, action);
        i.setImageTintList(android.content.res.ColorStateList.valueOf(lit ? Ui.ACCENT : Ui.TEXT));
        i.setBackground(outline(Ui.BG, lit ? Ui.ACCENT : Ui.RAISED));
        i.setTooltipText(T.t(name));
        i.setTag(SYMBOL);
        return i;
    }

    LinearLayout.LayoutParams size(int start) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 64), Ui.dp(a, 48));
        p.setMarginStart(Ui.dp(a, start));
        return p;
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
