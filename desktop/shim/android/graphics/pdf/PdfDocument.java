package android.graphics.pdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Jede Seite wird als Bild mit 220 Punkten je Zoll gespeichert. Der Text ist darin nicht markierbar. */
public class PdfDocument {
    private static final float DENSE = 220 / 72f;
    private final List<Page> pages = new ArrayList<>();

    public static final class PageInfo {
        final int width, height;

        private PageInfo(int w, int h) {
            width = w;
            height = h;
        }

        public static final class Builder {
            private final PageInfo p;

            public Builder(int w, int h, int number) {
                p = new PageInfo(w, h);
            }

            public PageInfo create() {
                return p;
            }
        }
    }

    public static final class Page {
        final PageInfo info;
        private Bitmap b;
        private Canvas c;
        byte[] jpeg;

        private Page(PageInfo i) {
            info = i;
            b = Bitmap.createBitmap(Math.round(i.width * DENSE), Math.round(i.height * DENSE), Bitmap.Config.ARGB_8888);
            c = new Canvas(b);
            c.drawColor(0xFFFFFFFF);
            c.scale(DENSE, DENSE);
        }

        public Canvas getCanvas() {
            return c;
        }
    }

    public Page startPage(PageInfo i) {
        return new Page(i);
    }

    public void finishPage(Page p) {
        p.jpeg = p.b.encoded(true, 90);
        p.b = null;
        p.c = null;
        pages.add(p);
    }

    public List<PageInfo> getPages() {
        List<PageInfo> l = new ArrayList<>();
        for (Page p : pages) l.add(p.info);
        return l;
    }

    public void writeTo(OutputStream to) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> starts = new ArrayList<>();
        text(out, "%PDF-1.4\n");
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(3 + i * 3).append(" 0 R ");
        object(out, starts, "<</Type/Catalog/Pages 2 0 R>>");
        object(out, starts, "<</Type/Pages/Count " + pages.size() + "/Kids[" + kids + "]>>");
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            int n = 3 + i * 3, w = p.info.width, h = p.info.height;
            object(out, starts, "<</Type/Page/Parent 2 0 R/MediaBox[0 0 " + w + " " + h + "]/Resources<</XObject<</I " + (n + 2) + " 0 R>>>>/Contents " + (n + 1) + " 0 R>>");
            stream(out, starts, "", ("q " + w + " 0 0 " + h + " 0 0 cm /I Do Q").getBytes("ISO-8859-1"));
            stream(out, starts, "/Type/XObject/Subtype/Image/Width " + Math.round(w * DENSE) + "/Height " + Math.round(h * DENSE) + "/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode", p.jpeg);
        }
        int at = out.size();
        StringBuilder s = new StringBuilder("xref\n0 " + (starts.size() + 1) + "\n0000000000 65535 f \n");
        for (int x : starts) {
            String t = "000000000" + x;
            s.append(t.substring(t.length() - 10)).append(" 00000 n \n");
        }
        text(out, s + "trailer<</Size " + (starts.size() + 1) + "/Root 1 0 R>>\nstartxref\n" + at + "\n%%EOF\n");
        to.write(out.toByteArray());
    }

    private static void text(OutputStream out, String s) throws IOException {
        out.write(s.getBytes("ISO-8859-1"));
    }

    private static void object(ByteArrayOutputStream out, List<Integer> starts, String s) throws IOException {
        starts.add(out.size());
        text(out, starts.size() + " 0 obj" + s + "endobj\n");
    }

    private static void stream(ByteArrayOutputStream out, List<Integer> starts, String head, byte[] data) throws IOException {
        starts.add(out.size());
        text(out, starts.size() + " 0 obj<<" + head + "/Length " + data.length + ">>stream\n");
        out.write(data);
        text(out, "\nendstream endobj\n");
    }

    public void close() {}
}
