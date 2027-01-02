package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Was auf den Seiten Heute, Tagebuch und Orga steht: eine Empfehlung je Altersstufe und die eigene Auswahl.
 * Die Namen sind dieselben wie auf den Seiten und stehen so in gespeicherten Daten.
 */
final class Menus {
    static final int BABY = 0, TODDLER = 1, KINDERGARTEN = 2, SCHOOL = 3;
    static final String[] STAGES = {"Baby, bis 1 Jahr", "Kleinkind, 1 bis 3 Jahre", "Kindergartenkind, 3 bis 6 Jahre", "Schulkind, ab 6 Jahren"};
    /** Ein typisches Alter je Stufe in Monaten. Danach richtet sich, was die Stufe im Reiter Orga zeigt. */
    private static final int[] MONTHS = {5, 24, 54, 96};

    /** Alles, was auf „Heute“ stehen kann, in der üblichen Reihenfolge. */
    static final String[] TODAY = {"Flasche", "Stillen", "Windel", "Windel nass", "Windel voll", "Essen", "Medikament", "Krankheit", "Gewicht", "Größe", "Mehr eintragen", "Weinen", "Notiz", "Scannen", "Musik", "Licht", "Nachtmodus",
            "Abpumpen", "Töpfchen", "Bildkarten", "Sanduhr", "Stundenplan", "Hausaufgaben und Arbeiten", "Aufgaben und Sterne", "Medienzeit", "Taschengeld", "Hobbys", "Kita", Place.FAMILY,
            "Klassenarbeiten und Prüfungen", "Speiseplan", "Schulferien", "Elternabende und Fristen", "Familienpinnwand", "Aufgabenverteilung", "Einkaufslisten", DinnerPage.NAME, BinPage.NAME, "Alle Termine", "Budgetplaner", "Reise-Packlisten", "Abstimmungen",
            "Wörter und Sprüche", "Termine und U-Untersuchungen", "Notfallkarte", AboutPage.NAME, "Album",
            "Stimmung", "Hinweise", "Nachtdienst", "Abendritual", "Trinken", "Ablauf", "Tipp des Tages"};

    /** Die Knöpfe oben im Tagebuch. */
    static final String[] DIARY = {"Flasche", "Stillen", "Windel", "Beikost", "Krankheit", "Notiz", "Temperatur", "Medikament", "Gewicht", "Größe", "Kopfumfang", "Zahn", "Meilenstein",
            "Weinen", "Abpumpen", "Töpfchen", "Wörter und Sprüche", "Hobbys", "Hausaufgaben und Arbeiten", "Medienzeit", "Taschengeld"};

    /** Alles im Reiter Orga. */
    static final String[] ORGA = {"Alle Termine", "Familienpinnwand", "Aufgabenverteilung", "Abstimmungen", "Nachtdienst", "Übergabe", AboutPage.NAME, "Babysitter-Ansicht",
            "Einkaufslisten", DinnerPage.NAME, BinPage.NAME, "To-do-Liste", "Budgetplaner", "Vorrat und Inventar", "Eigene Kacheln", "Reise-Packlisten", "Kaufratgeber", "Abpumpen", "Zeitumstellung und Reise",
            "Die ersten Wochen", "Hebamme", "Notfallkarte", "Termine und U-Untersuchungen", "Impfkalender", "Impfausweis", "Zahnkalender", "Wachstumskurven", "Beikost-Liste", "Bericht für die Kinderarztpraxis",
            "Kita", "Betreuung", Place.FAMILY, Place.NAME, "Stundenplan", "Hausaufgaben und Arbeiten", "Klassenarbeiten und Prüfungen", "Schulferien", "Speiseplan",
            "Elternabende und Fristen", "Aufgaben und Sterne", "Taschengeld", "Medienzeit", "Musik und Geräusche", "Abendritual", "Bildkarten", "Sanduhr", "Hobbys", "Töpfchen", "Wörter und Sprüche",
            "Album", "Wunschliste", "Geschenkliste", "Wochenrückblick"};

    private static final String[][] TODAY_FOR = {
            {"Flasche", "Stillen", "Windel", "Windel nass", "Windel voll", "Essen", "Mehr eintragen", "Hinweise", "Nachtdienst", "Ablauf", "Tipp des Tages"},
            {"Essen", "Windel", "Windel nass", "Windel voll", "Töpfchen", "Bildkarten", "Mehr eintragen", "Hinweise", "Nachtdienst", "Ablauf", "Tipp des Tages"},
            {"Bildkarten", "Sanduhr", "Aufgaben und Sterne", "Medienzeit", "Hobbys", "Mehr eintragen", "Hinweise", "Tipp des Tages"},
            {"Stundenplan", "Hausaufgaben und Arbeiten", "Klassenarbeiten und Prüfungen", "Aufgaben und Sterne", "Medienzeit", "Taschengeld", "Hobbys", "Mehr eintragen", "Hinweise"}};

    private static final String[][] DIARY_FOR = {
            {"Flasche", "Stillen", "Windel", "Beikost", "Krankheit", "Notiz"},
            {"Beikost", "Windel", "Töpfchen", "Meilenstein", "Krankheit", "Notiz"},
            {"Krankheit", "Medikament", "Wörter und Sprüche", "Meilenstein", "Größe", "Notiz"},
            {"Krankheit", "Medikament", "Hausaufgaben und Arbeiten", "Medienzeit", "Größe", "Notiz"}};

    private Menus() {}

    static int stage(double months) {
        return months < 12 ? BABY : months < 36 ? TODDLER : months < 72 ? KINDERGARTEN : SCHOOL;
    }

    static List<String> today(int stage) {
        return new ArrayList<>(Arrays.asList(TODAY_FOR[stage]));
    }

    static List<String> diary(int stage) {
        return new ArrayList<>(Arrays.asList(DIARY_FOR[stage]));
    }

    /** Ob ein Punkt zu sehen ist: Selbst Eingeschaltetes geht vor dem Alter. */
    static boolean fits(String name, double months, List<String> shown) {
        return shown.contains(name) || Life.fits(name, months);
    }

    /** Bei „Nur ein Tipp“ gibt es eine Windel ohne Angabe, sonst nass und voll. Der andere Fall bleibt gespeichert. */
    static boolean dormant(String name, boolean simple) {
        return simple ? name.equals("Windel nass") || name.equals("Windel voll") : name.equals("Windel");
    }

    /** Bis 3.8 stand auf „Heute“ alles in fester Reihenfolge, unabhängig vom Antippen. Unbekanntes bleibt hinten. */
    static void sort(List<String> home) {
        List<String> order = Arrays.asList(TODAY);
        home.sort((x, y) -> Integer.compare(rank(order, x), rank(order, y)));
    }

    private static int rank(List<String> order, String name) {
        int i = order.indexOf(name);
        return i < 0 ? order.size() : i;
    }

    /**
     * Stellt alles auf eine Stufe um. Passt sie nicht zum Alter, wird im Reiter Orga ein- und ausgeblendet, was die Stufe anders hätte.
     * @param months Alter des Kindes, negativ wenn unbekannt
     */
    static void apply(int stage, double months, List<String> home, List<String> diary, List<String> shown, List<String> hidden) {
        home.clear();
        home.addAll(today(stage));
        diary.clear();
        diary.addAll(diary(stage));
        shown.clear();
        hidden.clear();
        if (months >= 0 && stage(months) == stage) return;
        for (String[] list : new String[][] {TODAY_FOR[stage], DIARY_FOR[stage], ORGA}) {
            for (String name : list) {
                boolean want = Life.fits(name, MONTHS[stage]);
                if (want && months >= 0 && !Life.fits(name, months) && !shown.contains(name)) shown.add(name);
                if (list == ORGA && !want && (months < 0 || Life.fits(name, months))) hidden.add(name);
            }
        }
    }
}
