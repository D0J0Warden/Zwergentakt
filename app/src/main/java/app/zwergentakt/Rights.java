package app.zwergentakt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Was eine Rolle sieht und ändern darf, je Kategorie eine eigene Stufe. Steht als Thing.RIGHTS in der gemeinsamen Datei. */
final class Rights {
    static final int HIDE = 0, SEE = 1, TICK = 2, EDIT = 3;

    /** Eine Kategorie: für sich allein einstellbar, die Gruppe ordnet nur die Anzeige. */
    static final class Area {
        /** So steht sie in der Datei. */
        final String key;
        final String name, group;
        /** Bereich, zu dem sie in den Versionen 4.0 und 4.1 gehörte. */
        final String old;
        final int[] choices;

        Area(String key, String name, String group, String old, int[] choices) {
            this.key = key;
            this.name = name;
            this.group = group;
            this.old = old;
            this.choices = choices;
        }
    }

    static final List<Area> AREAS = new ArrayList<>();
    private static final Map<String, Integer> KINDS = new HashMap<>(), NAMES = new HashMap<>();
    /** Eine Seite kann zu mehreren Kategorien gehören, etwa das Tagebuch. Sie öffnet sich, wenn eine davon zu sehen ist. */
    private static final Map<Integer, List<Integer>> TABS = new HashMap<>();

    private static final int[] FULL = {HIDE, SEE, EDIT}, TICKS = {HIDE, SEE, TICK, EDIT}, VIEW = {HIDE, SEE}, ALWAYS = {SEE, EDIT};
    private static final String DAILY = "Tagebuch", HOME = "Alltag", HEALTH = "Termine und Gesundheit", CLASS = "Kita und Schule", TODO = "Aufgaben und To-dos", TEAM = "Familie", LEISURE = "Freizeit";

    // Die Nummern der Seiten stehen in MainActivity.
    static final int SLEEP = area("sleep", "Schlaf", DAILY, "sleep", FULL, 2, 3, 10);
    static final int DRINK = area("drink", "Trinken", DAILY, "sleep", FULL, 2, 3);
    static final int PUMP = area("pump", "Abpumpen", DAILY, "sleep", FULL, 29);
    static final int FOOD = area("food", "Essen", DAILY, "sleep", FULL, 2, 3, 15);
    static final int DIAPER = area("diaper", "Windeln", DAILY, "sleep", FULL, 2, 3);
    static final int POTTY = area("potty", "Töpfchen", DAILY, "sleep", FULL, 30);
    static final int NOTE = area("note", "Notiz", DAILY, "sleep", FULL, 2);
    static final int CRY = area("cry", "Weinen", DAILY, "sleep", FULL, 2, 26);
    static final int TILE = area("tile", "Eigene Kacheln", DAILY, "sleep", FULL, 2, 53);

    static final int STOCK = area("stock", "Vorrat und Inventar", HOME, "sleep", FULL, 18);
    static final int RITUAL = area("ritual", "Abendritual", HOME, "sleep", VIEW, 25);
    static final int SHIFT = area("shift", "Zeitumstellung und Reise", HOME, "sleep", VIEW, 17);
    static final int DUTY = area("duty", "Nachtdienst", HOME, "sleep", VIEW, 27);
    static final int HANDOVER = area("handover", "Übergabe", HOME, "sleep", VIEW, 21);
    static final int SITTER = area("sitter", "Babysitter-Ansicht", HOME, "sleep", VIEW, 16);
    static final int WEEK = area("week", "Wochenrückblick", HOME, "sleep", VIEW, 22);
    /** Gehört bei einer Übergabe zum Tagebuch, siehe Hand.share. */
    static final int ABOUT = area("about", AboutPage.NAME, HOME, "sleep", FULL, 80);
    static final int PAUSE = area("pause", "Auszeit", HOME, "sleep", FULL, 46);

    static final int INFO = area("info", "Notfallkarte", HEALTH, "dates", ALWAYS);
    static final int DATES = area("visits", "Termine", HEALTH, "dates", FULL, 12);
    static final int CHECKUPS = area("checkups", "U-Untersuchungen", HEALTH, "dates", FULL, 12);
    static final int VACCINES = area("vaccines", "Impfkalender", HEALTH, "dates", FULL, 13);
    static final int PASS = area("pass", "Impfausweis", HEALTH, "dates", FULL, 47);
    static final int SICK = area("sick", "Krankheit", HEALTH, "dates", FULL, 2);
    static final int TEMPERATURE = area("temperature", "Temperatur", HEALTH, "dates", FULL, 2);
    static final int MEDICINE = area("medicine", "Medikament", HEALTH, "dates", FULL, 2, 3);
    static final int GROWTH = area("growth", "Wachstum", HEALTH, "dates", FULL, 2, 14);
    static final int TEETH = area("teeth", "Zahnkalender", HEALTH, "dates", FULL, 2, 19);
    static final int MILESTONE = area("milestone", "Meilenstein", HEALTH, "dates", FULL, 2);
    static final int MIDWIFE = area("midwife", "Hebamme", HEALTH, "dates", FULL, 49);
    static final int FIRST = area("first", "Die ersten Wochen", HEALTH, "dates", FULL, 48);
    static final int REPORT = area("report", "Bericht für die Kinderarztpraxis", HEALTH, "dates", VIEW);

    static final int DAYCARE = area("daycare", "Kita", CLASS, "school", FULL, 33, 74);
    static final int TIMETABLE = area("timetable", "Stundenplan", CLASS, "school", FULL, 34);
    static final int HOMEWORK = area("homework", "Hausaufgaben", CLASS, "school", FULL, 35);
    static final int EXAMS = area("exams", "Klassenarbeiten und Prüfungen", CLASS, "school", FULL, 60);
    static final int MEALS = area("meals", "Speiseplan", CLASS, "school", FULL, 58);
    static final int HOLIDAYS = area("holidays", "Schulferien", CLASS, "school", FULL, 59);
    static final int EVENINGS = area("evenings", "Elternabende und Fristen", CLASS, "school", VIEW, 63);

    static final int HABITS = area("habits", "To-do-Liste", TODO, "chores", TICKS, 28);
    static final int CHORES = area("stars", "Aufgaben und Sterne", TODO, "chores", TICKS, 36);
    static final int JOBS = area("jobs", "Aufgabenverteilung", TODO, "chores", TICKS, 56);
    static final int CARDS = area("cards", "Bildkarten", TODO, "chores", FULL, 31);
    static final int SAND = area("sand", "Sanduhr", TODO, "chores", VIEW, 40);

    static final int BOARD = area("board", "Familienpinnwand", TEAM, "family", FULL, 55);
    static final int POLLS = area("polls", "Abstimmungen", TEAM, "family", FULL, 57);
    static final int SHOP = area("shop", "Einkaufslisten", TEAM, "shop", FULL, 62);
    static final int DINNER = area("dinner", DinnerPage.NAME, TEAM, "shop", FULL, 78);
    static final int BINS = area("bins", BinPage.NAME, TEAM, "family", TICKS, 79);
    static final int TRIPS = area("trips", "Reise-Packlisten", TEAM, "family", TICKS, 69);

    static final int FAMILY_DATES = area("familydates", "Alle Termine", TEAM, "family", FULL, 71);
    /** Geht nur Eltern etwas an, bis sie es für eine Rolle freigeben, siehe hidden. */
    static final int BUDGET = area("budget", "Budgetplaner", TEAM, "family", FULL, 72);

    static final int HOBBIES = area("hobbies", "Hobbys", LEISURE, "free", TICKS, 45);
    static final int ALBUM = area("album", "Album", LEISURE, "free", FULL, 20);
    static final int WISHES = area("wishes", "Wunschliste", LEISURE, "free", FULL, 42);
    /** Sehen Eltern und Großeltern, ein Kind nicht. Auch das bleibt verborgen, bis Eltern es freigeben. */
    static final int GIFTS = area("gifts", "Geschenkliste", LEISURE, "free", FULL, 76);
    static final int WORDS = area("words", "Wörter und Sprüche", LEISURE, "free", FULL, 32);
    static final int MONEY = area("pocket", "Taschengeld", LEISURE, "money", FULL, 37);
    static final int MEDIA = area("media", "Medienzeit", LEISURE, "money", FULL, 38);

    private static int area(String key, String name, String group, String old, int[] choices, int... tabs) {
        int n = AREAS.size();
        AREAS.add(new Area(key, name, group, old, choices));
        NAMES.put(name, n);
        for (int t : tabs) TABS.computeIfAbsent(t, k -> new ArrayList<>()).add(n);
        return n;
    }

    private static void kinds(int area, String... all) {
        for (String s : all) KINDS.put(s, area);
    }

    private static void names(int area, String... all) {
        for (String s : all) NAMES.put(s, area);
    }

    static {
        kinds(SLEEP, Thing.CHECK);
        kinds(POTTY, Thing.POTTY);
        kinds(TILE, Thing.TILE);
        kinds(PAUSE, Thing.TREAT, Thing.PAUSE);
        kinds(INFO, Thing.INFO);
        kinds(ABOUT, Thing.LIKES, Thing.TRAIT);
        kinds(PASS, Thing.SHOT, Thing.PASS);
        kinds(MIDWIFE, Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE);
        kinds(FIRST, Thing.FIRST);
        kinds(DAYCARE, Thing.PACK, Thing.CLOSED, Thing.PICKUP, Thing.PAPER, Thing.LETTER);
        kinds(TIMETABLE, Thing.SCHOOL);
        // Arbeiten und Prüfungen sind dieselbe Art, siehe area(Thing).
        kinds(HOMEWORK, Thing.TASK);
        kinds(MEALS, Thing.MEAL);
        kinds(HOLIDAYS, Thing.LAND, Thing.OFF);
        kinds(EVENINGS, Thing.EVENING, Thing.DUE);
        kinds(HABITS, Thing.HABIT);
        kinds(CHORES, Thing.CHORE, Thing.REWARD);
        kinds(JOBS, Thing.JOB);
        kinds(CARDS, Thing.ROUTINE);
        kinds(BOARD, Thing.PIN);
        kinds(POLLS, Thing.POLL, Thing.VOTE);
        kinds(SHOP, Thing.SHOP);
        kinds(DINNER, Thing.DINNER, Thing.RECIPE);
        kinds(BINS, Thing.BIN);
        kinds(TRIPS, Thing.TRIP, Thing.GEAR);
        kinds(FAMILY_DATES, Thing.DATE, Thing.BIRTH);
        kinds(BUDGET, Thing.BUDGET, Thing.COST, Thing.FIXED);
        kinds(HOBBIES, Thing.HOBBY);
        kinds(ALBUM, Thing.MEMORY);
        kinds(WISHES, Thing.WISH);
        kinds(GIFTS, Thing.GIFT);
        kinds(WORDS, Thing.WORD, Thing.QUOTE);
        kinds(MONEY, Thing.MONEY, Thing.ALLOWANCE);
        kinds(MEDIA, Thing.MEDIA, Thing.LIMIT);

        // Weitere Menüpunkte, Namen wie in Menus und Event.
        names(SLEEP, "Stimmung", "Ablauf");
        names(DRINK, "Flasche", "Stillen");
        names(FOOD, "Beikost", "Beikost-Liste");
        names(DIAPER, "Windel", "Windel nass", "Windel voll");
        names(DATES, "Termine und U-Untersuchungen");
        names(GROWTH, "Gewicht", "Größe", "Kopfumfang", "Wachstumskurven");
        names(TEETH, "Zahn");
        names(HOMEWORK, "Hausaufgaben und Arbeiten");
        names(DAYCARE, Place.FAMILY);
    }

    /** Alle beginnen beim Ansehen, das passt auch für eine neue Rolle. Nur Budgetplaner und Geschenkliste beginnen verborgen. */
    final int[] levels = new int[AREAS.size()];
    /** Statt der üblichen Seiten nur Kacheln mit dem, was die Rolle sehen darf. */
    boolean plain;

    Rights() {
        java.util.Arrays.fill(levels, SEE);
        for (int i = 0; i < levels.length; i++) if (secret(i)) levels[i] = HIDE;
    }

    /** Diese Kategorien blenden auch feste Rollen aus, die sonst alles ansehen dürfen. */
    static boolean secret(int area) {
        return area == BUDGET || area == GIFTS;
    }

    /** Womit das Anpassen einer festen Rolle beginnt: mit dem, was sie auch ohne Anpassung darf. */
    static Rights standard(int role) {
        Rights r = new Rights();
        if (role == Role.CARER) r.levels[SLEEP] = r.levels[GIFTS] = EDIT;
        if (role == Role.CHILD) {
            for (int i = 0; i < r.levels.length; i++) r.set(i, HIDE);
            for (int i : new int[] {TIMETABLE, MEALS, DINNER, HOLIDAYS, FAMILY_DATES}) r.levels[i] = SEE;
            for (int i : new int[] {HABITS, CHORES, JOBS, HOBBIES, TRIPS, BINS}) r.levels[i] = TICK;
            for (int i : new int[] {HOMEWORK, EXAMS, BOARD, POLLS, WISHES}) r.levels[i] = EDIT;
            r.plain = true;
        }
        return r;
    }

    /** Diese Rechte und je Kategorie das, was andere zusätzlich erlauben. null = sie erlauben nichts zusätzlich. */
    Rights with(List<Rights> others) {
        Rights r = read(text());
        boolean more = false;
        for (Rights o : others) for (int i = 0; i < levels.length; i++) if (o.levels[i] > r.levels[i]) {
            r.levels[i] = o.levels[i];
            more = true;
        }
        return more ? r : null;
    }

    /** Setzt eine Stufe. Gibt es sie bei dieser Kategorie nicht, gilt die nächste darunter, sonst die kleinste. */
    void set(int area, int level) {
        int[] all = AREAS.get(area).choices;
        int best = all[0];
        for (int c : all) if (c <= level) best = c;
        levels[area] = best;
    }

    /**
     * Aus dem Text der Datei. Fehlt eine Kategorie, gilt der frühere gemeinsame Bereich der Versionen 4.0 und 4.1, sonst das Ansehen. Budgetplaner und Geschenkliste bleiben dann verborgen.
     */
    static Rights read(String text) {
        Rights r = new Rights();
        Map<String, Integer> all = new HashMap<>();
        for (String line : text.split("\n")) {
            int at = line.indexOf('=');
            if (at < 0) continue;
            String key = line.substring(0, at), value = line.substring(at + 1);
            if (value.matches("[0-3]")) all.put(key, Integer.parseInt(value));
        }
        r.plain = all.getOrDefault("plain", 0) != 0;
        for (int i = 0; i < r.levels.length; i++) {
            Area a = AREAS.get(i);
            int before = all.getOrDefault(a.old, SEE);
            // Diese Einträge zeigte früher der eine Bereich, ändern ließ sie der andere.
            if (i >= SICK && i <= MILESTONE && before > HIDE) before = all.getOrDefault("sleep", SEE) == EDIT ? EDIT : SEE;
            r.set(i, all.getOrDefault(a.key, secret(i) ? HIDE : before));
        }
        return r;
    }

    /** Nimmt aus dem bisherigen Text die Kategorien dazu, die im neuen ganz fehlen. Apps vor 6.0 lassen beim Speichern weg, was sie nicht kennen. */
    static String keep(String was, String now) {
        java.util.Set<String> have = new java.util.HashSet<>();
        for (String line : now.split("\n")) have.add(line.split("=")[0]);
        StringBuilder b = new StringBuilder(now);
        for (String line : was.split("\n")) if (line.indexOf('=') > 0 && !have.contains(line.split("=")[0])) b.append('\n').append(line);
        return b.toString();
    }

    String text() {
        StringBuilder b = new StringBuilder("plain=" + (plain ? 1 : 0));
        for (int i = 0; i < levels.length; i++) b.append('\n').append(AREAS.get(i).key).append('=').append(levels[i]);
        return b.toString();
    }

    /** Die Kategorie einer Art von Einträgen. */
    static int area(String kind) {
        return KINDS.getOrDefault(kind, NOTE);
    }

    static int area(Thing t) {
        return Exams.is(t) ? EXAMS : area(t.kind);
    }

    static int area(Event e) {
        if (Done.is(e)) return Done.job(e) ? JOBS : HABITS;
        if (Tile.is(e)) return TILE;
        if (Calm.is(e)) return CRY;
        switch (e.type) {
            case Event.BOTTLE:
            case Event.NURSING:
                return DRINK;
            case Event.DIAPER:
                return DIAPER;
            case Event.FOOD:
                return FOOD;
            case Event.TEMPERATURE:
                return TEMPERATURE;
            case Event.MEDICINE:
                return MEDICINE;
            case Event.SICK:
                return SICK;
            case Event.WEIGHT:
            case Event.HEIGHT:
            case Event.HEAD:
                return GROWTH;
            case Event.MILESTONE:
                return MILESTONE;
            case Event.TOOTH:
                return TEETH;
            default:
                return NOTE;
        }
    }

    /** Wozu ein Termin gehört. U-Untersuchung und Impfungen können zusammenliegen. */
    static Set<Integer> areas(Appointment a, List<Thing> things) {
        Set<Integer> all = new HashSet<>();
        if (Hobby.of(things, a.title) != null) all.add(HOBBIES);
        else for (String part : Visit.parts(a.title)) all.add(Visit.checkup(part) >= 0 ? CHECKUPS : part.startsWith(Visit.VACCINE) ? VACCINES : DATES);
        if (all.isEmpty()) all.add(DATES);
        return all;
    }

    /** Diese Angaben verwalten nur Eltern, und jeder darf sie lesen, denn die App braucht sie. */
    static boolean system(String kind) {
        return kind.equals(Thing.ROLE) || kind.equals(Thing.RIGHTS) || kind.equals(Thing.HOME) || kind.equals(Thing.PERSON) || kind.equals(Thing.KEY) || kind.equals(Thing.ORG) || kind.equals(Thing.LINK) || kind.equals(Thing.ASK);
    }

    int level(String kind) {
        int area = area(kind);
        return system(kind) ? SEE : area == EVENINGS ? Math.min(SEE, levels[area]) : levels[area];
    }

    int level(Thing t) {
        return Exams.is(t) ? levels[EXAMS] : level(t.kind);
    }

    /** Ob ein Menüpunkt zu sehen ist. */
    boolean shows(String name) {
        // Die Seite zeigt beides, je nachdem was erlaubt ist.
        if (name.equals("Termine und U-Untersuchungen")) return opens(12);
        // Dahinter steht die Auswahl aus dem Tagebuch.
        if (name.equals("Mehr eintragen")) return opens(2);
        Integer area = NAMES.get(name);
        return area == null || levels[area] > HIDE;
    }

    /** Ob sich über einen Menüpunkt etwas eintragen lässt. */
    boolean enters(String name) {
        if (name.equals("Mehr eintragen")) {
            for (int i : TABS.get(2)) if (i != SLEEP && levels[i] == EDIT) return true;
            return false;
        }
        Integer area = NAMES.get(name);
        return area == null || levels[area] == EDIT;
    }

    boolean opens(int tab) {
        List<Integer> all = TABS.get(tab);
        if (all == null) return true;
        for (int i : all) if (levels[i] > HIDE) return true;
        return false;
    }

    /** Diese Seiten und Menüpunkte gehören zu einer Familie, alle anderen zu einem Kind. */
    static boolean team(int tab) {
        return tab == 55 || tab == 56 || tab == 57 || tab == 62 || tab == 69 || tab == 71 || tab == 72 || tab == 73 || tab == 74 || tab == 78 || tab == 79;
    }

    static boolean team(String name) {
        return name.equals(Place.NAME) || name.equals(Place.FAMILY) || name.equals("Familienpinnwand") || name.equals("Aufgabenverteilung") || name.equals("Abstimmungen") || name.equals("Einkaufslisten") || name.equals(DinnerPage.NAME) || name.equals(BinPage.NAME) || name.equals("Reise-Packlisten") || name.equals("Alle Termine") || name.equals("Budgetplaner");
    }

    /** Die Beschreibung einer selbst angelegten Rolle, null = gelöscht. */
    static Thing of(List<Thing> all, String id) {
        for (Thing t : all) if (t.kind.equals(Thing.RIGHTS) && t.id.equals(id)) return t;
        return null;
    }
}
