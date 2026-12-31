package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Welche Punkte der Einstellungen zu welcher Seite gehören, für das Zahnrad in der Leiste am Rand (HintEdge).
 * Die Namen stehen in SettingsPage.TOPICS. Seiten ohne eigene Punkte öffnen die ganzen Einstellungen.
 */
final class Knobs {
    static final class Row {
        final String name;
        final int[] tabs;

        Row(String name, int... tabs) {
            this.name = name;
            this.tabs = tabs;
        }
    }

    private static final int TODAY = 0, STATS = 3, MORE = MainActivity.MORE, DIARY = MainActivity.DIARY, ORGA = MainActivity.ORGA, DATES = MainActivity.DATES, HABITS = MainActivity.HABITS,
            BOARD = MainActivity.BOARD, TASKS = MainActivity.TASKS, EXAMS = MainActivity.EXAMS, EVENINGS = MainActivity.EVENINGS, HOBBIES = MainActivity.HOBBIES, WISHES = MainActivity.WISHES,
            GIFTS = MainActivity.GIFTS, BUDGET = MainActivity.BUDGET, FAMILIES = MainActivity.FAMILIES, ROLES = MainActivity.ROLES, SHOP = MainActivity.SHOP, ALBUM = MainActivity.ALBUM,
            ORG = MainActivity.ORG, FAQ = MainActivity.FAQ, JOBS = MainActivity.JOBS;

    static final Row[] ROWS = {
            new Row("Morgens wach gegen", TODAY, MainActivity.CATCH_UP, MainActivity.SHIFT),
            new Row("Gewünschte Schlafenszeit", TODAY, MainActivity.CATCH_UP, MainActivity.SHIFT, MainActivity.RITUAL),
            new Row("Leicht- und Tiefschlaf schätzen", STATS),
            new Row("Kurze Fragen zum Schlaf", STATS),
            new Row("Welche Bereiche braucht ihr?", ORGA, MORE, MainActivity.MENUS),
            new Row("Was möchtet ihr festhalten?", DIARY, STATS, ORGA, MainActivity.MENUS),
            new Row("Menüs anpassen", TODAY, DIARY, ORGA, MainActivity.NEED, MainActivity.TRACK),
            new Row("Nachtmodus anpassen", TODAY),
            new Row("Sprache", MORE, FAQ),
            new Row("Schriftgröße", MORE, FAQ),
            new Row("Aufnahmen mitschreiben", DIARY, DATES, GIFTS, WISHES, MainActivity.DAYCARE, MainActivity.SCHOOL, TASKS, MainActivity.MEALS, EXAMS, EVENINGS, BOARD, HABITS, HOBBIES),
            new Row("Bei Stille aufhören", BOARD, HABITS, DATES),
            new Row("Mahlzeiten und Windeln eintragen", DIARY, MainActivity.STOCK),
            new Row("Arbeitsmodus", DATES, HABITS, BOARD, MainActivity.DUTY),
            new Row("Benachrichtigungen", TODAY, DATES, HABITS, MainActivity.CHECKUPS, TASKS, EXAMS, EVENINGS, HOBBIES, BOARD, JOBS, MainActivity.DUTY, MainActivity.STOCK, MainActivity.RITUAL),
            new Row("Energiesparen", DATES, HABITS, FAMILIES),
            new Row("Einkaufslisten", SHOP, MainActivity.STOCK),
            new Row("Wochenrückblick am Sonntag", MainActivity.WEEK),
            new Row("Familie", ROLES, MainActivity.CARE),
            new Row("Rollen", FAMILIES, BUDGET, GIFTS, WISHES, BOARD, JOBS, MainActivity.POLLS, SHOP, MainActivity.CARE),
            new Row("Elternsperre", FAMILIES, ROLES, BUDGET, GIFTS, WISHES, MainActivity.MONEY, MainActivity.CHORES, MainActivity.MEDIA),
            new Row("Favoritenleiste", ORGA),
            new Row("App-Sperre", MORE, MainActivity.SHIELD),
            new Row("Sicherung speichern", MORE, ALBUM, ORG),
            new Row("Automatische Sicherung", ALBUM, MainActivity.TRASH),
            new Row("Passwort für Sicherungen", ORG, MainActivity.SHIELD),
            new Row("Notschalter", FAQ, MainActivity.LIMITS)};

    private Knobs() {}

    static List<String> at(int tab) {
        List<String> l = new ArrayList<>();
        for (Row r : ROWS) if (Arrays.stream(r.tabs).anyMatch(t -> t == tab)) l.add(r.name);
        return l;
    }

    /** Das Thema der Einstellungen, in dem der Punkt steht. */
    static String topic(String name) {
        for (String[] t : SettingsPage.TOPICS) if (Arrays.asList(t).indexOf(name) > 0) return t[0];
        return null;
    }
}
