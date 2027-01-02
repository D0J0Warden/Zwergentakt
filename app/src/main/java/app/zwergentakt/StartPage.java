package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/** Guide beim ersten Start: ein Thema je Seite, alles lässt sich überspringen und später ändern. Erst das Einrichten, dann die Themen aus Tour. */
final class StartPage {
    static final int WELCOME = 0, WHO = 1, CHILD = 2, KEEP = 3, BACKUP = 4, REMIND = 5, HOW = 6, TOUR = 7, CARER = 8, NEED = 9, TOPIC = 10, ORGA = 100;
    private static final int STEPS = 9;
    private final MainActivity a;
    final Tour tour;
    /** Angaben zum Kind, solange sie noch nicht gespeichert sind. */
    private String name;
    private long birth = SleepMath.NO_DAY, due = SleepMath.NO_DAY;
    private boolean early;
    /** Nur die Frage nach der Sicherung, aus dem Hinweis auf Heute. */
    private boolean only;

    StartPage(MainActivity a) {
        this.a = a;
        tour = new Tour(a, this);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("start", Context.MODE_PRIVATE);
    }

    /** Nur auf einem Handy ohne Angaben, oder wenn die Einführung unterbrochen wurde. Wer die App schon nutzt, sieht sie nicht. */
    static boolean wanted(Context c, Store s) {
        if (prefs(c).getBoolean("done", false)) return false;
        return prefs(c).getInt("step", 0) > 0 || !s.hasBirthDay && s.sleeps.isEmpty() && s.events.isEmpty() && !Children.several(c);
    }

    /** Ob an die fehlende Sicherung erinnert werden soll. „Ohne Sicherung weiter“ beendet das. */
    static boolean backupOpen(Context c, Store s) {
        return (Children.saves(c) || Own.any(c)) && !AutoBackup.active(c) && AutoBackup.saved(c) < LocalDate.now().toEpochDay() - 30 && !prefs(c).getBoolean("noBackup", false) && s.sleeps.size() + s.events.size() >= 10;
    }

    /** Erinnert daran, dass alle Werte nur Richtwerte sind. */
    static void support(MainActivity a) {
        new android.app.AlertDialog.Builder(a).setTitle(T.t("Nur eine Unterstützung")).setMessage(supportText()).setPositiveButton(T.t("Gut"), (d, i) -> {
            prefs(a).edit().putBoolean("support", true).apply();
            a.render();
        }).show();
    }

    /** Steht auf „Heute“, bis der Hinweis einmal gelesen ist, in der Einführung oder dort. */
    static boolean supportOpen(Context c) {
        return !prefs(c).getBoolean("support", false);
    }

    private static String supportText() {
        return T.t("Alle Zeiten, Werte und Vergleiche in der App sind Schätzungen und Richtwerte. Nehmt sie nicht zu ernst: Jedes Kind ist anders, und kein Tag muss nach Plan laufen.\n\nIhr kennt euer Kind am besten. Die App ersetzt keinen Rat aus der Arztpraxis oder von der Hebamme. Macht euch etwas Sorgen, fragt dort nach, auch wenn die Werte gut aussehen.");
    }

    void go(int step) {
        // Die gemeinsamen Einträge sichern die Eltern, auf anderen Handys entfällt die Frage beim Einrichten.
        int now = prefs(a).getInt("step", 0);
        if (step == BACKUP && !only && !Children.saves(a)) step = now == REMIND || now == HOW ? NEED : a.store.tracks(Track.SLEEP) ? REMIND : HOW;
        tour.trying(-1);
        prefs(a).edit().putInt("step", step).apply();
        a.open(MainActivity.START);
    }

    /** Aus dem Menü geöffnet: Beim nächsten Start kommt sie deshalb nicht von allein wieder. */
    void again() {
        only = false;
        prefs(a).edit().putBoolean("done", true).apply();
        go(TOUR);
    }

    /** Das Thema zu einer Seite, geöffnet über das Fragezeichen am Rand. */
    void topic(int tab) {
        again();
        go(TOPIC + tour.at(tab));
    }

    void basics() {
        go(a.store.hasBirthDay ? KEEP : CHILD);
    }

    /** Nach dem Einlesen einer Sicherung oder dem Öffnen eines gemeinsamen Profils. */
    void loaded() {
        int step = prefs(a).getInt("step", 0);
        go(step >= TOUR && step != NEED && step != CARER ? step : BACKUP);
    }

    void askBackup() {
        again();
        only = true;
        go(BACKUP);
    }

    void finish() {
        prefs(a).edit().putBoolean("done", true).remove("step").apply();
    }

    /**
     * Ein neues Handy beginnt mit dem Wichtigsten für das Alter. Nur einmal und nur, wenn noch niemand etwas ausgewählt oder eingetragen hat.
     * Was in Erprobung ist, steht am Anfang unter den ausgeblendeten Punkten.
     */
    private void calm() {
        Store s = a.store;
        if (prefs(a).getBoolean("done", false) || prefs(a).getBoolean("calm", false) || carer(a)) return;
        prefs(a).edit().putBoolean("calm", true).apply();
        if (!s.sleeps.isEmpty() || !s.events.isEmpty() || !s.track.isEmpty() || !s.need.isEmpty() || Sync.active(a, s.id)) return;
        s.track.addAll(Track.start(s.months()));
        s.need.addAll(Need.start(s.months()));
        for (String name : Menus.ORGA) if (Beta.is(name) && !s.hidden.contains(name) && !s.favorites.contains(name)) s.hidden.add(name);
        s.fill();
        a.changed();
    }

    void end() {
        only = false;
        calm();
        finish();
        a.open(0);
    }

    /** Zurück geht einen Schritt zurück. */
    void back() {
        int step = prefs(a).getInt("step", 0);
        if (only) end();
        else if (step == WELCOME && about()) a.open(0);
        else if (step == WELCOME) about(true);
        else if (step == TOUR && prefs(a).getBoolean("done", false)) a.open(MainActivity.MORE);
        else if (step == TOPIC) go(TOUR);
        else if (step == CARER || step == ORGA) go(WHO);
        else if (step == NEED) go(KEEP);
        else if (step == BACKUP) go(NEED);
        // Ohne Schlaf gibt es die Frage nach der Erinnerung nicht.
        else go(step == HOW && !a.store.tracks(Track.SLEEP) ? BACKUP : step - 1);
    }

    void draw(LinearLayout page) {
        int step = prefs(a).getInt("step", 0);
        if (step >= TOPIC && step < TOPIC + tour.size()) {
            int[] spot = tour.spot(step - TOPIC);
            dots(page, spot[0], spot[1]);
            tour.topic(page, step - TOPIC);
            return;
        }
        if (step == CARER) {
            carer(page);
            return;
        }
        if (step == ORGA) {
            organisation(page);
            return;
        }
        if (step >= TOUR && step != NEED) {
            tour.overview(page);
            return;
        }
        if (!only) dots(page, step == WELCOME && about() ? 0 : step == NEED ? KEEP + 2 : step > KEEP ? step + 2 : step + 1, STEPS);
        switch (step) {
            case WHO:
                who(page);
                break;
            case CHILD:
                child(page);
                break;
            case KEEP:
                head(page, "✏️", T.t("Was möchtet ihr festhalten?"), a.store.track.isEmpty() ? T.t("Tippe an, was ihr eintragen möchtet. Den Rest blendet die App aus. In den Einstellungen könnt ihr das jederzeit ändern.") : T.t("Für den Anfang ist ausgewählt, was zum Alter passt. Tippe an, was dazukommt oder weg soll. In den Einstellungen könnt ihr das jederzeit ändern."));
                new TrackPage(a).rows(page);
                button(page, T.t("Weiter"), true, () -> go(NEED));
                break;
            case NEED:
                head(page, "🧭", T.t("Welche Bereiche braucht ihr?"), T.t("Für den Anfang genügt wenig, der Rest bleibt ausgeblendet. Tippe an, was ihr sonst noch braucht. In den Einstellungen könnt ihr das jederzeit ändern."));
                new NeedPage(a).rows(page);
                button(page, T.t("Weiter"), true, () -> go(BACKUP));
                break;
            case BACKUP:
                backup(page);
                break;
            case REMIND:
                remind(page);
                break;
            case HOW:
                how(page);
                break;
            default:
                if (about()) about(page);
                else welcome(page);
        }
    }

    // ---------------------------------------------------------------- Bausteine

    private void dots(LinearLayout page, int step, int steps) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        row.setContentDescription(T.t("Schritt {0} von {1}", step + 1, steps));
        // Viele Themen brauchen schmalere Striche, sonst ragt die Reihe über den Rand.
        boolean many = steps > 12;
        int gap = Ui.dp(a, many ? 2 : 4);
        for (int i = 0; i < steps; i++) {
            View v = new View(a);
            v.setBackground(Ui.box(a, i <= step ? Ui.ACCENT : Ui.RAISED, 4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, i == step ? many ? 20 : 28 : many ? 9 : 14), Ui.dp(a, 8));
            p.setMargins(gap, Ui.dp(a, 12), gap, Ui.dp(a, 12));
            row.addView(v, p);
        }
        page.addView(row);
    }

    void head(LinearLayout page, String emoji, String title, String text) {
        TextView picture = Ui.text(a, emoji, 64, Ui.TEXT);
        picture.setGravity(Gravity.CENTER);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(picture, Ui.full(a, 12));
        words(page, title, text);
    }

    private void words(LinearLayout page, String title, String text) {
        TextView t = Ui.head(a, title, 28), b = Ui.text(a, text, 17, Ui.DIM);
        t.setGravity(Gravity.CENTER);
        b.setGravity(Gravity.CENTER);
        page.addView(t, Ui.full(a, 8));
        page.addView(b, Ui.full(a, 10));
    }

    void button(LinearLayout page, String text, boolean primary, Runnable action) {
        TextView b = Ui.button(a, text, primary, v -> action.run());
        if (!primary) b.setMinHeight(Ui.dp(a, 56));
        page.addView(b, Ui.full(a, primary ? 24 : 10));
    }

    /** Unauffällig, aber groß genug zum Treffen. */
    void quiet(LinearLayout page, String text, Runnable action) {
        TextView b = Ui.text(a, text, 16, Ui.DIM);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(Ui.dp(a, 52));
        b.setOnClickListener(v -> action.run());
        page.addView(b, Ui.full(a, 10));
    }

    void point(LinearLayout page, String emoji, String title, String text) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView picture = Ui.text(a, emoji, 28, Ui.TEXT);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView t = Ui.text(a, title, 17, Ui.TEXT);
        t.setTypeface(Ui.STRONG);
        words.addView(t);
        words.addView(Ui.text(a, text, 15, Ui.DIM));
        row.addView(words, Ui.share(a, 0));
        page.addView(row, Ui.full(a, 8));
    }

    /** Aufgeklappte Fragen und Erklärungen. Beim Wechsel der Seite ist wieder alles zu. */
    static final java.util.Set<String> OPEN = new java.util.HashSet<>();

    void fold(LinearLayout page, String emoji, String title, String text) {
        fold(page, emoji, title, text, null, null);
    }

    /** Wie point, aber zugeklappt: Zu sehen ist nur die Überschrift, ein Tipp zeigt den Text. source und go: ein Verweis darunter, null = keiner. */
    void fold(LinearLayout page, String emoji, String title, String text, String source, Runnable go) {
        LinearLayout box = Ui.column(a), head = Ui.row(a), body = Ui.column(a);
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        head.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        head.setMinimumHeight(Ui.dp(a, 52));
        TextView picture = Ui.text(a, emoji, 24, Ui.TEXT), name = Ui.text(a, title, 17, Ui.TEXT), sign = Ui.text(a, "", 22, Ui.ACCENT);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        name.setTypeface(Ui.STRONG);
        head.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
        head.addView(name, Ui.share(a, 0));
        sign.setPaddingRelative(Ui.dp(a, 10), 0, 0, 0);
        head.addView(sign);
        body.setPaddingRelative(Ui.dp(a, 16), 0, Ui.dp(a, 16), Ui.dp(a, 14));
        body.addView(Ui.text(a, text, 15, Ui.DIM));
        if (source != null) {
            TextView t = Ui.text(a, source, 14, Ui.ACCENT);
            t.setMinHeight(Ui.dp(a, 48));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setOnClickListener(v -> go.run());
            body.addView(t);
        }
        Runnable show = () -> {
            boolean on = OPEN.contains(title);
            body.setVisibility(on ? View.VISIBLE : View.GONE);
            sign.setText(on ? "−" : "+");
            head.setContentDescription(title + (on ? T.t(", aufgeklappt") : T.t(", zugeklappt")));
        };
        head.setOnClickListener(v -> {
            if (!OPEN.remove(title)) OPEN.add(title);
            show.run();
        });
        show.run();
        box.addView(head);
        box.addView(body);
        page.addView(box, Ui.full(a, 8));
    }

    private void verse(LinearLayout box, String emoji, String text) {
        TextView picture = Ui.text(a, emoji, 30, Ui.TEXT), t = Ui.text(a, text, 17, Ui.TEXT);
        picture.setGravity(Gravity.CENTER);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        t.setLineSpacing(0, 1.15f);
        box.addView(picture, Ui.full(a, 14));
        box.addView(t, Ui.full(a, 4));
    }

    /** Seite unter „Mehr“, vom Entwickler selbst erzählt. */
    void why(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 110), Ui.dp(a, 110));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.dp(a, 16);
        page.addView(Look.baby(a, false), p);
        TextView t = Ui.head(a, T.t("Wieso kostet die App nichts?"), 26);
        t.setGravity(Gravity.CENTER);
        page.addView(t, Ui.full(a, 12));
        TextView kind = Ui.text(a, T.t("Eine kleine Geschichte zum Vorlesen"), 15, Ui.DIM);
        kind.setGravity(Gravity.CENTER);
        page.addView(kind, Ui.full(a, 2));
        LinearLayout tale = Ui.column(a);
        tale.setPadding(Ui.dp(a, 18), Ui.dp(a, 6), Ui.dp(a, 18), Ui.dp(a, 20));
        tale.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        verse(tale, "👶", T.t("Es war einmal ein kleiner Zwerg, der gerade erst auf die Welt gekommen war. Er hatte winzige Füße, eine Zipfelmütze und eine erstaunlich laute Stimme."));
        verse(tale, "🧦", T.t("Sein Papa war noch ganz neu im Papasein. Wann wird der Zwerg müde? Wann hat er Hunger? Und wo ist schon wieder die zweite Socke?"));
        verse(tale, "📱", T.t("Also holte sich der Papa Helfer auf sein Handy. Einer zählte den Schlaf, einer die Fläschchen, einer die Windeln. Bald war das Handy voller als jede Windel. Trotzdem fehlte immer etwas, und die Helfer hielten die Hand auf und riefen: „Erst bezahlen!“"));
        verse(tale, "🛠️", T.t("Da hatte der Papa die Nase voll. Zum Glück kannte er sich mit Computern aus. Immer wenn der kleine Zwerg schlief, baute er an einem eigenen Helfer, an einem für alles."));
        verse(tale, "🎶", T.t("Er nannte ihn Zwergentakt, denn jeder kleine Zwerg hat seinen eigenen Takt."));
        verse(tale, "💛", T.t("„Und was kostet er?“, fragten die anderen Eltern und gähnten. „Nichts“, sagte der Papa. „Ihr bezahlt doch schon mit eurem Schlaf.“"));
        verse(tale, "😴", T.t("Und wenn sie nicht eingeschlafen sind, dann schaukeln sie noch heute. Gute Nacht, kleiner Zwerg!"));
        page.addView(tale, Ui.full(a, 16));
        page.addView(Ui.title(a, T.t("Und wie war es wirklich?")));
        for (String s : new String[] {
                T.t("Ich bin selbst frischgebackener Papa und hatte die Nase voll davon, viele Apps zu installieren. Am Ende fehlte trotzdem vieles, und dafür sollte ich auch noch bezahlen."),
                T.t("Also brauchte ich eine Alternative zu all den Apps da draußen. Weil ich in der IT arbeite, konnte ich den Grundstein selbst legen. So ist Zwergentakt entstanden."),
                T.t("Andere Eltern haben dieselben kurzen Nächte. Deshalb gebe ich die App kostenlos weiter.")}) page.addView(Ui.text(a, s, 15, Ui.DIM), Ui.full(a, 8));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 10)));
        fold(page, "🎁", T.t("Aktuell ohne Kosten, Abo und Werbung"), T.t("Ich versuche, dass es so bleibt, versprechen kann ich es nicht. Funktionen können sich später ändern oder Geld kosten. Was du bis dahin damit eingetragen oder erstellt hast, bleibt dir erhalten, das verspreche ich."));
        fold(page, "🔒", T.t("Deine Daten gehören dir"), T.t("Du bezahlst auch nicht mit Daten. Alles bleibt auf deinem Handy, außer du teilst es selbst."));
        fold(page, "🌍", T.t("Quellcode für alle einsehbar"), T.t("Die aktuellen Versionen sind kostenlos, privat wie geschäftlich. Den Quellcode darf jeder ansehen und privat, für die eigene Kita oder ein Ehrenamt verändern. Veränderte Fassungen zu veröffentlichen oder die App kommerziell anzubieten ist nicht erlaubt."));
        fold(page, "🍏", T.t("Und fürs iPhone?"), T.t("Eine Version für iOS ist aktuell nicht geplant. Apple verlangt dafür jedes Jahr eine Gebühr, und die müsste ich bei einer kostenlosen App selbst tragen."));
        fold(page, "💡", T.t("Fehlt dir etwas?"), T.t("Zwergentakt wächst mit den Ideen aus dem Familienalltag. Schreib mir gern, was dir helfen würde."));
        TextView catches = Ui.text(a, T.t("Ja 😅 Da die App von mir privat entwickelt wird, müsst ihr auf neue Features und Bugfixes warten, bis ich neben dem Familien- und Arbeitsalltag Zeit habe. Aber ich gebe mein Bestes 💪 Und hoffen wir, dass Claude Code nicht zu teuer wird 😂"), 15, Ui.TEXT);
        catches.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 4));
        new Fold(a, page, FOLDS, "Gibt es einen Haken?", T.t("Die ehrliche Antwort")).body.addView(catches);
        button(page, T.t("Fragen und Antworten"), false, () -> a.open(MainActivity.FAQ));
        button(page, T.t("Rückmeldung zum Testen"), false, () -> FeedbackForm.show(a));
    }

    private static final java.util.Set<String> FOLDS = new java.util.HashSet<>();

    /** Warum manches so gelöst ist, vom Entwickler selbst erklärt. Dieselben Fragen stehen in FAQ.md. */
    private static final String SWIPE = "Von Seite zu Seite: Heute, Tagebuch, Orga, Statistik und Mehr liegen nebeneinander, nach links kommt die nächste. Auf allen anderen Seiten geht es nach rechts zurück.\n\nZum Blättern: auf „Heute“ auf Datum, Bogen und der Karte darunter von Tag zu Tag, dazu im Kalender, bei Hobbys, Speiseplan und Budgetplaner, beim Nachtragen im Tagebuch und bei Fotos im Album.\n\nZum Abhaken: Aufgaben, Gewohnheiten, Hausaufgaben und Einkäufe nach rechts wischen. Zum Löschen: Termine in „Alle Termine“, Nachrichten an der Familienpinnwand und Einkäufe nach links wischen. „Rückgängig“ oder eine Nachfrage schützt vor Versehen.\n\nVon oben nach unten gewischt, gleicht die App ab. Für alles gibt es weiter einen Knopf. Mit der Maus am Computer lässt sich nicht wischen, mit dem Finger auf einem Touchscreen schon. Auch Gerichte im Speiseplan löschst du mit einem Wisch nach links.";
    private static final String TALK = "Überall, wo du das farbige Mikrofon siehst. Beim Schreiben hört es nach einem Tipp gleich zu, noch ein Tipp macht Pause: Notizen im Tagebuch, Termine, Hobbys, Album, Pinnwand, Aufgaben, Einkauf, Abstimmungen, eigene Kacheln, Packlisten, Fragen an die Hebamme, Elternabende, Lernthemen und die Suche.\n\nMehreres auf einmal sprichst du bei Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Schließtagen, Terminen, Elternabenden und Fristen. Die App teilt das nach Tagen und Fächern auf, du prüfst es vor dem Speichern.\n\nAls Aufnahme zum Anhören geht es im Tagebuch, in der Nachtansicht, bei den Fragen an die Hebamme, an der Pinnwand und bei Einträgen aus Kita und Schule. Ab Android 13 schreibt die App auf Wunsch gleich mit.";
    private static final String READ = "Bei Speiseplan, Stundenplan, Hausaufgaben, Klassenarbeiten, Schließtagen, Terminen, Elternabenden und Fristen: Tippe auf die Kamera. Das Lesen passiert auf deinem Gerät, das Bild geht an niemanden. Gedrucktes klappt gut, wenn das Foto gerade und hell ist. Handschrift erkennt die App meistens nicht. Alles ist nur ein Vorschlag, den du vor dem Speichern prüfst. Ein Speiseplan darf auch vier Wochen oder einen ganzen Monat umfassen, als Foto, Bildschirmfoto oder als PDF (nicht im Browser). Kürzel für Allergene lässt die App weg, bei einer Allergie gilt immer der Plan der Einrichtung.";
    private static final String MONEY = "Von Anfang an nur Eltern. Unter „Familie“, „Rollen und Berechtigungen“ gibst du ihn für andere frei, zum Ansehen oder zum Ändern. Jede Familie hat einen eigenen. Zusätzlich lässt er sich mit der Elternsperre schützen.\n\nDie Beträge stehen verschlüsselt in der gemeinsamen Datei der Familie. Hat jede Person ihren eigenen Schlüssel, kann sie dort nur lesen, wer das Recht dazu hat. Mit einer Bank verbindet sich die App nicht, und sie gibt keinen Rat zu Geldanlagen oder Krediten.";
    private static final String GIFTS = "Nicht auf einem Handy mit der Rolle „Kind“, auch nicht über Suche, Sicherung oder Papierkorb. Auf deinem eigenen Handy hält die Elternsperre die Seite geschlossen. Eltern sowie Großeltern und Betreuung sehen und ändern sie, für andere Rollen gibst du sie frei.\n\nHat in der Familie jede Person ihren eigenen Schlüssel, liegt die Liste in der gemeinsamen Datei so verschlüsselt, dass ein Handy ohne dieses Recht sie nicht lesen kann. Fotos und Aufnahmen bleiben auf dem Handy, auf dem du sie gemacht hast.";
    private static final String PLACE = "Die Einrichtung legt in Zwergentakt eine Organisation an und zeigt ihren Verbindungscode. Du scannst ihn, wählst Kind und Angaben aus und zeigst dafür einen QR-Code. Elternbriefe, Termine und Einverständnisse kommen auf demselben Weg zurück.\n\nVon sich aus geht alles nur über diese verschlüsselten QR-Codes. Bietet die Einrichtung es an und stimmst du zu, geht es genauso verschlüsselt auch von zu Hause. Fotos, Tagebuch und Schlaf lassen sich nicht übergeben. Die Funktion ist eine Beta: Prüfe wichtige Angaben bitte noch einmal im Gespräch.";
    private static final String GONE = "Alles, was danach in die Datei geschrieben wird, nicht mehr. Die App nimmt den Schlüssel der Person heraus und verschlüsselt alles Weitere mit einem neuen. Was die Person schon auf dem Handy hat, bleibt dort, und ältere Fassungen der Datei kann sie weiterhin öffnen, wenn sie eine hat. Nimm ihr deshalb auch am Speicherort den Zugriff, zum Beispiel in Google Drive. Alles Genaue steht unter „Mehr“, „Zugriff und Übertragung“.";
    private static final String CLOUD = "Ja, Google Drive ist nur ein Beispiel. Geeignet ist jeder Speicher, der in der Dateiauswahl des Handys erscheint, in dem die App lesen und schreiben darf und den ihr untereinander teilen könnt. Ob euer Anbieter das kann, zeigt ein erster Abgleich mit zwei Handys. Die Hinweise zu Menüs und Schaltern in der App beschreiben Google Drive, bei anderen heißt es ähnlich.";
    private static final String FILE = "Ab Version 6.0 speichert Zwergentakt die gemeinsame Datei und Sicherungen in einem eigenen, sparsameren Format. Die App stellt von selbst um, sobald alle Handys der Familie 6.0 haben. Vorher legt sie eine Kopie an, danach vergleicht sie beide Fassungen. Am Speicherort, zum Beispiel in Google Drive, behält die Datei ihren Namen. Alte Sicherungen mit der Endung .json öffnet die App weiterhin.";

    void faq(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Fragen und Antworten", T.t("Warum manches in Zwergentakt so gelöst ist"));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 6)));
        if (Film.here(a)) button(page, "🎬  " + T.t("Einführungsvideo ansehen"), false, () -> Film.ask(a));
        fold(page, "🎤", T.t("Wo kann ich sprechen statt tippen?"), T.t(TALK));
        fold(page, "🗣️", T.t("Kann ich mehreres hintereinander sagen?"), T.t("Ja. Bei Einkaufslisten, To-dos, Aufgaben, Wünschen, Geschenken, Packlisten und Hobbys sagst du alles nacheinander. Eine kurze Pause, „und“ oder eine Menge trennt die Einträge. Auf Deutsch erkennt die App auch viele Waren ohne Pause. Aus einer Aufnahme im Tagebuch machst du mit „Aufteilen“ einzelne Einträge, zum Beispiel Einkäufe, Aufgaben oder Termine. Prüfe den Text vor dem Speichern."));
        fold(page, "👆", T.t("Wo kann ich wischen?"), T.t(SWIPE));
        fold(page, "🗓️", T.t("Wer sieht welche Termine?"), T.t("Unter „Alle Termine“ steht alles, was dieses Handy sehen darf: die Termine der Kinder und die der Familie. Handys mit der Rolle „Kind“ zeigen nur eigene Termine und die für alle. Erinnert werden die Personen, die beim Termin ausgewählt sind."));
        fold(page, "🔒", T.t("Kann ich einen Termin nur für mich eintragen?"), T.t("Ja. Wähle beim Eintragen „Nur ich“ oder tippe am Termin auf das Schloss. Der Termin bleibt dann nur auf diesem Handy, auch ein zweites eigenes Gerät zeigt ihn nicht. Er geht nicht in die gemeinsame Datei und nicht an die Betreuung. In Ausdrucken und Tabellen steht nur „Privater Termin“ mit der Zeit. Ist er erledigt oder vorbei, steht auch hier nur noch das, alles Weitere siehst du nach einem Tipp darauf.\n\nDeine eigene Sicherung enthält ihn. Wer dein entsperrtes Handy in der Hand hat, kann ihn öffnen. Auf Android schützt davor die App-Sperre."));
        fold(page, "🔺", T.t("Was bedeuten die Dreiecke im Kalender?"), T.t("Die Farbe zeigt, für wen etwas ist. Weiß steht für alle. Die Spitze zeigt, was es ist: nach oben ein Termin, nach unten etwas aus Schule oder Kita, zur Seite ein Schließtag. Welche Farbe zu wem gehört, steht unter dem Kalender. Die Farben legt jedes Handy für sich fest."));
        fold(page, "🗄️", T.t("Was passiert nach einem Termin?"), T.t("Sechs Stunden nach dem Beginn, bei Terminen mit Ende nach dem Ende, fragt die App in einem Fenster, ob der Termin erledigt ist. „Erledigt“ legt ihn ins Archiv, „Verschieben“ gibt ihm einen neuen Tag, und bei „Später“ fragt sie am nächsten Tag noch einmal. Das Archiv steht unten bei den Terminen. Gefragt wird nur, wer den Termin ändern darf, und nur bei einmaligen Terminen der letzten zwei Wochen.\n\nMit „Gelesen“ verschwindet ein Termin von „Heute“, aber nur auf diesem Handy. Die Erinnerung kommt trotzdem.") + "\n\n" + T.t("Termine zur Müllabfuhr hakt die App ohne Frage ab."));
        fold(page, "🔁", T.t("Wie lasse ich einen Termin einmal ausfallen?"), T.t("Tippe am Termin auf den Papierkorb und dann auf „Nur am“ mit dem Tag. Oder öffne den Termin und tippe unter „Mehr“ auf „Einmal ausfallen lassen“. Dort holst du den Tag auch wieder zurück."));
        fold(page, "📥", T.t("Kann ich Termine aus einem anderen Kalender übernehmen?"), T.t("Ja, aus einer Kalenderdatei mit der Endung .ics. Viele Kalender, Schulen, Vereine und Abfallbetriebe bieten sie an. Eltern lesen sie unter „Alle Termine“, „Archiv, Export und mehr“ ein und wählen vorher aus, was übernommen wird. Gelesen wird nur auf diesem Gerät. Ändert sich der andere Kalender, liest du die Datei neu ein. Was schon eingetragen ist, kommt nicht doppelt."));
        fold(page, "🎉", T.t("Welche Feiertage stehen im Kalender?"), T.t("Die Feiertage in Deutschland, auf dem Gerät berechnet und ohne Internet. Ohne weitere Auswahl gilt das Bundesland, das ihr bei den Schulferien eingestellt habt, sonst stehen nur die bundesweiten da. Ändern oder abschalten lässt es sich unter „Alle Termine“, „Archiv, Export und mehr“, „Feiertage“, für jedes Gerät einzeln. Steht „nicht überall“ dabei, gilt der Tag nur in manchen Gemeinden. Ostersonntag und Pfingstsonntag sind nur in Brandenburg gesetzliche Feiertage."));
        fold(page, "🗑️", T.t("Was mache ich mit dem Abfallkalender im neuen Jahr?"), T.t("Lies die neue Datei eures Entsorgers im Müllkalender ein. Die App findet eure Tonnen wieder und ergänzt die Tage, was vom alten Jahr noch fehlt, bleibt stehen. Ab November erinnert sie dich jeden Samstag daran, bis die neuen Tage da sind. Auf der Seite schaltest du das ab und merkst dir die Internetseite eures Entsorgers. Ein fester Rhythmus läuft ohne neue Datei weiter."));
        fold(page, "🏠", T.t("Kann ich mehrere Abfallkalender nutzen?"), T.t("Ja, zum Beispiel für Oma oder die Ferienwohnung. Lies die zweite Datei ein und wähle „Weiterer Abfallkalender“, dann bekommt sie einen eigenen Namen. Der steht danach bei jeder ihrer Tonnen. Unter „Eure Tonnen“ benennst du einen Abfallkalender um, merkst dir seine Internetseite oder blendest ihn auf deinem Handy aus. Ausgeblendet erinnert er dich auch nicht."));
        fold(page, "📤", T.t("Kann ich unsere Termine in einen anderen Kalender mitnehmen?"), T.t("Ja. Unter „Alle Termine“, „Archiv, Export und mehr“, „Kalender exportieren“ speicherst du eine Kalenderdatei mit der Endung .ics. Google Kalender, Outlook, Apple und viele andere lesen sie ein. Private Termine fehlen darin ganz. Die Datei ist eine Momentaufnahme: Ändert sich bei euch etwas, speicherst du sie neu."));
        fold(page, "💶", T.t("Wer sieht den Budgetplaner?"), T.t(MONEY));
        fold(page, "👵", T.t("Wie kommen Großeltern und andere dazu?"), T.t("Das entscheidest du für jede Person.\n\nIn der Familie: Tippe unter „Mehr“, „Familie“ auf „Person hinzufügen“, wähle die Rolle und lade sie auf ihr eigenes Handy ein. Sie sieht dann jederzeit, was die Rolle erlaubt. Das kann auch eine Rolle sein, die du selbst angelegt hast. Ihr braucht dafür eine gemeinsame Datei, zum Beispiel in Google Drive.\n\nNur zur Betreuung: Unter „Orga“, „Betreuung“ übergibst du die Kinder für eine bestimmte Zeit, dafür genügen QR-Codes. Außerhalb einer Übergabe ist dort nichts zu sehen, und Rollen gelten nicht.\n\nIst jemand bisher nur über die Betreuung verbunden, tippe dort auf „Fest in die Familie aufnehmen“ und schicke die Einladung."));
        fold(page, "🔑", T.t("Gelten die Rechte auch, wenn jemand trickst?"), T.t("Ja, sobald alle Handys der Familie mindestens Version 6.0.32 haben. Dann hat jede Person einen eigenen Schlüssel und unterschreibt damit, was sie einträgt. Jedes Handy prüft selbst, ob die Person das durfte, und übergeht alles andere. Bereiche, die jemand nicht sehen soll, liegen für diese Person unlesbar in der Datei. Einen Code, der alles öffnet, gibt es nicht mehr.\n\nEine Einladung gilt für eine Person, ein Handy und 7 Tage. Ein QR-Code zur Übergabe gilt eine Stunde und nur einmal. Was jemand schon gesehen hat, kann auch ein neuer Schlüssel nicht zurückholen."));
        fold(page, "🌱", T.t("Warum sehe ich am Anfang nicht alles?"), T.t("Damit ein neues Handy nicht mit allem auf einmal beginnt. Ausgewählt ist, was im Alter deines Kindes die meisten brauchen. Alles andere ist da und nur ausgeblendet: Unten auf der Seite „Orga“ steht, was fehlt und wo du es einblendest, und die Suche unter „Mehr“ findet alles."));
        fold(page, "💝", T.t("Wo notiere ich Lieblingsessen oder was tröstet?"), T.t("Unter „Orga“, „Vorlieben und Notizen“, oder in der Familie mit einem Tipp auf ein Kind oder eine Person. Vorschläge wie Lieblingsessen, Lieblingsfarbe, Kuscheltier oder Schuhgröße stehen bereit, eigene Überschriften gehen auch. Wer es sehen und ändern darf, legst du unter „Rollen und Berechtigungen“ fest."));
        fold(page, "🎁", T.t("Sieht mein Kind die Geschenkliste?"), T.t(GIFTS));
        fold(page, "📷", T.t("Wo liest die App Text aus Bildern?"), T.t(READ));
        fold(page, "🗂️", T.t("Was ist die Datei mit der Endung .zwergenfile?"), T.t(FILE) + " " + T.t(Sync.SLOW) + " " + T.t(Sync.NAME));
        fold(page, "👨‍👩‍👧", T.t("Wie läuft die Umstellung bei mehreren Familien?"), T.t("Jede Familie hat ihre eigene Datei und stellt für sich um, sobald alle Handys dieser Familie Version 6.0 haben. Nutzt in einer Familie noch jemand eine ältere Version, wartet nur diese Familie. Ihr könnt überall ganz normal weiter eintragen, auch bei einem Kind, das in mehreren Familien ist. Den Stand jeder Familie siehst du unter „Mehr“, „Familie“."));
        fold(page, "💾", T.t("Wer darf Sicherungen anlegen?"), T.t(BackupForm.WHO));
        fold(page, "🛒", T.t("Kann ich die Einkaufsliste an eine Supermarkt-App geben?"), T.t("Direkt leider nicht. Für die Apps der Supermärkte ist kein Weg bekannt, auf dem sie eine fertige Liste annehmen (Stand Januar 2027). Bring! übernimmt nur Rezepte von öffentlichen Internetseiten. In Listonic fügst du die kopierte Liste im Assistenten ein. Auch viele Notiz-Apps nehmen den Text an. Tippe dafür auf der Einkaufsliste auf „An andere App geben“."));
        fold(page, "✋", T.t("Wer darf den Kalender exportieren?"), T.t("Eltern exportieren alles, was sie sehen. Bei allen anderen kommen nur eigene Termine und die Müllabfuhr in die Datei. Für Termine anderer bitten sie unter „Kalender exportieren“ die Eltern um Zustimmung. Die Anfrage und die Antwort kommen mit dem Abgleich. Eine Erlaubnis gilt 24 Stunden und nur für den angefragten Zeitraum. Ein Foto vom Bildschirm kann die App nicht verhindern."));
        fold(page, "🧒", T.t("Wie lösche ich eine Familie samt Kindern?"), T.t("Öffne unter „Mehr“, „Familie“ die Familie, tippe jedes Kind an und wähle „Von diesem Handy entfernen“. Erst danach entfernst du ganz unten die Familie. Das ist Absicht und ein Schutz: Vielleicht hat nur dieses Handy die Einträge des Kindes. Entfernst du die Familie zuerst, bleiben ihre Kinder und kommen in eine andere oder neue Familie. Speichere vorher eine Sicherung, falls du die Einträge noch brauchst.\n\nEine Familie und ein Kind bleiben immer auf dem Handy. Soll die einzige Familie weg, lege vorher eine weitere mit einem neuen Kind an. Auf anderen Handys und in der gemeinsamen Datei ändert sich nichts."));
        fold(page, "🏫", T.t("Wie funktioniert es mit Kita, Schule und Verein? (Beta)"), T.t(PLACE));
        fold(page, "🔐", T.t("Wer kann unsere Familiendatei noch lesen, wenn ich jemanden entferne?"), T.t(GONE));
        fold(page, "🛍️", T.t("Warum ist die App bei Google Play anders als auf GitHub?"), T.t("Google nimmt Apps mit medizinischen Funktionen nur von Organisationen an. Ich veröffentliche als Privatperson und möchte dafür keine Firma und keinen Verein gründen. Deshalb fehlen dort zum Beispiel Krankheit, Medikamente, Impfkalender und U-Untersuchungen. Auf GitHub steht die vollständige App."));
        fold(page, "🔑", T.t("Lassen sich diese Teile mit einem Code freischalten?"), T.t("Nein. Versteckte Funktionen, die erst nach der Prüfung durch Google auftauchen, verstoßen gegen die Regeln von Google Play. Wer die App aus Google Play hat, sieht deshalb nur, was es in der vollständigen App noch gibt."));
        fold(page, "☁️", T.t("Warum läuft der Abgleich über einen Cloud-Speicher?"), T.t("Ein eigener Server kostet jeden Monat Geld, und eure Einträge lägen dann bei mir. So liegen sie verschlüsselt in einer Datei, die euch gehört, und die App kann kostenlos bleiben."));
        fold(page, "🗄️", T.t("Geht auch ein anderer Speicher als Google Drive?"), T.t(CLOUD));
        fold(page, "⏱️", T.t("Warum dauert der Abgleich manchmal länger?"), T.t("Zwergentakt schreibt eure Einträge in die gemeinsame Datei, aber hoch- und herunterladen muss sie der Speicherort, zum Beispiel Google Drive. Außerdem bremst Android Apps im Hintergrund, um Strom zu sparen. Unter „Familie“ zeigt „Abgleich prüfen“, ob alles ankommt."));
        fold(page, "🔋", T.t("Warum kommen Erinnerungen oder Einträge zu spät?"), T.t("Viele Handys sparen Strom, indem sie Apps bremsen, die nicht offen sind, zum Beispiel von Xiaomi, Huawei, Samsung, Oppo und OnePlus. In den Einstellungen steht unter „Benachrichtigungen und Erinnerungen“ der Punkt „Energiesparen“. Er führt direkt zur passenden Seite deines Handys. Umstellen kannst nur du, die App darf es nicht selbst."));
        fold(page, "🔄", T.t("Warum brauchen alle Handys eine aktuelle Version?"), T.t("Neue Funktionen ändern manchmal den Aufbau der gemeinsamen Datei. Ein Handy mit alter Version lässt sie dann in Ruhe, damit nichts verloren geht, und bittet um eine Aktualisierung."));
        fold(page, "🩹", T.t("Warum sind alle Werte nur Richtwerte?"), T.t("Die App rechnet mit euren Einträgen und allgemeinen Empfehlungen. Jedes Kind hat aber seinen eigenen Takt. Fragt bei Sorgen immer ärztlich nach, das kann keine App ersetzen."));
        fold(page, "💼", T.t("Darf ich die App auch geschäftlich nutzen?"), T.t("Ja. Private und geschäftliche Nutzung sind gleichgestellt. Familien, Kitas, Tagespflege, Hebammen, Schulen, Vereine und Firmen nutzen die aktuellen Versionen kostenlos. Spätere Versionen können kostenpflichtige Teile enthalten, die sind dann gekennzeichnet. Die App verkaufen oder kommerziell anbieten darf niemand."));
        fold(page, "👀", T.t("Darf ich den Quellcode verändern?"), T.t("Ja, privat: für dich, deine Familie, Freunde und private Elterngruppen. Auch Kitas, Schulen, gemeinnützige Vereine und Ehrenamtliche dürfen ihn für den eigenen Bedarf verändern. Veränderte Fassungen darfst du nicht veröffentlichen, darüber hinaus weitergeben oder kommerziell anbieten. Offen ist der Quellcode, damit alle nachsehen können, was die App mit ihren Daten macht. Die unveränderte App darfst du gern kostenlos weitergeben."));
        fold(page, "🎵", T.t("Warum kann ich YouTube-Musik nicht als Datei speichern?"), T.t("Das erlauben die Regeln von YouTube nicht. Für die Toniebox kannst du die Geräusche der App als Datei speichern."));
        fold(page, "🍏", T.t("Und fürs iPhone?"), T.t("Eine Version für iOS ist aktuell nicht geplant. Apple verlangt dafür jedes Jahr eine Gebühr, und die müsste ich bei einer kostenlosen App selbst tragen."));
        fold(page, "🌐", T.t("Welchen Browser brauche ich am Computer?"), T.t("Für den vollen Funktionsumfang nimm Chrome oder Edge. Brave geht auch, wenn du dort einmal die Adresse brave://flags/#file-system-access-api öffnest, „File System Access API“ auf „Enabled“ stellst und Brave neu startest. In Firefox und Safari startet die App ebenfalls, dort fehlen aber die gemeinsame Datei für die Familie und die automatische Sicherung in einen Ordner. Die Windows-App braucht keinen Browser."));
        fold(page, "💻", T.t("Warum warnt Windows bei der Installation?"), T.t("Windows vertraut neuen Programmen erst mit einer bezahlten Signatur. Die habe ich nicht. Lade die Windows-App deshalb nur von der Projektseite auf GitHub."));
        fold(page, "🗣️", T.t("Warum klingen manche Übersetzungen holprig?"), T.t("Geschrieben ist die App auf Deutsch. Die anderen Sprachen sind maschinell übersetzt und noch nicht von Menschen geprüft, die damit aufgewachsen sind. Über Hinweise freue ich mich."));
        button(page, T.t("Rückmeldung zum Testen"), false, () -> FeedbackForm.show(a));
    }

    // ---------------------------------------------------------------- Schritte

    /** Ob auf der ersten Stufe noch erklärt wird, was die App ist. Ein eigener Schritt würde die gespeicherten Nummern verschieben. */
    private boolean about() {
        return !prefs(a).getBoolean("about", false);
    }

    private void about(boolean show) {
        prefs(a).edit().putBoolean("about", !show).apply();
        go(WELCOME);
    }

    private void baby(LinearLayout page, int size) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, size), Ui.dp(a, size));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.dp(a, 12);
        page.addView(Look.baby(a, false), p);
    }

    /** Die allererste Seite, noch vor der Frage nach dem Guide. */
    private void about(LinearLayout page) {
        baby(page, 110);
        words(page, T.t("Was ist Zwergentakt?"), T.t("Eine App für den ganzen Familienalltag, von den ersten Tagen mit Baby bis in die Schulzeit. Sie ersetzt viele einzelne Apps und wächst mit eurem Kind mit."));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 10)));
        point(page, "👶", T.t("Für euer Kind"), T.t("Schlaf, Mahlzeiten, Windeln und Tagebuch: ein Tipp, und es ist eingetragen. Die App schätzt auch, wann dein Baby wieder müde wird."));
        point(page, "🎒", T.t("Für Kita und Schule"), T.t("Speiseplan, Stundenplan, Hausaufgaben und Elternabende an einem Ort."));
        point(page, "👨‍👩‍👧", T.t("Für die ganze Familie"), T.t("Termine, Aufgaben, Einkaufslisten und Pinnwand, gemeinsam auf allen Handys. Du bestimmst, wer was sieht."));
        point(page, "🧩", T.t("Nur, was ihr braucht"), T.t("Ihr wählt aus, welche Bereiche ihr nutzt. Den Rest blendet die App aus."));
        point(page, "🔒", T.t("Ohne Werbung und ohne eigenes Konto"), T.t("Aktuell kostenlos. Eure Einträge bleiben auf deinem Handy, bis du sie selbst teilst."));
        button(page, T.t("Weiter"), true, () -> about(false));
        button(page, T.t("Ich habe eine Einladung"), false, a.families::invited);
        button(page, "🌐  " + T.t("Sprache"), false, () -> new SettingsPage(a).language());
    }

    private void welcome(LinearLayout page) {
        baby(page, 150);
        words(page, T.t("Willkommen bei Zwergentakt"), T.t("Möchtest du den Guide nutzen? Er richtet die App mit dir ein und zeigt dir die wichtigsten Seiten zum Ausprobieren. Du kannst jederzeit aufhören und später weitermachen."));
        if (HomeForm.place() != HomeForm.NONE) {
            // Auf dem iPhone fängt die App auf dem Startbildschirm leer an, deshalb gehört das vor den ersten Eintrag.
            page.addView(Ui.text(a, T.t("So öffnest du Zwergentakt wie eine App, auch ohne Internet. Am besten gleich, bevor du etwas einträgst."), 14, Ui.DIM), Ui.full(a, 14));
            button(page, "📲  " + T.t("Auf den Startbildschirm"), false, () -> HomeForm.show(a));
        }
        if (HomeForm.apple()) page.addView(Ui.text(a, T.t(HomeForm.LIMITS), 14, Ui.ACCENT), Ui.full(a, 10));
        button(page, T.t("Ja, Guide starten"), true, () -> go(WHO));
        button(page, T.t("Nein, ohne Guide starten"), false, this::end);
        if (Film.here(a)) button(page, "🎬  " + T.t("Einführungsvideo ansehen"), false, () -> Film.ask(a));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 18)));
        button(page, T.t("Ich habe eine Sicherung"), false, a::openBackup);
        button(page, T.t("Ich habe eine Einladung"), false, a.families::invited);
        button(page, "🌐  " + T.t("Sprache"), false, () -> new SettingsPage(a).language());
    }

    private void who(LinearLayout page) {
        head(page, "👨‍👩‍👧", T.t("Wer nutzt die App hier?"), T.t("Danach richtet sich, was du als Nächstes siehst. Später geht auch alles andere."));
        button(page, T.t("Eltern: Wir richten unsere Familie ein"), true, () -> {
            carer(a, false);
            go(CHILD);
        });
        button(page, T.t("Ich gehöre zu einer Familie, die Zwergentakt schon nutzt, zum Beispiel als Oma oder Opa"), false, a.families::invited);
        button(page, T.t("Ich betreue Kinder, zum Beispiel als Babysitter oder Tagesmutter"), false, () -> {
            carer(a, true);
            go(CARER);
        });
        button(page, T.t("Wir sind eine Kita, Schule oder andere Organisation (Beta)"), false, () -> {
            carer(a, false);
            go(ORGA);
        });
        page.addView(Ui.text(a, T.t("Hast du eigene Kinder und betreust auch andere, beginne mit deiner Familie. Die Betreuung kommt danach dazu, beides bleibt getrennt."), 15, Ui.DIM), Ui.full(a, 14));
    }

    private void carer(LinearLayout page) {
        head(page, "🧸", T.t("Kinder betreuen"), T.t("Eltern übergeben dir ihre Kinder in der App. Du kannst mehrere Familien gleichzeitig betreuen."));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        point(page, "✉️", T.t("Einmal verbinden"), T.t("Die Eltern öffnen Orga, Betreuung, richten dich ein und scannen deinen Code. Nutzen sie lieber eine gemeinsame Datei, schicken sie dir eine Einladung."));
        point(page, "🤝", T.t("Übernehmen und bestätigen"), T.t("Übergeben dir die Eltern ein Kind, scannst du ihren Code und tippst auf „Ja, ich übernehme“. Dann siehst du Notfallkarte, Tagebuch und was die Eltern sonst freigeben."));
        point(page, "🏠", T.t("Zurückgeben"), T.t("Am Ende tippst du auf „Zurückgeben“, und die Eltern scannen deinen Code. Danach verschwinden die Einträge von deinem Handy."));
        page.addView(Ui.text(a, T.t(HandPage.CHOICE), 15, Ui.DIM), Ui.full(a, 14));
        button(page, T.t("Meinen Code zeigen"), true, a.hands::mine);
        button(page, T.t("Einladung mit Datei annehmen"), false, a.families::invited);
        button(page, T.t("Später"), false, this::end);
        quiet(page, T.t("Zurück"), () -> go(WHO));
    }

    private void organisation(LinearLayout page) {
        head(page, "🏫", T.t(Place.NAME), T.t("Für Kitas, Schulen, Vereine und andere. Familien geben euch Angaben per QR-Code, und ihr gebt ihnen Dokumente auf demselben Weg."));
        Handover.beta(a, page);
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        a.place.points(page);
        button(page, T.t("Organisation anlegen"), true, () -> a.place.create(() -> {
            finish();
            a.reload();
            a.open(MainActivity.ORG);
        }));
        button(page, T.t("Einem Team beitreten"), false, a.place::enter);
        quiet(page, T.t("Zurück"), () -> go(WHO));
    }

    static void carer(Context c, boolean on) {
        prefs(c).edit().putBoolean("carer", on).apply();
    }

    /** Wer bei der Einrichtung gesagt hat, dass hier betreut wird. */
    static boolean carer(Context c) {
        return prefs(c).getBoolean("carer", false);
    }

    private void child(LinearLayout page) {
        if (birth == SleepMath.NO_DAY && a.store.hasBirthDay) {
            birth = a.store.settings.birthDay;
            due = a.store.settings.dueDay;
            early = due != SleepMath.NO_DAY;
        }
        if (name == null) name = a.store.name;
        head(page, "👶", T.t("Wer ist euer Kind?"), T.t("Mit dem Geburtstag weiß die App, was zum Alter passt."));
        EditText field = a.field(T.t("Name oder Spitzname (optional)"), name);
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                name = s.toString().trim();
            }
        });
        page.addView(field, Ui.full(a, 16));
        button(page, "🎂  " + (birth == SleepMath.NO_DAY ? T.t("Geburtstag wählen") : T.t("Geboren am {0}", date(birth))), false, () -> a.pickDay(birth, System.currentTimeMillis(), d -> {
            birth = d;
            a.render();
        }, null));
        if (birth == SleepMath.NO_DAY) page.addView(Ui.text(a, T.t("Für ein anderes Jahr tippe im Kalender oben auf die Jahreszahl."), 15, Ui.DIM), Ui.full(a, 8));
        boolean young = birth != SleepMath.NO_DAY && SleepMath.months(birth, System.currentTimeMillis(), a.zone) < 24;
        if (young) {
            page.addView(Ui.text(a, T.t("Kam dein Baby mehr als drei Wochen zu früh?"), 16, Ui.TEXT), Ui.full(a, 18));
            page.addView(Ui.choice(a, new String[] {T.t("Nein"), T.t("Ja")}, early ? 1 : 0, i -> {
                early = i == 1;
                if (!early) due = SleepMath.NO_DAY;
                a.render();
            }), Ui.full(a, 6));
            if (early) {
                button(page, due == SleepMath.NO_DAY ? T.t("Errechneten Termin wählen") : T.t("Errechnet am {0}", date(due)), false, () -> a.pickDay(due == SleepMath.NO_DAY ? birth : due, System.currentTimeMillis() + 126 * SleepMath.DAY, d -> {
                    due = d;
                    a.render();
                }, null));
            }
        }
        button(page, T.t("Weiter"), true, () -> {
            if (birth == SleepMath.NO_DAY) {
                a.toast(T.t("Bitte wähle den Geburtstag."));
                return;
            }
            // Ist die Frage nicht zu sehen, darf ein unpassender Termin auch nicht aufhalten.
            if (!young && SleepMath.checkDue(birth, due) != null) due = SleepMath.NO_DAY;
            String wrong = SleepMath.checkDue(birth, due);
            if (wrong != null) {
                a.toast(wrong);
                return;
            }
            a.store.name = name;
            a.store.settings.birthDay = birth;
            a.store.settings.dueDay = due;
            a.store.hasBirthDay = true;
            a.changed();
            calm();
            go(KEEP);
        });
        quiet(page, T.t("Später eintragen"), () -> {
            calm();
            go(KEEP);
        });
    }

    private static String date(long day) {
        return LocalDate.ofEpochDay(day).format(T.date("d. MMMM yyyy"));
    }

    private void backup(LinearLayout page) {
        boolean on = AutoBackup.active(a);
        head(page, on ? "✅" : "💾", on ? T.t("Deine Daten werden gesichert") : T.t("Sollen deine Daten gesichert werden?"),
                on ? T.t("Einmal am Tag legt die App eine Sicherung in deinem Ordner ab.") : T.t("Alles liegt nur auf diesem Handy. Eine Sicherung schützt eure Einträge, zum Beispiel wenn die App gelöscht wird."));
        if (on) {
            button(page, T.t("Weiter"), true, this::afterBackup);
        } else {
            button(page, T.t("Ja, jeden Tag automatisch"), true, a::chooseBackupFolder);
            page.addView(Ui.text(a, T.t("Es öffnet sich eine Ordnerauswahl. Tippe dort unten auf „Diesen Ordner verwenden“ und danach auf „Zulassen“."), 15, Ui.DIM), Ui.full(a, 10));
        }
        String others = Sync.backups(a, a.store.id);
        if (!others.isEmpty()) point(page, "👨‍👩‍👧", T.t("In eurer Familie"), others);
        point(page, "☁️", T.t("Für den Fall, dass das Handy verloren geht"), T.t("Speichere ab und zu eine Sicherung in einem Cloud-Speicher, zum Beispiel Google Drive. Das geht in den Einstellungen unter „Daten und Sicherung“."));
        if (!on) quiet(page, T.t("Ohne Sicherung weiter"), () -> {
            prefs(a).edit().putBoolean("noBackup", true).apply();
            afterBackup();
        });
    }

    private void afterBackup() {
        if (only) end();
        else go(a.store.tracks(Track.SLEEP) ? REMIND : HOW);
    }

    private void remind(LinearLayout page) {
        head(page, "🔔", T.t("Soll die App dich erinnern?"), T.t("Sie meldet sich 10 Minuten, bevor dein Kind wohl müde wird."));
        button(page, T.t("Ja, gern"), true, () -> {
            if (a.store.remind == 0) a.store.remind = 10;
            a.changed();
            go(HOW);
            a.askNotifications();
        });
        button(page, T.t("Nein, danke"), false, () -> {
            a.store.remind = 0;
            a.changed();
            go(HOW);
        });
        page.addView(Ui.text(a, T.t("Fragt dein Handy danach, ob Zwergentakt Benachrichtigungen senden darf, tippe auf „Zulassen“."), 15, Ui.DIM), Ui.full(a, 14));
        if (AwakeForm.strict() && !AwakeForm.free(a)) page.addView(Ui.text(a, "🔋  " + T.t("Dein Handy spart besonders streng Strom. Damit Erinnerungen pünktlich kommen, sieh dir in den Einstellungen „Energiesparen“ an."), 15, Ui.DIM), Ui.full(a, 10));
    }

    private void how(LinearLayout page) {
        head(page, "🎉", T.t("So einfach geht es"), T.t("Mehr musst du dir nicht merken."));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        point(page, "🔄", T.t("Neues von den anderen holen"), SyncCorner.here() ? T.t("Der runde Knopf unten in der Ecke gleicht sofort ab.") : T.t("Zieh auf jeder Seite oben mit dem Finger nach unten. Dann ist sofort alles auf dem neuesten Stand."));
        if (a.store.tracks(Track.SLEEP)) point(page, "💤", T.t("Schlaf"), T.t("Tippe beim Einschlafen auf „Eingeschlafen“ und beim Aufwachen auf „Aufgewacht“. Den Rest berechnet die App."));
        point(page, "✏️", a.store.tracks(Track.SLEEP) ? T.t("Alles andere") : T.t("Eintragen"), T.t("Auf der Seite Heute trägst du mit einem Tipp ein, was ihr festhalten möchtet."));
        point(page, "📅", T.t("Reiter Orga"), T.t("Dort findest du Termine, Impfungen, Notfallkarte, Kita und Schule."));
        point(page, "⭐", T.t("Sterne"), T.t("Tippe bei einem Punkt auf den Stern, dann steht er ganz vorn."));
        point(page, "👆", T.t("Wischen"), T.t("Nach links oder rechts wechselst du zwischen den Seiten. Der grüne Streifen links oben hält deine Favoriten bereit, zieh ihn heraus."));
        Store home = a.team.home();
        if (home.role == Role.PARENT && !carer(a)) {
            point(page, "🗑️", T.t(BinPage.NAME), T.t("Lies den Abfallkalender eures Entsorgers ein, dann erinnert dich die App am Abend vor der Abholung."));
            button(page, T.t("Müllkalender öffnen"), false, () -> a.open(MainActivity.BINS));
            page.addView(Ui.text(a, T.t("Ab November jede Woche an den neuen Abfallkalender erinnern"), 15, Ui.TEXT), Ui.full(a, 12));
            page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, Bins.yearly(a, home.role, a.bins.any()) ? 0 : 1, i -> a.bins.yearly(i == 0)), Ui.full(a, 6));
        }
        point(page, "🤍", T.t("Nur eine Unterstützung"), supportText());
        prefs(a).edit().putBoolean("support", true).apply();
        button(page, T.t("Weiter zum Ausprobieren"), true, () -> go(TOUR));
        quiet(page, T.t("Guide beenden"), this::end);
    }
}
