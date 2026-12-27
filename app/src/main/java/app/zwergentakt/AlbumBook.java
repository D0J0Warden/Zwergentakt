package app.zwergentakt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/** Das Fotobuch als PDF: Umschlag, Widmung, Kapitel mit Bildern, Listen und ein Platz für Grüße. Zeichnet abseits der Oberfläche. */
final class AlbumBook {
    /** Formate in Punkt. Beim Heft liegen zwei Seiten A5 auf einem Bogen A4. */
    static final int A4 = 0, SQUARE = 1, BOOKLET = 2;
    private static final int[][] SIZE = {{595, 842}, {595, 595}, {421, 595}};
    /** Punkte je Zoll im fertigen Buch. */
    private static final int DPI = 220;
    private static final int PAPER = 0xFFFFFBF4, INK = 0xFF1B2A4A, GREY = 0xFF66708A, LINE = 0xFFE3D9C8;
    private static final int[] CHAPTER = {0xFFE07A5F, 0xFF2F8F7D, 0xFF4B7FC4, 0xFFC4902B, 0xFF8A6BBF};

    /** Eine Liste mit Überschrift, etwa die ersten Male. */
    static final class Words {
        final String title;
        final List<String[]> lines;

        /** lines = je Zeile der Text und klein darunter eine Angabe. */
        Words(String title, List<String[]> lines) {
            this.title = title;
            this.lines = lines;
        }
    }

    private interface Page {
        void draw(Canvas c);
    }

    int format = A4, per = 2;
    String title = "", below = "", wish = "";
    LocalDate birth;
    /** Bild für den Umschlag oder null. */
    String cover;
    Map<String, List<Album.Pic>> chapters;
    List<Words> words = new ArrayList<>();
    boolean greetings = true;

    private final Context context;
    private final List<Page> pages = new ArrayList<>();
    /** Breite, Höhe und Vergrößerung der Schrift gegenüber A4. */
    private float w, h, u;

    AlbumBook(Context c) {
        context = c;
    }

    /** Zeichnet alle Seiten. go bekommt die Prozente und sagt, ob es weitergeht. false = abgebrochen. */
    boolean write(File f, IntPredicate go) throws IOException {
        w = SIZE[format][0];
        h = SIZE[format][1];
        u = format == BOOKLET ? 0.78f : 1;
        plan();
        int n = pages.size();
        float scale = DPI / 72f;
        Bitmap b = Bitmap.createBitmap(Math.round(w * scale), Math.round(h * scale), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[] images = new int[n];
        try (OutputStream out = new java.io.BufferedOutputStream(new FileOutputStream(f))) {
            PdfBook pdf = new PdfBook(out);
            for (int i = 0; i < n; i++) {
                if (!go.test(i * 100 / n)) return false;
                c.save();
                c.scale(b.getWidth() / w, b.getHeight() / h);
                c.drawColor(PAPER);
                pages.get(i).draw(c);
                c.restore();
                ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
                if (!b.compress(Bitmap.CompressFormat.JPEG, 90, jpeg)) throw new IOException("Bild");
                images[i] = pdf.image(jpeg.toByteArray(), b.getWidth(), b.getHeight());
                if (format != BOOKLET) pdf.page(w, h, images[i]);
            }
            if (format == BOOKLET) for (int[] s : Album.sheets(n)) pdf.page(842, 595, images[s[0]], images[s[1]]);
            pdf.finish();
        } finally {
            b.recycle();
        }
        return true;
    }

    int count() {
        return pages.size();
    }

    // ---------------------------------------------------------------- Aufbau

    private void plan() {
        pages.clear();
        pages.add(this::cover);
        if (!wish.isEmpty()) pages.add(this::wish);
        int k = 0;
        for (Map.Entry<String, List<Album.Pic>> e : chapters.entrySet()) {
            int color = CHAPTER[k++ % CHAPTER.length];
            boolean first = true;
            for (List<Album.Pic> l : Album.pages(e.getValue(), per)) {
                String head = first ? e.getKey() : "";
                int number = pages.size() + 1;
                pages.add(c -> pictures(c, l, head, color, number));
                first = false;
            }
        }
        for (Words x : words) list(x, CHAPTER[k++ % CHAPTER.length]);
        if (greetings) pages.add(this::greetings);
        // Druckereien wollen gerade Seitenzahlen, ein gefaltetes Heft braucht Vielfache von vier. Der Rückumschlag zählt mit.
        int unit = format == BOOKLET ? 4 : 2;
        while ((pages.size() + 1) % unit != 0) pages.add(c -> notes(c));
        pages.add(this::back);
    }

    private void cover(Canvas c) {
        c.drawColor(Ui.BG);
        float edge = 44 * u, room = h * 0.6f;
        RectF box = new RectF(edge, edge, w - edge, edge + room);
        Bitmap b = cover == null ? null : Media.load(new File(cover), 2000);
        Paint p = paint(Ui.SURFACE);
        c.drawRoundRect(box, 28 * u, 28 * u, p);
        if (b != null) {
            fill(c, b, box, 28 * u);
            b.recycle();
        } else {
            face(c, box.centerX(), box.centerY(), room * 0.6f);
        }
        float y = box.bottom, left = h - y;
        StaticLayout head = fit(title, 46 * u, Ui.TEXT, Ui.HEAD, w - 2 * edge, left * 0.5f, 3), foot = text(below, 17 * u, Ui.DIM, Ui.BODY, w - 2 * edge, 2, true);
        float top = y + (left - head.getHeight() - foot.getHeight() - 8 * u) / 2;
        put(c, head, edge, top);
        put(c, foot, edge, top + head.getHeight() + 8 * u);
    }

    private void back(Canvas c) {
        c.drawColor(Ui.BG);
        face(c, w / 2, h / 2, w * 0.28f);
    }

    private void wish(Canvas c) {
        StaticLayout l = fit(wish, 26 * u, INK, Ui.STRONG, w * 0.7f, h * 0.7f, 40);
        put(c, l, w * 0.15f, (h - l.getHeight()) / 2);
        Paint p = paint(CHAPTER[0]);
        c.drawCircle(w / 2, (h - l.getHeight()) / 2 - 30 * u, 5 * u, p);
    }

    /** Ein bis vier Bilder. Fotos werden nie beschnitten. */
    private void pictures(Canvas c, List<Album.Pic> l, String head, int color, int number) {
        float edge = 40 * u, y = 34 * u;
        if (!head.isEmpty()) {
            StaticLayout t = fit(head, 32 * u, color, Ui.HEAD, w - 2 * edge, 90 * u, 2);
            put(c, t, edge, y);
            y += t.getHeight() + 8 * u;
        }
        float gap = 16 * u, bottom = h - 34 * u, room = bottom - y;
        int n = l.size(), rows = n > 2 ? 2 : n;
        for (int i = 0; i < n; i++) {
            // Bei drei Bildern steht das erste allein oben.
            boolean half = n == 4 || n == 3 && i > 0;
            int row = n == 4 ? i / 2 : n == 3 ? Math.min(i, 1) : i, column = n == 4 ? i % 2 : n == 3 && i == 2 ? 1 : 0;
            float cw = half ? (w - 2 * edge - gap) / 2 : w - 2 * edge, ch = (room - gap * (rows - 1)) / rows;
            picture(c, l.get(i), edge + column * (cw + gap), y + row * (ch + gap), cw, ch, n);
        }
        StaticLayout page = text(number + "", 10 * u, GREY, Ui.BODY, w - 2 * edge, 1, true);
        put(c, page, edge, h - 24 * u);
    }

    private void picture(Canvas c, Album.Pic p, float x, float y, float cw, float ch, int n) {
        String date = LocalDate.ofEpochDay(p.day).format(T.date("d. MMMM yyyy"));
        if (birth != null && birth.toEpochDay() <= p.day) date += ", " + MainActivity.ageSince(birth, LocalDate.ofEpochDay(p.day));
        float small = n > 2 ? 0.8f : 1;
        StaticLayout name = p.title.isEmpty() ? null : text(p.title, 15 * u * small, INK, Ui.STRONG, cw, 2, true), when = text(date, 10.5f * u * small, GREY, Ui.BODY, cw, 1, true),
                story = p.story.isEmpty() ? null : text(p.story, 11.5f * u * small, INK, Ui.BODY, cw, n == 1 ? 12 : n == 2 ? 3 : 2, true);
        float words = 8 * u + (name == null ? 0 : name.getHeight()) + when.getHeight() + (story == null ? 0 : story.getHeight() + 3 * u), room = ch - words, used = 0;
        Bitmap b = Media.load(new File(p.path), Math.round(Math.max(cw, room) * DPI / 72));
        if (b != null) {
            float frame = 6 * u, s = Math.min((cw - 2 * frame) / b.getWidth(), (room - 2 * frame) / b.getHeight()), pw = b.getWidth() * s, ph = b.getHeight() * s;
            used = ph + 2 * frame;
            float left = x + (cw - pw) / 2, top = y + (room - used) / 2 + frame;
            RectF paper = new RectF(left - frame, top - frame, left + pw + frame, top + ph + frame);
            Paint q = paint(LINE);
            c.drawRoundRect(new RectF(paper.left - 1, paper.top - 1, paper.right + 1, paper.bottom + 2), 5 * u, 5 * u, q);
            q.setColor(Color.WHITE);
            c.drawRoundRect(paper, 4 * u, 4 * u, q);
            c.drawBitmap(b, null, new RectF(left, top, left + pw, top + ph), q);
            b.recycle();
        }
        // Der Text gehört direkt unter das Bild, auch wenn es den Platz nicht ausfüllt.
        float at = y + (room + used) / 2 + 8 * u;
        if (name != null) {
            put(c, name, x, at);
            at += name.getHeight();
        }
        put(c, when, x, at);
        if (story != null) put(c, story, x, at + when.getHeight() + 3 * u);
    }

    /** Verteilt eine Liste auf so viele Seiten wie nötig. */
    private void list(Words x, int color) {
        float edge = 48 * u, wide = w - 2 * edge, top = 34 * u, start = top + 56 * u, y = start;
        List<StaticLayout> now = new ArrayList<>();
        List<List<StaticLayout>> all = new ArrayList<>();
        all.add(now);
        for (String[] s : x.lines) {
            StaticLayout a = text(s[0], 14 * u, INK, Ui.STRONG, wide, 6, false), b = text(s[1], 10.5f * u, GREY, Ui.BODY, wide, 2, false);
            float need = a.getHeight() + b.getHeight() + 12 * u;
            if (y + need > h - 40 * u && !now.isEmpty()) {
                now = new ArrayList<>();
                all.add(now);
                y = start;
            }
            now.add(a);
            now.add(b);
            y += need;
        }
        for (List<StaticLayout> l : all) pages.add(c -> {
            put(c, fit(x.title, 32 * u, color, Ui.HEAD, wide, 50 * u, 1), edge, top);
            float at = start;
            for (int i = 0; i < l.size(); i++) {
                put(c, l.get(i), edge, at);
                at += l.get(i).getHeight() + (i % 2 == 0 ? 0 : 12 * u);
            }
        });
    }

    private void greetings(Canvas c) {
        float edge = 48 * u;
        StaticLayout t = fit(T.t("Platz für Grüße"), 32 * u, CHAPTER[1], Ui.HEAD, w - 2 * edge, 50 * u, 1), s = text(T.t("Zum Ausfüllen mit der Hand, oder für einen Handabdruck."), 11 * u, GREY, Ui.BODY, w - 2 * edge, 2, true);
        put(c, t, edge, 34 * u);
        put(c, s, edge, 34 * u + t.getHeight() + 4 * u);
        lines(c, edge, 120 * u);
    }

    private void notes(Canvas c) {
        lines(c, 48 * u, 60 * u);
    }

    private void lines(Canvas c, float edge, float from) {
        Paint p = paint(LINE);
        p.setStrokeWidth(0.8f * u);
        for (float y = from + 24 * u; y < h - 44 * u; y += 30 * u) c.drawLine(edge, y, w - edge, y, p);
    }

    // ---------------------------------------------------------------- Zeichnen

    private void face(Canvas c, float x, float y, float size) {
        Drawable d = context.getDrawable(R.drawable.baby_awake).mutate();
        d.setBounds(Math.round(x - size / 2), Math.round(y - size / 2), Math.round(x + size / 2), Math.round(y + size / 2));
        d.draw(c);
    }

    /** Füllt den Rahmen mit dem mittleren Ausschnitt. */
    private static void fill(Canvas c, Bitmap b, RectF box, float round) {
        float s = Math.max(box.width() / b.getWidth(), box.height() / b.getHeight());
        int pw = Math.round(box.width() / s), ph = Math.round(box.height() / s), x = (b.getWidth() - pw) / 2, y = (b.getHeight() - ph) / 2;
        Path path = new Path();
        path.addRoundRect(box, round, round, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        c.drawBitmap(b, new Rect(x, y, x + pw, y + ph), box, paint(Color.WHITE));
        c.restore();
    }

    private static Paint paint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(color);
        return p;
    }

    /** Verkleinert, bis der Text in die Höhe passt. */
    private static StaticLayout fit(String s, float size, int color, android.graphics.Typeface face, float width, float room, int most) {
        StaticLayout l = text(s, size, color, face, width, most, true);
        for (float x = size; (l.getHeight() > room || l.getEllipsisCount(l.getLineCount() - 1) > 0) && x > size * 0.4f; x *= 0.92f) l = text(s, x, color, face, width, most, true);
        return l;
    }

    private static StaticLayout text(String s, float size, int color, android.graphics.Typeface face, float width, int most, boolean middle) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.round(width)).setAlignment(middle ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_NORMAL).setTextDirection(Ui.direction()).setIncludePad(false).setMaxLines(most).setEllipsize(TextUtils.TruncateAt.END).build();
    }

    private static void put(Canvas c, StaticLayout l, float x, float y) {
        c.save();
        c.translate(x, y);
        l.draw(c);
        c.restore();
    }
}
