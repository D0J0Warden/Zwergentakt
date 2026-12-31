package app.zwergentakt;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tagebuch: schnell eintragen und alles nach Tagen lesen. */
final class DiaryPage {
    private final MainActivity a;
    private boolean onlyNotes;
    private static final int FIRST = 60, STEP = 60;
    private int shown = FIRST;
    /** Der ganze Verlauf ist aufgeklappt. Er wächst beim Rollen nach, denn alles auf einmal wären nach Jahren viele tausend Zeilen. */
    private LinearLayout grows;
    private List<Object> list;
    private LocalDate day;

    DiaryPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.head(a, T.t("Tagebuch"), 26));
        String today = summary();
        page.addView(Ui.text(a, today.isEmpty() ? T.t("Mahlzeiten, Windeln, Gesundheit und Notizen") : T.t("Heute: {0}", today), 15, Ui.DIM), Ui.full(a, 4));
        LinearLayout line = null;
        for (String name : a.store.diary()) {
            if (!Arrays.asList(Menus.DIARY).contains(name) || !a.fits(name) || !a.store.enters(name)) continue;
            boolean left = line == null || line.getChildCount() == 2;
            if (left) {
                int gap = line == null ? 14 : 8;
                line = Ui.row(a);
                page.addView(line, Ui.full(a, gap));
            }
            line.addView(a.edit.on() ? a.edit.remove(name, T.t(label(name, a.store)), false) : quick(name), Ui.share(a, left ? 0 : 8));
        }
        if (a.store.can(Rights.TILE)) for (Thing t : Tile.all(a.store.things)) {
            boolean left = line == null || line.getChildCount() == 2;
            if (left) {
                line = Ui.row(a);
                page.addView(line, Ui.full(a, 8));
            }
            line.addView(a.edit.on() ? a.edit.own(t) : a.tiles.button(t), Ui.share(a, left ? 0 : 8));
        }
        a.edit.bar(page, 1);
        if (a.store.simple && !a.edit.on()) page.addView(Ui.text(a, T.t("Ein Tipp trägt sofort ein. Lange drücken öffnet die genauen Angaben."), 14, Ui.DIM), Ui.full(a, 8));
        a.logged(page);
        LinearLayout row = Ui.row(a);
        if (a.store.enters("Mehr eintragen")) row.addView(Ui.button(a, T.t("Mehr eintragen"), false, v -> menu()), Ui.share(a, 0));
        if (a.store.tracks(Track.SLEEP) && a.store.can(Rights.SLEEP)) row.addView(Ui.button(a, T.t("Schlaf nachtragen"), false, v -> a.open(MainActivity.CATCH_UP)), Ui.share(a, row.getChildCount() == 0 ? 0 : 8));
        page.addView(row, Ui.full(a, 8));

        LinearLayout filter = Ui.row(a);
        TextView all = Ui.button(a, T.t("Alles"), false, v -> only(false)), notes = Ui.button(a, T.t("Notizen und Gesundheit"), false, v -> only(true));
        Ui.select(all, !onlyNotes);
        Ui.select(notes, onlyNotes);
        filter.addView(all, Ui.share(a, 0));
        LinearLayout.LayoutParams wide = Ui.share(a, 8);
        wide.weight = 2;
        filter.addView(notes, wide);
        page.addView(filter, Ui.full(a, 24));
        feed(page);
    }

    /** Beschriftung eines Knopfs, die vom Alter und von „Nur ein Tipp“ abhängt. */
    static String label(String name, Store store) {
        return name.equals("Krankheit") ? "Krankheit, Fieber" : name.equals("Flasche") && store.simple ? "Trinken" : name.equals("Beikost") && (store.simple || store.months() >= 12) ? "Essen" : name;
    }

    /** Ein Eintrag oder eine Seite aus dem Reiter Orga. */
    private TextView quick(String name) {
        String words = T.t(label(name, a.store));
        int type = Arrays.asList(Event.NAMES).indexOf(name);
        TextView b;
        if (type < 0) {
            b = Ui.button(a, Look.mark(name) + words, false, v -> a.open(page(name)));
            b.setMinHeight(Ui.dp(a, 56));
            b.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
        } else {
            boolean tap = type == Event.BOTTLE || type == Event.NURSING || type == Event.DIAPER || type == Event.FOOD;
            b = a.quickButton(Look.mark(name) + words, type, () -> {
                if (a.store.simple && tap) a.logged(Quick.plain(a.store, type));
                else edit(type, null);
            });
        }
        b.setContentDescription(words);
        return b;
    }

    private static int page(String name) {
        switch (name) {
            case "Weinen":
                return MainActivity.CALM;
            case "Abpumpen":
                return MainActivity.PUMP;
            case "Töpfchen":
                return MainActivity.POTTY;
            case "Wörter und Sprüche":
                return MainActivity.WORDS;
            case "Hobbys":
                return MainActivity.HOBBIES;
            case "Hausaufgaben und Arbeiten":
                return MainActivity.TASKS;
            case "Medienzeit":
                return MainActivity.MEDIA;
            default:
                return MainActivity.MONEY;
        }
    }

    private void only(boolean notes) {
        onlyNotes = notes;
        a.render();
    }

    private void feed(LinearLayout page) {
        List<Object> list = new ArrayList<>();
        if (!onlyNotes) list.addAll(a.store.seenSleeps());
        for (Event e : a.store.seenEvents()) {
            if (Done.is(e)) continue;
            if (!onlyNotes || e.type != Event.BOTTLE && e.type != Event.NURSING && e.type != Event.DIAPER && e.type != Event.FOOD) list.add(e);
        }
        done(list);
        list.sort((x, y) -> Long.compare(at(y), at(x)));
        this.list = list;
        day = null;
        boolean all = prefs().getBoolean("all", false);
        if (all && list.size() > FIRST) page.addView(Ui.button(a, T.t("Weniger anzeigen"), false, v -> all(false)), Ui.full(a, 12));
        LinearLayout box = Ui.column(a);
        page.addView(box);
        int end = Math.min(all ? shown : FIRST, list.size());
        entries(box, 0, end);
        grows = all && end < list.size() ? box : null;
        if (list.isEmpty()) page.addView(Ui.text(a, T.t("Hier erscheinen deine Einträge."), 15, Ui.DIM), Ui.full(a, 16));
        else if (list.size() > FIRST) page.addView(Ui.button(a, all ? T.t("Weniger anzeigen") : T.t("Ältere anzeigen"), false, v -> all(!all)), Ui.full(a, 12));
    }

    private void entries(LinearLayout box, int from, int to) {
        for (int i = from; i < to; i++) {
            Object x = list.get(i);
            LocalDate d = Instant.ofEpochMilli(at(x)).atZone(a.zone).toLocalDate();
            if (!d.equals(day)) {
                day = d;
                box.addView(Ui.title(a, d.equals(LocalDate.now(a.zone)) ? T.t("Heute, {0}", Ui.day(d)) : d.format(MainActivity.DAY)));
            }
            box.addView(x instanceof Event ? row((Event) x) : a.sleepRow((SleepMath.Sleep) x), Ui.full(a, 6));
        }
    }

    private android.content.SharedPreferences prefs() {
        return a.getSharedPreferences("diary", android.content.Context.MODE_PRIVATE);
    }

    /** Auf- oder zugeklappt bleibt es, bis jemand es ändert, auch nach dem Schließen der App. */
    private void all(boolean on) {
        prefs().edit().putBoolean("all", on).apply();
        shown = FIRST + (on ? STEP : 0);
        a.render();
    }

    /** Beim Rollen: left = so viele Pixel liegen noch unter dem Bildschirm. */
    void rolled(int left, int height) {
        if (a.tab != MainActivity.DIARY || grows == null || left > 2 * height) return;
        int to = Math.min(list.size(), Math.max(shown, FIRST) + STEP);
        entries(grows, Math.min(shown, list.size()), to);
        shown = to;
        if (to == list.size()) grows = null;
    }

    /** Wer neu ins Tagebuch kommt, beginnt oben. */
    void fresh() {
        shown = FIRST;
    }

    private static long at(Object x) {
        return x instanceof Event ? ((Event) x).at : ((SleepMath.Sleep) x).start;
    }

    private LinearLayout row(Event e) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        Look.lead(row, Look.badge(a, e));
        LinearLayout text = Ui.column(a);
        text.addView(Ui.text(a, (e.type == Event.SICK || Done.untimed(e) ? "" : Ui.clock(e.at) + "  ") + e.name() + (e.type == Event.SICK ? ", " + SickForm.span(e, a.zone) : ""), 16, e.type == Event.SICK ? Ui.ACCENT : Ui.TEXT));
        String detail = e.detail();
        if (!e.by.isEmpty()) detail += (detail.isEmpty() ? "" : ", ") + T.t("von {0}", e.by);
        if (!detail.isEmpty()) text.addView(Ui.text(a, detail, 15, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        File voice = Media.voice(a, a.store.id, e), photo = Media.photo(a, a.store.id, e);
        if (Media.has(voice)) row.addView(play(a, voice, e.text.equals(Voice.NAME), a.store.can(Rights.area(e)) ? s -> {
            // Ein Abgleich kann die Einträge inzwischen ersetzt haben.
            for (Event x : a.store.events) if (x.id.equals(e.id)) x.text = s;
            a.changed();
        } : null));
        if (Media.has(photo)) row.addView(PhotoField.image(a, photo, 52, () -> PhotoField.show(a, photo)), new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
        row.setOnClickListener(v -> edit(e.type, e));
        return row;
    }

    /** Beschreibt das Symbol, der Guide sucht danach. */
    static final String WRITE = "Als Text aufschreiben";

    /**
     * Abspielen und, solange noch kein Text dabei steht, ein Knopf zum Aufschreiben.
     * @param keep bekommt den Text, null = nur zeigen
     */
    static View play(MainActivity a, File f, boolean bare, java.util.function.Consumer<String> keep) {
        if (!bare || !Voice.reads(a)) return play(a, f);
        LinearLayout row = Ui.row(a);
        row.addView(play(a, f));
        LinearLayout.LayoutParams p = SendForm.size(a);
        p.setMarginStart(Ui.dp(a, 6));
        row.addView(new Mic(a, 44, WRITE, () -> Voice.read(a, f, keep)), p);
        return row;
    }

    /** Ein Knopf, der die Aufnahme abspielt und wieder stoppt. */
    private static TextView play(MainActivity a, File f) {
        TextView b = Ui.button(a, T.t("Abspielen"), false, null);
        b.setOnClickListener(v -> Voice.play(f, () -> b.setText(Voice.playing(f) ? T.t("Stopp") : T.t("Abspielen"))));
        return b;
    }

    /** Was heute zusammenkam, zum Beispiel für die Hebamme oder den Kinderarzt. */
    String summary() {
        long start = LocalDate.now(a.zone).atStartOfDay(a.zone).toInstant().toEpochMilli();
        int[] n = new int[Event.NAMES.length];
        double ml = 0;
        for (Event e : a.store.seenEvents()) {
            if (e.at < start) continue;
            n[e.type]++;
            if (e.type == Event.BOTTLE) ml += e.value;
        }
        List<String> out = new ArrayList<>();
        if (n[Event.BOTTLE] > 0) out.add(Event.bottles(n[Event.BOTTLE], ml));
        if (n[Event.NURSING] > 0) out.add(T.t("{0} Mal gestillt", n[Event.NURSING]));
        if (n[Event.FOOD] > 0) out.add(T.t("{0} Mal Beikost", n[Event.FOOD]));
        if (n[Event.DIAPER] > 0) out.add(n[Event.DIAPER] == 1 ? T.t("1 Windel") : T.t("{0} Windeln", n[Event.DIAPER]));
        return String.join(" · ", out);
    }

    void menu() {
        // Alles, was festgehalten wird, unabhängig vom Alter.
        List<Integer> kinds = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < Event.NAMES.length + 3; i++) {
            String name = i < Event.NAMES.length ? Event.NAMES[i] : i == Event.NAMES.length ? "Abgepumpt" : i == Event.NAMES.length + 1 ? Voice.NAME : Calm.NAME;
            String item = name.equals("Abgepumpt") ? "Abpumpen" : name.equals(Voice.NAME) ? "Notiz" : name;
            if (!a.tracked(name.equals("Abgepumpt") ? item : name) || !a.store.enters(item)) continue;
            kinds.add(i);
            names.add(name);
        }
        // Eigene Kacheln heißen, wie die Familie sie nennt, und werden nicht übersetzt.
        List<Thing> tiles = a.store.can(Rights.TILE) ? Tile.all(a.store.things) : new ArrayList<>();
        List<String> items = new ArrayList<>(Arrays.asList(T.all(names.toArray(new String[0]))));
        for (Thing t : tiles) items.add(t.title);
        boolean more = a.store.can(Rights.TILE);
        if (more) items.add(T.t("Neue Kachel"));
        new Popup(a).setTitle(T.t("Was möchtest du eintragen?")).setItems(items.toArray(new String[0]), (d, at) -> {
            if (more && at == items.size() - 1) {
                a.tiles.form(null);
                return;
            }
            if (at >= kinds.size()) {
                a.tiles.tap(tiles.get(at - kinds.size()));
                return;
            }
            int i = kinds.get(at);
            if (i == Event.NAMES.length) a.openMilk();
            else if (i == Event.NAMES.length + 1) a.speak();
            else if (i > Event.NAMES.length) CalmPage.edit(a, null);
            else edit(i, null);
        }).show();
    }

    private Event last(int type) {
        for (int i = a.store.events.size() - 1; i >= 0; i--) if (a.store.events.get(i).type == type) return a.store.events.get(i);
        return null;
    }

    /** Zeit ändern oder aus dem Tagebuch nehmen. Das Häkchen in der Liste bleibt. */
    private void done(Event e) {
        LinearLayout box = a.life.form();
        long[] at = {e.at};
        boolean[] set = {!Done.untimed(e)};
        TextView time = Ui.button(a, set[0] ? T.t("Zeit: {0}", a.stamp(at[0])) : T.t("Uhrzeit ergänzen"), false, null);
        time.setOnClickListener(v -> a.pickTime(at[0], x -> {
            at[0] = x;
            set[0] = true;
            time.setText(T.t("Zeit: {0}", a.stamp(x)));
        }));
        box.addView(time, Ui.full(a, 6));
        a.life.hint(box, T.t("Löschen entfernt nur den Eintrag im Tagebuch, das Häkchen bleibt."));
        AlertDialog d = a.life.show(e.name(), box, () -> {}, () -> done(e, 0));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (at[0] > System.currentTimeMillis() + SleepMath.MIN) {
                a.toast(T.t("Die Zeit liegt in der Zukunft."));
                return;
            }
            d.dismiss();
            if (set[0]) done(e, at[0]);
        });
    }

    /** Aufgaben gehören der Familie, To-dos dem Kind. */
    private void done(Event e, long at) {
        Store s = Done.job(e) ? a.team.home() : a.store;
        Done.change(s.events, e, at);
        a.changed(s);
    }

    /** Erledigtes von Kind und Familie, auch früheres ohne Uhrzeit. */
    private void done(List<Object> list) {
        if (onlyNotes || !a.store.doneLog) return;
        for (Store s : new Store[] {a.store, a.team.home()}) {
            for (Event e : s.seenEvents()) if (Done.is(e)) list.add(e);
            for (Event e : Done.old(s.things, s.events, a.zone)) if (s.sees(Rights.area(e))) list.add(e);
        }
    }

    /** old == null legt einen neuen Eintrag an. */
    void edit(int type, Event old) {
        if (type == Event.TOOTH) {
            a.open(MainActivity.TEETH);
            return;
        }
        if (old != null && Done.is(old)) {
            done(old);
            return;
        }
        if (old != null && Tile.is(old)) {
            a.tiles.edit(old, false);
            return;
        }
        if (old != null && Calm.is(old)) {
            CalmPage.edit(a, old);
            return;
        }
        if (type == Event.SICK) {
            SickForm.show(a, old == null ? a.store.sickNow() : old);
            return;
        }
        long now = System.currentTimeMillis();
        long[] t = {old == null ? now : old.at};
        Event before = old == null ? last(type) : null;
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);

        if (before != null && type != Event.NOTE && type != Event.MILESTONE) {
            long ago = now - before.at;
            box.addView(Ui.text(a, T.t("Zuletzt {0}{1}", ago < 2 * SleepMath.DAY ? T.t("vor {0}", Ui.span(ago)) : a.stamp(before.at), before.detail().isEmpty() ? "" : ": " + before.detail()), 14, Ui.DIM));
        }
        EditText number = null;
        if (Event.LIMITS[type] != null) {
            number = new EditText(a);
            number.setHint(type == Event.NURSING ? T.t("Minuten (optional)") : type == Event.BOTTLE ? T.t("Menge in ml (optional)") : T.t("in {0}", Event.UNITS[type]));
            number.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            // Auch das deutsche Komma zulassen.
            number.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789,."));
            if (old != null && old.value != 0) number.setText(Event.number(old.value));
            else if (type == Event.BOTTLE && before != null && before.value > 0) number.setText(Event.number(before.value));
            box.addView(number, Ui.full(a, 6));
            if (type == Event.TEMPERATURE) box.addView(Ui.text(a, fever(), 14, Ui.DIM), Ui.full(a, 8));
        }
        String[] picked = {old == null ? "" : old.text};
        EditText text = null;
        String[] choices = Event.CHOICES[type];
        if (choices != null) {
            List<TextView> buttons = new ArrayList<>();
            for (int i = 0; i < choices.length; i += 2) {
                LinearLayout row = Ui.row(a);
                for (int j = i; j < Math.min(i + 2, choices.length); j++) {
                    String c = choices[j];
                    TextView b = Ui.button(a, c, false, null);
                    Ui.select(b, c.equals(picked[0]));
                    b.setOnClickListener(v -> {
                        picked[0] = c;
                        for (TextView o : buttons) Ui.select(o, o == b);
                    });
                    buttons.add(b);
                    row.addView(b, Ui.share(a, j == i ? 0 : 8));
                }
                box.addView(row, Ui.full(a, 8));
            }
        } else {
            text = new EditText(a);
            text.setHint(type == Event.MEDICINE ? T.t("Name und Menge") : type == Event.FOOD ? T.t("Was gab es? (optional)") : type == Event.NOTE ? T.t("Was war heute?")
                    : type == Event.MILESTONE ? T.t("Zum Beispiel: erstes Lächeln") : T.t("Notiz (optional)"));
            text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            if (type == Event.NOTE) text.setMinLines(4);
            text.setText(old != null ? old.text : type == Event.MEDICINE && before != null ? before.text : "");
            box.addView(Speech.field(a, text, false), Ui.full(a, 6));
        }
        int[] fits = {old != null && type == Event.FOOD ? (int) old.value : 0};
        if (type == Event.FOOD) {
            box.addView(Ui.choice(a, new String[] {T.t("Vertragen"), T.t("Mag es nicht"), T.t("Reaktion")}, fits[0] - 1, i -> fits[0] = i + 1), Ui.full(a, 8));
        }
        int[] again = {old != null ? old.again : 0};
        boolean[] loud = {old != null && old.loud};
        if (type == Event.MEDICINE) {
            box.addView(Ui.text(a, T.t("Wieder erinnern nach Stunden. Nimm den Abstand, den die Praxis oder die Packungsbeilage nennt."), 14, Ui.DIM), Ui.full(a, 12));
            int[] hours = {0, 4, 6, 8, 12, 24};
            box.addView(Ui.choice(a, new String[] {T.t("Nie"), "4", "6", "8", "12", "24"}, index(hours, again[0]), i -> again[0] = hours[i]), Ui.full(a, 6));
            box.addView(Ui.choice(a, new String[] {T.t("Benachrichtigung"), T.t("Wecker")}, loud[0] ? 1 : 0, i -> loud[0] = i == 1), Ui.full(a, 8));
        }
        TextView time = Ui.button(a, "", false, null);
        Runnable show = () -> time.setText(T.t("Zeit: {0}", a.stamp(t[0])));
        show.run();
        time.setOnClickListener(v -> a.pickTime(t[0], x -> {
            t[0] = x;
            show.run();
        }));
        box.addView(time, Ui.full(a, 10));
        File voice = old == null ? null : Media.voice(a, a.store.id, old);
        if (voice != null && Media.has(voice)) box.addView(play(a, voice), Ui.full(a, 8));
        PhotoField photo = new PhotoField(a, old);
        box.addView(photo.view, Ui.full(a, 8));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(T.t(Event.NAMES[type])).setView(s)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            a.store.events.remove(old);
            a.changed();
        });
        AlertDialog dialog = b.show();
        EditText numberField = number, textField = text;
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Event e = new Event();
            e.type = type;
            e.at = t[0];
            e.again = again[0];
            e.loud = loud[0];
            e.text = textField == null ? picked[0] : textField.getText().toString().trim();
            if (type == Event.FOOD) e.value = fits[0];
            String problem = read(numberField, e);
            if (problem == null && e.at > now + SleepMath.MIN) problem = T.t("Die Zeit liegt in der Zukunft.");
            if (problem == null && e.text.isEmpty() && Event.LIMITS[type] == null && type != Event.DIAPER && type != Event.FOOD) {
                problem = T.t("Bitte schreib kurz etwas dazu.");
            }
            if (problem != null) {
                a.toast(problem);
                return;
            }
            if (old != null) {
                // Dieselbe Kennung, sonst wäre es für andere Handys ein neuer Eintrag.
                e.id = old.id;
                e.mod = old.mod;
                e.by = old.by;
            }
            a.store.events.remove(old);
            a.store.events.add(e);
            if (type == Event.TEMPERATURE) a.store.measured(e.value, e.at);
            if (e.again > 0 && e.loud) a.askAlarm();
            else if (e.again > 0) a.askNotifications();
            dialog.dismiss();
            a.changed();
            photo.save(e);
            a.render();
        });
    }

    static int index(int[] values, int v) {
        for (int i = 0; i < values.length; i++) if (values[i] == v) return i;
        return -1;
    }

    private static String read(EditText field, Event e) {
        if (field == null) return null;
        String s = field.getText().toString().trim().replace(',', '.');
        if (s.isEmpty()) return e.type == Event.NURSING || e.type == Event.BOTTLE ? null : T.t("Bitte trage eine Zahl ein.");
        double[] limit = Event.LIMITS[e.type];
        try {
            e.value = Double.parseDouble(s);
        } catch (NumberFormatException x) {
            return T.t("Das ist keine gültige Zahl.");
        }
        return e.value < limit[0] || e.value > limit[1]
                ? T.t("Bitte prüfe die Zahl, erwartet sind {0} bis {1} {2}.", Event.number(limit[0]), Event.number(limit[1]), Event.UNITS[e.type]) : null;
    }

    /**
     * Allgemeine Info beim Eintragen einer Temperatur. Sie steht bei jedem Wert und jedem Alter gleich da, die App bewertet nichts.
     * Grenzwerte aus der Infografik des Bundesinstituts für Öffentliche Gesundheit, siehe Guide.
     */
    static String fever() {
        return T.t("Allgemeine Info: Bei Babys bis etwa drei Monate sollte Fieber ab 38 Grad gleich ärztlich abgeklärt werden. Bei älteren Kindern spricht man ab 38,5 Grad von Fieber. Außerhalb der Sprechzeiten hilft die 116 117, im Notfall die 112.");
    }
}
