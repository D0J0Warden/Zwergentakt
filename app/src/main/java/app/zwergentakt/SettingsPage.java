package app.zwergentakt;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.widget.LinearLayout;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Alles zum Einstellen auf einer Seite, nach Themen. Jede Änderung gilt sofort. */
final class SettingsPage {
    private static final DateTimeFormatter DATE = T.date("d. MMMM yyyy");
    private static final int[] REMIND = {0, 5, 10, 15, 30};
    private final MainActivity a;

    SettingsPage(MainActivity a) {
        this.a = a;
    }

    /** Name des Themas und was darin steckt, zum Anzeigen und für die Suche. */
    static final String[][] TOPICS = {
            {"Kind und Schlaf", "Geburtstag", "Morgens wach gegen", "Gewünschte Schlafenszeit", "Nachtschlaf insgesamt", "Leicht- und Tiefschlaf schätzen", "Kurze Fragen zum Schlaf"},
            {"Was ihr seht", "Welche Bereiche braucht ihr?", "Was möchtet ihr festhalten?", "Menüs anpassen", "Nachtmodus anpassen"},
            {"Bedienung und Sprache", "Sprache", "Schriftgröße", "Aufnahmen mitschreiben", "Bei Stille aufhören", "Helferleiste", "Favoritenleiste", "Leisten von selbst zuklappen", "Mahlzeiten und Windeln eintragen"},
            {"Benachrichtigungen und Erinnerungen", "Arbeitsmodus", "Benachrichtigungen", "Energiesparen", "Einkaufslisten", "Wochenrückblick am Sonntag"},
            {"Familie und Elternsperre", "Familie", "Rollen", "Elternsperre", "App-Sperre"},
            {"Daten und Sicherung", "Sicherung speichern", "Sicherung einlesen", "Papierkorb", "Automatische Sicherung", "Passwort für Sicherungen"},
            {"Handy und Geräte", "Kachel in den Schnelleinstellungen", "Widget auf den Startbildschirm", "Smartwatch", "NFC-Sticker", "Notschalter", "Updates von GitHub"}};
    private final Set<String> open = new HashSet<>();
    private final Fold[] folds = new Fold[TOPICS.length];

    static String inside(String[] topic) {
        return String.join(", ", T.all(Arrays.stream(topic, 1, topic.length).filter(SettingsPage::here).toArray(String[]::new)));
    }

    /** Öffnet die Einstellungen mit nur diesem Thema aufgeklappt. */
    void at(String topic) {
        open.clear();
        open.add(topic);
        a.open(MainActivity.SETTINGS);
    }

    /** Der Punkt, zu dem die Seite nach dem Zeichnen rollt. */
    private String goal;

    /** Springt genau zu diesem Punkt. */
    void go(String name) {
        goal = name;
        at(Knobs.topic(name));
    }

    /** Ob dieses Gerät und diese Fassung den Punkt haben. */
    private static boolean here(String name) {
        return Edition.has(name) && (!name.equals("Updates von GitHub") || Updates.here()) && (!name.equals("Aufnahmen mitschreiben") || Scribe.here()) && (!name.equals(AppLock.NAME) || AppLock.here()) && (!name.equals(AwakeForm.NAME) || AwakeForm.here());
    }

    /** Die Einstellungen, die zur gezeigten Seite gehören. Gibt es keine, öffnet sich gleich die ganze Seite. */
    void choose() {
        List<String> names = Knobs.at(a.tab);
        names.removeIf(n -> !here(n));
        if (names.isEmpty()) {
            a.open(MainActivity.SETTINGS);
            return;
        }
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Tippe auf einen Punkt, dann springt die App genau dorthin."), 14, Ui.DIM));
        AlertDialog[] d = {null};
        for (String name : names) a.life.line(box, Look.badge(a, name, 40), T.t(name), T.t(Knobs.topic(name)), "", () -> {
            d[0].dismiss();
            go(name);
        });
        box.addView(Ui.button(a, Look.mark("Einstellungen") + T.t("Alle Einstellungen"), false, v -> {
            d[0].dismiss();
            a.open(MainActivity.SETTINGS);
        }), Ui.full(a, 14));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(T.t("Einstellungen zu dieser Seite")).setView(scroll).setPositiveButton(T.t("Schließen"), null).show();
    }

    /** Für den Guide: klappt auf, worin die Stelle steckt. */
    void reveal(String name) {
        for (int i = 0; i < TOPICS.length; i++) if (folds[i] != null && Arrays.asList(TOPICS[i]).indexOf(name) > 0) folds[i].open();
    }

    private LinearLayout topic(LinearLayout page, int i) {
        folds[i] = new Fold(a, page, open, TOPICS[i][0], inside(TOPICS[i]));
        return folds[i].body;
    }

    /** Die Punkte, die auch die Suche unter „Mehr“ kennt. */
    private MorePage.Row rows(LinearLayout box) {
        return (name, text, action) -> {
            if (Edition.has(name)) a.life.line(box, Look.badge(a, name, 40), T.t(name), T.t(text), "", action);
        };
    }

    /** Zeile mit dem jetzigen Stand. */
    private void line(LinearLayout page, String emoji, String name, String value, Runnable action) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPaddingRelative(Ui.dp(a, 12), Ui.dp(a, 11), Ui.dp(a, 16), Ui.dp(a, 11));
        Look.lead(row, Look.sign(a, emoji, 40));
        row.addView(Ui.text(a, name, 16, Ui.TEXT), Ui.share(a, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(Ui.dp(a, 12));
        row.addView(Ui.text(a, value, 16, Ui.ACCENT), p);
        row.setOnClickListener(v -> action.run());
        page.addView(row, Ui.full(a, 6));
    }

    private void hint(LinearLayout page, String text) {
        page.addView(Ui.text(a, text, 14, Ui.DIM), Ui.full(a, 6));
    }

    private void choice(LinearLayout page, String emoji, String name, String[] names, int current, Ui.IntCallback done) {
        page.addView(Look.heading(a, emoji, name), Ui.full(a, 14));
        page.addView(Ui.choice(a, names, current, done), Ui.full(a, 6));
    }

    void draw(LinearLayout page) {
        Store store = a.store;
        SleepMath.Settings s = store.settings;
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Einstellungen", T.t("Alles zum Einstellen an einem Ort. Tippe auf ein Thema, um es aufzuklappen. Jede Änderung gilt sofort."));

        LinearLayout box = topic(page, 0);
        line(box, "🎂", store.name.isEmpty() ? T.t("Name und Geburtstag") : store.name, store.hasBirthDay ? LocalDate.ofEpochDay(s.birthDay).format(DATE) : T.t("Eintragen"), a::editProfile);
        line(box, "🌞", T.t("Morgens wach gegen"), Ui.clockOf(s.morning), () -> new TimePickerDialog(a, (w, h, m) -> {
            if (h < 3 || h * 60 + m > 12 * 60) {
                a.toast(T.t("Aufstehen geht von 3 bis 12 Uhr."));
                return;
            }
            a.store.settings.morning = h * 60 + m;
            a.changed();
        }, s.morning / 60, s.morning % 60, true).show());
        line(box, "🛏️", T.t("Gewünschte Schlafenszeit"), s.wish ? Ui.clockOf(s.bed) : T.t("Keine"), this::bed);
        line(box, "💤", T.t("Nachtschlaf insgesamt"), s.night == 0 ? T.t("Keine Angabe") : T.t("Etwa {0}", Ui.span(s.night * SleepMath.MIN)), this::night);
        hint(box, T.t("Gerechnet wird mit der Wachzeit. Die Schlafenszeit ist freiwillig und verschiebt das Ergebnis höchstens um {0} Minuten. Der Nachtschlaf ist auch freiwillig und zählt zur Hälfte für das Aufwachen am Morgen.", SleepMath.PULL));

        choice(box, "😴", T.t("Leicht- und Tiefschlaf schätzen"), new String[] {T.t("Aus"), T.t("An")}, store.phases ? 1 : 0, i -> {
            a.store.phases = i == 1;
            a.changed();
        });
        hint(box, T.t("Eine Schätzung nach Alter und Schlafdauer. Das Handy misst nichts."));
        if (store.phases) {
            choice(box, "🔔", T.t("Mitteilung, wenn der Tiefschlaf beginnt"), new String[] {T.t("Aus"), T.t("An")}, store.deepNote ? 1 : 0, i -> {
                a.store.deepNote = i == 1;
                a.changed();
                if (i == 1) a.askNotifications();
            });
            hint(box, T.t("Kommt einmal je Schlaf, ohne Ton und Vibration, und weckt kurz das Display. Gilt nur auf diesem Handy und schweigt im Arbeitsmodus."));
        }

        choice(box, "❓", T.t("Kurze Fragen zum Schlaf"), new String[] {T.t("Aus"), T.t("Ab und zu")}, store.asks ? 1 : 0, i -> {
            a.store.asks = i == 1;
            a.store.asksOff = 0;
            a.changed();
        });
        hint(box, T.t("Höchstens zwei am Tag, auf der Seite Heute. Die Antworten machen eure eigenen Vorhersagen genauer und werden nicht verschickt, nur in eurer Familie abgeglichen."));

        choice(box, "😊", T.t("Stimmung nach ungewöhnlichen Tagen"), new String[] {T.t("Aus"), T.t("An")}, store.moodAsks ? 1 : 0, i -> {
            a.store.moodAsks = i == 1;
            a.store.moodOff = 0;
            a.changed();
        });
        hint(box, T.t("Fragt höchstens einmal am Tag, wenn der Schlaf der letzten 24 Stunden klar unter oder über der Empfehlung lag. Die Auswertung steht unter Statistik."));

        if (Track.on(Track.SLEEP, store.track, store.months())) TrackPage.sleep(a, box);

        box = topic(page, 1);
        a.more.sights(rows(box));

        box = topic(page, 2);
        line(box, "🌍", T.t("Sprache"), App.chosen(a).isEmpty() ? T.t("Wie das Handy") : T.NAMES[java.util.Arrays.asList(T.CODES).indexOf(App.chosen(a))], this::language);
        choice(box, "🔠", T.t("Schriftgröße"), new String[] {T.t("Normal"), T.t("Groß"), T.t("Sehr groß")}, Ui.letters(a), i -> {
            Ui.letters(a, i);
            a.recreate();
        });

        scribe(box);
        if (!Switches.off(a, Switches.MIC)) {
            choice(box, "🤫", T.t("Bei Stille aufhören"), new String[] {T.t("Aus"), T.t("Nach 5 Sekunden")}, Quiet.on(a) ? 1 : 0, i -> {
                Quiet.on(a, i == 1);
                a.render();
            });
            hint(box, T.t("Sagt fünf Sekunden lang niemand etwas, endet die Aufnahme und wird gespeichert. Beim Sprechen statt Tippen macht das Mikrofon dann Pause."));
        }
        choice(box, "👉", T.t("Helferleiste"), new String[] {T.t("Aus"), T.t("Zum Ziehen"), T.t("Immer da")}, HintEdge.mode(a, false), i -> {
            HintEdge.mode(a, false, i);
            a.render();
        });
        hint(box, T.t("Zieh den farbigen Streifen am rechten Rand nach links. Das Fragezeichen zeigt, was auf der Seite zu wissen ist, und öffnet den Guide, das Zahnrad führt zu den passenden Einstellungen. Der Pfeil führt zu Updates und Neuem. Festgehalten lässt sich die Leiste nach oben und unten schieben."));
        hint(box, T.t("„Immer da“ lässt die Knöpfe stehen. Verdecken sie etwas, schieb sie nach rechts, auf der nächsten Seite sind sie wieder da."));
        choice(box, "⭐", T.t("Favoritenleiste"), new String[] {T.t("Aus"), T.t("Zum Ziehen"), T.t("Immer da")}, HintEdge.mode(a, true), i -> {
            HintEdge.mode(a, true, i);
            a.render();
        });
        hint(box, T.t("Zieh den grünen Streifen am linken Rand nach rechts. Dort stehen bis zu drei Favoriten, ein Tipp öffnet sie. Festgehalten lässt sich die Leiste nach oben und unten schieben. Ein langer Tipp auf einen Favoriten tauscht ihn aus."));
        choice(box, "⏲️", T.t("Leisten von selbst zuklappen"), new String[] {T.t("Aus"), T.t("Nach 6 Sekunden")}, HintEdge.auto(a) ? 1 : 0, i -> {
            HintEdge.auto(a, i == 1);
            a.render();
        });
        hint(box, T.t("Ab Werk bleibt eine herausgezogene Leiste offen, bis du sie zum Rand zurückschiebst."));
        box.addView(Ui.button(a, T.t("Favoriten auswählen"), false, v -> SideStars.choose(a)), Ui.full(a, 8));
        box.addView(Look.heading(a, "🍼", T.t("Mahlzeiten und Windeln eintragen")), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Mit Angaben"), T.t("Nur ein Tipp")}, store.simple ? 1 : 0, i -> {
            a.store.simple(i == 1);
            a.changed();
        }), Ui.full(a, 6));
        hint(box, T.t("Nur ein Tipp: ohne Menge und Art. Milchpulver im Inventar wird dabei nicht abgezogen, Windeln schon."));

        box.addView(Look.heading(a, "✅", T.t("Erledigte To-dos und Aufgaben im Tagebuch")), Ui.full(a, 14));
        a.life.diary(box);

        box = topic(page, 3);
        a.more.reminders(rows(box));
        choice(box, "🛒", T.t("Einkaufslisten beim Öffnen zeigen, wenn etwas Neues darauf steht"), new String[] {T.t("Aus"), T.t("An")}, a.shopping.pops() ? 1 : 0, i -> a.shopping.pops(i == 1));
        String[] names = new String[REMIND.length];
        int now = 0;
        for (int i = 0; i < REMIND.length; i++) {
            names[i] = REMIND[i] == 0 ? T.t("Aus") : T.t("{0} Min", REMIND[i]);
            if (REMIND[i] == store.remind) now = i;
        }
        box.addView(Look.heading(a, "🥱", T.t("Bevor dein Baby wohl müde wird")), Ui.full(a, 14));
        box.addView(Ui.choice(a, names, now, i -> {
            a.store.remind = REMIND[i];
            a.changed();
            if (i > 0) a.askNotifications();
        }), Ui.full(a, 6));
        choice(box, "🔒", T.t("Laufender Schlaf auf dem Sperrbildschirm"), new String[] {T.t("Aus"), T.t("An")}, store.sleepNote ? 1 : 0, i -> {
            a.store.sleepNote = i == 1;
            a.changed();
            if (i == 1) a.askNotifications();
        });
        hint(box, T.t("Zeigt die Schlafdauer und eine Taste „Aufgewacht“, ohne das Handy zu entsperren."));
        if (s.wish) {
            choice(box, "⏰", T.t("Langes Schläfchen vor der Schlafenszeit"), new String[] {T.t("Aus"), T.t("Hinweis"), T.t("Wecker")}, store.wakeHint, i -> {
                a.store.wakeHint = i;
                a.changed();
                if (i == 2) a.askAlarm();
                else if (i == 1) a.askNotifications();
            });
        }
        choice(box, "🗓️", T.t("Wochenrückblick am Sonntag"), new String[] {T.t("Aus"), T.t("An")}, store.weekly ? 1 : 0, i -> {
            a.store.weekly = i == 1;
            a.changed();
            if (i == 1) a.askNotifications();
        });

        box = topic(page, 4);
        a.life.line(box, Look.badge(a, "Familie", 40), T.t("Familie"), T.t("Kinder, Personen und Einladungen"), "", () -> a.open(MainActivity.FAMILIES));
        a.more.family(rows(box));

        box = topic(page, 5);
        a.more.data(rows(box));

        box = topic(page, 6);
        a.more.devices(rows(box));
        if (HomeForm.place() != HomeForm.NONE) box.addView(Ui.button(a, "📱  " + T.t("Auf den Startbildschirm"), false, v -> HomeForm.show(a)), Ui.full(a, 8));
        if (HomeForm.apple()) hint(box, T.t(HomeForm.LIMITS));
        Updates.settings(a, box);
        if (box.getChildCount() == 0) {
            page.removeViewAt(page.getChildCount() - 1);
            page.removeViewAt(page.getChildCount() - 1);
        }
        if (goal != null) a.spots.roll(goal);
        goal = null;
    }

    /** Nur wo das Handy es kann. Den Weg über das Internet bestätigt man eigens. */
    private void scribe(LinearLayout box) {
        List<Integer> modes = Scribe.modes(a);
        if (modes.isEmpty()) return;
        String[] names = {"Aus", "Auf dem Handy", "Auch über das Internet"};
        choice(box, "📝", T.t("Aufnahmen mitschreiben"), T.all(modes.stream().map(m -> names[m]).toArray(String[]::new)), modes.indexOf(Scribe.mode(a)), i -> {
            if (modes.get(i) != Scribe.NET) {
                Scribe.mode(a, modes.get(i));
                return;
            }
            new Popup(a).setTitle(T.t("Aufnahmen mitschreiben"))
                    .setMessage(T.t("Das Umwandeln übernimmt die Spracherkennung von Handy oder Browser, meist die von Google. Sie kann deine Aufnahme dafür über das Internet an ihren Anbieter senden. Nimm andere nur auf, wenn alle zugestimmt haben."))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einverstanden"), (d, w) -> Scribe.mode(a, Scribe.NET)).setOnDismissListener(d -> a.render()).show();
        });
        hint(box, T.t("Bei Sprachnotizen und Sprachnachrichten erscheint der Text schon beim Sprechen. Am Ende fragt die App, ob du ihn übernimmst.") + (modes.contains(Scribe.PHONE) ? " " + T.t("„Auf dem Handy“ verschickt nichts.") : ""));
    }

    void language() {
        String[] names = new String[T.NAMES.length + 1];
        names[0] = T.t("Wie das Handy");
        System.arraycopy(T.NAMES, 0, names, 1, T.NAMES.length);
        new Popup(a).setTitle(T.t("Sprache")).setItems(names, (d, i) -> App.choose(a, i == 0 ? "" : T.CODES[i - 1])).show();
    }

    private void bed() {
        SleepMath.Settings s = a.store.settings;
        TimePickerDialog d = new TimePickerDialog(a, (w, h, m) -> {
            if (h < 16) {
                a.toast(T.t("Die Schlafenszeit geht von 16 bis 24 Uhr."));
                return;
            }
            a.store.settings.bed = h * 60 + m;
            a.store.settings.wish = true;
            a.changed();
        }, s.bed / 60, s.bed % 60, true);
        d.setButton(DialogInterface.BUTTON_NEUTRAL, T.t("Keine"), (x, w) -> {
            a.store.settings.wish = false;
            a.changed();
        });
        d.show();
    }

    private void night() {
        // 7 bis 13 Stunden in halben Schritten.
        String[] names = new String[14];
        names[0] = T.t("Keine Angabe");
        for (int i = 1; i < names.length; i++) names[i] = Ui.span((390 + 30 * i) * SleepMath.MIN);
        new Popup(a).setTitle(T.t("Ungefährer Nachtschlaf")).setItems(T.all(names), (d, i) -> {
            a.store.settings.night = i == 0 ? 0 : 390 + 30 * i;
            a.changed();
        }).show();
    }
}
