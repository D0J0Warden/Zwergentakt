package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Vorrat: abgepumpte Milch, Windeln, Milchpulver und Einkaufsliste, mit Codes und Fotos. */
final class StockPage {
    static final String SOURCE = "https://www.mri.bund.de/fileadmin/MRI/Themen/Stillkommission/PDFUA_Stellungnahme_Umgang_Muttermilch_bfrei.pdf";
    private static final DateTimeFormatter UNTIL = T.date("EE d.M., HH:mm"), DATE = T.date("d.M.yyyy");
    private final MainActivity a;
    /** 0 = Inventar, 1 = Muttermilch, 2 = Einkaufsliste. */
    int part;

    StockPage(MainActivity a) {
        this.a = a;
    }

    private List<Stock> all() {
        return a.store.stock;
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    private String until(Stock s) {
        long t = s.until(a.zone);
        if (t <= now()) return T.t("Haltbarkeit abgelaufen");
        return T.t("Haltbar bis {0}{1}", Instant.ofEpochMilli(t).atZone(a.zone).format(t - now() > 20 * SleepMath.DAY ? DATE : UNTIL), t - now() > 20 * SleepMath.DAY ? "" : T.t(" Uhr"));
    }

    // ---------------------------------------------------------------- Hinweise auf Heute

    /** Milch, die in einem Tag abläuft oder schon abgelaufen ist, sonst null. */
    String milkDue() {
        double ml = 0;
        Stock first = null;
        for (Stock s : Pantry.milk(all(), a.zone)) {
            if (s.until(a.zone) - now() > (s.place == Stock.FREEZER ? 7 : 1) * SleepMath.DAY) continue;
            if (first == null) first = s;
            ml += s.amount;
        }
        return first == null ? null : first.until(a.zone) <= now() ? T.t("Mindestens ein Beutel ist nicht mehr haltbar. Tippe zum Ansehen.")
                : T.t("{0} ml bald verbrauchen. {1}.", Event.number(ml), until(first));
    }

    /** Was knapp wird, sonst null. */
    String shopping() {
        List<String> l = Pantry.missing(all(), a.store.events, now(), a.zone);
        return l.isEmpty() ? null : T.t("Wird knapp oder fehlt: {0}", String.join(", ", T.all(l.toArray(new String[0]))));
    }

    // ---------------------------------------------------------------- Seite

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Vorrat"), 26), Ui.full(a, 16));
        page.addView(Ui.button(a, T.t("Code scannen"), true, v -> a.scan(this::scanned)), Ui.full(a, 12));
        page.addView(Ui.text(a, T.t("Beutel und Packungen haben eigene Codes. Ein Scan zeigt den Beutel oder legt eine neue Packung an."), 14, Ui.DIM), Ui.full(a, 6));

        page.addView(Ui.choice(a, new String[] {T.t("Inventar"), T.t("Muttermilch"), T.t("Einkaufen")}, part, i -> {
            part = i;
            a.render();
        }), Ui.full(a, 18));
        if (part == 0) inventory(page);
        else if (part == 1) milk(page);
        else shopping(page);
        page.addView(Ui.title(a, T.t("Mit dem anderen Handy")));
        boolean shared = Sync.active(a, a.store.id), stuck = !Sync.problem(a, a.store.id).isEmpty();
        page.addView(Ui.text(a, shared ? Sync.state(a, a.store.id) : T.t("{0} ist auf diesem Handy mit niemandem geteilt, deshalb bleibt alles nur hier.", a.babyName()), 15, stuck || !shared ? Ui.ACCENT : Ui.TEXT));
        page.addView(Ui.button(a, shared ? T.t("Jetzt abgleichen") : T.t("Jemanden einladen"), false, v -> {
            if (shared) a.syncNow();
            else a.family();
        }), Ui.full(a, 8));
        if (!Sync.versions(a, a.store.id).isEmpty()) page.addView(Ui.text(a, Sync.versions(a, a.store.id), 15, Ui.ACCENT), Ui.full(a, 8));
        page.addView(Ui.text(a, T.t("Bestand, Verbrauch, Muttermilch und Einkaufsliste werden abgeglichen. Beide Handys brauchen dafür die gleiche App-Version. Fotos bleiben auf diesem Handy."), 14, Ui.DIM), Ui.full(a, 8));
    }

    private void milk(LinearLayout page) {
        Stock last = Pantry.latest(all(), Stock.MILK, null);
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Abgepumpt"), false, v -> editMilk(null, "")), Ui.share(a, 0));
        if (last != null) {
            TextView again = Ui.button(a, T.t("Wie zuletzt: {0} ml", Event.number(last.amount)), false, v -> {
                Stock s = new Stock();
                s.amount = last.amount;
                s.at = now();
                s.moved = s.at;
                s.place = Stock.FRIDGE;
                all().add(s);
                a.changed();
                a.toast(T.t("{0} ml in den Kühlschrank eingetragen", Event.number(s.amount)));
            });
            row.addView(again, Ui.share(a, 8));
        }
        page.addView(row, Ui.full(a, 14));
        List<Stock> milk = Pantry.milk(all(), a.zone);
        double cold = 0, frozen = 0;
        for (Stock s : milk) {
            if (s.until(a.zone) <= now()) continue;
            if (s.frozen()) frozen += s.amount;
            else cold += s.amount;
        }
        long today = LocalDate.now(a.zone).atStartOfDay(a.zone).toInstant().toEpochMilli();
        double pumped = Pantry.pumped(all(), today), week = Pantry.pumped(all(), today - 6 * SleepMath.DAY);
        if (milk.isEmpty()) page.addView(Ui.text(a, T.t("Noch nichts im Vorrat."), 15, Ui.DIM), Ui.full(a, 10));
        else page.addView(Ui.text(a, T.t("{0} ml frisch oder aufgetaut, {1} ml gefroren", Event.number(cold), Event.number(frozen)), 16, Ui.TEXT), Ui.full(a, 12));
        if (week > 0) page.addView(Ui.text(a, T.t("Abgepumpt: heute {0} ml, in 7 Tagen {1} ml", Event.number(pumped), Event.number(week)), 14, Ui.DIM), Ui.full(a, 2));
        boolean first = true;
        for (Stock s : milk) {
            boolean over = s.until(a.zone) <= now();
            page.addView(bag(s, over ? T.t("Nicht mehr füttern") : first ? T.t("Zuerst verbrauchen") : ""), Ui.full(a, 8));
            if (!over) first = false;
        }
        page.addView(Ui.button(a, T.t("Etiketten mit QR-Code drucken"), false, v -> new AlertDialog.Builder(a).setTitle(T.t("Etiketten drucken"))
                .setMessage(T.t("Gedruckt wird ein A4-Bogen mit 24 Etiketten zu 70 mal 37 Millimeter, solche Bögen gibt es im Schreibwarenhandel. Drucke mit 100 Prozent Größe. Danach Etikett auf den Beutel kleben, scannen und die Menge eintragen.\n\nOhne Drucker geht es auch: Jeder andere Code funktioniert, zum Beispiel ein Aufkleber mit Strichcode."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Drucken"), (d, w) -> Labels.print(a)).show()), Ui.full(a, 12));
        page.addView(Ui.text(a, T.t("Gilt für gesunde, reif geborene Babys. Für Frühgeborene oder kranke Kinder gibt die Klinik strengere Zeiten vor. Reste einer Mahlzeit nach spätestens 2 Stunden wegschütten, Aufgetautes nie wieder einfrieren."), 14, Ui.DIM), Ui.full(a, 10));
        page.addView(Ui.button(a, T.t("Quelle: Nationale Stillkommission"), false, v -> a.browse(SOURCE)), Ui.full(a, 8));
    }

    private void inventory(LinearLayout page) {
        page.addView(Ui.text(a, T.t("Windeln und Flaschen aus dem Tagebuch zählen von selbst mit. Alles andere trägst du mit den Knöpfen ein."), 14, Ui.DIM), Ui.full(a, 14));
        item(page, Stock.DIAPERS, "");
        item(page, Stock.FORMULA, "");
        for (String p : Pantry.products(all())) item(page, Stock.OTHER, p);
        page.addView(Ui.button(a, T.t("Weiteres hinzufügen"), false, v -> editPack(Stock.OTHER, null, "")), Ui.full(a, 8));
    }

    private void shopping(LinearLayout page) {
        List<String> missing = Pantry.missing(all(), a.store.events, now(), a.zone);
        List<Stock> wishes = Pantry.wishes(all());
        for (String m : missing) page.addView(line(m, T.t("Fehlt laut Vorrat"), null, () -> bought(m)), Ui.full(a, 6));
        for (Stock w : wishes) page.addView(line(w.title, T.t("Antippen, wenn gekauft"), null, () -> {
            w.used = now();
            a.changed();
        }), Ui.full(a, 6));
        if (missing.isEmpty() && wishes.isEmpty()) page.addView(Ui.text(a, T.t("Gerade fehlt nichts."), 15, Ui.DIM), Ui.full(a, 16));
        LinearLayout shop = Ui.row(a);
        shop.addView(Ui.button(a, T.t("Eintragen"), false, v -> wish()), Ui.share(a, 0));
        if (!missing.isEmpty() || !wishes.isEmpty()) shop.addView(Ui.button(a, T.t("Teilen"), false, v -> {
            List<String> l = new ArrayList<>(missing);
            for (Stock w : wishes) l.add(w.title);
            a.share(T.t("Einkaufsliste:\n{0}", String.join("\n", T.all(l.toArray(new String[0])))), T.t("Einkaufsliste teilen"));
        }), Ui.share(a, 8));
        page.addView(shop, Ui.full(a, 10));
    }

    private LinearLayout line(String name, String text, File photo, Runnable tap) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        thumb(row, photo);
        LinearLayout t = Ui.column(a);
        t.addView(Ui.text(a, name, 16, Ui.TEXT));
        if (!text.isEmpty()) t.addView(Ui.text(a, text, 14, Ui.DIM));
        row.addView(t, Ui.share(a, 0));
        row.setOnClickListener(v -> tap.run());
        return row;
    }

    private void thumb(LinearLayout row, File photo) {
        if (photo == null) return;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52));
        p.setMarginEnd(Ui.dp(a, 12));
        row.addView(PhotoField.image(a, photo, 52, () -> PhotoField.show(a, photo)), p);
    }

    private File photo(Stock s) {
        File f = Media.photo(a, a.store.id, s);
        return Media.has(f) ? f : null;
    }

    private LinearLayout bag(Stock s, String mark) {
        LinearLayout row = line(T.t("{0} ml, {1}", Event.number(s.amount), Stock.PLACES[s.place]), T.t("Abgepumpt {0}\n{1}", a.stamp(s.at), until(s)), photo(s), () -> open(s));
        if (!mark.isEmpty()) {
            row.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
            LinearLayout text = (LinearLayout) row.getChildAt(row.getChildCount() - 1);
            text.addView(Ui.text(a, mark, 14, Ui.ACCENT));
        }
        return row;
    }

    // ---------------------------------------------------------------- Inventar

    private String unit(int kind, String title) {
        if (kind == Stock.DIAPERS) return "Stück";
        if (kind == Stock.FORMULA) return "Gramm";
        Stock last = Pantry.latest(all(), kind, title);
        return last == null || last.unit.isEmpty() ? "Stück" : last.unit;
    }

    private Pantry.Level level(int kind, String title) {
        return Pantry.level(all(), a.store.events, kind, title, now(), a.zone);
    }

    private static String round(double v) {
        return Event.number(v < 20 ? Math.round(v * 10) / 10.0 : Math.round(v));
    }

    private Stock pack(int kind, String title) {
        return Pantry.latest(all(), kind, kind == Stock.OTHER ? title : null);
    }

    /** Eine Sache mit Bestand, Verbrauch und Knöpfen. */
    private void item(LinearLayout page, int kind, String title) {
        Pantry.Level l = level(kind, title);
        String name = kind == Stock.OTHER ? title : Stock.KINDS[kind], unit = unit(kind, title);
        if (l == null) {
            page.addView(line(name, T.t("Tippe, um die erste Packung einzutragen"), null, () -> editPack(kind, null, "")), Ui.full(a, 8));
            return;
        }
        Stock last = pack(kind, title);
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        LinearLayout head = Ui.row(a);
        thumb(head, photo(last));
        LinearLayout text = Ui.column(a);
        text.addView(Ui.text(a, name, 16, Ui.TEXT));
        text.addView(Ui.text(a, T.t("Heute {0}{1}", round(l.today()), l.perDay > 0 ? T.t(", im Schnitt {0} am Tag", round(l.perDay)) : T.t(" verbraucht")), 14, Ui.DIM));
        text.addView(Ui.text(a, l.left <= 0 ? T.t("Aufgebraucht") : l.days() < 0 ? T.t("Reichweite nach einem Tag mit Verbrauch")
                : l.days() < 1 ? T.t("Reicht nur noch heute") : Math.round(l.days()) == 1 ? T.t("Reicht noch etwa 1 Tag") : T.t("Reicht noch etwa {0} Tage", Math.round(l.days())), 14, l.low() ? Ui.ACCENT : Ui.DIM));
        head.addView(text, Ui.share(a, 0));
        LinearLayout count = Ui.column(a);
        TextView big = Ui.head(a, round(l.left), 26), small = Ui.text(a, unit, 13, Ui.DIM);
        big.setGravity(android.view.Gravity.END);
        small.setGravity(android.view.Gravity.END);
        count.addView(big);
        count.addView(small);
        head.addView(count);
        box.addView(head);
        LinearLayout row = Ui.row(a);
        int[] steps = kind == Stock.FORMULA ? new int[] {10, 50} : new int[] {1, 5};
        for (int n : steps) {
            TextView b = Ui.button(a, "−" + n, false, v -> use(kind, title, n, now()));
            b.setContentDescription(T.t("{0} {1} {2} verbraucht", n, unit, name));
            row.addView(b, Ui.share(a, n == steps[0] ? 0 : 8));
        }
        LinearLayout.LayoutParams wide = Ui.share(a, 8);
        wide.weight = 1.8f;
        row.addView(Ui.button(a, last.level ? T.t("+ Packung") : "+ " + Event.number(last.amount), false, v -> {
            if (last.level) editPack(kind, null, "");
            else again(last);
        }), wide);
        box.addView(row, Ui.full(a, 10));
        box.setOnClickListener(v -> details(kind, title));
        page.addView(box, Ui.full(a, 8));
    }

    private void use(int kind, String title, double n, long at) {
        Stock s = new Stock();
        s.kind = Stock.USE;
        s.of = kind;
        s.title = kind == Stock.OTHER ? title : "";
        s.amount = n;
        s.at = at;
        s.moved = at;
        all().add(s);
        a.changed();
    }

    private void details(int kind, String title) {
        Pantry.Level l = level(kind, title);
        String name = kind == Stock.OTHER ? title : Stock.KINDS[kind], unit = unit(kind, title);
        Stock last = pack(kind, title);
        LinearLayout box = padded();
        box.addView(Ui.text(a, T.t("Verfügbar: {0} {1}{2}", round(l.left), unit, last.level || last.amount < 2 ? "" : T.t(", das entspricht {0} mal einer vollen Packung", Event.number(Math.round(l.left / last.amount * 10) / 10.0))), 16, Ui.TEXT));
        box.addView(Ui.text(a, T.t("Verbrauch der letzten Tage"), 14, Ui.DIM), Ui.full(a, 14));
        double most = 0;
        for (double v : l.week) most = Math.max(most, v);
        for (int i = 6; i >= 0; i--) {
            LinearLayout row = Ui.row(a);
            LocalDate d = LocalDate.now(a.zone).minusDays(6 - i);
            row.addView(Ui.text(a, i == 6 ? T.t("Heute") : d.format(T.date("EE d.M.")), 15, Ui.TEXT), new LinearLayout.LayoutParams(Ui.dp(a, 84), LinearLayout.LayoutParams.WRAP_CONTENT));
            LinearLayout track = Ui.row(a);
            android.view.View bar = new android.view.View(a);
            bar.setBackground(Ui.box(a, Ui.SLEEP, 4));
            float part = most == 0 ? 0 : (float) (l.week[i] / most);
            track.addView(bar, new LinearLayout.LayoutParams(0, Ui.dp(a, 12), part));
            track.addView(new android.view.View(a), new LinearLayout.LayoutParams(0, 1, 1 - part));
            track.setWeightSum(1);
            row.addView(track, Ui.share(a, 0));
            TextView n = Ui.text(a, round(l.week[i]), 15, Ui.TEXT);
            n.setGravity(android.view.Gravity.END);
            row.addView(n, new LinearLayout.LayoutParams(Ui.dp(a, 52), LinearLayout.LayoutParams.WRAP_CONTENT));
            box.addView(row, Ui.full(a, 5));
        }
        AlertDialog[] dialog = {null};
        String[] names = {T.t("Verbrauch eintragen"), T.t("Bestand nachgezählt"), T.t("Andere Packung eintragen"), T.t("Packung ändern"), T.t("Nicht mehr führen")};
        Runnable[] what = {() -> enterUse(kind, title), () -> count(kind, title, l), () -> editPack(kind, null, ""), () -> editPack(kind, last, ""), () -> {
            all().removeIf(s -> s.kind == kind && (kind != Stock.OTHER || s.title.equals(title)) || s.kind == Stock.USE && s.of == kind && (kind != Stock.OTHER || s.title.equals(title)));
            a.changed();
        }};
        for (int i = 0; i < names.length; i++) {
            if (i == 3 && last.level || i == 2 && kind == Stock.OTHER) continue;
            int k = i;
            box.addView(Ui.button(a, names[i], false, v -> {
                dialog[0].dismiss();
                what[k].run();
            }), Ui.full(a, i == 0 ? 16 : 8));
        }
        ScrollView s = new ScrollView(a);
        s.addView(box);
        dialog[0] = new AlertDialog.Builder(a).setTitle(T.t(name)).setView(s).setNegativeButton(T.t("Schließen"), null).show();
    }

    /** Eine Menge für einen ganzen Tag, wenn unterwegs niemand getippt hat. */
    private void enterUse(int kind, String title) {
        EditText n = number(T.t("Verbraucht in {0}", unit(kind, title)), 0);
        int[] ago = {0};
        LinearLayout box = padded();
        box.addView(n);
        box.addView(Ui.choice(a, new String[] {T.t("Heute"), T.t("Gestern"), T.t("Vorgestern")}, 0, i -> ago[0] = i), Ui.full(a, 8));
        if (kind != Stock.OTHER) box.addView(Ui.text(a, T.t("Kommt zu dem dazu, was schon im Tagebuch steht."), 14, Ui.DIM), Ui.full(a, 8));
        new AlertDialog.Builder(a).setTitle(T.t("Verbrauch eintragen")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    double v = value(n);
                    if (v <= 0 || v > 10000) a.toast(T.t("Bitte trage eine Zahl ein."));
                    else use(kind, title, v, ago[0] == 0 ? now() : LocalDate.now(a.zone).minusDays(ago[0]).atTime(12, 0).atZone(a.zone).toInstant().toEpochMilli());
                }).show();
    }

    /** Noch eine Packung wie diese. */
    private void again(Stock like) {
        Stock s = new Stock();
        s.kind = like.kind;
        s.title = like.title;
        s.amount = like.amount;
        s.per = like.per;
        s.unit = like.unit;
        s.code = like.code;
        s.at = now();
        s.moved = s.at;
        File old = photo(like);
        all().add(s);
        a.changed();
        if (old != null) {
            // Das Foto wandert zur neuesten Packung.
            Media.keep(old, Media.photo(a, a.store.id, s));
            a.render();
        }
        a.toast(T.t("{0}: eine Packung mehr", s.title.isEmpty() ? Stock.KINDS[s.kind] : s.title));
    }

    private void bought(String name) {
        for (int kind : new int[] {Stock.DIAPERS, Stock.FORMULA, Stock.OTHER}) {
            Stock best = pack(kind, name);
            if (best == null || best.level || !(best.title.isEmpty() ? Stock.KINDS[kind] : best.title).equals(name)) continue;
            new AlertDialog.Builder(a).setTitle(T.t(name)).setMessage(T.t("Hast du eine neue Packung?")).setNegativeButton(T.t("Noch nicht"), null)
                    .setPositiveButton(T.t("Ja, eintragen"), (d, w) -> again(best)).show();
            return;
        }
        a.toast(T.t("Trage oben eine neue Packung ein, dann verschwindet der Eintrag."));
    }

    private void count(int kind, String title, Pantry.Level l) {
        EditText n = number(T.t("Noch da, in {0}", unit(kind, title)), Math.round(l.left));
        LinearLayout box = padded();
        box.addView(n);
        new AlertDialog.Builder(a).setTitle(T.t("{0} nachgezählt", kind == Stock.OTHER ? title : Stock.KINDS[kind])).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    double v = value(n);
                    if (v < 0) {
                        a.toast(T.t("Bitte trage eine Zahl ein."));
                        return;
                    }
                    Stock s = new Stock();
                    s.kind = kind;
                    s.level = true;
                    s.title = kind == Stock.OTHER ? title : "";
                    s.unit = kind == Stock.OTHER ? unit(kind, title) : "";
                    s.amount = v;
                    s.at = now();
                    s.moved = s.at;
                    all().add(s);
                    a.changed();
                }).show();
    }

    private void wish() {
        EditText t = a.field(T.t("Zum Beispiel Feuchttücher"), "");
        LinearLayout box = padded();
        box.addView(t);
        new AlertDialog.Builder(a).setTitle(T.t("Auf die Einkaufsliste")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Eintragen"), (d, w) -> {
                    for (String part : t.getText().toString().split(",")) {
                        if (part.trim().isEmpty()) continue;
                        Stock s = new Stock();
                        s.kind = Stock.WISH;
                        s.title = part.trim();
                        s.at = now();
                        s.moved = s.at;
                        all().add(s);
                    }
                    a.changed();
                }).show();
    }

    /** Öffnet einen Teil der Seite. */
    void show(int which) {
        part = which;
        a.open(MainActivity.STOCK);
    }

    // ---------------------------------------------------------------- Scannen

    void scanned(String code) {
        show(0);
        Stock bag = Pantry.bag(all(), code);
        if (bag != null) {
            show(1);
            open(bag);
            return;
        }
        Stock p = Pantry.product(all(), code);
        if (p != null) {
            new AlertDialog.Builder(a).setTitle(p.title.isEmpty() ? T.t(Stock.KINDS[p.kind]) : p.title).setMessage(T.t("Eine neue Packung mit {0} {1} eintragen?", Event.number(p.amount), unit(p.kind, p.title)))
                    .setNeutralButton(T.t("Bestand ansehen"), (d, w) -> details(p.kind, p.title)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Eintragen"), (d, w) -> again(p)).show();
            return;
        }
        if (code.startsWith(Codes.OWN)) {
            editMilk(null, code);
            return;
        }
        // Auch ein fremder Code kann schon einmal auf einem Milchbehälter gewesen sein.
        for (Stock s : all()) if (s.kind == Stock.MILK && s.code.equals(code)) {
            editMilk(null, code);
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("Neuer Code. Was ist das?"))
                .setItems(new String[] {T.t("Beutel oder Flasche mit Muttermilch"), T.t("Packung Windeln"), T.t("Milchpulver"), T.t("Anderes")}, (d, i) -> {
                    if (i == Stock.MILK) editMilk(null, code);
                    else editPack(i, null, code);
                }).show();
    }

    // ---------------------------------------------------------------- Muttermilch

    /** Ein Beutel: füttern, umlagern, wegschütten. */
    private void open(Stock s) {
        LinearLayout box = padded();
        boolean over = s.until(a.zone) <= now();
        box.addView(Ui.text(a, T.t("{0}, abgepumpt {1}", Stock.PLACES[s.place], a.stamp(s.at)), 15, Ui.DIM));
        box.addView(Ui.text(a, until(s), 16, over ? Ui.ACCENT : Ui.TEXT), Ui.full(a, 4));
        File f = photo(s);
        if (f != null) box.addView(PhotoField.image(a, f, 130, () -> PhotoField.show(a, f)), Ui.full(a, 10));
        AlertDialog[] dialog = {null};
        if (!over) box.addView(Ui.button(a, T.t("Gefüttert"), true, v -> {
            dialog[0].dismiss();
            feed(s);
        }), Ui.full(a, 14));
        for (int place : s.moves(now(), a.zone)) {
            String[] to = {T.t("In den Kühlschrank"), T.t("In das Gefriergerät, -18 Grad"), T.t("In das Gefrierfach im Kühlschrank"), "", T.t("Taut im Kühlschrank auf"), T.t("Unter warmem Wasser aufgetaut")};
            box.addView(Ui.button(a, place == Stock.WARM && s.place == Stock.THAWED ? T.t("Aus dem Kühlschrank genommen") : to[place], false, v -> {
                dialog[0].dismiss();
                s.place = place;
                s.moved = now();
                a.changed();
            }), Ui.full(a, 8));
        }
        box.addView(Ui.button(a, T.t("Weggeschüttet"), false, v -> {
            dialog[0].dismiss();
            s.used = now();
            s.wasted = true;
            a.changed();
        }), Ui.full(a, 8));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        dialog[0] = new AlertDialog.Builder(a).setTitle(T.t("{0} ml Muttermilch", Event.number(s.amount))).setView(scroll)
                .setNegativeButton(T.t("Schließen"), null).setNeutralButton(T.t("Ändern"), (d, w) -> editMilk(s, "")).show();
    }

    /** Verbraucht den Beutel und trägt die Flasche ein. */
    private void feed(Stock s) {
        s.used = now();
        Event e = new Event();
        e.type = Event.BOTTLE;
        e.at = now();
        e.value = Math.max(1, Math.min(500, s.amount));
        e.text = Pantry.BREAST;
        a.store.events.add(e);
        a.logged(e, () -> s.used = 0);
        a.toast(T.t("Als Flasche eingetragen. Hat dein Baby weniger getrunken, ändere die Menge auf Heute."));
    }

    void editMilk(Stock old, String scanned) {
        part = 1;
        Stock last = Pantry.latest(all(), Stock.MILK, null);
        long[] at = {old == null ? now() : old.at};
        int[] place = {old == null ? Stock.FRIDGE : old.place};
        String[] code = {old == null ? scanned : old.code};
        LinearLayout box = padded();
        EditText ml = number(T.t("Menge in ml"), old != null ? old.amount : last != null ? last.amount : 0);
        box.addView(ml);
        TextView time = Ui.button(a, T.t("Abgepumpt {0}", a.stamp(at[0])), false, null);
        time.setOnClickListener(v -> a.pickTime(at[0], x -> {
            at[0] = x;
            time.setText(T.t("Abgepumpt {0}", a.stamp(x)));
        }));
        box.addView(time, Ui.full(a, 8));
        // Aufgetautes behält seinen Ort, sonst ließe es sich hier wieder "einfrieren".
        if (place[0] < Stock.THAWED) {
            box.addView(Ui.text(a, T.t("Wo steht sie jetzt?"), 14, Ui.DIM), Ui.full(a, 12));
            box.addView(Ui.grid(a, new String[] {T.t("Kühlschrank"), T.t("Gefriergerät"), T.t("Gefrierfach"), T.t("Zimmer")}, place[0], i -> place[0] = i), Ui.full(a, 6));
        }
        box.addView(codeButton(code), Ui.full(a, 12));
        PhotoField photo = new PhotoField(a, old);
        box.addView(photo.view, Ui.full(a, 8));
        AlertDialog dialog = dialog(old == null ? T.t("Abgepumpt") : T.t("Beutel ändern"), box, old);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double n = value(ml);
            Stock other = code[0].isEmpty() ? null : Pantry.bag(all(), code[0]);
            String problem = n < 1 || n > 1000 ? T.t("Bitte trage die Menge ein, 1 bis 1000 ml.") : at[0] > now() + SleepMath.MIN ? T.t("Die Zeit liegt in der Zukunft.")
                    : other != null && other != old ? T.t("Dieser Code klebt schon auf einem anderen Beutel im Vorrat.") : null;
            if (problem != null) {
                a.toast(problem);
                return;
            }
            Stock s = old == null ? new Stock() : old;
            // Neu eingetragene Milch kam gleich nach dem Abpumpen an ihren Platz.
            if (old == null || old.place != place[0]) s.moved = old == null ? at[0] : now();
            s.amount = n;
            s.at = at[0];
            s.place = place[0];
            s.code = code[0];
            if (old == null) all().add(s);
            finish(dialog, photo, s);
            a.askNotifications();
        });
    }

    // ---------------------------------------------------------------- Packungen

    private void editPack(int kind, Stock old, String scanned) {
        String[] code = {old == null ? scanned : old.code};
        LinearLayout box = padded();
        EditText title = a.field(kind == Stock.OTHER ? T.t("Zum Beispiel Feuchttücher") : T.t("Marke oder Größe (optional)"), old == null ? "" : old.title);
        box.addView(title);
        EditText amount = number(kind == Stock.FORMULA ? T.t("Gramm in der Packung") : T.t("Wie viele in der Packung?"), old == null ? 0 : old.amount);
        EditText per = number(T.t("Gramm Pulver je 100 ml"), old == null ? 0 : old.per);
        box.addView(amount, Ui.full(a, 6));
        String[] units = {"Stück", "Packung", "Glas", "ml", "Gramm"};
        int[] unit = {old == null ? 0 : Math.max(0, java.util.Arrays.asList(units).indexOf(old.unit))};
        if (kind == Stock.OTHER) box.addView(Ui.choice(a, units, unit[0], i -> unit[0] = i), Ui.full(a, 6));
        if (kind == Stock.FORMULA) {
            box.addView(per, Ui.full(a, 6));
            box.addView(Ui.text(a, T.t("Wie viel Pulver auf 100 ml kommt, steht auf der Packung."), 14, Ui.DIM), Ui.full(a, 4));
        }
        box.addView(codeButton(code), Ui.full(a, 10));
        PhotoField photo = new PhotoField(a, old);
        box.addView(photo.view, Ui.full(a, 8));
        AlertDialog dialog = dialog(old == null ? T.t("Neue Packung") : T.t("Packung ändern"), box, old);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String t = title.getText().toString().trim();
            double n = value(amount), g = kind == Stock.FORMULA ? value(per) : 0;
            String problem = kind == Stock.OTHER && t.isEmpty() ? T.t("Bitte schreib, was es ist.") : n <= 0 || n > 10000 ? T.t("Bitte trage ein, wie viel in der Packung ist.")
                    : kind == Stock.FORMULA && (g < 5 || g > 30) ? T.t("Bitte prüfe die Gramm je 100 ml. Üblich sind etwa 12 bis 16.") : null;
            if (problem != null) {
                a.toast(problem);
                return;
            }
            Stock s = old == null ? new Stock() : old;
            String before = s.title;
            if (kind == Stock.OTHER && old != null && !before.equals(t) && Pantry.products(all()).contains(t)) {
                a.toast(T.t("Diesen Namen gibt es schon im Inventar."));
                return;
            }
            s.kind = kind;
            s.title = t;
            s.amount = n;
            s.per = Math.max(0, g);
            s.unit = kind == Stock.OTHER ? units[unit[0]] : "";
            s.code = code[0];
            if (old == null) {
                s.at = now();
                s.moved = s.at;
                all().add(s);
            } else if (kind == Stock.OTHER) {
                // Alle Packungen desselben Produkts heißen gleich.
                for (Stock x : all()) if ((x.kind == Stock.OTHER || x.kind == Stock.USE && x.of == Stock.OTHER) && x.title.equals(before)) x.title = t;
            }
            finish(dialog, photo, s);
        });
    }

    // ---------------------------------------------------------------- Bausteine

    private void finish(AlertDialog dialog, PhotoField photo, Stock s) {
        dialog.dismiss();
        a.changed();
        photo.save(s);
        a.render();
    }

    private TextView codeButton(String[] code) {
        TextView b = Ui.button(a, "", false, null);
        Runnable show = () -> b.setText(code[0].isEmpty() ? T.t("Bar- oder QR-Code scannen") : T.t("Code: {0}", code[0].length() > 24 ? code[0].substring(0, 24) + "…" : code[0]));
        show.run();
        b.setOnClickListener(v -> a.scan(c -> {
            code[0] = c;
            show.run();
        }));
        return b;
    }

    private AlertDialog dialog(String title, LinearLayout box, Stock old) {
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(title).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            all().remove(old);
            a.changed();
        });
        return b.show();
    }

    private LinearLayout padded() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    private EditText number(String hint, double value) {
        EditText e = new EditText(a);
        e.setHint(T.t(hint));
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789,."));
        if (value > 0) e.setText(Event.number(value));
        return e;
    }

    /** -1, wenn keine Zahl darin steht. */
    private static double value(EditText e) {
        try {
            return Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
        } catch (NumberFormatException x) {
            return -1;
        }
    }
}
