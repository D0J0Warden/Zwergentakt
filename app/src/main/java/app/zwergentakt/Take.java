package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** „Teilen“ aus anderen Apps: Text, Bilder und PDF werden Termin, Hausaufgabe, Dokument und mehr. Links zu Musik gehen wie bisher in die Musikliste. */
final class Take {
    private static final int LONGEST = 5000;

    private Take() {}

    /** true, wenn etwas zu tun war. */
    static boolean from(MainActivity a, Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return false;
        String type = i.getType() == null ? "" : i.getType();
        String text = i.getStringExtra(Intent.EXTRA_TEXT), subject = i.getStringExtra(Intent.EXTRA_SUBJECT);
        Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        boolean file = type.startsWith("image/") || type.equals("application/pdf");
        if (!file && (YouTube.parse(text) != null || MusicLink.parse(text) != null)) return false;
        if (Switches.off(a, Switches.TAKE)) {
            a.toast(T.t("Das Annehmen aus anderen Apps ist gerade abgeschaltet."));
            return true;
        }
        if (file) {
            // Nur fremde Inhalte über einen Anbieter, nie Dateien aus dem eigenen geschützten Bereich.
            if (u == null || !"content".equals(u.getScheme()) || u.getAuthority() == null || u.getAuthority().startsWith(a.getPackageName())) {
                a.toast(T.t("Das Foto konnte nicht gelesen werden."));
                return true;
            }
            Consumer<File> then = f -> child(a, () -> choose(a, "", f));
            if (type.startsWith("image/")) load(a, u, -1, then);
            else pdf(a, u, then);
            return true;
        }
        String all = ((subject == null || subject.trim().isEmpty() || text != null && text.contains(subject) ? "" : subject.trim() + "\n") + (text == null ? "" : text.trim())).trim();
        if (all.isEmpty()) return true;
        String cut = all.length() > LONGEST ? all.substring(0, LONGEST) : all;
        child(a, () -> choose(a, cut, null));
        return true;
    }

    /** Ob sich hier PDF öffnen lassen. Im Browser geht das nicht. */
    static boolean pdfs() {
        return true;
    }

    /** Eine Seite eines PDF als Bild. Bei mehreren fragt die App, welche. */
    static void pdf(MainActivity a, Uri u, Consumer<File> done) {
        new Thread(() -> {
            int n = 0;
            try {
                n = pages(a, u);
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                // Dazu gehört auch ein PDF mit Passwort. Die Meldung kommt beim Laden.
            }
            int all = n;
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                if (all < 2) {
                    load(a, u, 0, done);
                    return;
                }
                String[] names = new String[Math.min(all, 40)];
                for (int i = 0; i < names.length; i++) names[i] = T.t("Seite {0}", i + 1);
                new Popup(a).setTitle(T.t("Welche Seite?")).setItems(names, (d, i) -> load(a, u, i, done)).setNegativeButton(T.t("Abbrechen"), null).show();
            });
        }).start();
    }

    /** page = Seite eines PDF ab 0, -1 = ein Bild. */
    private static void load(MainActivity a, Uri u, int page, Consumer<File> done) {
        new Thread(() -> {
            File f = null;
            try {
                if (page < 0) f = Media.copy(a, u, Media.PAPER);
                else {
                    File out = Media.temp(a, ".jpg");
                    page(a, u, page, out);
                    f = out;
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                // Dazu gehört auch ein PDF mit Passwort.
            }
            File got = f;
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                if (got == null || !Media.has(got)) a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
                else done.accept(got);
            });
        }).start();
    }

    private static int pages(MainActivity a, Uri u) throws IOException {
        try (ParcelFileDescriptor d = a.getContentResolver().openFileDescriptor(u, "r")) {
            if (d == null) throw new IOException("PDF");
            try (PdfRenderer r = new PdfRenderer(d)) {
                return r.getPageCount();
            }
        }
    }

    private static void page(MainActivity a, Uri u, int page, File to) throws IOException {
        try (ParcelFileDescriptor d = a.getContentResolver().openFileDescriptor(u, "r")) {
            if (d == null) throw new IOException("PDF");
            try (PdfRenderer r = new PdfRenderer(d); PdfRenderer.Page p = r.openPage(page); OutputStream out = new FileOutputStream(to)) {
                double by = Media.PAPER / (double) Math.max(p.getWidth(), p.getHeight());
                Bitmap b = Bitmap.createBitmap(Math.max(1, (int) (p.getWidth() * by)), Math.max(1, (int) (p.getHeight() * by)), Bitmap.Config.ARGB_8888);
                b.eraseColor(0xFFFFFFFF);
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
                b.compress(Bitmap.CompressFormat.JPEG, 85, out);
            }
        }
    }

    /** Bei mehreren Kindern zuerst fragen, für wen. */
    static void child(MainActivity a, Runnable then) {
        int[] ids = Children.ids(a);
        if (ids.length < 2) {
            then.run();
            return;
        }
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) names[i] = Children.name(a, ids[i]);
        new Popup(a).setTitle(T.t("Für welches Kind?")).setItems(names, (d, i) -> {
            if (ids[i] != a.store.id) a.choose(ids[i]);
            then.run();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static void choose(MainActivity a, String text, File f) {
        choose(a, text, f, () -> {}, () -> {});
    }

    /** picked läuft vor dem gewählten Weg, back beim Abbrechen. */
    static void choose(MainActivity a, String text, File f, Runnable picked, Runnable back) {
        List<String> names = new ArrayList<>();
        List<Runnable> go = new ArrayList<>();
        Store s = a.store;
        if (f != null && s.can(Thing.PAPER)) add(names, go, "Foto oder Dokument bei Kita ablegen", () -> page(a, MainActivity.DAYCARE, () -> a.life.paper(null, f)));
        if (f == null || Scan.here(a)) {
            if (s.can(Rights.DATES)) add(names, go, "Termin", () -> page(a, MainActivity.CHECKUPS, () -> Capture.open(a, Capture.VISIT, text, f)));
            if (s.can(Thing.TASK)) add(names, go, "Hausaufgaben", () -> page(a, MainActivity.TASKS, () -> Capture.open(a, Split.TASK, text, f)));
            if (s.can(Rights.EXAMS)) add(names, go, "Klassenarbeiten und Prüfungen", () -> page(a, MainActivity.EXAMS, () -> Capture.open(a, Split.EXAM, text, f)));
            if (s.role == Role.PARENT) add(names, go, "Elternabend", () -> page(a, MainActivity.EVENINGS, () -> Capture.open(a, Split.DATE, text, f)));
            if (s.role == Role.PARENT) add(names, go, "Frist, bis wann etwas zu erledigen ist", () -> page(a, MainActivity.EVENINGS, () -> Capture.open(a, Split.DUE, text, f)));
            if (s.can(Thing.MEAL)) add(names, go, "Speiseplan", () -> page(a, MainActivity.MEALS, () -> Capture.open(a, Split.MEAL, text, f)));
            if (s.can(Thing.SCHOOL)) add(names, go, "Stundenplan", () -> page(a, MainActivity.SCHOOL, () -> Capture.open(a, Split.SCHOOL, text, f)));
            if (s.can(Thing.CLOSED)) add(names, go, "Schließtage", () -> page(a, MainActivity.DAYCARE, () -> Capture.open(a, Split.CLOSED, text, f)));
        }
        if (f == null && s.can(Rights.NOTE)) add(names, go, "Notiz im Tagebuch", () -> page(a, MainActivity.DIARY, () -> Capture.open(a, Split.NOTE, text, null)));
        // Aus einem Foto liest die App nur Texte mit Tagen, Listen kommen aus Nachrichten und Aufnahmen.
        if (f == null) {
            Store home = a.team.store(Homes.current(a));
            if (home.can(Thing.SHOP) && a.team.opens(MainActivity.SHOP)) add(names, go, Shopping.NAME, () -> page(a, MainActivity.SHOP, () -> a.team.goods(text)));
            if (home.can(Rights.DINNER) && a.team.opens(MainActivity.DINNER)) add(names, go, "Rezept (Beta)", () -> page(a, MainActivity.DINNER, () -> recipe(a, home, text)));
            if (s.can(Thing.HABIT)) add(names, go, "To-do-Liste", () -> page(a, MainActivity.HABITS, () -> a.life.habit(null, String.join("\n", Say.things(text, T.lang)))));
            if (home.can(Thing.JOB) && a.team.opens(MainActivity.JOBS)) add(names, go, "Aufgabenverteilung", () -> page(a, MainActivity.JOBS, () -> a.team.job(null, String.join("\n", Say.things(text, T.lang)))));
        }
        if (names.isEmpty()) {
            a.toast(T.t("Das können in eurer Familie nur Eltern ändern."));
            back.run();
            return;
        }
        new Popup(a).setTitle(T.t("Was soll daraus werden?")).setItems(names.toArray(new String[0]), (d, i) -> {
            picked.run();
            go.get(i).run();
        }).setNegativeButton(T.t("Abbrechen"), (d, w) -> back.run()).setOnCancelListener(d -> back.run()).show();
    }

    /** Ein geteilter Link kommt ins Feld für die Seite, ein ganzer Text in das darunter. */
    private static void recipe(MainActivity a, Store home, String text) {
        String link = WebRecipe.link(text);
        WebRecipe r = WebRecipe.text(text, link);
        a.dinner.web(home, link, link.isEmpty() || r.goods.size() > 1 ? text : "");
    }

    private static void add(List<String> names, List<Runnable> go, String name, Runnable r) {
        names.add(T.t(name));
        go.add(r);
    }

    /** Was die Elternsperre schützt, bleibt auch auf diesem Weg geschützt. */
    private static void page(MainActivity a, int tab, Runnable then) {
        ParentLock.guard(a, ParentLock.area(tab), () -> {
            a.open(tab);
            then.run();
        });
    }
}
