package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Chronometer;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.function.Consumer;

/** Seiten für den Familienalltag vom Baby bis zum Schulkind. Alle Einträge sind Things und gehören zum gemeinsamen Profil. */
final class LifePage {
    private static final String[] HABITS = {"Vitamin D", "Zähne putzen", "Baden", "Nägel schneiden", "Bauchlage", "An die frische Luft"};
    private static final String[] CHORES = {"Zimmer aufräumen", "Tisch decken", "Haustier füttern", "Schuhe wegräumen", "Zähne putzen ohne Erinnern"};
    static final String[] STEPS = {"🌞 Aufstehen", "🚽 Aufs Töpfchen", "👕 Anziehen", "🥣 Frühstücken", "🪥 Zähne putzen", "💇 Haare kämmen", "👟 Schuhe anziehen", "🎒 Rucksack nehmen", "🧼 Hände waschen", "🍽️ Essen",
            "🧸 Aufräumen", "🛁 Baden", "👚 Schlafanzug", "📖 Vorlesen", "😴 Schlafen"};
    private static final int[][] READY = {{0, 1, 2, 3, 4, 6}, {10, 11, 12, 4, 13, 14}};
    private static final String[] STICKERS = {"⭐", "🦄", "🐻", "🚀", "🌈", "🐱", "🌸", "🐸"};
    static final String[] OCCASIONS = {"Geburtstag", "Weihnachten", "Nikolaus", "Ostern", "Einschulung"};
    /** Vorschläge für eigene Zeilen der Notfallkarte, der erste nur in der vollständigen Fassung. */
    static final String[] FIELDS = {"Hilfsmittel, zum Beispiel Brille", "Das beruhigt mich", "Sprachen zu Hause", "Adresse", "Darf mich abholen"};
    static final String[] INFOS = {"Allergien und Unverträglichkeiten", "Erkrankungen", "Medikamente, die regelmäßig nötig sind", "Blutgruppe", "Krankenkasse und Versichertennummer", "Kinderarztpraxis mit Telefon", "Notfallkontakt 1 mit Telefon", "Notfallkontakt 2 mit Telefon"};
    private final MainActivity a;

    LifePage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        switch (tab) {
            case MainActivity.HABITS:
                habits(page);
                break;
            case MainActivity.PUMP:
                pump(page);
                break;
            case MainActivity.POTTY:
                potty(page);
                break;
            case MainActivity.CARDS:
                cards(page);
                break;
            case MainActivity.SAND:
                sand(page);
                break;
            case MainActivity.WORDS:
                words(page);
                break;
            case MainActivity.DAYCARE:
                daycare(page);
                break;
            case MainActivity.SCHOOL:
                school(page);
                break;
            case MainActivity.TASKS:
                tasks(page);
                break;
            case MainActivity.CHORES:
                chores(page);
                break;
            case MainActivity.MONEY:
                money(page);
                break;
            case MainActivity.MEDIA:
                media(page);
                break;
            case MainActivity.WISHES:
                wishes(page);
                break;
            default:
                emergency(page);
        }
    }

    // ---------------------------------------------------------------- Bausteine

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("kid", Context.MODE_PRIVATE);
    }

    private List<Thing> of(String kind) {
        return Life.of(a.store.things, kind);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    void head(LinearLayout page, String name, String text) {
        LinearLayout row = Ui.row(a);
        Look.lead(row, Look.badge(a, name, 48));
        row.addView(Ui.head(a, Beta.name(name), 26), Ui.share(a, 0));
        page.addView(row, Ui.full(a, 16));
        page.addView(Ui.text(a, text, 14, Ui.DIM), Ui.full(a, 6));
        Beta.note(a, page, name);
    }

    /** Steht ganz oben auf jeder Seite mit Ratschlägen. Bei Krankheit und Unfall fehlt der Hinweis mit Absicht, dort zählt nur schnelle Hilfe. */
    static void heart(MainActivity a, LinearLayout page) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        Look.lead(row, Look.circle(a, "❤️", Look.CORAL, 44));
        words.addView(Ui.head(a, T.t("Der beste Rat: Hör auf dein Herz"), 17));
        words.addView(Ui.text(a, T.t("Du kennst dein Kind am besten. Alles hier ist nur ein Hilfsmittel und kein Muss: Nimm mit, was zu euch passt, und lass den Rest liegen. Nur wenn es um Sicherheit und Gesundheit geht, beachte bitte die Hinweise und frag im Zweifel nach."), 14, Ui.DIM), Ui.full(a, 4));
        row.addView(words, Ui.share(a, 0));
        page.addView(row, Ui.full(a, 14));
    }

    void hint(LinearLayout page, String text) {
        page.addView(Ui.text(a, text, 14, Ui.DIM), Ui.full(a, 10));
    }

    /** Eine Zeile mit Text rechts; action == null lässt sie ruhen. */
    void line(LinearLayout page, String name, String below, String right, Runnable action) {
        line(page, null, name, below, right, action);
    }

    /** Dieselbe Zeile mit einem Bild davor, null = ohne. */
    void line(LinearLayout page, View badge, String name, String below, String right, Runnable action) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, badge == null ? 16 : 12), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        Look.lead(row, badge);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        text.addView(Ui.text(a, name, 16, Ui.TEXT));
        if (!below.isEmpty()) text.addView(Ui.text(a, below, 14, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        TextView r = Ui.text(a, right, 16, Ui.ACCENT);
        r.setPaddingRelative(Ui.dp(a, 10), 0, 0, 0);
        row.addView(r);
        if (action != null) row.setOnClickListener(v -> action.run());
        page.addView(row, Ui.full(a, 6));
    }

    /** Ein großer Knopf zum Abhaken. Lange drücken öffnet mehr. */
    void tick(LinearLayout page, String name, String below, boolean on, Runnable action, Runnable more) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 6), Ui.dp(a, 13));
        row.setBackground(Ui.box(a, on ? Ui.SURFACE : Ui.RAISED, Ui.ROUND));
        TextView mark = Ui.text(a, on ? "✓" : "○", 22, on ? Ui.ACCENT : Ui.DIM);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark, new LinearLayout.LayoutParams(Ui.dp(a, 36), LinearLayout.LayoutParams.WRAP_CONTENT));
        text.addView(Ui.text(a, name, 17, on ? Ui.DIM : Ui.TEXT));
        if (!below.isEmpty()) text.addView(Ui.text(a, below, 14, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        if (more != null) row.addView(Ui.icon(a, R.drawable.ic_more, T.t("{0} ändern", name), more), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 40)));
        row.setContentDescription(name + (on ? T.t(", erledigt") : T.t(", offen")));
        row.setOnClickListener(v -> action.run());
        Slide.row(row, on ? Ui.SURFACE : Ui.RAISED, null, action, on);
        page.addView(row, Ui.full(a, 8));
    }

    private void pair(LinearLayout page, String one, Runnable first, String two, Runnable second) {
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, one, false, v -> first.run()), Ui.share(a, 0));
        row.addView(Ui.button(a, two, false, v -> second.run()), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 8));
    }

    Thing make(String kind, String title) {
        Thing t = new Thing();
        t.kind = kind;
        t.title = title;
        return t;
    }

    private void add(Thing t) {
        a.store.things.add(t);
        a.changed();
    }

    /** Fragt vor dem Löschen, denn es verschwindet auch auf den anderen Handys. */
    void remove(Thing t, String name) {
        new Popup(a).setTitle(T.t("{0} löschen?", name)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
            a.store.things.removeIf(x -> x.id.equals(t.id));
            a.changed();
        }).show();
    }

    LinearLayout form() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    AlertDialog show(String title, LinearLayout box, Runnable save, Runnable delete) {
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(title).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> save.run());
        if (delete != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> delete.run());
        AlertDialog d = b.create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.show();
        Popup.fit(d);
        return d;
    }

    EditText lines(String hint, String text) {
        EditText e = a.field(hint, text);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setMinLines(3);
        e.setGravity(Gravity.TOP);
        // Am Computer verliert ein einzeiliges Feld die Umbrüche, deshalb noch einmal.
        e.setText(text);
        return e;
    }

    /** Der Name eines Eintrags. Neue dürfen mehrere auf einmal sein, je Zeile einer. */
    EditText names(LinearLayout box, String hint, Thing old, String text) {
        if (old != null) {
            EditText e = a.field(hint, text);
            box.addView(Speech.field(a, e, false));
            return e;
        }
        EditText e = lines(hint, text);
        e.setMinLines(1);
        box.addView(Speech.field(a, e, true));
        hint(box, Speech.here(a) ? T.t("Mehrere auf einmal: je Zeile eine Sache. Beim Sprechen trennt die App von selbst.") : T.t("Mehrere auf einmal: je Zeile eine Sache."));
        return e;
    }

    static String get(EditText e) {
        return e.getText().toString().trim();
    }

    /** Vorschläge, die es noch nicht gibt, und ein eigener Name. */
    void suggest(LinearLayout page, String[] ideas, List<Thing> have, Consumer<String> pick, Runnable own) {
        List<String> names = new ArrayList<>(Arrays.asList(ideas));
        for (Thing t : have) names.remove(t.title);
        page.addView(Ui.title(a, T.t("Hinzufügen")));
        LinearLayout row = null;
        for (int i = 0; i <= names.size(); i++) {
            boolean last = i == names.size();
            String name = last ? "" : names.get(i);
            if (i % 2 == 0) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, i == 0 ? 0 : 8));
            }
            row.addView(Ui.button(a, last ? T.t("Eigenes") : T.t(name), false, v -> {
                if (last) own.run();
                else pick.accept(name);
            }), Ui.share(a, i % 2 == 0 ? 0 : 8));
        }
    }

    String day(long epochDay) {
        long d = epochDay - today();
        return d == 0 ? T.t("Heute") : d == 1 ? T.t("Morgen") : d == -1 ? T.t("Gestern") : LocalDate.ofEpochDay(epochDay).format(T.date("EE d.M."));
    }

    /** Mit Jahr und ohne „heute“, für alles, was jemand später liest. */
    static String date(long epochDay) {
        return LocalDate.ofEpochDay(epochDay).format(T.date("d.M.yyyy"));
    }

    // ---------------------------------------------------------------- To-dos

    /** Heute noch offen, für die Startseite. */
    List<Thing> openHabits() {
        List<Thing> l = of(Thing.HABIT);
        l.removeIf(t -> !Life.due(t, today()));
        return l;
    }

    void toggle(Thing t) {
        if (t.kind.equals(Thing.HABIT)) Done.check(t, a.store.events, a.store.doneLog, System.currentTimeMillis(), a.zone);
        else Life.toggle(t, today());
        a.changed();
    }

    private void habits(LinearLayout page) {
        head(page, "To-do-Liste", T.t("Täglich, an festen Wochentagen, mehrmals pro Woche oder einmalig. Was heute dran ist, steht auch auf der Seite Heute."));
        List<Thing> list = of(Thing.HABIT), now = new ArrayList<>(), later = new ArrayList<>(), done = new ArrayList<>();
        for (Thing t : list) (Life.ticked(t, today()) ? done : Life.due(t, today()) ? now : later).add(t);
        todos(page, T.t("Heute dran"), now);
        todos(page, T.t("Später dran"), later);
        todos(page, T.t("Erledigt"), done);
        suggest(page, Edition.medical ? HABITS : java.util.Arrays.copyOfRange(HABITS, 1, HABITS.length), list, s -> {
            Thing t = make(Thing.HABIT, s);
            // Nicht alles muss jeden Tag sein, der Rhythmus lässt sich gleich ändern.
            if (s.equals("Baden")) Life.rhythm(t, Life.PER_WEEK, 2);
            if (s.equals("Nägel schneiden")) Life.rhythm(t, Life.PER_WEEK, 1);
            add(t);
        }, () -> habit(null));
        hint(page, T.t("Tippe auf die drei Punkte, um Rhythmus und Erinnerung zu ändern."));
        page.addView(Ui.text(a, T.t("Erledigte To-dos und Aufgaben im Tagebuch"), 16, Ui.TEXT), Ui.full(a, 18));
        diary(page);
        if (Edition.medical) hint(page, T.t("Ob und wie viel Vitamin D dein Kind braucht, sagt dir die Kinderarztpraxis."));
    }

    /** Der Schalter steht auch in den Einstellungen. */
    void diary(LinearLayout page) {
        page.addView(Ui.choice(a, new String[] {T.t("Aus"), T.t("An")}, a.store.doneLog ? 1 : 0, i -> {
            a.store.doneLog = i == 1;
            a.changed();
        }), Ui.full(a, 6));
        hint(page, T.t("Was du abhakst, steht mit Uhrzeit im Tagebuch, auch Aufgaben der Familie. Früher Abgehaktes steht dort ohne Uhrzeit. Gilt nur für dieses Handy."));
    }

    private void todos(LinearLayout page, String title, List<Thing> list) {
        if (list.isEmpty()) return;
        page.addView(Ui.title(a, title));
        for (Thing t : list) {
            int n = Life.rhythm(t) == Life.DAILY ? Life.streak(t, today()) : 0;
            List<String> below = new ArrayList<>();
            below.add(rhythm(t));
            if (n > 1) below.add(T.t("{0} Tage in Folge", n));
            if (!Life.times(t).isEmpty()) below.add(T.t("Erinnerung um {0} Uhr", clocks(t)));
            tick(page, T.t(t.title), String.join(", ", below), Life.ticked(t, today()), () -> toggle(t), () -> habit(t));
        }
    }

    /** Der Rhythmus in Worten. */
    String rhythm(Thing t) {
        switch (Life.rhythm(t)) {
            case Life.WEEKDAYS:
                List<String> l = new ArrayList<>();
                for (int d = 0; d < 7; d++) if ((Life.weekdays(t) >> d & 1) == 1) l.add(shortDay(d));
                return String.join(", ", l);
            case Life.PER_WEEK:
                return T.t("{0}-mal pro Woche, {1} geschafft", Life.perWeek(t), Life.inWeek(t, today()));
            case Life.ONCE:
                return t.at == 0 ? T.t("Einmalig") : T.t("Einmalig, ab {0}", day(t.at));
            default:
                return T.t("Täglich");
        }
    }

    static String shortDay(int d) {
        return java.time.DayOfWeek.of(d + 1).getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, T.locale());
    }

    /** Sieben Knöpfe für die Wochentage, Montag = Bit 0. Nach einem Tipp zeichnet done die Zeile neu. */
    LinearLayout week(int bits, java.util.function.IntConsumer done) {
        LinearLayout row = Ui.row(a);
        for (int d = 0; d < 7; d++) {
            int bit = 1 << d;
            boolean on = (bits & bit) != 0;
            TextView b = Ui.button(a, shortDay(d), on, v -> done.accept(bits ^ bit));
            b.setPadding(0, 0, 0, 0);
            b.setTextSize(13);
            b.setMaxLines(1);
            b.setMinHeight(Ui.dp(a, 48));
            b.setSelected(on);
            row.addView(b, Ui.share(a, d == 0 ? 0 : 4));
        }
        return row;
    }

    private static String clocks(Thing t) {
        List<String> l = new ArrayList<>();
        for (int m : Life.times(t)) l.add(Ui.clockOf(m));
        return String.join(", ", l);
    }

    /** Die Auswahl „Wie oft?“ in Formularen, für To-dos und Aufgaben der Familie. */
    final class Rhythm {
        private final int[] kind, week, often;
        private final long[] from;

        Rhythm(LinearLayout box, Thing old) {
            kind = new int[] {old == null ? Life.DAILY : Life.rhythm(old)};
            week = new int[] {old == null || kind[0] != Life.WEEKDAYS ? 0 : Life.weekdays(old)};
            often = new int[] {kind[0] == Life.PER_WEEK ? Life.perWeek(old) : 2};
            from = new long[] {kind[0] == Life.ONCE ? old.at : 0};
            LinearLayout detail = Ui.column(a);
            box.addView(Ui.text(a, T.t("Wie oft?"), 14, Ui.DIM), Ui.full(a, 12));
            Runnable[] rhythm = new Runnable[1];
            rhythm[0] = () -> {
                detail.removeAllViews();
                if (kind[0] == Life.WEEKDAYS) {
                    detail.addView(week(week[0], bits -> {
                        week[0] = bits;
                        rhythm[0].run();
                    }), Ui.full(a, 6));
                } else if (kind[0] == Life.PER_WEEK) {
                    detail.addView(Ui.choice(a, new String[] {"1", "2", "3", "4", "5", "6"}, often[0] - 1, i -> often[0] = i + 1), Ui.full(a, 6));
                    hint(detail, T.t("Mal pro Woche, von Montag bis Sonntag. Die App verteilt sie und erinnert, wenn es wieder dran ist."));
                } else if (kind[0] == Life.ONCE) {
                    detail.addView(Ui.button(a, from[0] == 0 ? T.t("Ab sofort, Tag wählen") : T.t("Ab {0}", day(from[0])), false, v -> a.pickDay(from[0] == 0 ? today() : from[0], System.currentTimeMillis() + 730 * SleepMath.DAY, d -> {
                        from[0] = d;
                        rhythm[0].run();
                    }, null)), Ui.full(a, 6));
                }
            };
            box.addView(Ui.grid(a, new String[] {T.t("Täglich"), T.t("Wochentage"), T.t("Pro Woche"), T.t("Einmalig")}, kind[0], i -> {
                kind[0] = i;
                // Ohne einen Tag wäre es wieder täglich.
                if (i == Life.WEEKDAYS && week[0] == 0) week[0] = 1 << (LocalDate.now(a.zone).getDayOfWeek().getValue() - 1);
                rhythm[0].run();
            }), Ui.full(a, 6));
            box.addView(detail);
            rhythm[0].run();
        }

        void save(Thing t) {
            Life.rhythm(t, kind[0], kind[0] == Life.WEEKDAYS ? week[0] : kind[0] == Life.PER_WEEK ? often[0] : kind[0] == Life.ONCE ? from[0] : 0);
        }
    }

    private void habit(Thing old) {
        habit(old, "");
    }

    void habit(Thing old, String text) {
        java.util.TreeSet<Integer> times = new java.util.TreeSet<>();
        if (old != null) times.addAll(Life.times(old));
        LinearLayout box = form(), list = Ui.column(a);
        EditText name = names(box, T.t("Was ist zu tun?"), old, old == null ? text : T.t(old.title));
        Rhythm often = new Rhythm(box, old);
        box.addView(Ui.text(a, T.t("Erinnern, wenn es noch offen ist"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(list);
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            list.removeAllViews();
            for (int m : times) {
                LinearLayout row = Ui.row(a);
                row.addView(Ui.button(a, T.t("{0} Uhr", Ui.clockOf(m)), false, v -> clock(m, x -> {
                    times.remove(m);
                    times.add(x);
                    show[0].run();
                })), Ui.share(a, 0));
                TextView off = Ui.button(a, T.t("Entfernen"), false, v -> {
                    times.remove(m);
                    show[0].run();
                });
                off.setTextColor(Ui.DIM);
                off.setBackground(null);
                row.addView(off);
                list.addView(row, Ui.full(a, 6));
            }
            if (times.isEmpty()) {
                int[] hours = {8, 12, 18};
                list.addView(Ui.choice(a, new String[] {T.t("8 Uhr"), T.t("12 Uhr"), T.t("18 Uhr")}, -1, i -> {
                    times.add(hours[i] * 60);
                    show[0].run();
                }), Ui.full(a, 6));
            }
            if (times.size() < 5) list.addView(Ui.button(a, times.isEmpty() ? T.t("Eigene Uhrzeit") : T.t("Weitere Uhrzeit"), false, v -> clock(times.isEmpty() ? 18 * 60 : times.last(), x -> {
                times.add(x);
                show[0].run();
            })), Ui.full(a, 6));
        };
        show[0].run();
        show(T.t("To-do"), box, () -> {
            if (get(name).isEmpty()) return;
            for (String s : old == null ? Life.lines(get(name)) : Collections.singletonList(get(name))) {
                Thing t = old == null ? make(Thing.HABIT, "") : old;
                often.save(t);
                // Ein unveränderter Vorschlag bleibt übersetzbar.
                if (old == null || !s.equals(T.t(old.title))) t.title = s;
                Life.times(t, times);
                Life.put(a.store, t);
            }
            a.changed();
            if (!times.isEmpty()) a.askNotifications();
        }, old == null ? null : () -> remove(old, T.t(old.title)));
    }

    /** Fragt eine Uhrzeit in Minuten seit Mitternacht ab. */
    private void clock(int minutes, java.util.function.IntConsumer done) {
        new android.app.TimePickerDialog(a, (v, h, m) -> done.accept(h * 60 + m), minutes / 60, minutes % 60, true).show();
    }

    // ---------------------------------------------------------------- Abpumpen

    private void pump(LinearLayout page) {
        head(page, "Abpumpen", T.t("Stoppuhr starten, danach die Menge eintragen. Der Beutel liegt dann gleich im Vorrat."));
        String key = "pump" + a.store.id;
        long since = prefs(a).getLong(key, 0), now = System.currentTimeMillis();
        if (since > now || now - since > 3 * 60 * SleepMath.MIN) since = 0;
        if (since == 0) {
            page.addView(Ui.button(a, T.t("Abpumpen starten"), true, v -> {
                prefs(a).edit().putLong(key, System.currentTimeMillis()).apply();
                a.render();
            }), Ui.full(a, 16));
            page.addView(Ui.button(a, T.t("Menge ohne Stoppuhr eintragen"), false, v -> a.stock.editMilk(null, "")), Ui.full(a, 8));
        } else {
            Chronometer c = new Chronometer(a);
            c.setBase(SystemClock.elapsedRealtime() - (now - since));
            c.setTextSize(48);
            c.setTextColor(Ui.TEXT);
            c.setTypeface(Ui.HEAD);
            c.setGravity(Gravity.CENTER);
            c.start();
            page.addView(c, Ui.full(a, 16));
            page.addView(Ui.button(a, T.t("Fertig, Menge eintragen"), true, v -> {
                prefs(a).edit().remove(key).apply();
                a.render();
                a.stock.editMilk(null, "");
            }), Ui.full(a, 12));
            page.addView(Ui.button(a, T.t("Abbrechen"), false, v -> {
                prefs(a).edit().remove(key).apply();
                a.render();
            }), Ui.full(a, 8));
        }
        List<Stock> milk = new ArrayList<>();
        double sum = 0;
        for (Stock s : a.store.stock) {
            if (s.kind != Stock.MILK) continue;
            milk.add(0, s);
            if (Instant.ofEpochMilli(s.at).atZone(a.zone).toLocalDate().toEpochDay() == today()) sum += s.amount;
        }
        if (milk.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Heute abgepumpt: {0} ml", Event.number(sum))));
        for (Stock s : milk.subList(0, Math.min(7, milk.size()))) line(page, T.t("{0} ml", Event.number(s.amount)), "", a.stamp(s.at), null);
        page.addView(Ui.button(a, T.t("Zum Milchvorrat"), false, v -> a.stock.show(1)), Ui.full(a, 12));
    }

    // ---------------------------------------------------------------- Töpfchen

    private void potty(LinearLayout page) {
        head(page, "Töpfchen", T.t("Für jeden Erfolg gibt es einen Sticker. Daneben gehört dazu und kostet keinen."));
        LinearLayout row = Ui.row(a);
        String[] names = {"💧  " + T.t("Pipi"), "💩  " + T.t("Groß"), "👖  " + T.t("Daneben")};
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TextView b = Ui.button(a, names[i], false, v -> {
                Thing t = make(Thing.POTTY, "");
                t.state = k;
                t.at = System.currentTimeMillis();
                add(t);
            });
            b.setPadding(0, 0, 0, 0);
            b.setMinHeight(Ui.dp(a, 72));
            row.addView(b, Ui.share(a, i == 0 ? 0 : 8));
        }
        page.addView(row, Ui.full(a, 16));
        List<Thing> all = of(Thing.POTTY);
        all.sort((x, y) -> Long.compare(x.at, y.at));
        int good = 0, week = 0, missed = 0;
        long ago = System.currentTimeMillis() - 7 * SleepMath.DAY;
        for (Thing t : all) {
            if (t.at > ago && t.state == 2) missed++;
            if (t.state == 2) continue;
            if (t.at > ago) week++;
            good++;
        }
        // Eine volle Karte hat 20 Sticker, dann beginnt eine neue.
        int full = good / 20, on = good % 20;
        LinearLayout card = Ui.column(a);
        card.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        card.setBackground(Ui.box(a, Ui.SURFACE, 24));
        for (int i = 0; i < 20; i++) {
            if (i % 5 == 0) card.addView(Ui.row(a));
            TextView s = Ui.text(a, i < on ? STICKERS[(full + i) % STICKERS.length] : "·", 30, Ui.DIM);
            s.setGravity(Gravity.CENTER);
            s.setMinHeight(Ui.dp(a, 52));
            s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ((LinearLayout) card.getChildAt(i / 5)).addView(s, Ui.share(a, 0));
        }
        card.setContentDescription(T.t("Sticker: {0} von 20", on));
        page.addView(card, Ui.full(a, 16));
        hint(page, T.t("Letzte 7 Tage: geschafft {0}, daneben {1}. Volle Karten: {2}", week, missed, full));
        if (all.isEmpty()) return;
        Thing last = all.get(all.size() - 1);
        page.addView(Ui.button(a, T.t("Letzten Eintrag zurücknehmen, {0}", a.stamp(last.at)), false, v -> {
            a.store.things.remove(last);
            a.changed();
        }), Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Bildkarten

    /** „👕 Anziehen“ in Bild und Text. */
    static String[] split(String step) {
        int i = step.indexOf(' ');
        if (i < 1 || i > 11 || Character.isLetterOrDigit(step.codePointAt(0))) return new String[] {"⭐", T.t(step)};
        String picture = step.substring(0, i);
        return new String[] {Look.drawable(picture) ? picture : "⭐", T.t(step.substring(i + 1))};
    }

    /** Die Haken gelten einen Tag und nur auf diesem Handy. */
    static List<String> cardsDone(Context c, String id) {
        String[] s = prefs(c).getString("cards" + id, "").split("\n", 2);
        return s.length == 2 && s[0].equals(LocalDate.now().toString()) ? new ArrayList<>(Life.lines(s[1])) : new ArrayList<>();
    }

    static void cardsDone(Context c, String id, List<String> done) {
        prefs(c).edit().putString("cards" + id, LocalDate.now() + "\n" + String.join("\n", done)).apply();
    }

    private void cards(LinearLayout page) {
        head(page, "Bildkarten", T.t("Ein Bild je Schritt. Dein Kind sieht, was als Nächstes kommt, und tippt das Bild selbst an."));
        for (Thing r : of(Thing.ROUTINE)) {
            List<String> steps = Life.lines(r.text), done = cardsDone(a, r.id);
            page.addView(Ui.title(a, T.t(r.title)));
            LinearLayout row = null;
            for (int i = 0; i < steps.size(); i++) {
                String step = steps.get(i);
                if (i % 3 == 0) {
                    row = Ui.row(a);
                    page.addView(row, Ui.full(a, i == 0 ? 0 : 8));
                }
                row.addView(card(step, done.contains(step), () -> {
                    if (!done.remove(step)) done.add(step);
                    cardsDone(a, r.id, done);
                    a.render();
                }), Ui.share(a, i % 3 == 0 ? 0 : 8));
            }
            for (int i = steps.size(); i % 3 != 0; i++) row.addView(new View(a), Ui.share(a, 8));
            page.addView(Ui.button(a, T.t("Groß zeigen"), true, v -> a.startActivity(new Intent(a, KidActivity.class).putExtra(KidActivity.CARDS, r.id).putExtra(KidActivity.STEPS, steps.toArray(new String[0])))), Ui.full(a, 10));
            page.addView(Ui.button(a, T.t("Karten ändern"), false, v -> routine(r)), Ui.full(a, 8));
        }
        List<Thing> have = of(Thing.ROUTINE);
        suggest(page, new String[] {"Morgens", "Abends"}, have, s -> {
            Thing t = make(Thing.ROUTINE, s);
            List<String> steps = new ArrayList<>();
            for (int i : READY[s.equals("Morgens") ? 0 : 1]) steps.add(STEPS[i]);
            t.text = String.join("\n", steps);
            add(t);
        }, () -> routine(null));
    }

    private View card(String step, boolean on, Runnable action) {
        String[] s = split(step);
        LinearLayout box = Ui.column(a);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12));
        box.setMinimumHeight(Ui.dp(a, 112));
        box.setBackground(Ui.box(a, on ? Ui.SURFACE : Ui.RAISED, 24));
        TextView picture = Ui.text(a, on ? "✓" : s[0], 38, on ? Ui.ACCENT : Ui.TEXT), name = Ui.text(a, s[1], 14, on ? Ui.DIM : Ui.TEXT);
        picture.setGravity(Gravity.CENTER);
        name.setGravity(Gravity.CENTER);
        box.addView(picture);
        box.addView(name);
        box.setContentDescription(s[1] + (on ? T.t(", erledigt") : T.t(", offen")));
        box.setOnClickListener(v -> action.run());
        return box;
    }

    private void routine(Thing old) {
        List<String> steps = old == null ? new ArrayList<>() : Life.lines(old.text);
        LinearLayout box = form(), rows = Ui.column(a);
        EditText name = a.field(T.t("Name, zum Beispiel Morgens"), old == null ? "" : T.t(old.title));
        box.addView(name);
        box.addView(rows);
        routineRows(rows, steps);
        box.addView(Ui.button(a, T.t("Karte wählen"), false, v -> {
            String[] all = new String[STEPS.length];
            for (int i = 0; i < all.length; i++) all[i] = split(STEPS[i])[0] + "  " + split(STEPS[i])[1];
            new Popup(a).setTitle(T.t("Karte wählen")).setItems(all, (d, i) -> {
                if (!steps.contains(STEPS[i])) steps.add(STEPS[i]);
                routineRows(rows, steps);
            }).show();
        }), Ui.full(a, 12));
        EditText own = a.field(T.t("Eigene Karte, gern mit Emoji davor"), "");
        box.addView(own, Ui.full(a, 8));
        Runnable more = () -> {
            if (!get(own).isEmpty() && !steps.contains(get(own))) steps.add(get(own));
            own.setText("");
            routineRows(rows, steps);
        };
        box.addView(Ui.button(a, T.t("Hinzufügen"), false, v -> more.run()), Ui.full(a, 8));
        show(T.t("Bildkarten"), box, () -> {
            more.run();
            if (steps.isEmpty()) return;
            Thing t = old == null ? make(Thing.ROUTINE, "") : old;
            if (old == null || !get(name).equals(T.t(old.title))) t.title = get(name).isEmpty() ? "Bildkarten" : get(name);
            t.text = String.join("\n", steps);
            Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> remove(old, T.t(old.title)));
    }

    private void routineRows(LinearLayout rows, List<String> steps) {
        rows.removeAllViews();
        OrderForm.rows(a, rows, steps, s -> split(s)[0] + "  " + split(s)[1], 0, () -> routineRows(rows, steps));
    }

    // ---------------------------------------------------------------- Sanduhr

    private void sand(LinearLayout page) {
        head(page, "Sanduhr", T.t("Zeit zum Sehen, zum Beispiel für „noch fünf Minuten spielen“. Am Ende spielt ein kurzer Ton. Der Bildschirm bleibt so lange an."));
        int[] minutes = {1, 2, 3, 5, 10, 15, 20, 30, 45};
        LinearLayout row = null;
        for (int i = 0; i < minutes.length; i++) {
            int m = minutes[i];
            if (i % 3 == 0) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, i == 0 ? 16 : 8));
            }
            TextView b = Ui.button(a, T.t("{0} Min", m), false, v -> startSand(m));
            b.setMinHeight(Ui.dp(a, 72));
            row.addView(b, Ui.share(a, i % 3 == 0 ? 0 : 8));
        }
    }

    private void startSand(int minutes) {
        a.startActivity(new Intent(a, KidActivity.class).putExtra(KidActivity.MINUTES, minutes));
    }

    // ---------------------------------------------------------------- Wörter und Sprüche

    private void words(LinearLayout page) {
        head(page, "Wörter und Sprüche", T.t("Die ersten Wörter und alles, worüber ihr später noch lachen wollt."));
        pair(page, T.t("Neues Wort"), () -> word(Thing.WORD, null), T.t("Neuer Spruch"), () -> word(Thing.QUOTE, null));
        List<Thing> list = of(Thing.WORD), quotes = of(Thing.QUOTE);
        int n = list.size();
        list.addAll(quotes);
        list.sort((x, y) -> Long.compare(y.at, x.at));
        if (list.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Wörter: {0}, Sprüche: {1}", n, quotes.size())));
        List<String> out = new ArrayList<>();
        for (Thing t : list) {
            String name = t.kind.equals(Thing.QUOTE) ? "„" + t.title + "“" : t.title, when = when(t.at);
            line(page, name, t.text.isEmpty() ? when : t.text + "\n" + when, "", () -> word(t.kind, t));
            out.add(name + " (" + when + ")");
        }
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> a.share(String.join("\n", out), T.t("Wörter und Sprüche"))), Ui.full(a, 14));
    }

    /** Datum und Alter. */
    private String when(long at) {
        LocalDate d = Instant.ofEpochMilli(at).atZone(a.zone).toLocalDate(), birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        return d.format(T.date("d.M.yyyy")) + (a.store.hasBirthDay && !birth.isAfter(d) ? ", " + MainActivity.ageSince(birth, d) : "");
    }

    private void word(String kind, Thing old) {
        boolean quote = kind.equals(Thing.QUOTE);
        long[] at = {old == null ? System.currentTimeMillis() : old.at};
        LinearLayout box = form();
        EditText name = a.field(quote ? T.t("Was hat dein Kind gesagt?") : T.t("Das Wort"), old == null ? "" : old.title), text = a.field(quote ? T.t("Was war dabei los? (optional)") : T.t("Was damit gemeint ist (optional)"), old == null ? "" : old.text);
        box.addView(name);
        box.addView(text, Ui.full(a, 8));
        TextView time = Ui.button(a, a.stamp(at[0]), false, null);
        time.setOnClickListener(v -> a.pickTime(at[0], x -> {
            at[0] = x;
            time.setText(a.stamp(x));
        }));
        box.addView(time, Ui.full(a, 8));
        show(quote ? T.t("Spruch") : T.t("Wort"), box, () -> {
            if (get(name).isEmpty()) return;
            Thing t = old == null ? make(kind, "") : old;
            t.title = get(name);
            t.text = get(text);
            t.at = at[0];
            Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> remove(old, old.title));
    }

    // ---------------------------------------------------------------- Kita

    /** Für die Hinweise auf „Heute“, null = nichts. */
    String daycareSoon() {
        for (long d = today(); d <= today() + 7; d++) {
            Thing t = Life.closed(a.store.things, d);
            if (t != null) return d == today() ? T.t("Heute zu: {0}", t.title) : T.t("{0} zu: {1}", day(d), t.title);
        }
        List<String> missing = new ArrayList<>();
        for (Thing t : of(Thing.PACK)) if (t.count == 1) missing.add(T.t(t.title));
        return missing.isEmpty() ? null : T.t("Bitte mitbringen: {0}", String.join(", ", missing));
    }

    private void daycare(LinearLayout page) {
        head(page, "Kita", T.t("Was in der Kita liegen soll, wann sie zu hat und wer abholen darf."));
        page.addView(Ui.title(a, T.t("Was die Kita braucht")));
        hint(page, T.t("Tippe an, was gerade fehlt. Es steht dann auf der Seite Heute."));
        List<Thing> pack = of(Thing.PACK);
        for (Thing t : pack) {
            tick(page, T.t(t.title), t.count == 1 ? T.t("Fehlt, bitte mitbringen") : "", t.count == 0, () -> {
                t.count = 1 - t.count;
                a.changed();
            }, () -> remove(t, T.t(t.title)));
        }
        suggest(page, new String[] {"Wechselkleidung", "Windeln", "Matschhose", "Hausschuhe", "Sonnencreme"}, pack, s -> add(make(Thing.PACK, s)), () -> ask(T.t("Was die Kita braucht"), T.t("Zum Beispiel Kuscheltier"), s -> add(make(Thing.PACK, s))));

        page.addView(Ui.title(a, T.t("Schließtage")));
        List<Thing> closed = of(Thing.CLOSED);
        closed.removeIf(t -> t.at + t.count <= today());
        closed.sort((x, y) -> Long.compare(x.at, y.at));
        for (Thing t : closed) {
            line(page, t.title, t.text, t.count > 1 ? T.t("{0} bis {1}", day(t.at), day(t.at + t.count - 1)) : day(t.at), () -> closedDay(t, t.at));
            Attach.show(a, page, t);
        }
        if (a.store.can(Thing.CLOSED)) Capture.row(a, page, Split.CLOSED, null);
        page.addView(Ui.button(a, T.t("Schließtag eintragen"), false, v -> a.pickFuture(d -> closedDay(null, d))), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Wer abholen darf")));
        for (Thing t : of(Thing.PICKUP)) line(page, t.title, t.text, "", () -> person(t));
        page.addView(Ui.button(a, T.t("Person eintragen"), false, v -> person(null)), Ui.full(a, 8));
        hint(page, T.t("Die Liste ist nur für euch. Die Kita braucht die Erlaubnis meist schriftlich."));
        papers(page);
        shareDaycare(page, pack, closed);
    }

    /** Fotos und Dokumente aus der Kita, die neuesten zuerst. */
    private void papers(LinearLayout page) {
        page.addView(Ui.title(a, T.t("Fotos und Dokumente")));
        List<Thing> list = of(Thing.PAPER);
        list.sort((x, y) -> Long.compare(y.at, x.at));
        for (Thing t : list) {
            java.io.File f = Media.photo(a, a.store.id, t);
            boolean here = Media.has(f);
            LinearLayout row = Ui.row(a), words = Ui.column(a);
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            int pad = Ui.dp(a, 12);
            row.setPadding(pad, pad, pad, pad);
            if (here) row.addView(PhotoField.image(a, f, 64, () -> PhotoField.show(a, f)), new LinearLayout.LayoutParams(Ui.dp(a, 64), Ui.dp(a, 64)));
            words.addView(Ui.text(a, t.title, 16, Ui.TEXT));
            words.addView(Ui.text(a, here ? date(t.at) : T.t("Das Bild liegt auf einem anderen Handy."), 14, Ui.DIM));
            row.addView(words, Ui.share(a, here ? 12 : 4));
            row.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> paper(t, null)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
            if (here) row.setOnClickListener(v -> PhotoField.show(a, f));
            page.addView(row, Ui.full(a, 6));
        }
        page.addView(Ui.button(a, T.t("Foto oder Dokument hinzufügen"), false, v -> a.photo(Media.PAPER, f -> paper(null, f))), Ui.full(a, 8));
        hint(page, T.t("Zum Beispiel Elternbriefe, Speiseplan oder Vertrag. Die Bilder bleiben auf diesem Handy und fehlen in der normalen Sicherung. Im Album lassen sie sich als ZIP sichern."));
    }

    /** Neues Bild benennen oder ein vorhandenes ändern. */
    void paper(Thing old, java.io.File fresh) {
        LinearLayout box = form();
        if (fresh != null) box.addView(PhotoField.image(a, fresh, 180, () -> PhotoField.show(a, fresh)));
        EditText name = a.field(T.t("Was ist das? Zum Beispiel Elternbrief"), old == null ? "" : old.title);
        long[] at = {old == null ? today() : old.at};
        TextView when = Ui.button(a, date(at[0]), false, null);
        when.setOnClickListener(v -> a.pickDay(at[0], System.currentTimeMillis(), d -> {
            at[0] = d;
            when.setText(date(d));
        }, null));
        box.addView(name, Ui.full(a, 8));
        box.addView(when, Ui.full(a, 8));
        show(T.t("Fotos und Dokumente"), box, () -> {
            Thing t = old == null ? make(Thing.PAPER, "") : old;
            t.title = get(name).isEmpty() ? T.t("Dokument") : get(name);
            t.at = at[0];
            if (old == null) a.store.things.add(t);
            // Beim Speichern bekommt der Eintrag seine Kennung, danach heißt das Bild.
            a.store.save();
            if (fresh != null && !Media.keep(fresh, Media.photo(a, a.store.id, t))) a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
            a.changed();
        }, old == null ? null : () -> remove(old, old.title));
    }

    /** Dieselben drei Wege wie bei der Notfallkarte. Ohne Einträge gibt es nichts zu teilen. */
    private void shareDaycare(LinearLayout page, List<Thing> pack, List<Thing> closed) {
        List<String> who = new ArrayList<>(), days = new ArrayList<>(), missing = new ArrayList<>(), there = new ArrayList<>();
        for (Thing t : of(Thing.PICKUP)) who.add(t.title + (t.text.isEmpty() ? "" : ", " + t.text));
        for (Thing t : closed) days.add((t.count > 1 ? T.t("{0} bis {1}", date(t.at), date(t.at + t.count - 1)) : date(t.at)) + ": " + T.t(t.title));
        for (Thing t : pack) (t.count == 1 ? missing : there).add(T.t(t.title));
        List<EmergencyCard.Line> card = new ArrayList<>();
        if (!who.isEmpty()) card.add(new EmergencyCard.Line(T.t("Wer abholen darf"), String.join("\n", who), true));
        if (!days.isEmpty()) card.add(new EmergencyCard.Line(T.t("Schließtage"), String.join("\n", days), false));
        if (!missing.isEmpty()) card.add(new EmergencyCard.Line(T.t("Fehlt, bitte mitbringen"), String.join(", ", missing), false));
        if (!there.isEmpty()) card.add(new EmergencyCard.Line(T.t("Schon in der Kita"), String.join(", ", there), false));
        if (card.isEmpty()) return;
        List<String> out = new ArrayList<>();
        out.add(T.t("Kita") + ": " + a.babyName());
        for (EmergencyCard.Line l : card) out.add("\n" + l.name + ":\n" + l.text);
        String born = a.store.hasBirthDay ? T.t("geboren am {0}", date(a.store.settings.birthDay)) : "";
        EmergencyCard c = EmergencyCard.daycare(a.babyName(), born, card);
        page.addView(Ui.title(a, T.t("Teilen")));
        page.addView(Ui.button(a, T.t("Als PDF teilen"), false, v -> c.share(a, true)));
        page.addView(Ui.button(a, T.t("Als Scheckkarte teilen"), false, v -> c.share(a, false)), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> a.share(String.join("\n", out), T.t("Kita"))), Ui.full(a, 8));
        hint(page, T.t("Enthält Namen und Telefonnummern. Gib es nur an Menschen, denen du vertraust."));
    }

    private void ask(String title, String hint, Consumer<String> done) {
        LinearLayout box = form();
        EditText e = a.field(hint, "");
        box.addView(e);
        show(title, box, () -> {
            if (!get(e).isEmpty()) done.accept(get(e));
        }, null);
    }

    void closedDay(Thing old, long day) {
        long[] first = {day};
        int[] days = {old == null ? 1 : Math.max(1, old.count)}, fixed = {1, 2, 5, 14, 21};
        LinearLayout box = form();
        EditText why = a.field(T.t("Grund, zum Beispiel Sommerferien"), old == null ? "" : old.title), note = lines(T.t("Notiz (optional)"), old == null ? "" : old.text);
        TextView from = Ui.button(a, "", false, null), last = Ui.button(a, "", false, null);
        Runnable show = () -> {
            from.setText(T.t("Ab {0}", day(first[0])));
            last.setText(T.t("bis {0}", day(first[0] + days[0] - 1)));
        };
        from.setOnClickListener(v -> a.pickFuture(d -> {
            first[0] = d;
            show.run();
        }));
        last.setOnClickListener(v -> a.pickFuture(d -> {
            days[0] = (int) Math.max(1, Math.min(120, d - first[0] + 1));
            show.run();
        }));
        show.run();
        box.addView(why);
        box.addView(from, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Wie viele Tage?"), 14, Ui.DIM), Ui.full(a, 8));
        int at = -1;
        for (int i = 0; i < fixed.length; i++) if (fixed[i] == days[0]) at = i;
        box.addView(Ui.choice(a, new String[] {"1", "2", "5", "14", "21"}, at, i -> {
            days[0] = fixed[i];
            show.run();
        }), Ui.full(a, 6));
        box.addView(last, Ui.full(a, 6));
        box.addView(note, Ui.full(a, 8));
        Attach more = new Attach(a, old, note);
        box.addView(more.view, Ui.full(a, 10));
        show(T.t("Schließtage"), box, () -> {
            Thing t = old == null ? make(Thing.CLOSED, "") : old;
            t.title = get(why).isEmpty() ? T.t("Schließtag") : get(why);
            t.text = get(note);
            t.at = first[0];
            t.count = days[0];
            Life.put(a.store, t);
            more.save(t);
            a.askNotifications();
        }, old == null ? null : () -> remove(old, old.title));
    }

    private void person(Thing old) {
        LinearLayout box = form();
        EditText name = a.field(T.t("Name, zum Beispiel Oma Anna"), old == null ? "" : old.title), phone = a.field(T.t("Telefon (optional)"), old == null ? "" : old.text);
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        box.addView(name);
        box.addView(phone, Ui.full(a, 8));
        if (old != null && !old.text.isEmpty()) box.addView(Ui.button(a, T.t("Anrufen"), true, v -> a.more.dial(old.text)), Ui.full(a, 12));
        show(T.t("Wer abholen darf"), box, () -> {
            if (get(name).isEmpty()) return;
            Thing t = old == null ? make(Thing.PICKUP, "") : old;
            t.title = get(name);
            t.text = get(phone);
            Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> remove(old, old.title));
    }

    // ---------------------------------------------------------------- Stundenplan

    private List<String> packed(long day) {
        String[] s = prefs(a).getString("school" + a.store.id, "").split("\n", 2);
        return s.length == 2 && s[0].equals(day + "") ? new ArrayList<>(Life.lines(s[1])) : new ArrayList<>();
    }

    /** Am Nachmittag und Abend vor einem Schultag, solange noch etwas einzupacken ist; sonst null. */
    String schoolBag() {
        long d = today() + 1;
        Thing t = Life.school(a.store.things, d);
        if (t == null || java.time.LocalTime.now(a.zone).getHour() < 14) return null;
        List<String> left = Life.lines(t.log);
        left.removeAll(packed(d));
        return left.isEmpty() ? null : T.t("Für morgen einpacken: {0}", String.join(", ", left));
    }

    private void school(LinearLayout page) {
        head(page, "Stundenplan", T.t("Tippe unten auf einen Tag, um Stunden und Packliste einzutragen."));
        long next = Life.nextSchool(a.store.things, today());
        if (next >= 0) {
            Thing t = Life.school(a.store.things, next);
            page.addView(Ui.title(a, T.t("Einpacken für {0}", day(next))));
            List<String> bag = Life.lines(t.log), done = packed(next);
            if (bag.isEmpty()) hint(page, T.t("Für diesen Tag steht nichts auf der Packliste."));
            for (String s : bag) {
                tick(page, s, "", done.contains(s), () -> {
                    if (!done.remove(s)) done.add(s);
                    prefs(a).edit().putString("school" + a.store.id, next + "\n" + String.join("\n", done)).apply();
                    a.render();
                }, null);
            }
        }
        page.addView(Ui.title(a, T.t("Die Woche")));
        if (a.store.can(Thing.SCHOOL)) Capture.row(a, page, Split.SCHOOL, null);
        for (int i = 1; i <= 6; i++) {
            int day = i;
            Thing t = null;
            for (Thing x : of(Thing.SCHOOL)) if (x.state == day) t = x;
            List<String> hours = t == null ? new ArrayList<>() : Life.lines(t.text);
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < hours.size(); k++) b.append(k == 0 ? "" : "\n").append(k + 1).append(". ").append(hours.get(k));
            line(page, name(day), b.length() == 0 ? T.t("Nichts eingetragen") : b.toString(), "", () -> schoolDay(day));
            Attach.show(a, page, t);
        }
    }

    private static String name(int day) {
        return java.time.DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, T.locale());
    }

    private void schoolDay(int day) {
        Thing t = Life.single(a.store, Thing.SCHOOL, day + "");
        LinearLayout box = form();
        EditText hours = lines(T.t("Mathe\nDeutsch\nSport"), t.text), bag = lines(T.t("Sportbeutel\nMatheheft"), t.log);
        box.addView(Ui.text(a, T.t("Stunden, je Zeile eine"), 14, Ui.DIM));
        box.addView(hours);
        box.addView(Ui.text(a, T.t("Packliste, je Zeile eine Sache"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(bag);
        Attach more = new Attach(a, t, null);
        box.addView(more.view, Ui.full(a, 10));
        show(name(day), box, () -> {
            t.state = day;
            t.text = String.join("\n", Life.lines(get(hours)));
            t.log = String.join("\n", Life.lines(get(bag)));
            Life.put(a.store, t);
            more.save(t);
        }, null);
    }

    // ---------------------------------------------------------------- Hausaufgaben und Arbeiten

    /** Was heute oder morgen fällig ist, null = nichts. */
    String tasksDue() {
        List<String> l = new ArrayList<>();
        for (Thing t : tasks(Life.open(a.store.things))) if (t.at <= today() + (t.state >= 1 ? 3 : 1)) l.add(T.t("{0} bis {1}", t.title, day(t.at)));
        return l.isEmpty() ? null : String.join("\n", l);
    }

    /** Ohne Arbeiten und Prüfungen, wenn die Rolle dieses Handys sie nicht zeigt. */
    private List<Thing> tasks(List<Thing> all) {
        if (!a.store.sees(Rights.EXAMS)) all.removeIf(Exams::is);
        return all;
    }

    private void tasks(LinearLayout page) {
        head(page, "Hausaufgaben und Arbeiten", T.t("Die App erinnert am Tag davor um {0} Uhr, bei Arbeiten zusätzlich drei Tage vorher.", Life.EVENING));
        pair(page, T.t("Neue Hausaufgabe"), () -> task(null), T.t("Neue Arbeit"), () -> a.school.exam(null));
        if (a.store.can(Thing.TASK)) Capture.row(a, page, Split.TASK, null);
        if (a.store.sees(Rights.EXAMS)) page.addView(Ui.button(a, Look.mark("Klassenarbeiten und Prüfungen") + T.t("Klassenarbeiten und Prüfungen"), false, v -> a.open(MainActivity.EXAMS)), Ui.full(a, 8));
        List<Thing> open = tasks(Life.open(a.store.things)), done = tasks(of(Thing.TASK));
        if (open.isEmpty()) hint(page, T.t("Nichts offen."));
        for (Thing t : open) task(page, t);
        done.removeIf(t -> t.count == 0);
        done.sort((x, y) -> Long.compare(y.at, x.at));
        if (done.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Erledigt")));
        for (Thing t : done.subList(0, Math.min(10, done.size()))) task(page, t);
    }

    private void task(LinearLayout page, Thing t) {
        String due = t.count == 0 && t.at < today() ? T.t("War fällig: {0}", day(t.at)) : day(t.at);
        tick(page, t.title, (t.state >= 1 ? T.t(Exams.type(t)) + ", " : "") + due + (t.text.isEmpty() ? "" : "\n" + t.text), t.count == 1, () -> {
            t.count = 1 - t.count;
            a.changed();
        }, () -> {
            if (Exams.is(t)) a.school.exam(t);
            else task(t);
        });
        if (t.count == 0) Attach.show(a, page, t);
    }

    private void task(Thing old) {
        long[] at = {old == null ? today() + 1 : old.at};
        LinearLayout box = form();
        EditText name = a.field(T.t("Was ist zu tun? Zum Beispiel Mathe S. 12"), old == null ? "" : old.title), text = a.field(T.t("Notiz (optional)"), old == null ? "" : old.text);
        box.addView(name);
        box.addView(text, Ui.full(a, 8));
        TextView date = Ui.button(a, T.t("Bis {0}", day(at[0])), false, null);
        date.setOnClickListener(v -> a.pickFuture(d -> {
            at[0] = d;
            date.setText(T.t("Bis {0}", day(d)));
        }));
        box.addView(date, Ui.full(a, 12));
        int[] days = {1, 2, 7};
        box.addView(Ui.choice(a, new String[] {T.t("Morgen"), T.t("Übermorgen"), T.t("1 Woche")}, -1, i -> {
            at[0] = today() + days[i];
            date.setText(T.t("Bis {0}", day(at[0])));
        }), Ui.full(a, 6));
        Attach more = new Attach(a, old, text);
        box.addView(more.view, Ui.full(a, 10));
        show(T.t("Hausaufgabe"), box, () -> {
            if (get(name).isEmpty()) return;
            Thing t = old == null ? make(Thing.TASK, "") : old;
            t.state = 0;
            t.title = get(name);
            t.text = get(text);
            t.at = at[0];
            Life.put(a.store, t);
            more.save(t);
            a.askNotifications();
        }, old == null ? null : () -> remove(old, old.title));
    }

    // ---------------------------------------------------------------- Aufgaben und Sterne

    private void chores(LinearLayout page) {
        int stars = Life.stars(a.store.things);
        head(page, "Aufgaben und Sterne", T.t("Kleine Aufgaben bringen Sterne, Sterne werden zu einer gemeinsamen Belohnung."));
        TextView sum = Ui.head(a, "⭐ " + stars, 44);
        sum.setGravity(Gravity.CENTER);
        sum.setContentDescription(T.t("Sterne: {0}", stars));
        page.addView(sum, Ui.full(a, 12));
        List<Thing> list = of(Thing.CHORE);
        list.removeIf(t -> t.state == 1);
        for (Thing t : list) tick(page, T.t(t.title), "⭐ " + Math.round(t.value), Life.done(t, today()), () -> toggle(t), () -> chore(t));
        suggest(page, CHORES, list, s -> {
            Thing t = make(Thing.CHORE, s);
            t.value = 1;
            add(t);
        }, () -> chore(null));
        page.addView(Ui.title(a, T.t("Belohnungen")));
        for (Thing t : of(Thing.REWARD)) {
            if (Life.over(t)) continue;
            int price = (int) Math.round(t.value), missing = price - stars;
            line(page, t.title, (missing > 0 ? T.t("Es fehlen noch {0}", "⭐ " + missing) : T.t("Geschafft! Zum Einlösen antippen")) + (t.state == Life.LIMITED ? "\n" + T.t("Einmalig") : ""), "⭐ " + price, () -> new Popup(a).setTitle(t.title)
                    .setItems(new String[] {T.t("Einlösen"), T.t("Ändern"), T.t("Löschen")}, (d, i) -> {
                        if (i == 1) {
                            reward(t);
                        } else if (i == 2) {
                            drop(t);
                        } else if (Life.stars(a.store.things) < price) {
                            a.toast(T.t("Dafür fehlen noch Sterne."));
                        } else {
                            Life.redeem(t, System.currentTimeMillis(), a.store.me);
                            a.changed();
                        }
                    }).show());
        }
        page.addView(Ui.button(a, T.t("Belohnung hinzufügen"), false, v -> reward(null)), Ui.full(a, 8));
        redeemed(page);
    }

    private void reward(Thing old) {
        int[] state = {old == null ? 0 : old.state};
        LinearLayout often = Ui.column(a);
        often.addView(Ui.text(a, T.t("Wie oft einlösbar?"), 14, Ui.DIM));
        often.addView(Ui.choice(a, new String[] {T.t("Immer"), T.t("Einmalig")}, state[0], i -> state[0] = i), Ui.full(a, 6));
        often.addView(Ui.text(a, T.t("Einmalige verschwinden nach dem Einlösen und stehen dann nur noch bei „Eingelöste Sterne“."), 14, Ui.DIM), Ui.full(a, 8));
        starred(T.t("Belohnung"), T.t("Zum Beispiel Eis essen gehen"), old == null ? "" : old.title, new int[] {5, 10, 20, 50}, old == null ? 10 : (int) Math.round(old.value), often, (s, n) -> {
            Thing fresh = make(Thing.REWARD, s), t = Life.reward(old == null ? fresh : old, fresh, s, n, state[0]);
            if (t == fresh) a.store.things.add(t);
            else Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> drop(old));
    }

    /** Eingelöste Sterne kämen beim Löschen zurück. Dann verschwindet sie nur aus der Liste und bleibt im Verlauf. */
    private void drop(Thing t) {
        if (t.count == 0) {
            remove(t, t.title);
            return;
        }
        t.state = Life.LIMITED;
        a.changed();
    }

    private static final int SHOWN = 10;
    private boolean everyRedeemed;

    /** Was es für die Sterne schon gab. */
    private void redeemed(LinearLayout page) {
        List<Life.Redeemed> l = Life.redeemed(a.store.things);
        if (l.isEmpty()) return;
        int sum = 0;
        for (Life.Redeemed r : l) sum += r.stars();
        page.addView(Ui.title(a, T.t("Eingelöste Sterne")));
        page.addView(Ui.text(a, T.t("Insgesamt eingelöst: {0}", "⭐ " + sum), 15, Ui.DIM), Ui.full(a, 4));
        for (Life.Redeemed r : everyRedeemed ? l : l.subList(0, Math.min(SHOWN, l.size()))) {
            String when = r.at == 0 ? T.t("{0} mal, noch ohne Datum", r.times)
                    : java.time.Instant.ofEpochMilli(r.at).atZone(java.time.ZoneId.systemDefault()).format(T.date("EE d.M.yyyy, HH:mm")) + (r.by.isEmpty() ? "" : ", " + r.by);
            line(page, r.reward.title, when, "⭐ " + r.stars(), r.at == 0 ? null : () -> new Popup(a).setTitle(T.t("Einlösen zurücknehmen?")).setMessage(r.reward.title + ", " + when + "\n\n" + T.t("Die Sterne sind dann wieder da: {0}", "⭐ " + r.stars()))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Zurücknehmen"), (d, w) -> {
                        Life.unredeem(r);
                        a.changed();
                    }).show());
        }
        if (l.size() > SHOWN && !everyRedeemed) page.addView(Ui.button(a, T.t("Alle anzeigen"), false, v -> {
            everyRedeemed = true;
            a.render();
        }), Ui.full(a, 8));
    }

    private interface Starred {
        void set(String name, int stars);
    }

    private void starred(String title, String hint, String name, int[] counts, int now, View more, Starred done, Runnable delete) {
        int[] n = {now};
        LinearLayout box = form();
        EditText e = a.field(hint, name);
        box.addView(e);
        String[] names = new String[counts.length];
        for (int i = 0; i < names.length; i++) names[i] = "⭐ " + counts[i];
        box.addView(Ui.choice(a, names, DiaryPage.index(counts, now), i -> n[0] = counts[i]), Ui.full(a, 12));
        if (more != null) box.addView(more, Ui.full(a, 16));
        show(title, box, () -> {
            if (!get(e).isEmpty()) done.set(get(e), n[0]);
        }, delete);
    }

    private void chore(Thing old) {
        starred(T.t("Aufgabe"), T.t("Zum Beispiel Müll rausbringen"), old == null ? "" : T.t(old.title), new int[] {1, 2, 3, 5}, old == null ? 1 : (int) old.value, null, (s, n) -> {
            if (old != null && n != old.value && old.count > 0) {
                // Schon verdiente Sterne behalten ihren Wert.
                Thing t = make(Thing.CHORE, s);
                t.value = n;
                old.state = 1;
                a.store.things.add(t);
            } else {
                Thing t = old == null ? make(Thing.CHORE, "") : old;
                if (old == null || !s.equals(T.t(old.title))) t.title = s;
                t.value = n;
                Life.put(a.store, t);
            }
            a.changed();
        }, old == null ? null : () -> {
            // Die Sterne bleiben, nur die Aufgabe verschwindet.
            old.state = 1;
            a.changed();
        });
    }

    // ---------------------------------------------------------------- Taschengeld

    static String euro(long cents) {
        // Währung nach dem Land des Handys, Schreibweise nach der Sprache der App.
        Locale home = Resources.getSystem().getConfiguration().getLocales().get(0);
        NumberFormat f = NumberFormat.getCurrencyInstance(T.locale());
        try {
            java.util.Currency c = java.util.Currency.getInstance(home);
            if (c != null) f.setCurrency(c);
        } catch (IllegalArgumentException e) {
            // Das Handy nennt kein Land.
        }
        return f.format(cents / 100.0);
    }

    /** null, wenn gerade keines fällig ist. */
    String allowanceDue() {
        Thing t = Life.single(a.store, Thing.ALLOWANCE, "week");
        return t.count > 0 && t.at <= today() ? T.t("{0} sind fällig", euro(t.count)) : null;
    }

    private void money(LinearLayout page) {
        head(page, "Taschengeld", T.t("Was dein Kind hat, bekommen und ausgegeben hat."));
        TextView sum = Ui.head(a, euro(Life.cents(a.store.things)), 44);
        sum.setGravity(Gravity.CENTER);
        page.addView(sum, Ui.full(a, 12));
        Thing week = Life.single(a.store, Thing.ALLOWANCE, "week");
        String due = allowanceDue();
        if (due != null) {
            page.addView(Ui.button(a, T.t("{0} auszahlen", euro(week.count)), true, v -> {
                Thing t = make(Thing.MONEY, "Taschengeld");
                t.count = week.count;
                t.at = System.currentTimeMillis();
                week.at += 7;
                add(t);
            }), Ui.full(a, 12));
        }
        pair(page, T.t("Bekommen"), () -> amount(1), T.t("Ausgegeben"), () -> amount(-1));
        line(page, T.t("Jede Woche"), week.count > 0 ? T.t("Das nächste Mal: {0}", day(week.at)) : T.t("Nicht eingestellt"), week.count > 0 ? euro(week.count) : "", () -> {
            LinearLayout box = form();
            EditText e = number(T.t("Betrag je Woche, 0 schaltet es aus"), Money.text(week.count));
            box.addView(e);
            show(T.t("Jede Woche"), box, () -> {
                int c = Life.money(get(e));
                if (c < 0) {
                    a.toast(T.t("Bitte einen Betrag wie 2,50 eingeben."));
                    return;
                }
                if (week.count == 0) week.at = today();
                week.count = c;
                Life.put(a.store, week);
                a.changed();
            }, null);
        });
        List<Thing> list = of(Thing.MONEY);
        list.sort((x, y) -> Long.compare(y.at, x.at));
        if (!list.isEmpty()) page.addView(Ui.title(a, T.t("Verlauf")));
        for (Thing t : list.subList(0, Math.min(30, list.size()))) line(page, T.t(t.title), a.stamp(t.at), (t.count > 0 ? "+" : "") + euro(t.count), () -> remove(t, T.t(t.title)));
    }

    /** Ein Feld für einen Betrag. */
    EditText number(String hint, String value) {
        EditText e = a.field(hint, value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        // Deutsche Tastaturen schreiben ein Komma. Manche Sprachen trennen Tausender mit einem Leerzeichen.
        e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,\u00a0"));
        Money.watch(e);
        return e;
    }

    private void amount(int sign) {
        LinearLayout box = form();
        EditText e = number(T.t("Betrag, zum Beispiel 2,50"), ""), what = a.field(sign > 0 ? T.t("Von wem oder wofür (optional)") : T.t("Wofür (optional)"), "");
        box.addView(e);
        box.addView(what, Ui.full(a, 8));
        show(sign > 0 ? T.t("Bekommen") : T.t("Ausgegeben"), box, () -> {
            int c = Life.money(get(e));
            if (c <= 0) {
                a.toast(T.t("Bitte einen Betrag wie 2,50 eingeben."));
                return;
            }
            Thing t = make(Thing.MONEY, get(what).isEmpty() ? sign > 0 ? "Bekommen" : "Ausgegeben" : get(what));
            t.count = sign * c;
            t.at = System.currentTimeMillis();
            add(t);
        }, null);
    }

    // ---------------------------------------------------------------- Medienzeit

    private void media(LinearLayout page) {
        head(page, "Medienzeit", T.t("Fernsehen, Tablet und Spiele zusammen. Eingetragen wird von Hand, das Handy misst und sperrt nichts."));
        int used = Life.media(a.store.things, today(), today());
        Thing limit = Life.single(a.store, Thing.LIMIT, "day");
        TextView sum = Ui.head(a, Ui.span(used * SleepMath.MIN), 44);
        sum.setGravity(Gravity.CENTER);
        page.addView(sum, Ui.full(a, 12));
        TextView left = Ui.text(a, limit.count == 0 ? T.t("Heute") : used > limit.count ? T.t("Heute, {0} mehr als vereinbart", Ui.span((used - limit.count) * SleepMath.MIN)) : T.t("Heute, noch {0} übrig", Ui.span((limit.count - used) * SleepMath.MIN)), 16, Ui.ACCENT);
        left.setGravity(Gravity.CENTER);
        page.addView(left, Ui.full(a, 2));
        LinearLayout row = Ui.row(a);
        for (int m : new int[] {10, 15, 30, 60}) {
            TextView b = Ui.button(a, "+" + m, false, v -> use(m));
            b.setContentDescription(T.t("{0} Minuten eintragen", m));
            b.setPadding(0, 0, 0, 0);
            b.setMinHeight(Ui.dp(a, 60));
            row.addView(b, Ui.share(a, m == 10 ? 0 : 8));
        }
        page.addView(row, Ui.full(a, 14));
        int rest = limit.count - used;
        if (rest > 0) {
            page.addView(Ui.button(a, T.t("Sanduhr für {0} Min starten und eintragen", Math.min(rest, 60)), true, v -> {
                int m = Math.min(rest, 60);
                use(m);
                startSand(m);
            }), Ui.full(a, 8));
        }
        List<Thing> own = of(Thing.MEDIA);
        own.removeIf(t -> t.at != today());
        if (!own.isEmpty()) {
            page.addView(Ui.button(a, T.t("Letzten Eintrag zurücknehmen"), false, v -> {
                a.store.things.remove(own.get(own.size() - 1));
                a.changed();
            }), Ui.full(a, 8));
        }
        page.addView(Ui.title(a, T.t("Vereinbart am Tag")));
        int[] fixed = {0, 30, 45, 60, 90};
        page.addView(Ui.choice(a, new String[] {T.t("Keine"), "30", "45", "60", "90"}, DiaryPage.index(fixed, limit.count), i -> {
            limit.count = fixed[i];
            Life.put(a.store, limit);
            a.changed();
        }));
        page.addView(Ui.title(a, T.t("Letzte 7 Tage: {0}", Ui.span(Life.media(a.store.things, today() - 6, today()) * SleepMath.MIN))));
        for (long d = today(); d > today() - 7; d--) line(page, day(d), "", Ui.span(Life.media(a.store.things, d, d) * SleepMath.MIN), null);
    }

    private void use(int minutes) {
        Thing t = make(Thing.MEDIA, "");
        t.at = today();
        t.count = minutes;
        add(t);
    }

    // ---------------------------------------------------------------- Wunschliste

    private void wishes(LinearLayout page) {
        head(page, "Wunschliste", T.t("Bis zu {0} Wünsche je Anlass. Der Stern markiert, was sich dein Kind am meisten wünscht.", Life.WISHES));
        Map<String, List<Thing>> all = Life.wishes(a.store.things, OCCASIONS);
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, List<Thing>> e : all.entrySet()) {
            String occasion = e.getKey();
            page.addView(Ui.title(a, T.t(occasion)));
            out.add((out.isEmpty() ? "" : "\n") + T.t(occasion) + ":");
            for (Thing t : e.getValue()) {
                page.addView(Ui.starred(a, t.title, t.log, t.state == 1, () -> {
                    t.state = 1 - t.state;
                    Life.put(a.store, t);
                    a.changed();
                }, () -> wish(occasion, t)), Ui.full(a, 6));
                Attach.show(a, page, t);
                out.add((t.state == 1 ? "★ " : "• ") + t.title + (t.log.isEmpty() ? "" : " (" + t.log.replace("\n", ", ") + ")"));
            }
            if (e.getValue().size() < Life.WISHES) page.addView(Ui.button(a, T.t("Wunsch hinzufügen"), false, v -> wish(occasion, null)), Ui.full(a, 8));
        }
        if (!all.isEmpty()) page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> a.share(T.t("Wunschliste von {0}", a.babyName()) + "\n\n" + String.join("\n", out), T.t("Wunschliste"))), Ui.full(a, 18));
        List<Thing> have = new ArrayList<>();
        for (String o : all.keySet()) have.add(make("", o));
        if (a.store.opens(MainActivity.GIFTS)) page.addView(Ui.button(a, T.t(GiftPage.NAME), false, v -> a.open(MainActivity.GIFTS)), Ui.full(a, 8));
        page.addView(Ui.text(a, T.t("Wähle einen Anlass und trage den ersten Wunsch ein."), 14, Ui.DIM), Ui.full(a, 18));
        suggest(page, OCCASIONS, have, o -> wish(o, null), () -> {
            EditText e = a.field(T.t("Anlass, zum Beispiel Taufe"), "");
            LinearLayout box = form();
            box.addView(e);
            show(T.t("Eigener Anlass"), box, () -> {
                String o = get(e);
                if (o.isEmpty()) return;
                List<Thing> old = Life.wishes(a.store.things, OCCASIONS).get(o);
                if (old != null && old.size() >= Life.WISHES) a.toast(T.t("Für diesen Anlass stehen schon {0} Wünsche auf der Liste.", Life.WISHES));
                else wish(o, null);
            }, null);
        });
    }

    private void wish(String occasion, Thing old) {
        EditText more = a.field(T.t("Größe, Farbe oder Link (optional)"), old == null ? "" : old.log);
        LinearLayout box = form();
        EditText name = names(box, T.t("Was wünscht sich dein Kind?"), old, old == null ? "" : old.title);
        box.addView(more, Ui.full(a, 8));
        Attach pic = new Attach(a, old, more);
        box.addView(pic.view, Ui.full(a, 10));
        show(T.t(occasion), box, () -> {
            if (get(name).isEmpty()) return;
            List<String> all = old == null ? Life.lines(get(name)) : Collections.singletonList(get(name));
            List<Thing> there = Life.wishes(a.store.things, OCCASIONS).get(occasion);
            int left = Life.WISHES - (there == null ? 0 : there.size());
            if (old == null && all.size() > left) a.toast(T.t("Für diesen Anlass passen {0} Wünsche auf die Liste, der Rest fehlt noch.", Life.WISHES));
            for (int i = 0; i < (old == null ? Math.min(all.size(), left) : 1); i++) {
                Thing t = old == null ? make(Thing.WISH, "") : old;
                t.title = all.get(i);
                t.text = occasion;
                // Größe, Foto und Aufnahme gehören zu dem, was zuerst genannt wurde.
                if (i > 0) {
                    Life.put(a.store, t);
                    a.changed();
                    continue;
                }
                t.log = get(more);
                Life.put(a.store, t);
                pic.save(t);
            }
        }, old == null ? null : () -> remove(old, old.title));
    }

    // ---------------------------------------------------------------- Notfallkarte

    private void emergency(LinearLayout page) {
        head(page, "Notfallkarte", T.t("Das Wichtigste auf einen Blick, zum Vorzeigen oder für Babysitter, Kita und Großeltern."));
        page.addView(Ui.button(a, T.t("112 anrufen"), true, v -> a.more.dial("112")), Ui.full(a, 14));
        List<String> out = new ArrayList<>();
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        String who = a.babyName() + (a.store.hasBirthDay ? ", " + T.t("geboren am {0}", birth.format(T.date("d.M.yyyy"))) : "");
        out.add(who);
        List<EmergencyCard.Line> card = new ArrayList<>();
        line(page, who, a.store.hasBirthDay ? MainActivity.ageSince(birth, LocalDate.now(a.zone)) : "", "", a::editProfile);
        Event weight = null;
        if (Edition.medical) for (Event e : a.store.events) if (e.type == Event.WEIGHT) weight = e;
        if (weight != null) {
            String w = T.t("{0} kg am {1}", Event.number(weight.value), Instant.ofEpochMilli(weight.at).atZone(a.zone).toLocalDate().format(T.date("d.M.yyyy")));
            out.add(T.t("Letztes Gewicht") + ": " + w);
            line(page, T.t("Letztes Gewicht"), w, "", null);
            card.add(new EmergencyCard.Line(T.t("Letztes Gewicht"), w, true));
        }
        // Ohne medizinische Teile bleiben die Kontakte.
        for (int i = Edition.medical ? 0 : 5; i < INFOS.length; i++) {
            Thing t = Life.single(a.store, Thing.INFO, i + "");
            String name = T.t(INFOS[i]);
            if (!t.text.isEmpty()) out.add(name + ": " + t.text);
            // Fehlen Allergien, Erkrankungen oder Medikamente, darf das nicht wie „keine“ aussehen.
            if (!t.text.isEmpty() || i < 3) card.add(new EmergencyCard.Line(name, t.text.isEmpty() ? T.t("nicht eingetragen") : t.text, i < 4));
            line(page, name, t.text.isEmpty() ? T.t("Antippen und eintragen") : t.text, "", () -> ParentLock.guard(a, ParentLock.SETTINGS, () -> info(name, t)));
        }
        List<Thing> own = new ArrayList<>();
        for (Thing t : Life.of(a.store.things, Thing.INFO)) if (!t.title.isEmpty()) own.add(t);
        own.sort(java.util.Comparator.comparingLong((Thing t) -> t.at).thenComparing(t -> t.id));
        for (Thing t : own) {
            String name = T.t(t.title);
            out.add(name + ": " + t.text);
            card.add(new EmergencyCard.Line(name, t.text, t.state == 0));
            line(page, name, t.text, "", () -> ParentLock.guard(a, ParentLock.SETTINGS, () -> field(t.title, t)));
        }
        suggest(page, Edition.medical ? FIELDS : Arrays.copyOfRange(FIELDS, 1, FIELDS.length), own, name -> ParentLock.guard(a, ParentLock.SETTINGS, () -> field(name, null, T.t(name), "", 0)),
                () -> ParentLock.guard(a, ParentLock.SETTINGS, () -> field("", null)));
        EmergencyCard c = new EmergencyCard(a.babyName(), a.store.hasBirthDay ? T.t("geboren am {0}", birth.format(T.date("d.M.yyyy"))) : "", card);
        page.addView(Ui.button(a, T.t("Als PDF teilen"), false, v -> c.share(a, true)), Ui.full(a, 14));
        page.addView(Ui.button(a, T.t("Als Scheckkarte teilen"), false, v -> c.share(a, false)), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> a.share(String.join("\n", out), T.t("Notfallkarte"))), Ui.full(a, 8));
        hint(page, T.t("Das PDF passt zum Ausdrucken, die Scheckkarte als Bild in einen Passwortmanager oder ein digitales Postfach. Beide enthalten Gesundheitsdaten, gib sie nur an Menschen, denen du vertraust."));
        hint(page, T.t("Die Angaben stehen in deiner Sicherung und bei allen, mit denen du dieses Kind teilst."));
    }

    /** Eine selbst angelegte Zeile der Notfallkarte: title = Name, text = Angabe, state = 1 auf der Rückseite, at = angelegt. */
    private void field(String title, Thing old) {
        field(title, old, old == null ? "" : T.t(old.title), old == null ? "" : old.text, old == null ? 0 : old.state);
    }

    private void field(String title, Thing old, String called, String content, int side) {
        EditText name = a.field(T.t("Name des Feldes, zum Beispiel Nachbarin"), called), text = lines(T.t("Angabe"), content);
        LinearLayout box = form();
        box.addView(name);
        box.addView(text, Ui.full(a, 8));
        int[] back = {side};
        box.addView(Ui.text(a, T.t("Auf der Scheckkarte"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Vorderseite"), T.t("Rückseite")}, back[0], i -> back[0] = i), Ui.full(a, 6));
        // Eigene Zeilen können auch Ausweisnummern sein, deshalb nur Nummern mit Vorwahl.
        if (old != null) call(box, old.text, "(?<![0-9])(?:\\+|0)[0-9 /()-]{5,}[0-9]");
        show(T.t("Eigenes Feld"), box, () -> {
            String n = get(name), x = get(text);
            if (n.isEmpty() || x.isEmpty()) {
                a.toast(T.t("Bitte Name und Angabe ausfüllen."));
                field(title, old, n, x, back[0]);
                return;
            }
            Thing t = old == null ? make(Thing.INFO, "") : old;
            // Unveränderte Vorschläge bleiben in jeder Sprache übersetzbar.
            t.title = !title.isEmpty() && n.equals(T.t(title)) ? title : n;
            t.text = x;
            t.state = back[0];
            if (old == null) t.at = System.currentTimeMillis();
            Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> remove(old, T.t(old.title)));
    }

    private void call(LinearLayout box, String text, String pattern) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(text);
        if (!m.find()) return;
        String number = m.group();
        box.addView(Ui.button(a, T.t("{0} anrufen", number), true, v -> a.more.dial(number.replaceAll("[^+0-9]", ""))), Ui.full(a, 12));
    }

    private void info(String name, Thing t) {
        LinearLayout box = form();
        EditText e = lines(name, t.text);
        box.addView(e);
        // In Kassennummern steckt keine Telefonnummer.
        if (t.id.matches("info-[567]")) call(box, t.text, "\\+?[0-9][0-9 /()-]{4,}[0-9]");
        show(name, box, () -> {
            t.text = get(e);
            Life.put(a.store, t);
            a.changed();
        }, null);
    }
}
