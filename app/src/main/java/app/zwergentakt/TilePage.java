package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** Eigene Kacheln anlegen, ändern und damit eintragen. */
final class TilePage {
    private final MainActivity a;

    TilePage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Eigene Kacheln", T.t("Baut euch Knöpfe für alles, was in der App noch fehlt. Ein Tipp darauf schreibt den Eintrag ins Tagebuch. In der Familie sehen alle dieselben Kacheln."));
        List<Thing> all = Tile.all(a.store.things);
        for (Thing t : all) {
            LinearLayout row = Ui.row(a), text = Ui.column(a);
            row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            Look.lead(row, Look.badge(a, t));
            text.addView(Ui.text(a, t.title, 16, Ui.TEXT));
            text.addView(Ui.text(a, state(t), 14, Ui.DIM));
            row.addView(text, Ui.share(a, 0));
            row.addView(Ui.text(a, T.t("Ändern"), 15, Ui.ACCENT));
            row.setOnClickListener(v -> form(t));
            page.addView(row, Ui.full(a, 8));
        }
        page.addView(Ui.button(a, T.t("Neue Kachel"), true, v -> form(null)), Ui.full(a, 16));
        if (!all.isEmpty()) a.life.hint(page, T.t("Lange drücken auf eine Kachel öffnet Text und Uhrzeit, zum Beispiel zum Nachtragen."));
    }

    /** Wie oft heute und wann zuletzt. */
    private String state(Thing t) {
        long start = LocalDate.now(a.zone).atStartOfDay(a.zone).toInstant().toEpochMilli(), last = 0;
        int today = 0;
        for (Event e : Tile.of(t, a.store.events)) {
            if (e.at >= start) today++;
            last = Math.max(last, e.at);
        }
        return last == 0 ? T.t("Noch nichts eingetragen") : T.t("Heute {0}-mal, zuletzt {1}", today, a.stamp(last));
    }

    /** Der Knopf für Heute und Tagebuch. */
    TextView button(Thing t) {
        TextView b = Ui.button(a, (Look.drawable(Tile.emoji(t)) ? Tile.emoji(t) + "  " : "") + t.title, false, v -> tap(t));
        b.setContentDescription(t.title);
        b.setMinHeight(Ui.dp(a, 56));
        b.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
        b.setOnLongClickListener(v -> {
            edit(Tile.event(t, t.text, System.currentTimeMillis()), true);
            return true;
        });
        return b;
    }

    void tap(Thing t) {
        Event e = Tile.event(t, t.text, System.currentTimeMillis());
        if (Tile.asks(t)) {
            edit(e, true);
            return;
        }
        a.store.events.add(e);
        a.logged(e);
    }

    /** Text und Uhrzeit eines Eintrags. */
    void edit(Event e, boolean fresh) {
        LinearLayout box = a.life.form();
        EditText text = a.life.lines(T.t("Text (optional)"), Tile.words(e));
        box.addView(Speech.field(a, text, false), Ui.full(a, 6));
        long[] at = {e.at};
        TextView time = Ui.button(a, T.t("Zeit: {0}", a.stamp(at[0])), false, null);
        time.setOnClickListener(v -> a.pickTime(at[0], x -> {
            at[0] = x;
            time.setText(T.t("Zeit: {0}", a.stamp(x)));
        }));
        box.addView(time, Ui.full(a, 10));
        AlertDialog d = a.life.show(Tile.name(e), box, () -> {}, fresh ? null : () -> {
            a.store.events.remove(e);
            a.changed();
        });
        // Bei einer falschen Zeit bleibt das Fenster offen.
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (at[0] > System.currentTimeMillis() + SleepMath.MIN) {
                a.toast(T.t("Die Zeit liegt in der Zukunft."));
                return;
            }
            Tile.words(e, LifePage.get(text));
            e.at = at[0];
            d.dismiss();
            if (fresh) {
                a.store.events.add(e);
                a.logged(e);
            } else a.changed();
        });
    }

    /** old == null legt eine neue Kachel an. */
    void form(Thing old) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Spaziergang"), old == null ? "" : old.title);
        name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Tile.LENGTH)});
        EditText text = a.field("", old == null ? "" : old.text);
        box.addView(name, Ui.full(a, 0));
        box.addView(Ui.text(a, T.t("Text, der jedes Mal dabeisteht (optional)"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(text);
        box.addView(Ui.text(a, T.t("Bild"), 14, Ui.DIM), Ui.full(a, 12));
        String[] emoji = {old == null ? Tile.EMOJI[0] : Tile.emoji(old)};
        TextView[] all = new TextView[Tile.EMOJI.length];
        LinearLayout row = null;
        for (int i = 0; i < all.length; i++) {
            int k = i;
            all[i] = Ui.button(a, Tile.EMOJI[i], false, v -> {
                emoji[0] = Tile.EMOJI[k];
                for (int j = 0; j < all.length; j++) Ui.select(all[j], j == k);
            });
            all[i].setPadding(0, 0, 0, 0);
            Ui.select(all[i], Tile.EMOJI[i].equals(emoji[0]));
            if (i % 6 == 0) {
                row = Ui.row(a);
                box.addView(row, Ui.full(a, 6));
            }
            row.addView(all[i], Ui.share(a, i % 6 == 0 ? 0 : 6));
        }
        int[] ask = {old == null ? 0 : old.count}, place = {old == null ? 0 : old.state};
        box.addView(Ui.text(a, T.t("Beim Antippen"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Gleich eintragen"), T.t("Text abfragen")}, ask[0], i -> ask[0] = i), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Anzeigen auf"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Heute und Tagebuch"), T.t("Nur Tagebuch")}, place[0], i -> place[0] = i), Ui.full(a, 6));
        AlertDialog d = a.life.show(T.t(old == null ? "Neue Kachel" : "Kachel ändern"), box, () -> {}, old == null ? null : () -> a.life.remove(old, old.title));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = Tile.clean(LifePage.get(name));
            if (title.isEmpty()) {
                a.toast(T.t("Bitte gib der Kachel einen Namen."));
                return;
            }
            Thing t = old == null ? a.life.make(Thing.TILE, title) : old;
            t.title = title;
            t.text = LifePage.get(text);
            t.log = emoji[0];
            t.count = ask[0];
            t.state = place[0];
            d.dismiss();
            if (old == null) a.store.things.add(t);
            a.changed();
        });
    }
}
