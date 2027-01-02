package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Müllkalender, je Familie einer oder mehrere, etwa für Zuhause und für Oma: welche Tonne wann dran ist, mit Erinnerung am Abend vorher. */
final class BinPage {
    static final String NAME = "Müllkalender";
    private static final int WEEKS = 6, FIRST = 8;
    private static final int[] RHYTHM = {1, 2, 3, 4, 0};
    private final MainActivity a;
    private boolean more;
    /** Für welchen Abfallkalender gerade eine Datei gesucht wird, null = danach fragen. */
    private String target;

    BinPage(MainActivity a) {
        this.a = a;
    }

    private long now() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private static boolean ticks(Store s) {
        return Role.level(s.role, s.rights, Thing.BIN) >= Rights.TICK;
    }

    // ---------------------------------------------------------------- Für andere Seiten

    /** Alle Tonnen aller Familien, die dieses Handy sehen darf. */
    List<Thing> things() {
        List<Thing> l = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (s.sees(Rights.BINS)) l.addAll(Bins.shown(a, f, s.things));
        }
        return l;
    }

    boolean any() {
        return !things().isEmpty();
    }

    List<Thing> on(long day) {
        List<Thing> l = Bins.all(things());
        l.removeIf(t -> !Bins.on(t, day));
        return l;
    }

    /** Für „Heute“: was heute oder morgen abgeholt wird und noch nicht draußen steht, null = nichts. */
    String soon() {
        List<String> l = new ArrayList<>();
        for (long d = now(); d <= now() + 1; d++) {
            long day = d;
            List<Thing> on = on(d);
            on.removeIf(t -> Bins.out(t, day));
            if (!on.isEmpty()) l.add(a.life.day(d) + ": " + Bins.names(on, d));
        }
        return l.isEmpty() ? null : String.join("\n", l);
    }

    /** Die nächste Abholung, null = keine bekannt. */
    String next() {
        for (Map.Entry<Long, List<Thing>> e : Bins.ahead(things(), now(), 62).entrySet()) return a.life.day(e.getKey()) + ": " + Bins.names(e.getValue(), e.getKey());
        return null;
    }

    private SharedPreferences prefs() {
        return a.getSharedPreferences("dates", Context.MODE_PRIVATE);
    }

    /** Ob es etwas zu zeigen gibt, das die Elternsperre nicht verbirgt. */
    boolean here() {
        return ParentLock.veil(a, MainActivity.BINS, "").isEmpty() && any();
    }

    /** Ob „Alle Termine“ die Abholungen zeigt, je Handy. */
    boolean linked() {
        return prefs().getBoolean("bins", true) && here();
    }

    void lines(LinearLayout page, long day, List<Thing> bins) {
        for (Thing t : bins) quiet(page, Bins.name(t) + (Bins.note(t, day).isEmpty() ? "" : "\n" + Bins.note(t, day)));
    }

    /** Jede Abholung dieser Tonnen einzeln, für die Suche und die Listen in „Alle Termine“. */
    void hits(List<DateFind.Hit> l, List<Thing> bins, long from, long to) {
        for (Map.Entry<Long, List<Thing>> e : Bins.ahead(bins, from, (int) (to - from) + 1).entrySet()) for (Thing t : e.getValue())
            l.add(new DateFind.Hit(e.getKey(), Bins.label(t) + " " + T.t(Bins.KINDS[Bins.kind(t)]) + " " + T.t("Müllabfuhr") + " " + T.t(NAME) + " " + Bins.note(t, e.getKey()), page -> a.life.line(page, Bins.name(t), Bins.note(t, e.getKey()).isEmpty() ? T.t("Müllabfuhr") : Bins.note(t, e.getKey()), "", () -> a.open(MainActivity.BINS))));
    }

    private void quiet(LinearLayout page, String text) {
        TextView t = Ui.text(a, text, 14, Ui.DIM);
        t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        t.setOnClickListener(v -> a.open(MainActivity.BINS));
        page.addView(t, Ui.full(a, 2));
    }

    // ---------------------------------------------------------------- Die Seite

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> {
            more = false;
            a.back();
        }));
        a.team.switcher(page);
        Store s = a.team.home();
        if (!s.sees(Rights.BINS)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        boolean may = s.can(Rights.BINS), ticks = ticks(s);
        a.life.head(page, NAME, T.t("Welche Tonne wann abgeholt wird, für alle in dieser Familie."));
        List<Thing> all = Bins.all(s.things);
        if (may) {
            page.addView(Ui.button(a, T.t("Tonne hinzufügen"), true, v -> edit(s, null)), Ui.full(a, 14));
            page.addView(Ui.button(a, "📥  " + T.t("Aus einer Kalenderdatei (.ics)"), false, v -> pick(null)), Ui.full(a, 8));
            a.life.hint(page, T.t("Die Kalenderdatei wird nur auf diesem Gerät gelesen. Die App lädt dafür nichts herunter."));
        }
        List<String> cals = Bins.cals(all);
        boolean several = cals.size() > 1;
        if (may && Bins.yearly(a, s.role, !all.isEmpty())) for (String cal : all.isEmpty() ? java.util.Collections.singletonList("") : cals) {
            int year = Bins.shows(a, s.id, cal) ? Bins.missing(Bins.of(all, cal), LocalDate.now(a.zone)) : 0;
            if (year > 0) a.card(T.t(Bins.NEW) + (several ? " (" + Bins.title(cal) + ")" : ""), T.t("Für {0} ist noch keine Abholung eingetragen. Lies die neue Datei eures Entsorgers ein oder trage die Tage von Hand ein.", year + "") + " " + T.t("Tage, die schon drin sind, bleiben erhalten."), () -> pick(cal));
        }
        if (may && !several) site(page, s, cals.isEmpty() ? "" : cals.get(0));
        if (all.isEmpty()) {
            if (may) yearly(page, s, false);
            a.life.hint(page, T.t("Noch keine Tonne eingetragen. Viele Städte und Entsorger bieten ihren Abfallkalender als Datei mit der Endung .ics an."));
            return;
        }
        page.addView(Ui.title(a, T.t("Nächste Abholungen")));
        Map<Long, List<Thing>> ahead = Bins.ahead(Bins.shown(a, s.id, s.things), now(), more ? Bins.AHEAD : WEEKS * 7);
        int shown = 0;
        for (Map.Entry<Long, List<Thing>> e : ahead.entrySet()) {
            if (shown >= FIRST && !more) break;
            long day = e.getKey();
            page.addView(Ui.text(a, a.life.day(day) + (day - now() < 2 ? ", " + LocalDate.ofEpochDay(day).format(T.date("EEEE, d. MMMM")) : ""), 15, day - now() < 2 ? Ui.ACCENT : Ui.TEXT), Ui.full(a, 12));
            for (Thing t : e.getValue()) {
                String note = Bins.note(t, day), more = note.isEmpty() ? "" : note + "\n";
                boolean bring = Bins.kind(t) == Bins.BRING, out = Bins.out(t, day);
                Runnable menu = may ? () -> menu(s, t, day) : null;
                // Abhaken lohnt erst kurz vorher.
                if (ticks && day - now() < 2) a.life.tick(page, Bins.name(t), more + (bring ? out ? T.t("Erledigt") : T.t("Noch hinbringen") : out ? T.t("Steht draußen") : T.t("Noch rausstellen")), out, () -> save(s, t, x -> x.count = Bins.out(x, day) ? 0 : (int) day), menu);
                else a.life.line(page, Bins.name(t), note, may ? "›" : "", menu);
            }
            shown++;
        }
        if (ahead.isEmpty()) a.life.hint(page, T.t("In den nächsten Wochen ist keine Abholung bekannt. Trag einen Rhythmus ein oder lies die Datei für das neue Jahr ein."));
        else if (!more) page.addView(Ui.button(a, T.t("Alle anzeigen"), false, v -> {
            more = true;
            a.render();
        }), Ui.full(a, 10));
        boolean first = true;
        for (Thing t : all) {
            long day = Bins.last(t, now());
            if (day < 0) continue;
            if (first) page.addView(Ui.title(a, T.t("Zuletzt abgeholt")));
            first = false;
            a.life.line(page, "✓ " + Bins.name(t), a.life.day(day) + (may ? "\n" + T.t("Nicht abgeholt? Tippe für einen neuen Tag.") : ""), "", may ? () -> a.pickDay(now() + 1, now(), now() + Bins.AHEAD, to -> save(s, t, x -> Bins.again(x, to, now()))) : null);
        }
        page.addView(Ui.title(a, T.t("Eure Tonnen")));
        for (String cal : cals) {
            if (several) a.life.line(page, "🏠  " + Bins.title(cal), Bins.shows(a, s.id, cal) ? T.t("Umbenennen, Internetseite oder ausblenden") : T.t("Auf diesem Handy ausgeblendet, ohne Erinnerung"), "⋯", () -> calendar(s, cal));
            for (Thing t : Bins.of(all, cal)) {
                long last = Bins.next(t, now());
                TreeSet<Long> days = Bins.days(t, '+');
                String below = t.value > 0 ? rhythm((int) t.value) : last < 0 ? T.t("Keine Abholung mehr bekannt") : T.t("Einzelne Tage, der letzte am {0}", LifePage.date(days.last()));
                a.life.line(page, Bins.name(t), below, may ? "›" : "", may ? () -> edit(s, t) : null);
            }
        }
        if (may && !several) a.life.hint(page, T.t("Für eine zweite Adresse, zum Beispiel bei Oma oder in der Ferienwohnung, lies einfach die nächste Datei ein und wähle „Weiterer Abfallkalender“."));
        remind(page, s);
        if (may) yearly(page, s, true);
        if (a.team.opens(MainActivity.DATES)) {
            page.addView(Ui.text(a, T.t("In „Alle Termine“ zeigen"), 15, Ui.TEXT), Ui.full(a, 18));
            page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, prefs().getBoolean("bins", true) ? 0 : 1, i -> prefs().edit().putBoolean("bins", i == 0).apply()), Ui.full(a, 6));
            page.addView(Ui.button(a, "📅  " + T.t("Kalender öffnen"), false, v -> a.open(MainActivity.DATES)), Ui.full(a, 8));
        }
        a.life.hint(page, T.t("Maßgeblich ist der Kalender eures Entsorgers. An Feiertagen verschiebt sich die Abholung oft, das trägst du hier selbst nach."));
    }

    private void yearly(LinearLayout page, Store s, boolean any) {
        page.addView(Ui.text(a, T.t("Ab November jede Woche an den neuen Abfallkalender erinnern"), 15, Ui.TEXT), Ui.full(a, 18));
        page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, Bins.yearly(a, s.role, any) ? 0 : 1, i -> yearly(i == 0)), Ui.full(a, 6));
        a.life.hint(page, T.t("Der Hinweis kommt samstags, nur auf diesem Handy, und hört auf, sobald die Tage für das neue Jahr eingetragen sind. Ein fester Rhythmus läuft ohne neue Datei weiter."));
    }

    /** Was sich an einem von mehreren Abfallkalendern einstellen lässt. */
    private void calendar(Store s, String cal) {
        boolean may = s.can(Rights.BINS), on = Bins.shows(a, s.id, cal);
        List<String> names = new ArrayList<>();
        List<Runnable> todo = new ArrayList<>();
        names.add(on ? T.t("Auf diesem Handy ausblenden") : T.t("Auf diesem Handy wieder zeigen"));
        todo.add(() -> {
            Bins.shows(a, s.id, cal, !on);
            ReminderReceiver.schedule(a, a.store);
            a.render();
        });
        if (may) {
            names.add(T.t("Neue Datei einlesen"));
            todo.add(() -> pick(cal));
            names.add(T.t("Umbenennen"));
            todo.add(() -> ask(T.t("Umbenennen"), Bins.title(cal), name -> rename(s, cal, name)));
            String at = Bins.site(a, s.id, cal);
            if (!at.isEmpty()) {
                names.add(T.t("Seite eures Entsorgers öffnen"));
                todo.add(() -> a.browse(at));
            }
            names.add(at.isEmpty() ? T.t("Internetseite eures Entsorgers merken") : T.t("Internetseite ändern"));
            todo.add(() -> site(s, cal, at));
            names.add(T.t("Diesen Abfallkalender löschen"));
            todo.add(() -> new Popup(a).setTitle(Bins.title(cal)).setMessage(T.t("Alle Tonnen dieses Abfallkalenders werden für die ganze Familie gelöscht.")).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
                Store now = a.team.store(s.id);
                now.things.removeAll(Bins.of(now.things, cal));
                a.changed(now);
            }).show());
        }
        new Popup(a).setTitle(Bins.title(cal)).setItems(names.toArray(new String[0]), (d, i) -> todo.get(i).run()).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void rename(Store s, String from, String to) {
        if (to.equalsIgnoreCase(Bins.title(from)) && from.isEmpty()) return;
        Bins.shows(a, s.id, to, Bins.shows(a, s.id, from));
        String at = Bins.site(a, s.id, from);
        if (!at.isEmpty()) Bins.site(a, s.id, to, at);
        Store now = a.team.store(s.id);
        Bins.rename(now.things, from, to);
        a.changed(now);
    }

    /** Fragt nach dem Namen für einen Abfallkalender. „Zuhause“ ist immer der erste. */
    private void ask(String title, String old, java.util.function.Consumer<String> done) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Oma oder Ferienwohnung"), old);
        box.addView(name);
        a.life.show(title, box, () -> {
            String n = LifePage.get(name).replaceAll("\\s+", " ").trim();
            if (n.length() > 30) n = n.substring(0, 30).trim();
            if (!n.isEmpty()) done.accept(n.equalsIgnoreCase(T.t(Bins.HOME)) ? "" : n);
        }, null);
    }

    /** Zu welchem Abfallkalender etwas gehört. Ein neuer bekommt gleich einen Namen. */
    private void choose(String title, List<String> cals, java.util.function.Consumer<String> done) {
        List<String> names = new ArrayList<>();
        for (String c : cals) names.add("🏠  " + Bins.title(c));
        names.add("➕  " + T.t("Weiterer Abfallkalender"));
        new Popup(a).setTitle(title).setItems(names.toArray(new String[0]), (d, i) -> {
            if (i < cals.size()) done.accept(cals.get(i));
            else ask(T.t("Weiterer Abfallkalender"), "", done);
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void pick(String cal) {
        target = cal;
        a.pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), MainActivity.OPEN_BINS);
    }

    void yearly(boolean on) {
        Bins.yearly(a, on);
        if (on) a.askNotifications();
        ReminderReceiver.schedule(a, a.store);
        a.render();
    }

    /** Für „Heute“, am Wochenende: Der neue Kalender fehlt noch. null = nichts zu tun. */
    String fresh() {
        LocalDate day = LocalDate.now(a.zone);
        if (day.getDayOfWeek().getValue() < 6) return null;
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (!s.can(Rights.BINS) || !Bins.yearly(a, s.role, !Life.of(s.things, Thing.BIN).isEmpty())) continue;
            List<String> cals = Bins.cals(s.things);
            for (String cal : cals.isEmpty() ? java.util.Collections.singletonList("") : cals) {
                int year = Bins.shows(a, f, cal) ? Bins.missing(Bins.of(s.things, cal), day) : 0;
                if (year > 0) return T.t("Für {0} fehlen noch die Abholungen. Tippe, um den Kalender einzulesen.", year + "") + (cals.size() > 1 ? " (" + Bins.title(cal) + ")" : "");
            }
        }
        return null;
    }

    /** Die Seite, auf der es die Datei gibt. Jedes Jahr dieselbe, deshalb merkt sich das Handy sie. */
    private void site(LinearLayout page, Store s, String cal) {
        String at = Bins.site(a, s.id, cal);
        page.addView(Ui.button(a, "🌐  " + (at.isEmpty() ? T.t("Internetseite eures Entsorgers merken") : T.t("Seite eures Entsorgers öffnen")), false, v -> {
            if (at.isEmpty()) site(s, cal, at);
            else new Popup(a).setItems(new String[] {T.t("Öffnen"), T.t("Ändern")}, (d, i) -> {
                if (i == 0) a.browse(at);
                else site(s, cal, at);
            }).setNegativeButton(T.t("Abbrechen"), null).show();
        }), Ui.full(a, 8));
    }

    private void site(Store store, String cal, String old) {
        LinearLayout box = a.life.form();
        EditText text = a.field("https://", old);
        text.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(Ui.text(a, T.t("Dort gibt es jedes Jahr die neue Datei. Die Adresse bleibt nur auf diesem Handy."), 14, Ui.DIM));
        box.addView(text, Ui.full(a, 10));
        a.life.show(T.t("Internetseite eures Entsorgers"), box, () -> {
            String s = LifePage.get(text);
            if (!s.isEmpty() && !s.matches("(?i)https?://.*")) s = "https://" + s;
            if (!s.isEmpty() && !s.matches("(?i)https?://[^\\s/]+\\.[^\\s]+")) {
                a.toast(T.t("Das ist keine Internetadresse."));
                return;
            }
            Bins.site(a, store.id, cal, s);
            a.render();
        }, null);
    }

    private void remind(LinearLayout page, Store s) {
        int at = Bins.time(a, s.role);
        page.addView(Ui.text(a, T.t("Am Abend vorher erinnern, nur auf diesem Handy"), 15, Ui.TEXT), Ui.full(a, 18));
        page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, at >= 0 ? 0 : 1, i -> remind(s, i == 0 ? Bins.USUAL : Bins.OFF)), Ui.full(a, 6));
        if (at >= 0) page.addView(Ui.button(a, "🔔  " + T.t("Um {0} Uhr", clock(at)), false, v -> new android.app.TimePickerDialog(a, (x, h, m) -> remind(s, h * 60 + m), at / 60, at % 60, true).show()), Ui.full(a, 8));
    }

    private static String clock(int minutes) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private void remind(Store s, int minutes) {
        Bins.time(a, s.role, minutes);
        if (minutes >= 0) a.askNotifications();
        ReminderReceiver.schedule(a, a.store);
        a.render();
    }

    private static String rhythm(int weeks) {
        return weeks == 0 ? T.t("Nur einzelne Tage") : weeks == 1 ? T.t("Jede Woche") : T.t("Alle {0} Wochen", weeks);
    }

    /** Der Abgleich kann den Eintrag inzwischen ersetzt haben, deshalb noch einmal suchen. */
    private void save(Store s, Thing old, java.util.function.Consumer<Thing> change) {
        Store now = a.team.store(s.id);
        for (Thing t : now.things) if (t.id.equals(old.id) && t.kind.equals(Thing.BIN)) {
            change.accept(t);
            a.changed(now);
            return;
        }
    }

    private void menu(Store s, Thing t, long day) {
        new Popup(a).setTitle(Bins.name(t) + ", " + LocalDate.ofEpochDay(day).format(T.date("EE d.M."))).setItems(new String[] {T.t("Auf einen anderen Tag verschieben"), T.t("Fällt aus"), T.t("Ort, Uhrzeit oder Hinweis"), T.t("Tonne ändern")}, (d, i) -> {
            if (i == 0) a.pickDay(day, now(), now() + Bins.AHEAD, to -> save(s, t, x -> {
                if (to != day) Bins.move(x, day, to, now());
            }));
            else if (i == 1) save(s, t, x -> Bins.move(x, day, -1, now()));
            else if (i == 2) note(s, t, day);
            else edit(s, t);
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void note(Store s, Thing t, long day) {
        LinearLayout box = a.life.form();
        EditText text = a.life.lines(T.t("Ort, Uhrzeit oder Hinweis"), Bins.note(t, day));
        box.addView(text);
        a.life.show(Bins.name(t) + ", " + LocalDate.ofEpochDay(day).format(T.date("EE d.M.")), box, () -> save(s, t, x -> Bins.note(x, day, LifePage.get(text))), null);
    }

    private void edit(Store s, Thing old) {
        LinearLayout box = a.life.form();
        int[] kind = {old == null ? 0 : Bins.kind(old)}, weeks = {old == null ? 2 : (int) old.value};
        long[] first = {old == null ? now() + 1 : Math.max(0, old.value > 0 && Bins.next(old, now()) >= 0 && Bins.days(old, '+').isEmpty() ? Bins.next(old, now()) : old.at)};
        boolean[] changed = {old == null};
        EditText name = a.field(T.t("Name"), old == null ? T.t(Bins.KINDS[0]) : T.t(old.title));
        String[] kinds = new String[Bins.KINDS.length], often = new String[RHYTHM.length];
        for (int i = 0; i < kinds.length; i++) kinds[i] = Bins.ICONS[i] + " " + T.t(Bins.KINDS[i]);
        int start = RHYTHM.length - 1;
        for (int i = 0; i < often.length; i++) {
            often[i] = rhythm(RHYTHM[i]);
            if (RHYTHM[i] == weeks[0]) start = i;
        }
        box.addView(Ui.grid(a, kinds, kind[0], i -> {
            // Ein selbst gewählter Name bleibt.
            if (LifePage.get(name).isEmpty() || LifePage.get(name).equals(T.t(Bins.KINDS[kind[0]]))) name.setText(T.t(Bins.KINDS[i]));
            kind[0] = i;
        }));
        box.addView(name, Ui.full(a, 10));
        List<String> cals = Bins.cals(s.things);
        String[] cal = {old == null ? cals.isEmpty() ? "" : cals.get(0) : Bins.cal(old)};
        if (!cals.isEmpty()) {
            TextView[] which = {null};
            which[0] = Ui.button(a, "🏠  " + T.t("Abfallkalender: {0}", Bins.title(cal[0])), false, v -> choose(T.t("Zu welchem Abfallkalender gehört die Tonne?"), cals, c -> {
                cal[0] = c;
                which[0].setText("🏠  " + T.t("Abfallkalender: {0}", Bins.title(c)));
            }));
            box.addView(which[0], Ui.full(a, 8));
        }
        box.addView(Ui.text(a, T.t("Wie oft?"), 14, Ui.DIM), Ui.full(a, 14));
        TextView[] day = {null};
        Runnable show = () -> day[0].setText("📅  " + (weeks[0] > 0 ? T.t("Nächste Abholung: {0}", full(first[0])) : old != null && old.value == 0 ? T.t("Weiteren Tag hinzufügen") : T.t("Tag: {0}", full(first[0]))));
        long[] extra = {-1};
        day[0] = Ui.button(a, "", false, v -> a.pickDay(first[0], now(), now() + Bins.AHEAD, d -> {
            first[0] = d;
            changed[0] = true;
            if (weeks[0] == 0 && old != null && old.value == 0) {
                extra[0] = d;
                day[0].setText("📅  " + T.t("Kommt dazu: {0}", full(d)));
            } else show.run();
        }));
        box.addView(Ui.grid(a, often, start, i -> {
            changed[0] |= weeks[0] != RHYTHM[i];
            weeks[0] = RHYTHM[i];
            show.run();
        }), Ui.full(a, 6));
        show.run();
        box.addView(day[0], Ui.full(a, 10));
        AlertDialog[] dialog = {null};
        if (old != null && old.value > 0 && !old.log.isEmpty()) box.addView(Ui.button(a, T.t("Verschobene und ausgefallene Tage zurücksetzen"), false, v -> {
            dialog[0].dismiss();
            save(s, old, x -> x.log = "");
        }), Ui.full(a, 8));
        dialog[0] = a.life.show(old == null ? T.t("Tonne hinzufügen") : T.t("Tonne ändern"), box, () -> {
            String title = LifePage.get(name).isEmpty() ? T.t(Bins.KINDS[kind[0]]) : LifePage.get(name);
            java.util.function.Consumer<Thing> fill = t -> {
                // Ein unveränderter Vorschlag bleibt übersetzbar.
                t.title = title.equals(T.t(Bins.KINDS[kind[0]])) ? Bins.KINDS[kind[0]] : old != null && title.equals(T.t(old.title)) ? old.title : title;
                t.state = kind[0];
                Bins.cal(t, cal[0]);
                if (!changed[0]) return;
                if (weeks[0] > 0) {
                    t.at = first[0];
                    t.log = "";
                } else {
                    TreeSet<Long> days = t.value == 0 ? Bins.days(t, '+') : new TreeSet<>();
                    if (old == null || old.value > 0) days.add(first[0]);
                    else if (extra[0] >= 0) days.add(extra[0]);
                    Bins.days(t, days, new TreeSet<>(), now());
                    if (!days.isEmpty()) t.at = days.first();
                }
                t.value = weeks[0];
                t.count = 0;
            };
            if (old != null) {
                save(s, old, fill);
                return;
            }
            Store now = a.team.store(s.id);
            Thing t = a.life.make(Thing.BIN, "");
            t.by = now.me;
            fill.accept(t);
            now.things.add(t);
            a.changed(now);
            if (Bins.time(a, now.role) >= 0) a.askNotifications();
        }, old == null ? null : () -> {
            Store now = a.team.store(s.id);
            now.things.removeIf(t -> t.id.equals(old.id));
            a.changed(now);
        });
    }

    private static String full(long day) {
        return LocalDate.ofEpochDay(day).format(T.date("EEEE, d. MMMM yyyy"));
    }

    // ---------------------------------------------------------------- Kalenderdatei

    void open(Uri uri) throws IOException {
        Store s = a.team.home();
        if (!s.can(Rights.BINS)) return;
        List<Ics.Found> found = IcsForm.read(a, uri);
        if (found != null) take(found);
    }

    /** Ob „Alle Termine“ einen Abfallkalender hierher geben kann. */
    boolean takes() {
        return a.team.home().can(Rights.BINS);
    }

    void take(List<Ics.Found> found) {
        Store s = a.team.home();
        List<Thing> l = Bins.read(found, now(), a.zone);
        if (l.isEmpty()) {
            a.toast(T.t("In dieser Datei stehen keine kommenden Termine."));
            return;
        }
        String[] names = new String[l.size()];
        boolean[] on = new boolean[names.length];
        for (int i = 0; i < names.length; i++) {
            Thing t = l.get(i);
            names[i] = Bins.name(t) + "\n" + T.t("Abholungen: {0}, die nächste am {1}", Bins.days(t, '+').size(), full(t.at)) + (Bins.note(t, t.at).isEmpty() ? "" : "\n" + Bins.note(t, t.at));
            on[i] = true;
        }
        List<String> cals = Bins.cals(s.things);
        String to = target;
        target = null;
        // Zwei Dateien mit gleich heißenden Tonnen dürfen sich nicht still überschreiben.
        if (to != null || cals.isEmpty()) take(s, l, names, on, to == null ? "" : to);
        else choose(T.t("Zu welchem Abfallkalender gehört diese Datei?"), cals, c -> take(s, l, names, on, c));
    }

    private void take(Store s, List<Thing> l, String[] names, boolean[] on, String cal) {
        new Popup(a).setTitle(T.t("Was soll in den Müllkalender?") + (cal.isEmpty() ? "" : " (" + cal + ")")).setMultiChoiceItems(names, on, (d, i, now) -> on[i] = now).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), (d, w) -> {
            Store now = a.team.store(s.id);
            boolean any = false;
            for (int i = 0; i < on.length; i++) if (on[i]) {
                Bins.cal(l.get(i), cal);
                Thing old = Bins.same(now.things, l.get(i));
                if (old != null) Bins.renew(old, l.get(i), now());
                else {
                    l.get(i).by = now.me;
                    now.things.add(l.get(i));
                }
                any = true;
            }
            if (!any) return;
            a.changed(now);
            a.toast(T.t("Steht im Müllkalender"));
            if (Bins.time(a, now.role) >= 0) a.askNotifications();
        }).show();
    }
}
