package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Zeigt nach einem Update einmal, was neu ist. Zu jeder Version gehört hier mindestens eine Zeile, sonst bleibt das Fenster zu. */
final class Fresh {
    /** Für wen eine Zeile gilt: alle, nur die Android-App von GitHub, alle außer der Fassung für Google Play, nur Browser und Windows, nur Android. */
    private static final String GITHUB = "G", FULL = "F", COMPUTER = "C", ANDROID = "A";
    /** Version, für wen, Bild, Überschrift, Satz. Das Neueste zuerst, ältere Versionen dürfen nach einer Weile weg. */
    static final String[][] ALL = {
            {"6.0.40", "", "🎭", "Überraschung im Nachtlicht", "Schalte das Nachtlicht ein und tippe auf das Zahnrad. Im Schattentheater warten neun Welten, Geschichten zum Vorlesen und Figuren mit kleinen Kunststücken. Was der Drache kann, findet ihr am besten selbst heraus."},
            {"6.0.40", "", "🔑", "Jede Person mit eigenem Schlüssel", "Ein Code, der alles öffnet, entfällt. Jedes Handy prüft selbst, wer was ändern durfte, und verborgene Bereiche kann niemand sonst lesen. Die App stellt von selbst um, sobald alle Handys der Familie diese Version haben."},
            {"6.0.40", "", "🎚️", "Du bestimmst, wer was sieht", "Schon beim Einladen legst du für jede Person einzeln fest, was sie sehen und ändern darf."},
            {"6.0.40", "", "⏳", "QR-Codes gelten nur kurz", "Ein Code zur Übergabe gilt eine Stunde und nur einmal, eine Einladung 7 Tage. Für jede Übergabe gibt es neue Schlüssel."},
            {"6.0.40", "", "🍲", "Essensplan für zu Hause", "Plane die Woche, sieh gleich, was es in Kita oder Schule gibt, und setze die Zutaten mit einem Tipp auf die Einkaufsliste. Zu finden unter „Orga“."},
            {"6.0.40", "", "📖", "Rezepte", "Speichere eure Rezepte im Essensplan, rechne sie auf mehr Personen um und setze die Zutaten auf die Einkaufsliste. Rezepte und die ganze Woche lassen sich als Bild versenden."},
            {"6.0.40", "", "🌐", "Rezepte aus dem Internet", "Unter „Essensplan“, „Rezepte“ übernimmst du Zutaten aus einem Link oder aus kopiertem Text. Die Anleitung bleibt auf der Seite, der Link steht im Rezept."},
            {"6.0.40", "", "🗑️", "Müllkalender", "Sieh, welche Tonne wann dran ist, und lass dich am Abend vorher erinnern. Trag einen Rhythmus ein oder lies die Datei vom Abfallkalender eurer Stadt ein. Zu finden unter „Orga“."},
            {"6.0.40", "", "🏠", "Mehrere Abfallkalender", "Für Zuhause, Oma und die Ferienwohnung: Lies für jede Adresse eine eigene Datei ein und wähle auf jedem Handy, welche zu sehen sind."},
            {"6.0.40", "", "💝", "Vorlieben und Notizen", "Notiere Lieblingsessen, Lieblingsfarbe, was tröstet und mehr, für jedes Kind und jede Person der Familie. Zu finden unter „Orga“."},
            {"6.0.40", "", "📤", "Termine für andere Kalender", "Speichere den Kalender als .ics-Datei, zum Beispiel für Google Kalender oder Outlook. Private Termine fehlen darin."},
            {"6.0.40", "", "🦷", "Zahnkalender als Bild", "Die Übersicht aller Zähne lässt sich als Bild versenden oder ausdrucken."},
            {"6.0.40", "", "📆", "Termine mit Ende und über mehrere Tage", "Vom Elternabend bis zur Klassenfahrt: Den ersten und den letzten Tag tippst du direkt im Kalender an, darunter stehen die Uhrzeiten. Das Formular ist kürzer, Seltenes steht hinter „Mehr“."},
            {"6.0.40", "", "🔁", "Neue Wiederholungen", "Termine wiederholen sich auch alle zwei Wochen oder jährlich. Fällt einer einmal aus, bleibt der Rest der Reihe stehen."},
            {"6.0.40", "", "📥", "Kalenderdateien einlesen", "Eltern übernehmen Termine aus Dateien mit der Endung .ics, zum Beispiel vom Verein oder vom Abfallkalender. Vorher siehst du alles und wählst aus."},
            {"6.0.40", "", "🖼️", "Kalender als Bild versenden", "Woche, Monat oder Jahr ohne Terminliste, als PDF oder als Bild zum direkten Verschicken."},
            {"6.0.40", "", "🧃", "Kleine Korrekturen", "Der Kalender beginnt immer beim aktuellen Monat, und „Was möchtet ihr festhalten?“ fragt jetzt auch nach der Kita. Im Browser und unter Windows stimmt jetzt die Sommerzeit. Prüft dort eingetragene Termine für den Sommer, sie können um eine Stunde verschoben sein."},
            {"6.0", "", "🗂️", "Neues Dateiformat .zwergenfile", "Die gemeinsame Datei wird kleiner und bleibt auch nach Jahren schnell. Die App stellt von selbst um, sobald alle Handys der Familie 6.0 haben, und legt vorher eine Kopie an. Du musst nichts tun."},
            {"6.0", "", "🎤", "Sprechen und fotografieren bei Kita und Schule", "Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Schließtage und Termine: Sag alles hintereinander oder fotografiere den Zettel. Die App teilt es auf, du prüfst es vor dem Speichern."},
            {"6.0", "", "🍝", "Speiseplan für den ganzen Monat", "Fotografiere den Plan deiner Kita, auch wenn er vier Wochen umfasst. Die App schreibt jedes Gericht zum richtigen Tag, und das Essen von heute steht groß auf „Heute“."},
            {"6.0", "", "🧪", "Beta-Module an einem Ort", "Was noch in Erprobung ist, zum Beispiel Budgetplaner, Vorrat, Betreuung und Album, steht unter „Orga“ jetzt zusammen im Reiter „Beta-Module“."},
            {"6.0", "", "🔴", "Ein Tipp auf das Mikrofon genügt", "Statt langer Knöpfe steht überall nur ein farbiges Mikrofon. Ein Tipp nimmt gleich auf, noch ein Tipp macht Pause, und die Farbe zeigt, was gerade läuft."},
            {"6.0", "", "🗣️", "Mehreres hintereinander sagen", "Einkäufe, To-dos, Aufgaben, Wünsche und Geschenke nennst du einfach nacheinander, die App macht einzelne Einträge daraus. Auch eine Aufnahme im Tagebuch lässt sich aufteilen."},
            {"6.0", "", "🖼️", "Fotos und Aufnahmen an mehr Stellen", "Auch an Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Elternabende und Fristen hängst du jetzt ein Foto oder eine Aufnahme."},
            {"6.0", "", "👨‍👩‍👧", "Termine für Mama, Papa, Kinder oder alle", "Unter „Alle Termine“ wählst du, für wen ein Termin ist. Die Übersicht zeigt alles von allen, auch Elternabende, Klassenarbeiten und Schließtage."},
            {"6.0", "", "🔒", "Private Termine", "Das Schloss am Termin macht ihn privat: Nur dein Handy zeigt ihn und erinnert daran. Ist er vorbei, steht im Archiv nur noch „Privater Termin“."},
            {"6.0", "", "🗄️", "Nach dem Termin", "Sechs Stunden danach fragt die App, ob er erledigt ist oder verschoben werden soll. Erledigtes liegt im Archiv, und „Gelesen“ räumt Termine von „Heute“ weg."},
            {"6.0", "", "📆", "Kalender für alle Termine", "Woche, Monat, drei Monate oder ein ganzes Jahr, von vor drei Jahren bis in zehn Jahren. Wiederkehrendes, Schulferien und Schließtage stehen gleich mit drin."},
            {"6.0", "", "🔺", "Farben für jede Person", "Im Kalender zeigt ein farbiges Dreieck, für wen ein Termin ist: in der Woche, im Monat und im Jahr."},
            {"6.0", "", "🎂", "Geburtstage", "Die der Kinder stehen von selbst im Kalender, alle anderen trägst du einmal ein. Auf Wunsch erinnert dich die App bis zu zwei Wochen vorher."},
            {"6.0", ANDROID, "🔐", "App-Sperre", "Vor neugierigen Blicken geschützt: Auf Wunsch öffnet sich die App erst nach PIN oder Fingerabdruck. Einschalten in den Einstellungen unter „Familie und Elternsperre“."},
            {"6.0", "", "📤", "Kalender exportieren", "Speichere „Alle Termine“ als PDF zum Ausdrucken oder als Tabelle. Mit „Nur Geburtstage“ wird daraus ein Geburtstagskalender."},
            {"6.0", "", "🤫", "Bei Stille aufhören", "Sagt fünf Sekunden lang niemand etwas, endet die Aufnahme und wird gespeichert. Beim Sprechen statt Tippen macht das Mikrofon dann Pause."},
            {"6.0", "", "🧸", "Betreuung nur mit QR-Codes", "Babysitter und Großeltern scannen einen Code und haben alles, was du freigibst. Am Ende scannst du ihren Code und hast ihre Einträge. Ohne Konto, ohne Datei, ohne Internet."},
            {"6.0", "", "🔳", "Ein QR-Code genügt", "Bei Übergaben zeigt die App nur noch einen Code. Ist es viel, verbindet er die beiden Android-Handys direkt, ohne Internet und verschlüsselt."},
            {"6.0", "", "🧭", "Alle Termine aufgeräumt", "Ein Knopf zum Eintragen, ein Filter und alles an einem Ort, auch Elternabende, Fristen und Klassenarbeiten. Ein Tipp öffnet den Eintrag direkt."},
            {"6.0", "", "⭐", "Eingelöste Sterne", "Unter „Aufgaben und Sterne“ steht jetzt, wann welche Belohnung eingelöst wurde. Ein Versehen nimmst du dort zurück. Belohnungen sind auf Wunsch nur einmal einlösbar."},
            {"6.0", "", "🎁", "Geschenkliste", "Ideen, Besorgtes und wer was schenkt, auch mit Foto oder Aufnahme. Handys mit der Rolle „Kind“ zeigen davon nichts."},
            {"6.0", "", "📮", "Post von zu Hause (Beta)", "Bietet eure Kita oder Schule es an und stimmst du zu, antwortest du auch von zu Hause. Alles ist verschlüsselt, und einen Server von Zwergentakt gibt es nicht."},
            {"6.0", "", "🚦", "Helferleiste", "Zieh den farbigen Streifen am rechten Rand nach links. Das Fragezeichen zeigt, was auf der Seite zu wissen ist, und öffnet den Guide, das Zahnrad führt zu den passenden Einstellungen. Der Pfeil führt zu Updates und Neuem. Festgehalten lässt sich die Leiste nach oben und unten schieben."},
            {"6.0", "", "💚", "Favoritenleiste", "Zieh den grünen Streifen am linken Rand nach rechts. Dort stehen bis zu drei Favoriten, ein Tipp öffnet sie. Festgehalten lässt sich die Leiste nach oben und unten schieben. Ein langer Tipp auf einen Favoriten tauscht ihn aus."},
            {"6.0", ANDROID, "🔋", "Energiesparen", "Kommen Erinnerungen oder Einträge zu spät, bremst oft das Handy. In den Einstellungen unter „Energiesparen“ siehst du, ob das so ist, und kommst direkt zur passenden Seite deines Handys."},
            {"6.0", "", "⏱️", "Kurzer Schlaf zählt nicht", "Schlaf unter 5 Minuten speichert die App nicht mehr und sagt dir Bescheid. So verfälscht ein Versehen weder Statistik noch Vorhersage."},
            {"6.0", "", "👆", "Mehr wischen", "Nach links und rechts wechselst du zwischen Heute, Tagebuch, Orga, Statistik und Mehr. Auf „Heute“ blättert ein Wisch über Datum und Bogen von Tag zu Tag. Im Kalender und bei Fotos blättert es weiter, in Listen heißt rechts abhaken und links löschen."},
            {"6.0", "", "🐇", "Schattentheater im Nachtlicht", "Tiere ziehen als Schatten über den Bildschirm und hüpfen, wenn dein Kind sie antippt. Alle Einstellungen vom Nachtlicht liegen jetzt hinter dem Zahnrad unten rechts."},
            {"6.0", "", "💶", "Budgetplaner", "Einnahmen, Ausgaben und Grenzen je Kategorie, für jede Familie eigene. Zu sehen nur für Eltern, bis du es in den Rollen freigibst."},
            {"6.0", "", "🏫", "Kita und Schule per QR-Code (Beta)", "Gib ausgewählte Angaben an eine Einrichtung und bekomme Elternbriefe und Termine zurück, alles verschlüsselt per QR-Code. Einrichtungen legen unter „Orga“ eine Organisation an und arbeiten mit mehreren Geräten."},
            {"6.0", "", "🛡️", "Zugriff und Übertragung", "Ein Infoblatt unter „Mehr“ erklärt, wer eure Daten sehen kann. Entfernst du jemanden aus der Familie, holen sich alle anderen Handys jetzt neue Codes."},
            {"6.0", "", "✅", "Erledigte To-dos und Aufgaben im Tagebuch", "Was du abhakst, steht mit Uhrzeit im Tagebuch, auch Aufgaben der Familie. Abschalten kannst du das unten auf der Seite „To-do-Liste“."},
            {"6.0", "", "🔎", "Alle Einträge durchsuchen", "Unter „Mehr“ findest du jeden Eintrag wieder, vom Termin bis zur Notiz, für alle Kinder und Familien auf deinem Handy."},
            {"6.0", "", "🗑️", "Papierkorb", "Aus Versehen gelöscht? Einträge liegen 30 Tage im Papierkorb und kommen mit einem Tipp zurück."},
            {"6.0", "", "📅", "Termine im Handykalender", "Der kleine Kalender neben Terminen, Elternabenden und Klassenarbeiten übernimmt sie in den Kalender deines Handys."},
            {"6.0", "A", "📲", "Aus anderen Apps teilen", "Schicke eine Nachricht, ein Foto oder ein PDF an Zwergentakt, zum Beispiel aus WhatsApp. Daraus wird ein Termin, eine Hausaufgabe oder ein anderer Eintrag."},
            {"6.0", "", "🧳", "Reise-Packlisten", "Aus Dauer, Ziel und Alter der Kinder entsteht ein Vorschlag, den die ganze Familie abhakt."},
            {"6.0", "", "🛒", "Kaufratgeber", "Windelgrößen, Schlafsack, Sternenhimmelprojektor und mehr: worauf es ankommt, ohne Marken und mit Quellen."},
            {"6.0", "", "💌", "Einladung verschicken", "Die Einladung in die Familie geht mit fertiger Nachricht über WhatsApp und andere Apps hinaus, mit Links zur App und zwei Bildern."},
            {"6.0", "", "🎬", "Einführungsvideo", "Vier Minuten ohne Ton zeigen das Wichtigste. Du findest es unter „Mehr“, es lädt erst auf deinen Tipp."},
            {"6.0", "", "🛟", "Notschalter", "Macht eine Funktion Ärger, schaltest du nur sie ab. Eure Einträge bleiben, wie sie sind."},
            {"5.8", "", "📣", "Neu in Zwergentakt", "Nach jedem Update zeigt dieses Fenster einmal, was sich geändert hat. Später findest du es unter „Mehr“."},
            {"5.8", "A", "📱", "Platz für die Android-Leiste", "Hat dein Handy unten eine Leiste mit drei Tasten, richtet sich die App danach. So wird nichts verdeckt."},
            {"5.8", "F", "😴", "Hinweis bei ungewöhnlich viel Schlaf", "Schläft ein Kind deutlich mehr als sonst, erklärt die App mögliche Gründe und wann ihr Hilfe holen solltet."},
            {"5.8", "F", "📏", "Rückblick auf Wachstumsschübe", "Bei den Wachstumskurven siehst du in den ersten 18 Monaten Tage mit deutlich mehr Schlaf, die ein Schub gewesen sein könnten."},
            {"5.8", "C", "⬇️", "Updates von GitHub", "Auf Wunsch sieht Zwergentakt am Computer einmal am Tag nach einer neuen Version und holt sie auf einen Tipp."},
            {"5.8", "", "➕", "Kacheln direkt auf der Seite ändern", "Auf „Heute“ und im Tagebuch stehen unter den Kacheln „+“ und „−“, in Orga oben ein Knopf."},
            {"5.8", "", "🧩", "Kacheln von anderen übernehmen", "Unter „−“ oder „Menüs anpassen“ übernimmst du mit einem Tipp, wie jemand aus der Familie Heute, Tagebuch und Orga eingerichtet hat."},
            {"5.8", "", "📌", "Pinnwand und Aufgaben fallen auf", "Neue Nachrichten stehen auf „Heute“ als Notizzettel. Deine Aufgaben haben eine eigene Karte, dort hakst du sie direkt ab."},
            {"5.8", "", "👨‍👩‍👧", "Jede Familie für sich", "„Heute“ zeigt Aufgaben, Einkaufslisten, Pinnwand und Abstimmungen nur noch aus der Familie des gewählten Kindes. Kommt in einer anderen Familie etwas Neues, erscheint oben eine kleine Glocke."},
            {"5.8", "", "✈️", "An andere Familien senden", "Der kleine Pfeil neben Terminen und Nachrichten der Pinnwand schickt sie an eine andere Familie. Einen Termin übernimmt dort ein Tipp in den Kalender."},
            {"5.8", "A", "📝", "Aufnahmen mitschreiben", "Ab Android 13 kann der Text von Sprachnotizen und Sprachnachrichten schon beim Sprechen erscheinen. Einschalten kannst du das unter „Einstellungen“, „Bedienung und Sprache“."},
            {"5.8", "F", "🕗", "Uhrzeit für Updates wählen", "Unter „Einstellungen“, „Handy und Geräte“ stellst du ein, wann Zwergentakt nach Updates sieht, höchstens zweimal am Tag. Voreingestellt ist 20 Uhr."},
            {"5.8", "", "🔄", "Selbst abgleichen holt Neues sofort", "Nach dem Herunterziehen wartet die App kurz auf den neuesten Stand und sagt, ob etwas Neues von den anderen dabei war."},
            {"5.8", "", "✅", "Ehrlicher Abgleich", "„Abgeglichen“ steht nur noch da, wenn wirklich Internet da war. Die anderen Handys bestätigen, was angekommen ist."},
            {"5.8", "G", "🚑", "Notfall-Patch", "Bei schweren Fehlern lädt die App die Reparatur selbst und sichert vorher alle Einträge."},
            {"5.8", "C", "🔄", "Knopf zum Abgleichen", "Der runde Knopf unten in der Ecke gleicht auf jeder Seite sofort ab."}};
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

    /** 6.0 heißt in den Neuigkeiten immer 6.0, auch wenn die Dateien dazu eine dritte Stelle haben. */
    static String name(String version) {
        return version.startsWith("6.0.") ? "6.0" : version;
    }

    private static LinearLayout own(MainActivity a, LinearLayout box, String version) {
        box.addView(Ui.text(a, T.t("Version {0}", version), 14, Ui.DIM));
        return box;
    }

    private static LinearLayout older(MainActivity a, LinearLayout box, String version) {
        String name = T.t("Version {0}", version);
        LinearLayout body = Ui.column(a);
        TextView head = Ui.button(a, "", false, null);
        Runnable show = () -> {
            boolean on = body.getVisibility() == View.VISIBLE;
            head.setText(name + (on ? "  ▴" : "  ▾"));
            head.setContentDescription(name + (on ? T.t(", aufgeklappt") : T.t(", zugeklappt")));
        };
        body.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            body.setVisibility(body.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            show.run();
        });
        show.run();
        box.addView(head, Ui.full(a, 16));
        box.addView(body);
        return body;
    }

    private static void show(MainActivity a, List<String[]> list) {
        LinearLayout box = a.life.form();
        String version = "";
        LinearLayout part = box;
        for (String[] x : list) {
            // Offen ist nur die eigene Version, sie steht oben. Alles Ältere klappt ein Tipp auf.
            String name = name(x[0]);
            if (!name.equals(version)) part = version.isEmpty() ? own(a, box, name) : older(a, box, name);
            version = name;
            part.addView(Ui.text(a, x[2] + "  " + T.t(x[3]), 17, Ui.ACCENT), Ui.full(a, 12));
            part.addView(Ui.text(a, T.t(x[4]), 15, Ui.TEXT), Ui.full(a, 2));
        }
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new Popup(a).setTitle(T.t("Neu in Zwergentakt")).setView(s).setPositiveButton(T.t("Verstanden"), null).show();
    }
}
