package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/** Zeigt nach einem Update einmal, was neu ist. Zu jeder Version gehört hier mindestens eine Zeile, sonst bleibt das Fenster zu. */
final class Fresh {
    /** Für wen eine Zeile gilt: alle, nur die Android-App von GitHub, alle außer der Fassung für Google Play, nur Browser und Windows, nur Android. */
    private static final String GITHUB = "G", FULL = "F", COMPUTER = "C", ANDROID = "A";
    /** Version, für wen, Bild, Überschrift, Satz. Das Neueste zuerst, ältere Versionen dürfen nach einer Weile weg. */
    static final String[][] ALL = {
            {"5.8", "", "📣", "Neu in Zwergentakt", "Nach jedem Update zeigt dieses Fenster einmal, was sich geändert hat. Später findest du es unter „Mehr“."},
            {"5.8", "A", "📱", "Platz für die Android-Leiste", "Hat dein Handy unten eine Leiste mit drei Tasten, richtet sich die App danach. So wird nichts verdeckt."},
            {"5.8", "F", "😴", "Hinweis bei ungewöhnlich viel Schlaf", "Schläft ein Kind deutlich mehr als sonst, erklärt die App mögliche Gründe und wann ihr Hilfe holen solltet."},
            {"5.8", "F", "📏", "Rückblick auf Wachstumsschübe", "Bei den Wachstumskurven siehst du in den ersten 18 Monaten Tage mit deutlich mehr Schlaf, die ein Schub gewesen sein könnten."},
            {"5.8", "C", "⬇️", "Updates von GitHub", "Auf Wunsch sieht Zwergentakt am Computer einmal am Tag nach einer neuen Version und holt sie auf einen Tipp."},
            {"5.8", "", "➕", "Kacheln direkt auf der Seite ändern", "Auf „Heute“ und im Tagebuch stehen unter den Kacheln „Hinzufügen“ und „Entfernen“, in Orga oben ein Knopf."},
            {"5.8", "", "🧩", "Kacheln von anderen übernehmen", "Unter „Entfernen“ oder „Menüs anpassen“ übernimmst du mit einem Tipp, wie jemand aus der Familie Heute, Tagebuch und Orga eingerichtet hat."},
            {"5.8", "", "📌", "Pinnwand und Aufgaben fallen auf", "Neue Nachrichten stehen auf „Heute“ als Notizzettel. Deine Aufgaben haben eine eigene Karte, dort hakst du sie direkt ab."},
            {"5.8", "", "👨‍👩‍👧", "Jede Familie für sich", "„Heute“ zeigt Aufgaben, Einkaufslisten, Pinnwand und Abstimmungen nur noch aus der Familie des gewählten Kindes. Kommt in einer anderen Familie etwas Neues, erscheint oben eine kleine Glocke."},
            {"5.8", "", "✈️", "An andere Familien senden", "Der kleine Pfeil neben Terminen und Nachrichten der Pinnwand schickt sie an eine andere Familie. Einen Termin übernimmt dort ein Tipp in den Kalender."},
            {"5.8", "A", "📝", "Aufnahmen mitschreiben", "Ab Android 13 kann der Text von Sprachnotizen und Sprachnachrichten schon beim Sprechen erscheinen. Einschalten kannst du das unter „Einstellungen“, „Bedienung und Sprache“."},
            {"5.8", "F", "🕗", "Uhrzeit für Updates wählen", "Unter „Einstellungen“, „Handy und Geräte“ stellst du ein, wann Zwergentakt nach Updates sieht, höchstens zweimal am Tag. Voreingestellt ist 20 Uhr."},
            {"5.8", "", "🔄", "Selbst abgleichen holt Neues sofort", "Nach dem Herunterziehen wartet die App kurz auf den neuesten Stand und sagt, ob etwas Neues von den anderen dabei war."},
            {"5.8", "", "📦", "In Vorbereitung: Dateiformat .zwergenfile", "Eine spätere Version speichert eure Daten sparsamer und gleicht schneller ab. Die Datei bekommt Fächer, je Kind und Jahr eines. Gelesen wird nur, was sich geändert hat. Die App übernimmt dann alle Einträge von selbst, jetzt müsst ihr nichts tun."},
            {"5.7", "", "✅", "Ehrlicher Abgleich", "„Abgeglichen“ steht nur noch da, wenn wirklich Internet da war. Die anderen Handys bestätigen, was angekommen ist."},
            {"5.7", "G", "🚑", "Notfall-Patch", "Bei schweren Fehlern lädt die App die Reparatur selbst und sichert vorher alle Einträge."},
            {"5.7", "C", "🔄", "Knopf zum Abgleichen", "Der runde Knopf unten in der Ecke gleicht auf jeder Seite sofort ab."}};
    /** Letzte Version ohne dieses Fenster, die für alle erschienen ist. */
    private static final String BEFORE = "5.6";

    private Fresh() {}

    /** Browser und Windows, siehe desktop/adapt.py. */
    private static boolean computer() {
        return false;
    }

    /** Was seit einer Version dazukam. since leer = alles. */
    static List<String[]> since(String since, String now, boolean github, boolean computer) {
        List<String[]> l = new ArrayList<>();
        for (String[] x : ALL) {
            if (compare(x[0], now) > 0 || !since.isEmpty() && compare(x[0], since) <= 0) continue;
            if (x[1].equals(GITHUB) && (!github || computer) || x[1].equals(FULL) && !Edition.medical || x[1].equals(COMPUTER) && !computer || x[1].equals(ANDROID) && computer) continue;
            l.add(x);
        }
        return l;
    }

    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = number(x, i) - number(y, i);
            if (d != 0) return d;
        }
        return 0;
    }

    private static int number(String[] parts, int i) {
        return i < parts.length && parts[i].matches("\\d{1,6}") ? Integer.parseInt(parts[i]) : 0;
    }

    /** Beim Öffnen auf „Heute“. Wer die App gerade erst installiert hat, sieht nichts. */
    static void open(MainActivity a) {
        SharedPreferences p = a.getSharedPreferences("phone", Context.MODE_PRIVATE);
        String now = a.version(), last = p.getString("fresh", a.store.hasBirthDay ? BEFORE : now);
        if (now.isEmpty() || now.equals(p.getString("fresh", ""))) return;
        p.edit().putString("fresh", now).apply();
        List<String[]> l = since(last, now, Updates.here(), computer());
        // Ein Handy mit der Rolle „Kind“ zeigt nur die einfache Ansicht.
        if (!l.isEmpty() && !Sync.child(a)) show(a, l);
    }

    static void all(MainActivity a) {
        show(a, since("", a.version(), Updates.here(), computer()));
    }

    private static void show(MainActivity a, List<String[]> list) {
        LinearLayout box = a.life.form();
        String version = "";
        for (String[] x : list) {
            if (!x[0].equals(version)) box.addView(Ui.text(a, T.t("Version {0}", x[0]), 14, Ui.DIM), Ui.full(a, version.isEmpty() ? 0 : 22));
            version = x[0];
            box.addView(Ui.text(a, x[2] + "  " + T.t(x[3]), 17, Ui.ACCENT), Ui.full(a, 12));
            box.addView(Ui.text(a, T.t(x[4]), 15, Ui.TEXT), Ui.full(a, 2));
        }
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Neu in Zwergentakt")).setView(s).setPositiveButton(T.t("Verstanden"), null).show();
    }
}
