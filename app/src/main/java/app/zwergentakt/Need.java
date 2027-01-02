package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Welche Bereiche eine Familie außer dem Festhalten nutzt, gefragt bei der Einrichtung. Ohne Auswahl ist alles dabei.
 * Was Track schon regelt, steht hier nicht noch einmal. Die Bereiche heißen wie die Themen im Reiter Orga, die Punkte wie in Menus.
 */
final class Need {
    static final String[] KEYS = {"dates", "home", "team", "care", "play", "school", "keep"};
    static final String[] EMOJI = {"📅", "🧺", "📌", "🧸", "🎨", "🎒", "📷"};
    static final String[] NAMES = {"Termine und Gesundheit", "Haushalt und Alltag", "Familie gemeinsam", "Kita und Betreuung", "Spielen und Rituale", "Schule und Taschengeld", "Feste und Andenken"};
    static final String[] TEXTS = {"Termine mit Erinnerung, Vorsorge und die ersten Wochen", "Einkaufslisten, Essensplan, Müllkalender, To-do-Liste, Budget, Vorrat und Packlisten", "Pinnwand, Aufgabenverteilung, Abstimmungen und Übergabe",
            "Angaben für Kita oder Schule, Babysitter und Tagesmutter", "Musik, Abendritual, Bildkarten, Sanduhr und Hobbys", "Schulferien, Elternabende und Fristen", "Album, Wunschliste, Geschenkliste und Wochenrückblick"};

    /** Was hier fehlt, bleibt immer sichtbar, zum Beispiel die Notfallkarte. */
    static final String[][] ITEMS = {
            {"Termine und U-Untersuchungen", "Impfkalender", "Impfausweis", "Hebamme", "Die ersten Wochen", "Bericht für die Kinderarztpraxis"},
            {"Einkaufslisten", DinnerPage.NAME, BinPage.NAME, "To-do-Liste", "Budgetplaner", "Vorrat und Inventar", "Reise-Packlisten"},
            {"Familienpinnwand", "Aufgabenverteilung", "Abstimmungen", "Übergabe"},
            {"Betreuung", Place.FAMILY, "Babysitter-Ansicht"},
            {"Musik und Geräusche", "Abendritual", "Bildkarten", "Sanduhr", "Hobbys"},
            {"Schulferien", "Elternabende und Fristen"},
            {"Album", "Wunschliste", "Geschenkliste", "Wochenrückblick"}};

    private Need() {}

    /** Bereiche, die in diesem Alter etwas zu bieten haben. Ohne Geburtstag alle. */
    static List<String> areas(double months) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < KEYS.length; i++) {
            boolean any = false;
            for (String name : ITEMS[i]) any |= Edition.has(name) && (months < 0 || Life.fits(name, months));
            if (any) out.add(KEYS[i]);
        }
        return out;
    }

    /** Die Auswahl, soweit sie zum Alter passt. Leer heißt alles, auch wenn sie nur aus Unpassendem bestünde. */
    static List<String> chosen(Collection<String> all, double months) {
        List<String> out = areas(months);
        out.retainAll(all);
        return out;
    }

    /** Ob ein Punkt zu einem genutzten Bereich gehört. */
    static boolean has(String name, Collection<String> all, double months) {
        for (int i = 0; i < KEYS.length; i++) {
            if (!Arrays.asList(ITEMS[i]).contains(name)) continue;
            List<String> chosen = chosen(all, months);
            // Danach wurde in diesem Alter gar nicht gefragt.
            return chosen.isEmpty() || chosen.contains(KEYS[i]) || !areas(months).contains(KEYS[i]);
        }
        return true;
    }

    /** Womit ein neues Handy anfängt, damit nicht alles auf einmal dasteht. Der Rest bleibt über Orga, die Suche und die Einstellungen erreichbar. */
    static List<String> start(double months) {
        return chosen(Arrays.asList("dates", "home", "team"), months);
    }

    static List<String> names(List<String> keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) out.add(NAMES[Arrays.asList(KEYS).indexOf(k)]);
        return out;
    }
}
