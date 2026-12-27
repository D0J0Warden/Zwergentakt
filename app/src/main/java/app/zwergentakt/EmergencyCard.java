package app.zwergentakt;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.List;

/** Notfallkarte und Kita-Karte zum Teilen: als PDF im Format A4 mit Karten zum Ausschneiden oder als Bild im Format einer Scheckkarte. */
final class EmergencyCard {
    /** Eine Angabe. front = steht auf der Vorderseite der Scheckkarte. */
    static final class Line {
        final String name, text;
        final boolean front;

        Line(String name, String text, boolean front) {
            this.name = name;
            this.text = text;
            this.front = front;
        }
    }

    /** Scheckkarte nach ISO 7810: 85,6 x 54 mm, hier in Zehntelmillimetern. */
    private static final int W = 856, H = 540, EDGE = 36, BAND = 96, FOOT = 34;
    private static final int INK = 0xFF1B2433, GREY = 0xFF5B6678, RED = 0xFFC62F2F, CUT = 0xFFB4BCC8, GREEN = 0xFF17705F;
    /** A4 in Punkt. */
    private static final int PW = 595, PH = 842, M = 48;

    private final String who, born;
    private final List<Line> lines;
    /** Überschrift, zugleich Dateiname, Überschrift der Rückseite und Text oben rechts. */
    private String title = "Notfallkarte", back = "Kontakte", corner = "Notruf 112";
    private int color = RED;

    EmergencyCard(String who, String born, List<Line> lines) {
        this.who = who;
        this.born = born;
        this.lines = lines;
    }

    /** Vorn, wer abholen darf, hinten Schließtage und was mitzubringen ist. */
    static EmergencyCard daycare(String who, String born, List<Line> lines) {
        EmergencyCard c = new EmergencyCard(who, born, lines);
        c.title = "Kita";
        c.back = "Termine und Sachen";
        c.corner = "";
        c.color = GREEN;
        return c;
    }

    void share(MainActivity a, boolean pdf) {
        File f = Media.shared(a, title + (pdf ? ".pdf" : ".png"));
        try (OutputStream out = new FileOutputStream(f)) {
            if (pdf) pdf(out);
            else if (!image().compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Bild");
        } catch (IOException e) {
            a.toast(T.t("Die Karte ließ sich nicht speichern. Vielleicht ist der Speicher voll."));
            return;
        }
        Files.share(a, f, T.t(title));
    }

    // ---------------------------------------------------------------- Scheckkarte

    /** Vorder- und Rückseite untereinander, scharf genug zum Drucken. */
    private Bitmap image() {
        int gap = 40;
        float scale = 1.75f;
        Bitmap b = Bitmap.createBitmap(Math.round((W + 2 * gap) * scale), Math.round((2 * H + 3 * gap) * scale), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFE4E8EE);
        c.scale(scale, scale);
        c.translate(gap, gap);
        side(c, true);
        c.translate(0, H + gap);
        side(c, false);
        return b;
    }

    private void side(Canvas c, boolean front) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF card = new RectF(0, 0, W, H);
        p.setColor(Color.WHITE);
        c.drawRoundRect(card, 32, 32, p);
        p.setColor(color);
        c.drawRoundRect(new RectF(0, 0, W, BAND), 32, 32, p);
        c.drawRect(0, BAND / 2f, W, BAND, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(CUT);
        c.drawRoundRect(card, 32, 32, p);

        int inner = W - 2 * EDGE;
        StaticLayout call = layout(T.t(corner), 40, Color.WHITE, true, 300, 1, Layout.Alignment.ALIGN_OPPOSITE);
        draw(c, call, T.rtl() ? EDGE : W - EDGE - 300, (BAND - call.getHeight()) / 2f);
        StaticLayout head = layout(T.t(front ? title : back), 44, Color.WHITE, true, inner - 310, 1, Layout.Alignment.ALIGN_NORMAL);
        draw(c, head, T.rtl() ? EDGE + 310 : EDGE, (BAND - head.getHeight()) / 2f);
        float y = BAND + 16;
        StaticLayout name = layout(born.isEmpty() ? who : who + ", " + born, front ? 40 : 30, INK, true, inner, front ? 2 : 1, Layout.Alignment.ALIGN_NORMAL);
        draw(c, name, EDGE, y);
        y += name.getHeight() + 10;

        // Kleiner schreiben, bis alles passt. Reicht auch das nicht, steht ein deutlicher Hinweis auf der Karte.
        SpannableStringBuilder text = text(front);
        float size = 34, room = H - FOOT - y;
        StaticLayout all = layout(text, size, INK, false, inner, 1000, Layout.Alignment.ALIGN_NORMAL);
        while (all.getHeight() > room && size > 17) all = layout(text, size -= 1, INK, false, inner, 1000, Layout.Alignment.ALIGN_NORMAL);
        boolean cut = all.getHeight() > room;
        if (cut) {
            int n = 1;
            while (n < all.getLineCount() && all.getLineBottom(n) <= room) n++;
            all = layout(text, size, INK, false, inner, n, Layout.Alignment.ALIGN_NORMAL);
        }
        draw(c, all, EDGE, y);
        StaticLayout foot = layout(cut ? T.t("Gekürzt! Alle Angaben stehen im PDF.") : T.t("Zwergentakt, Stand {0}", today()), 19, cut ? RED : GREY, cut, inner, 1, Layout.Alignment.ALIGN_NORMAL);
        draw(c, foot, EDGE, H - FOOT);
    }

    private SpannableStringBuilder text(boolean front) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (Line l : lines) {
            if (l.front != front) continue;
            if (b.length() > 0) b.append('\n');
            int from = b.length();
            b.append(l.name).append(": ");
            b.setSpan(new ForegroundColorSpan(GREY), from, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.append(l.text.replaceAll("\\s*\\n\\s*", ", "));
        }
        if (b.length() == 0) b.append(T.t("Keine Angaben"));
        return b;
    }

    private static String today() {
        return LocalDate.now().format(T.date("d.M.yyyy"));
    }

    // ---------------------------------------------------------------- PDF

    private void pdf(OutputStream out) throws IOException {
        PdfDocument doc = new PdfDocument();
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(PW, PH, 1).create());
        Canvas c = page.getCanvas();
        int inner = PW - 2 * M;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawRect(0, 0, PW, 62, p);
        draw(c, layout(T.t(title), 24, Color.WHITE, true, 300, 1, Layout.Alignment.ALIGN_NORMAL), T.rtl() ? PW - M - 300 : M, 15);
        draw(c, layout(T.t(corner), 20, Color.WHITE, true, 180, 1, Layout.Alignment.ALIGN_OPPOSITE), T.rtl() ? M : PW - M - 180, 18);
        float y = 78;
        StaticLayout name = layout(who, 22, INK, true, inner, 2, Layout.Alignment.ALIGN_NORMAL);
        draw(c, name, M, y);
        y += name.getHeight();
        StaticLayout below = layout((born.isEmpty() ? "" : born + ". ") + T.t("Stand {0}", today()), 11, GREY, false, inner, 1, Layout.Alignment.ALIGN_NORMAL);
        draw(c, below, M, y);
        y += below.getHeight() + 6;
        float scale = 72 / 254f, cardHeight = H * scale, cards = PH - M - cardHeight;
        for (Line l : lines) {
            StaticLayout n = layout(l.name, 10, GREY, true, inner, 2, Layout.Alignment.ALIGN_NORMAL);
            StaticLayout t = layout(l.text, 13, INK, false, inner, 10000, Layout.Alignment.ALIGN_NORMAL);
            y += 9;
            if (y + n.getHeight() + t.getLineBottom(0) > PH - M) {
                page = next(doc, page);
                y = M;
            }
            draw(page.getCanvas(), n, M, y);
            y += n.getHeight();
            // Lange Angaben laufen zeilenweise auf der nächsten Seite weiter.
            for (int from = 0, to; from < t.getLineCount(); from = to) {
                to = from + 1;
                while (to < t.getLineCount() && y + t.getLineBottom(to) - t.getLineTop(from) <= PH - M) to++;
                Canvas k = page.getCanvas();
                k.save();
                k.translate(M, y - t.getLineTop(from));
                k.clipRect(0, t.getLineTop(from), inner, t.getLineBottom(to - 1));
                t.draw(k);
                k.restore();
                y += t.getLineBottom(to - 1) - t.getLineTop(from);
                if (to < t.getLineCount()) {
                    page = next(doc, page);
                    y = M;
                }
            }
        }
        if (y + 40 > cards) page = next(doc, page);
        c = page.getCanvas();
        draw(c, layout(T.t("Zum Ausschneiden im Format einer Scheckkarte. Bitte in Originalgröße drucken, also mit 100 Prozent."), 9, GREY, false, inner, 2, Layout.Alignment.ALIGN_NORMAL), M, cards - 26);
        for (int i = 0; i < 2; i++) {
            c.save();
            c.translate(M + i * (W * scale + 10), cards);
            c.scale(scale, scale);
            side(c, i == 0);
            c.restore();
        }
        doc.finishPage(page);
        doc.writeTo(out);
        doc.close();
    }

    private static PdfDocument.Page next(PdfDocument doc, PdfDocument.Page page) {
        doc.finishPage(page);
        return doc.startPage(new PdfDocument.PageInfo.Builder(PW, PH, doc.getPages().size() + 1).create());
    }

    // ---------------------------------------------------------------- Text

    private static StaticLayout layout(CharSequence s, float size, int color, boolean bold, int width, int most, Layout.Alignment side) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(bold ? Ui.STRONG : Ui.BODY);
        p.setTextSize(size);
        p.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, width).setAlignment(side).setTextDirection(Ui.direction()).setIncludePad(false).setMaxLines(most).setEllipsize(TextUtils.TruncateAt.END).build();
    }

    private static void draw(Canvas c, StaticLayout l, float x, float y) {
        c.save();
        c.translate(x, y);
        l.draw(c);
        c.restore();
    }
}
