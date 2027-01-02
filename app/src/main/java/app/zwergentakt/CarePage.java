package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Unterseiten rund um Gesundheit und Betreuung: Impfungen, Wachstum, Beikost, Babysitter, Zeitumstellung und Reise. */
final class CarePage {
    private static final DateTimeFormatter DATE = MorePage.DATE, DAY = T.date("EE d.M.");
    /** So beginnen gespeicherte Impftermine, in jeder Sprache. */
    static final String VACCINE = Visit.VACCINE;
    private static final String[] SITTER = {"Telefon der Eltern", "Telefon der Kinderarztpraxis", "Giftnotruf eures Bundeslands", "Hinweise: Allergien, Einschlafritual, was tröstet"};
    private final MainActivity a;
    private final MorePage more;
    private int kind;

    CarePage(MainActivity a) {
        this.a = a;
        more = new MorePage(a);
    }

    private void top(LinearLayout page, String name, String text) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, name, 26), Ui.full(a, 16));
        page.addView(Ui.text(a, text, 14, Ui.DIM), Ui.full(a, 4));
    }

    private LinearLayout box(int color) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        box.setBackground(Ui.box(a, color, Ui.ROUND));
        return box;
    }

    private boolean needsBirthDay(LinearLayout page) {
        if (a.store.hasBirthDay) return false;
        page.addView(Ui.button(a, T.t("Geburtstag eintragen"), true, v -> a.editProfile()), Ui.full(a, 16));
        return true;
    }

    // ---------------------------------------------------------------- Impfungen

    /** Impfungen, die seit höchstens zwei Monaten möglich und weder erledigt noch geplant sind. */
    String vaccineDue() {
        if (!Edition.medical) return null;
        LocalDate today = LocalDate.now(a.zone);
        List<String> due = new ArrayList<>();
        for (Vaccines.Dose d : Vaccines.of(a.store.settings)) {
            if (today.isBefore(d.from) || d.from.plusMonths(2).isBefore(today) || d.until != null && today.isAfter(d.until) || a.store.checkups.contains(d.key) || more.planned(VACCINE + d.name)) continue;
            due.add(T.t(d.name).replaceAll(" \\(.*\\)", ""));
        }
        return due.isEmpty() ? null : T.t("Laut Impfkalender jetzt möglich: {0}", String.join("; ", due));
    }

    void vaccines(LinearLayout page) {
        top(page, T.t("Impfkalender"), T.t("Empfehlungen der Ständigen Impfkommission (STIKO), Stand 2026. Gerechnet wird ab dem Geburtstag, auch bei Frühgeborenen. Den genauen Plan macht eure Praxis, besonders bei verspätetem Beginn oder Vorerkrankungen. Tippe eine Impfung an, um sie abzuhaken oder einen Termin einzutragen."));
        a.sources.warn(page, MainActivity.VACCINES);
        if (needsBirthDay(page)) return;
        page.addView(Ui.button(a, T.t("Impfausweis fotografieren"), false, v -> a.open(MainActivity.PASS)), Ui.full(a, 14));
        LocalDate today = LocalDate.now(a.zone), group = null;
        for (Vaccines.Dose d : Vaccines.of(a.store.settings)) {
            if (!d.from.equals(group)) page.addView(Ui.title(a, T.t("Ab {0}", d.from.format(DATE))));
            if (!d.from.equals(group)) {
                List<String> together = new ArrayList<>();
                for (Vaccines.Dose x : Vaccines.of(a.store.settings)) {
                    if (x.from.equals(d.from) && !a.store.checkups.contains(x.key) && (x.until == null || !today.isAfter(x.until)) && !more.planned(VACCINE + x.name)) together.add(VACCINE + x.name);
                }
                // Lange Vergangenes hakt man eher ab, als es zu planen.
                if (together.size() > 1 && !d.from.plusMonths(2).isBefore(today)) page.addView(Ui.button(a, T.t("Ein Termin für alle {0}", together.size()), false, v -> more.editAppointment(Visit.title(together), null)), Ui.full(a, 4));
            }
            group = d.from;
            boolean done = a.store.checkups.contains(d.key), late = d.until != null && today.isAfter(d.until), now = !done && !late && !today.isBefore(d.from);
            String title = VACCINE + d.name;
            LinearLayout box = box(now ? Ui.RAISED : Ui.SURFACE), row = Ui.row(a), text = Ui.column(a);
            text.addView(Ui.text(a, d.name, 16, Ui.TEXT));
            if (!d.note.isEmpty()) text.addView(Ui.text(a, d.note, 14, Ui.DIM));
            row.addView(text, Ui.share(a, 0));
            String known = PassPage.known(a.store, d.key);
            if (!known.isEmpty()) text.addView(Ui.text(a, known, 14, Ui.ACCENT));
            TextView state = Ui.text(a, done ? T.t("Erledigt") : more.planned(title) ? T.t("Geplant") : late ? T.t("Praxis fragen") : now ? T.t("Möglich") : "", 15, now ? Ui.ACCENT : Ui.DIM);
            state.setPaddingRelative(Ui.dp(a, 10), 0, 0, 0);
            row.addView(state);
            box.addView(row);
            for (Appointment t : a.store.appointments) if (Visit.has(t.title, title)) box.addView(more.appointmentRow(t, false), Ui.full(a, 10));
            box.setOnClickListener(v -> new Popup(a).setTitle(T.t(d.name))
                    .setItems(new String[] {done ? T.t("Doch nicht erledigt") : T.t("Als erledigt markieren"), T.t("Termin eintragen")}, (x, i) -> {
                        if (i == 1) {
                            more.editAppointment(title, null);
                            return;
                        }
                        if (!a.store.checkups.remove(d.key)) a.store.checkups.add(d.key);
                        a.changed();
                    }).show());
            page.addView(box, Ui.full(a, 6));
        }
        page.addView(Ui.button(a, T.t("Quelle: Impfkalender 2026 auf infektionsschutz.de"), false, v -> more.browse(Vaccines.URL)), Ui.full(a, 14));
    }

    // ---------------------------------------------------------------- Wachstum

    void growth(LinearLayout page) {
        top(page, T.t("Wachstumskurven"), T.t("Vergleich mit den Kurven der WHO für gesunde Kinder von 0 bis 5 Jahren. Wichtig ist, dass dein Kind ungefähr seiner eigenen Linie folgt, nicht welche es ist. Kurven im gelben Heft können etwas abweichen. Beurteilen kann das nur eure Praxis."));
        if (needsBirthDay(page)) return;
        String[] names = new String[Growth.TYPES.length];
        for (int i = 0; i < names.length; i++) names[i] = Event.NAMES[Growth.TYPES[i]];
        page.addView(Ui.choice(a, names, kind, i -> {
            kind = i;
            a.render();
        }), Ui.full(a, 16));
        int type = Growth.TYPES[kind], sex = a.store.sex;
        page.addView(Ui.button(a, T.t("{0} eintragen", names[kind]), true, v -> a.edit(type)), Ui.full(a, 12));
        if (sex == 0) {
            page.addView(Ui.text(a, T.t("Die WHO hat getrennte Kurven. Welche soll gelten?"), 15, Ui.TEXT), Ui.full(a, 20));
            page.addView(Ui.choice(a, new String[] {T.t("Mädchen"), T.t("Junge")}, -1, i -> {
                a.store.sex = i + 1;
                a.changed();
            }), Ui.full(a, 8));
            spurts(page);
            return;
        }
        List<double[]> own = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        for (Event e : a.store.events) {
            if (e.type != type) continue;
            events.add(e);
            double age = Growth.age(a.store.settings, e.at, a.zone);
            if (age >= 0 && age <= 60) own.add(new double[] {age, e.value});
        }
        page.addView(new GrowthView(a, kind, sex, own, Growth.age(a.store.settings, System.currentTimeMillis(), a.zone)), Ui.full(a, 20));
        page.addView(Ui.text(a, StatsPage.support(), 14, Ui.DIM), Ui.full(a, 6));
        page.addView(Ui.text(a, T.t("{0} nach Alter in Monaten{1}. P50 ist die Mitte: Die Hälfte aller Kinder liegt darunter.", Event.UNITS[type], SleepMath.early(a.store.settings) ? T.t(", bis zwei Jahre korrigiert") : ""), 14, Ui.DIM), Ui.full(a, 6));
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            double p = Growth.percentile(Growth.z(kind, sex, Growth.age(a.store.settings, e.at, a.zone), e.value));
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            row.addView(Ui.text(a, date(e.at).format(DATE) + "  " + Event.number(e.value) + " " + Event.UNITS[type], 16, Ui.TEXT), Ui.share(a, 0));
            row.addView(Ui.text(a, Double.isNaN(p) ? "" : Growth.describe(p), 15, Ui.DIM));
            row.setOnClickListener(v -> a.edit(e));
            page.addView(row, Ui.full(a, i == events.size() - 1 ? 14 : 6));
        }
        page.addView(Ui.button(a, T.t("Quelle: WHO Child Growth Standards"), false, v -> more.browse(Growth.URL)), Ui.full(a, 14));
        spurts(page);
    }

    /** Rückblick auf mögliche Wachstumsschübe. Vorhersagen lassen sie sich nicht. */
    private void spurts(LinearLayout page) {
        Store store = a.store;
        if (!Edition.medical || store.months() >= Growth.SPURTS || !store.tracks(Track.SLEEP)) return;
        page.addView(Ui.title(a, T.t("Mögliche Wachstumsschübe")));
        page.addView(Ui.text(a, T.t("Rückblick auf Tage, an denen dein Kind deutlich mehr schlief als davor. In einer kleinen Studie mit 23 Babys fiel das oft mit einem Wachstumsschub zusammen, aber nicht immer. Vorhersagen lässt er sich nicht. Tage mit eingetragener Krankheit oder Impfung zählen nicht mit."), 14, Ui.DIM));
        List<long[]> except = new ArrayList<>(store.settings.sick);
        for (Thing t : Life.of(store.things, Thing.SHOT)) {
            long day = SleepMath.at(LocalDate.ofEpochDay(t.at), 0, a.zone);
            except.add(new long[] {day, day + 3 * SleepMath.DAY});
        }
        List<long[]> peaks = Insights.peaks(store.sleeps, except, System.currentTimeMillis());
        if (peaks.isEmpty()) page.addView(Ui.text(a, T.t("In den letzten 60 Tagen war nichts Auffälliges dabei."), 16, Ui.TEXT), Ui.full(a, 10));
        for (long[] p : peaks) {
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            box.addView(Ui.text(a, T.t("{0} bis {1}", date(p[0]).format(DATE), date(p[1]).format(DATE)), 16, Ui.TEXT));
            String grown = grown(p);
            box.addView(Ui.text(a, T.t("Bis zu {0} mehr Schlaf am Tag", Ui.span(p[2])) + (grown.isEmpty() ? "" : "\n" + grown), 14, Ui.DIM));
            page.addView(box, Ui.full(a, 8));
        }
        if (!peaks.isEmpty()) page.addView(Ui.text(a, T.t("Misst du die Größe vor und nach solchen Tagen, siehst du hier, ob dein Kind gewachsen ist."), 14, Ui.DIM), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Quelle: {0}", "Lampl, Johnson 2011"), false, v -> a.browse(Growth.SPURT)), Ui.full(a, 12));
    }

    /** Was zwischen der letzten Messung davor und der ersten danach dazukam, leer ohne Messungen in der Nähe. */
    private String grown(long[] peak) {
        Event before = null, after = null;
        for (Event e : a.store.events) {
            if (e.type != Event.HEIGHT) continue;
            if (e.at <= peak[0] + SleepMath.DAY && e.at > peak[0] - 21 * SleepMath.DAY && (before == null || e.at > before.at)) before = e;
            if (e.at >= peak[1] && e.at < peak[1] + 21 * SleepMath.DAY && (after == null || e.at < after.at)) after = e;
        }
        return before == null || after == null || after.value <= before.value ? "" : T.t("Danach {0} cm mehr gemessen", Event.number(Math.round((after.value - before.value) * 10) / 10.0));
    }

    private LocalDate date(long t) {
        return Instant.ofEpochMilli(t).atZone(a.zone).toLocalDate();
    }

    // ---------------------------------------------------------------- Beikost

    void foods(LinearLayout page) {
        top(page, T.t("Beikost-Liste"), T.t("Jedes Lebensmittel mit dem ersten Mal und dem letzten Ergebnis. Mehrere auf einmal trennst du beim Eintragen mit Komma."));
        page.addView(Ui.button(a, T.t("Beikost eintragen"), true, v -> a.edit(Event.FOOD)), Ui.full(a, 14));
        Map<String, Event> first = new LinkedHashMap<>(), last = new LinkedHashMap<>();
        Map<String, Integer> count = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (Event e : a.store.events) {
            if (e.type != Event.FOOD) continue;
            for (String part : e.text.split("[,\\n]")) {
                String name = part.trim(), key = name.toLowerCase(Locale.GERMAN);
                if (name.isEmpty()) continue;
                names.putIfAbsent(key, name);
                first.putIfAbsent(key, e);
                count.merge(key, 1, Integer::sum);
                Event before = last.get(key);
                // Eine Reaktion bleibt sichtbar, bis es ausdrücklich gut vertragen wurde.
                if (before == null || e.value != 0) last.put(key, e);
            }
        }
        if (names.isEmpty()) {
            page.addView(Ui.text(a, T.t("Hier erscheint, was dein Kind schon probiert hat."), 15, Ui.DIM), Ui.full(a, 16));
            return;
        }
        List<String> keys = new ArrayList<>(names.keySet());
        java.text.Collator order = java.text.Collator.getInstance(Locale.GERMAN);
        // Reaktionen zuerst, dann nach dem Alphabet.
        keys.sort((x, y) -> last.get(x).value == 3 != (last.get(y).value == 3) ? (last.get(x).value == 3 ? -1 : 1) : order.compare(x, y));
        page.addView(Ui.title(a, names.size() == 1 ? T.t("1 Lebensmittel") : T.t("{0} verschiedene Lebensmittel", names.size())));
        for (String k : keys) {
            Event e = last.get(k);
            int v = (int) e.value;
            LinearLayout box = box(Ui.SURFACE);
            box.addView(Ui.text(a, names.get(k), 16, v == 3 ? Ui.ACCENT : Ui.TEXT));
            box.addView(Ui.text(a, T.t("Zuerst am {0}, {1} Mal{2}", date(first.get(k).at).format(DATE), count.get(k), v > 0 && v < Event.TOLERATED.length ? ", " + (v == 3 ? T.t("Reaktion am {0}", date(e.at).format(DATE)) : Event.TOLERATED[v]) : ""), 14, Ui.DIM));
            box.setOnClickListener(x -> a.edit(e));
            page.addView(box, Ui.full(a, 6));
        }
        page.addView(Ui.text(a, T.t("Bei Atemnot oder Schwellungen im Gesicht sofort die 112 rufen. Andere Reaktionen bitte in der Praxis ansprechen."), 14, Ui.DIM), Ui.full(a, 12));
    }

    // ---------------------------------------------------------------- Babysitter

    private List<String> plan() {
        List<String> out = new ArrayList<>();
        SleepMath.Forecast f = a.store.forecast();
        boolean sleep = a.store.sees(Rights.SLEEP);
        SleepMath.Sleep last = sleep ? a.store.last() : null;
        if (last != null) out.add(last.end == 0 ? T.t("Schläft seit {0} Uhr, wach gegen {1} Uhr", Ui.clock(last.start), Ui.clock(f.wakeAt)) : T.t("Wach seit {0} Uhr", Ui.clock(last.end)));
        if (last != null) out.add(T.t("Gesamtschlaf der letzten 24 Stunden: {0}", Ui.slept(SleepMath.lastDay(a.store.sleeps, System.currentTimeMillis()))));
        if (sleep) for (SleepMath.Step s : f.plan) out.add(T.t("{0} bis {1} Uhr, wach gegen {2} Uhr", (s.night ? T.t("Müde für die Nacht etwa ") : T.t("Müde für ein Schläfchen etwa ")) + Ui.clock(s.from), Ui.clock(s.to), Ui.clock(s.wake)));
        if (sleep && f.plan.isEmpty() && a.store.settings.wish) out.add(T.t("Gewünschte Schlafenszeit {0} Uhr", Ui.clockOf(a.store.settings.bed)));
        Feeding m = Feeding.of(a.store.seenEvents(), a.store.settings, System.currentTimeMillis(), a.zone);
        if (m.last != 0) out.add(T.t("Zuletzt getrunken um {0} Uhr{1}", Ui.clock(m.last), m.next > System.currentTimeMillis() ? T.t(", wieder etwa um {0} Uhr", Ui.clock(m.next)) : ""));
        Event bottle = a.store.sees(Rights.DRINK) ? Quick.lastBottle(a.store) : null;
        if (bottle != null) out.add(T.t("Übliche Flasche: {0} ml", Event.number(bottle.value)));
        Event sick = a.store.sees(Rights.SICK) ? a.store.sickNow() : null;
        if (sick != null) out.add(T.t("Gerade krank: {0}", sick.text));
        // Den Tagesplan bekommt die Betreuung.
        List<Appointment> open = new ArrayList<>(a.store.seenAppointments());
        open.removeIf(t -> t.secret);
        for (Alarm x : Alarm.upcoming(open, a.store.seenEvents(), System.currentTimeMillis(), a.zone)) {
            if (!x.medicine.isEmpty() && x.at < System.currentTimeMillis() + SleepMath.DAY) out.add(T.t("Medikament {0} wieder um {1} Uhr", x.title, Ui.clock(x.at)));
        }
        return out;
    }

    void sitter(LinearLayout page) {
        String name = a.store.name.isEmpty() ? T.t("euer Baby") : a.store.name;
        top(page, T.t("Für den Babysitter"), T.t("Alles Wichtige zu {0}, Stand {1} Uhr.", name, Ui.clock(System.currentTimeMillis())));
        if (needsBirthDay(page)) return;
        page.addView(Ui.title(a, T.t("Heute")));
        LinearLayout box = box(Ui.SURFACE);
        for (String s : plan()) box.addView(Ui.text(a, s, 17, Ui.TEXT), Ui.full(a, 4));
        page.addView(box);
        page.addView(Ui.text(a, T.t("Die Zeiten sind geschätzt. Gähnen und Augenreiben zählen mehr."), 14, Ui.DIM), Ui.full(a, 6));
        if (!a.store.sitter[3].isEmpty()) {
            page.addView(Ui.title(a, T.t("Hinweise")));
            page.addView(Ui.text(a, a.store.sitter[3], 17, Ui.TEXT));
        }
        List<String> about = AboutPage.sitter(a.store);
        if (!about.isEmpty()) page.addView(Ui.title(a, T.t(AboutPage.NAME)));
        for (String s : about) page.addView(Ui.text(a, s, 17, Ui.TEXT), Ui.full(a, 4));
        page.addView(Ui.title(a, T.t("Nummern")));
        number(page, T.t("Notruf"), "112");
        String[] short_ = {T.t("Eltern"), T.t("Kinderarztpraxis"), T.t("Giftnotruf")};
        for (int i = 0; i < short_.length; i++) if (!a.store.sitter[i].isEmpty()) number(page, short_[i], a.store.sitter[i]);
        number(page, T.t("Ärztlicher Bereitschaftsdienst"), "116 117");
        page.addView(Ui.button(a, T.t("Nummern und Hinweise ändern"), false, v -> editSitter()), Ui.full(a, 14));
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> {
            List<String> t = new ArrayList<>();
            t.add(T.t("Für heute mit {0}:", name));
            t.addAll(plan());
            if (!a.store.sitter[3].isEmpty()) t.add(T.t("Hinweise: {0}", a.store.sitter[3]));
            t.addAll(about);
            for (int i = 0; i < short_.length; i++) if (!a.store.sitter[i].isEmpty()) t.add(short_[i] + ": " + a.store.sitter[i]);
            t.add(T.t("Notruf: 112, ärztlicher Bereitschaftsdienst: 116 117"));
            a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, String.join("\n", t)), T.t("Plan teilen")));
        }), Ui.full(a, 8));
    }

    private void number(LinearLayout page, String name, String number) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 15), Ui.dp(a, 16), Ui.dp(a, 15));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.addView(Ui.text(a, name, 16, Ui.TEXT), Ui.share(a, 0));
        TextView n = Ui.text(a, number, 17, Ui.ACCENT);
        n.setGravity(Gravity.END);
        row.addView(n);
        row.setContentDescription(T.t("{0} anrufen, {1}", name, number));
        row.setOnClickListener(v -> more.dial(number.replaceAll("[^0-9+]", "")));
        page.addView(row, Ui.full(a, 6));
    }

    private void editSitter() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText[] fields = new EditText[SITTER.length];
        for (int i = 0; i < fields.length; i++) {
            box.addView(Ui.text(a, SITTER[i], 14, Ui.DIM), Ui.full(a, i == 0 ? 0 : 10));
            fields[i] = more.field("", a.store.sitter[i]);
            fields[i].setContentDescription(T.t(SITTER[i]));
            fields[i].setInputType(i < 3 ? InputType.TYPE_CLASS_PHONE : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            box.addView(fields[i]);
        }
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new Popup(a).setTitle(T.t("Für den Babysitter")).setView(s).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    for (int i = 0; i < fields.length; i++) a.store.sitter[i] = fields[i].getText().toString().trim();
                    a.changed();
                }).show();
    }

    // ---------------------------------------------------------------- Zeitumstellung und Reise

    private void travel(long day, long back, int jump) {
        Shift s = a.store.shift;
        s.day = day;
        s.jump = jump;
        s.step = Shift.step(jump);
        s.plan(LocalDate.now(a.zone).toEpochDay());
        s.readBack(back);
        a.changed();
    }

    /** Hinweis für heute, solange ein Plan läuft oder die Zeitumstellung in einer Woche ist, sonst null. */
    String shiftToday() {
        long today = LocalDate.now(a.zone).toEpochDay();
        Shift s = a.store.shift;
        if (s.day != SleepMath.NO_DAY && today <= s.last()) {
            int o = s.offset(today);
            return o == 0 ? null : T.t("Heute gegen {0} Uhr ins Bett, statt {1}.", Ui.clockOf(a.store.settings.shifted(o).bed), Ui.clockOf(a.store.settings.bed));
        }
        Shift n = Shift.next(System.currentTimeMillis(), a.zone);
        if (n == null || n.day - today > 6 || n.day <= today || n.day == s.day) return null;
        return T.t("Am {0} wird die Uhr umgestellt. Tippe für einen Plan in kleinen Schritten.", LocalDate.ofEpochDay(n.day).format(DATE));
    }

    void shift(LinearLayout page) {
        top(page, Beta.name("Zeitumstellung und Reise"), T.t("Die App verschiebt die Bettzeit jeden Tag ein wenig, damit der Wechsel leichter fällt. Aufstehen, Mahlzeiten und Schläfchen wandern am besten mit."));
        Beta.note(a, page, "Zeitumstellung und Reise");
        if (needsBirthDay(page)) return;
        Shift s = a.store.shift;
        long today = LocalDate.now(a.zone).toEpochDay();
        if (s.day != SleepMath.NO_DAY && today <= Math.max(s.returns() ? s.back : s.day, s.last())) {
            page.addView(Ui.title(a, T.t("Euer Plan")));
            for (long d = Math.max(today, s.first()); d <= Math.max(s.returns() ? s.back : s.day, s.last()); d++) {
                // Auf einer langen Reise reichen die Tage, an denen sich etwas ändert.
                if (s.offset(d) == 0 && d != today && d != s.day && !(s.returns() && d == s.back)) {
                    if (s.offset(d - 1) != 0 || d - 1 == s.day) page.addView(Ui.text(a, T.t("Danach gilt die übliche Bettzeit."), 14, Ui.DIM), Ui.full(a, 6));
                    continue;
                }
                LinearLayout row = Ui.row(a);
                row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
                row.setBackground(Ui.box(a, d == today ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
                row.addView(Ui.text(a, LocalDate.ofEpochDay(d).format(DAY) + (d == s.day ? T.t(", neue Uhrzeit") : s.returns() && d == s.back ? T.t(", wieder zu Hause") : ""), 16, Ui.TEXT), Ui.share(a, 0));
                row.addView(Ui.text(a, T.t("Bettzeit {0}", Ui.clockOf(a.store.settings.shifted(s.offset(d)).bed)), 16, d == today ? Ui.ACCENT : Ui.TEXT));
                page.addView(row, Ui.full(a, 6));
            }
            page.addView(Ui.text(a, T.t("Die Zeiten gelten nach der Uhr am jeweiligen Tag. Solange der Plan läuft, rechnet auch die App damit."), 14, Ui.DIM), Ui.full(a, 8));
            page.addView(Ui.button(a, T.t("Plan beenden"), false, v -> {
                s.day = s.back = SleepMath.NO_DAY;
                a.changed();
            }), Ui.full(a, 12));
            return;
        }
        Shift n = Shift.next(System.currentTimeMillis(), ZoneId.systemDefault());
        if (n != null) {
            page.addView(Ui.title(a, T.t("Nächste Zeitumstellung")));
            page.addView(Ui.text(a, T.t("Am {0}{1}. Der Plan beginnt am {2} mit {3} Minuten am Tag.", LocalDate.ofEpochDay(n.day).format(DATE), n.jump > 0 ? T.t(" wird die Uhr vorgestellt") : T.t(" wird die Uhr zurückgestellt"), LocalDate.ofEpochDay(n.first()).format(DATE), n.step), 15, Ui.TEXT));
            page.addView(Ui.button(a, T.t("Plan starten"), true, v -> {
                s.read(n.text());
                s.back = SleepMath.NO_DAY;
                a.changed();
            }), Ui.full(a, 10));
        }
        page.addView(Ui.title(a, T.t("Reise in eine andere Zeitzone")));
        boolean[] ahead = {true};
        page.addView(Ui.text(a, T.t("Dort ist es"), 14, Ui.DIM));
        page.addView(Ui.choice(a, new String[] {T.t("später als hier"), T.t("früher als hier")}, 0, i -> ahead[0] = i == 0), Ui.full(a, 6));
        // In halben Stunden, weil einige Länder dazwischen liegen, zum Beispiel Indien.
        SeekBar bar = new SeekBar(a);
        TextView hours = Ui.text(a, "", 16, Ui.TEXT);
        bar.setMax(23);
        bar.setMinimumHeight(Ui.dp(a, 48));
        Runnable show = () -> {
            int half = bar.getProgress() + 1;
            hours.setText((half == 2 ? T.t("Zeitunterschied: 1 Stunde") : T.t("Zeitunterschied: {0} Stunden", new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(T.locale())).format(half / 2.0))));
            bar.setContentDescription(hours.getText());
        };
        bar.setProgress(1);
        show.run();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                show.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        page.addView(hours, Ui.full(a, 14));
        LinearLayout line = Ui.row(a);
        line.addView(Attach.round(a, R.drawable.ic_remove, "Eine halbe Stunde weniger", () -> {
            bar.setProgress(Math.max(0, bar.getProgress() - 1));
            show.run();
        }), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        line.addView(bar, Ui.share(a, 6));
        line.addView(Attach.round(a, R.drawable.ic_add, "Eine halbe Stunde mehr", () -> {
            bar.setProgress(Math.min(23, bar.getProgress() + 1));
            show.run();
        }), Attach.size(a));
        page.addView(line, Ui.full(a, 4));
        page.addView(Ui.text(a, T.t("Wie lange seid ihr dort?"), 16, Ui.TEXT), Ui.full(a, 14));
        int[] stay = {0};
        page.addView(Ui.grid(a, new String[] {T.t("1 Woche"), T.t("2 Wochen"), T.t("Beliebig"), T.t("Ohne Rückreise")}, 0, i -> stay[0] = i), Ui.full(a, 6));
        page.addView(Ui.button(a, T.t("Reisetag wählen"), true, v -> a.pickFuture(day -> {
            int jump = (bar.getProgress() + 1) * (ahead[0] ? 30 : -30);
            if (stay[0] != 2) {
                travel(day, stay[0] == 3 ? SleepMath.NO_DAY : day + (stay[0] + 1) * 7, jump);
                return;
            }
            a.toast("Wähle jetzt den Tag der Rückreise.");
            a.pickFuture(back -> {
                if (back <= day) a.toast("Die Rückreise muss nach der Hinreise liegen.");
                else travel(day, back, jump);
            });
        })), Ui.full(a, 12));
        page.addView(Ui.text(a, T.t("Mit Rückreise plant die App auch den Weg zurück in den Alltag. Bei mehr als sechs Stunden Unterschied geht es am Ziel gleich in die Nähe der Ortszeit und dann eine Stunde am Tag weiter."), 14, Ui.DIM), Ui.full(a, 8));
        page.addView(Ui.text(a, T.t("Bei Reisen von wenigen Tagen ist es oft einfacher, bei der Zeit von zu Hause zu bleiben."), 14, Ui.DIM), Ui.full(a, 8));
    }
}
