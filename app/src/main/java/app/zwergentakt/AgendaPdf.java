package app.zwergentakt;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.IOException;
import java.io.OutputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Der Kalender als PDF im Format A4: je Monat ein Blatt quer zum Aufhängen, danach alles als Liste. */
final class AgendaPdf {
    /** Kurze und lange Seite, Rand. */
    private static final int SHORT = 595, LONG = 842, M = 30, HEAD = 72, WEEK = 16, FOOT = 34;
    private static final int INK = 0xFF1C2430, GREY = 0xFF5E6670, LINE = 0xFFC9D0D8, HOLIDAY = 0xFFDFF1E6, SHUT = 0xFFECE4FB;
    /** Je Art aus Agenda. */
    private static final int[] COLORS = {0xFFD9552B, 0xFF2467B5, 0xFF7449C4, 0xFFB07A00, 0xFF2E8B57};

    private final PdfDocument doc = new PdfDocument();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Agenda.Line> lines;
    private final String about;
    private PdfDocument.Page page;
    private Canvas c;
    private int w, h, pages;
    private float y;

    private AgendaPdf(List<Agenda.Line> lines, String about) {
        this.lines = lines;
        this.about = about;
    }

    /** about = wofür der Kalender steht, etwa „Alle“ oder ein Name. */
    static void write(OutputStream out, List<Agenda.Line> lines, LocalDate from, LocalDate to, String about) throws IOException {
        AgendaPdf p = new AgendaPdf(lines, about);
        // Für eine einzelne Woche lohnt sich kein Monatsblatt.
        if (to.toEpochDay() - from.toEpochDay() > 7) for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) p.month(m);
        p.list(from, to);
        p.doc.finishPage(p.page);
        p.doc.writeTo(out);
        p.doc.close();
    }

    private void page(int wide, int high) {
        if (page != null) doc.finishPage(page);
        w = wide;
        h = high;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(w, h, ++pages).create());
        c = page.getCanvas();
        put("Zwergentakt, " + T.t("Seite {0}", pages), M, h - 14, 8, GREY, false);
    }

    private void font(float size, boolean bold) {
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        paint.setTextSize(size);
    }

    /** x zählt von der Seite, an der das Lesen beginnt. */
    private void put(String t, float x, float at, float size, int color, boolean bold) {
        font(size, bold);
        paint.setColor(color);
        paint.setTextAlign(T.rtl() ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(t, T.rtl() ? w - x : x, at, paint);
    }

    private void fill(float l, float t, float r, float b, int color) {
        paint.setColor(color);
        if (T.rtl()) c.drawRect(w - r, t, w - l, b, paint);
        else c.drawRect(l, t, r, b, paint);
    }

    /** Kürzt auf die Breite. */
    private String fit(String t, float wide, float size, boolean bold) {
        font(size, bold);
        if (paint.measureText(t) <= wide) return t;
        int n = paint.breakText(t, true, wide - paint.measureText("…"), null);
        return t.substring(0, Math.max(0, n)).trim() + "…";
    }

    // ---------------------------------------------------------------- Monatsblatt

    private void month(YearMonth m) {
        page(LONG, SHORT);
        put(m.format(T.date("LLLL yyyy")), M, M + 18, 22, INK, true);
        put(fit(about, w - 2 * M, 10, false), M, M + 34, 10, GREY, false);
        LocalDate first = m.atDay(1).with(DayOfWeek.MONDAY);
        int rows = (int) ((m.atEndOfMonth().toEpochDay() - first.toEpochDay()) / 7) + 1;
        float wide = (w - 2f * M) / 7, top = HEAD + WEEK, high = (h - top - FOOT - 16) / rows;
        for (int i = 0; i < 7; i++) put(first.plusDays(i).format(T.date("EEEE")), M + i * wide + 4, HEAD + 11, 9, GREY, true);
        for (LocalDate d = m.atDay(1); YearMonth.from(d).equals(m); d = d.plusDays(1)) {
            int n = (int) (d.toEpochDay() - first.toEpochDay());
            cell(d, M + n % 7 * wide, top + n / 7 * high, wide, high);
        }
        float x = M;
        String[] names = {T.t("Termin"), T.t("Schule und Kita"), T.t("Schließtag"), T.t("Geburtstag"), T.t("Schulferien")};
        for (int i = 0; i < names.length; i++) {
            fill(x, h - FOOT - 3, x + 7, h - FOOT + 4, COLORS[i]);
            put(names[i], x + 11, h - FOOT + 4, 8, GREY, false);
            font(8, false);
            x += 11 + paint.measureText(names[i]) + 16;
        }
    }

    private void cell(LocalDate d, float x, float top, float wide, float high) {
        List<Agenda.Line> l = new ArrayList<>();
        Agenda.Line free = null;
        boolean shut = false;
        for (Agenda.Line e : lines) {
            if (!e.on(d.toEpochDay())) continue;
            if (e.type == Agenda.FREE) free = e;
            else l.add(e);
            shut |= e.type == Agenda.CLOSED;
        }
        fill(x, top, x + wide, top + high, LINE);
        fill(x + 0.5f, top + 0.5f, x + wide - 0.5f, top + high - 0.5f, shut ? SHUT : free != null ? HOLIDAY : 0xFFFFFFFF);
        put(d.getDayOfMonth() + "", x + 4, top + 13, 11, d.getDayOfWeek() == DayOfWeek.SUNDAY ? COLORS[0] : INK, true);
        if (free != null) put(fit(free.title, wide - 28, 6.5f, false), x + 22, top + 12, 6.5f, COLORS[Agenda.FREE], false);
        int room = (int) ((high - 18) / 10);
        float at = top + 23;
        for (int i = 0; i < l.size(); i++, at += 10) {
            if (i == room - 1 && l.size() > room) {
                put(T.t("und {0} mehr", l.size() - i), x + 4, at, 7, GREY, false);
                return;
            }
            Agenda.Line e = l.get(i);
            fill(x + 4, at - 6, x + 6, at + 1, COLORS[e.type]);
            String t = (e.time.isEmpty() ? "" : e.time + " ") + e.title + (e.type == Agenda.BIRTH && !e.note.isEmpty() ? ", " + e.note : "");
            put(fit(t, wide - 13, 7.5f, false), x + 9, at, 7.5f, INK, false);
        }
    }

    // ---------------------------------------------------------------- Liste

    private void need(float height) {
        if (y + height <= h - 34) return;
        page(SHORT, LONG);
        y = M;
    }

    private void list(LocalDate from, LocalDate to) {
        page(SHORT, LONG);
        y = M + 18;
        put(T.t("{0} bis {1}", from.format(T.date("d. MMMM yyyy")), to.format(T.date("d. MMMM yyyy"))), M, y, 17, INK, true);
        y += 16;
        put(fit(about, w - 2 * M, 10, false), M, y, 10, GREY, false);
        y += 6;
        if (lines.isEmpty()) {
            y += 20;
            put(T.t("Nichts eingetragen"), M, y, 10, INK, false);
        }
        long last = Long.MIN_VALUE;
        for (Agenda.Line e : lines) {
            if (e.from != last) {
                need(44);
                y += 20;
                put(LocalDate.ofEpochDay(e.from).format(T.date("EEEE, d. MMMM yyyy")), M, y, 10.5f, INK, true);
                fill(M, y + 4, w - M, y + 4.5f, LINE);
                y += 4;
                last = e.from;
            }
            entry(e);
        }
    }

    private void entry(Agenda.Line e) {
        need(16);
        y += 14;
        fill(M, y - 8, M + 3, y + 2, COLORS[e.type]);
        put(e.time.isEmpty() ? "–" : e.time, M + 9, y, 9.5f, GREY, false);
        String more = e.kind + (e.who.isEmpty() ? "" : ", " + e.who) + (e.to > e.from ? ", " + T.t("bis {0}", LocalDate.ofEpochDay(e.to).format(T.date("d.M."))) : "");
        for (String s : wrap(e.title + " (" + more + ")", w - 2 * M - 48, 9.5f)) {
            put(s, M + 48, y, 9.5f, INK, false);
            y += 12;
            need(0);
        }
        for (String s : e.note.isEmpty() ? new ArrayList<String>() : wrap(e.note, w - 2 * M - 48, 8.5f)) {
            put(s, M + 48, y, 8.5f, GREY, false);
            y += 11;
            need(0);
        }
        y -= 10;
    }

    private List<String> wrap(String t, float wide, float size) {
        List<String> l = new ArrayList<>();
        font(size, false);
        while (!t.isEmpty()) {
            int n = Math.max(1, paint.breakText(t, true, wide, null));
            if (n < t.length()) {
                int space = t.lastIndexOf(' ', n);
                if (space > 0) n = space;
            }
            l.add(t.substring(0, n));
            t = t.substring(n).trim();
        }
        return l;
    }
}
