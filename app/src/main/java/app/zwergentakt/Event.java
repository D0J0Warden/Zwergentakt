package app.zwergentakt;

import java.util.Locale;

/** Ein Tagebucheintrag außer Schlaf. Die Nummern stehen in gespeicherten Daten und bleiben fest. */
final class Event extends Item {
    static final int BOTTLE = 0, NURSING = 1, DIAPER = 2, TEMPERATURE = 3, MEDICINE = 4, SICK = 5, NOTE = 6,
            FOOD = 7, WEIGHT = 8, HEIGHT = 9, MILESTONE = 10, HEAD = 11, TOOTH = 12;
    static final String[] NAMES = {"Flasche", "Stillen", "Windel", "Temperatur", "Medikament", "Krankheit", "Notiz",
            "Beikost", "Gewicht", "Größe", "Meilenstein", "Kopfumfang", "Zahn"};
    static final String[] UNITS = {"ml", "Min", "", "°C", "", "", "", "", "kg", "cm", "", "cm", ""};
    /** Erlaubter Bereich der Zahl, null = keine Zahl. */
    static final double[][] LIMITS = {{1, 500}, {1, 120}, null, {34, 43}, null, null, null, null, {1, 40}, {30, 130}, null, {25, 60}, null};
    /** Feste Auswahl, null = freier Text. */
    static final String[][] CHOICES = {null, {"links", "rechts", "beide"}, {"nass", "voll", "nass und voll"}, null, null,
            null, null, null, null, null, null, null, null};
    /** Nur bei FOOD: steht als Zahl in value. */
    static final String[] TOLERATED = {"", "gut vertragen", "mag es noch nicht", "Reaktion"};

    /** Nur bei SICK: Vorschläge zum Antippen, mehrere sind möglich. */
    static final String[] SYMPTOMS = {"Fieber", "Husten", "Schnupfen", "Erbrechen", "Durchfall", "Ausschlag", "Ohrenweh", "Zahnen", "Nach Impfung"},
            MEASURES = {"Viel trinken", "Ruhe und Nähe", "Nasentropfen", "Fiebermittel", "Inhalieren", "Arztbesuch"};

    int type;
    long at;
    /** Nur bei SICK: Ende, 0 = dauert an. */
    long end;
    /** Bei SICK die höchste Temperatur, 0 = nicht eingetragen. */
    double value;
    /** Bei SICK die Symptome. */
    String text = "";
    /** Nur bei SICK: Maßnahmen. */
    String note = "";
    /** Nur bei MEDICINE: nach so vielen Stunden erinnern, 0 = gar nicht, und ob dabei der Wecker klingelt. */
    int again;
    boolean loud;

    static boolean valid(int type) {
        return type >= 0 && type < NAMES.length;
    }

    static String number(double v) {
        String s = String.format(T.locale(), "%.2f", v);
        return s.replaceAll("0+$", "").replaceAll("[.,]$", "");
    }

    /** Nur bei SICK: angefangene Kalendertage bis zum Ende oder bis jetzt. */
    int days(long now, java.time.ZoneId z) {
        long last = Math.max(at, end == 0 ? now : end - 1);
        return (int) (day(last, z).toEpochDay() - day(at, z).toEpochDay()) + 1;
    }

    static java.time.LocalDate day(long t, java.time.ZoneId z) {
        return java.time.Instant.ofEpochMilli(t).atZone(z).toLocalDate();
    }

    /** Eine Flasche ohne Menge steht für jedes Trinken. */
    String name() {
        if (Done.is(this)) return Done.name(this);
        if (Tile.is(this)) return Tile.name(this);
        return T.t(Calm.is(this) ? Calm.NAME : type == BOTTLE && value == 0 ? "Trinken" : NAMES[type]);
    }

    /** Alle Flaschen zusammen, zum Beispiel „3 Flaschen, 450 ml“. */
    static String bottles(int n, double ml) {
        return ml == 0 ? T.t("{0} Mal getrunken", n) : n == 1 ? T.t("1 Flasche, {0} ml", number(ml)) : T.t("{0} Flaschen, {1} ml", n, number(ml));
    }

    /** Kurzfassung für Listen, ohne den Namen der Art. */
    String detail() {
        if (Done.is(this)) return Done.detail(this);
        if (Tile.is(this)) return Tile.words(this);
        if (type == TOOTH) return Teeth.name(text);
        if (type == FOOD && !text.isEmpty() && value >= 1 && value < TOLERATED.length) return text + ", " + T.t(TOLERATED[(int) value]);
        if (type == SICK) {
            return T.list(text) + (value > 0 ? T.t("{0}höchstens {1} °C", text.isEmpty() ? "" : ", ", number(value)) : "") + (note.isEmpty() ? "" : T.t(". Maßnahmen: {0}", T.list(note)));
        }
        String v = LIMITS[type] == null || value == 0 ? "" : number(value) + " " + T.t(UNITS[type]), words = CHOICES[type] != null || Calm.is(this) ? T.list(text) : text;
        return v.isEmpty() ? words : text.isEmpty() ? v : v + ", " + words;
    }
}
