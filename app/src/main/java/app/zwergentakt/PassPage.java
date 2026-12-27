package app.zwergentakt;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Impfausweis: Seiten fotografieren, Vorschläge prüfen, Impfungen mit Charge aufbewahren. */
final class PassPage {
    private final MainActivity a;
    /** Noch nicht gespeichert: das neue Foto und was darauf erkannt wurde. */
    private File fresh;
    private List<PassReader.Found> found;
    private boolean reading;

    PassPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        a.life.head(page, "Impfausweis", T.t("Fotografiere eine Seite, die App schlägt Impfstoff, Charge und Datum vor. Das Lesen passiert nur auf diesem Handy. Der gelbe Ausweis bleibt das gültige Dokument."));
        if (!a.store.hasBirthDay) {
            page.addView(Ui.button(a, T.t("Geburtstag eintragen"), true, v -> a.editProfile()), Ui.full(a, 16));
            return;
        }
        if (reading) {
            page.addView(PhotoField.image(a, fresh, 220, () -> {}), Ui.full(a, 16));
            page.addView(Ui.text(a, T.t("Das Foto wird gelesen. Das kann ein paar Sekunden dauern."), 16, Ui.TEXT), Ui.full(a, 12));
            return;
        }
        if (found != null) {
            check(page);
            return;
        }
        page.addView(Ui.button(a, T.t("Impfausweis fotografieren"), true, v -> a.photo(Media.PAPER, this::read)), Ui.full(a, 16));
        page.addView(Ui.button(a, T.t("Impfung von Hand eintragen"), false, v -> edit(new PassReader.Found(), null, true)), Ui.full(a, 8));
        a.life.hint(page, T.t("Am besten gerade von oben, bei Tageslicht und ohne Schatten. Gedruckte Aufkleber liest die App gut, Handschrift und Stempel oft nicht."));

        List<Thing> shots = Life.of(a.store.things, Thing.SHOT), pages = Life.of(a.store.things, Thing.PASS);
        shots.sort((x, y) -> Long.compare(y.at, x.at));
        if (!shots.isEmpty()) page.addView(Ui.title(a, T.t("Gespeicherte Impfungen")));
        for (Thing t : shots) a.life.line(page, name(t.title), detail(t), day(t.at), () -> edit(of(t), t, false));

        pages.sort((x, y) -> Long.compare(y.at, x.at));
        if (!pages.isEmpty()) page.addView(Ui.title(a, T.t("Fotos vom Ausweis")));
        for (Thing t : pages) {
            File f = Media.photo(a, a.store.id, t);
            if (!Media.has(f)) {
                a.life.line(page, T.t("Impfausweis"), T.t("Das Bild liegt auf einem anderen Handy."), day(t.at), () -> a.life.remove(t, T.t("Foto")));
                continue;
            }
            page.addView(PhotoField.image(a, f, 140, () -> PhotoField.show(a, f)), Ui.full(a, 8));
            LinearLayout row = Ui.row(a);
            row.addView(Ui.button(a, T.t("Noch einmal lesen"), false, v -> again(f)), Ui.share(a, 0));
            row.addView(Ui.button(a, T.t("Foto löschen"), false, v -> a.life.remove(t, T.t("Foto"))), Ui.share(a, 8));
            page.addView(row, Ui.full(a, 6));
        }
        if (!pages.isEmpty()) a.life.hint(page, T.t("Die Bilder bleiben auf diesem Handy und fehlen in der normalen Sicherung. Im Album lassen sie sich als ZIP sichern."));
    }

    // ---------------------------------------------------------------- Lesen

    /** Die Seite ist schon gespeichert, gelesen wird eine Kopie. */
    private void again(File f) {
        try {
            File copy = Media.temp(a, ".jpg");
            java.nio.file.Files.copy(f.toPath(), copy.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            kept = true;
            start(copy);
        } catch (IOException e) {
            a.toast(T.t("Das Foto konnte nicht gelesen werden."));
        }
    }

    /** Das Foto liegt schon bei den Seiten und wird nicht noch einmal abgelegt. */
    private boolean kept;

    private void read(File f) {
        kept = false;
        start(f);
    }

    private void start(File f) {
        fresh = f;
        reading = true;
        a.render();
        int child = a.store.id;
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay), today = LocalDate.now(a.zone);
        new Thread(() -> {
            List<PassReader.Found> l = null;
            try {
                l = scan(f, birth, today);
            } catch (IOException | RuntimeException | OutOfMemoryError | UnsatisfiedLinkError ignored) {
                // Dann bleibt das Foto, und die Impfungen werden angetippt.
            }
            List<PassReader.Found> done = l;
            a.runOnUiThread(() -> {
                if (a.isDestroyed() || fresh != f) return;
                reading = false;
                // Inzwischen kann ein anderes Kind geöffnet sein.
                if (a.store.id != child) {
                    clear();
                    a.render();
                    return;
                }
                found = done == null ? new ArrayList<>() : done;
                assign();
                a.render();
                if (found.isEmpty()) a.toast(T.t("Nichts sicher erkannt. Trage die Impfungen neben dem Foto ein."));
            });
        }).start();
    }

    private List<PassReader.Found> scan(File f, LocalDate birth, LocalDate today) throws IOException {
        ByteArrayOutputStream model = new ByteArrayOutputStream();
        try (InputStream in = a.getAssets().open("ocr/deu.traineddata")) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) model.write(b, 0, n);
        }
        Bitmap b = Media.load(f, Media.PAPER);
        if (b == null) throw new IOException("Bild");
        // Der Ausweis liegt auf Fotos oft quer.
        for (int turn : new int[] {0, 90, 270, 180}) {
            Bitmap t = b;
            if (turn != 0) {
                Matrix m = new Matrix();
                m.setRotate(turn);
                t = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            }
            byte[] gray = gray(t);
            List<PassReader.Found> l = words(model.toByteArray(), gray, t, Ocr.SPARSE, birth, today);
            if (l.isEmpty()) continue;
            PassReader.compare(l, words(model.toByteArray(), gray, t, Ocr.BLOCKS, birth, today));
            return l;
        }
        return new ArrayList<>();
    }

    private static List<PassReader.Found> words(byte[] model, byte[] gray, Bitmap b, int mode, LocalDate birth, LocalDate today) throws IOException {
        byte[] raw = Ocr.read(model, gray, b.getWidth(), b.getHeight(), mode);
        if (raw == null) throw new IOException("Texterkennung");
        return PassReader.find(PassReader.lines(raw), birth, today);
    }

    private static byte[] gray(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        byte[] g = new byte[w * h];
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) g[y * w + x] = (byte) (((row[x] >> 16 & 255) * 77 + (row[x] >> 8 & 255) * 150 + (row[x] & 255) * 29) >> 8);
        }
        return g;
    }

    // ---------------------------------------------------------------- Prüfen

    private void check(LinearLayout page) {
        File f = fresh;
        page.addView(PhotoField.image(a, f, 220, () -> PhotoField.show(a, f)), Ui.full(a, 16));
        page.addView(Ui.title(a, T.t("Bitte mit dem Foto vergleichen")));
        a.life.hint(page, found.isEmpty() ? T.t("Nichts sicher erkannt. Trage die Impfungen neben dem Foto ein.") : T.t("Tippe das Foto an, um es groß zu sehen, und eine Impfung, um sie zu ändern oder zu entfernen."));
        for (PassReader.Found x : found) {
            String state = x.day == null ? T.t("Datum fehlt") : x.unsure ? T.t("Prüfen") : "";
            Thing t = thing(x);
            a.life.line(page, name(t.title), (x.day == null ? "" : day(x.day.toEpochDay()) + "\n") + detail(t), state, () -> edit(x, null, false));
        }
        page.addView(Ui.button(a, T.t("Weitere Impfung eintragen"), false, v -> edit(new PassReader.Found(), null, true)), Ui.full(a, 8));
        page.addView(Ui.button(a, found.isEmpty() ? T.t("Nur das Foto speichern") : T.t("Alles stimmt, speichern"), true, v -> save()), Ui.full(a, 16));
        page.addView(Ui.button(a, T.t("Verwerfen"), false, v -> {
            clear();
            a.render();
        }), Ui.full(a, 8));
    }

    private void clear() {
        if (fresh != null) fresh.delete();
        fresh = null;
        found = null;
        reading = false;
    }

    private void assign() {
        PassReader.assign(found, Vaccines.of(a.store.settings), Life.of(a.store.things, Thing.SHOT));
    }

    private void save() {
        for (PassReader.Found x : found) {
            if (x.day != null) continue;
            a.toast(T.t("Bei {0} fehlt noch das Datum.", name(thing(x).title)));
            return;
        }
        for (PassReader.Found x : found) {
            Thing t = thing(x);
            // Dieselbe Seite zweimal fotografiert: nichts doppelt ablegen.
            boolean known = false;
            for (Thing o : Life.of(a.store.things, Thing.SHOT)) known |= o.at == t.at && o.title.equals(t.title) && o.text.equalsIgnoreCase(t.text);
            if (known) continue;
            a.store.things.add(t);
            tick(t.title);
        }
        if (!kept) {
            Thing p = a.life.make(Thing.PASS, "");
            p.at = LocalDate.now(a.zone).toEpochDay();
            a.store.things.add(p);
            // Beim Speichern bekommt der Eintrag seine Kennung, danach heißt das Bild.
            a.store.save();
            if (!Media.keep(fresh, Media.photo(a, a.store.id, p))) a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
        }
        clear();
        a.changed();
    }

    /** Hakt die Impfung im Kalender ab, wenn sie vollständig ist. */
    private void tick(String key) {
        if (key.startsWith("I-") && PassReader.complete(key, Life.of(a.store.things, Thing.SHOT))) a.store.checkups.add(key);
    }

    /**
     * @param old gespeicherte Impfung oder null
     * @param add steht noch nicht in der Liste
     */
    private void edit(PassReader.Found x, Thing old, boolean add) {
        LinearLayout box = a.life.form();
        if (found != null && fresh != null) {
            File f = fresh;
            box.addView(PhotoField.image(a, f, 120, () -> PhotoField.show(a, f)));
        }
        String[] title = {x.key.isEmpty() ? x.kind : x.key};
        long[] at = {x.day == null ? SleepMath.NO_DAY : x.day.toEpochDay()};
        TextView what = Ui.button(a, title[0].isEmpty() ? T.t("Welche Impfung?") : name(title[0]), false, null);
        TextView when = Ui.button(a, x.day == null ? T.t("Datum wählen") : day(at[0]), false, null);
        EditText product = a.field(T.t("Impfstoff, zum Beispiel laut Aufkleber"), x.product), charge = a.field(T.t("Charge (Ch.-B. oder Lot)"), x.charge);
        what.setOnClickListener(v -> choose(k -> {
            title[0] = k;
            what.setText(name(k));
        }));
        when.setOnClickListener(v -> a.pickDay(at[0], System.currentTimeMillis(), d -> {
            at[0] = d;
            when.setText(day(d));
        }, null));
        box.addView(what, Ui.full(a, 8));
        box.addView(when, Ui.full(a, 8));
        box.addView(product, Ui.full(a, 8));
        box.addView(charge, Ui.full(a, 8));
        a.life.show(T.t("Impfung"), box, () -> {
            String p = LifePage.get(product);
            if (title[0].isEmpty() && p.isEmpty()) {
                a.toast(T.t("Bitte wähle, welche Impfung es war."));
                return;
            }
            x.checked = true;
            x.chosen |= !title[0].equals(x.key.isEmpty() ? x.kind : x.key);
            x.key = title[0].startsWith("I-") ? title[0] : "";
            x.kind = x.key.isEmpty() ? title[0].isEmpty() ? p : title[0] : PassReader.kind(p);
            x.product = p;
            x.charge = LifePage.get(charge);
            x.day = at[0] == SleepMath.NO_DAY ? null : LocalDate.ofEpochDay(at[0]);
            x.unsure = false;
            if (found != null) {
                if (add) found.add(x);
                assign();
                a.render();
                return;
            }
            if (x.day == null) {
                a.toast(T.t("Bei {0} fehlt noch das Datum.", name(thing(x).title)));
                return;
            }
            Thing t = thing(x);
            String before = old == null ? "" : old.title;
            if (old == null) a.store.things.add(t);
            else {
                old.title = t.title;
                old.text = t.text;
                old.log = t.log;
                old.at = t.at;
                Life.put(a.store, old);
                if (!before.equals(t.title)) a.store.checkups.remove(before);
            }
            tick(t.title);
            a.changed();
        }, add ? null : () -> {
            if (found != null) {
                found.remove(x);
                assign();
                a.render();
            } else a.life.remove(old, name(old.title));
        });
    }

    private void choose(java.util.function.Consumer<String> done) {
        List<String> keys = new ArrayList<>(), names = new ArrayList<>();
        for (Vaccines.Dose d : Vaccines.of(a.store.settings)) {
            keys.add(d.key);
            names.add(T.t(d.name));
        }
        for (String s : PassReader.OTHER) {
            keys.add(s);
            names.add(T.t(s));
        }
        new AlertDialog.Builder(a).setTitle(T.t("Welche Impfung?")).setItems(names.toArray(new String[0]), (d, i) -> done.accept(keys.get(i))).show();
    }

    // ---------------------------------------------------------------- Text

    private Thing thing(PassReader.Found x) {
        // Teile von Kombinationen haben interne Namen, die niemand sehen soll.
        String free = PassReader.series(x.kind) != null || x.kind.isEmpty() ? "Andere Impfung" : x.kind;
        Thing t = a.life.make(Thing.SHOT, x.key.isEmpty() ? free : x.key);
        t.text = x.product;
        t.log = x.charge;
        t.at = x.day == null ? 0 : x.day.toEpochDay();
        return t;
    }

    private static PassReader.Found of(Thing t) {
        PassReader.Found x = new PassReader.Found();
        if (t.title.startsWith("I-")) x.key = t.title;
        else x.kind = t.title;
        x.product = t.text;
        x.charge = t.log;
        x.day = LocalDate.ofEpochDay(t.at);
        return x;
    }

    private String name(String title) {
        for (Vaccines.Dose d : Vaccines.of(a.store.settings)) if (d.key.equals(title)) return T.t(d.name);
        // Etwa die Zusatzdosis, nachdem der errechnete Termin geändert wurde.
        return title.startsWith("I-") ? T.t("Andere Impfung") : T.t(title);
    }

    private static String detail(Thing t) {
        String s = t.text;
        if (!t.log.isEmpty()) s += (s.isEmpty() ? "" : "\n") + T.t("Charge {0}", t.log);
        return s;
    }

    private static String day(long d) {
        return LocalDate.ofEpochDay(d).format(MorePage.DATE);
    }

    /** Was zu dieser Dosis gespeichert ist, für den Impfkalender. */
    static String known(Store s, String key) {
        List<String> l = new ArrayList<>();
        for (Thing t : Life.of(s.things, Thing.SHOT)) if (t.title.equals(key)) l.add(day(t.at) + (t.text.isEmpty() ? "" : ", " + t.text) + (t.log.isEmpty() ? "" : ", " + T.t("Charge {0}", t.log)));
        return String.join("\n", l);
    }
}
