package app.zwergentakt;

import android.widget.LinearLayout;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Kaufratgeber ohne Marken und ohne Werbung. Die Texte sind selbst geschrieben, die Angaben stammen aus den genannten Quellen, Stand Dezember 2026.
 */
final class BuyPage {
    private static final class Topic {
        final String name, emoji;
        /** Bis zu diesem Alter in Monaten steht das Thema oben. */
        final int from, to;
        final String[] lines, sources;

        Topic(String name, String emoji, int from, int to, String[] lines, String... sources) {
            this.name = name;
            this.emoji = emoji;
            this.from = from;
            this.to = to;
            this.lines = lines;
            this.sources = sources;
        }
    }

    /** Übliche Gewichte je Windelgröße in kg, die Marken weichen ab. */
    static final double[][] DIAPERS = {{2, 5}, {4, 8}, {6, 10}, {9, 14}, {11, 16}, {13, 18}, {15, 99}};

    private static final Topic[] TOPICS = {
            new Topic("Windeln", "🧷", 0, 36, new String[] {
                    "Die Größe richtet sich nach dem Gewicht: 1 etwa 2 bis 5 kg, 2 etwa 4 bis 8 kg, 3 etwa 6 bis 10 kg, 4 etwa 9 bis 14 kg, 5 etwa 11 bis 16 kg, 6 etwa 13 bis 18 kg, 7 ab etwa 15 kg.",
                    "Die Bereiche überschneiden sich, und jede Marke rechnet etwas anders. Es zählt die Angabe auf der Packung.",
                    "Zu klein: Die Windel drückt an Bauch oder Beinen oder läuft oft aus. Zu groß: Sie steht an den Beinen ab.",
                    "Am Bauch sollten etwa zwei Finger Platz haben.",
                    "Kaufe von einer neuen Größe erst eine kleine Packung und keinen großen Vorrat der alten."}, "familie.de, Windelgrößen", "https://www.familie.de/baby/windelgroesse/"),
            new Topic("Kleidung", "👕", 0, 144, new String[] {
                    "Die Größe entspricht der Körpergröße in Zentimetern. Größe 92 passt also bis etwa 92 cm.",
                    "Gehe nach der gemessenen Größe und nicht nach dem Alter, Kinder wachsen verschieden schnell.",
                    "Je nach Marke fällt dieselbe Größe anders aus."}, "familie.de, Kindergrößen", "https://www.familie.de/kleinkind/entwicklung-erziehung/kindergroessen/"),
            new Topic("Babyschlafsack", "😴", 0, 36, new String[] {
                    "Länge: Körpergröße ohne Kopf, dazu 10 cm Platz für die Beine.",
                    "Der Kopf darf nicht durch den Halsausschnitt passen. Zwischen Hals und Stoff passt ein Finger.",
                    "Die Armlöcher sollen eng genug sein, damit dein Kind nicht hineinrutscht.",
                    "Ein höherer TOG-Wert heißt wärmer. Entscheidend sind trotzdem Raumtemperatur und Kleidung: Zwischen den Schulterblättern soll es warm sein, aber nicht verschwitzt.",
                    "Als Raumtemperatur zum Schlafen gelten etwa 18 °C. Die Matratze soll fest und flach sein."}, "Öko-Test, Babyschlafsäcke", "https://www.oekotest.de/kinder-familie/Babyschlafsack-Test-In-welchem-Schlafsack-Babys-sicher-schlafen_111622_1.html",
                    "kindergesundheit-info.de, Sicher schlafen", "https://www.kindergesundheit-info.de/themen/schlafen/0-12-monate/schlafumgebung/sicher-schlafen/"),
            new Topic("Sternenhimmelprojektor und Nachtlicht", "🌌", 0, 120, new String[] {
                    "Achte auf warmes Licht: Warmweiß geht bis etwa 3.300 Kelvin und enthält wenig Blau. Blaues Licht am Abend bremst das Schlafhormon Melatonin.",
                    "Hilfreich sind dimmbares Licht, eine Abschaltautomatik und ein Modell ohne laute Geräusche.",
                    "Stelle den Projektor so auf, dass dein Kind nicht aus der Nähe hineinsehen kann. Kinderaugen lassen mehr blaues Licht durch als die Augen Erwachsener.",
                    "Manche Geräte arbeiten mit einem Laser. Privat verkauft werden dürfen nur die Klassen 1, 2 und eingeschränkt 3R. Am besten ist Klasse 1 oder ein Gerät nur mit LED. In den Strahl soll niemand blicken.",
                    "Bei Lampen steht auf der Packung manchmal die Risikogruppe. Für das Zuhause gelten die freie Gruppe (RG 0) oder RG 1.",
                    "Zum Schlafen ist es am besten dunkel, ein kleines Nachtlicht genügt, wenn dein Kind eines möchte."}, "Bundesamt für Strahlenschutz, Beleuchtung", "https://www.bfs.de/DE/themen/opt/anwendung-alltag-technik/beleuchtung/empfehlungen/empfehlungen_node.html",
                    "Bundesamt für Strahlenschutz, Laser", "https://www.bfs.de/DE/themen/opt/anwendung-alltag-technik/laser/schutz/schutz_node.html", "kindergesundheit-info.de, Schlafstörer", "https://www.kindergesundheit-info.de/themen/schlafen/alltagstipps/schlafprobleme/schlafstoerer-vermeiden/"),
            new Topic("Babyfon", "📻", 0, 48, new String[] {
                    "Es lohnt sich vor allem, wenn ihr weit auseinander schlaft, zum Beispiel auf verschiedenen Etagen.",
                    "Wähle ein Gerät mit möglichst geringer Sendeleistung und stelle es mit Abstand zum Bett auf, Netzteile ebenso.",
                    "Mit Akku oder Batterie läuft es auch bei Stromausfall weiter.",
                    "Kameras im Internet lassen sich angreifen. Ändere das voreingestellte Passwort und halte das Gerät aktuell."}, "kindergesundheit-info.de, Babyüberwachungsgeräte", "https://www.kindergesundheit-info.de/themen/schlafen/0-12-monate/schlafumgebung/babyueberwachungsgeraete/"),
            new Topic("Autokindersitz", "🚗", 0, 144, new String[] {
                    "In Deutschland ist ein Kindersitz Pflicht, bis dein Kind 12 Jahre alt oder 150 cm groß ist.",
                    "Neue Sitze gibt es nur noch nach der Norm UN R129, oft „i-Size“ genannt. Sie richtet sich nach der Körpergröße. Gebrauchte Sitze nach R44/03 und R44/04 sind weiter erlaubt, ältere nicht.",
                    "Bei R129 fahren Kinder bis 15 Monate gegen die Fahrtrichtung. Der ADAC empfiehlt das bis etwa zwei Jahre.",
                    "Probiere den Sitz vor dem Kauf mit deinem Kind im eigenen Auto aus."}, "ADAC, Kindersitz-Normen", "https://www.adac.de/verkehr/verkehrssicherheit/kindersicherheit/kindersitzberater/kindersitz-normen/"),
            new Topic("Kinderschuhe", "👟", 9, 120, new String[] {
                    "Vor den Zehen sollen innen etwa 12 mm Platz sein.",
                    "Miss so: Umriss des Fußes auf Pappe zeichnen, 12 bis 15 mm zugeben, ausschneiden und in den Schuh legen. Es zählt der längere Fuß.",
                    "Prüfe bei kleinen Kindern alle zwei bis drei Monate nach, die Füße wachsen im Alter von ein bis drei Jahren etwa 1,5 mm im Monat."}, "Apotheken Umschau, Kinderschuhe", "https://www.apotheken-umschau.de/familie/entwicklung/kinderschuhe-kaufen-wie-eltern-passende-groesse-finden-1141613.html"),
            new Topic("Spielzeug", "🧸", 0, 120, new String[] {
                    "Das CE-Zeichen ist nur eine Erklärung des Herstellers. Beim GS-Zeichen hat eine unabhängige Stelle geprüft.",
                    "Für kleine Kinder nichts mit Kleinteilen, langen Schnüren oder losen Teilen. Beachte die Altersangabe.",
                    "Batteriefächer müssen fest zu sein. Verschluckte Knopfzellen sind sehr gefährlich.",
                    "Riecht ein Spielzeug unangenehm, lass es im Laden.",
                    "Vorsicht bei sehr hellen, vor allem blauen LEDs: Kinder blicken gern von Nahem hinein."}, "Bundesumweltministerium, Sicheres Spielzeug", "https://www.bundesumweltministerium.de/pressemitteilung/sicheres-spielzeug-spielzeug-in-der-weihnachtszeit-verantwortungsvoll-verschenken",
                    "Bundesamt für Strahlenschutz, Beleuchtung", "https://www.bfs.de/DE/themen/opt/anwendung-alltag-technik/beleuchtung/empfehlungen/empfehlungen_node.html"),
            new Topic("Fahrradhelm", "🚲", 12, 168, new String[] {
                    "Achte auf die Norm DIN EN 1078.",
                    "Der Helm sitzt fest und wackelt nicht, reicht tief in die Stirn und schützt Schläfen und Hinterkopf. Unter den Kinnriemen passt ein Finger.",
                    "Nach einem Sturz gehört er ersetzt, auch ohne sichtbaren Schaden.",
                    "Auf dem Spielplatz immer absetzen, dein Kind könnte mit dem Riemen hängen bleiben."}, "kindergesundheit-info.de, Fahrradhelm", "https://www.kindergesundheit-info.de/fileadmin/user_upload/kindergesundheit-info.de/Download/Unfallverhuetung/Sicherheitsregeln_Strasse_Verkehr/Sicherheitshinweise-Fahrradhelm_BZgA_kindergesundheit-info.pdf"),
            new Topic("Schulranzen", "🎒", 60, 132, new String[] {
                    "Die Norm DIN 58124 verlangt etwa 10 Prozent reflektierende und 20 Prozent leuchtende Flächen. So ist dein Kind am Tag und im Dunkeln gut zu sehen.",
                    "Die Schultergurte sind mindestens 4 cm breit, ein Brustgurt lässt sich in Länge und Höhe einstellen.",
                    "Lass dein Kind ihn gefüllt aufsetzen und eine Weile damit laufen."}, "DIN, Schulranzenkauf", "https://www.din.de/resource/blob/859460/8b0b7d105ebe96226536d094c6fe45bb/presseinfo-zum-thema-schulranzenkauf-data.pdf")};

    private static final Set<String> OPEN = new HashSet<>();
    private final MainActivity a;

    BuyPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Kaufratgeber", T.t("Größen und worauf es ankommt, ganz ohne Marken und ohne Werbung. Tippe auf ein Thema."));
        LifePage.heart(a, page);
        double months = a.store.months();
        for (int pass = 0; pass < 2; pass++) {
            boolean title = false;
            for (Topic t : TOPICS) {
                boolean fits = months < 0 || months >= t.from && months < t.to;
                if (fits != (pass == 0)) continue;
                if (pass == 1 && !title) {
                    page.addView(Ui.title(a, T.t("Für ein anderes Alter")));
                    title = true;
                }
                topic(page, t);
            }
        }
        a.life.hint(page, T.t("Zusammengefasst in eigenen Worten, Stand Dezember 2026. Ohne Gewähr, es gelten die Angaben der Hersteller. Zwergentakt bekommt für nichts davon Geld."));
    }

    private void topic(LinearLayout page, Topic t) {
        LinearLayout box = new Fold(a, page, OPEN, t.name, T.t(t.lines[0])).body;
        String mine = mine(t.name);
        if (!mine.isEmpty()) box.addView(Ui.text(a, mine, 16, Ui.ACCENT), Ui.full(a, 8));
        for (String s : t.lines) box.addView(Ui.text(a, "• " + T.t(s), 15, Ui.TEXT), Ui.full(a, 8));
        for (int i = 0; i < t.sources.length; i += 2) {
            String url = t.sources[i + 1];
            box.addView(Ui.button(a, T.t("Quelle: {0}", t.sources[i]), false, v -> a.browse(url)), Ui.full(a, 8));
        }
    }

    static String sizes(double kg) {
        String s = "";
        for (int i = 0; i < DIAPERS.length; i++) if (kg >= DIAPERS[i][0] && kg <= DIAPERS[i][1]) s += (s.isEmpty() ? "" : "/") + (i + 1);
        return s;
    }

    /** Kleidergrößen steigen in Schritten von 6 cm. */
    static int clothes(double cm) {
        return Math.max(50, 50 + 6 * (int) Math.ceil((cm - 50) / 6));
    }

    /** Aus dem letzten Eintrag zu Gewicht oder Größe, höchstens drei Monate alt. */
    private String mine(String topic) {
        int type = topic.equals("Windeln") ? Event.WEIGHT : topic.equals("Kleidung") ? Event.HEIGHT : -1;
        if (type < 0) return "";
        Event last = null;
        List<Event> all = a.store.seenEvents();
        for (Event e : all) if (e.type == type && e.at > System.currentTimeMillis() - 92 * SleepMath.DAY) last = e;
        if (last == null || type == Event.WEIGHT && sizes(last.value).isEmpty()) return "";
        return type == Event.WEIGHT ? T.t("{0} wog zuletzt {1} kg. Dazu passt meist Größe {2}.", a.babyName(), Event.number(last.value), sizes(last.value).replace("/", " " + T.t("oder") + " "))
                : T.t("{0} war zuletzt {1} cm groß. Dazu passt meist Größe {2}.", a.babyName(), Event.number(last.value), clothes(last.value));
    }
}
