package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/** Einführung beim ersten Start: ein Thema je Seite, alles lässt sich überspringen und später ändern. */
final class StartPage {
    static final int WELCOME = 0, CHILD = 1, BACKUP = 2, REMIND = 3, HOW = 4;
    private static final int STEPS = 5;
    private final MainActivity a;
    /** Angaben zum Kind, solange sie noch nicht gespeichert sind. */
    private String name;
    private long birth = SleepMath.NO_DAY, due = SleepMath.NO_DAY;
    private boolean early;
    /** Nur die Frage nach der Sicherung, aus dem Hinweis auf Heute. */
    private boolean only;

    StartPage(MainActivity a) {
        this.a = a;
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
        return !AutoBackup.active(c) && !prefs(c).getBoolean("noBackup", false) && s.sleeps.size() + s.events.size() >= 10;
    }

    void go(int step) {
        prefs(a).edit().putInt("step", step).apply();
        a.open(MainActivity.START);
    }

    /** Aus dem Menü geöffnet: Beim nächsten Start kommt sie deshalb nicht von allein wieder. */
    void again() {
        only = false;
        prefs(a).edit().putBoolean("done", true).apply();
        go(a.store.hasBirthDay ? BACKUP : WELCOME);
    }

    void askBackup() {
        again();
        only = true;
        go(BACKUP);
    }

    private void end() {
        only = false;
        prefs(a).edit().putBoolean("done", true).remove("step").apply();
        a.open(0);
    }

    /** Zurück geht einen Schritt zurück. */
    void back() {
        int step = prefs(a).getInt("step", 0);
        if (only) end();
        else if (step == WELCOME) a.open(0);
        else go(step - 1);
    }

    void draw(LinearLayout page) {
        int step = prefs(a).getInt("step", 0);
        if (!only) dots(page, step);
        switch (step) {
            case CHILD:
                child(page);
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

    private void dots(LinearLayout page, int step) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        row.setContentDescription(T.t("Schritt {0} von {1}", step + 1, STEPS));
        for (int i = 0; i < STEPS; i++) {
            View v = new View(a);
            v.setBackground(Ui.box(a, i <= step ? Ui.ACCENT : Ui.RAISED, 4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, i == step ? 28 : 14), Ui.dp(a, 8));
            p.setMargins(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12));
            row.addView(v, p);
        }
        page.addView(row);
    }

    private void head(LinearLayout page, String emoji, String title, String text) {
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

    private void button(LinearLayout page, String text, boolean primary, Runnable action) {
        TextView b = Ui.button(a, text, primary, v -> action.run());
        if (!primary) b.setMinHeight(Ui.dp(a, 56));
        page.addView(b, Ui.full(a, primary ? 24 : 10));
    }

    /** Unauffällig, aber groß genug zum Treffen. */
    private void quiet(LinearLayout page, String text, Runnable action) {
        TextView b = Ui.text(a, text, 16, Ui.DIM);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(Ui.dp(a, 52));
        b.setOnClickListener(v -> action.run());
        page.addView(b, Ui.full(a, 10));
    }

    private void point(LinearLayout page, String emoji, String title, String text) {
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
        point(page, "🎁", T.t("Keine Werbung und kein Abo"), T.t("Alle Funktionen sind von Anfang an dabei."));
        point(page, "🔒", T.t("Deine Daten gehören dir"), T.t("Du bezahlst auch nicht mit Daten. Alles bleibt auf deinem Handy, außer du teilst es selbst."));
        point(page, "🌍", T.t("Freie Software"), T.t("Die App steht unter der GNU GPL. Jeder darf sie nutzen, weitergeben und verbessern."));
        point(page, "💡", T.t("Fehlt dir etwas?"), T.t("Zwergentakt wächst mit den Ideen aus dem Familienalltag. Schreib mir gern, was dir helfen würde."));
        button(page, T.t("Rückmeldung zum Testen"), false, () -> FeedbackForm.show(a));
    }

    // ---------------------------------------------------------------- Schritte

    private void welcome(LinearLayout page) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 150), Ui.dp(a, 150));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.dp(a, 12);
        page.addView(Look.baby(a, false), p);
        words(page, T.t("Willkommen bei Zwergentakt"), T.t("In fünf kurzen Schritten ist alles eingerichtet. Du kannst alles später ändern."));
        button(page, T.t("Neu anfangen"), true, () -> go(CHILD));
        button(page, T.t("Ich habe eine Sicherung"), false, a::openBackup);
        button(page, T.t("Der andere Elternteil nutzt die App schon"), false, a::family);
        button(page, "🌐  " + T.t("Sprache"), false, () -> new SettingsPage(a).language());
        quiet(page, T.t("Einführung überspringen"), this::end);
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
            go(BACKUP);
        });
        quiet(page, T.t("Später eintragen"), () -> go(BACKUP));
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
        point(page, "☁️", T.t("Für den Fall, dass das Handy verloren geht"), T.t("Speichere ab und zu eine Sicherung auf Google Drive. Das geht unter Mehr, Sicherung speichern."));
        if (!on) quiet(page, T.t("Ohne Sicherung weiter"), () -> {
            prefs(a).edit().putBoolean("noBackup", true).apply();
            afterBackup();
        });
    }

    private void afterBackup() {
        if (only) end();
        else go(REMIND);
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
        point(page, "💤", T.t("Schlaf"), T.t("Schläft dein Kind ein, tippe auf „Eingeschlafen“. Wacht es auf, tippe auf „Aufgewacht“. Den Rest berechnet die App."));
        point(page, "✏️", T.t("Alles andere"), T.t("Darunter trägst du mit einem Tipp Mahlzeiten, Windeln und mehr ein."));
        point(page, "📅", T.t("Reiter Orga"), T.t("Dort findest du Termine, Impfungen, Notfallkarte, Kita und Schule."));
        point(page, "⭐", T.t("Sterne"), T.t("Tippe bei einem Punkt auf den Stern, dann steht er ganz vorn."));
        button(page, T.t("Los geht’s"), true, this::end);
        page.addView(Ui.text(a, T.t("Diese Einführung findest du jederzeit unter Mehr, Hilfe und Tipps."), 14, Ui.DIM), Ui.full(a, 14));
    }
}
