package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Wann am Tag die App bei GitHub nachsieht: ein- oder zweimal, zu Uhrzeiten in Minuten ab Mitternacht. */
final class Checks {
    static final int EVENING = 20 * 60, MORNING = 8 * 60;
    private static final long DAY = 24 * 3_600_000L;

    private Checks() {}

    /** Liest die gespeicherten Zeiten, sortiert und ohne doppelte. Fehlen sie, gilt 20 Uhr. */
    static int[] of(String saved) {
        int[] t = java.util.Arrays.stream(saved.split(",")).filter(x -> x.matches("\\d{1,4}")).mapToInt(Integer::parseInt)
                .filter(m -> m < 24 * 60).distinct().limit(2).sorted().toArray();
        return t.length == 0 ? new int[] {EVENING} : t;
    }

    static String text(int... times) {
        return times.length == 1 ? String.valueOf(times[0]) : times[0] + "," + times[1];
    }

    /** Ersetzt eine Zeit, i = Anzahl der Zeiten fügt eine an, -1 als Zeit nimmt sie weg. */
    static String with(int[] times, int i, int minutes) {
        StringBuilder s = new StringBuilder();
        for (int k = 0; k <= Math.min(times.length, 1); k++) {
            int m = k == i ? minutes : k < times.length ? times[k] : -1;
            if (m >= 0) s.append(s.length() == 0 ? "" : ",").append(m);
        }
        return text(of(s.toString()));
    }

    private static long at(LocalDate day, int minutes, ZoneId z) {
        return day.atTime(minutes / 60, minutes % 60).atZone(z).toInstant().toEpochMilli();
    }

    /** Die nächste Zeit nach now. */
    static long next(long now, int[] times, ZoneId z) {
        LocalDate day = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        for (int m : times) if (at(day, m, z) > now) return at(day, m, z);
        return at(day.plusDays(1), times[0], z);
    }

    /** Die letzte Zeit bis now. */
    static long last(long now, int[] times, ZoneId z) {
        LocalDate day = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        for (int i = times.length - 1; i >= 0; i--) if (at(day, times[i], z) <= now) return at(day, times[i], z);
        return at(day.minusDays(1), times[times.length - 1], z);
    }

    /** Wurde seit der letzten Zeit noch nicht nachgesehen? Eine zurückgestellte Uhr hält das Nachsehen nicht auf. */
    static boolean due(long looked, long now, int[] times, ZoneId z) {
        return looked < last(now, times, z) || looked > now + DAY;
    }
}
