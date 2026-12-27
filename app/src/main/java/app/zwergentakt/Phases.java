package app.zwergentakt;

/**
 * Leichter und tiefer Schlaf, geschätzt aus Alter und Schlafdauer. Gemessen wird nichts.
 * Zykluslänge und Tiefschlafanteil: Louis u. a. 1997, 15 Kinder von 3 bis 24 Monaten. Davor: Grigg-Damberger 2016.
 */
final class Phases {
    static final String URL = "https://pubmed.ncbi.nlm.nih.gov/9381053/";
    /** Danach haben sich die Zyklen so weit verschoben, dass eine Uhrzeit nichts mehr aussagt. */
    static final int CYCLES = 3;
    private static final double[] MONTHS = {0, 3, 6, 9, 12, 18, 24, 34, 71}, LENGTH = {55, 55, 56, 65, 66, 69, 75, 75, 79},
            NIGHT = {.40, .33, .33, .35, .31, .32, .33, .33, .33}, DAY = {.40, .42, .51, .49, .45, .57, .47, .47, .47};
    /** Zykluslänge in Millisekunden, Beginn und Ende des Tiefschlafs darin. */
    final long cycle, from, to;

    Phases(double months, boolean night) {
        this(months, night, 1, 0);
    }

    /** Mit dem, was die Antworten der Eltern über dieses Kind gezeigt haben. */
    Phases(double months, boolean night, SleepMath.Settings s) {
        this(months, night, s.scale, s.later);
    }

    /** @param scale Zykluslänge im Verhältnis zum Durchschnitt, later = so viel später beginnt der Tiefschlaf, als Anteil des Zyklus */
    Phases(double months, boolean night, double scale, double later) {
        cycle = Math.round(at(LENGTH, months) * scale * SleepMath.MIN);
        double deep = at(night ? NIGHT : DAY, months);
        // Neugeborene beginnen mit aktivem Schlaf, der knapp die Hälfte des Zyklus dauert. Später kommt der Tiefschlaf nach
        // wenigen Minuten; das Sechstel davor ist eine eigene Annahme.
        double before = Math.max(.05, (months < 3 ? .45 : 1 / 6.0) + later);
        from = Math.round(cycle * before);
        to = Math.round(cycle * (before + deep));
    }

    /** Wann in diesem Schlaf geschätzt zum ersten Mal Tiefschlaf beginnt. */
    static long first(SleepMath.Sleep s, SleepMath.Settings set, java.time.ZoneId z) {
        return s.start + new Phases(SleepMath.age(set, s.start, z), SleepMath.isNight(s, set, z), set).from;
    }

    private static double at(double[] values, double months) {
        if (months <= MONTHS[0]) return values[0];
        for (int i = 1; i < MONTHS.length; i++) {
            if (months <= MONTHS[i]) return values[i - 1] + (values[i] - values[i - 1]) * (months - MONTHS[i - 1]) / (MONTHS[i] - MONTHS[i - 1]);
        }
        return values[values.length - 1];
    }

    /** Lässt sich so lange nach dem Einschlafen noch eine Phase schätzen? */
    boolean known(long slept) {
        return slept >= 0 && slept < CYCLES * cycle;
    }

    boolean deep(long slept) {
        long in = slept % cycle;
        return in >= from && in < to;
    }

    /** Millisekunden seit dem Einschlafen bis zum nächsten Wechsel. */
    long next(long slept) {
        long in = slept % cycle, base = slept - in;
        return base + (in < from ? from : in < to ? to : cycle + from);
    }

    /** Tiefschlaf in einem Schlaf dieser Länge. */
    long deepIn(long slept) {
        long rest = slept % cycle;
        return slept / cycle * (to - from) + Math.max(0, Math.min(rest, to) - from);
    }
}
