package app.zwergentakt;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.widget.LinearLayout;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Alle Einstellungen auf einer Seite. Jede Änderung gilt sofort. */
final class SettingsPage {
    private static final DateTimeFormatter DATE = T.date("d. MMMM yyyy");
    private static final int[] REMIND = {0, 5, 10, 15, 30};
    private final MainActivity a;

    SettingsPage(MainActivity a) {
        this.a = a;
    }

    /** Zeile mit dem jetzigen Stand. */
    private void line(LinearLayout page, String name, String value, Runnable action) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 15), Ui.dp(a, 16), Ui.dp(a, 15));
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

    private void choice(LinearLayout page, String name, String[] names, int current, Ui.IntCallback done) {
        page.addView(Ui.text(a, name, 16, Ui.TEXT), Ui.full(a, 14));
        page.addView(Ui.choice(a, names, current, done), Ui.full(a, 6));
    }

    void draw(LinearLayout page) {
        Store store = a.store;
        SleepMath.Settings s = store.settings;
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Einstellungen"), 26), Ui.full(a, 16));

        page.addView(Ui.title(a, T.t("Dein Baby")));
        line(page, store.name.isEmpty() ? T.t("Name und Geburtstag") : store.name, store.hasBirthDay ? LocalDate.ofEpochDay(s.birthDay).format(DATE) : T.t("Eintragen"), a::editProfile);

        page.addView(Ui.title(a, T.t("Schlaf")));
        line(page, T.t("Morgens wach gegen"), Ui.clockOf(s.morning), () -> new TimePickerDialog(a, (w, h, m) -> {
            if (h < 3 || h * 60 + m > 12 * 60) {
                a.toast(T.t("Aufstehen geht von 3 bis 12 Uhr."));
                return;
            }
            a.store.settings.morning = h * 60 + m;
            a.changed();
        }, s.morning / 60, s.morning % 60, true).show());
        line(page, T.t("Gewünschte Schlafenszeit"), s.wish ? Ui.clockOf(s.bed) : T.t("Keine"), this::bed);
        line(page, T.t("Nachtschlaf insgesamt"), s.night == 0 ? T.t("Keine Angabe") : T.t("Etwa {0}", Ui.span(s.night * SleepMath.MIN)), this::night);
        hint(page, T.t("Gerechnet wird mit der Wachzeit. Die Schlafenszeit ist freiwillig und verschiebt das Ergebnis höchstens um {0} Minuten. Der Nachtschlaf ist auch freiwillig und zählt zur Hälfte für das Aufwachen am Morgen.", SleepMath.PULL));

        choice(page, T.t("Leicht- und Tiefschlaf schätzen"), new String[] {T.t("Aus"), T.t("An")}, store.phases ? 1 : 0, i -> {
            a.store.phases = i == 1;
            a.changed();
        });
        hint(page, T.t("Eine Schätzung nach Alter und Schlafdauer. Das Handy misst nichts."));
        if (store.phases) {
            choice(page, T.t("Mitteilung, wenn der Tiefschlaf beginnt"), new String[] {T.t("Aus"), T.t("An")}, store.deepNote ? 1 : 0, i -> {
                a.store.deepNote = i == 1;
                a.changed();
                if (i == 1) a.askNotifications();
            });
            hint(page, T.t("Kommt einmal je Schlaf, ohne Ton und Vibration, und weckt kurz das Display. Gilt nur auf diesem Handy und schweigt im Arbeitsmodus."));
        }

        choice(page, T.t("Kurze Fragen zum Schlaf"), new String[] {T.t("Aus"), T.t("Ab und zu")}, store.asks ? 1 : 0, i -> {
            a.store.asks = i == 1;
            a.store.asksOff = 0;
            a.changed();
        });
        hint(page, T.t("Höchstens zwei am Tag, auf der Seite Heute. Die Antworten machen eure eigenen Vorhersagen genauer und werden nicht verschickt, nur mit eurem gemeinsamen Profil abgeglichen."));

        choice(page, T.t("Stimmung nach ungewöhnlichen Tagen"), new String[] {T.t("Aus"), T.t("An")}, store.moodAsks ? 1 : 0, i -> {
            a.store.moodAsks = i == 1;
            a.store.moodOff = 0;
            a.changed();
        });
        hint(page, T.t("Fragt höchstens einmal am Tag, wenn der Schlaf der letzten 24 Stunden klar unter oder über der Empfehlung lag. Die Auswertung steht unter Statistik."));

        page.addView(Ui.title(a, T.t("Bedienung")));
        page.addView(Ui.text(a, T.t("Mahlzeiten und Windeln eintragen"), 16, Ui.TEXT));
        page.addView(Ui.choice(a, new String[] {T.t("Mit Angaben"), T.t("Nur ein Tipp")}, store.simple ? 1 : 0, i -> {
            a.store.simple(i == 1);
            a.changed();
        }), Ui.full(a, 6));
        hint(page, T.t("Nur ein Tipp: ohne Menge und Art. Milchpulver im Inventar wird dabei nicht abgezogen, Windeln schon."));
        line(page, T.t("Felder im Nachtmodus"), store.night.size() + "", () -> NightForm.show(a, () -> {
            a.store = new Store(a);
            a.render();
        }));
        int kept = Track.chosen(store.track, store.months()).size();
        line(page, T.t("Was ihr festhaltet"), kept == 0 ? T.t("Alles") : T.t("{0} von {1}", kept, Track.areas(store.months()).size()), () -> a.open(MainActivity.TRACK));
        hint(page, T.t("Zum Beispiel nur Schlaf, oder nur Essen und Medikamente."));
        if (Track.on(Track.SLEEP, store.track, store.months())) TrackPage.sleep(a, page);
        line(page, T.t("Menüs anpassen"), store.autoMenu && store.hasBirthDay ? T.t("Nach Alter") : T.t("Selbst gewählt"), () -> a.open(MainActivity.MENUS));
        hint(page, T.t("Was auf Heute, im Tagebuch und im Reiter Orga steht, mit Empfehlungen vom Baby bis zum Schulkind."));

        line(page, T.t("Sprache"), App.chosen(a).isEmpty() ? T.t("Wie das Handy") : T.NAMES[java.util.Arrays.asList(T.CODES).indexOf(App.chosen(a))], this::language);
        choice(page, T.t("Schriftgröße"), new String[] {T.t("Normal"), T.t("Groß"), T.t("Sehr groß")}, Ui.letters(a), i -> {
            Ui.letters(a, i);
            a.recreate();
        });

        page.addView(Ui.title(a, T.t("Erinnerungen")));
        line(page, T.t("Arbeitsmodus"), WorkMode.state(a), () -> WorkMode.show(a));
        String[] names = new String[REMIND.length];
        int now = 0;
        for (int i = 0; i < REMIND.length; i++) {
            names[i] = REMIND[i] == 0 ? T.t("Aus") : T.t("{0} Min", REMIND[i]);
            if (REMIND[i] == store.remind) now = i;
        }
        page.addView(Ui.text(a, T.t("Bevor dein Baby wohl müde wird"), 16, Ui.TEXT));
        page.addView(Ui.choice(a, names, now, i -> {
            a.store.remind = REMIND[i];
            a.changed();
            if (i > 0) a.askNotifications();
        }), Ui.full(a, 6));
        choice(page, T.t("Laufender Schlaf auf dem Sperrbildschirm"), new String[] {T.t("Aus"), T.t("An")}, store.sleepNote ? 1 : 0, i -> {
            a.store.sleepNote = i == 1;
            a.changed();
            if (i == 1) a.askNotifications();
        });
        hint(page, T.t("Zeigt die Schlafdauer und eine Taste „Aufgewacht“, ohne das Handy zu entsperren."));
        if (s.wish) {
            choice(page, T.t("Langes Schläfchen vor der Schlafenszeit"), new String[] {T.t("Aus"), T.t("Hinweis"), T.t("Wecker")}, store.wakeHint, i -> {
                a.store.wakeHint = i;
                a.changed();
                if (i == 2) a.askAlarm();
                else if (i == 1) a.askNotifications();
            });
        }
        choice(page, T.t("Wochenrückblick am Sonntag"), new String[] {T.t("Aus"), T.t("An")}, store.weekly ? 1 : 0, i -> {
            a.store.weekly = i == 1;
            a.changed();
            if (i == 1) a.askNotifications();
        });
    }

    void language() {
        String[] names = new String[T.NAMES.length + 1];
        names[0] = T.t("Wie das Handy");
        System.arraycopy(T.NAMES, 0, names, 1, T.NAMES.length);
        new AlertDialog.Builder(a).setTitle(T.t("Sprache")).setItems(names, (d, i) -> App.choose(a, i == 0 ? "" : T.CODES[i - 1])).show();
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
        new AlertDialog.Builder(a).setTitle(T.t("Ungefährer Nachtschlaf")).setItems(T.all(names), (d, i) -> {
            a.store.settings.night = i == 0 ? 0 : 390 + 30 * i;
            a.changed();
        }).show();
    }
}
