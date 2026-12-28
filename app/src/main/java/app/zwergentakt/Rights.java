package app.zwergentakt;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Was eine selbst angelegte Rolle sieht und ändern darf, je Bereich eine Stufe. Steht als Thing.RIGHTS in der gemeinsamen Datei. */
final class Rights {
    static final int HIDE = 0, SEE = 1, TICK = 2, EDIT = 3;
    static final int SLEEP = 0, DATES = 1, SCHOOL = 2, CHORES = 3, FAMILY = 4, SHOP = 5, FREE = 6, MONEY = 7;
    /** Die Reihenfolge ist die der Bereiche oben. */
    static final String[] AREAS = {"Schlaf, Tagebuch und Vorrat", "Termine und Entwicklung", "Kita und Schule", "Aufgaben und To-dos", "Pinnwand und Abstimmungen", "Einkaufslisten", "Hobbys, Album und Wünsche", "Taschengeld und Medienzeit"};
    /** So stehen die Bereiche in der Datei. */
    private static final String[] KEYS = {"sleep", "dates", "school", "chores", "family", "shop", "free", "money"};
    /** Übliche Stufen für eine neue Rolle. */
    private static final int[] USUAL = {SEE, SEE, SEE, TICK, EDIT, EDIT, SEE, HIDE};

    private static final Map<String, Integer> KINDS = new HashMap<>(), NAMES = new HashMap<>();
    private static final Map<Integer, Integer> TABS = new HashMap<>();

    private static void kinds(int area, String... all) {
        for (String s : all) KINDS.put(s, area);
    }

    private static void names(int area, String... all) {
        for (String s : all) NAMES.put(s, area);
    }

    private static void tabs(int area, int... all) {
        for (int t : all) TABS.put(t, area);
    }

    static {
        // Alles andere gehört zum Tagebuch.
        kinds(DATES, Thing.INFO, Thing.SHOT, Thing.PASS, Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE, Thing.FIRST);
        kinds(SCHOOL, Thing.PACK, Thing.CLOSED, Thing.PICKUP, Thing.PAPER, Thing.SCHOOL, Thing.TASK, Thing.MEAL, Thing.LAND, Thing.OFF, Thing.EVENING, Thing.DUE);
        kinds(CHORES, Thing.JOB, Thing.CHORE, Thing.REWARD, Thing.HABIT, Thing.ROUTINE);
        kinds(FAMILY, Thing.PIN, Thing.POLL, Thing.VOTE);
        kinds(SHOP, Thing.SHOP);
        kinds(FREE, Thing.HOBBY, Thing.MEMORY, Thing.WISH, Thing.WORD, Thing.QUOTE);
        kinds(MONEY, Thing.MONEY, Thing.ALLOWANCE, Thing.MEDIA, Thing.LIMIT);

        names(SLEEP, "Flasche", "Stillen", "Windel", "Windel nass", "Windel voll", "Essen", "Beikost", "Trinken", "Mehr eintragen", "Weinen", "Notiz", "Stimmung", "Ablauf", "Abpumpen", "Töpfchen", "Beikost-Liste",
                "Vorrat und Inventar", "Nachtdienst", "Übergabe", "Babysitter-Ansicht", "Wochenrückblick", "Zeitumstellung und Reise", "Abendritual", "Eigene Kacheln");
        names(DATES, "Medikament", "Krankheit", "Temperatur", "Gewicht", "Größe", "Kopfumfang", "Zahn", "Meilenstein", "Die ersten Wochen", "Hebamme", "Termine und U-Untersuchungen", "Impfkalender", "Impfausweis", "Zahnkalender",
                "Wachstumskurven", "Bericht für die Kinderarztpraxis");
        names(SCHOOL, "Stundenplan", "Hausaufgaben und Arbeiten", "Klassenarbeiten und Prüfungen", "Schulferien", "Speiseplan", "Elternabende und Fristen", "Kita");
        names(CHORES, "To-do-Liste", "Aufgaben und Sterne", "Aufgabenverteilung", "Bildkarten", "Sanduhr");
        names(FAMILY, "Familienpinnwand", "Abstimmungen");
        names(SHOP, "Einkaufslisten");
        names(FREE, "Hobbys", "Album", "Wunschliste", "Wörter und Sprüche");
        names(MONEY, "Taschengeld", "Medienzeit");

        // Die Nummern der Seiten stehen in MainActivity.
        tabs(SLEEP, 2, 3, 10, 15, 16, 17, 18, 21, 22, 25, 27, 29, 30, 53);
        tabs(DATES, 12, 13, 14, 19, 47, 48, 49);
        tabs(SCHOOL, 33, 34, 35, 58, 59, 60, 63);
        tabs(CHORES, 28, 31, 36, 40, 56);
        tabs(FAMILY, 55, 57);
        tabs(SHOP, 62);
        tabs(FREE, 20, 32, 42, 45);
        tabs(MONEY, 37, 38);
    }

    final int[] levels = USUAL.clone();
    /** Statt der üblichen Seiten nur Kacheln mit dem, was die Rolle sehen darf. */
    boolean plain;

    /** Womit das Anpassen einer festen Rolle beginnt: mit dem, was sie auch ohne Anpassung darf. */
    static Rights standard(int role) {
        Rights r = new Rights();
        int[] l = role == Role.CARER ? new int[] {EDIT, SEE, EDIT, EDIT, EDIT, EDIT, EDIT, SEE}
                : role == Role.CHILD ? new int[] {HIDE, HIDE, EDIT, TICK, EDIT, SEE, EDIT, SEE} : new int[] {SEE, SEE, SEE, SEE, SEE, SEE, SEE, SEE};
        System.arraycopy(l, 0, r.levels, 0, l.length);
        r.plain = role == Role.CHILD;
        return r;
    }

    /** Aus dem Text der Datei. Fehlt ein Bereich, bleibt er zum Ansehen. */
    static Rights read(String text) {
        Rights r = new Rights();
        java.util.Arrays.fill(r.levels, SEE);
        for (String line : text.split("\n")) {
            int at = line.indexOf('=');
            if (at < 0) continue;
            String key = line.substring(0, at), value = line.substring(at + 1);
            if (!value.matches("[0-3]")) continue;
            if (key.equals("plain")) r.plain = !value.equals("0");
            for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) r.levels[i] = Integer.parseInt(value);
        }
        return r;
    }

    String text() {
        StringBuilder b = new StringBuilder("plain=" + (plain ? 1 : 0));
        for (int i = 0; i < KEYS.length; i++) b.append('\n').append(KEYS[i]).append('=').append(levels[i]);
        return b.toString();
    }

    /** Der Bereich einer Art von Einträgen. */
    static int area(String kind) {
        return KINDS.getOrDefault(kind, SLEEP);
    }

    int level(String kind) {
        // Diese Angaben verwalten nur Eltern.
        if (kind.equals(Thing.ROLE) || kind.equals(Thing.RIGHTS) || kind.equals(Thing.HOME) || kind.equals(Thing.PERSON) || kind.equals(Thing.KEY) || kind.equals(Thing.EVENING) || kind.equals(Thing.DUE)) return Math.min(SEE, levels[SCHOOL]);
        return levels[area(kind)];
    }

    /** Ob ein Menüpunkt zu sehen ist. */
    boolean shows(String name) {
        Integer area = NAMES.get(name);
        return area == null || levels[area] > HIDE;
    }

    boolean opens(int tab) {
        Integer area = TABS.get(tab);
        return area == null || levels[area] > HIDE;
    }

    /** Diese Seiten und Menüpunkte gehören zu einer Familie, alle anderen zu einem Kind. */
    static boolean team(int tab) {
        return tab == 55 || tab == 56 || tab == 57 || tab == 62;
    }

    static boolean team(String name) {
        return name.equals("Familienpinnwand") || name.equals("Aufgabenverteilung") || name.equals("Abstimmungen") || name.equals("Einkaufslisten");
    }

    /** Abhaken gibt es nur bei Aufgaben. */
    static int[] choices(int area) {
        return area == CHORES ? new int[] {HIDE, SEE, TICK, EDIT} : new int[] {HIDE, SEE, EDIT};
    }

    /** Die Beschreibung einer selbst angelegten Rolle, null = gelöscht. */
    static Thing of(List<Thing> all, String id) {
        for (Thing t : all) if (t.kind.equals(Thing.RIGHTS) && t.id.equals(id)) return t;
        return null;
    }
}
