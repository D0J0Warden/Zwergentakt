package app.lichtblick.schlummerzeit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Trinkmengen und Abstände aus den eigenen Einträgen. Ohne Android-Klassen. */
final class Feeding {
    /** Zwei Einträge innerhalb dieser Zeit sind eine Mahlzeit, etwa erst Brust, dann Flasche. */
    private static final long ONE_MEAL = 40 * SleepMath.MIN;
    private static final int DAYS = 7;

    /** Beginn der letzten Mahlzeit, 0 = keine. */
    long last;
    /** Erwartete nächste Mahlzeit, 0 = noch zu wenig Einträge. */
    long next;
    /** Mittlerer Abstand in ms, 0 = unbekannt. */
    long gap;
    int mealsToday;
    double mlToday;
    /** Mittlere Menge der vergangenen Tage mit Flasche, 0 = unbekannt. */
    double mlUsual;

    static boolean milk(Event e) {
        return e.type == Event.BOTTLE || e.type == Event.NURSING;
    }

    /** Beginn jeder Mahlzeit. events ist nach Zeit sortiert. */
    static List<Long> meals(List<Event> events, long from, long to) {
        List<Long> out = new ArrayList<>();
        long before = Long.MIN_VALUE / 2;
        for (Event e : events) {
            if (!milk(e) || e.at < from || e.at > to) continue;
            if (e.at - before > ONE_MEAL) out.add(e.at);
            before = e.at;
        }
        return out;
    }

    static Feeding of(List<Event> events, SleepMath.Settings s, long now, ZoneId z) {
        Feeding f = new Feeding();
        List<Long> meals = meals(events, now - DAYS * SleepMath.DAY, now);
        if (!meals.isEmpty()) f.last = meals.get(meals.size() - 1);
        List<Double> all = new ArrayList<>(), same = new ArrayList<>();
        boolean night = f.last != 0 && SleepMath.isNight(f.last, s, z);
        for (int i = 0; i + 1 < meals.size(); i++) {
            double min = (meals.get(i + 1) - meals.get(i)) / (double) SleepMath.MIN;
            // Größere Lücken sind meist vergessene Einträge.
            if (min > 12 * 60) continue;
            all.add(min);
            if (SleepMath.isNight(meals.get(i), s, z) == night) same.add(min);
        }
        List<Double> use = same.size() >= 4 ? same : all;
        if (use.size() >= 4) {
            f.gap = (long) (SleepMath.median(new ArrayList<>(use)) * SleepMath.MIN);
            f.next = f.last + f.gap;
        }
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        Map<LocalDate, Double> ml = ml(events, z);
        f.mlToday = ml.getOrDefault(today, 0.0);
        f.mealsToday = meals(events, today.atStartOfDay(z).toInstant().toEpochMilli(), now).size();
        double sum = 0;
        int days = 0;
        for (int i = 1; i <= DAYS; i++) {
            Double d = ml.get(today.minusDays(i));
            if (d == null) continue;
            sum += d;
            days++;
        }
        if (days >= 2) f.mlUsual = sum / days;
        return f;
    }

    /** Milliliter aus der Flasche je Kalendertag. */
    static Map<LocalDate, Double> ml(List<Event> events, ZoneId z) {
        Map<LocalDate, Double> m = new TreeMap<>();
        for (Event e : events) {
            if (e.type == Event.BOTTLE && e.value > 0) m.merge(Instant.ofEpochMilli(e.at).atZone(z).toLocalDate(), e.value, Double::sum);
        }
        return m;
    }
}
