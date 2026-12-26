package app.lichtblick.schlummerzeit;

import java.time.Instant;
import java.time.ZoneId;

/** Etwas im Vorrat: ein Beutel Muttermilch, eine Packung, ein von Hand eingetragener Verbrauch oder ein Wunsch auf der Einkaufsliste. Die Nummern stehen in gespeicherten Daten. */
final class Stock extends Item {
    static final int MILK = 0, DIAPERS = 1, FORMULA = 2, OTHER = 3, WISH = 4, USE = 5;
    static final String[] KINDS = {"Muttermilch", "Windeln", "Milchpulver", "Anderes", "Einkauf", "Verbrauch"};
    static final int FRIDGE = 0, FREEZER = 1, ICEBOX = 2, ROOM = 3, THAWED = 4, WARM = 5;
    static final String[] PLACES = {"Kühlschrank", "Gefriergerät", "Gefrierfach", "Zimmer", "Aufgetaut im Kühlschrank", "Aufgetaut im Zimmer"};
    private static final long HOUR = 60 * SleepMath.MIN;

    int kind;
    String title = "";
    /** ml, Gramm oder die Einheit aus unit. */
    double amount;
    /** Nur bei OTHER: Stück, Packung und so weiter. */
    String unit = "";
    /** Nur bei USE: Art des verbrauchten Vorrats; bei OTHER steht das Produkt in title. */
    int of;
    /** Abgepumpt oder gekauft. */
    long at;
    /** Nur bei MILK: Ort und seit wann dort. */
    int place;
    long moved;
    /** Inhalt des Bar- oder QR-Codes, sonst leer. */
    String code = "";
    /** Verbraucht, leer oder gekauft; 0 = noch da. */
    long used;
    /** Weggeschüttet statt gefüttert. */
    boolean wasted;
    /** Nachgezählt: amount ist der ganze Bestand und keine zusätzliche Packung. */
    boolean level;
    /** Nur bei FORMULA: Gramm Pulver je 100 ml. */
    double per;

    static boolean valid(int kind, int place) {
        return kind >= 0 && kind < KINDS.length && place >= 0 && place < PLACES.length;
    }

    boolean frozen() {
        return place == FREEZER || place == ICEBOX;
    }

    /**
     * Haltbar bis, nur bei MILK. Zeiten der Nationalen Stillkommission (2024): 4 Tage im Kühlschrank, 6 Monate bei -18 Grad,
     * 2 Wochen im Gefrierfach, aufgetaut 2 Tage gekühlt oder 2 Stunden im Zimmer. Frisch im Zimmer sind es 6 bis 8 Stunden, hier 6.
     */
    long until(ZoneId z) {
        switch (place) {
            case FREEZER:
                return Instant.ofEpochMilli(moved).atZone(z).plusMonths(6).toInstant().toEpochMilli();
            case ICEBOX:
                return moved + 14 * SleepMath.DAY;
            case ROOM:
                return at + 6 * HOUR;
            case THAWED:
                return moved + 2 * SleepMath.DAY;
            case WARM:
                return moved + 2 * HOUR;
            default:
                return at + 4 * SleepMath.DAY;
        }
    }

    /** Wohin die Milch von hier noch darf. Aufgetautes wird nie wieder eingefroren. */
    int[] moves(long now, ZoneId z) {
        if (now >= until(z)) return new int[0];
        if (frozen()) return new int[] {THAWED, WARM};
        if (place == THAWED) return new int[] {WARM};
        return place == ROOM ? new int[] {FRIDGE, FREEZER, ICEBOX} : place == FRIDGE ? new int[] {FREEZER, ICEBOX} : new int[0];
    }
}
