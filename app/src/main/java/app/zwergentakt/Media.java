package app.zwergentakt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Fotos und Sprachnotizen. Sie liegen nur auf diesem Handy, je Kind in einem Ordner, benannt nach der Kennung des Eintrags. */
final class Media {
    private static final String[] KIND = {"photos", "voice"}, END = {".jpg", ".m4a"};
    /** Längste Seite in Pixeln. Auf Dokumenten muss auch Kleingedrucktes lesbar bleiben. */
    static final int SIDE = 1600, PAPER = 2600, BOOK = 2200;

    private Media() {}

    private static File folder(Context c, int child, boolean voice) {
        return new File(c.getFilesDir(), KIND[voice ? 1 : 0] + "/" + child);
    }

    /** Kennungen können aus einer fremden Datei stammen und dürfen den Ordner nicht verlassen. */
    private static String clean(String id) {
        return id.replaceAll("[^A-Za-z0-9-]", "_");
    }

    private static File file(Context c, int child, String id, boolean voice) {
        return new File(folder(c, child, voice), clean(id) + END[voice ? 1 : 0]);
    }

    static File photo(Context c, int child, Item i) {
        return file(c, child, i.id, false);
    }

    static File voice(Context c, int child, Item i) {
        return file(c, child, i.id, true);
    }

    static boolean has(File f) {
        return f.length() > 0;
    }

    /** Verschiebt eine fertige Aufnahme zum gespeicherten Eintrag. */
    static boolean keep(File from, File to) {
        to.getParentFile().mkdirs();
        return from.renameTo(to);
    }

    /** Platz für Dateien, die andere Apps kurz lesen oder schreiben dürfen. */
    static File shared(Context c, String name) {
        File d = new File(c.getCacheDir(), "shared");
        d.mkdirs();
        return new File(d, name);
    }

    static File temp(Context c, String end) throws IOException {
        return File.createTempFile("neu", end, c.getCacheDir());
    }

    /** Höchstens so groß wie nötig geladen. */
    static Bitmap load(File f, int side) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = sample(o, side);
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    private static int sample(BitmapFactory.Options o, int side) {
        int n = 1;
        while (Math.max(o.outWidth, o.outHeight) / (n * 2) >= side) n *= 2;
        return n;
    }

    /** Liest ein Foto richtig gedreht und verkleinert, ohne Ort und andere Zusatzdaten. */
    static Bitmap read(Context c, Uri u, int side) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = open(c, u)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        o.inSampleSize = sample(o, side);
        o.inJustDecodeBounds = false;
        o.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
        Bitmap b;
        try (InputStream in = open(c, u)) {
            b = BitmapFactory.decodeStream(in, null, o);
        }
        if (b == null) throw new IOException("Kein Bild");
        int turn = 0;
        try (InputStream in = open(c, u)) {
            int x = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            turn = x == 6 ? 90 : x == 3 ? 180 : x == 8 ? 270 : 0;
        } catch (IOException ignored) {
            // Nicht jedes Format hat diese Angabe.
        }
        float scale = Math.min(1, side / (float) Math.max(b.getWidth(), b.getHeight()));
        if (turn == 0 && scale == 1) return b;
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postRotate(turn);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    /** Aufnahmetag laut Kamera, sonst today. */
    static long taken(Context c, Uri u, long today) {
        try (InputStream in = open(c, u)) {
            ExifInterface x = new ExifInterface(in);
            String s = x.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL);
            return Album.taken(s == null ? x.getAttribute(ExifInterface.TAG_DATETIME) : s, today);
        } catch (IOException | RuntimeException e) {
            return today;
        }
    }

    private static InputStream open(Context c, Uri u) throws IOException {
        InputStream in = c.getContentResolver().openInputStream(u);
        if (in == null) throw new IOException("Kein Bild");
        return in;
    }

    /** Verkleinerte Kopie im eigenen Speicher. */
    static File copy(Context c, Uri u, int side) throws IOException {
        Bitmap b = read(c, u, side);
        File f = temp(c, ".jpg");
        try (OutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.JPEG, 85, out);
        }
        return f;
    }

    /** Räumt auf, was zu gelöschten Einträgen gehörte. */
    static void tidy(Context c, Store s) {
        Set<String> gone = new HashSet<>();
        for (String id : s.removed()) gone.add(clean(id));
        // Was im Papierkorb liegt, soll samt Foto zurückkommen können.
        for (String id : Trash.ids(c, s.id)) gone.remove(clean(id));
        for (int k = 0; k < 2; k++) {
            File[] all = folder(c, s.id, k == 1).listFiles();
            if (all != null) for (File f : all) if (gone.contains(f.getName().replaceAll("\\.[a-z0-9]+$", ""))) f.delete();
        }
        File[] old = c.getCacheDir().listFiles((d, name) -> name.startsWith("neu"));
        if (old != null) for (File f : old) if (f.lastModified() < System.currentTimeMillis() - SleepMath.DAY) f.delete();
    }

    static void forget(Context c, int child) {
        Trash.forget(c, child);
        for (int k = 0; k < 2; k++) {
            File d = folder(c, child, k == 1);
            File[] all = d.listFiles();
            if (all != null) for (File f : all) f.delete();
            d.delete();
        }
    }

    // ---------------------------------------------------------------- Sicherung als ZIP

    /** Was „Speichern“ im Album mitnimmt, mit dem Namen in der ZIP-Datei. */
    private static java.util.Map<String, File> files(Context c) {
        java.util.Map<String, File> l = new java.util.LinkedHashMap<>();
        List<Integer> folders = new ArrayList<>();
        for (int id : Children.ids(c)) folders.add(id);
        for (int id : Homes.ids(c)) folders.add(id);
        for (int id : folders) {
            // Wer hier nicht zu den Eltern gehört, sichert nur, was zu eigenen Einträgen gehört.
            java.util.Set<String> mine = Asks.free(c, id) ? null : new java.util.HashSet<>();
            if (mine != null) for (String x : Own.mine(new Store(c, id))) mine.add(clean(x));
            for (int k = 0; k < 2; k++) {
                File[] all = folder(c, id, k == 1).listFiles();
                if (all != null) for (File f : all) if (mine == null || mine.contains(f.getName().replaceFirst("\\.[^.]*$", ""))) l.put(KIND[k] + "/" + id + "/" + f.getName(), f);
            }
        }
        return l;
    }

    static boolean any(Context c) {
        return !files(c).isEmpty();
    }

    static int export(Context c, OutputStream target) throws IOException {
        java.util.Map<String, File> all = files(c);
        try (ZipOutputStream out = new ZipOutputStream(target)) {
            for (java.util.Map.Entry<String, File> e : all.entrySet()) {
                out.putNextEntry(new ZipEntry(e.getKey()));
                try (InputStream in = new FileInputStream(e.getValue())) {
                    pipe(in, out);
                }
                out.closeEntry();
            }
        }
        return all.size();
    }

    static int restore(Context c, InputStream source) throws IOException {
        int n = 0;
        try (ZipInputStream in = new ZipInputStream(source)) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                // Nur Namen, die wir selbst vergeben, sonst könnte eine Datei woanders landen.
                if (!e.getName().matches("(photos/\\d{1,7}/[A-Za-z0-9_-]+\\.jpg|voice/\\d{1,7}/[A-Za-z0-9_-]+\\.m4a)")) continue;
                File f = new File(c.getFilesDir(), e.getName());
                f.getParentFile().mkdirs();
                File part = temp(c, ".zip");
                try (OutputStream out = new FileOutputStream(part)) {
                    pipe(in, out);
                }
                if (part.renameTo(f)) n++;
            }
        }
        return n;
    }

    static void pipe(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }
}
