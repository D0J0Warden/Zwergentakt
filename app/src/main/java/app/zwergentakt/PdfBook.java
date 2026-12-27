package app.zwergentakt;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Schreibt ein PDF aus fertigen JPEG-Seiten. Das PdfDocument von Android legt Fotos unkomprimiert ab und hält alles im Speicher,
 * ein Buch mit vielen Bildern würde damit riesig. Hier geht jedes Bild sofort in die Datei.
 */
final class PdfBook {
    private final OutputStream out;
    private final List<Long> offsets = new ArrayList<>();
    private final List<Integer> pages = new ArrayList<>();
    private long at;

    PdfBook(OutputStream out) throws IOException {
        this.out = out;
        // 1 = Katalog, 2 = Seitenbaum, beide folgen am Ende.
        offsets.add(0L);
        offsets.add(0L);
        write("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n");
    }

    private void write(String s) throws IOException {
        write(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    private void write(byte[] b) throws IOException {
        out.write(b);
        at += b.length;
    }

    private int object() {
        offsets.add(at);
        return offsets.size();
    }

    /** Legt ein Bild ab, das danach auf Seiten stehen kann. */
    int image(byte[] jpeg, int width, int height) throws IOException {
        int n = object();
        write(n + " 0 obj\n<</Type/XObject/Subtype/Image/Width " + width + "/Height " + height + "/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode/Length " + jpeg.length + ">>\nstream\n");
        write(jpeg);
        write("\nendstream\nendobj\n");
        return n;
    }

    /** Eine Seite in Punkt mit gleich breiten Bildern nebeneinander. 0 lässt den Platz frei. */
    void page(float width, float height, int... images) throws IOException {
        StringBuilder draw = new StringBuilder(), names = new StringBuilder();
        float w = width / images.length;
        for (int i = 0; i < images.length; i++) {
            if (images[i] == 0) continue;
            draw.append(String.format(Locale.ROOT, "q %.3f 0 0 %.3f %.3f 0 cm /P%d Do Q\n", w, height, i * w, i));
            names.append("/P").append(i).append(' ').append(images[i]).append(" 0 R");
        }
        int content = object();
        write(content + " 0 obj\n<</Length " + draw.length() + ">>\nstream\n" + draw + "endstream\nendobj\n");
        int n = object();
        write(n + String.format(Locale.ROOT, " 0 obj\n<</Type/Page/Parent 2 0 R/MediaBox[0 0 %.3f %.3f]/Resources<</XObject<<%s>>>>/Contents %d 0 R>>\nendobj\n", width, height, names, content));
        pages.add(n);
    }

    void finish() throws IOException {
        offsets.set(0, at);
        write("1 0 obj\n<</Type/Catalog/Pages 2 0 R>>\nendobj\n");
        offsets.set(1, at);
        StringBuilder kids = new StringBuilder();
        for (int p : pages) kids.append(p).append(" 0 R ");
        write("2 0 obj\n<</Type/Pages/Count " + pages.size() + "/Kids[" + kids + "]>>\nendobj\n");
        long table = at;
        StringBuilder x = new StringBuilder("xref\n0 " + (offsets.size() + 1) + "\n0000000000 65535 f \n");
        for (long o : offsets) x.append(String.format(Locale.ROOT, "%010d 00000 n \n", o));
        write(x + "trailer\n<</Size " + (offsets.size() + 1) + "/Root 1 0 R>>\nstartxref\n" + table + "\n%%EOF\n");
        out.flush();
    }
}
