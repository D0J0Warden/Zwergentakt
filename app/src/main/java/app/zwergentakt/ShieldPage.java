package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;

/** Infoblatt: wer die Daten lesen kann, auch nach einem Ausschluss, und welchen Weg sie nehmen. Dasselbe steht in INFOBLATT-DATENSCHUTZ.md. */
final class ShieldPage {
    static final String NAME = "Zugriff und Übertragung";

    private ShieldPage() {}

    static void draw(MainActivity a, LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, NAME, T.t("Wer eure Daten sehen kann und welchen Weg sie nehmen"));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 6)));
        page.addView(Ui.title(a, T.t("Wer hat Zugriff?")));
        point(a, page, "📱", T.t("Einträge auf deinem Gerät"), T.t("Sie liegen im geschützten Speicher der App. Einen Server von Zwergentakt gibt es nicht, und der Entwickler bekommt keine Einträge."));
        point(a, page, "👨‍👩‍👧", T.t("Die Datei der Familie"), T.t("Lesen kann sie nur, wer die Datei und einen gültigen Code hat. Jede Person hat einen eigenen. Der Einladungscode gilt einmal, danach bekommt das Handy einen neuen. Google Drive oder ein anderer Speicherort sieht nur eine verschlüsselte Datei (AES-256) mit Name, Größe und Zeit."));
        point(a, page, "👥", T.t("Rollen"), T.t("Die Rolle bestimmt, was jemand sehen und ändern darf. Jede Person hat einen eigenen Schlüssel, und jedes Handy prüft, von wem eine Änderung kommt. Bereiche, die jemand nicht sehen soll, liegen für diese Person unlesbar in der Datei. Das gilt, sobald alle Handys mindestens Version 6.0.32 haben. Wer die Familie verlässt, kann Neues nicht mehr lesen, behält aber, was schon auf dem Handy war."));
        point(a, page, "🧸", T.t("Babysitter und Betreuung"), T.t("Sie bekommen nur den Auszug, den du auswählst, entweder als verschlüsselten QR-Code oder über eine eigene Datei. Den QR-Code öffnet nur das Handy, dessen Schlüssel du vorher gescannt hast. Eure Familiendatei öffnen sie damit nicht. Ohne Datei bleiben die Angaben auf dem anderen Handy, bis sie dort nach der Rückgabe entfernt werden."));
        point(a, page, "💾", T.t("Sicherungen"), T.t("Eine Sicherung öffnet dein Passwort oder Wiederherstellungscode, ohne Passwort euer eigener Code. Hast du weder Passwort noch Familie, kann jede Zwergentakt-App sie öffnen. Eine Organisation steht deshalb nur in Sicherungen mit Passwort."));

        page.addView(Ui.title(a, T.t("Wenn du jemanden entfernst")));
        point(a, page, "🚪", T.t("Was sofort endet"), T.t("Beim nächsten Abgleich schreibt die App die Datei neu. Der Code der Person passt dann nicht mehr, und ihr Handy meldet, dass es keinen Zugang mehr hat. Offene Einladungen verfallen."));
        point(a, page, "🔁", T.t("Neue Codes für alle anderen"), T.t("Wer dabei war, könnte sich mit Fachwissen auch die Codes der anderen gemerkt haben. Deshalb holt sich jedes Handy ab Version 6.0 beim nächsten Abgleich von selbst einen neuen. Fertig ist das erst, wenn alle Handys einmal abgeglichen haben."));
        point(a, page, "📦", T.t("Was die Person behält"), T.t("Was schon auf ihrem Handy ist, bleibt dort. Auch ältere Fassungen der Datei und frühere Sicherungen, die sie noch hat, lassen sich weiter öffnen. Das kann keine App zurückholen. Nur Kinder aus einer Betreuung und Daten einer Organisation mit gemeinsamer Datei entfernt die App dort beim nächsten Abgleich."));
        point(a, page, "✅", T.t("Was du selbst tun solltest"), T.t("1. Nimm der Person am Speicherort, zum Beispiel in Google Drive, den Zugriff auf die Datei. Solange sie ihn hat, könnte sie die Datei löschen oder überschreiben und ältere Fassungen laden.\n2. Öffne Zwergentakt auf allen anderen Handys einmal mit Internet.\n3. Verschicke offene Einladungen neu.\n\nBei einem verlorenen Handy gehst du genauso vor."));

        page.addView(Ui.title(a, T.t("Welchen Weg nehmen die Daten?")));
        point(a, page, "☁️", T.t("In der Familie"), T.t("Handy, verschlüsselte Datei, Handy. Den Transport übernimmt der Speicherort, den du aussuchst, zum Beispiel Google Drive. Ohne Familie wird nichts übertragen."));
        point(a, page, "📲", T.t("Mit Kita, Schule und Verein (Beta)"), T.t("Von sich aus nur als verschlüsselter QR-Code von Bildschirm zu Kamera. Wer den Code nur abfotografiert, kann ihn nicht lesen. Lesen kann ihn die Organisation, deren Verbindungscode du gescannt hast. Danach liegen die Angaben auf ihren Geräten. Die gleichen sich ebenfalls per QR-Code, direkt im selben WLAN oder über eine eigene verschlüsselte Datei ab. Ein entferntes Gerät kann neue Stände nicht mehr lesen, behält ohne gemeinsame Datei aber, was schon darauf ist. Um Löschung bittest du in der App, löschen muss die Organisation.") + " " + T.t("Ist es zu viel für einen QR-Code, verbindet er die beiden Android-Geräte direkt über WLAN, ebenso verschlüsselt und ohne Internet."));
        point(a, page, "📮", T.t("Post von zu Hause (freiwillig)"), T.t("Bietet eine Einrichtung das an und stimmst du zu, gehen dieselben verschlüsselten Briefe auch über ihre eigene Cloud, eine direkte Leitung zu ihrem Gerät oder ihren Matrix-Server. Zwergentakt betreibt davon nichts. Der jeweilige Anbieter sieht, wann etwas kommt und wie groß es ist, aber nie den Inhalt."));
        point(a, page, "✈️", T.t("Was du selbst verschickst"), T.t("Berichte, Tabellen, Karten und Nachrichten gehen unverschlüsselt an die App oder den Ort, den du wählst."));
        point(a, page, "🌐", T.t("Andere Verbindungen"), T.t("YouTube, Spracherkennung, Quellenprüfung und Updates sprechen mit ihren Anbietern, aber ohne eure Einträge. Beim Sprechen kann deine Stimme an den Anbieter der Spracherkennung gehen. Einzelheiten stehen in der Datenschutzerklärung."));
        page.addView(Ui.button(a, T.t("Datenschutzerklärung"), false, v -> a.browse(privacy())), Ui.full(a, 18));
    }

    static String privacy() {
        return "https://github.com/D0J0Warden/Zwergentakt/blob/main/PRIVACY" + (T.lang.equals("de") ? "" : ".en") + ".md";
    }

    private static void point(MainActivity a, LinearLayout page, String emoji, String title, String text) {
        a.start.point(page, emoji, title, text);
    }
}
