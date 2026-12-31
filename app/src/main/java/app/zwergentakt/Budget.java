package app.zwergentakt;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rechnet den Budgetplaner einer Familie: Kategorien, einzelne und regelmäßige Beträge, alles in Cent. */
final class Budget {
    static final int OUT = 0, IN = 1;
    /** Alle so viele Monate. */
    static final int[] EVERY = {1, 3, 6, 12};
    static final String[] RHYTHM = {"Jeden Monat", "Alle 3 Monate", "Alle 6 Monate", "Jedes Jahr"};
    static final String SAVE = "Sparen";
    static final String[] IDEAS = {"Lebensmittel", "Drogerie und Windeln", "Kleidung", "Wohnen", "Auto und Fahrten", "Kita und Schule", "Freizeit", SAVE};

    /** Ein Betrag an einem Tag, von Hand eingetragen oder aus einem regelmäßigen. */
    static final class Row {
        final Thing thing;
        final long day;

        Row(Thing thing, long day) {
            this.thing = thing;
            this.day = day;
        }

        boolean in() {
            return thing.state == IN;
        }

        boolean fixed() {
            return thing.kind.equals(Thing.FIXED);
        }
    }

    /** Alles aus einem Monat. */
    static final class Month {
        final YearMonth month;
        final List<Row> rows = new ArrayList<>();
        /** Ausgaben je Kategorie, leer = ohne Kategorie. */
        final Map<String, Long> spent = new HashMap<>();
        long in, out, fixed;

        Month(YearMonth month) {
            this.month = month;
        }

        long left() {
            return in - out;
        }

        long spent(String category) {
            return spent.getOrDefault(category, 0L);
        }
    }

    private Budget() {}

    static boolean is(Thing t) {
        return t.kind.equals(Thing.BUDGET) || t.kind.equals(Thing.COST) || t.kind.equals(Thing.FIXED);
    }

    static boolean is(org.json.JSONObject o) {
        String kind = o == null ? "" : o.optString("kind");
        return kind.equals(Thing.BUDGET) || kind.equals(Thing.COST) || kind.equals(Thing.FIXED);
    }

    static List<Thing> categories(List<Thing> all) {
        List<Thing> l = Life.of(all, Thing.BUDGET);
        l.sort((a, b) -> T.t(a.title).compareToIgnoreCase(T.t(b.title)));
        return l;
    }

    static Thing find(List<Thing> all, String id) {
        for (Thing t : all) if (t.id.equals(id)) return t;
        return null;
    }

    /** Die Kategorie eines Betrags, leer, wenn es sie nicht mehr gibt. */
    static String category(List<Thing> all, Thing t) {
        Thing c = t.log.isEmpty() ? null : find(all, t.log);
        return c != null && c.kind.equals(Thing.BUDGET) ? c.id : "";
    }

    static int every(Thing t) {
        int n = (int) t.value;
        for (int x : EVERY) if (x == n) return n;
        return 1;
    }

    /** Letzter Tag eines regelmäßigen Betrags, Long.MAX_VALUE = läuft weiter. */
    static long end(Thing t) {
        try {
            return t.text.isEmpty() ? Long.MAX_VALUE : Long.parseLong(t.text);
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    /** Der Tag in diesem Monat, -1 = dann nicht. Den 31. gibt es nicht immer, dann gilt der letzte Tag. */
    static long due(Thing t, YearMonth m) {
        if (t.at <= 0 || t.at > 10_000_000) return -1;
        LocalDate first = LocalDate.ofEpochDay(t.at);
        long gap = ChronoUnit.MONTHS.between(YearMonth.from(first), m);
        if (gap < 0 || gap % every(t) != 0) return -1;
        long day = m.atDay(Math.min(first.getDayOfMonth(), m.lengthOfMonth())).toEpochDay();
        return day > end(t) ? -1 : day;
    }

    /** Regelmäßiges zählt für den ganzen Monat, auch wenn der Tag noch kommt. */
    static Month month(List<Thing> all, YearMonth m) {
        Month r = new Month(m);
        long from = m.atDay(1).toEpochDay(), to = m.atEndOfMonth().toEpochDay();
        for (Thing t : all) {
            // Minus an einer Kategorie nimmt etwas zurück, zum Beispiel Pfand. Das gibt es nur bei einzelnen Ausgaben.
            if (t.count == 0 || t.count < 0 && !(t.kind.equals(Thing.COST) && t.state == OUT)) continue;
            long day = t.kind.equals(Thing.FIXED) ? due(t, m) : t.kind.equals(Thing.COST) && t.at >= from && t.at <= to ? t.at : -1;
            if (day >= 0) r.rows.add(new Row(t, day));
        }
        for (Row x : r.rows) {
            if (x.in()) {
                r.in += x.thing.count;
                continue;
            }
            r.out += x.thing.count;
            if (x.fixed()) r.fixed += x.thing.count;
            r.spent.merge(category(all, x.thing), (long) x.thing.count, Long::sum);
        }
        r.rows.sort((a, b) -> a.day != b.day ? Long.compare(b.day, a.day) : a.thing.id.compareTo(b.thing.id));
        return r;
    }

    /** Was in einem Monat gespart wurde: der Rest und alles unter „Sparen“. Ohne eingetragene Einnahmen zählt nur „Sparen“. */
    static long saved(List<Thing> all, Month m) {
        long put = 0;
        for (Thing c : Life.of(all, Thing.BUDGET)) if (c.title.equals(SAVE)) put += m.spent(c.id);
        return (m.in > 0 ? m.left() : 0) + put;
    }

    /** Der erste Monat mit einem Betrag, spätestens now. */
    static YearMonth first(List<Thing> all, YearMonth now) {
        long day = now.atDay(1).toEpochDay(), old = now.minusYears(50).atDay(1).toEpochDay();
        for (Thing t : all) if ((t.kind.equals(Thing.COST) || t.kind.equals(Thing.FIXED)) && t.count != 0 && t.at >= old) day = Math.min(day, t.at);
        return YearMonth.from(LocalDate.ofEpochDay(day));
    }

    /** Regelmäßiges, das in diesem Monat noch läuft oder später beginnt. */
    static List<Thing> running(List<Thing> all, YearMonth m) {
        List<Thing> l = Life.of(all, Thing.FIXED);
        l.removeIf(t -> end(t) < m.atDay(1).toEpochDay());
        l.sort((a, b) -> a.state != b.state ? b.state - a.state : T.t(a.title).compareToIgnoreCase(T.t(b.title)));
        return l;
    }

    /** Ob es vor diesem Monat schon zählte. Dann darf eine Änderung den alten Stand nicht verfälschen. */
    static boolean older(Thing t, YearMonth m) {
        return t.at < m.atDay(1).toEpochDay();
    }

    /** Beendet einen regelmäßigen Betrag ab diesem Monat, frühere Monate bleiben. */
    static void stop(Thing t, YearMonth m) {
        t.text = m.atDay(1).toEpochDay() - 1 + "";
    }

    /** Der erste Tag ab diesem Monat, an dem ein regelmäßiger Betrag wieder dran ist. */
    static long next(Thing t, YearMonth m) {
        for (int i = 0; i < 12; i++) {
            YearMonth x = m.plusMonths(i);
            long day = due(t, x);
            if (day >= 0) return day;
        }
        return Math.max(t.at, m.atDay(1).toEpochDay());
    }
}
