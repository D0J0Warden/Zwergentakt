package app.zwergentakt;

import android.widget.EditText;
import android.widget.LinearLayout;

import java.io.File;
import java.io.IOException;

/** Foto und Aufnahme zu einem Eintrag, in Formularen und auf den Seiten. Beides bleibt auf diesem Handy. */
final class Attach {
    final LinearLayout view;
    private final MainActivity a;
    /** Bekommt den Text der Aufnahme, null = nur die Aufnahme. */
    private final EditText note;
    private final int store;
    private final File[] shown = new File[2], fresh = new File[2];
    private final boolean[] changed = new boolean[2];

    Attach(MainActivity a, Item old, EditText note) {
        this(a, a.store.id, old, note);
    }

    /** store = Kind oder Familie, zu der der bisherige Eintrag gehört. */
    Attach(MainActivity a, int store, Item old, EditText note) {
        this.a = a;
        this.store = store;
        this.note = note;
        view = Ui.column(a);
        if (old != null && !old.id.isEmpty()) {
            File f = Media.photo(a, store, old), v = Media.voice(a, store, old);
            shown[0] = Media.has(f) ? f : null;
            shown[1] = Media.has(v) ? v : null;
        }
        draw();
    }

    private void draw() {
        view.removeAllViews();
        LinearLayout row = Ui.row(a);
        row.addView(Ui.text(a, T.t("Foto oder Aufnahme dazu"), 14, Ui.DIM), Ui.share(a, 0));
        row.addView(round(a, R.drawable.ic_camera, "Foto hinzufügen", () -> a.photo(Media.PAPER, f -> set(0, f))), size(a));
        row.addView(new Mic(a, 48, "Aufnehmen", this::record), size(a));
        view.addView(row);
        if (shown[0] != null) {
            File f = shown[0];
            view.addView(PhotoField.image(a, f, 140, () -> PhotoField.show(a, f)), Ui.full(a, 8));
            view.addView(Ui.button(a, T.t("Foto entfernen"), false, v -> set(0, null)), Ui.full(a, 6));
        }
        if (shown[1] != null) {
            view.addView(DiaryPage.play(a, shown[1], false, null), Ui.full(a, 8));
            view.addView(Ui.button(a, T.t("Aufnahme entfernen"), false, v -> set(1, null)), Ui.full(a, 6));
        }
    }

    private void record() {
        try {
            File f = Media.temp(a, ".m4a");
            Voice.clip(a, f, text -> {
                if (note != null && !text.equals(Voice.NAME)) note.setText((note.getText().toString().trim() + "\n" + text).trim());
                if (Media.has(f)) set(1, f);
            });
        } catch (IOException e) {
            a.toast(T.t("Die Aufnahme konnte nicht gespeichert werden."));
        }
    }

    private void set(int k, File f) {
        fresh[k] = shown[k] = f;
        changed[k] = true;
        draw();
    }

    /** Legt ein Foto dazu, das schon da ist. */
    void photo(File f) {
        set(0, f);
    }

    /** Übernimmt, was in einem anderen Formular dazu lag. Verschoben wird erst beim Speichern. */
    void take(Attach from) {
        for (int k = 0; from != null && k < 2; k++) if (from.shown[k] != null) set(k, from.shown[k]);
    }

    /** Statt a.changed(): speichert den Eintrag, damit er seine Kennung hat, und dann Foto und Aufnahme dazu. */
    void save(Item i) {
        save(a.store, i);
    }

    void save(Store s, Item i) {
        if (changed[0] || changed[1]) s.save();
        // Darf diese Rolle hier nichts ändern, ist der Eintrag wieder weg.
        for (int k = 0; k < 2; k++) {
            if (!changed[k] || i.id.isEmpty()) continue;
            File to = k == 0 ? Media.photo(a, s.id, i) : Media.voice(a, s.id, i);
            if (fresh[k] == null) to.delete();
            else if (!Media.keep(fresh[k], to)) a.toast(k == 0 ? T.t("Das Foto konnte nicht gespeichert werden.") : T.t("Die Aufnahme konnte nicht gespeichert werden."));
        }
        a.changed(s);
    }

    /** Zeigt auf einer Seite, was zum Eintrag gehört. */
    static void show(MainActivity a, LinearLayout page, Item i) {
        show(a, page, a.store.id, i);
    }

    static void show(MainActivity a, LinearLayout page, int store, Item i) {
        if (i == null || i.id.isEmpty()) return;
        File f = Media.photo(a, store, i), v = Media.voice(a, store, i);
        if (Media.has(f)) page.addView(PhotoField.image(a, f, 120, () -> PhotoField.show(a, f)), Ui.full(a, 6));
        if (Media.has(v)) page.addView(DiaryPage.play(a, v, false, null), Ui.full(a, 6));
    }

    /** Ein runder Knopf mit Symbol, so groß wie das Mikrofon daneben. */
    static android.widget.ImageView round(MainActivity a, int image, String name, Runnable tap) {
        android.widget.ImageView i = Ui.icon(a, image, name, tap);
        i.setBackground(Ui.box(a, Ui.RAISED, 24));
        return i;
    }

    static LinearLayout.LayoutParams size(MainActivity a) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        p.setMarginStart(Ui.dp(a, 10));
        return p;
    }
}
