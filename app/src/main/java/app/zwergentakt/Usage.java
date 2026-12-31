package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Zahlen für die freiwillige Rückmeldung, ohne alles, was ein Kind erkennbar macht. */
final class Usage {
    private static final int DAYS = 14;

    private Usage() {}

    /** @param s null, solange kein Geburtstag eingetragen ist */
    static String text(List<SleepMath.Sleep> sleeps, List<Event> events, int stock, SleepMath.Settings s, boolean shared, long now, ZoneId z) {
        StringBuilder b = new StringBuilder();
        if (s != null) {
            int m = (int) SleepMath.months(s.birthDay, now, z);
            b.append("Alter: ").append(m < 3 ? "unter 3 Monate" : m < 6 ? "3 bis 5 Monate" : m < 12 ? "6 bis 11 Monate" : m < 24 ? "1 Jahr" : "2 Jahre oder älter").append('\n');
        }
        long from = now - DAYS * SleepMath.DAY;
        Set<LocalDate> days = new HashSet<>();
        int slept = 0, milk = 0, diapers = 0;
        for (SleepMath.Sleep x : sleeps) {
            if (x.start < from) continue;
            slept++;
            days.add(Event.day(x.start, z));
        }
        for (Event e : events) {
            if (e.at < from) continue;
            if (e.type == Event.BOTTLE || e.type == Event.NURSING) milk++;
            if (e.type == Event.DIAPER) diapers++;
            days.add(Event.day(e.at, z));
        }
        b.append("Letzte ").append(DAYS).append(" Tage: an ").append(Math.min(DAYS, days.size())).append(" Tagen benutzt, ").append(slept).append(" Schlafzeiten, ")
                .append(milk).append(" Mahlzeiten, ").append(diapers).append(" Windeln\n");
        b.append("Inventar: ").append(stock == 0 ? "nicht benutzt" : "benutzt").append(", mit anderen geteilt: ").append(shared ? "an" : "aus").append('\n');
        List<Double> off = s == null ? new ArrayList<>() : misses(sleeps, s, from, z);
        if (off.size() < 5) return b.append("Genauigkeit: noch zu wenig Schlafzeiten").toString();
        int near = 0;
        for (double v : off) if (v <= 20) near++;
        // Das Prozentzeichen als Angabe: Mit zwei Zeichen im Muster stürzt die Fassung für den Computer ab.
        return b.append(String.format(Locale.GERMANY, "Genauigkeit: im Mittel %.0f Minuten neben der Berechnung, %.0f %s höchstens 20 Minuten (aus %d Schlafzeiten)",
                SleepMath.median(new ArrayList<>(off)), 100.0 * near / off.size(), "%", off.size())).toString();
    }

    /** Wie viele Minuten das Einschlafen neben der Vorhersage lag, die beim Aufwachen davor möglich war. */
    static List<Double> misses(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long from, ZoneId z) {
        List<Double> out = new ArrayList<>();
        for (int i = 1; i < sleeps.size(); i++) {
            SleepMath.Sleep x = sleeps.get(i), before = sleeps.get(i - 1);
            if (x.start < from || before.end == 0) continue;
            SleepMath.Forecast f = SleepMath.forecast(sleeps.subList(0, i), s, before.end, z);
            // Nachts und nach langen Lücken gibt es keine sinnvolle Vorhersage.
            if (f.plan.isEmpty() || x.start - before.end > f.max * SleepMath.MIN * 3 / 2) continue;
            out.add(Math.abs(x.start - f.plan.get(0).at) / (double) SleepMath.MIN);
        }
        return out;
    }
}
