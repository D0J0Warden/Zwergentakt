package app.zwergentakt;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rezepte einer Familie, Mengen in Zutaten und das Bild zum Verschicken. Ohne Oberfläche, siehe DinnerPage. */
final class Recipe {
    /** Mehr Portionen bietet die Auswahl nicht an. */
    static final int MOST = 30;
    private static final String PARTS = "½¼¾⅓⅔";
    private static final double[] VALUES = {0.5, 0.25, 0.75, 1 / 3.0, 2 / 3.0};
    private static final Pattern AMOUNT = Pattern.compile("^(?:(\\d+)\\s+(\\d+)/(\\d+)|(\\d+)/(\\d+)|(\\d+(?:[.,]\\d+)?)\\s*([" + PARTS + "])?|([" + PARTS + "]))\\s*(.*)$");

    private Recipe() {}

    static List<Thing> all(List<Thing> things) {
        List<Thing> l = new ArrayList<>(Life.of(things, Thing.RECIPE));
        l.sort((x, y) -> x.title.compareToIgnoreCase(y.title));
        return l;
    }

    /** Das Rezept zu einem Gericht, null = keines. Stehen mehrere Gerichte zusammen, das erste mit Rezept. */
    static Thing of(List<Thing> things, String dish) {
        List<Thing> l = all(things);
        for (Thing t : l) if (t.title.trim().equalsIgnoreCase(dish.trim())) return t;
        for (String part : dish.split(", ")) for (Thing t : l) if (t.title.trim().equalsIgnoreCase(part.trim())) return t;
        return null;
    }

    // ---------------------------------------------------------------- Mengen

    /** Menge und Rest einer Zeile, etwa 200 und „g Nudeln“. Ohne klare Menge ist sie 0 und der Rest die ganze Zeile. */
    static Object[] split(String line) {
        String s = line.trim();
        Matcher m = AMOUNT.matcher(s);
        Object[] none = {0.0, s};
        if (!m.matches()) return none;
        String rest = m.group(9).trim();
        // „2-3 Eier“, „2 x 400 g“ und „1.5.“ sind keine einfachen Mengen.
        if (rest.isEmpty() || !Character.isLetter(rest.charAt(0)) || rest.matches("(?i)[x×] ?\\d.*")) return none;
        double n;
        if (m.group(1) != null) n = Integer.parseInt(m.group(1)) + part(m.group(2), m.group(3));
        else if (m.group(4) != null) n = part(m.group(4), m.group(5));
        else if (m.group(6) != null) n = Double.parseDouble(m.group(6).replace(',', '.')) + (m.group(7) == null ? 0 : VALUES[PARTS.indexOf(m.group(7))]);
        else n = VALUES[PARTS.indexOf(m.group(8))];
        return n > 0 && n < 1_000_000 ? new Object[] {n, rest} : none;
    }

    private static double part(String x, String y) {
        double d = Double.parseDouble(y);
        return d == 0 ? 0 : Double.parseDouble(x) / d;
    }

    private static String line(double n, String rest) {
        return n == 0 ? rest : Event.number(n) + " " + rest;
    }

    /** Zutaten für eine andere Zahl von Personen. */
    static List<String> scale(List<String> lines, int from, int to) {
        List<String> l = new ArrayList<>();
        for (String s : lines) {
            Object[] x = split(s);
            l.add(from <= 0 || from == to || (Double) x[0] == 0 ? s : line((Double) x[0] * to / from, (String) x[1]));
        }
        return l;
    }

    private static String key(String s) {
        return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Zwischenüberschriften und Hinweise wie „Für den Teig:“ sind nichts zum Einkaufen. Beginnt die Zeile mit einer Menge wie bei „500 g Mehl (Type: 405)“, ist es eine Zutat. */
    static boolean heading(String line) {
        String s = line.trim();
        return s.endsWith(":") || s.contains(":") && (Double) split(s)[0] == 0;
    }

    /** Gleiche Zutaten mit gleicher Einheit zusammengezählt, abzüglich dessen, was schon offen auf einer Liste steht. */
    static List<String> needed(List<Thing> things, List<String> lines) {
        Map<String, Double> open = new LinkedHashMap<>();
        for (Thing t : things) if (t.kind.equals(Thing.SHOP) && t.state == 0) {
            Object[] x = split(t.title);
            open.merge(key((String) x[1]), (Double) x[0], Double::sum);
        }
        Map<String, Object[]> all = new LinkedHashMap<>();
        for (String s : lines) {
            if (heading(s)) continue;
            Object[] x = split(s);
            // Mit und ohne Menge bleiben zwei Zeilen, sonst ginge eine Angabe verloren.
            String k = ((Double) x[0] == 0 ? "" : "#") + key((String) x[1]);
            Object[] y = all.get(k);
            if (y == null) all.put(k, x);
            else y[0] = (Double) y[0] + (Double) x[0];
        }
        List<String> out = new ArrayList<>();
        for (Object[] x : all.values()) {
            double n = (Double) x[0];
            Double there = open.get(key((String) x[1]));
            if (there != null) {
                if (n == 0 || n - there < 0.005) continue;
                n -= there;
            }
            out.add(line(n, (String) x[1]));
        }
        return out;
    }

    // ---------------------------------------------------------------- Bild

    private static StaticLayout text(String s, float size, int color, boolean head, int wide) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(head ? Ui.HEAD : Ui.BODY);
        p.setTextSize(size);
        p.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, wide).setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(Ui.direction()).setMaxLines(90).setEllipsize(android.text.TextUtils.TruncateAt.END).build();
    }

    /** Ein Blatt mit Überschrift und Absätzen {Titel, Text}, hell zum Ausdrucken. */
    static Bitmap image(String title, String below, List<String[]> parts) {
        int w = 1080, pad = 70, wide = w - 2 * pad, dark = 0xFF1B2140, grey = 0xFF6A7088;
        List<StaticLayout> l = new ArrayList<>();
        List<Integer> gaps = new ArrayList<>();
        l.add(text(title, 56, dark, true, wide));
        gaps.add(pad);
        if (!below.isEmpty()) {
            l.add(text(below, 30, grey, false, wide));
            gaps.add(10);
        }
        for (String[] p : parts) {
            l.add(text(p[0], 34, 0xFF2E7D6E, true, wide));
            gaps.add(38);
            l.add(text(p[1], 34, dark, false, wide));
            gaps.add(8);
        }
        l.add(text("Zwergentakt", 22, grey, false, wide));
        gaps.add(50);
        int h = 40;
        for (int i = 0; i < l.size(); i++) h += gaps.get(i) + l.get(i).getHeight();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFFFFFFFF);
        float y = 0;
        for (int i = 0; i < l.size(); i++) {
            y += gaps.get(i);
            c.save();
            c.translate(pad, y);
            l.get(i).draw(c);
            c.restore();
            y += l.get(i).getHeight();
        }
        return b;
    }
}
