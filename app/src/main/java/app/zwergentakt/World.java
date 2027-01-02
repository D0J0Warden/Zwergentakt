package app.zwergentakt;

import java.time.LocalDate;

/** Eine Szenerie des Schattentheaters mit allem, was dort lebt, und die Jahreszeiten dazu. */
final class World {
    final String name;
    /** Wer läuft, wer fliegt oder schwimmt, was im Hintergrund vorbeizieht. */
    final int[] walk, fly, props;
    final int sound;

    private World(String name, int sound, int[] walk, int[] fly, int[] props) {
        this.name = name;
        this.sound = sound;
        this.walk = walk;
        this.fly = fly;
        this.props = props;
    }

    static final int MEADOW = 0, WOOD = 1, SEA = 2, SPACE = 3, FARM = 4, CITY = 5, JUNGLE = 6, ICE = 7, FAIRYLAND = 8;
    static final World[] ALL = {
            new World("Wiese", Synth.CRICKETS, new int[] {Shade.HARE, Shade.HEDGEHOG, Shade.CAT, Shade.ELEPHANT, Shade.SNAIL}, new int[] {Shade.BIRD, Shade.BUTTERFLY}, new int[] {Shade.TREE, Shade.BUSH, Shade.TREE}),
            new World("Wald", Synth.FOREST, new int[] {Shade.FOX, Shade.DEER, Shade.HEDGEHOG, Shade.BEAR, Shade.SQUIRREL}, new int[] {Shade.OWL, Shade.BIRD}, new int[] {Shade.FIR, Shade.FIR, Shade.MUSHROOM, Shade.TREE}),
            new World("Meer", Synth.DEEP, new int[0], new int[] {Shade.FISH, Shade.TURTLE, Shade.WHALE, Shade.JELLY, Shade.FISH, Shade.OCTOPUS, Shade.SEAHORSE}, new int[] {Shade.WEED, Shade.BUSH, Shade.WEED}),
            new World("Weltall", Synth.SPACE, new int[] {Shade.ASTRONAUT, Shade.ROVER}, new int[] {Shade.ROCKET, Shade.PLANET, Shade.UFO, Shade.COMET}, new int[] {Shade.CRATER}),
            new World("Bauernhof", Synth.MORNING, new int[] {Shade.COW, Shade.HEN, Shade.SHEEP, Shade.TRACTOR, Shade.PIG, Shade.HORSE}, new int[] {Shade.BIRD, Shade.BUTTERFLY}, new int[] {Shade.BARN, Shade.TREE, Shade.BUSH}),
            new World("Stadt", Synth.CITY, new int[] {Shade.BUS, Shade.DOG, Shade.CAR, Shade.BIKE, Shade.FIRE}, new int[] {Shade.PLANE, Shade.HOTAIR, Shade.BIRD}, new int[] {Shade.HOUSE, Shade.TOWER, Shade.TREE}),
            new World("Dschungel", Synth.JUNGLE, new int[] {Shade.TIGER, Shade.MONKEY, Shade.CROC, Shade.ELEPHANT, Shade.SNAKE}, new int[] {Shade.PARROT, Shade.BUTTERFLY}, new int[] {Shade.PALM, Shade.FERN, Shade.BUSH, Shade.PALM}),
            new World("Eis und Schnee", Synth.ICE, new int[] {Shade.PENGUIN, Shade.POLAR, Shade.SEAL, Shade.PENGUIN, Shade.FOX}, new int[] {Shade.OWL, Shade.BIRD}, new int[] {Shade.IGLOO, Shade.ICEBERG, Shade.ICEBERG}),
            new World("Märchenland", Synth.FAIRYLAND, new int[] {Shade.UNICORN, Shade.PRINCESS, Shade.FROG, Shade.KNIGHT, Shade.WIZARD, Shade.DWARF, Shade.KING, Shade.WOLF, Shade.GOOSE, Shade.COACH}, new int[] {Shade.DRAGON, Shade.FAIRY, Shade.OWL, Shade.WITCH, Shade.GHOST}, new int[] {Shade.CASTLE, Shade.FIR, Shade.MUSHROOM, Shade.TREE})};

    static String[] names() {
        String[] s = new String[ALL.length];
        for (int i = 0; i < s.length; i++) s[i] = ALL[i].name;
        return s;
    }

    /** Alle Figuren ohne Wiederholung. */
    int[] cast() {
        java.util.LinkedHashSet<Integer> all = new java.util.LinkedHashSet<>();
        for (int k : walk) all.add(k);
        for (int k : fly) all.add(k);
        int[] l = new int[all.size()];
        int i = 0;
        for (int k : all) l[i++] = k;
        return l;
    }

    // ---------------------------------------------------------------- Jahreszeiten

    static final int AUTO = 0, NONE = 1, SPRING = 2, SUMMER = 3, AUTUMN = 4, WINTER = 5, EASTER = 6, LANTERN = 7, BIRTHDAY = 8;
    static final String[] SEASONS = {"Passend zum Datum", "Ohne", "Frühling", "Sommer", "Herbst", "Winter", "Ostern", "Laternenzeit", "Geburtstag"};

    /** birthday sagt, ob heute jemand Geburtstag hat. */
    static int season(LocalDate d, boolean birthday) {
        if (birthday) return BIRTHDAY;
        long toEaster = easter(d.getYear()).toEpochDay() - d.toEpochDay();
        if (toEaster >= -1 && toEaster <= 14) return EASTER;
        int m = d.getMonthValue();
        // Rund um den 11. November sind die Kinder mit Laternen unterwegs.
        if (m == 11 && d.getDayOfMonth() <= 14) return LANTERN;
        return m == 12 || m <= 2 ? WINTER : m <= 5 ? SPRING : m <= 8 ? SUMMER : AUTUMN;
    }

    /** Ostersonntag nach Gauß in der Fassung von Lichtenberg. */
    static LocalDate easter(int year) {
        int k = year / 100, m = 15 + (3 * k + 3) / 4 - (8 * k + 13) / 25, s = 2 - (3 * k + 3) / 4;
        int a = year % 19, d = (19 * a + m) % 30, r = (d + a / 11) / 29, og = 21 + d - r;
        int sz = 7 - (year + year / 4 + s) % 7, oe = 7 - (og - sz) % 7;
        return LocalDate.of(year, 3, 1).plusDays(og + oe - 1);
    }
}
