package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Was eine Familie festhalten möchte. Ohne Auswahl ist alles dabei.
 * Die Namen der Punkte sind dieselben wie in Menus.
 */
final class Track {
    static final String SLEEP = "sleep", DRINK = "drink", FOOD = "food", DIAPER = "diaper", HEALTH = "health", GROWTH = "growth", KITA = "kita", SCHOOL = "school";
    static final String[] KEYS = {SLEEP, DRINK, FOOD, DIAPER, HEALTH, GROWTH, KITA, SCHOOL};
    static final String[] EMOJI = {"😴", "🍼", "🥣", "🧷", "💊", "📏", "🧃", "🎒"};
    static final String[] NAMES = {"Schlaf", "Trinken", "Essen", "Windeln", "Medikamente und Krankheit", "Wachstum und Entwicklung", "Kita", "Schule und Aufgaben"};
    static final String[] TEXTS = {"Eingeschlafen, aufgewacht und wann die nächste Müdigkeit kommt", "Flasche, Stillen und Abpumpen", "Mahlzeiten und was vertragen wird", "Windeln und Töpfchen",
            "Medikamente, Temperatur und Krankheiten", "Gewicht, Größe, Zähne und erste Male", "Mitbringliste, Schließtage, Speiseplan und wer abholen darf", "Hausaufgaben, Stundenplan, Sterne, Taschengeld und Medienzeit"};

    /** Welche Punkte zu einem Bereich gehören. Was hier fehlt, bleibt immer sichtbar. */
    static final String[][] ITEMS = {
            {"Stimmung", "Ablauf", "Nachtdienst", "Zeitumstellung und Reise"},
            {"Flasche", "Stillen", "Trinken", "Abpumpen"},
            {"Essen", "Beikost", "Beikost-Liste"},
            {"Windel", "Windel nass", "Windel voll", "Töpfchen"},
            {"Krankheit", "Medikament", "Temperatur"},
            {"Gewicht", "Größe", "Kopfumfang", "Wachstumskurven", "Zahn", "Zahnkalender", "Meilenstein", "Wörter und Sprüche"},
            {"Kita", "Speiseplan"},
            {"Stundenplan", "Hausaufgaben und Arbeiten", "Klassenarbeiten und Prüfungen", "Aufgaben und Sterne", "Taschengeld", "Medienzeit"}};

    /** Kommt bei einer Auswahl von selbst als Knopf dazu, wenn die Empfehlung zum Alter ihn nicht hat. */
    private static final String[][] BUTTONS = {{}, {"Flasche"}, {"Essen", "Beikost"}, {}, {"Medikament", "Krankheit"}, {"Gewicht", "Größe"}, {"Kita"}, {}};
    /** So lange wird nach der Kita gefragt, in Monaten. Davor und danach richtet sich der Speiseplan allein nach dem Alter. */
    private static final int NURSERY = 84;

    private Track() {}

    /** Bereiche, die in diesem Alter etwas zu bieten haben. Ohne Geburtstag alle. */
    static List<String> areas(double months) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < KEYS.length; i++) {
            if (!Edition.medical && KEYS[i].equals(HEALTH)) continue;
            boolean any = months < 0;
            if (KEYS[i].equals(KITA)) any |= months < NURSERY;
            else for (String name : ITEMS[i]) any |= Life.fits(name, months);
            // Einschlafen und Aufwachen gibt es in jedem Alter.
            if (any || i == 0) out.add(KEYS[i]);
        }
        return out;
    }

    /** Die Auswahl, soweit sie zum Alter passt. Leer heißt alles, auch wenn sie nur aus Unpassendem bestünde. */
    static List<String> chosen(Collection<String> all, double months) {
        List<String> out = areas(months);
        out.retainAll(all);
        return out;
    }

    static boolean on(String area, Collection<String> all, double months) {
        List<String> chosen = chosen(all, months);
        return chosen.isEmpty() || chosen.contains(area);
    }

    /** Schlaf je Kind: nach Alter, an oder aus. */
    static final int BY_AGE = 0, SLEEP_ON = 1, SLEEP_OFF = 2;
    /** Ab wann „Heute“ anbietet, den Schlaf auszublenden, und ab wann er ohne Einträge von selbst fehlt. Eigene Annahmen. */
    static final int OFFER = 36, SCHOOLCHILD = 72;

    /** @param last Beginn des letzten Schlafs, 0 = keiner */
    static boolean sleeps(int mode, double months, long last, long now) {
        if (mode != BY_AGE) return mode == SLEEP_ON;
        return months < SCHOOLCHILD || last > 0 && now - last < 14 * SleepMath.DAY;
    }

    /** Ob ein Punkt zur Auswahl gehört. */
    static boolean has(String name, Collection<String> all, double months) {
        if (!Edition.has(name)) return false;
        for (int i = 0; i < KEYS.length; i++) if (Arrays.asList(ITEMS[i]).contains(name)) return on(KEYS[i], all, months) || KEYS[i].equals(KITA) && months >= NURSERY;
        return true;
    }

    /** Bis 6.0 fragte Need nach der Kita. Was zu sehen war, bleibt zu sehen, was ausgeblendet war, bleibt es. */
    static void moved(List<String> track, List<String> need, List<String> hidden) {
        if (!track.isEmpty() && !track.contains(KITA)) track.add(KITA);
        if (need.isEmpty()) return;
        if (!need.contains("care") && !hidden.contains("Kita")) hidden.add("Kita");
        if (!need.contains("school") && !hidden.contains("Speiseplan")) hidden.add("Speiseplan");
    }

    /** Was im Alter des Kindes die meisten festhalten, als Vorschlag für den Anfang. Ohne Geburtstag bleibt alles. Die Grenzen sind eigene Annahmen. */
    static List<String> start(double months) {
        if (months < 0) return new ArrayList<>();
        return chosen(months < 5 ? Arrays.asList(SLEEP, DRINK, DIAPER, HEALTH) : months < 12 ? Arrays.asList(SLEEP, DRINK, FOOD, DIAPER, HEALTH)
                : months < 36 ? Arrays.asList(SLEEP, FOOD, HEALTH, KITA) : months < 72 ? Arrays.asList(HEALTH, GROWTH, KITA) : Arrays.asList(HEALTH, SCHOOL), months);
    }

    /** Ergänzt die Knöpfe der gewählten Bereiche, vor „Mehr eintragen“ oder am Ende. */
    static List<String> fill(List<String> items, String[] known, Collection<String> all, double months) {
        List<String> chosen = chosen(all, months), more = new ArrayList<>();
        for (int i = 0; i < KEYS.length; i++) {
            if (chosen.contains(KEYS[i])) for (String name : BUTTONS[i]) if (Arrays.asList(known).contains(name) && !items.contains(name)) more.add(name);
        }
        if (more.isEmpty()) return items;
        int at = items.indexOf("Mehr eintragen");
        List<String> out = new ArrayList<>(items);
        out.addAll(at < 0 ? out.size() : at, more);
        return out;
    }

    static List<String> names(List<String> keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) out.add(NAMES[Arrays.asList(KEYS).indexOf(k)]);
        return Collections.unmodifiableList(out);
    }
}
