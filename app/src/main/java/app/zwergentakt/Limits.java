package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Was wo nicht oder nur unter einer Bedingung geht: je Fassung, je Gerät, je Rolle und je Weg der Übertragung.
 * Eine Zeile steht im Fenster hinter dem Fragezeichen am Rand der genannten Seiten (HintEdge), alle zusammen auf LimitsPage.
 * Kommt eine Funktion mit einer Einschränkung dazu, gehört sie hierher.
 */
final class Limits {
    /** Für wen eine Zeile am Seitenrand gilt. Auf LimitsPage stehen alle, dort geht es um den Vergleich. */
    static final int ALL = 0, PLAY = 1, COMPUTER = 2, ANDROID = 3;

    static final class Row {
        final int group, who;
        final String emoji, title, text;
        final int[] tabs;

        Row(int group, int who, String emoji, String title, String text, int... tabs) {
            this.group = group;
            this.who = who;
            this.emoji = emoji;
            this.title = title;
            this.text = text;
            this.tabs = tabs;
        }
    }

    static final String[] GROUPS = {"Fassungen und Geräte", "Abgleich in der Familie", "Fotos, Sprache und Sicherung", "Termine und Erinnerungen", "Mit Kita, Schule und Verein (Beta)", "Musik, Budget und Richtwerte"};

    private static final int TODAY = 0, STATS = 3, MORE = MainActivity.MORE, DIARY = MainActivity.DIARY, DATES = MainActivity.DATES, LINKS = MainActivity.LINKS, ORG = MainActivity.ORG,
            DAYCARE = MainActivity.DAYCARE, SCHOOL = MainActivity.SCHOOL, TASKS = MainActivity.TASKS, MEALS = MainActivity.MEALS, EXAMS = MainActivity.EXAMS, EVENINGS = MainActivity.EVENINGS,
            BOARD = MainActivity.BOARD, FAMILIES = MainActivity.FAMILIES, ROLES = MainActivity.ROLES, GIFTS = MainActivity.GIFTS, WISHES = MainActivity.WISHES, BUDGET = MainActivity.BUDGET,
            SETTINGS = MainActivity.SETTINGS, ALBUM = MainActivity.ALBUM;

    static final Row[] ROWS = {
            new Row(0, ANDROID, "🐙", "Android-App von GitHub", "Alle Funktionen sind dabei, auch die medizinischen. Neue Versionen lädt die App auf Wunsch selbst."),
            new Row(0, PLAY, "🛍️", "Android-App aus Google Play", "Die medizinischen Teile fehlen, weil Google sie nur von Organisationen annimmt. Neue Versionen kommen über Google Play.", TODAY, MORE, DIARY),
            new Row(0, COMPUTER, "💻", "Browser und Windows", "Erinnerungen kommen nur, solange Zwergentakt offen ist. Die direkte Übertragung im WLAN und die Post von zu Hause gibt es nur auf Android.", TODAY, MORE, DATES, LINKS, ORG),
            new Row(0, ALL, "🔀", "Beide Android-Fassungen in einer Familie", "Das geht. Medizinische Einträge bleiben in der gemeinsamen Datei, die App aus Google Play zeigt sie nur nicht an.", FAMILIES),
            new Row(0, ALL, "🔄", "Verschiedene Versionen", "Nach großen Updates brauchen alle Handys der Familie die neue Version. Ein älteres Handy gleicht so lange nicht ab.", FAMILIES),

            new Row(1, ALL, "⏱️", "Neues kommt nicht sofort an", "Bei geschlossener App gleicht das Handy etwa alle 5 Minuten ab, beim Stromsparen seltener. Der Cloud-Speicher braucht zusätzlich Zeit.", FAMILIES, BOARD, MainActivity.SHOP, MainActivity.JOBS, MainActivity.POLLS),
            new Row(1, ALL, "👥", "Rollen brauchen eigene Schlüssel", "Sicher gelten Rollen erst, wenn alle Handys der Familie mindestens Version 6.0.32 haben. Bis dahin blendet die App nur aus. Was ein Handy früher schon bekommen hat, lässt sich nicht zurückholen.", ROLES, BUDGET, GIFTS),
            new Row(1, ALL, "🔒", "Elternsperre", "Sie gilt nur auf diesem Gerät und ersetzt nicht die Bildschirmsperre.", SETTINGS, BUDGET, GIFTS),
            new Row(1, ANDROID, "🔐", "App-Sperre", "Sie gibt es nur auf Android und nur für dieses Handy. Sie verschlüsselt nichts, und Mitteilungen und Widget bleiben sichtbar.", SETTINGS, MainActivity.SHIELD),
            new Row(1, ALL, "🧸", "Betreuung nur mit QR-Codes", "Beide Handys sind bei Übergabe und Rückgabe nebeneinander. Dazwischen seht ihr nicht, was eingetragen wird, und Fotos kommen nicht mit. Aus der Ferne entfernen lassen sich die Kinder dort nicht.", MainActivity.CARE),

            new Row(2, ALL, "📷", "Fotos und Aufnahmen bleiben auf dem Gerät", "Abgeglichen wird nur der Text. Andere sehen und hören sie nicht. Ausnahme: Sprachnachrichten an der Familienpinnwand.", DIARY, ALBUM, DATES, GIFTS, WISHES, DAYCARE, SCHOOL, TASKS, MEALS, EXAMS, EVENINGS, BOARD),
            new Row(2, ALL, "💾", "Sicherung ohne Fotos", "In der normalen Sicherung fehlen Fotos und Aufnahmen. Im Album lassen sie sich als ZIP sichern.", ALBUM, SETTINGS, MORE),
            new Row(2, ALL, "👥", "Ganze Familien sichern nur Eltern", "Alle anderen sichern ihre eigenen Dinge, also private Termine und Einstellungen. Termine anderer exportieren sie nur mit Zustimmung der Eltern.", ALBUM, SETTINGS, MORE),
            new Row(2, ALL, "🎤", "Aus Sprache wird Text", "Das übernimmt die Spracherkennung von Handy oder Browser, meist von Google und über das Internet. Eine Aufnahme gleichzeitig mitschreiben geht ab Android 13, am Computer mit Chrome oder Edge.", DIARY, DATES, DAYCARE, SCHOOL, TASKS, MEALS, EXAMS, EVENINGS, BOARD, GIFTS, WISHES),
            new Row(2, ALL, "🔎", "Text aus Fotos", "Gedrucktes klappt gut, Handschrift meistens nicht. Prüfe alles vor dem Speichern.", DATES, DAYCARE, SCHOOL, TASKS, MEALS, EXAMS, EVENINGS),
            new Row(2, ALL, "🗑️", "Papierkorb", "Der Papierkorb liegt nur auf diesem Handy, nicht in der Familien-Datei und nicht in Sicherungen.", MainActivity.TRASH),

            new Row(3, ALL, "🏖️", "Schulferien", "Die App kennt nur die Ferien der deutschen Bundesländer, und nur so weit, wie sie schon feststehen. Alle anderen freien Tage trägst du selbst ein.", DATES, MainActivity.HOLIDAYS),
            new Row(3, ALL, "🔒", "Private Termine", "Sie stehen nur auf diesem Handy und in deiner eigenen Sicherung. Ohne Sicherung fehlen sie nach einem Handywechsel.", DATES, MainActivity.CHECKUPS),
            new Row(3, ALL, "📥", "Kalenderdateien (.ics)", "Das Einlesen ist einmalig und kein Abgleich. Höchstens 500 Termine gehen auf einmal. Wiederholungen, die Zwergentakt nicht kennt, werden für ein Jahr einzeln eingetragen.", DATES),
            new Row(3, ANDROID, "🔔", "Erinnerungen", "Jedes Handy erinnert für sich. Sind Mitteilungen ausgeschaltet oder spart das Handy stark Strom, kommen sie später oder gar nicht.", TODAY, DATES, MainActivity.HABITS),

            new Row(4, ALL, "🏫", "Beide Seiten brauchen Zwergentakt", "Der erste Kontakt geht immer vor Ort per QR-Code. Fotos, Tagebuch und Schlaf lassen sich nicht übergeben.", LINKS, ORG),
            new Row(4, ALL, "🔑", "Zwei Admins", "Eine Organisation nimmt erst Kinder auf, wenn es zwei Admins mit eigenem Gerät gibt.", ORG),
            new Row(4, ANDROID, "📶", "Ein QR-Code für alles", "Ein Code fasst rund 2.000 Zeichen. Ist es mehr, verbindet er zwei Android-Geräte direkt über WLAN. Ein eigenes WLAN dafür öffnet das Handy ab Android 13, sonst müssen beide im selben sein.", LINKS, ORG, MainActivity.CARE),
            new Row(4, ANDROID, "☁️", "Cloud der Einrichtung", "Die Einrichtung braucht eine Nextcloud ab Version 29. Familien brauchen kein Konto.", LINKS, ORG),
            new Row(4, ANDROID, "📮", "Direkte Leitung", "Sie geht nur, solange der Briefkasten auf dem Gerät der Einrichtung offen ist. Manche Netze sperren das Tor-Netz.", LINKS, ORG),
            new Row(4, ANDROID, "💬", "Matrix-Messenger", "Einrichtung und Familie brauchen je ein eigenes Konto.", LINKS, ORG),

            new Row(5, ALL, "🎵", "YouTube", "Hier muss der Bildschirm an bleiben, so verlangt es YouTube.", MainActivity.MUSIC_PAGE),
            new Row(5, ALL, "📻", "Warum kann ich YouTube-Musik nicht als Datei speichern?", "Das erlauben die Regeln von YouTube nicht. Für die Toniebox kannst du die Geräusche der App als Datei speichern.", MainActivity.MUSIC_PAGE),
            new Row(5, ALL, "💶", "Keine Verbindung zur Bank", "Der Budgetplaner rechnet nur mit dem, was ihr eintragt.", BUDGET),
            new Row(5, ALL, "🩹", "Nur Richtwerte", "Die App rechnet mit euren Einträgen und allgemeinen Empfehlungen. Jedes Kind hat aber seinen eigenen Takt. Fragt bei Sorgen immer ärztlich nach, das kann keine App ersetzen.",
                    TODAY, STATS, MainActivity.GROWTH, MainActivity.FOODS, MainActivity.TEETH, MainActivity.TIPS, MainActivity.VACCINES, MainActivity.CHECKUPS, MainActivity.WEEKS)};

    private Limits() {}

    /** Was auf dieser Seite und in dieser Fassung zu wissen ist. */
    static List<Row> at(int tab, boolean computer, boolean medical) {
        List<Row> l = new ArrayList<>();
        for (Row r : ROWS) {
            if (r.who == PLAY && (medical || computer) || r.who == COMPUTER && !computer || r.who == ANDROID && computer) continue;
            if (Arrays.stream(r.tabs).anyMatch(t -> t == tab)) l.add(r);
        }
        return l;
    }
}
