package app.zwergentakt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Liest Text aus einem Foto, mit Ocr ganz auf dem Handy. Dafür geht nichts ins Internet, und es rechnet kein KI-Dienst mit. */
final class Scan {
    private Scan() {}

    static boolean here(Context c) {
        return !Switches.off(c, Switches.SCAN);
    }

    static byte[] model(Context c) throws IOException {
        ByteArrayOutputStream model = new ByteArrayOutputStream();
        try (InputStream in = c.getAssets().open("ocr/deu.traineddata")) {
            Media.pipe(in, model);
        }
        return model.toByteArray();
    }

    static Bitmap turned(Bitmap b, int turn) {
        if (turn == 0) return b;
        Matrix m = new Matrix();
        m.setRotate(turn);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    static byte[] gray(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        byte[] g = new byte[w * h];
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) g[y * w + x] = (byte) (((row[x] >> 16 & 255) * 77 + (row[x] >> 8 & 255) * 150 + (row[x] & 255) * 29) >> 8);
        }
        return g;
    }

    static List<PassReader.Line> lines(byte[] model, byte[] gray, Bitmap b, int mode) throws IOException {
        return PassReader.lines(raw(model, gray, b.getWidth(), b.getHeight(), mode));
    }

    private static byte[] raw(byte[] model, byte[] gray, int w, int h, int mode) throws IOException {
        byte[] raw = Ocr.read(model, gray, w, h, mode);
        if (raw == null) throw new IOException("Texterkennung");
        return raw;
    }

    private static List<PassReader.Line> lines(byte[] model, Sheet s, int mode) throws IOException {
        return PassReader.lines(raw(model, s.gray, s.w, s.h, mode), s);
    }

    /** Wie viel sich nach richtigen Wörtern anhört. Auf der Seite liegende Fotos ergeben nur Bruchstücke. */
    private static int words(List<PassReader.Line> l) {
        int n = 0;
        for (PassReader.Line x : l) for (String w : x.text.split("\\s+")) if (w.matches("\\p{Lu}?\\p{Ll}{3,}[.,:;!?]?")) n++;
        return n;
    }

    /** done läuft auf dem Hauptthread und bekommt den Text, leer = nichts erkannt, null = Fehler. */
    static void read(MainActivity a, File f, int kind, Consumer<String> done) {
        new Thread(() -> {
            String text = null;
            try {
                byte[] model = model(a);
                Bitmap b = Media.load(f, Media.PAPER);
                if (b == null) throw new IOException("Bild");
                boolean plan = kind == Split.MEAL || kind == Split.SCHOOL;
                List<PassReader.Line> best = new ArrayList<>();
                Sheet sheet = null;
                for (int turn : new int[] {0, 90, 270, 180}) {
                    Bitmap t = turned(b, turn);
                    Sheet now = new Sheet(gray(t), t.getWidth(), t.getHeight());
                    // Auf Bildschirmfotos ist die Schrift einer ganzen Tabelle oft winzig.
                    if (plan) now = now.near();
                    now.unrule();
                    List<PassReader.Line> l = lines(model, now, Ocr.BLOCKS);
                    if (sheet == null || words(l) > words(best)) {
                        best = l;
                        sheet = now;
                    }
                    if (words(best) >= 8) break;
                }
                // In Tabellen findet die Suche nach einzelnen Wörtern oft mehr.
                List<PassReader.Line> other = plan ? lines(model, sheet, Ocr.SPARSE) : null;
                if (kind == Split.MEAL) text = Meals.best(best, other, sheet, LocalDate.now(a.zone));
                if (text == null) {
                    text = Split.table(best);
                    String more = plan ? Split.table(other) : "";
                    if (Split.days(more) > Split.days(text)) text = more;
                    if (kind == Split.MEAL) text = Meals.titled(text, best, LocalDate.now(a.zone));
                }
            } catch (IOException | RuntimeException | OutOfMemoryError | UnsatisfiedLinkError e) {
                // Dann bleibt das Eintippen.
            }
            String got = text;
            a.runOnUiThread(() -> {
                if (!a.isDestroyed()) done.accept(got);
            });
        }).start();
    }
}
