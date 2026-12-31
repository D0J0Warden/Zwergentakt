package app.zwergentakt;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sucht in erkanntem Text aus dem Impfausweis Impfstoff, Charge und Datum. Alles sind nur Vorschläge, gespeichert wird erst nach dem Prüfen. */
final class PassReader {
    /**
     * Handelsnamen und wogegen sie sind. six, pneu, menb, rota, mmrv, tdap und rsv gehören zu den Reihen in Vaccines, mmr und var sind je ein Teil von mmrv,
     * der Rest steht nicht im Kalender. Namen nach der Impfstoffliste der österreichischen Behörde BASG, Stand März 2026, dazu Beyfortus.
     */
    static final String[][] PRODUCTS = {{"Infanrix hexa", "six"}, {"Hexyon", "six"}, {"Hexacima", "six"}, {"Vaxelis", "six"},
            {"Prevenar 13", "pneu"}, {"Prevenar 20", "pneu"}, {"Prevenar", "pneu"}, {"Vaxneuvance", "pneu"}, {"Synflorix", "pneu"},
            {"Bexsero", "menb"}, {"Rotarix", "rota"}, {"RotaTeq", "rota"}, {"Priorix-Tetra", "mmrv"}, {"ProQuad", "mmrv"},
            {"Priorix", "mmr"}, {"M-M-RVaxPro", "mmr"}, {"Varilrix", "var"}, {"Varivax", "var"},
            {"Boostrix Polio", "tdap"}, {"Boostrix", "tdap"}, {"Covaxis", "tdap"}, {"Repevax", "tdap"}, {"Beyfortus", "rsv"},
            {"FSME-Immun", "FSME (Zecken)"}, {"Encepur", "FSME (Zecken)"}, {"Vaxigrip", "Grippe"}, {"Influvac", "Grippe"}, {"Fluenz", "Grippe"},
            {"Havrix", "Hepatitis A"}, {"Vaqta", "Hepatitis A"}, {"Gardasil", "HPV"}, {"Trumenba", "Meningokokken B"}};
    /** Steht nicht im Kalender bis zum Schulalter. */
    static final String[] OTHER = {"FSME (Zecken)", "Grippe", "Hepatitis A", "HPV", "Meningokokken B", "Meningokokken ACWY", "Andere Impfung"};
    private static final Pattern DAY = Pattern.compile("(?<![\\d.,/])([0-3]?\\d)[ .,/-]{1,3}([01]?\\d)[ .,/-]{1,3}((?:20)?\\d\\d)(?!\\d)");
    private static final Pattern LABEL = Pattern.compile("(?i)(?:ch[.,]? ?-? ?b[.,]?|charge(?:n)?(?:-?nr)?[.,]?|lot|ch[.,])(?: ?/ ?lot)?(?: ?nr)? ?[.:;,]* ?([A-Za-z0-9]{4,12})(?![A-Za-z])");
    /** Ohne Beschriftung nur, was Ziffern und Großbuchstaben mischt. */
    private static final Pattern PLAIN = Pattern.compile("(?<![A-Za-z0-9])(?=[A-Z0-9]*[A-Z])(?=(?:[A-Z]*\\d){3})[A-Z0-9]{5,10}(?![A-Za-z0-9])");

    private PassReader() {}

    /** Eine erkannte Zeile mit ihrem Platz im Bild. */
    static final class Line {
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right, bottom;
        String text = "";
    }

    static final class Found {
        String product = "", kind = "", charge = "";
        /** null = nicht erkannt. */
        LocalDate day;
        /** Zwei Durchgänge haben Verschiedenes gelesen oder der Tag passt nicht zum Kalender. */
        boolean unsure;
        /** Von Hand geprüft. Mit chosen steht auch die Dosis fest, sonst richtet sie sich weiter nach der Reihenfolge der Tage. */
        boolean checked, chosen;
        /** Dieselbe Impfung ist schon gespeichert, etwa weil die Seite zum zweiten Mal gelesen wird. */
        boolean known;
        /** Kennung aus Vaccines, leer = nicht im Kalender oder unklar. */
        String key = "";
    }

    private static final class Spot<T> {
        final T value;
        final int left, right, top, bottom;

        Spot(T value, Line l) {
            this.value = value;
            left = l.left;
            right = l.right;
            top = l.top;
            bottom = l.bottom;
        }

        int middle() {
            return (top + bottom) / 2;
        }

        int height() {
            return bottom - top;
        }
    }

    /** Ergebnis von Ocr.read als Zeilen. Weite Lücken trennen, denn im Ausweis stehen Spalten nebeneinander. */
    static List<Line> lines(byte[] raw) {
        return lines(raw, null);
    }

    /** Mit den Linien einer Tabelle bleibt auch getrennt, was in schmalen Spalten dicht beieinander steht. */
    static List<Line> lines(byte[] raw, Sheet sheet) {
        List<Line> l = new ArrayList<>();
        Line now = null;
        for (String s : new String(raw, StandardCharsets.UTF_8).split("\n")) {
            String[] p = s.split("\t", 7);
            if (p.length < 7 || Integer.parseInt(p[0]) < 15 || p[6].trim().isEmpty()) continue;
            int left = Integer.parseInt(p[1]), top = Integer.parseInt(p[2]), right = Integer.parseInt(p[3]), bottom = Integer.parseInt(p[4]);
            if (now == null || p[5].equals("1") || left - now.right > 2 * (bottom - top) || left < now.left || sheet != null && (p[6].trim().startsWith("|") || sheet.between(now.right, left, (top + bottom) / 2))) l.add(now = new Line());
            // Schräge Linien liest die Texterkennung als Strich mit.
            now.text += (now.text.isEmpty() ? "" : " ") + (sheet == null ? p[6].trim() : p[6].trim().replaceAll("^\\|+", ""));
            now.left = Math.min(now.left, left);
            now.top = Math.min(now.top, top);
            now.right = Math.max(now.right, right);
            now.bottom = Math.max(now.bottom, bottom);
        }
        return l;
    }

    static List<Found> find(List<Line> lines, LocalDate birth, LocalDate today) {
        List<Spot<String[]>> products = new ArrayList<>();
        List<Spot<LocalDate>> days = new ArrayList<>();
        List<Spot<String>> charges = new ArrayList<>(), plain = new ArrayList<>();
        for (Line l : lines) {
            String[] p = product(l.text);
            if (p != null) products.add(new Spot<>(p, l));
            LocalDate d = day(l.text, birth, today);
            if (d != null) days.add(new Spot<>(d, l));
            Matcher m = LABEL.matcher(l.text);
            if (m.find() && m.group(1).matches(".*\\d.*")) charges.add(new Spot<>(m.group(1).toUpperCase(Locale.ROOT), l));
            else if ((m = PLAIN.matcher(l.text)).find()) plain.add(new Spot<>(m.group(), l));
        }
        List<Found> out = new ArrayList<>();
        for (Spot<String[]> p : products) {
            Found f = new Found();
            f.product = p.value[0];
            f.kind = p.value[1];
            Spot<LocalDate> d = row(p, days, products);
            if (d != null) f.day = d.value;
            // Bei schiefen Fotos rutscht leicht das Datum der Nachbarzeile heran.
            if (d != null && Math.abs(d.middle() - p.middle()) > 3 * p.height()) f.unsure = true;
            Spot<String> c = sticker(p, charges, products);
            if (c == null) c = sticker(p, plain, products);
            if (c != null) f.charge = c.value;
            boolean same = false;
            for (Found o : out) same |= o.product.equals(f.product) && (o.day == null ? f.day == null && o.charge.equals(f.charge) : o.day.equals(f.day));
            if (!same) out.add(f);
        }
        return out;
    }

    /** Zweiter Durchgang mit einem anderen Verfahren: füllt Lücken und macht auf Widersprüche aufmerksam. */
    static void compare(List<Found> first, List<Found> second) {
        for (Found f : first) {
            Found o = null;
            for (Found x : second) {
                if (!x.product.equals(f.product)) continue;
                boolean charge = !f.charge.isEmpty() && f.charge.equals(x.charge), day = f.day != null && f.day.equals(x.day);
                if (charge || day) o = x;
            }
            if (o == null) continue;
            if (f.charge.isEmpty()) f.charge = o.charge;
            else if (!o.charge.isEmpty() && !o.charge.equals(f.charge)) f.unsure = true;
            if (f.day == null) f.day = o.day;
            else if (o.day != null && !o.day.equals(f.day)) f.unsure = true;
        }
    }

    /** Das Datum der eigenen Zeile. Liegt ein anderer Aufkleber näher daran, gehört es eher zu dem. */
    private static Spot<LocalDate> row(Spot<String[]> p, List<Spot<LocalDate>> days, List<Spot<String[]>> all) {
        Spot<LocalDate> best = null;
        for (Spot<LocalDate> d : days) {
            int gap = Math.abs(d.middle() - p.middle());
            if (gap <= 5 * p.height() && (best == null || gap < Math.abs(best.middle() - p.middle()))) best = d;
        }
        if (best == null) return null;
        // Zwei Aufkleber nebeneinander dürfen sich ein Datum teilen, zwei untereinander eher nicht.
        int mine = Math.abs(best.middle() - p.middle());
        for (Spot<String[]> o : all) if (o != p && Math.abs(o.middle() - p.middle()) > 2 * p.height() && 3 * Math.abs(o.middle() - best.middle()) < mine) return null;
        return best;
    }

    /** Die Charge steht auf demselben Aufkleber, also neben oder dicht unter dem Namen. */
    private static Spot<String> sticker(Spot<String[]> p, List<Spot<String>> charges, List<Spot<String[]>> all) {
        Spot<String> best = null;
        int near = Integer.MAX_VALUE;
        for (Spot<String> c : charges) {
            int gap = distance(p, c);
            if (c.middle() < p.top - p.height() || c.top - p.bottom > 4 * p.height() || gap >= near) continue;
            boolean other = false;
            for (Spot<String[]> o : all) other |= o != p && c.middle() >= o.top - o.height() / 2 && distance(o, c) < gap;
            if (other) continue;
            near = gap;
            best = c;
        }
        return near > 12 * p.height() ? null : best;
    }

    private static int distance(Spot<?> a, Spot<?> b) {
        int side = Math.max(0, Math.max(a.left - b.right, b.left - a.right));
        return side + Math.abs(a.middle() - b.middle());
    }

    /** Erstes glaubwürdiges Datum. Verfallsdaten liegen in der Zukunft und fallen so heraus. */
    static LocalDate day(String text, LocalDate birth, LocalDate today) {
        // Buchstaben, die zwischen Ziffern stehen, sind meist verlesen.
        String s = text.replaceAll("(?<=[\\d.,/])[Oo]|[Oo](?=[\\d.,/])", "0").replaceAll("(?<=[\\d.,/])[Il|]|[Il|](?=[\\d])", "1");
        Matcher m = DAY.matcher(s);
        while (m.find()) {
            int y = Integer.parseInt(m.group(3));
            try {
                LocalDate d = LocalDate.of(y < 100 ? 2000 + y : y, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
                if (!d.isBefore(birth) && !d.isAfter(today)) return d;
            } catch (DateTimeException ignored) {
                // Kein Datum, nur Ziffern mit Punkten.
            }
        }
        return null;
    }

    /** Bester Handelsname in der Zeile, auch mit einzelnen verlesenen Buchstaben. Bei Gleichstand gewinnt der längere. */
    static String[] product(String text) {
        String s = plain(text);
        String[] best = null;
        int score = 0;
        for (String[] p : PRODUCTS) {
            String name = plain(p[0]);
            int bad = within(name, s), may = name.length() >= 10 ? 2 : name.length() >= 7 ? 1 : 0;
            if (bad > may) continue;
            int points = 10 * name.length() - 25 * bad;
            if (points > score) {
                score = points;
                best = p;
            }
        }
        return best;
    }

    static String kind(String product) {
        for (String[] p : PRODUCTS) if (p[0].equalsIgnoreCase(product.trim())) return p[1];
        return "";
    }

    private static String plain(String s) {
        return s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Wie viele Buchstaben abweichen, wenn name irgendwo in text steht. */
    private static int within(String name, String text) {
        int[] row = new int[text.length() + 1];
        for (int i = 1; i <= name.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j <= text.length(); j++) {
                int keep = corner + (name.charAt(i - 1) == text.charAt(j - 1) ? 0 : 1);
                corner = row[j];
                row[j] = Math.min(keep, 1 + Math.min(row[j], row[j - 1]));
            }
        }
        int best = name.length();
        for (int v : row) best = Math.min(best, v);
        return best;
    }

    /** Reihe im Kalender, null = steht nicht darin. */
    static String series(String kind) {
        switch (kind) {
            case "six": case "pneu": case "menb": case "rota": case "mmrv": case "tdap": case "rsv":
                return "I-" + kind;
            case "mmr": case "var":
                return "I-mmrv";
            default:
                return null;
        }
    }

    /**
     * Ordnet nach Datum die nächste Dosis zu, zu der noch nichts gespeichert ist.
     * @param shots schon gespeicherte Impfungen: title = Kennung, text = Handelsname
     */
    static void assign(List<Found> found, List<Vaccines.Dose> doses, List<Thing> shots) {
        List<Found> l = new ArrayList<>(found);
        Collections.sort(l, (x, y) -> (x.day == null ? LocalDate.MAX : x.day).compareTo(y.day == null ? LocalDate.MAX : y.day));
        Set<String> used = new HashSet<>();
        for (Thing t : shots) take(used, t.title, kind(t.text));
        for (Found f : l) if (f.chosen && !f.key.isEmpty()) take(used, f.key, f.kind);
        for (Found f : l) {
            if (f.known) f.key = "";
            f.known = false;
            for (Thing t : shots) {
                if (f.day == null || t.at != f.day.toEpochDay() || !kind(t.text).equals(f.kind) || f.kind.isEmpty()) continue;
                f.known = true;
                f.unsure = false;
                f.key = t.title.startsWith("I-") ? t.title : "";
            }
            if (f.known || f.chosen) continue;
            String s = series(f.kind);
            f.key = "";
            if (s == null) continue;
            for (Vaccines.Dose d : doses) {
                if (!d.key.startsWith(s) || used.contains(d.key + part(f.kind)) || f.kind.equals("mmrv") && used.contains(d.key + "/var")) continue;
                f.key = d.key;
                // Deutlich zu früh oder über ein halbes Jahr später: möglich, aber oft ein Lesefehler.
                if (!f.checked && f.day != null && (f.day.isBefore(d.from.minusWeeks(3)) || f.day.isAfter(d.from.plusMonths(6)))) f.unsure = true;
                take(used, d.key, f.kind);
                break;
            }
        }
    }

    private static String part(String kind) {
        return kind.equals("var") ? "/var" : "";
    }

    private static void take(Set<String> used, String key, String kind) {
        if (!kind.equals("var")) used.add(key);
        if (kind.equals("var") || !kind.equals("mmr")) used.add(key + "/var");
    }

    /** Ob die Dosis erledigt ist. Masern, Mumps und Röteln ohne Windpocken sind erst der halbe Schritt. */
    static boolean complete(String key, List<Thing> shots) {
        boolean mmr = false, var = false;
        for (Thing t : shots) {
            if (!t.title.equals(key)) continue;
            String k = kind(t.text);
            if (!k.equals("mmr") && !k.equals("var")) return true;
            mmr |= k.equals("mmr");
            var |= k.equals("var");
        }
        return mmr && var;
    }
}
