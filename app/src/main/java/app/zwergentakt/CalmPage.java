package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** Hilfe, wenn das Baby weint: was gerade fehlen könnte und was bisher geholfen hat. */
final class CalmPage {
    private final MainActivity a;

    CalmPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Dein Baby weint"), 26), Ui.full(a, 16));
        page.addView(Ui.text(a, T.t("Trage ein, was du probiert hast. Mit der Zeit siehst du hier, was am häufigsten hilft."), 14, Ui.DIM), Ui.full(a, 4));
        LifePage.heart(a, page);
        page.addView(Ui.button(a, T.t("Versuch eintragen"), true, v -> edit(a, null)), Ui.full(a, 14));

        long now = System.currentTimeMillis();
        page.addView(Ui.title(a, T.t("Woran es liegen könnte")));
        SleepMath.Sleep last = a.store.last();
        if (last != null && last.end != 0) line(page, T.t("Wach seit"), Ui.span(now - last.end));
        ago(page, T.t("Zuletzt getrunken"), now, Event.BOTTLE, Event.NURSING);
        ago(page, T.t("Letzte Windel"), now, Event.DIAPER);
        Event sick = a.store.sickNow();
        if (sick != null) line(page, T.t("Gerade krank"), sick.text);

        List<Calm.Way> ways = Calm.rank(a.store.events);
        page.addView(Ui.title(a, T.t("Was bisher geholfen hat")));
        if (ways.isEmpty()) page.addView(Ui.text(a, T.t("Noch nichts eingetragen."), 15, Ui.DIM));
        for (Calm.Way w : ways) line(page, w.name, T.t("{0} von {1} Mal", w.helped, w.tried));

        page.addView(Ui.title(a, T.t("Wenn es zu viel wird")));
        for (Guide.Tip t : Guide.TIPS) if (t.title.equals(Guide.SHAKE)) a.card(t.title, t.text, () -> a.browse(t.url));
        a.card(T.t("Elterntelefon 0800 111 0 550"), T.t("Kostenlos. Mo bis Fr 9 bis 17 Uhr, Di und Do bis 19 Uhr"), () -> a.more.dial("08001110550"));
        a.card(T.t("Ärztlicher Bereitschaftsdienst 116 117"), T.t("Wenn dir das Weinen ungewöhnlich vorkommt oder dein Baby krank wirkt. Bei Lebensgefahr gilt die 112."), () -> a.more.dial("116117"));
    }

    private void line(LinearLayout page, String name, String value) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        row.addView(Ui.text(a, name, 16, Ui.TEXT), Ui.share(a, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(Ui.dp(a, 12));
        row.addView(Ui.text(a, value, 16, Ui.ACCENT), p);
        page.addView(row, Ui.full(a, 6));
    }

    private void ago(LinearLayout page, String name, long now, int... types) {
        long at = 0;
        for (int t : types) {
            Event e = Quick.last(a.store, t);
            if (e != null) at = Math.max(at, e.at);
        }
        if (at != 0 && now - at < SleepMath.DAY) line(page, name, T.t("vor {0}", Ui.span(now - at)));
    }

    /** old == null legt einen neuen Eintrag an. */
    static void edit(MainActivity a, Event old) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, 0, pad, 0);
        SickForm.Chips ways = new SickForm.Chips(a, box, T.t("Was hast du probiert?"), Calm.WAYS, old == null ? "" : Calm.ways(old), T.t("Etwas anderes (optional)"));
        boolean[] helped = {old == null || Calm.helped(old)};
        box.addView(Ui.choice(a, new String[] {T.t("Hat geholfen"), T.t("Half nicht")}, helped[0] ? 0 : 1, i -> helped[0] = i == 0), Ui.full(a, 14));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(Calm.NAME).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            a.store.events.remove(old);
            a.changed();
        });
        AlertDialog dialog = b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (ways.text().isEmpty()) {
                a.toast(T.t("Bitte wähle aus, was du probiert hast."));
                return;
            }
            Event e = new Event();
            e.at = old == null ? System.currentTimeMillis() : old.at;
            Calm.set(e, ways.text(), helped[0]);
            if (old != null) {
                e.id = old.id;
                e.mod = old.mod;
                e.by = old.by;
            }
            a.store.events.remove(old);
            a.store.events.add(e);
            dialog.dismiss();
            a.changed();
        });
    }
}
