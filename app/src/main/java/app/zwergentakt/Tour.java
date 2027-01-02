package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Der Guide durch die wichtigsten Seiten. Jedes Thema erklärt kurz, wofür es gut ist, und öffnet dann die echte Seite.
 * Dort rahmt Spots die wichtigen Stellen ein, danach steht unten eine Leiste mit einer kleinen Aufgabe, die sich selbst abhakt.
 */
final class Tour {
    private static final class Topic {
        final String key, emoji, name, why, task;
        /** Die echte Seite. */
        final int tab;
        final boolean birthDay;

        Topic(String key, String emoji, String name, int tab, boolean birthDay, String why, String task) {
            this.key = key;
            this.emoji = emoji;
            this.name = name;
            this.tab = tab;
            this.birthDay = birthDay;
            this.why = why;
            this.task = task;
        }
    }

    /** Die Themen in Gruppen: erst der Name, dann die Schlüssel. Das Erste steht offen da, der Rest ist freiwillig und zugeklappt. */
    private static final String[][] PARTS = {
            {"Das Wichtigste", "walk", "dates", "habits", "family", "team"},
            {"Beta-Module", "beta", "bins", "dinner", "meals", "budget", "care", "link"},
            {"Termine und Gesundheit", "checkups", "vaccines", "pass", "emergency"},
            {"App anpassen", "swipe", "track", "need", "settings", "roles", "awake"},
            {"Mehr entdecken", "talk", "find", "trip"}};

    private final MainActivity a;
    private final StartPage start;
    private final Set<String> open = new HashSet<>();
    private final Topic[] topics;
    /** Das Thema, dessen echte Seite gerade ausprobiert wird, sonst -1. */
    private int trying = -1;

    Tour(MainActivity a, StartPage start) {
        this.a = a;
        this.start = start;
        List<Topic> all = new ArrayList<>(Arrays.asList(
                new Topic("walk", "🧭", T.t("Rundgang durch die App"), 0, false,
                        T.t("Ich führe dich durch die fünf Reiter und zeige dir, was wo steckt. Die Stelle, um die es geht, ist hell und eingerahmt."),
                        T.t("Tippe auf das Eingerahmte oder auf „Weiter“. Es wird dabei nichts eingetragen.")),
                new Topic("dates", "🗓️", T.t("Alle Termine"), MainActivity.DATES, false,
                        T.t("Diese Übersicht zeigt die Termine aller Kinder und der ganzen Familie, auch Elternabende, Klassenarbeiten, Schließtage und Geburtstage, als Liste oder im Kalender. Oben wählst du, wessen Termine du sehen willst."),
                        T.t("Tippe auf „Termin eintragen“ und wähle, für wen er ist. Steht gerade nichts an, geh einfach weiter.")),
                new Topic("habits", "✅", T.t("To-do-Liste"), MainActivity.HABITS, false,
                        T.t("Vitamin D jeden Tag, Baden zweimal pro Woche, Müll immer am Dienstag: Du bestimmst den Rhythmus und die Erinnerung. Was heute dran ist, steht auch auf der Seite „Heute“ und lässt sich mit einem Tipp abhaken."),
                        T.t("Tippe auf „Baden“. Über die drei Punkte stellst du danach ein, wie oft es dran ist.")),
                new Topic("family", "👨‍👩‍👧", T.t("Familie und Einladungen"), MainActivity.FAMILIES, false,
                        T.t("Hier legst du fest, wer dazugehört, auch ohne eigenes Handy. Wen du einlädst, der bekommt einen eigenen Code. Ihr braucht kein Konto bei der App, nur eine gemeinsame Datei in einem Cloud-Speicher, zum Beispiel Google Drive."),
                        T.t("Tippe auf „Person hinzufügen“, zum Beispiel für den anderen Elternteil. Nutzt du die App allein, geh einfach weiter.")),
                new Topic("team", "📌", T.t("Pinnwand, Einkauf und Abstimmungen"), MainActivity.BOARD, false,
                        T.t("Was alle angeht, steht hier und nicht bei einem einzelnen Kind. Lebt ein Kind in zwei Familien, bleiben beide getrennt."),
                        T.t("Pinne eine kurze Nachricht an, getippt oder gesprochen. Einkaufslisten, Aufgaben und Abstimmungen findest du im Reiter Orga.")),
                new Topic("beta", "🧪", T.t("Was heißt Beta?"), MainActivity.ORGA, false,
                        T.t("Diese Bereiche funktionieren, werden aber noch erprobt. Prüfe Wichtiges deshalb selbst noch einmal. Dazu gehören auch Vorrat, Kaufratgeber, Zeitumstellung, Album und Organisation."),
                        T.t("Im Reiter Orga steht alles davon unter „Beta-Module“. Sieh dich dort um.")),
                new Topic("bins", "🗑️", Beta.name(BinPage.NAME), MainActivity.BINS, false,
                        T.t("Lies einmal im Jahr die Kalenderdatei eures Entsorgers ein. Dann steht die Abholung in „Alle Termine“, und die App erinnert dich am Abend vorher. Ab November erinnert sie auch an den Kalender für das neue Jahr."),
                        T.t("Tippe auf „Aus einer Kalenderdatei“ oder auf „Tonne hinzufügen“. Habt ihr die Datei gerade nicht, geh einfach weiter.")),
                new Topic("dinner", "🍲", T.t("Essensplan und Rezepte") + Beta.MARK, MainActivity.DINNER, false,
                        T.t("Plane, was es zu Hause gibt, und speichere eure Rezepte, auch von einer Internetseite. Was fehlt, kommt mit einem Tipp auf die Einkaufsliste."),
                        T.t("Tippe bei einem Tag auf das Plus und trage ein Gericht ein. Braucht ihr das nicht, geh einfach weiter.")),
                new Topic("meals", "🍝", T.t("Speiseplan von Kita und Schule"), MainActivity.MEALS, false,
                        T.t("Fotografiere den Plan, und die App verteilt ihn auf die Tage. Was es heute gibt, steht dann auf der Seite „Heute“. Lies den Text vor dem Speichern noch einmal durch."),
                        T.t("Tippe auf die Kamera oder trage ein Essen von Hand ein. Braucht ihr das nicht, geh einfach weiter.")),
                new Topic("budget", "💶", Beta.name("Budgetplaner"), MainActivity.BUDGET, false,
                        T.t("Plant Einnahmen, Ausgaben und Grenzen je Kategorie. Das sehen nur Eltern, bis du es für andere freigibst. Mit einer Bank verbindet sich die App nicht."),
                        T.t("Trage eine Ausgabe ein oder lege eine Kategorie an. Braucht ihr das nicht, geh einfach weiter.")),
                new Topic("care", "🧸", T.t("Babysitter und Betreuung") + Beta.MARK, MainActivity.CARE, false,
                        T.t("Übergib Kinder für ein paar Stunden an Babysitter, Tagesmutter oder Großeltern. Du bestimmst, was sie sehen. Es genügen QR-Codes: einer bei der Übergabe, einer bei der Rückgabe. Betreust du selbst Kinder, zeigst du hier deinen Code."),
                        T.t("Tippe auf „Betreuung einrichten“. Braucht ihr das gerade nicht, geh einfach weiter.")),
                new Topic("link", "📲", T.t(Place.FAMILY), MainActivity.LINKS, false,
                        T.t("Kita, Schule oder Verein bekommt nur, was du auswählst, und gibt dir Elternbriefe und Termine zurück. Alles wandert als verschlüsselter QR-Code von Bildschirm zu Kamera. Das ist noch eine Beta, und die Einrichtung braucht Zwergentakt auch."),
                        T.t("Tippe auf „Code scannen“, wenn dir eine Einrichtung ihren Verbindungscode zeigt. Sonst geh einfach weiter.")),
                new Topic("checkups", "🩺", T.t("U-Untersuchungen"), MainActivity.CHECKUPS, true,
                        T.t("Aus dem Geburtstag berechnet die App, wann welche Untersuchung ansteht, und erinnert dich an eure Termine."),
                        T.t("Tippe auf eine Untersuchung. Hake sie ab, wenn sie schon war, oder trage den Termin ein.")),
                new Topic("vaccines", "💉", T.t("Impfkalender"), MainActivity.VACCINES, true,
                        T.t("Hier stehen die Empfehlungen der STIKO mit den Daten für euer Kind. Den genauen Plan macht eure Praxis."),
                        T.t("Tippe auf eine Impfung. Hake sie ab, wenn euer Kind sie schon hat, oder trage einen Termin ein.")),
                new Topic("pass", "📒", T.t("Impfausweis"), MainActivity.PASS, true,
                        T.t("Fotografiere den gelben Impfausweis, und die App schlägt Impfstoff, Charge und Datum vor. Prüfe die Angaben vor dem Speichern. Der Ausweis selbst bleibt das gültige Dokument."),
                        T.t("Fotografiere eine Seite oder trage eine Impfung von Hand ein. Liegt der Ausweis gerade nicht bereit, geh einfach weiter.")),
                new Topic("emergency", "🆘", T.t("Notfallkarte"), MainActivity.EMERGENCY, false,
                        T.t("Allergien, Medikamente, Krankenkasse und wichtige Nummern auf einen Blick. Du kannst die Karte auch als PDF oder Scheckkarte teilen."),
                        T.t("Tippe auf ein Feld und trage etwas ein, zum Beispiel die Kinderarztpraxis.")),
                new Topic("swipe", "👆", T.t("Wischen und Leisten am Rand"), 0, false,
                        T.t("Wische zur Seite, um den Reiter zu wechseln. In Listen heißt nach rechts erledigt und nach links löschen.\n\nLinks am Rand wartet die Favoritenleiste, rechts die Helferleiste mit Hilfe und Einstellungen."),
                        T.t("Zieh den grünen Streifen am linken Rand nach rechts. Über das Plus wählst du bis zu drei Favoriten.")),
                new Topic("track", "✏️", T.t("Was ihr festhaltet"), MainActivity.TRACK, false,
                        T.t("Nicht jede Familie möchte alles eintragen. Wählt nur, was euch wichtig ist, zum Beispiel Schlaf oder Medikamente. Das lässt sich jederzeit ändern."),
                        T.t("Tippe an, was ihr eintragen möchtet. Ohne Auswahl bleibt alles sichtbar.")),
                new Topic("need", "🧭", T.t("Eure Bereiche"), MainActivity.NEED, false,
                        T.t("Schule, Kita, Haushalt oder Pinnwand: Blendet aus, was ihr nicht braucht. Dann bleibt die App übersichtlich."),
                        T.t("Tippe an, was ihr nutzen möchtet. Ohne Auswahl bleibt alles sichtbar.")),
                new Topic("settings", "⚙️", T.t("Einstellungen"), MainActivity.SETTINGS, false,
                        T.t("Hier passt du die App an euch an: Schlafzeiten, Erinnerungen, Schriftgröße, Sperre und Sicherung. Alles ist nach Themen sortiert, und jede Änderung gilt sofort."),
                        T.t("Tippe auf „Morgens wach gegen“ und stelle ein, wann ihr meistens aufsteht.")),
                new Topic("roles", "👥", T.t("Rollen und Berechtigungen"), MainActivity.ROLES, false,
                        T.t("Eltern verwalten alles. Bei allen anderen stellst du jede Kategorie einzeln ein: nicht zeigen, ansehen oder ändern. Großeltern sehen am Anfang alles außer dem Budgetplaner und ändern nur Schlaf und Geschenkliste."),
                        T.t("Tippe unten auf „Großeltern und Betreuung“ und sieh dir an, was sie dürfen.")),
                new Topic("awake", "🔋", T.t(AwakeForm.NAME), MainActivity.SETTINGS, false,
                        T.t("Manche Handys bremsen Apps, die nicht offen sind, um Strom zu sparen. Dann kommen Erinnerungen zu spät und Einträge der anderen erst, wenn du die App öffnest. Die App bringt dich direkt zur passenden Seite deines Handys, umstellen kannst nur du."),
                        T.t("Tippe auf „Energiesparen“ und öffne die Akku-Einstellung. Kommt bei dir alles pünktlich, geh einfach weiter.")),
                new Topic("talk", "🎤", T.t("Sprechen und fotografieren"), MainActivity.TASKS, false,
                        T.t("Das farbige Mikrofon hört nach einem Tipp gleich zu, noch ein Tipp macht Pause. Bei Kita, Schule und Terminen sagst du mehreres auf einmal oder fotografierst einen Zettel. Die App teilt es nach Tagen und Fächern auf, und du prüfst es vor dem Speichern."),
                        T.t("Probier es bei den Hausaufgaben: Tippe oben in der Zeile auf Mikrofon, Kamera oder Text. Braucht ihr das gerade nicht, geh einfach weiter.")),
                new Topic("find", "🔎", T.t("Suchen und wiederfinden"), MainActivity.SEARCH, false,
                        T.t("Die Suche geht durch alle Einträge, die dieses Handy sehen darf. Gelöschtes liegt noch 30 Tage im Papierkorb und lässt sich zurückholen."),
                        T.t("Schreibe oder sprich ein Wort, zum Beispiel einen Arzt oder einen Ort.")),
                new Topic("trip", "🧳", T.t("Reise-Packlisten"), MainActivity.TRIP, false,
                        T.t("Aus Dauer, Ziel und dem Alter der Kinder schlägt die App eine Packliste vor. Alle in der Familie haken sie gemeinsam ab."),
                        T.t("Lege eine Reise an. Ist gerade keine geplant, geh einfach weiter."))));
        if (!Edition.medical) all.removeIf(t -> t.key.equals("checkups") || t.tab == MainActivity.VACCINES || t.tab == MainActivity.PASS);
        if (!AwakeForm.here()) all.removeIf(t -> t.key.equals("awake"));
        topics = all.toArray(new Topic[0]);
    }

    /** Welches Thema eine Seite erklärt, -1 = keines. „Heute“ gehört zum Rundgang. */
    int at(int tab) {
        for (int i = 0; i < topics.length; i++) if (topics[i].tab == tab && !topics[i].key.equals("beta")) return i;
        return -1;
    }

    /** Der Name dazu, null = keines. */
    String name(int tab) {
        int i = at(tab);
        return i < 0 ? null : topics[i].name;
    }

    int size() {
        return topics.length;
    }

    private SharedPreferences prefs() {
        return a.getSharedPreferences("start", Context.MODE_PRIVATE);
    }

    private Set<String> seen() {
        return new HashSet<>(prefs().getStringSet("seen", new HashSet<>()));
    }

    private void see(int i) {
        Set<String> s = seen();
        if (s.add(topics[i].key)) prefs().edit().putStringSet("seen", s).apply();
    }

    /** Ob es zu dem Thema schon einen Eintrag gibt. */
    private boolean filled(int i) {
        Store s = a.store;
        switch (topics[i].key) {
            case "awake":
                return AwakeForm.free(a);
            case "swipe":
                return SideStars.own(a);
            case "track":
                return !s.track.isEmpty();
            case "need":
                return !s.need.isEmpty();
            case "checkups":
                for (String name : Guide.CHECKUPS) {
                    if (s.checkups.contains(name)) return true;
                    for (Appointment t : s.appointments) if (Visit.has(t.title, name)) return true;
                }
                return false;
            case "vaccines":
                if (!s.hasBirthDay) return false;
                for (Vaccines.Dose d : Vaccines.of(s.settings)) {
                    if (s.checkups.contains(d.key)) return true;
                    for (Appointment t : s.appointments) if (Visit.has(t.title, Visit.VACCINE + d.name)) return true;
                }
                return false;
            case "pass":
                return !Life.of(s.things, Thing.SHOT).isEmpty() || !Life.of(s.things, Thing.PASS).isEmpty();
            case "emergency":
                for (Thing t : Life.of(s.things, Thing.INFO)) if (!t.text.isEmpty()) return true;
                return false;
            case "habits":
                return !Life.of(s.things, Thing.HABIT).isEmpty();
            case "family":
                for (int f : Homes.ids(a)) if (Person.all(new Store(a, f).things).size() > 1) return true;
                return false;
            case "team":
                for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.PIN).isEmpty()) return true;
                return false;
            case "talk":
                return !Life.of(s.things, Thing.TASK).isEmpty();
            case "dates":
                for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.DATE).isEmpty()) return true;
                return false;
            case "bins":
                return a.bins.any();
            case "dinner":
                for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.DINNER).isEmpty()) return true;
                return false;
            case "meals":
                return !Life.of(s.things, Thing.MEAL).isEmpty();
            case "budget":
                for (int f : Homes.ids(a)) for (Thing t : new Store(a, f).things) if (Budget.is(t)) return true;
                return false;
            case "trip":
                for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.TRIP).isEmpty()) return true;
                return false;
            case "link":
                for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.LINK).isEmpty()) return true;
                return false;
            case "care":
                return !Homes.cares(a).isEmpty();
            default:
                return false;
        }
    }

    private boolean ticked(int i) {
        return filled(i) || seen().contains(topics[i].key);
    }

    private int part(int i) {
        for (int p = 0; p < PARTS.length; p++) if (Arrays.asList(PARTS[p]).indexOf(topics[i].key) > 0) return p;
        return 0;
    }

    /** {erstes, nach dem letzten, angesehen} einer Gruppe. */
    private int[] range(int part) {
        int from = topics.length, to = 0, n = 0;
        for (int i = 0; i < topics.length; i++) if (part(i) == part) {
            from = Math.min(from, i);
            to = i + 1;
            if (ticked(i)) n++;
        }
        return new int[] {from, Math.max(from, to), n};
    }

    /** {Stelle, Zahl} in der Gruppe, für die Striche oben. */
    int[] spot(int i) {
        int[] r = range(part(i));
        return new int[] {i - r[0], r[1] - r[0]};
    }

    // ---------------------------------------------------------------- Seiten

    /** Übersicht aller Themen, von hier aus geht es in jeder Reihenfolge weiter. */
    void overview(LinearLayout page) {
        int[] first = range(0);
        int n = first[2], all = first[1], next = 0;
        while (next < all && ticked(next)) next++;
        boolean done = n == all;
        start.head(page, done ? "🎉" : "👋", done ? T.t("Du kennst jetzt alles Wichtige") : T.t("Dein Guide"),
                done ? T.t("Alles Weitere ist freiwillig. Klappe auf, was dich interessiert.") : T.t("Fünf kurze Themen genügen für den Anfang. Alles Weitere ist freiwillig."));
        if (!done) {
            TextView state = Ui.text(a, T.t("{0} von {1} Themen angesehen", n, all), 15, Ui.ACCENT);
            state.setGravity(Gravity.CENTER);
            page.addView(state, Ui.full(a, 10));
            int go = next;
            start.button(page, T.t("Weiter mit: {0}", topics[next].name), true, () -> start.go(StartPage.TOPIC + go));
        }
        if (Film.here(a)) start.button(page, "🎬  " + T.t("Einführungsvideo ansehen"), false, () -> Film.ask(a));
        page.addView(Ui.title(a, T.t(PARTS[0][0])), Ui.full(a, 20));
        rows(page, first);
        page.addView(Ui.title(a, T.t("Wenn du magst")), Ui.full(a, 20));
        for (int p = 1; p < PARTS.length; p++) {
            int[] r = range(p);
            if (r[0] == r[1]) continue;
            List<String> names = new ArrayList<>();
            for (int i = r[0]; i < r[1]; i++) names.add(topics[i].name.replace(Beta.MARK, ""));
            rows(new Fold(a, page, open, PARTS[p][0], String.join(", ", names)).body, r);
        }
        start.button(page, T.t("Kind, Sicherung und Erinnerung einrichten"), false, start::basics);
        start.button(page, T.t("Guide beenden"), done, start::end);
        page.addView(Ui.text(a, T.t("Den Guide findest du jederzeit ganz unten im Reiter „Mehr“."), 14, Ui.DIM), Ui.full(a, 14));
    }

    private void rows(LinearLayout page, int[] range) {
        for (int i = range[0]; i < range[1]; i++) {
            int k = i;
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            TextView picture = Ui.text(a, topics[i].emoji, 24, Ui.TEXT);
            picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 44), LinearLayout.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.text(a, topics[i].name, 17, Ui.TEXT), Ui.share(a, 0));
            if (ticked(i)) {
                TextView tick = Ui.text(a, "✓", 20, Ui.ACCENT);
                tick.setContentDescription(T.t("Angesehen"));
                row.addView(tick);
            }
            row.setOnClickListener(v -> start.go(StartPage.TOPIC + k));
            page.addView(row, Ui.full(a, 8));
        }
    }

    void topic(LinearLayout page, int i) {
        Topic t = topics[i];
        boolean done = filled(i);
        start.head(page, t.emoji, t.name, t.why);
        String state = state(t.key);
        if (!state.isEmpty()) {
            TextView v = Ui.text(a, state, 16, Ui.ACCENT);
            v.setGravity(Gravity.CENTER);
            page.addView(v, Ui.full(a, 12));
        }
        boolean blocked = t.birthDay && !a.store.hasBirthDay;
        if (blocked) start.point(page, "🎂", T.t("Zuerst der Geburtstag"), T.t("Damit rechnet die App alle Zeiträume für euer Kind aus."));
        else if (done) start.point(page, "🎉", T.t("Schon erledigt"), T.t("Hier ist bereits etwas eingetragen. Du kannst es dir trotzdem ansehen."));
        else start.point(page, "👉", T.t("Probier es aus"), t.task);
        String action = blocked ? T.t("Geburtstag eintragen") : T.t("Zeig es mir");
        Runnable run = blocked ? a::editProfile : () -> visit(i);
        if (done) start.button(page, T.t("Weiter"), true, () -> next(i));
        start.button(page, action, !done, run);
        if (!done) start.button(page, T.t("Weiter"), false, () -> next(i));
        start.quiet(page, T.t("Zur Übersicht"), () -> start.go(StartPage.TOUR));
    }

    /** Was für dieses Kind gerade ansteht. */
    private String state(String key) {
        if (!a.store.hasBirthDay) return "";
        LocalDate today = LocalDate.now(a.zone), birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        if (key.equals("checkups")) {
            for (int i = 0; i < Guide.CHECKUPS.length; i++) {
                if (a.store.checkups.contains(Guide.CHECKUPS[i]) || Guide.phase(i, birth, today) == 4) continue;
                LocalDate[] w = Guide.checkup(i, birth);
                return T.t("Für euch als Nächstes: {0}, vom {1} bis {2}", Guide.CHECKUPS[i], w[0].format(MorePage.DATE), w[1].format(MorePage.DATE));
            }
        }
        if (key.equals("vaccines")) {
            int n = 0;
            for (Vaccines.Dose d : Vaccines.of(a.store.settings)) {
                if (!a.store.checkups.contains(d.key) && !today.isBefore(d.from) && (d.until == null || !today.isAfter(d.until))) n++;
            }
            if (n > 0) return T.t("Laut Kalender schon möglich und noch nicht abgehakt: {0}", n);
        }
        return "";
    }

    private void next(int i) {
        see(i);
        // Am Ende einer Gruppe geht es zurück zur Übersicht, niemand muss durch alles.
        start.go(i + 1 < topics.length && part(i + 1) == part(i) ? StartPage.TOPIC + i + 1 : StartPage.TOUR);
    }

    private void visit(int i) {
        see(i);
        // Der Rundgang geht über mehrere Seiten und hat keine Aufgabe zum Abhaken.
        if (topics[i].key.equals("walk")) {
            a.open(0);
            a.spots.walk(() -> next(i));
            return;
        }
        trying = i;
        if (topics[i].key.equals("awake")) {
            a.settings.go(AwakeForm.NAME);
            a.spots.one(MainActivity.SETTINGS, AwakeForm.NAME);
            return;
        }
        if (topics[i].key.equals("beta")) {
            a.more.unfold(Beta.GROUP);
            a.spots.topic(MainActivity.ORGA, Beta.GROUP);
            return;
        }
        a.open(topics[i].tab);
        if (topics[i].key.equals("swipe")) {
            a.spots.bars();
            return;
        }
        // Erst zeigen, wo etwas steht, dann selbst ausprobieren. „Heute“ erklärt schon der Rundgang.
        if (a.tab != 0 && a.tab == topics[i].tab) a.spots.page(a.tab, null);
    }

    // ---------------------------------------------------------------- Leiste auf der echten Seite

    int trying() {
        return trying;
    }

    /** Ob Wischen und Leisten wie sonst gehen. Bei einer Aufgabe im Guide lenken sie nur ab, außer es geht gerade um sie. */
    boolean free() {
        return trying < 0 || topics[trying].key.equals("swipe");
    }

    void trying(int i) {
        trying = i;
    }

    /** „Zurück“ führt von der echten Seite zum Thema. */
    boolean back() {
        if (trying < 0) return false;
        start.go(StartPage.TOPIC + trying);
        return true;
    }

    /** Leer, solange nichts ausprobiert wird. */
    void bar(LinearLayout bar) {
        bar.removeAllViews();
        boolean off = trying < 0 || a.spots.active();
        bar.setVisibility(off ? View.GONE : View.VISIBLE);
        if (off) return;
        int i = trying;
        boolean done = filled(i);
        bar.setBackgroundColor(Ui.RAISED);
        bar.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 20), Ui.dp(a, 12));
        bar.addView(Ui.text(a, (done ? "🎉  " : "👉  ") + (done ? T.t("Geschafft! So einfach geht das.") : topics[i].task), 15, Ui.TEXT));
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Weiter im Guide"), true, v -> next(i)), Ui.share(a, 0));
        TextView stop = Ui.button(a, T.t("Beenden"), false, v -> {
            trying = -1;
            start.finish();
            a.render();
        });
        stop.setBackground(null);
        stop.setTextColor(Ui.DIM);
        row.addView(stop);
        bar.addView(row, Ui.full(a, 8));
    }
}
