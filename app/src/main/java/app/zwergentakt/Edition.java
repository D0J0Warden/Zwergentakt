package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Die Fassung für Google Play kommt ohne medizinische Teile aus, denn die nimmt Google nur von Organisationen an.
 * Gespeicherte Einträge dazu bleiben unberührt, auch in Sicherung und gemeinsamem Profil. Sie sind nur nicht zu sehen.
 * Welche Fassung gebaut wird, legt build.sh über BuildEdition fest.
 */
final class Edition {
    static boolean medical = BuildEdition.MEDICAL;

    /** Menüpunkte, Namen wie in Menus und MorePage. */
    private static final Set<String> NAMES = new HashSet<>(Arrays.asList("Krankheit", "Medikament", "Temperatur", "Hebamme", "Impfkalender", "Impfausweis",
            "Bericht für die Kinderarztpraxis", "Infos zu Krankheit und Unfall"));

    /** Was die Fassung für Google Play nur dem Namen nach zeigt, mit Verweis auf das Projekt. */
    static final String[] FULL = {"Krankheit", "Medikament", "Temperatur", "Impfkalender", "Impfausweis", "U-Untersuchungen", "Hebamme", "Infos zu Krankheit und Unfall"};
    /** Die Projektseite, nicht die APK: Google Play verbietet Apps, Programme von anderswo zu laden. */
    static final String URL = "https://github.com/D0J0Warden/Zwergentakt";

    /** Texte, in denen sonst Medizinisches vorkäme: immer der ganze Text und dahinter sein Ersatz. */
    private static final String[] TEXTS = {
            "Überall, wo du das farbige Mikrofon siehst. Beim Schreiben hört es nach einem Tipp gleich zu, noch ein Tipp macht Pause: Notizen im Tagebuch, Termine, Hobbys, Album, Pinnwand, Aufgaben, Einkauf, Abstimmungen, eigene Kacheln, Packlisten, Fragen an die Hebamme, Elternabende, Lernthemen und die Suche.\n\nMehreres auf einmal sprichst du bei Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Schließtagen, Terminen, Elternabenden und Fristen. Die App teilt das nach Tagen und Fächern auf, du prüfst es vor dem Speichern.\n\nAls Aufnahme zum Anhören geht es im Tagebuch, in der Nachtansicht, bei den Fragen an die Hebamme, an der Pinnwand und bei Einträgen aus Kita und Schule. Ab Android 13 schreibt die App auf Wunsch gleich mit.",
            "Überall, wo du das farbige Mikrofon siehst. Beim Schreiben hört es nach einem Tipp gleich zu, noch ein Tipp macht Pause: Notizen im Tagebuch, Termine, Hobbys, Album, Pinnwand, Aufgaben, Einkauf, Abstimmungen, eigene Kacheln, Packlisten, Elternabende, Lernthemen und die Suche.\n\nMehreres auf einmal sprichst du bei Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Schließtagen, Terminen, Elternabenden und Fristen. Die App teilt das nach Tagen und Fächern auf, du prüfst es vor dem Speichern.\n\nAls Aufnahme zum Anhören geht es im Tagebuch, in der Nachtansicht, an der Pinnwand und bei Einträgen aus Kita und Schule. Ab Android 13 schreibt die App auf Wunsch gleich mit.",
            "Termine und U-Untersuchungen", "Termine",
            "Termine und Gesundheit", "Termine und Entwicklung",
            "Termine mit Erinnerung, Vorsorge und die ersten Wochen", "Termine mit Erinnerung und die ersten Wochen",
            "Mahlzeiten, Windeln, Gesundheit und Notizen", "Mahlzeiten, Windeln und Notizen",
            "Notizen und Gesundheit", "Notizen und mehr",
            "Krankheit, Brei, Medikament und alles andere", "Brei, Gewicht und alles andere",
            "Allergien, Medikamente, Krankenkasse und Kontakte zum Vorzeigen", "Wichtige Kontakte zum Vorzeigen",
            "Termine, Impfungen, Einkauf und Neues vom anderen Elternteil", "Termine, Einkauf und Neues vom anderen Elternteil",
            "Was normal ist, wann ihr Hilfe holt und was zu erledigen ist", "Was nach der Geburt zu erledigen ist",
            "Schlaf, Fieber und Sicherheit aus öffentlichen Quellen", "Schlaf und Sicherheit aus öffentlichen Quellen",
            "Woher Impfkalender und Tipps stammen und ob sie noch aktuell sind", "Woher die Tipps stammen und ob sie noch aktuell sind",
            "Hinweise: Allergien, Einschlafritual, was tröstet", "Hinweise: Einschlafritual, was tröstet",
            "Dort findest du Termine, Impfungen, Notfallkarte, Kita und Schule.", "Dort findest du Termine, Notfallkarte, Kita und Schule.",
            "Nicht jede Familie möchte alles eintragen. Wählt nur, was euch wichtig ist, zum Beispiel Schlaf oder Medikamente. Das lässt sich jederzeit ändern.",
            "Nicht jede Familie möchte alles eintragen. Wählt nur, was euch wichtig ist, zum Beispiel Schlaf oder Essen. Das lässt sich jederzeit ändern.",
            "Allergien, Medikamente, Krankenkasse und wichtige Nummern auf einen Blick. Du kannst die Karte auch als PDF oder Scheckkarte teilen.",
            "Wichtige Nummern auf einen Blick. Du kannst die Karte auch als PDF oder Scheckkarte teilen.",
            "Vitamin D jeden Tag, Baden zweimal pro Woche, Müll immer am Dienstag: Du bestimmst den Rhythmus und die Erinnerung. Was heute dran ist, steht auch auf der Seite „Heute“ und lässt sich mit einem Tipp abhaken.",
            "Zähne putzen jeden Tag, Baden zweimal pro Woche, Müll immer am Dienstag: Du bestimmst den Rhythmus und die Erinnerung. Was heute dran ist, steht auch auf der Seite „Heute“ und lässt sich mit einem Tipp abhaken.",
            "Hier erscheint eine Auswertung, sobald ihr Mahlzeiten, Windeln oder Medikamente eintragt.", "Hier erscheint eine Auswertung, sobald ihr Mahlzeiten oder Windeln eintragt.",
            "Verglichen werden die letzten {0} Tage ohne Krankheit. Das ist ein Zusammenhang und kein Beweis, probiert es einfach aus.",
            "Verglichen werden die letzten {0} Tage. Das ist ein Zusammenhang und kein Beweis, probiert es einfach aus.",
            "Gerechnet aus euren letzten zwei Wochen und dem Alter. Je weiter der Tag weg ist, desto ungenauer. Eine Krankheit ist nicht eingerechnet.",
            "Gerechnet aus euren letzten zwei Wochen und dem Alter. Je weiter der Tag weg ist, desto ungenauer.",
            "Das PDF passt zum Ausdrucken, die Scheckkarte als Bild in einen Passwortmanager oder ein digitales Postfach. Beide enthalten Gesundheitsdaten, gib sie nur an Menschen, denen du vertraust.",
            "Das PDF passt zum Ausdrucken, die Scheckkarte als Bild in einen Passwortmanager oder ein digitales Postfach. Gib beide nur an Menschen, denen du vertraust.",
            "Trage beim Geburtstag das echte Datum ein. Kam dein Baby mehr als drei Wochen zu früh, rechnet die App Schlaf und Tipps bis zum zweiten Geburtstag ab dem errechneten Termin. U-Untersuchungen und Impfungen richten sich nach dem Geburtstag. Mädchen oder Junge braucht nur die Wachstumskurve. Die Daten bleiben auf diesem Handy, außer du teilst sie selbst.",
            "Trage beim Geburtstag das echte Datum ein. Kam dein Baby mehr als drei Wochen zu früh, rechnet die App Schlaf und Tipps bis zum zweiten Geburtstag ab dem errechneten Termin. Mädchen oder Junge braucht nur die Wachstumskurve. Die Daten bleiben auf diesem Handy, außer du teilst sie selbst.",
            "Termine und Medikamente", "Termine und Erinnerungen",
            "Die App prüft einmal in der Woche im WLAN, ob sich diese Seiten geändert haben. Angaben zu Gesetzen, Impfungen oder Fieber ändert sie nie von allein. Du bekommst einen Hinweis, und die Inhalte kommen mit der nächsten Version. Inhalte zuletzt verglichen am {0}.",
            "Die App prüft einmal in der Woche im WLAN, ob sich diese Seiten geändert haben. Angaben zu Gesetzen ändert sie nie von allein. Du bekommst einen Hinweis, und die Inhalte kommen mit der nächsten Version. Inhalte zuletzt verglichen am {0}.",
            "Wofür? Zum Beispiel Impfung", "Wofür? Zum Beispiel Kita",
            "Praxis oder Notiz (optional)", "Ort oder Notiz (optional)",
            "Gesundheit und Alltag", "Alltag",
            "Nicht enthalten sind Namen, Geburtstag, Notizen, Krankheiten, Medikamente und Fotos.", "Nicht enthalten sind Namen, Geburtstag, Notizen und Fotos.",
            "Schlaf und Tagebuch für Excel oder die Kinderarztpraxis", "Schlaf und Tagebuch für Excel"};

    private static final Map<String, String> OTHER = new HashMap<>();

    static {
        for (int i = 0; i < TEXTS.length; i += 2) OTHER.put(TEXTS[i], TEXTS[i + 1]);
    }

    private Edition() {}

    /** Ob es einen Menüpunkt in dieser Fassung gibt. */
    static boolean has(String name) {
        return medical || !NAMES.contains(name);
    }

    static boolean shows(int type) {
        return medical || type != Event.SICK && type != Event.MEDICINE && type != Event.TEMPERATURE;
    }

    static List<Event> visible(List<Event> all) {
        if (medical) return all;
        List<Event> l = new ArrayList<>();
        for (Event e : all) if (shows(e.type)) l.add(e);
        return l;
    }

    /** Der Text, wie er in dieser Fassung lautet. */
    static String text(String s) {
        return medical ? s : OTHER.getOrDefault(s, s);
    }
}
