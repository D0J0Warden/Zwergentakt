package android.graphics;

import org.teavm.jso.JSObject;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import web.Js;
import web.Stage;

public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds;
        public int inSampleSize = 1, outWidth = -1, outHeight = -1;
        public ColorSpace inPreferredColorSpace;
        public Bitmap.Config inPreferredConfig;
    }

    public static Bitmap decodeFile(String path) {
        return decodeFile(path, null);
    }

    public static Bitmap decodeFile(String path, Options o) {
        try (InputStream in = new FileInputStream(path)) {
            return decodeStream(in, null, o);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeStream(InputStream in) {
        return decodeStream(in, null, null);
    }

    public static Bitmap decodeStream(InputStream in, Rect pad, Options o) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        } catch (IOException e) {
            return null;
        }
        return decode(out.toByteArray(), o == null ? new Options() : o);
    }

    public static Bitmap decodeByteArray(byte[] b, int from, int n) {
        return decode(java.util.Arrays.copyOfRange(b, from, from + n), new Options());
    }

    private static Bitmap decode(byte[] b, Options o) {
        int[] size = size(b);
        if (size != null && o.inJustDecodeBounds) {
            o.outWidth = size[0];
            o.outHeight = size[1];
            return null;
        }
        // Andere Formate kennt vielleicht der Browser, dann steht die Größe erst nach dem Laden fest.
        if (size == null && !Stage.inside()) return null;
        JSObject img = Js.make("img");
        Js.set(img, "src", Js.url(b, "image/jpeg"));
        if (Stage.inside()) {
            Bitmap.wait(img);
            size = new int[] {(int) Js.num(img, "naturalWidth"), (int) Js.num(img, "naturalHeight")};
            if (size[0] == 0) return null;
        }
        o.outWidth = size[0];
        o.outHeight = size[1];
        return o.inJustDecodeBounds ? null : Bitmap.photo(img, size[0], size[1], Math.max(1, o.inSampleSize));
    }

    /** Breite und Höhe aus dem Kopf von JPEG oder PNG. */
    private static int[] size(byte[] b) {
        if (b.length > 24 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return new int[] {at(b, 18), at(b, 22)};
        if (b.length < 4 || (b[0] & 255) != 0xFF || (b[1] & 255) != 0xD8) return null;
        for (int i = 2; i + 9 < b.length; ) {
            if ((b[i] & 255) != 0xFF) return null;
            int m = b[i + 1] & 255;
            if (m == 0xFF) {
                i++;
                continue;
            }
            if (m >= 0xC0 && m <= 0xCF && m != 0xC4 && m != 0xC8 && m != 0xCC) return new int[] {at(b, i + 7), at(b, i + 5)};
            i += 2 + at(b, i + 2);
        }
        return null;
    }

    private static int at(byte[] b, int i) {
        return (b[i] & 255) << 8 | b[i + 1] & 255;
    }
}
