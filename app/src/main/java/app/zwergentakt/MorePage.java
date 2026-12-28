package app.zwergentakt;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.nfc.FormatException;
import android.nfc.NfcAdapter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Alles, was man nicht täglich braucht, samt den Unterseiten Tipps und Vorsorge. */
final class MorePage {
    static final DateTimeFormatter DATE = T.date("d.M.yyyy"),
            WHEN = T.date("EE d.M.yyyy, HH:mm");
    private final MainActivity a;
    /** Beim Aufbau der Seite gesammelte Zeilen der Favoriten. */
    private final Map<String, View> favorites = new HashMap<>();

    MorePage(MainActivity a) {
        this.a = a;
    }

    // ---------------------------------------------------------------- Menü

    /** Gruppen zum Aufklappen, nur für die Suche oder immer offen. */
    private static final int FOLD = 0, HIDDEN = 1, OPEN = 2, SHOWN = 3;

    /** Eine Gruppe von Zeilen. */
    private final class Group {
        final String name;
        final int kind;
        final LinearLayout head = Ui.row(a), body = Ui.column(a);
        final TextView text = Ui.text(a, "", 14, Ui.DIM);
        final List<String> names = new ArrayList<>();
        /** Nur bei OPEN. */
        View title;

        Group(LinearLayout page, String name, int kind) {
            this.name = name;
            this.kind = kind;
            groups.add(this);
            if (kind == OPEN) {
                title = Ui.title(a, name);
                page.addView(title);
                page.addView(body);
                return;
            }
            head.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            head.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
            Look.lead(head, Look.badge(a, name, 44));
            LinearLayout words = Ui.column(a);
            TextView title = Ui.text(a, name, 18, Ui.TEXT);
            title.setTypeface(Ui.STRONG);
            words.addView(title);
            text.setMaxLines(1);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(text);
            head.addView(words, Ui.share(a, 0));
            head.setOnClickListener(v -> {
                if (!open.remove(name)) open.add(name);
                filter();
            });
            page.addView(head, Ui.full(a, 10));
            page.addView(body);
        }
    }

    private static final class Line {
        final View row;
        final String words;

        Line(View row, String words) {
            this.row = row;
            this.words = words.toLowerCase(Locale.ROOT);
        }
    }

    private final List<Group> groups = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    /** Passt nicht zum Alter und steht deshalb nicht im Reiter Orga. */
    private final List<String> hidden = new ArrayList<>();
    /** Selbst ausgeblendet. */
    private final List<String> off = new ArrayList<>();
    /** Gehört zu einem Bereich, der nicht festgehalten wird. */
    private final List<String> skipped = new ArrayList<>();
    private final java.util.Set<String> open = new java.util.HashSet<>();
    private EditText search;
    private TextView starred, howto, none;
    private String query = "";

    /** Beim Tippen darf die Seite nicht neu aufgebaut werden. */
    boolean typing() {
        return search != null && search.isAttachedToWindow() && search.hasFocus();
    }

    /** Beim Verlassen des Menüs: Suche leeren und Tastatur schließen. */
    void close() {
        query = "";
        if (typing()) a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
        search = null;
    }

    private void filter() {
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        boolean all = query.trim().isEmpty();
        int hits = 0;
        for (Line l : lines) {
            boolean fits = true;
            for (String w : words) fits &= l.words.contains(w);
            l.row.setVisibility(fits ? View.VISIBLE : View.GONE);
            if (fits) hits++;
        }
        for (Group g : groups) {
            boolean shown = g.kind == SHOWN || g.kind == FOLD && open.contains(g.name);
            g.head.setVisibility(all && g.kind == FOLD && !g.names.isEmpty() ? View.VISIBLE : View.GONE);
            g.body.setVisibility(!all || shown ? View.VISIBLE : View.GONE);
            g.text.setText(shown ? T.t("Tippen zum Zuklappen") : String.join(", ", T.all(g.names.toArray(new String[0]))));
            g.head.setContentDescription(T.t(g.name) + (shown ? T.t(", aufgeklappt") : T.t(", zugeklappt")));
        }
        for (View v : new View[] {starred, howto}) v.setVisibility(all ? View.VISIBLE : View.GONE);
        none.setVisibility(hits == 0 ? View.VISIBLE : View.GONE);
    }

    /** Eine Zeile mit Stern in der letzten Gruppe. Favoriten stehen oben und dafür nicht mehr in ihrer Gruppe. */
    private void entry(String name, String text, Runnable action) {
        if (!Edition.has(name)) return;
        boolean on = a.store.favorites.contains(name);
        Group g = groups.get(groups.size() - 1);
        if (g.kind == OPEN && !on && !a.inOrga(name)) {
            (!a.tracked(name) ? skipped : a.store.hidden.contains(name) ? off : hidden).add(name);
            return;
        }
        LinearLayout row = Ui.starred(a, name, text, on, () -> {
            if (!a.store.favorites.remove(name)) a.store.favorites.add(name);
            a.store.save();
            a.render();
        }, action);
        lines.add(new Line(row, T.t(name) + " " + T.t(text) + " " + T.t(g.name)));
        if (on) {
            favorites.put(name, row);
        } else {
            g.names.add(name);
            g.body.addView(row, Ui.full(a, 6));
        }
    }

    /** Eine Rufnummer. Steht immer oben, auch beim Suchen; ein Tipp öffnet sie in der Telefon-App. */
    private void call(LinearLayout page, String name, String number, String text) {
        LinearLayout row = Ui.row(a), box = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 9), Ui.dp(a, 16), Ui.dp(a, 9));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        box.addView(Ui.text(a, name, 15, Ui.TEXT));
        box.addView(Ui.text(a, text, 13, Ui.DIM));
        row.addView(box, Ui.share(a, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(Ui.dp(a, 12));
        row.addView(Ui.text(a, number, 19, Ui.ACCENT), p);
        row.setContentDescription(T.t("{0} {1} anrufen. {2}", name, number, text));
        row.setOnClickListener(v -> dial(number.replace(" ", "")));
        page.addView(row, Ui.full(a, 6));
    }

    /** Alles zum Organisieren. Die Suche unter „Mehr“ findet es ebenfalls. */
    private void orga(LinearLayout page, int kind) {
        new Group(page, "Termine und Gesundheit", kind);
        entry("Die ersten Wochen", "Was normal ist, wann ihr Hilfe holt und was zu erledigen ist", () -> a.open(MainActivity.WEEKS));
        entry("Hebamme", "Besuche, eure Fragen und die wichtigsten Zahlen zum Zeigen", () -> a.open(MainActivity.MIDWIFE));
        entry("Notfallkarte", "Allergien, Medikamente, Krankenkasse und Kontakte zum Vorzeigen", () -> a.open(MainActivity.EMERGENCY));
        entry("Termine und U-Untersuchungen", "Mit Erinnerung oder Wecker", () -> a.open(MainActivity.CHECKUPS));
        entry("Impfkalender", "Empfehlungen der STIKO zum Abhaken", () -> a.open(MainActivity.VACCINES));
        entry("Impfausweis", "Fotografieren und Impfungen mit Charge übernehmen", () -> a.open(MainActivity.PASS));
        entry("Zahnkalender", "Welcher Zahn wann kam", () -> a.open(MainActivity.TEETH));
        entry("Wachstumskurven", "Gewicht, Größe und Kopfumfang im Vergleich mit der WHO", () -> a.open(MainActivity.GROWTH));
        entry("Beikost-Liste", "Was probiert wurde und wie es vertragen wurde", () -> a.open(MainActivity.FOODS));
        entry("Bericht für die Kinderarztpraxis", "Schlaf, Trinken, Fieber, Medikamente und Gewicht als PDF", a::saveReport);

        new Group(page, "Haushalt und Alltag", kind);
        entry("To-do-Liste", "Täglich, an festen Tagen oder mehrmals pro Woche, mit Erinnerung", () -> a.open(MainActivity.HABITS));
        entry("Eigene Kacheln", "Selbst gemachte Knöpfe für alles, was noch fehlt", () -> a.open(MainActivity.TILES));
        entry("Abpumpen", "Stoppuhr, danach geht die Menge in den Vorrat", () -> a.open(MainActivity.PUMP));
        entry("Vorrat und Inventar", "Windeln, Muttermilch und mehr, mit Verbrauch und Einkaufsliste", a::openStock);
        entry("Musik und Geräusche", "YouTube, Spotify, Amazon Music und Rauschen, mit Timer", () -> a.open(MainActivity.MUSIC_PAGE));
        entry("Abendritual", Ritual.state(a), () -> a.open(MainActivity.RITUAL));
        entry("Zeitumstellung und Reise", "Bettzeit in kleinen Schritten verschieben", () -> a.open(MainActivity.SHIFT));

        new Group(page, "Spielen und Lernen", kind);
        entry("Töpfchen", "Mit Stickern für jeden Erfolg", () -> a.open(MainActivity.POTTY));
        entry("Bildkarten", "Der Ablauf am Morgen und Abend in Bildern", () -> a.open(MainActivity.CARDS));
        entry("Sanduhr", "Zeit zum Sehen, für „noch fünf Minuten spielen“", () -> a.open(MainActivity.SAND));
        entry("Hobbys", "Kalender, Erinnerungen und was ihr dafür braucht", () -> a.open(MainActivity.HOBBIES));
        entry("Wörter und Sprüche", "Erste Wörter und lustige Sätze mit Datum", () -> a.open(MainActivity.WORDS));

        new Group(page, "Schule und Taschengeld", kind);
        entry("Stundenplan", "Mit Packliste für den nächsten Tag", () -> a.open(MainActivity.SCHOOL));
        entry("Hausaufgaben und Arbeiten", "Mit Erinnerung am Tag davor", () -> a.open(MainActivity.TASKS));
        entry("Aufgaben und Sterne", "Mithelfen und Belohnungen sammeln", () -> a.open(MainActivity.CHORES));
        entry("Taschengeld", "Bekommen, ausgegeben und was übrig ist", () -> a.open(MainActivity.MONEY));
        entry("Medienzeit", "Fernsehen, Tablet und Spiele am Tag", () -> a.open(MainActivity.MEDIA));

        new Group(page, "Familie und Betreuung", kind);
        entry("Kita", "Mitbringliste, Schließtage und wer abholen darf", () -> a.open(MainActivity.DAYCARE));
        entry("Wunschliste", "Bis zu drei Wünsche je Anlass, auch zum Teilen mit den Großeltern", () -> a.open(MainActivity.WISHES));
        entry("Nachtdienst", a.store.duty.on() ? DutyPage.tonight(a.store, a.zone) : "Planen, wer nachts aufsteht", () -> a.open(MainActivity.DUTY));
        entry("Übergabe", "Was in den letzten Stunden war, für den anderen Elternteil", () -> a.open(MainActivity.HANDOVER));
        entry("Babysitter-Ansicht", "Schlafplan, Nummern und Hinweise auf einer Seite", () -> a.open(MainActivity.SITTER));
        entry("Album", "Fotos mit Ereignissen, auch als Fotobuch zum Drucken", () -> a.open(MainActivity.ALBUM));
        entry("Wochenrückblick", "Eure Woche in wenigen Sätzen, auch als Nachricht am Sonntag", () -> a.open(MainActivity.WEEK));
    }

    /** Die Favoriten dieser Seite, in der Reihenfolge des Antippens. */
    private void favorites(LinearLayout top, String hint) {
        starred = Ui.title(a, T.t("Favoriten"));
        top.addView(starred);
        for (String name : a.store.favorites) if (favorites.containsKey(name)) top.addView(favorites.get(name), Ui.full(a, 6));
        howto = Ui.text(a, favorites.isEmpty() ? hint : "", 14, Ui.DIM);
        top.addView(howto);
    }

    void drawOrga(LinearLayout page) {
        clear();
        page.addView(Ui.head(a, T.t("Organisatorisches"), 26));
        LinearLayout top = Ui.column(a);
        page.addView(top);
        orga(page, OPEN);
        favorites(top, T.t("Tippe bei einem Eintrag auf den Stern. Dann steht er hier oben und auch unter „Mehr“."));
        for (Group g : groups) if (g.names.isEmpty()) g.title.setVisibility(View.GONE);
        page.addView(Ui.button(a, T.t("Menüs anpassen"), false, v -> a.open(MainActivity.MENUS)), Ui.full(a, 20));
        if (!off.isEmpty()) page.addView(Ui.text(a, T.t("Selbst ausgeblendet: {0}", String.join(", ", T.all(off.toArray(new String[0])))), 14, Ui.DIM), Ui.full(a, 12));
        if (!skipped.isEmpty()) {
            page.addView(Ui.text(a, T.t("Haltet ihr gerade nicht fest: {0}", String.join(", ", T.all(skipped.toArray(new String[0])))), 14, Ui.DIM), Ui.full(a, 12));
            page.addView(Ui.button(a, T.t("Was möchtet ihr festhalten?"), false, v -> a.open(MainActivity.TRACK)), Ui.full(a, 8));
        }
        if (!hidden.isEmpty() || a.store.allAges) ages(page);
        if (!Edition.medical) full(page);
    }

    /** Was es nur in der vollständigen Fassung gibt: Namen ohne Funktion und der Weg dorthin. */
    private void full(LinearLayout page) {
        page.addView(Ui.title(a, T.t("Nur in der vollständigen Fassung")));
        page.addView(Ui.text(a, T.t("Diese Bereiche gibt es hier nicht. Die vollständige Fassung ist ebenfalls kostenlos und steht auf GitHub."), 14, Ui.DIM));
        LinearLayout row = null;
        for (int i = 0; i < Edition.FULL.length; i++) {
            String name = Edition.FULL[i];
            if (i % 2 == 0) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, 8));
            }
            TextView b = Ui.button(a, T.t(name), false, v -> new AlertDialog.Builder(a).setTitle(T.t(name))
                    .setMessage(T.t("Diesen Bereich gibt es nur in der vollständigen Fassung auf GitHub. Sie ersetzt diese App. Speichere deshalb zuerst eine Sicherung und deine Fotos, lösche dann diese App und lies beides in der neuen wieder ein."))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("GitHub öffnen"), (d, w) -> browse(Edition.URL)).show());
            b.setTextColor(Ui.DIM);
            b.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            row.addView(b, Ui.share(a, i % 2 == 0 ? 0 : 8));
        }
        if (Edition.FULL.length % 2 != 0) row.addView(new View(a), Ui.share(a, 8));
    }

    private void ages(LinearLayout page) {
        page.addView(Ui.text(a, hidden.isEmpty() ? T.t("Du siehst alles, unabhängig vom Alter.") : T.t("Passt gerade nicht zum Alter: {0}", String.join(", ", T.all(hidden.toArray(new String[0])))), 14, Ui.DIM), Ui.full(a, 20));
        page.addView(Ui.button(a, hidden.isEmpty() ? T.t("Nur Passendes anzeigen") : T.t("Alles anzeigen"), false, v -> {
            a.store.allAges = !a.store.allAges;
            a.store.save();
            a.render();
        }), Ui.full(a, 8));
    }

    private void clear() {
        favorites.clear();
        groups.clear();
        lines.clear();
        hidden.clear();
        off.clear();
        skipped.clear();
    }

    void draw(LinearLayout page) {
        clear();
        page.addView(Ui.head(a, T.t("Mehr"), 26));
        page.addView(Ui.title(a, T.t("Hilfe am Telefon")));
        call(page, T.t("Notruf"), "112", T.t("Bei Lebensgefahr"));
        call(page, T.t("Ärztlicher Bereitschaftsdienst"), "116 117", T.t("Wenn die Praxis geschlossen ist"));
        call(page, T.t("Elterntelefon"), "0800 111 0 550", T.t("Kostenlos. Mo bis Fr 9 bis 17 Uhr, Di und Do bis 19 Uhr"));
        page.addView(Ui.button(a, Look.mark("Guide") + T.t("Guide: die App kennenlernen"), false, v -> a.start.again()), Ui.full(a, 14));
        if (Edition.medical) page.addView(Ui.button(a, Look.mark("Infos zu Krankheit und Unfall") + T.t("Infos zu Krankheit und Unfall"), false, v -> a.open(MainActivity.WHERE)), Ui.full(a, 8));
        search = new EditText(a);
        search.setHint(T.t("Suchen, zum Beispiel Zahn"));
        search.setSingleLine();
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        search.setText(query);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                query = s.toString();
                filter();
            }
        });
        page.addView(search, Ui.full(a, 8));
        none = Ui.text(a, T.t("Nichts gefunden."), 15, Ui.DIM);
        page.addView(none, Ui.full(a, 14));
        LinearLayout top = Ui.column(a);
        page.addView(top);
        new Group(page, "Hilfe und Tipps", FOLD);
        entry("Guide", "Schritt für Schritt durch die wichtigsten Seiten, zum Ausprobieren", a.start::again);
        entry("Infos zu Krankheit und Unfall", "Zum Nachlesen, was öffentliche Stellen schreiben, mit Quellen", () -> a.open(MainActivity.WHERE));
        entry("Baby weint", "Was es sein könnte und was bisher geholfen hat", () -> a.open(MainActivity.CALM));
        entry("Tipps", "Schlaf, Fieber und Sicherheit aus öffentlichen Quellen", () -> a.open(MainActivity.TIPS));
        entry("Zeit für mich", "Ideen für kleine Auszeiten, Timer und Atempause für Eltern", () -> a.open(MainActivity.ME));
        entry("Für Oma und Opa", "Tricks fürs Enkelkind mit einem Augenzwinkern, auch zum Verschicken", () -> a.open(MainActivity.GRAND));

        new Group(page, "Familie", FOLD);
        entry("Gemeinsames Profil", Sync.state(a) + (Sync.versions(a).isEmpty() ? "" : "\n" + Sync.versions(a)), this::family);
        entry("Kinder", Children.several(a) ? "Wechseln, hinzufügen oder entfernen" : "Geschwister oder Zwillinge hinzufügen", this::children);

        new Group(page, "Nacht und Sticker", FOLD);
        entry("Nachtmodus", "Fast schwarz, mit bis zu fünf großen Feldern", () -> a.startActivity(new Intent(a, NightActivity.class)));
        entry("Nachtmodus anpassen", "Felder auswählen und anordnen", () -> NightForm.show(a, () -> a.store = new Store(a)));
        entry("Nachtlicht", "Farbiges Displaylicht und LED mit Timer", () -> a.startActivity(new Intent(a, LightActivity.class)));
        entry("NFC-Sticker", "Handy auflegen, Musik startet", this::sticker);
        entry("Musik für die Toniebox", "Geräusche als Datei für einen Kreativ-Tonie speichern", a::exportSound);

        new Group(page, "App und Einstellungen", FOLD);
        entry("Einstellungen", "Geburtstag, Schlafzeiten, Sprache, Bedienung und Erinnerungen", () -> a.open(MainActivity.SETTINGS));
        entry("Arbeitsmodus", WorkMode.state(a), () -> WorkMode.show(a));
        entry("Elternsperre", ParentLock.state(a), () -> ParentLock.show(a));
        entry("Kachel in den Schnelleinstellungen", "Schlaf eintragen, wenn du vom oberen Rand wischst", this::tile);
        entry("Widget auf den Startbildschirm", "Einschlafen und Aufwachen ohne die App zu öffnen", this::widget);
        entry("App-Symbol auf den Startbildschirm", "Falls du die App nur über die Suche findest", this::icon);
        List<Sources.Source> fresh = Sources.news(a);
        entry("Quellen", fresh.isEmpty() ? "Woher Impfkalender und Tipps stammen und ob sie noch aktuell sind" : T.t("Geändert: {0}", fresh.get(0).name), () -> a.open(MainActivity.SOURCES));
        entry("Lizenzen", "Freie Bausteine in dieser App und ihre Bedingungen", this::licenses);
        entry("Rückmeldung zum Testen", "Freiwillig eine kurze Statistik per Mail senden", () -> FeedbackForm.show(a));
        if (a.account.connected()) entry("YouTube-Konto trennen", "Übernommene Playlists bleiben erhalten", a.account::disconnect);

        new Group(page, "Daten und Sicherung", FOLD);
        entry("Sicherung speichern", "Alles in einer Datei, auch auf Google Drive möglich", a::saveBackup);
        entry("Sicherung einlesen", "Ersetzt die Daten auf diesem Handy", a::openBackup);
        String auto = AutoBackup.state(a);
        entry("Passwort für Sicherungen", VaultForm.state(a), () -> ParentLock.guard(a, ParentLock.DATA, () -> VaultForm.password(a)));
        if (Keys.password(a)) entry("Wiederherstellungscode", VaultForm.recoveryState(a), () -> ParentLock.guard(a, ParentLock.DATA, () -> VaultForm.recovery(a)));
        entry("Automatische Sicherung", auto, () -> ParentLock.guard(a, ParentLock.DATA, () -> {
            if (!AutoBackup.active(a)) {
                a.chooseBackupFolder();
                return;
            }
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), 0);
            TextView state = Ui.text(a, auto, 15, Ui.DIM);
            box.addView(state);
            box.addView(Ui.text(a, T.t("So viele Tage aufheben"), 15, Ui.TEXT), Ui.full(a, 14));
            String[] names = new String[BackupAge.DAYS.length];
            for (int i = 0; i < names.length; i++) names[i] = String.valueOf(BackupAge.DAYS[i]);
            box.addView(Ui.choice(a, names, DiaryPage.index(BackupAge.DAYS, AutoBackup.days(a)), i -> {
                AutoBackup.days(a, BackupAge.DAYS[i]);
                state.setText(AutoBackup.state(a));
                a.render();
            }), Ui.full(a, 6));
            box.addView(Ui.text(a, T.t("Ältere löscht die App bei der nächsten Sicherung. Die letzten drei bleiben immer erhalten."), 14, Ui.DIM), Ui.full(a, 8));
            new AlertDialog.Builder(a).setTitle(T.t("Automatische Sicherung")).setView(box)
                    .setPositiveButton(T.t("Ordner ändern"), (d, w) -> a.chooseBackupFolder())
                    .setNegativeButton(T.t("Ausschalten"), (d, w) -> {
                        AutoBackup.stop(a);
                        a.render();
                    }).show();
        }));
        entry("Als Tabelle exportieren (CSV)", "Schlaf und Tagebuch für Excel oder die Kinderarztpraxis", a::saveCsv);

        // Steht ohne Überschrift immer sichtbar da.
        new Group(page, "", SHOWN);
        entry("Nur eine Unterstützung", "Warum die Werte nur Richtwerte sind", () -> StartPage.support(a));
        entry("Wieso kostet die App nichts?", "Die Geschichte hinter Zwergentakt", () -> a.open(MainActivity.WHY));
        entry("Datenschutzerklärung", "Welche Daten die App nutzt und wer sie bekommt", () -> a.browse("https://github.com/D0J0Warden/Zwergentakt/blob/main/PRIVACY" + (T.lang.equals("de") ? "" : ".en") + ".md"));

        orga(page, HIDDEN);
        favorites(top, T.t("Tippe bei einem Eintrag auf den Stern, auch im Reiter Orga. Dann steht er hier oben."));
        page.addView(Ui.text(a, T.t("Version {0}. Alle Daten bleiben auf diesem Handy, außer du teilst oder exportierst sie selbst. Die App ist freie Software unter der GNU GPL ab Version 3. Welche freien Bausteine darin stecken, steht unter „Lizenzen“. Die App ist kein Medizinprodukt und ersetzt keine ärztliche Beratung.", a.version()), 14, Ui.DIM), Ui.full(a, 14));
        if (!Edition.medical) page.addView(Ui.text(a, T.t("Fassung für Google Play, ohne medizinische Funktionen. Bereits gespeicherte Einträge dazu bleiben erhalten."), 14, Ui.DIM), Ui.full(a, 8));
        filter();
    }

    private void tile() {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            new AlertDialog.Builder(a).setTitle(T.t("Kachel hinzufügen")).setMessage(T.t("Wische zweimal vom oberen Rand nach unten, tippe auf den Stift und ziehe „Babyschlaf“ nach oben.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        a.getSystemService(android.app.StatusBarManager.class).requestAddTileService(new android.content.ComponentName(a, SleepTile.class), T.t("Babyschlaf"),
                android.graphics.drawable.Icon.createWithResource(a, R.drawable.ic_day), a.getMainExecutor(), r -> {
                    if (r == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) a.toast(T.t("Die Kachel ist schon da. Wische vom oberen Rand nach unten."));
                });
    }

    // ---------------------------------------------------------------- Gemeinsames Profil

    private void children() {
        ParentLock.guard(a, ParentLock.FAMILY, this::childrenForm);
    }

    private void childrenForm() {
        int[] ids = Children.ids(a);
        List<String> names = new ArrayList<>();
        for (int id : ids) names.add(Children.name(a, id) + (id == a.store.id ? T.t(" (gewählt)") : ""));
        names.add(T.t("Weiteres Kind hinzufügen"));
        if (ids.length > 1) names.add(T.t("{0} von diesem Handy entfernen", Children.name(a, a.store.id)));
        new AlertDialog.Builder(a).setTitle(T.t("Kinder")).setItems(T.all(names.toArray(new String[0])), (d, i) -> {
            if (i < ids.length) {
                a.choose(ids[i]);
                a.open(0);
            } else if (i == ids.length) {
                a.addChild();
            } else {
                new AlertDialog.Builder(a).setTitle(T.t("{0} entfernen?", Children.name(a, a.store.id)))
                        .setMessage(T.t("Alle Einträge zu diesem Kind werden auf diesem Handy gelöscht. Speichere vorher eine Sicherung, falls du sie noch brauchst. Auf anderen Handys und in der gemeinsamen Datei bleiben sie."))
                        .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (e, w) -> {
                            Children.remove(a, a.store.id);
                            a.choose(Children.active(a));
                            ReminderReceiver.schedule(a, a.store);
                        }).show();
            }
        }).show();
    }

    void family() {
        ParentLock.guard(a, ParentLock.FAMILY, this::familyForm);
    }

    private void familyForm() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText me = field(T.t("Dein Name, zum Beispiel Mama"), a.store.me);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Gemeinsames Profil")).setView(box);
        AlertDialog[] shown = new AlertDialog[1];
        if (Sync.active(a)) {
            box.addView(Ui.text(a, Sync.state(a), 15, Ui.DIM));
            String wrong = Sync.versions(a), list = Sync.list(a);
            if (!list.isEmpty()) box.addView(Ui.text(a, list, 15, Ui.TEXT), Ui.full(a, 8));
            if (!wrong.isEmpty()) box.addView(Ui.text(a, wrong, 15, Ui.ACCENT), Ui.full(a, 8));
            if (!Sync.others(a).isEmpty()) box.addView(Ui.button(a, T.t("Handys entfernen"), false, v -> {
                rename(me);
                shown[0].dismiss();
                forget();
            }), Ui.full(a, 8));
            boolean locked = Sync.locked(a, a.store.id), sealed = !Sync.code(a, a.store.id).isEmpty();
            if (locked || !sealed) {
                if (!locked) box.addView(Ui.text(a, T.t("Eure gemeinsame Datei ist noch nicht verschlüsselt."), 15, Ui.TEXT), Ui.full(a, 8));
                box.addView(Ui.button(a, locked ? T.t("Einladungscode eingeben") : T.t("Verschlüsseln"), true, v -> {
                    rename(me);
                    shown[0].dismiss();
                    if (locked) VaultForm.enterCode(a);
                    else VaultForm.encrypt(a);
                }), Ui.full(a, 8));
            }
            box.addView(Ui.text(a, T.t("Bei geschlossener App wird etwa alle 15 Minuten abgeglichen, im Stromsparmodus seltener."), 14, Ui.DIM), Ui.full(a, 8));
            box.addView(me, Ui.full(a, 8));
            b.setPositiveButton(T.t("Jetzt abgleichen"), (d, w) -> {
                rename(me);
                a.handler.postDelayed(a::syncNow, 300);
            }).setNegativeButton(T.t("Trennen"), (d, w) -> {
                rename(me);
                Sync.stop(a, a.store.id);
                a.render();
                a.toast(T.t("Getrennt. Deine Einträge bleiben auf diesem Handy."));
            });
            if (!locked) b.setNeutralButton(T.t("Einladen"), (d, w) -> familyCreated());
        } else {
            box.addView(Ui.text(a, T.t("Mehrere Handys gleichen sich über eine Datei ab, die ihr euch in Google Drive teilt. Der erste Elternteil legt sie an, die anderen öffnen sie. Geteilt werden Schlaf, Tagebuch, Termine und die Angaben zum Kind. Musik und Sticker bleiben auf jedem Handy eigene. Bei mehreren Kindern bekommt jedes seine eigene Datei.\n\nGibt es auf beiden Handys schon Einträge, werden sie zusammengeführt."), 15, Ui.DIM));
            box.addView(me, Ui.full(a, 8));
            b.setNegativeButton(T.t("Abbrechen"), null).setNeutralButton(T.t("Öffnen"), (d, w) -> {
                rename(me);
                a.pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), MainActivity.OPEN_FAMILY);
            });
            if (a.store.hasBirthDay) b.setPositiveButton(T.t("Anlegen"), (d, w) -> {
                rename(me);
                a.pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                        .putExtra(Intent.EXTRA_TITLE, familyFile()), MainActivity.NEW_FAMILY);
            });
        }
        shown[0] = b.show();
    }

    /** Alte Handys und deinstallierte Apps aus der Liste nehmen. */
    private void forget() {
        java.util.Map<String, String> others = Sync.others(a);
        List<String> ids = new ArrayList<>(others.keySet()), gone = new ArrayList<>();
        new AlertDialog.Builder(a).setTitle(T.t("Handys entfernen"))
                .setMultiChoiceItems(others.values().toArray(new String[0]), null, (d, i, on) -> {
                    if (on) gone.add(ids.get(i));
                    else gone.remove(ids.get(i));
                })
                .setNegativeButton(T.t("Abbrechen"), (d, w) -> family())
                .setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    if (gone.isEmpty()) return;
                    Sync.forget(a, gone);
                    a.syncNow();
                    a.render();
                    a.toast(T.t("Entfernt. Einträge bleiben erhalten. Benutzt jemand die App dort weiter, erscheint das Handy wieder."));
                }).show();
    }

    /** Name, Verwendung und Lizenztext der fremden Bestandteile, siehe NOTICE.md. */
    private static final String[][] PARTS = {{"Zwergentakt", "GPL-3.0.txt"}, {"ZXing", "Apache-2.0.txt"}, {"Tesseract OCR, tessdata_fast", "Apache-2.0.txt"}, {"Leptonica", "BSD-2-Clause-Leptonica.txt"}, {"Nunito", "OFL-1.1-Nunito.txt"}};

    private void licenses() {
        List<String[]> parts = new ArrayList<>(Arrays.asList(PARTS));
        // Ohne Impfausweis steckt auch keine Texterkennung darin.
        if (!Edition.medical) parts.removeIf(p -> p[0].startsWith("Tesseract") || p[0].equals("Leptonica"));
        String[] names = new String[parts.size()];
        for (int i = 0; i < names.length; i++) names[i] = parts.get(i)[0] + "\n" + parts.get(i)[1].replace(".txt", "");
        new AlertDialog.Builder(a).setTitle(T.t("Lizenzen")).setItems(names, (d, i) -> {
            String text;
            try (java.io.InputStream in = a.getAssets().open("licenses/" + parts.get(i)[1]); java.util.Scanner s = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
                text = s.next();
            } catch (java.io.IOException e) {
                return;
            }
            new AlertDialog.Builder(a).setTitle(parts.get(i)[0]).setMessage(text).setPositiveButton(T.t("Schließen"), null).show();
        }).setPositiveButton(T.t("Schließen"), null).show();
    }

    private void rename(EditText me) {
        a.store.me = me.getText().toString().trim();
        a.store.save();
    }

    private String familyFile() {
        return "Zwergentakt " + (Children.several(a) ? Children.name(a, a.store.id) : T.t("Familie")) + ".json";
    }

    void familyCreated() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(Ui.text(a, T.t("1. Öffne Google Drive und suche „{0}“.\n2. Tippe auf Teilen, gib die Adresse des anderen Elternteils ein und wähle „Mitbearbeiter“.\n3. Auf dem anderen Handy Zwergentakt installieren, dann Mehr, Gemeinsames Profil, Öffnen. Die Datei liegt in Drive unter „Für mich freigegeben“.\n\nTeile die Datei nur mit einzelnen Personen und nicht über einen offenen Link. Abgeglichen wird, wenn die App geöffnet ist und Internet hat.", familyFile()), 15, Ui.TEXT));
        String code = Sync.code(a, a.store.id);
        if (!code.isEmpty()) {
            box.addView(Ui.text(a, T.t("4. Die App fragt dort nach dem Einladungscode. Am einfachsten scannt ihr ihn hier ab."), 15, Ui.TEXT), Ui.full(a, 8));
            VaultForm.invitation(a, box, code);
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(T.t("Anderen Elternteil einladen")).setView(scroll)
                .setPositiveButton(T.t("Verstanden"), null).show();
    }

    void dial(String number) {
        try {
            a.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
        } catch (ActivityNotFoundException e) {
            a.toast(T.t("Bitte wähle {0}", number));
        }
    }

    private void widget() {
        AppWidgetManager m = a.getSystemService(AppWidgetManager.class);
        if (m == null || !m.isRequestPinAppWidgetSupported()
                || !m.requestPinAppWidget(new ComponentName(a, SleepWidget.class), null, null)) {
            a.toast(T.t("Halte den Startbildschirm gedrückt, wähle Widgets und dann Zwergentakt."));
        }
    }

    private void icon() {
        ShortcutManager m = a.getSystemService(ShortcutManager.class);
        if (m == null || !m.isRequestPinShortcutSupported()) {
            a.toast(T.t("Dein Startbildschirm unterstützt das nicht."));
            return;
        }
        m.requestPinShortcut(new ShortcutInfo.Builder(a, "home").setShortLabel("Zwergentakt")
                .setIcon(Icon.createWithResource(a, R.mipmap.ic_launcher))
                .setIntent(new Intent(Intent.ACTION_MAIN, null, a, MainActivity.class)).build(), null);
    }

    // ---------------------------------------------------------------- NFC

    private void sticker() {
        NfcAdapter nfc = NfcAdapter.getDefaultAdapter(a);
        if (nfc == null) {
            a.toast(T.t("Dieses Handy hat kein NFC."));
            return;
        }
        if (!nfc.isEnabled()) {
            a.toast(T.t("Bitte schalte NFC ein."));
            try {
                a.startActivity(new Intent(android.provider.Settings.ACTION_NFC_SETTINGS));
            } catch (ActivityNotFoundException ignored) {
                // Der Hinweis oben genügt.
            }
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("NFC-Sticker einrichten"))
                .setMessage(T.t("Du brauchst einen leeren NFC-Sticker, zum Beispiel vom Typ NTAG213. Klebe ihn ans Bett oder seitlich an die Toniebox. Legst du das entsperrte Handy auf, startet deine Musik mit Timer. Noch einmal auflegen stoppt sie.\n\nDer Ton kommt aus dem Handy oder einem verbundenen Lautsprecher. Die Toniebox selbst kann ein Handy nicht als Figur erkennen."))
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Weiter"), (d, w) -> chooseAction(nfc)).show();
    }

    private void chooseAction(NfcAdapter nfc) {
        List<String> names = new ArrayList<>(), actions = new ArrayList<>();
        for (Store.Video v : a.store.videos) {
            names.add(v.title);
            actions.add("item:" + v.key());
        }
        for (int i = 0; i < Synth.NAMES.length; i++) {
            names.add(Synth.NAMES[i]);
            actions.add("sound:" + i);
        }
        names.add(T.t("Eingeschlafen oder aufgewacht eintragen"));
        actions.add("sleep");
        names.add(T.t("Flasche eintragen"));
        actions.add("bottle");
        names.add(T.t("Windel nass eintragen"));
        actions.add("wet");
        names.add(T.t("Windel voll eintragen"));
        actions.add("full");
        names.add(T.t("Nachtlicht einschalten"));
        actions.add("light");
        new AlertDialog.Builder(a).setTitle(T.t("Was soll der Sticker tun?"))
                .setItems(T.all(names.toArray(new String[0])), (d, i) -> write(nfc, actions.get(i), names.get(i))).show();
    }

    private void write(NfcAdapter nfc, String action, String name) {
        AlertDialog d = new AlertDialog.Builder(a).setTitle(name).setMessage(T.t("Halte jetzt den Sticker an die Rückseite des Handys."))
                .setNegativeButton(T.t("Abbrechen"), null).show();
        d.setOnDismissListener(x -> {
            if (!a.isDestroyed()) nfc.disableReaderMode(a);
        });
        String id = Long.toHexString(new java.security.SecureRandom().nextLong());
        nfc.enableReaderMode(a, tag -> {
            String problem = null;
            try {
                NfcActivity.write(tag, id, a.getPackageName());
            } catch (FormatException e) {
                problem = T.t("Dieser Sticker lässt sich nicht beschreiben. Tonie-Figuren gehen nicht, nimm einen leeren Sticker.");
            } catch (IOException | RuntimeException e) {
                problem = T.t("Das hat nicht geklappt. Halte den Sticker ruhig ans Handy.");
            }
            String text = problem;
            a.handler.post(() -> {
                if (!d.isShowing()) return;
                if (text != null) {
                    d.setMessage(text);
                    return;
                }
                a.store.tags.put(id, action);
                a.store.save();
                d.dismiss();
                a.toast(T.t("Sticker ist fertig: {0}", name));
            });
        }, NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V, null);
    }

    // ---------------------------------------------------------------- Unterseiten

    void drawTips(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Tipps"), 26), Ui.full(a, 16));
        page.addView(Ui.text(a, T.t("Passend zum Alter ausgewählt. Kurz zusammengefasst, im Zweifel gilt die verlinkte Quelle und der Rat eurer Kinderarztpraxis."), 14, Ui.DIM), Ui.full(a, 4));
        a.sources.warn(page, MainActivity.TIPS);
        for (Guide.Tip t : Guide.TIPS) {
            if (a.store.hasBirthDay && !Guide.fits(t, a.store.settings, System.currentTimeMillis(), a.zone)) continue;
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            box.addView(Ui.text(a, t.title, 17, Ui.TEXT));
            box.addView(Ui.text(a, t.text, 15, Ui.DIM), Ui.full(a, 4));
            box.addView(Ui.text(a, T.t("Quelle: {0}", t.source), 13, Ui.ACCENT), Ui.full(a, 8));
            box.setOnClickListener(v -> browse(t.url));
            page.addView(box, Ui.full(a, 10));
        }
    }

    /** Laufende, noch nicht erledigte Untersuchung als kurzer Hinweis, sonst null. Mit eingetragenem Termin entfällt er. */
    String checkupDue() {
        if (!Edition.medical) return null;
        LocalDate today = LocalDate.now(a.zone), birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        for (int i = 0; i < Guide.CHECKUPS.length; i++) {
            int phase = Guide.phase(i, birth, today);
            if ((phase == 2 || phase == 3) && !a.store.checkups.contains(Guide.CHECKUPS[i]) && !planned(Guide.CHECKUPS[i])) {
                String end = Guide.tolerance(i, birth)[1].format(DATE);
                return Guide.CHECKUPS[i] + (phase == 2 ? T.t(" steht an, Zeitraum bis {0}, mit Toleranz bis {1}", Guide.checkup(i, birth)[1].format(DATE), end)
                        : T.t(" ist überfällig, geht mit Toleranz noch bis {0}", end));
            }
        }
        return null;
    }

    boolean planned(String name) {
        for (Appointment t : a.store.appointments) {
            if (Visit.has(t.title, name) && t.cancelled == 0 && t.at > System.currentTimeMillis()) return true;
        }
        return false;
    }

    /** Der nächste Termin, der stattfindet, höchstens 14 Tage im Voraus, sonst null. */
    String nextAppointment() {
        long now = System.currentTimeMillis();
        Appointment best = null;
        long at = now + 14 * SleepMath.DAY;
        for (Appointment t : a.store.appointments) {
            long next = Alarm.next(t, now, a.zone);
            // Hobbys heute und morgen haben einen eigenen Hinweis.
            if (t.cancelled != 0 || next <= now || next >= at || Hobby.of(a.store.things, t.title) != null && Hobby.day(next, a.zone) <= LocalDate.now(a.zone).toEpochDay() + 1) continue;
            best = t;
            at = next;
        }
        return best == null ? null : T.t("{0} am {1}{2}", Visit.label(best.title), when(at), best.note.isEmpty() ? "" : "\n" + best.note);
    }

    String when(long t) {
        return T.t("{0} Uhr", Instant.ofEpochMilli(t).atZone(a.zone).format(WHEN));
    }

    void drawCheckups(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Termine"), 26), Ui.full(a, 16));
        a.sources.warn(page, MainActivity.CHECKUPS);
        page.addView(Ui.button(a, T.t("Termin eintragen"), true, v -> editAppointment("", null)), Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Wecker stellen"), false, v -> setAlarm()), Ui.full(a, 8));
        for (Alarm x : Reminders.own(a)) {
            LinearLayout row = Ui.row(a);
            row.setPaddingRelative(Ui.dp(a, 14), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            row.addView(Ui.text(a, T.t("{0} um {1} Uhr", x.title, Ui.clock(x.at)), 16, Ui.TEXT), Ui.share(a, 0));
            TextView delete = Ui.button(a, T.t("Löschen"), false, v -> {
                Reminders.remove(a, x.at);
                a.changed();
            });
            delete.setTextColor(Ui.DIM);
            delete.setBackground(null);
            row.addView(delete);
            page.addView(row, Ui.full(a, 8));
        }
        List<String> checkups = Arrays.asList(Guide.CHECKUPS);
        long current = System.currentTimeMillis();
        List<Appointment> coming = new ArrayList<>(), past = new ArrayList<>();
        for (Appointment t : a.store.appointments) {
            if (Edition.medical && checkups.contains(t.title) && a.store.hasBirthDay) continue;
            if (Alarm.next(t, current, a.zone) > current) coming.add(t);
            else past.add(0, t);
        }
        coming.sort((x, y) -> Long.compare(Alarm.next(x, current, a.zone), Alarm.next(y, current, a.zone)));
        for (Appointment t : coming) page.addView(appointmentRow(t, true), Ui.full(a, 8));

        if (!Edition.medical) {
            past(page, past);
            return;
        }
        page.addView(Ui.title(a, T.t("U-Untersuchungen")));
        if (!a.store.hasBirthDay) {
            page.addView(Ui.text(a, T.t("Trage zuerst den Geburtstag ein."), 15, Ui.DIM));
            for (Appointment t : past) page.addView(appointmentRow(t, true), Ui.full(a, 8));
            return;
        }
        page.addView(Ui.text(a, T.t("Tippe auf eine Untersuchung, um einen Termin einzutragen oder sie als erledigt zu markieren. Die U1 findet direkt nach der Geburt statt. Die Zeiträume zählen ab dem Geburtstag, auch bei Frühgeborenen. Manche Praxis richtet sich bei ihnen nach dem errechneten Termin, fragt dort nach. Außerhalb der Toleranz besteht laut Richtlinie kein Anspruch mehr, die Praxis sagt euch dann, was noch geht."), 14, Ui.DIM));
        LocalDate today = LocalDate.now(a.zone), birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        for (int i = 0; i < Guide.CHECKUPS.length; i++) {
            String name = Guide.CHECKUPS[i];
            LocalDate[] w = Guide.checkup(i, birth), wide = Guide.tolerance(i, birth);
            int phase = Guide.phase(i, birth, today);
            boolean done = a.store.checkups.contains(name), now = phase == 2 || phase == 3;
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            box.setBackground(Ui.box(a, now && !done ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
            LinearLayout row = Ui.row(a);
            LinearLayout text = Ui.column(a);
            text.addView(Ui.text(a, name, 17, Ui.TEXT));
            text.addView(Ui.text(a, T.t("{0} bis {1}", w[0].format(DATE), w[1].format(DATE)), 14, Ui.TEXT));
            text.addView(Ui.text(a, T.t("Mit Toleranz {0} bis {1}", wide[0].format(DATE), wide[1].format(DATE)), 14, Ui.DIM));
            row.addView(text, Ui.share(a, 0));
            row.addView(Ui.text(a, done ? T.t("Erledigt") : planned(name) ? T.t("Geplant") : new String[] {"", T.t("Schon möglich"), T.t("Jetzt"), T.t("Bald vorbei"), T.t("Vorbei")}[phase],
                    15, now && !done ? Ui.ACCENT : Ui.DIM));
            box.addView(row);
            for (Appointment t : a.store.appointments) if (Visit.has(t.title, name)) box.addView(appointmentRow(t, false), Ui.full(a, 10));
            box.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle(name)
                    .setItems(new String[] {T.t("Termin eintragen"), done ? T.t("Doch nicht erledigt") : T.t("Als erledigt markieren")}, (d, k) -> {
                        if (k == 0) {
                            editAppointment(name, null);
                            return;
                        }
                        if (!a.store.checkups.remove(name)) a.store.checkups.add(name);
                        a.store.save();
                        a.render();
                    }).show());
            page.addView(box, Ui.full(a, 8));
        }
        past(page, past);
        page.addView(Ui.button(a, T.t("Quelle: Gemeinsamer Bundesausschuss"), false, v -> browse(Guide.CHECKUP_URL)), Ui.full(a, 14));
        page.addView(Ui.button(a, T.t("Toleranzgrenzen: Kinder-Richtlinie, § 2"), false, v -> browse(Guide.TOLERANCE_URL)), Ui.full(a, 8));
    }

    private void past(LinearLayout page, List<Appointment> past) {
        if (!past.isEmpty()) page.addView(Ui.title(a, T.t("Vergangene Termine")));
        for (Appointment t : past.subList(0, Math.min(20, past.size()))) page.addView(appointmentRow(t, true), Ui.full(a, 8));
    }

    LinearLayout appointmentRow(Appointment t, boolean named) {
        return appointmentRow(t, named, Alarm.next(t, System.currentTimeMillis(), a.zone));
    }

    /** at = welches Mal gezeigt wird, wenn sich der Termin wiederholt. */
    LinearLayout appointmentRow(Appointment t, boolean named, long at) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.setBackground(Ui.box(a, named ? Ui.SURFACE : Ui.BG, Ui.ROUND));
        if (named || Visit.parts(t.title).size() > 1) box.addView(Ui.text(a, Visit.label(t.title), named ? 17 : 15, Ui.TEXT));
        String detail = Visit.detail(t.title);
        if (named && !detail.isEmpty()) box.addView(Ui.text(a, detail, 14, Ui.DIM));
        TextView date = Ui.text(a, when(at), 15, t.cancelled == 0 ? Ui.TEXT : Ui.DIM);
        if (t.cancelled != 0) date.setPaintFlags(date.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        box.addView(date);
        if (t.cancelled != 0) box.addView(Ui.text(a, t.cancelText(), 14, Ui.ACCENT));
        else if (!Alarm.leads(t).isEmpty() || t.repeat > 0) {
            String s = t.repeat > 0 ? T.t(Alarm.REPEATS[t.repeat]) : "";
            List<String> before = new ArrayList<>();
            for (int m : Alarm.leads(t)) before.add(m == 0 ? T.t("zur Zeit") : T.t("{0} vorher", Alarm.name(m, t.at, a.zone)));
            if (!before.isEmpty()) s += (s.isEmpty() ? "" : ", ") + (t.loud ? T.t("Wecker ") : T.t("Erinnerung ")) + String.join(", ", before);
            box.addView(Ui.text(a, s, 14, Ui.DIM));
        }
        if (!t.note.isEmpty()) box.addView(Ui.text(a, t.note, 14, Ui.DIM));
        if (Edition.medical && named && a.store.hasBirthDay && Visit.open(java.util.Collections.singletonList(t), a.store.checkups, a.store.settings, System.currentTimeMillis()).size() > 0)
            box.addView(Ui.button(a, T.t("War da: alles abhaken"), false, v -> tick(t)), Ui.full(a, 8));
        box.setOnClickListener(v -> editAppointment(t.title, t));
        return box;
    }

    private void tick(Appointment t) {
        a.store.checkups.addAll(Visit.keys(t.title, a.store.settings));
        a.changed();
        a.toast(T.t("Abgehakt"));
    }

    /** Der letzte vergangene Termin, bei dem noch etwas abzuhaken ist, sonst null. */
    Appointment toTick() {
        if (!Edition.medical) return null;
        List<Appointment> l = Visit.open(a.store.appointments, a.store.checkups, a.store.settings, System.currentTimeMillis());
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    void askTick(Appointment t) {
        String detail = Visit.detail(t.title);
        new AlertDialog.Builder(a).setTitle(T.t("Hat alles geklappt?")).setMessage(Visit.label(t.title) + "\n" + when(t.at) + (detail.isEmpty() ? "" : "\n\n" + detail))
                .setPositiveButton(T.t("Alles abhaken"), (d, w) -> tick(t))
                .setNegativeButton(T.t("Nur einen Teil"), (d, w) -> editAppointment(t.title, t))
                .setNeutralButton(T.t("Später"), null).show();
    }

    /** old == null legt einen neuen Termin an. name enthält, was schon ausgewählt ist, mehreres mit „ + “ getrennt. */
    void editAppointment(String name, Appointment old) {
        editAppointment(name, old, null);
    }

    /** day = Vorschlag für einen neuen Termin, null = morgen oder was zum Anlass passt. */
    void editAppointment(String name, Appointment old, LocalDate day) {
        // Der Name verbindet Termin und Hobby, deshalb steht er fest. Vorsorge gehört dort nicht hin.
        boolean hobby = Hobby.of(a.store.things, name) != null, pause = name.startsWith(T.t("Auszeit")), birthDay = Edition.medical && a.store.hasBirthDay && !hobby && !pause;
        Set<String> chosen = new LinkedHashSet<>();
        List<String> free = new ArrayList<>();
        int first = -1;
        for (String p : Visit.parts(name)) {
            if (birthDay && Visit.known(p)) chosen.add(p);
            else free.add(p);
            if (first < 0) first = Visit.checkup(p);
        }
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay), start = LocalDate.now(a.zone).plusDays(1);
        // Der Vorschlag liegt möglichst im empfohlenen Zeitraum.
        if (birthDay && first >= 0 && start.isBefore(Guide.checkup(first, birth)[0])) start = Guide.checkup(first, birth)[0];
        if (birthDay) for (Vaccines.Dose d : Vaccines.of(a.store.settings)) if (chosen.contains(Visit.VACCINE + d.name) && start.isBefore(d.from)) start = d.from;
        if (day != null) start = day;
        long[] at = {old == null ? start.atTime(hobby ? 16 : pause ? 19 : 10, 0).atZone(a.zone).toInstant().toEpochMilli() : old.at};
        boolean[] picked = {old != null};
        int[] cancelled = {old == null ? 0 : old.cancelled};
        LinearLayout box = Ui.column(a), offers = Ui.column(a), quick = Ui.column(a), often = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText title = field(T.t(birthDay ? "Etwas anderes (optional)" : "Wofür? Zum Beispiel Impfung"), Visit.title(free)), note = field(hobby ? T.t("Ort oder Notiz (optional)") : T.t("Praxis oder Notiz (optional)"), old == null ? "" : old.note),
                who = field(T.t("Name oder Grund (optional)"), old == null ? "" : old.who);
        TextView time = Ui.button(a, "", false, null), fits = Ui.text(a, "", 14, Ui.DIM);
        boolean[] all = {false};
        java.util.TreeSet<Integer> remind = new java.util.TreeSet<>(old == null ? java.util.Collections.singleton(120) : Alarm.leads(old));
        LinearLayout leads = Ui.column(a);
        Runnable[] show = new Runnable[1];
        Runnable showTime = () -> {
            time.setText(when(at[0]));
            showLeads(leads, remind, at);
            fits.setVisibility(View.GONE);
            LocalDate date = Instant.ofEpochMilli(at[0]).atZone(a.zone).toLocalDate();
            if (!birthDay) return;
            for (String p : chosen) {
                int number = Visit.checkup(p);
                if (number < 0) continue;
                int phase = Guide.phase(number, birth, date);
                fits.setText(p + ": " + (phase == 2 ? T.t("Liegt im empfohlenen Zeitraum.") : phase == 1 || phase == 3 ? T.t("Liegt in der Toleranz, {0} als empfohlen.", phase == 1 ? T.t("früher") : T.t("später")) : T.t("Liegt außerhalb der Toleranz. Kläre das vorher mit der Praxis.")));
                fits.setTextColor(phase == 0 || phase == 4 ? Ui.ACCENT : Ui.DIM);
                fits.setVisibility(View.VISIBLE);
                break;
            }
        };
        show[0] = () -> {
            showTime.run();
            offers.removeAllViews();
            quick.removeAllViews();
            if (old == null) {
                int[] days = {0, 1, 7, 28};
                long away = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(a.zone), Instant.ofEpochMilli(at[0]).atZone(a.zone).toLocalDate());
                quick.addView(Ui.choice(a, new String[] {T.t("Heute"), T.t("Morgen"), T.t("1 Woche"), T.t("4 Wochen")}, away == 0 ? 0 : away == 1 ? 1 : away == 7 ? 2 : away == 28 ? 3 : -1, i -> {
                    java.time.LocalTime t = Instant.ofEpochMilli(at[0]).atZone(a.zone).toLocalTime();
                    at[0] = LocalDate.now(a.zone).plusDays(days[i]).atTime(t).atZone(a.zone).toInstant().toEpochMilli();
                    picked[0] = true;
                    show[0].run();
                }));
            }
            // Untersuchungen und Impfungen wiederholen sich nicht.
            often.setVisibility(chosen.isEmpty() ? View.VISIBLE : View.GONE);
            if (!birthDay) return;
            long now = System.currentTimeMillis();
            Set<String> main = new LinkedHashSet<>(), rest = new LinkedHashSet<>();
            for (Visit.Option o : Visit.options(a.store.settings, a.store.checkups, a.store.appointments, old, Instant.ofEpochMilli(at[0]).atZone(a.zone).toLocalDate(), now, a.zone)) (o.due || chosen.contains(o.name) ? main : rest).add(o.name);
            main.addAll(chosen);
            offers.addView(Ui.text(a, main.isEmpty() ? T.t("Zu diesem Tag steht laut Kalender nichts an.") : T.t("Was steht an? Tippe alles an, was zusammen gemacht wird."), 14, Ui.DIM));
            if (all[0]) main.addAll(rest);
            for (String p : main) {
                boolean on = chosen.contains(p);
                TextView b = Ui.button(a, (on ? "✓  " : "") + (Visit.checkup(p) >= 0 ? T.t("U-Untersuchung {0}", p) : Visit.brief(p)), false, v -> {
                    if (!chosen.remove(p)) {
                        chosen.add(p);
                        int number = Visit.checkup(p);
                        // Solange noch kein Tag gewählt ist, rückt der Termin in den Zeitraum der Untersuchung.
                        if (number >= 0 && !picked[0] && Instant.ofEpochMilli(at[0]).atZone(a.zone).toLocalDate().isBefore(Guide.checkup(number, birth)[0]))
                            at[0] = Guide.checkup(number, birth)[0].atTime(10, 0).atZone(a.zone).toInstant().toEpochMilli();
                    }
                    show[0].run();
                });
                b.setGravity(Gravity.CENTER_VERTICAL);
                Ui.select(b, on);
                offers.addView(b, Ui.full(a, 6));
            }
            if (!all[0] && !rest.isEmpty()) {
                TextView b = Ui.button(a, T.t("Frühere Impfungen nachholen ({0})", rest.size()), false, v -> {
                    all[0] = true;
                    show[0].run();
                });
                b.setTextColor(Ui.DIM);
                b.setBackground(null);
                offers.addView(b, Ui.full(a, 2));
            }
            for (String p : chosen) if (p.startsWith(Visit.VACCINE)) {
                offers.addView(Ui.text(a, T.t("Welche Impfungen zusammen gehen, entscheidet eure Praxis."), 13, Ui.DIM), Ui.full(a, 6));
                break;
            }
        };
        time.setOnClickListener(v -> a.pickTime(at[0], true, x -> {
            at[0] = x;
            picked[0] = true;
            show[0].run();
        }));
        box.addView(time);
        box.addView(quick, Ui.full(a, 6));
        box.addView(offers, Ui.full(a, 12));
        box.addView(fits, Ui.full(a, 6));
        box.addView(title, Ui.full(a, 6));
        String[] ideas = !Edition.medical ? new String[] {T.t("Kita"), T.t("Geburtstag")} : birthDay ? new String[] {T.t("Kinderarzt"), T.t("Hebamme"), T.t("Kita")} : new String[] {T.t("Kinderarzt"), T.t("Impfung"), T.t("Hebamme"), T.t("Kita")};
        if (hobby) title.setVisibility(View.GONE);
        else if (old == null && !pause) box.addView(Ui.choice(a, ideas, -1, i -> title.setText(ideas[i])), Ui.full(a, 6));
        show[0].run();
        int[] repeat = {old != null ? old.repeat : hobby ? 2 : 0};
        boolean[] loud = {old != null && old.loud};
        box.addView(Ui.text(a, T.t("Erinnern vorher, auch mehrmals"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(leads);
        box.addView(Ui.choice(a, new String[] {T.t("Benachrichtigung"), T.t("Wecker")}, loud[0] ? 1 : 0, i -> loud[0] = i == 1), Ui.full(a, 6));
        often.addView(Ui.choice(a, Alarm.REPEATS, repeat[0], i -> repeat[0] = i));
        box.addView(often, Ui.full(a, 12));
        box.addView(note, Ui.full(a, 8));

        LinearLayout state = Ui.row(a), by = Ui.row(a), more = Ui.column(a);
        TextView on = Ui.button(a, T.t("Findet statt"), false, null), off = Ui.button(a, T.t("Abgesagt"), false, null);
        state.addView(on, Ui.share(a, 0));
        state.addView(off, Ui.share(a, 8));
        // Absagen kann man erst, was schon eingetragen ist.
        if (old != null) box.addView(state, Ui.full(a, 12));
        more.addView(Ui.text(a, T.t("Abgesagt durch"), 14, Ui.DIM));
        TextView[] choice = new TextView[Appointment.BY.length];
        String[] label = {"", T.t("Praxis"), T.t("Uns"), T.t("Andere")};
        Runnable showState = () -> {
            Ui.select(on, cancelled[0] == 0);
            Ui.select(off, cancelled[0] != 0);
            more.setVisibility(cancelled[0] == 0 ? View.GONE : View.VISIBLE);
            for (int i = 1; i < choice.length; i++) Ui.select(choice[i], cancelled[0] == i);
        };
        for (int i = 1; i < choice.length; i++) {
            int k = i;
            choice[i] = Ui.button(a, label[i], false, v -> {
                cancelled[0] = k;
                showState.run();
            });
            choice[i].setPadding(0, 0, 0, 0);
            by.addView(choice[i], Ui.share(a, i == 1 ? 0 : 6));
        }
        more.addView(by, Ui.full(a, 6));
        more.addView(who, Ui.full(a, 6));
        box.addView(more, Ui.full(a, 12));
        on.setOnClickListener(v -> {
            cancelled[0] = 0;
            showState.run();
        });
        off.setOnClickListener(v -> {
            if (cancelled[0] == 0) cancelled[0] = 1;
            showState.run();
        });
        showState.run();

        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(hobby ? name : T.t("Termin")).setView(s)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            a.store.appointments.remove(old);
            a.changed();
        });
        AlertDialog dialog = b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> parts = new ArrayList<>(chosen);
            String other = title.getText().toString().trim();
            if (!other.isEmpty()) parts.add(other);
            String text = Visit.title(parts);
            if (text.isEmpty()) {
                a.toast(T.t("Bitte wähle oder schreib, wofür der Termin ist."));
                return;
            }
            Appointment t = old == null ? new Appointment() : old;
            t.title = text;
            t.at = at[0];
            t.note = note.getText().toString().trim();
            t.cancelled = cancelled[0];
            Alarm.leads(t, remind);
            t.loud = loud[0];
            t.repeat = chosen.isEmpty() ? repeat[0] : 0;
            t.who = cancelled[0] == 0 ? "" : who.getText().toString().trim();
            if (old == null) a.store.appointments.add(t);
            dialog.dismiss();
            a.changed();
            if (!remind.isEmpty() && t.loud) a.askAlarm();
            else if (!remind.isEmpty()) a.askNotifications();
        });
    }

    /** Übliche Zeiten zum An- und Abwählen, darunter eine eigene. Ohne Auswahl gibt es keine Erinnerung. */
    private void showLeads(LinearLayout box, java.util.TreeSet<Integer> remind, long[] at) {
        box.removeAllViews();
        java.util.TreeSet<Integer> offer = new java.util.TreeSet<>(java.util.Arrays.asList(0, 30, 120, 1440, 3 * 1440, 7 * 1440));
        offer.addAll(remind);
        LinearLayout row = null;
        for (int m : offer) {
            if (row == null || row.getChildCount() == 3) {
                row = Ui.row(a);
                box.addView(row, Ui.full(a, 6));
            }
            TextView b = Ui.button(a, Alarm.name(m, at[0], a.zone), false, v -> {
                if (!remind.remove(m)) {
                    if (remind.size() == Alarm.MOST) {
                        a.toast(T.t("Mehr als {0} Erinnerungen gehen nicht.", Alarm.MOST));
                        return;
                    }
                    remind.add(m);
                }
                showLeads(box, remind, at);
            });
            b.setTextSize(13);
            b.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
            Ui.select(b, remind.contains(m));
            row.addView(b, Ui.share(a, row.getChildCount() == 0 ? 0 : 6));
        }
        while (row.getChildCount() < 3) row.addView(new View(a), Ui.share(a, 6));
        box.addView(Ui.button(a, T.t("Eigene Zeit"), false, v -> ownLead(at[0], m -> {
            if (remind.size() < Alarm.MOST) remind.add(m);
            showLeads(box, remind, at);
        })), Ui.full(a, 6));
        if (remind.isEmpty()) box.addView(Ui.text(a, T.t("Keine Erinnerung gewählt."), 13, Ui.DIM), Ui.full(a, 6));
    }

    /** Fragt, wie lange vor dem Termin um start erinnert wird, bei Tagen auch die Uhrzeit. */
    private void ownLead(long start, java.util.function.IntConsumer done) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), 0);
        EditText number = field("Anzahl", "2");
        number.setInputType(InputType.TYPE_CLASS_NUMBER);
        number.setSelectAllOnFocus(true);
        java.time.LocalTime begin = Instant.ofEpochMilli(start).atZone(a.zone).toLocalTime();
        int[] unit = {2}, clock = {begin.getHour() * 60 + begin.getMinute()};
        TextView time = Ui.button(a, T.t("Um {0} Uhr", Ui.clockOf(clock[0])), false, null);
        time.setOnClickListener(v -> new android.app.TimePickerDialog(a, (w, h, m) -> {
            clock[0] = h * 60 + m;
            time.setText(T.t("Um {0} Uhr", Ui.clockOf(clock[0])));
        }, clock[0] / 60, clock[0] % 60, true).show());
        box.addView(number);
        box.addView(Ui.choice(a, new String[] {T.t("Minuten"), T.t("Stunden"), T.t("Tage")}, 2, i -> {
            unit[0] = i;
            time.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        }), Ui.full(a, 8));
        box.addView(time, Ui.full(a, 8));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(T.t("Wie lange vorher?")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = number.getText().toString().trim();
            long n = s.matches("\\d{1,5}") ? Long.parseLong(s) : 0;
            long m = unit[0] == 0 ? n : unit[0] == 1 ? n * 60 : n * 1440 + begin.getHour() * 60 + begin.getMinute() - clock[0];
            if (n < 1 || m > Alarm.LONGEST) {
                a.toast(T.t("Bitte trage eine Zahl ein, höchstens 60 Tage."));
                return;
            }
            d.dismiss();
            done.accept((int) m);
        });
    }

    private void setAlarm() {
        java.time.LocalTime t = java.time.LocalTime.now(a.zone).plusHours(1);
        new android.app.TimePickerDialog(a, (w, h, m) -> {
            java.time.ZonedDateTime d = LocalDate.now(a.zone).atTime(h, m).atZone(a.zone);
            if (d.toInstant().toEpochMilli() <= System.currentTimeMillis()) d = d.plusDays(1);
            long at = d.toInstant().toEpochMilli();
            Reminders.add(a, new Alarm(at, T.t("Wecker"), T.t("Gestellt für {0} Uhr", Ui.clock(at)), true, ""));
            a.changed();
            a.askAlarm();
            a.toast(T.t("Klingelt in {0}", Ui.span(at - System.currentTimeMillis())));
        }, t.getHour(), t.getMinute(), true).show();
    }

    EditText field(String hint, String value) {
        EditText e = new EditText(a);
        e.setHint(T.t(hint));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(value);
        return e;
    }

    void browse(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            a.toast(T.t("Kein Browser gefunden"));
        }
    }
}
