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
    static final int WELCOME = 0, WHO = 1, CHILD = 2, KEEP = 3, BACKUP = 4, REMIND = 5, HOW = 6, TOUR = 7, CARER = 8, NEED = 9, TOPIC = 10;
    private static final int STEPS = 8;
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
        return !AutoBackup.active(c) && AutoBackup.saved(c) < LocalDate.now().toEpochDay() - 30 && !prefs(c).getBoolean("noBackup", false) && s.sleeps.size() + s.events.size() >= 10;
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

    void basics() {
        go(a.store.hasBirthDay ? KEEP : CHILD);
    }

    /** Nach dem Einlesen einer Sicherung oder dem Öffnen eines gemeinsamen Profils. */
    void loaded() {
        int step = prefs(a).getInt("step", 0);
        go(step >= TOUR && step != NEED ? step : BACKUP);
    }

    void askBackup() {
        again();
        only = true;
        go(BACKUP);
    }

    void finish() {
        prefs(a).edit().putBoolean("done", true).remove("step").apply();
    }

    void end() {
        only = false;
        finish();
        a.open(0);
    }

    /** Zurück geht einen Schritt zurück. */
    void back() {
        int step = prefs(a).getInt("step", 0);
        if (only) end();
        else if (step == WELCOME) a.open(0);
        else if (step == TOUR && prefs(a).getBoolean("done", false)) a.open(MainActivity.MORE);
        else if (step == TOPIC) go(TOUR);
        else if (step == CARER) go(WHO);
        else if (step == NEED) go(KEEP);
        else if (step == BACKUP) go(NEED);
        // Ohne Schlaf gibt es die Frage nach der Erinnerung nicht.
        else go(step == HOW && !a.store.tracks(Track.SLEEP) ? BACKUP : step - 1);
    }

    void draw(LinearLayout page) {
        int step = prefs(a).getInt("step", 0);
        if (step >= TOPIC && step < TOPIC + tour.size()) {
            dots(page, step - TOPIC, tour.size());
            tour.topic(page, step - TOPIC);
            return;
        }
        if (step == CARER) {
            carer(page);
            return;
        }
        if (step >= TOUR && step != NEED) {
            tour.overview(page);
            return;
        }
        if (!only) dots(page, step == NEED ? KEEP + 1 : step > KEEP ? step + 1 : step, STEPS);
        switch (step) {
            case WHO:
                who(page);
                break;
            case CHILD:
                child(page);
                break;
            case KEEP:
                head(page, "✏️", T.t("Was möchtet ihr festhalten?"), T.t("Tippe an, was ihr eintragen möchtet. Den Rest blendet die App aus. In den Einstellungen könnt ihr das jederzeit ändern."));
                new TrackPage(a).rows(page);
                button(page, T.t("Weiter"), true, () -> go(NEED));
                break;
            case NEED:
                head(page, "🧭", T.t("Welche Bereiche braucht ihr?"), T.t("Tippe an, was ihr nutzen möchtet. Den Rest blendet die App aus, und sie bleibt übersichtlich. In den Einstellungen könnt ihr das jederzeit ändern."));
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
                welcome(page);
        }
    }

    // ---------------------------------------------------------------- Bausteine

    private void dots(LinearLayout page, int step, int steps) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        row.setContentDescription(T.t("Schritt {0} von {1}", step + 1, steps));
        for (int i = 0; i < steps; i++) {
            View v = new View(a);
            v.setBackground(Ui.box(a, i <= step ? Ui.ACCENT : Ui.RAISED, 4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, i == step ? 28 : 14), Ui.dp(a, 8));
            p.setMargins(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12));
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
        point(page, "🎁", T.t("Aktuell ohne Kosten, Abo und Werbung"), T.t("Ich versuche, dass es so bleibt, versprechen kann ich es nicht. Funktionen können sich später ändern oder Geld kosten. Was du bis dahin damit eingetragen oder erstellt hast, bleibt dir erhalten, das verspreche ich."));
        point(page, "🔒", T.t("Deine Daten gehören dir"), T.t("Du bezahlst auch nicht mit Daten. Alles bleibt auf deinem Handy, außer du teilst es selbst."));
        point(page, "🌍", T.t("Quellcode für alle einsehbar"), T.t("Der Quellcode steht auf GitHub. Die App darfst du kostenlos nutzen und unverändert weitergeben."));
        point(page, "🍏", T.t("Und fürs iPhone?"), T.t("Eine Version für iOS ist aktuell nicht geplant. Apple verlangt dafür jedes Jahr eine Gebühr, und die müsste ich bei einer kostenlosen App selbst tragen."));
        point(page, "💡", T.t("Fehlt dir etwas?"), T.t("Zwergentakt wächst mit den Ideen aus dem Familienalltag. Schreib mir gern, was dir helfen würde."));
        button(page, T.t("Fragen und Antworten"), false, () -> a.open(MainActivity.FAQ));
        button(page, T.t("Rückmeldung zum Testen"), false, () -> FeedbackForm.show(a));
    }

    /** Warum manches so gelöst ist, vom Entwickler selbst erklärt. Dieselben Fragen stehen in FAQ.md. */
    void faq(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Fragen und Antworten", T.t("Warum manches in Zwergentakt so gelöst ist"));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 6)));
        point(page, "🛍️", T.t("Warum ist die App bei Google Play anders als auf GitHub?"), T.t("Google nimmt Apps mit medizinischen Funktionen nur von Organisationen an. Ich veröffentliche als Privatperson und möchte dafür keine Firma und keinen Verein gründen. Deshalb fehlen dort zum Beispiel Krankheit, Medikamente, Impfkalender und U-Untersuchungen. Auf GitHub steht die vollständige App."));
        point(page, "🔑", T.t("Lassen sich diese Teile mit einem Code freischalten?"), T.t("Nein. Versteckte Funktionen, die erst nach der Prüfung durch Google auftauchen, verstoßen gegen die Regeln von Google Play. Wer die App aus Google Play hat, sieht deshalb nur, was es in der vollständigen App noch gibt."));
        point(page, "☁️", T.t("Warum läuft der Abgleich über Google Drive?"), T.t("Ein eigener Server kostet jeden Monat Geld, und eure Einträge lägen dann bei mir. So liegen sie verschlüsselt in einer Datei, die euch gehört, und die App kann kostenlos bleiben."));
        point(page, "⏱️", T.t("Warum dauert der Abgleich manchmal länger?"), T.t("Zwergentakt schreibt eure Einträge in die gemeinsame Datei, aber hoch- und herunterladen muss sie Google Drive. Außerdem bremst Android Apps im Hintergrund, um Strom zu sparen. Unter „Familie“ zeigt „Abgleich prüfen“, ob alles ankommt."));
        point(page, "🔄", T.t("Warum brauchen alle Handys eine aktuelle Version?"), T.t("Neue Funktionen ändern manchmal den Aufbau der gemeinsamen Datei. Ein Handy mit alter Version lässt sie dann in Ruhe, damit nichts verloren geht, und bittet um eine Aktualisierung."));
        point(page, "🩹", T.t("Warum sind alle Werte nur Richtwerte?"), T.t("Die App rechnet mit euren Einträgen und allgemeinen Empfehlungen. Jedes Kind hat aber seinen eigenen Takt. Fragt bei Sorgen immer ärztlich nach, das kann keine App ersetzen."));
        point(page, "👀", T.t("Warum ist der Quellcode offen, darf aber nicht verändert werden?"), T.t("Alle sollen nachsehen können, was die App mit ihren Daten macht. Veränderte Kopien erlaubt die Lizenz nicht. Unverändert und kostenlos weitergeben darfst du die App gern."));
        point(page, "🎵", T.t("Warum kann ich YouTube-Musik nicht als Datei speichern?"), T.t("Das erlauben die Regeln von YouTube nicht. Für die Toniebox kannst du die Geräusche der App als Datei speichern."));
        point(page, "🍏", T.t("Und fürs iPhone?"), T.t("Eine Version für iOS ist aktuell nicht geplant. Apple verlangt dafür jedes Jahr eine Gebühr, und die müsste ich bei einer kostenlosen App selbst tragen."));
        point(page, "🌐", T.t("Welchen Browser brauche ich am Computer?"), T.t("Für den vollen Funktionsumfang nimm Chrome oder Edge. Brave geht auch, wenn du dort einmal die Adresse brave://flags/#file-system-access-api öffnest, „File System Access API“ auf „Enabled“ stellst und Brave neu startest. In Firefox und Safari startet die App ebenfalls, dort fehlen aber die gemeinsame Datei für die Familie und die automatische Sicherung in einen Ordner. Die Windows-App braucht keinen Browser."));
        point(page, "💻", T.t("Warum warnt Windows bei der Installation?"), T.t("Windows vertraut neuen Programmen erst mit einer bezahlten Signatur. Die habe ich nicht. Lade die Windows-App deshalb nur von der Projektseite auf GitHub."));
        point(page, "🗣️", T.t("Warum klingen manche Übersetzungen holprig?"), T.t("Geschrieben ist die App auf Deutsch. Die anderen Sprachen sind maschinell übersetzt und noch nicht von Menschen geprüft, die damit aufgewachsen sind. Über Hinweise freue ich mich."));
        button(page, T.t("Rückmeldung zum Testen"), false, () -> FeedbackForm.show(a));
    }

    // ---------------------------------------------------------------- Schritte

    private void welcome(LinearLayout page) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 150), Ui.dp(a, 150));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.dp(a, 12);
        page.addView(Look.baby(a, false), p);
        words(page, T.t("Willkommen bei Zwergentakt"), T.t("Möchtest du den Guide nutzen? Er richtet die App mit dir ein und zeigt dir die wichtigsten Seiten zum Ausprobieren. Du kannst jederzeit aufhören und später weitermachen."));
        if (HomeForm.place() != HomeForm.NONE) {
            // Auf dem iPhone fängt die App auf dem Startbildschirm leer an, deshalb gehört das vor den ersten Eintrag.
            page.addView(Ui.text(a, T.t("So öffnest du Zwergentakt wie eine App, auch ohne Internet. Am besten gleich, bevor du etwas einträgst."), 14, Ui.DIM), Ui.full(a, 14));
            button(page, "📲  " + T.t("Auf den Startbildschirm"), false, () -> HomeForm.show(a));
        }
        if (HomeForm.apple()) page.addView(Ui.text(a, T.t(HomeForm.LIMITS), 14, Ui.ACCENT), Ui.full(a, 10));
        button(page, T.t("Ja, Guide starten"), true, () -> go(WHO));
        button(page, T.t("Nein, ohne Guide starten"), false, this::end);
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
        button(page, T.t("Ich gehöre zu einer Familie, die Zwergentakt schon nutzt"), false, a.families::invited);
        button(page, T.t("Ich betreue Kinder, zum Beispiel als Babysitter oder Tagesmutter"), false, () -> {
            carer(a, true);
            go(CARER);
        });
        page.addView(Ui.text(a, T.t("Hast du eigene Kinder und betreust auch andere, beginne mit deiner Familie. Die Betreuung kommt danach dazu, beides bleibt getrennt."), 15, Ui.DIM), Ui.full(a, 14));
    }

    private void carer(LinearLayout page) {
        head(page, "🧸", T.t("Kinder betreuen"), T.t("Eltern übergeben dir ihre Kinder in der App. Du kannst mehrere Familien gleichzeitig betreuen."));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        point(page, "✉️", T.t("Einmal einladen lassen"), T.t("Die Eltern öffnen Orga, Betreuung und richten dich ein. Du bekommst eine Datei und einen Code."));
        point(page, "🤝", T.t("Übernehmen und bestätigen"), T.t("Übergeben dir die Eltern ein Kind, tippst du auf „Ja, ich übernehme“. Dann siehst du Notfallkarte, Tagebuch und was die Eltern sonst freigeben."));
        point(page, "🏠", T.t("Zurückgeben"), T.t("Am Ende tippst du auf „Zurückgeben“, und die Eltern bestätigen. Danach verschwinden die Einträge von deinem Handy."));
        button(page, T.t("Einladung annehmen"), true, a.families::invited);
        button(page, T.t("Ich habe noch keine Einladung"), false, this::end);
        quiet(page, T.t("Zurück"), () -> go(WHO));
    }

    private static void carer(Context c, boolean on) {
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
            go(KEEP);
        });
        quiet(page, T.t("Später eintragen"), () -> go(KEEP));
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
        point(page, "☁️", T.t("Für den Fall, dass das Handy verloren geht"), T.t("Speichere ab und zu eine Sicherung auf Google Drive. Das geht in den Einstellungen unter „Daten und Sicherung“."));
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
    }

    private void how(LinearLayout page) {
        head(page, "🎉", T.t("So einfach geht es"), T.t("Mehr musst du dir nicht merken."));
        page.addView(new View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        point(page, "🔄", T.t("Neues von den anderen holen"), SyncCorner.here() ? T.t("Der runde Knopf unten in der Ecke gleicht sofort ab.") : T.t("Zieh auf jeder Seite oben mit dem Finger nach unten. Dann ist sofort alles auf dem neuesten Stand."));
        if (a.store.tracks(Track.SLEEP)) point(page, "💤", T.t("Schlaf"), T.t("Schläft dein Kind ein, tippe auf „Eingeschlafen“. Wacht es auf, tippe auf „Aufgewacht“. Den Rest berechnet die App."));
        point(page, "✏️", a.store.tracks(Track.SLEEP) ? T.t("Alles andere") : T.t("Eintragen"), T.t("Auf der Seite Heute trägst du mit einem Tipp ein, was ihr festhalten möchtet."));
        point(page, "📅", T.t("Reiter Orga"), T.t("Dort findest du Termine, Impfungen, Notfallkarte, Kita und Schule."));
        point(page, "⭐", T.t("Sterne"), T.t("Tippe bei einem Punkt auf den Stern, dann steht er ganz vorn."));
        point(page, "🤍", T.t("Nur eine Unterstützung"), supportText());
        prefs(a).edit().putBoolean("support", true).apply();
        button(page, T.t("Weiter zum Ausprobieren"), true, () -> go(TOUR));
        quiet(page, T.t("Guide beenden"), this::end);
    }
}
