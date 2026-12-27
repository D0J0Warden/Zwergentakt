package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;

import com.google.zxing.common.BitMatrix;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Ein A4-Bogen mit 24 leeren Etiketten zu 70 mal 37 Millimeter, jedes mit eigenem QR-Code. */
final class Labels {
    private static final float MM = 72 / 25.4f;
    private static final int W = 595, H = 842;

    private Labels() {}

    static void write(OutputStream out) throws IOException {
        PdfDocument doc = new PdfDocument();
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, 1).create());
        Canvas c = page.getCanvas();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 24; i++) {
            float x = i % 3 * 70 * MM, y = (0.5f + i / 3 * 37) * MM;
            BitMatrix q = Codes.qr(Codes.create());
            // Jedes Feld überlappt minimal, sonst zeigen manche Drucker feine Linien.
            float s = 25 * MM / q.getWidth();
            p.setColor(0xFF000000);
            for (int a = 0; a < q.getWidth(); a++) for (int b = 0; b < q.getHeight(); b++) {
                if (q.get(a, b)) c.drawRect(x + 6 * MM + a * s, y + 6 * MM + b * s, x + 6 * MM + (a + 1.02f) * s, y + 6 * MM + (b + 1.02f) * s, p);
            }
            boolean rtl = T.rtl();
            float tx = x + (rtl ? 66 : 35) * MM;
            p.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(10);
            c.drawText(T.t("Muttermilch"), tx, y + 9 * MM, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(8);
            String[] lines = {T.t("Datum"), T.t("Uhrzeit"), T.t("Menge ml")};
            for (int k = 0; k < lines.length; k++) {
                float ly = y + (17 + k * 7) * MM;
                c.drawText(lines[k], tx, ly, p);
                c.drawRect(x + (rtl ? 35 : 48) * MM, ly + 1, x + (rtl ? 53 : 66) * MM, ly + 1.5f, p);
            }
        }
        doc.finishPage(page);
        doc.writeTo(out);
        doc.close();
    }

    /** Öffnet den Druckdialog, dort geht auch "Als PDF speichern". */
    static void print(Context c) {
        c.getSystemService(PrintManager.class).print(T.t("Zwergentakt Etiketten"), new PrintDocumentAdapter() {
            @Override
            public void onLayout(PrintAttributes before, PrintAttributes now, CancellationSignal stop, LayoutResultCallback done, Bundle extras) {
                done.onLayoutFinished(new PrintDocumentInfo.Builder("Zwergentakt Etiketten.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), before == null);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor target, CancellationSignal stop, WriteResultCallback done) {
                try (OutputStream out = new FileOutputStream(target.getFileDescriptor())) {
                    write(out);
                    done.onWriteFinished(new PageRange[] {PageRange.ALL_PAGES});
                } catch (IOException e) {
                    done.onWriteFailed(T.t("Die Etiketten konnten nicht erstellt werden."));
                }
            }
        }, new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build());
    }
}
