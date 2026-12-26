package app.lichtblick.schlummerzeit;

import java.util.List;

/** Stimmung nach dem Aufwachen. Die Nummern stehen in gespeicherten Daten und bleiben fest. */
final class Mood {
    static final String[] EMOJI = {"", "\uD83D\uDE04", "\uD83D\uDE0C", "\uD83D\uDE34", "\uD83D\uDE22"};
    static final String[] NAMES = {"", "Fröhlich", "Ruhig", "Noch müde", "Weinerlich"};

    private Mood() {}

    static boolean valid(int mood) {
        return mood >= 0 && mood < NAMES.length;
    }

    /** {Anzahl, davon Schläfchen, mittlere Schläfchendauer in ms} für eine Stimmung ab dem Zeitpunkt from. */
    static long[] count(List<SleepMath.Sleep> sleeps, int mood, long from, SleepMath.Settings s, java.time.ZoneId z) {
        long n = 0, naps = 0, sum = 0;
        for (SleepMath.Sleep x : sleeps) {
            if (x.mood != mood || x.end == 0 || x.start < from) continue;
            n++;
            if (SleepMath.isNight(x.start, s, z)) continue;
            naps++;
            sum += x.end - x.start;
        }
        return new long[] {n, naps, naps == 0 ? 0 : sum / naps};
    }
}
