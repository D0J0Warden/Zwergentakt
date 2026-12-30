package app.zwergentakt;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Übersicht für die Kinderarztpraxis als PDF im Format A4. */
final class Report {
    private static final DateTimeFormatter DATE = T.date("d.M.yyyy"), SHORT = T.date("EE d.M."),
            STAMP = T.date("d.M. HH:mm");
    private static final int W = 595, H = 842, M = 40;
    private static final int INK = 0xFF1C2420, GREY = 0xFF5E6A64, LINE = 0xFFD5DBD7, HEAD = 0xFFEEF3F0;
    private static final String[] COLUMNS = {"Tag", "Nacht", "Schläfchen", "Flasche", "Gestillt", "Beikost", "Windeln", "Temperatur"};
    private static final int[] X = {0, 62, 128, 204, 268, 326, 380, 440};

    private final PdfDocument doc = new PdfDocument();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private PdfDocument.Page page;
    private Canvas c;
    private float y;

    private Report() {}

    static void write(OutputStream out, Store s, int days, long now, ZoneId z) throws IOException {
        Report r = new Report();
        r.draw(s, days, now, z);
        r.doc.finishPage(r.page);
        r.doc.writeTo(out);
        r.doc.close();
    }

    private void newPage() {
        if (page != null) doc.finishPage(page);
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, doc.getPages().size() + 1).create());
        c = page.getCanvas();
        y = M;
        put(T.t("Zwergentakt, eigene Aufzeichnungen der Eltern. Seite {0}", doc.getPages().size() + 1), M, H - 24, 8, GREY, false);
    }

    private void need(float height) {
        if (y + height > H - 48) newPage();
    }

    private void put(String t, float x, float at, float size, int color, boolean bold) {
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        paint.setTextSize(size);
        paint.setColor(color);
        // Von rechts nach links steht die ganze Seite gespiegelt.
        paint.setTextAlign(T.rtl() ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(t, T.rtl() ? W - x : x, at, paint);
    }

    private void title(String t) {
        need(60);
        y += 26;
        put(t, M, y, 13, INK, true);
        y += 6;
    }

    private void line(String t) {
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(10);
        while (!t.isEmpty()) {
            need(16);
            int n = paint.breakText(t, true, W - 2 * M, null);
            if (n < t.length()) {
                int space = t.lastIndexOf(' ', n);
                if (space > 0) n = space;
            }
            y += 14;
            put(t.substring(0, n), M, y, 10, INK, false);
            t = t.substring(n).trim();
        }
    }

    private void draw(Store s, int count, long now, ZoneId z) {
        newPage();
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate(), first = today.minusDays(count - 1);
        long from = first.atStartOfDay(z).toInstant().toEpochMilli();
        y += 14;
        put(s.name.isEmpty() ? T.t("Schlaf- und Gesundheitsübersicht") : T.t("Übersicht für {0}", s.name), M, y, 20, INK, true);
        y += 18;
        String born = T.t("Geboren am {0}", LocalDate.ofEpochDay(s.settings.birthDay).format(DATE));
        if (s.settings.dueDay != SleepMath.NO_DAY) born += T.t(", errechneter Termin {0}", LocalDate.ofEpochDay(s.settings.dueDay).format(DATE));
        put(born, M, y, 10, GREY, false);
        y += 14;
        put(T.t("Zeitraum {0} bis {1}", first.format(DATE), today.format(DATE)), M, y, 10, GREY, false);

        List<Stats.Day> days = Stats.days(s.seenSleeps(), s.settings, now, z, today, count);
        Stats.Average a = Stats.average(days, z);
        if (!s.seenSleeps().isEmpty()) line(T.t("Gesamtschlaf der letzten 24 Stunden: {0}", Ui.slept(SleepMath.lastDay(s.seenSleeps(), now))));
        title(T.t("Im Durchschnitt"));
        if (a == null) line(T.t("Kein Tag mit vollständig eingetragener Nacht."));
        else {
            line(T.t("Schlaf {0} am Tag, davon nachts {1}. Längster Schlaf am Stück {2}.", Ui.span(a.total), Ui.span(a.night), Ui.span(a.longest)));
            line(String.format(T.locale(), T.t("Nachts %.1f Mal wach, %.1f Schläfchen am Tag. Bettzeit %s Uhr, wach ab %s Uhr. Aus %d Tagen."),
                    a.wakings, a.napCount, Ui.clockOf(a.bed), Ui.clockOf(a.morning), a.days));
        }
        Map<LocalDate, Double> ml = Feeding.ml(s.seenEvents(), z);
        double sum = 0;
        int bottleDays = 0;
        for (LocalDate d = first; d.isBefore(today); d = d.plusDays(1)) {
            if (!ml.containsKey(d)) continue;
            sum += ml.get(d);
            bottleDays++;
        }
        if (bottleDays > 0) line(bottleDays == 1 ? T.t("Flasche {0} ml am Tag, aus 1 Tag.", Math.round(sum / bottleDays)) : T.t("Flasche {1} ml am Tag, aus {0} Tagen.", bottleDays, Math.round(sum / bottleDays)));

        title(T.t("Tag für Tag"));
        header();
        for (int i = days.size() - 1; i >= 0; i--) {
            Stats.Day d = days.get(i);
            int nursed = 0, food = 0, diapers = 0;
            double hot = 0;
            for (Event e : s.seenEvents()) {
                if (!Instant.ofEpochMilli(e.at).atZone(z).toLocalDate().equals(d.date)) continue;
                if (e.type == Event.NURSING) nursed++;
                if (e.type == Event.FOOD) food++;
                if (e.type == Event.DIAPER) diapers++;
                if (e.type == Event.TEMPERATURE) hot = Math.max(hot, e.value);
            }
            if (y + 16 > H - 48) {
                newPage();
                header();
            }
            y += 15;
            String[] v = {d.date.format(SHORT), d.night == 0 ? "–" : Ui.span(d.night), d.naps == 0 ? "–" : d.napCount + " / " + Ui.span(d.naps),
                    ml.containsKey(d.date) ? T.t("{0} ml", Math.round(ml.get(d.date))) : "–", nursed == 0 ? "–" : T.t("{0} Mal", nursed), food == 0 ? "–" : T.t("{0} Mal", food),
                    diapers == 0 ? "–" : diapers + "", hot == 0 ? "–" : T.t("bis {0} °C", Event.number(hot))};
            for (int k = 0; k < v.length; k++) put(v[k], M + X[k], y, 9, INK, false);
            paint.setColor(LINE);
            c.drawRect(M, y + 4, W - M, y + 4.5f, paint);
        }

        List<String> health = new ArrayList<>(), growth = new ArrayList<>();
        for (Event e : s.seenEvents()) {
            String at = Instant.ofEpochMilli(e.at).atZone(z).format(STAMP);
            boolean ends = e.end != 0;
            if (e.type == Event.SICK && (!ends || e.end >= from)) {
health.add(T.t("Krank {0}{1}", SickForm.span(e, z), e.detail().isEmpty() ? "" : ": " + e.detail()));
            } else if (e.at >= from && (e.type == Event.TEMPERATURE || e.type == Event.MEDICINE)) {
                health.add(at + "  " + T.t(Event.NAMES[e.type]) + ": " + e.detail());
            }
            // Gewicht und Größe sind selten, deshalb hier ohne Grenze beim Zeitraum.
            if (e.type == Event.WEIGHT || e.type == Event.HEIGHT || e.type == Event.HEAD) {
                growth.add(Instant.ofEpochMilli(e.at).atZone(z).format(DATE) + "  " + T.t(Event.NAMES[e.type]) + ": " + e.detail());
            }
        }
        if (!health.isEmpty()) title(T.t("Krankheit, Temperatur und Medikamente"));
        for (String h : health) line(h);
        if (!growth.isEmpty()) title(T.t("Gewicht, Größe und Kopfumfang"));
        for (String g : growth.subList(Math.max(0, growth.size() - 12), growth.size())) line(g);
    }

    private void header() {
        y += 6;
        paint.setColor(HEAD);
        c.drawRect(M - 4, y, W - M + 4, y + 17, paint);
        y += 12;
        for (int k = 0; k < COLUMNS.length; k++) put(T.t(COLUMNS[k]), M + X[k], y, 9, GREY, true);
        y += 5;
    }
}
