package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Alle Termine aller Kinder und Familien auf diesem Handy, dazu das Formular für Termine mehrerer Personen. */
final class DatesPage {
    static final String NAME = "Alle Termine";
    private static final int FIRST = 15, PAST = 20;
    private final MainActivity a;
    /** Leer = alle. */
    private String who = "";
    private boolean more, past, rest;
    /** Was zu sehen ist: alles oder nur eines davon. Kita und Schule schließt die Schließtage ein. */
    static final int ALL = 0, OWN = 1, SCHOOL = 2, CAKES = 3, CLOSED = 4, FREE = 5, FEAST = 6, BINS = 7;
    private static final String[] KINDS = {"Alles", "Termine", "Kita und Schule", "Geburtstage", "Schließtage", "Schulferien", Feast.NAME, "Müllabfuhr"};
    private int kind;
    /** Bei der Müllabfuhr nur diese Tonne (Bins.key), leer = alle. */
    private String bin = "";
    /** Einmal je Aufbau der Seite gelesen, denn gefragt wird für jeden Tag. */
    private List<String> lands;
    private boolean read;
    private final Almanac calendar;
    final IcsForm ics;
    final DateFind find;
    final Asks asks;

    DatesPage(MainActivity a) {
        this.a = a;
        calendar = new Almanac(a, this);
        ics = new IcsForm(a, this);
        find = new DateFind(a, this);
        asks = new Asks(a);
    }

    Store store(int id) {
        return id == a.store.id ? a.store : new Store(a, id);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private List<Dates.Row> all() {
        long now = System.currentTimeMillis();
        List<Dates.Row> l = new ArrayList<>();
        for (int id : Children.ids(a)) l.addAll(Dates.kid(store(id), Children.name(a, id), now, a.zone));
        for (int f : Homes.ids(a)) l.addAll(Dates.home(store(f), now, a.zone));
        if (cakes()) l.clear();
        l.addAll(birthdays(today(), today() + 366));
        Dates.sort(l, a.zone);
        return l;
    }

    /** Der nächste Geburtstag von jedem. */
    private List<Dates.Row> birthdays(long from, long to) {
        List<Dates.Row> l = new ArrayList<>();
        for (int id : Children.ids(a)) l.addAll(Birthdays.rows(store(id), Children.name(a, id), from, to, a.zone));
        for (int f : Homes.ids(a)) l.addAll(Birthdays.rows(store(f), null, from, to, a.zone));
        Dates.sort(l, a.zone);
        Set<String> seen = new LinkedHashSet<>();
        // Steht ein Kind auch von Hand in der Liste, genügt einmal. Heute und in einem Jahr wäre derselbe zweimal.
        l.removeIf(r -> !seen.add(r.title));
        return l;
    }

    /** Alles für den Kalender, nach Tag geordnet. */
    List<Dates.Row> span(long from, long to) {
        List<Dates.Row> l = every(from, to);
        l.removeIf(r -> !fits(r) || !cakes() && !r.of(who));
        return l;
    }

    /** Dasselbe ohne Filter. */
    private List<Dates.Row> every(long from, long to) {
        List<Dates.Row> l = new ArrayList<>();
        for (int id : Children.ids(a)) l.addAll(Dates.span(store(id), Children.name(a, id), from, to, a.zone));
        for (int f : Homes.ids(a)) l.addAll(Dates.span(store(f), null, from, to, a.zone));
        Dates.sort(l, a.zone);
        Set<String> seen = new LinkedHashSet<>();
        l.removeIf(r -> r.kind.equals(Birthdays.NAME) && !seen.add(r.title + r.at));
        return l;
    }

    /** Wer in diesem Zeitraum überhaupt etwas hat, „“ = alle. Die Zeichen dafür bleiben stehen, auch wenn gerade gefiltert wird. */
    Set<String> there(long from, long to) {
        Set<String> l = new java.util.HashSet<>();
        for (Object[] x : Almanac.marks(every(from, to))) l.add((String) x[0]);
        if (!who.isEmpty()) l.add(who);
        return l;
    }

    boolean picked(int k) {
        return kind == k && (k != BINS || bin.isEmpty());
    }

    boolean picked(Thing t) {
        return kind == BINS && Bins.key(t).equals(bin);
    }

    /** Ob gerade nur ein Teil zu sehen ist. */
    boolean filtered() {
        return kind != ALL || !who.isEmpty();
    }

    /** Was der Filter zeigt, in Worten. */
    String label() {
        if (kind == ALL && !who.isEmpty()) return who;
        if (kind == BINS && !bin.isEmpty()) for (Thing t : wanted()) return T.t(t.title);
        return T.t(KINDS[kind]) + (who.isEmpty() || cakes() ? "" : ", " + who);
    }

    boolean picked(String name) {
        return !name.isEmpty() && who.equals(name) && !cakes();
    }

    /** Ein Zeichen unter dem Kalender filtert, noch einmal getippt zeigt es wieder alles. */
    void pick(int k) {
        kind = picked(k) ? ALL : k;
        bin = "";
        alone();
        a.render();
    }

    /** Tonnen und Feiertage gehören niemandem, Ferien haben nur Kinder. Eine andere gewählte Person gilt dann nicht weiter, sonst stünde dort nichts. */
    private void alone() {
        boolean kid = false;
        for (int id : Children.ids(a)) kid |= who.equals(Children.name(a, id));
        if (kind == BINS || kind == FEAST || kind == FREE && !kid) who = "";
    }

    /** Nur diese eine Tonne. */
    void pick(Thing t) {
        boolean on = picked(t);
        kind = on ? ALL : BINS;
        bin = on ? "" : Bins.key(t);
        alone();
        a.render();
    }

    void pick(String name) {
        who = who.equals(name) && !cakes() ? "" : name;
        if (cakes() || kind == BINS || kind == FEAST) kind = ALL;
        a.render();
    }

    /** Freie Tage je Kind. */
    List<Object[]> free(long from, long to) {
        List<Object[]> l = new ArrayList<>();
        for (int id : Children.ids(a)) l.addAll(free(from, to, id));
        return l;
    }

    private List<Object[]> free(long from, long to, int id) {
        List<Object[]> l = new ArrayList<>();
        if (cakes() || kind == CLOSED || kind == BINS || kind == FEAST) return l;
        if (who.isEmpty() || who.equals(Children.name(a, id))) for (Holidays.Span s : Dates.free(store(id), from, to)) l.add(new Object[] {s, Children.name(a, id)});
        return l;
    }

    /** Öffnet die Übersicht gleich für einen Namen. */
    void show(String name) {
        who = name;
        a.open(MainActivity.DATES);
    }

    /** Der Kalender an diesem Tag, ohne Filter, damit nichts verborgen bleibt. */
    void show(LocalDate day) {
        kind = ALL;
        calendar.pick(day);
        show("");
    }

    /** An welchem Tag ein Eintrag im Kalender steht, bei Wiederholung am nächsten. null = gehört nicht in den Kalender. */
    LocalDate day(Find.Hit h) {
        for (Dates.Row r : all()) if (r.item != null && r.item.id.equals(h.item.id)) return LocalDate.ofEpochDay(r.epoch(a.zone));
        for (Dates.Row r : birthdays(today(), today() + 366)) if (r.item != null && r.item.id.equals(h.item.id)) return LocalDate.ofEpochDay(r.epoch(a.zone));
        return h.item instanceof Appointment || ((h.item instanceof Thing) && ((Thing) h.item).kind.equals(Thing.DATE)) ? java.time.Instant.ofEpochMilli(h.at).atZone(a.zone).toLocalDate() : null;
    }

    /** Jede Person behält ihre Farbe auf diesem Gerät, auch wenn jemand dazukommt. */
    int color(String name) {
        if (name.isEmpty()) return Tri.ALL;
        android.content.SharedPreferences p = a.getSharedPreferences("dates", android.content.Context.MODE_PRIVATE);
        int n = p.getInt("tint_" + name, -1);
        if (n < 0) {
            // Auch wer nicht zur Familie gehört, etwa ein früherer Name in einem Termin, hat eine Farbe.
            Set<Integer> used = new java.util.HashSet<>();
            for (Map.Entry<String, ?> e : p.getAll().entrySet()) if (e.getKey().startsWith("tint_")) used.add((Integer) e.getValue());
            if (used.size() >= Tri.COLORS.length) {
                used.clear();
                for (String x : names()) used.add(p.getInt("tint_" + x, -1));
            }
            n = 0;
            while (n < Tri.COLORS.length && used.contains(n)) n++;
            // Bei mehr Personen als Farben gibt es welche doppelt.
            if (n == Tri.COLORS.length) n = Math.floorMod(name.hashCode(), n);
            p.edit().putInt("tint_" + name, n).apply();
        }
        return Tri.COLORS[Math.min(n, Tri.COLORS.length - 1)];
    }

    /** Für wen eine Zeile ist, „“ = alle. */
    static List<String> people(Dates.Row r) {
        return r.who.isEmpty() ? Collections.singletonList("") : r.who;
    }

    Set<String> names() {
        Set<String> l = new LinkedHashSet<>();
        for (int f : Homes.ids(a)) l.addAll(names(f));
        for (int id : Children.ids(a)) l.add(Children.name(a, id));
        return l;
    }

    /** Erst die Großen, dann die Kinder einer Familie. */
    Set<String> names(int home) {
        Set<String> l = new LinkedHashSet<>();
        Store s = store(home);
        if (!s.me.isEmpty()) l.add(s.me);
        for (Thing p : Person.all(s.things)) l.add(p.title);
        for (int id : Homes.kids(a, home)) l.add(Children.name(a, id));
        l.remove("");
        l.remove(T.t("Anderes Handy"));
        return l;
    }

    private boolean may(int home) {
        return store(home).can(Thing.DATE);
    }

    boolean may() {
        for (int f : Homes.ids(a)) if (may(f)) return true;
        return false;
    }

    boolean opens() {
        return a.team.opens(MainActivity.DATES);
    }

    /** Ob sich ein Termin des Kindes an die Familie geben lässt. */
    boolean widens() {
        return opens() && may(Homes.current(a));
    }

    private boolean cakes() {
        return kind == CAKES;
    }

    /** Was es an dem Tag zu Hause gibt, als leise Zeile. Ein Tipp führt zum Essensplan. */
    void meals(LinearLayout page, long day) {
        for (Feast.Day f : feasts(day, day).values()) page.addView(Ui.text(a, "🎉 " + f.name, 14, Ui.TEXT), Ui.full(a, 4));
        if (bins()) a.bins.lines(page, day, bins(day));
        if (kind != ALL || !a.dinner.linked()) return;
        for (String s : a.dinner.plan(day)) {
            TextView t = Ui.text(a, "🍲 " + s, 14, Ui.DIM);
            t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            t.setOnClickListener(v -> a.dinner.show(LocalDate.ofEpochDay(day)));
            page.addView(t, Ui.full(a, 2));
        }
    }

    private android.content.SharedPreferences prefs() {
        return a.getSharedPreferences("dates", android.content.Context.MODE_PRIVATE);
    }

    /** Für welche Bundesländer die Feiertage gelten, leer = nur bundesweite, null = keine gewünscht. */
    private List<String> lands() {
        if (read) return lands;
        read = true;
        return lands = choose();
    }

    private List<String> choose() {
        String s = prefs().getString("feast", Feast.AUTO);
        if (s.equals(Feast.NONE)) return null;
        Set<String> l = new java.util.TreeSet<>();
        if (s.equals(Feast.AUTO)) for (int id : Children.ids(a)) l.add(Holidays.land(store(id).things));
        else if (!s.equals(Feast.NATION)) l.add(s);
        l.remove("");
        return new ArrayList<>(l);
    }

    /** Die Feiertage, soweit der Filter sie zeigt. */
    Map<Long, Feast.Day> feasts(long from, long to) {
        return kind == ALL || kind == FEAST ? holidays(from, to) : Collections.emptyMap();
    }

    private Map<Long, Feast.Day> holidays(long from, long to) {
        List<String> l = lands();
        return l == null ? Collections.emptyMap() : Feast.between(l.isEmpty() ? Collections.singletonList("") : l, from, to);
    }

    boolean feasting() {
        return lands() != null;
    }

    private void feastButton(LinearLayout page) {
        List<String> l = lands();
        List<String> names = new ArrayList<>();
        if (l != null) for (String x : l) names.add(Holidays.name(x));
        page.addView(Ui.button(a, "🎉  " + T.t("Feiertage: {0}", l == null ? T.t("Aus") : names.isEmpty() ? T.t("Nur bundesweite") : String.join(", ", names)), false, v -> chooseFeasts()), Ui.full(a, 8));
        a.life.hint(page, T.t("Feiertage berechnet nach den Gesetzen der Länder, Stand Januar 2027, ohne Gewähr."));
    }

    private void chooseFeasts() {
        List<String> keys = new ArrayList<>(java.util.Arrays.asList(Feast.AUTO, Feast.NATION)), names = new ArrayList<>(java.util.Arrays.asList(T.t("Wie bei den Schulferien der Kinder"), T.t("Nur bundesweite")));
        keys.addAll(java.util.Arrays.asList(Holidays.CODES));
        names.addAll(java.util.Arrays.asList(Holidays.NAMES));
        keys.add(Feast.NONE);
        names.add(T.t("Keine anzeigen"));
        new Popup(a).setTitle(T.t("Welche Feiertage?")).setItems(names.toArray(new String[0]), (d, i) -> {
            prefs().edit().putString("feast", keys.get(i)).apply();
            a.render();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Was an dem Tag abgeholt wird, soweit der Filter es zeigt. */
    List<Thing> bins(long day) {
        if (!bins()) return Collections.emptyList();
        List<Thing> l = a.bins.on(day);
        return kind == BINS ? Bins.only(l, bin) : l;
    }

    /** Die Tonnen, die der Filter zeigt. */
    private List<Thing> wanted() {
        return Bins.only(a.bins.things(), kind == BINS ? bin : "");
    }

    /** Für das Jahr: die Abholungen je Tag, nur wenn allein danach gefragt ist. */
    Map<Long, List<Thing>> binned(long from, long to) {
        return kind == BINS && bins() ? Bins.ahead(wanted(), from, (int) (to - from) + 1) : Collections.emptyMap();
    }

    boolean bins() {
        return kind == BINS ? a.bins.here() : kind == ALL && a.bins.linked();
    }

    /** Alles für die Suche, mit dem Filter dieser Seite. Was die Elternsperre schützt, fehlt. */
    List<DateFind.Hit> hits(long from, long to) {
        return hits(from, to, false);
    }

    /** only = genau das Gewählte für die Liste unter dem Kalender: auch vergangene Abholungen, Mehrtägiges nur einmal, und bei einer Person nichts, was für alle gilt. */
    List<DateFind.Hit> hits(long from, long to, boolean only) {
        List<DateFind.Hit> l = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        boolean all = kind == ALL && (!only || who.isEmpty());
        for (Dates.Row r : span(from, to)) {
            if (only && r.item != null && (r.date != null || r.item instanceof Thing && ((Thing) r.item).kind.equals(Thing.CLOSED)) && !seen.add(r.store.id + "," + r.item.id + (r.date == null ? "" : "," + r.start))) continue;
            boolean cake = r.kind.equals(Birthdays.NAME);
            l.add(new DateFind.Hit(r.epoch(a.zone), r.title + " " + r.below + " " + (cake ? T.t("Geburtstag") : T.t("Termin")) + " " + T.t(r.kind) + " " + (r.veiled() ? "" : who(r.who)), page -> row(page, r)));
        }
        // Haben mehrere Kinder dieselben Ferien, genügt eine Zeile.
        Map<String, List<String>> off = new java.util.LinkedHashMap<>();
        Map<String, Holidays.Span> spans = new java.util.HashMap<>();
        for (Object[] f : free(from, to)) {
            Holidays.Span x = (Holidays.Span) f[0];
            // Laufende Ferien stehen schon bei dem, was kommt.
            if (only && to < today() && x.to >= today()) continue;
            String key = x.title + x.from + "," + x.to;
            spans.put(key, x);
            off.computeIfAbsent(key, k -> new ArrayList<>()).add((String) f[1]);
        }
        for (Map.Entry<String, List<String>> e : off.entrySet()) {
            Holidays.Span x = spans.get(e.getKey());
            String when = x.to > x.from ? T.t("{0} bis {1}", LifePage.date(x.from), LifePage.date(x.to)) + " · " : "";
            l.add(new DateFind.Hit(only ? Math.max(from, x.from) : x.from, T.t(x.title) + " " + T.t("Schulferien") + " " + who(e.getValue()), page -> a.life.line(page, "🏖️ " + T.t(x.title), when + who(e.getValue()), "", null)));
        }
        if (all || kind == FEAST) for (Map.Entry<Long, Feast.Day> e : feasts(from, to).entrySet()) l.add(new DateFind.Hit(e.getKey(), e.getValue().name + " " + T.t("Feiertag"), page -> a.life.line(page, "🎉 " + e.getValue().name, "", "", null)));
        if ((all || kind == BINS) && a.bins.here()) a.bins.hits(l, wanted(), only ? from : Math.max(from, today()), to);
        if (all && ParentLock.veil(a, MainActivity.DINNER, "").isEmpty()) for (Thing t : a.dinner.between(from, to)) {
            String slot = T.t(DinnerPage.SLOTS[DinnerPage.slot(t)]);
            l.add(new DateFind.Hit(t.at, t.title + " " + slot + " " + T.t(DinnerPage.NAME), page -> a.life.line(page, "🍲 " + t.title, slot, "", () -> a.dinner.show(LocalDate.ofEpochDay(t.at)))));
        }
        return l;
    }

    /** Die Zeilen für den Export, auf Wunsch mit Essensplan, Müllabfuhr und Feiertagen. */
    private List<Agenda.Line> lines(long from, long to, boolean notes, boolean meals, boolean waste, boolean feast) {
        // Was ohne Zustimmung der Eltern nicht hinaus darf, kommt hier gar nicht erst mit.
        Asks.Gate gate = new Asks.Gate(a);
        List<Dates.Row> rows = span(from, to);
        rows.removeIf(r -> !gate.open(r, r.epoch(a.zone)));
        List<Object[]> free = new ArrayList<>();
        for (int id : Children.ids(a)) for (Object[] x : free(from, to, id)) if (gate.open(id, Math.max(from, ((Holidays.Span) x[0]).from))) free.add(x);
        List<Agenda.Line> l = Agenda.lines(rows, free, from, to, notes, a.zone);
        if (meals && !cakes()) Agenda.meals(l, a.dinner.between(from, to, gate));
        if (waste && a.bins.here()) Agenda.bins(l, wanted(), from, to);
        if (feast) Agenda.feasts(l, holidays(from, to));
        return l;
    }

    private boolean fits(Dates.Row r) {
        boolean cake = r.kind.equals(Birthdays.NAME);
        return kind == ALL || (cake ? kind == CAKES : (kind == SCHOOL ? Tri.way(r) != Tri.UP : kind == (Tri.way(r) == Tri.SIDE ? CLOSED : OWN) && Tri.way(r) != Tri.DOWN));
    }

    void fresh() {
        calendar.fresh();
    }

    void draw(LinearLayout page) {
        read = false;
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, NAME, T.t("Alles von den Kindern und der ganzen Familie an einem Ort."));
        if (may()) {
            LinearLayout row = Ui.row(a);
            row.addView(Ui.button(a, T.t("Termin eintragen"), true, v -> add()), Ui.share(a, 0));
            if (Speech.here(a)) row.addView(new Mic(a, 52, "Mehreres auf einmal sprechen", () -> Capture.speak(a, Capture.FAMILY)), Mic.beside(a, 52));
            page.addView(row, Ui.full(a, 14));
        }
        undo(page);
        untake(page);
        calendar.choice(page);
        List<String> names = new ArrayList<>(names());
        if (!names.contains(who)) who = "";
        if (kind == BINS && !a.bins.here() || kind == FEAST && !feasting()) kind = ALL;
        // Die Tonne gibt es nicht mehr oder sie heißt jetzt anders.
        if (kind == BINS && !bin.isEmpty() && wanted().isEmpty()) bin = "";
        TextView filter = Ui.button(a, "", false, v -> filter(names));
        boolean on = kind != ALL || !who.isEmpty();
        filter.setText(T.t("Filter: {0}", label()));
        Ui.select(filter, on);
        page.addView(filter, Ui.full(a, 8));
        LinearLayout body = Ui.column(a);
        find.draw(page, body);
        if (calendar.on()) {
            calendar.draw(body);
            rest(body);
            return;
        }
        if (kind == FREE || kind == BINS || kind == FEAST) {
            if (kind == FEAST) {
                if (lands().isEmpty()) a.life.hint(body, T.t("Gerade stehen hier nur die bundesweiten Feiertage. Wähle dein Bundesland, damit keiner fehlt."));
                feastButton(body);
            }
            find.list(body, kind != BINS ? T.t("Keine kommenden Termine.") : T.t("Keine Abholung mehr bekannt"));
            rest(body);
            return;
        }
        List<Dates.Row> l = all();
        l.removeIf(r -> !fits(r) || !cakes() && !r.of(who));
        long last = Long.MIN_VALUE;
        int shown = 0;
        // Die Müllabfuhr steht an ihrem Tag zwischen den Terminen.
        long next = today();
        for (Dates.Row r : l) {
            long day = r.epoch(a.zone);
            if (day != last) {
                if (shown >= FIRST && !more) break;
                next = waste(body, next, day - 1);
                body.addView(Ui.title(a, title(day)));
                meals(body, day);
                next = Math.max(next, day + 1);
                last = day;
            }
            row(body, r);
            shown++;
        }
        if (l.isEmpty()) a.life.hint(body, T.t("Keine kommenden Termine."));
        if (shown == l.size()) waste(body, next, today() + 28);
        if (shown < l.size()) body.addView(Ui.button(a, T.t("Weitere anzeigen ({0})", l.size() - shown), false, v -> {
            more = true;
            a.render();
        }), Ui.full(a, 12));
        rest(body);
    }

    /** Tage ohne Termin, an denen eine Tonne abgeholt wird oder Feiertag ist, für vier Wochen. Gibt den Tag danach zurück. */
    private long waste(LinearLayout body, long from, long to) {
        for (long d = from; d <= Math.min(to, today() + 28); d++) if (!bins(d).isEmpty() || !feasts(d, d).isEmpty()) {
            body.addView(Ui.title(a, title(d)));
            meals(body, d);
        }
        return Math.max(from, to + 1);
    }

    /** Ein Fenster für die Art und die Person, damit oben nur ein Knopf steht. */
    private void filter(List<String> names) {
        LinearLayout box = a.life.form();
        AlertDialog[] d = new AlertDialog[1];
        box.addView(Ui.text(a, T.t("Anzeigen"), 14, Ui.DIM));
        List<Integer> kinds = new ArrayList<>();
        for (int k = 0; k < KINDS.length; k++) if ((k != BINS || a.bins.here()) && (k != FEAST || feasting())) kinds.add(k);
        for (int i = 0; i < kinds.size(); i += 2) {
            LinearLayout row = Ui.row(a);
            for (int k = i; k < i + 2; k++) {
                if (k >= kinds.size()) {
                    row.addView(new android.view.View(a), Ui.share(a, 6));
                    break;
                }
                int now = kinds.get(k);
                TextView b = Ui.button(a, T.t(KINDS[now]), false, v -> {
                    kind = now;
                    bin = "";
                    alone();
                    d[0].dismiss();
                    a.render();
                });
                Ui.select(b, kind == now);
                row.addView(b, Ui.share(a, k == i ? 0 : 6));
            }
            box.addView(row, Ui.full(a, 6));
        }
        if (names.size() > 1) {
            box.addView(Ui.text(a, T.t("Für wen?"), 14, Ui.DIM), Ui.full(a, 14));
            chips(box, names, who.isEmpty() ? Collections.emptySet() : Collections.singleton(who), n -> {
                who = n;
                if (cakes() || kind == BINS || kind == FEAST) kind = ALL;
                d[0].dismiss();
                a.render();
            });
        }
        d[0] = new Popup(a).setTitle(T.t("Filter")).setView(box).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Was man selten braucht, zugeklappt unter der Liste. */
    private void rest(LinearLayout page) {
        page.addView(Ui.button(a, rest ? T.t("Weniger anzeigen") : T.t("Archiv, Export und mehr"), false, v -> {
            rest = !rest;
            a.render();
        }), Ui.full(a, 18));
        if (!rest) return;
        export(page);
        ics.button(page);
        if (kind != FEAST) feastButton(page);
        Ui.tools(a, page, null);
        related(page);
        Ui.tools(a, page, null);
        if (cakes()) return;
        past(page);
        List<Dates.Row> done = new ArrayList<>();
        for (int id : Children.ids(a)) done.addAll(After.kid(store(id), Children.name(a, id)));
        for (int f : Homes.ids(a)) done.addAll(After.home(store(f)));
        done.removeIf(r -> !r.of(who));
        a.after.archive(page, done);
    }

    private static final Object[][] PAGES = {{"Termine und U-Untersuchungen", MainActivity.CHECKUPS}, {"Elternabende und Fristen", MainActivity.EVENINGS}, {"Klassenarbeiten und Prüfungen", MainActivity.EXAMS}, {"Kita", MainActivity.DAYCARE}, {"Schulferien", MainActivity.HOLIDAYS}};

    /** Die Seiten, aus denen sich diese hier füllt. */
    private void related(LinearLayout page) {
        page.addView(Ui.title(a, T.t("Einzelne Seiten")));
        for (Object[] x : PAGES) {
            int tab = (Integer) x[1];
            if (a.allowed(tab)) page.addView(Ui.button(a, Look.mark((String) x[0]) + T.t(!Edition.medical && tab == MainActivity.CHECKUPS ? "Termine" : (String) x[0]), false, v -> a.open(tab)), Ui.full(a, 8));
        }
    }

    /** Von dort zurück zur gemeinsamen Übersicht. */
    void link(LinearLayout page) {
        if (opens()) page.addView(Ui.button(a, Look.mark(NAME) + T.t(NAME), false, v -> show("")), Ui.full(a, 12));
    }

    // ---------------------------------------------------------------- Mitnehmen

    private void export(LinearLayout page) {
        page.addView(Ui.button(a, "📤  " + T.t("Kalender exportieren"), false, v -> ParentLock.guard(a, ParentLock.DATA, this::export)), Ui.full(a, 16));
    }

    static final int PDF = 0, CSV = 1, ICS = 2;

    /** Zeitraum und Notizen wählen, dann als PDF, Tabelle oder Kalenderdatei speichern. */
    private void export() {
        LocalDate first = LocalDate.now(a.zone).withDayOfMonth(1), year = first.withDayOfYear(1);
        List<String> names = new ArrayList<>(java.util.Arrays.asList(T.t("Diese Woche"), T.t("Dieser Monat"), T.t("3 Monate"), T.t("Dieses Jahr"), T.t("Nächstes Jahr")));
        List<LocalDate[]> spans = new ArrayList<>();
        LocalDate monday = LocalDate.now(a.zone).with(java.time.DayOfWeek.MONDAY);
        spans.add(new LocalDate[] {monday, monday.plusDays(6)});
        spans.add(new LocalDate[] {first, first.plusMonths(1).minusDays(1)});
        spans.add(new LocalDate[] {first, first.plusMonths(3).minusDays(1)});
        spans.add(new LocalDate[] {year, year.plusYears(1).minusDays(1)});
        spans.add(new LocalDate[] {year.plusYears(1), year.plusYears(2).minusDays(1)});
        if (calendar.shown() != null) {
            names.add(0, T.t("Wie angezeigt"));
            spans.add(0, calendar.shown());
        }
        int start = calendar.shown() == null ? 1 : 0;
        int[] pick = {start, 0};
        boolean[] list = {false}, food = {false}, waste = {bins()}, feast = {kind == FEAST || kind == ALL && feasting()};
        LinearLayout box = a.life.form(), view = Ui.column(a), full = Ui.column(a), ask = Ui.column(a);
        TextView days = Ui.text(a, "", 14, Ui.DIM);
        boolean limited = Asks.limited(a) && kind != BINS && kind != FEAST;
        Runnable show = () -> {
            long one = spans.get(pick[0])[0].toEpochDay(), end = spans.get(pick[0])[1].toEpochDay();
            days.setText(T.t("{0} bis {1}", LifePage.date(one), LifePage.date(end)));
            if (limited) asks.draw(ask, one, end);
        };
        if (!limited || kind != ALL || !who.isEmpty()) box.addView(Ui.text(a, T.t("In die Datei kommt, was du gerade ausgewählt hast: {0}.", about()), 14, Ui.DIM));
        box.addView(Ui.text(a, T.t("Zeitraum"), 15, Ui.TEXT), Ui.full(a, 14));
        List<TextView> chips = new ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < names.size(); i++) {
            int n = i;
            if (i % 2 == 0) box.addView(row = Ui.row(a), Ui.full(a, 6));
            TextView b = Ui.button(a, names.get(i), false, v -> {
                pick[0] = n;
                for (int k = 0; k < chips.size(); k++) Ui.select(chips.get(k), k == n);
                show.run();
            });
            b.setTextSize(14);
            Ui.select(b, i == start);
            chips.add(b);
            row.addView(b, Ui.share(a, i % 2 == 0 ? 0 : 6));
        }
        if (names.size() % 2 != 0) row.addView(new android.view.View(a), Ui.share(a, 6));
        show.run();
        box.addView(days, Ui.full(a, 6));
        box.addView(ask);
        box.addView(Ui.text(a, T.t("Was soll darauf sein?"), 15, Ui.TEXT), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Nur Kalenderansicht"), T.t("Mit Terminliste")}, 0, i -> {
            list[0] = i == 1;
            view.setVisibility(list[0] ? android.view.View.GONE : android.view.View.VISIBLE);
            full.setVisibility(list[0] ? android.view.View.VISIBLE : android.view.View.GONE);
        }), Ui.full(a, 6));
        if (kind == ALL && a.bins.here()) {
            box.addView(Ui.text(a, T.t("Müllabfuhr"), 15, Ui.TEXT), Ui.full(a, 14));
            box.addView(Ui.choice(a, new String[] {T.t("Weglassen"), T.t("Mitnehmen")}, waste[0] ? 1 : 0, i -> waste[0] = i == 1), Ui.full(a, 6));
        }
        if (kind == ALL && feasting()) {
            box.addView(Ui.text(a, T.t(Feast.NAME), 15, Ui.TEXT), Ui.full(a, 14));
            box.addView(Ui.choice(a, new String[] {T.t("Weglassen"), T.t("Mitnehmen")}, 1, i -> feast[0] = i == 1), Ui.full(a, 6));
        }
        if (!cakes() && kind != BINS && kind != FEAST && a.dinner.any()) {
            box.addView(Ui.text(a, T.t("Essensplan"), 15, Ui.TEXT), Ui.full(a, 14));
            box.addView(Ui.choice(a, new String[] {T.t("Weglassen"), T.t("Mitnehmen")}, 0, i -> food[0] = i == 1), Ui.full(a, 6));
        }
        box.addView(view);
        box.addView(full);
        full.setVisibility(android.view.View.GONE);
        full.addView(Ui.text(a, T.t("Orte und Notizen"), 15, Ui.TEXT), Ui.full(a, 14));
        full.addView(Ui.choice(a, new String[] {T.t("Weglassen"), T.t("Mitnehmen")}, 0, i -> pick[1] = i), Ui.full(a, 6));
        a.life.hint(full, T.t("In Notizen kann eine Geschenkidee stehen. Die Datei ist nicht verschlüsselt, wer sie öffnet, kann alles lesen."));
        a.life.hint(view, T.t("Ohne Liste, Orte und Notizen. Private Termine stehen nur als „Privater Termin“ darin. Wer die Datei bekommt, kann sie lesen."));
        AlertDialog[] d = {null};
        view.addView(Ui.button(a, "🖼️  " + T.t("Als Bild versenden"), true, v -> {
            d[0].dismiss();
            image(spans.get(pick[0]), food[0], waste[0], feast[0]);
        }), Ui.full(a, 14));
        for (int i = 0; i < 5; i++) {
            boolean only = i < 2;
            int form = i == 0 || i == 2 ? PDF : i == 3 ? CSV : ICS;
            (only ? view : full).addView(Ui.button(a, form == PDF ? "🖨️  " + T.t("Als PDF zum Ausdrucken") : form == CSV ? "📊  " + T.t("Als Tabelle (CSV)") : "🗓️  " + T.t("Für andere Kalender (.ics)"), i == 2, v -> {
                d[0].dismiss();
                LocalDate[] r = spans.get(pick[0]);
                // Android kann die App schließen, während die Dateiauswahl offen ist.
                a.getSharedPreferences("dates", android.content.Context.MODE_PRIVATE).edit().putLong("from", r[0].toEpochDay()).putLong("to", r[1].toEpochDay())
                        .putBoolean("notes", !only && pick[1] == 1).putBoolean("list", !only).putBoolean("meals", food[0]).putBoolean("waste", waste[0]).putBoolean("holidays", feast[0]).putInt("kind", kind).putString("bin", bin).putString("who", who).commit();
                a.saveDates(form, (cakes() ? T.t("Geburtstagskalender") : kind == BINS ? T.t("Müllkalender") : T.t("Kalender")) + " " + r[0] + " " + r[1]);
            }), Ui.full(a, i == 2 ? 14 : 8));
        }
        a.life.hint(box, T.t("Die .ics-Datei lesen zum Beispiel Google Kalender, Outlook und Apple ein. Private Termine fehlen darin ganz. Spätere Änderungen kommen dort nicht von selbst an."));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(T.t("Kalender exportieren")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Die Kalenderansicht als Bild, gleich zum Teilen. */
    private void image(LocalDate[] r, boolean meals, boolean waste, boolean feast) {
        long from = r[0].toEpochDay(), to = r[1].toEpochDay();
        android.graphics.Bitmap b = null;
        try {
            b = AgendaPdf.image(lines(from, to, false, meals, waste, feast), r[0], r[1], topic());
            java.io.File f = Media.shared(a, "Zwergentakt-Kalender-" + r[0] + ".png");
            try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                if (!b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) throw new java.io.IOException("Bild");
            }
            Files.share(a, f, T.t("Kalender versenden"));
        } catch (java.io.IOException | OutOfMemoryError | android.content.ActivityNotFoundException e) {
            a.toast(T.t("Das Bild konnte nicht erstellt werden."));
        } finally {
            if (b != null) b.recycle();
        }
    }

    /** Überschrift auf jedem Blatt. */
    private String topic() {
        return cakes() ? T.t("Geburtstagskalender") : kind == BINS ? T.t("Müllkalender") : who.isEmpty() ? T.t("Alle Termine") : T.t("Für: {0}", who);
    }

    private String about() {
        return filtered() ? label() : T.t("Alles, was dieses Handy sehen darf");
    }

    /** Schreibt, was in export gewählt wurde. */
    void write(java.io.OutputStream out, int form) throws java.io.IOException {
        read = false;
        android.content.SharedPreferences p = a.getSharedPreferences("dates", android.content.Context.MODE_PRIVATE);
        kind = p.getInt("kind", ALL);
        bin = p.getString("bin", "");
        who = p.getString("who", "");
        long from = p.getLong("from", today()), to = p.getLong("to", today());
        List<Agenda.Line> l = lines(from, to, p.getBoolean("notes", false), p.getBoolean("meals", false), p.getBoolean("waste", false), p.getBoolean("holidays", false));
        if (form == PDF) AgendaPdf.write(out, l, LocalDate.ofEpochDay(from), LocalDate.ofEpochDay(to), topic(), p.getBoolean("list", true));
        else out.write((form == ICS ? Agenda.ics(l, System.currentTimeMillis()) : Agenda.csv(l)).getBytes("UTF-8"));
    }

    /** Alles, was einen Tag hat, lässt sich hier eintragen, ohne erst die richtige Seite zu suchen. */
    private void add() {
        if (cakes()) {
            birthday(null, today());
            return;
        }
        List<String> names = new ArrayList<>();
        List<Runnable> go = new ArrayList<>();
        Store s = a.store;
        item(names, go, true, "Termin", () -> edit(null));
        item(names, go, true, "Geburtstag", () -> birthday(null, today()));
        item(names, go, s.role == Role.PARENT, "Elternabend", () -> kid(MainActivity.EVENINGS, () -> a.parents.evening(null)));
        item(names, go, s.role == Role.PARENT, "Frist, bis wann etwas zu erledigen ist", () -> kid(MainActivity.EVENINGS, () -> a.parents.deadline(null)));
        item(names, go, s.can(Rights.EXAMS), "Klassenarbeit", () -> kid(MainActivity.EXAMS, () -> a.school.exam(null)));
        item(names, go, s.can(Thing.CLOSED), "Schließtag", () -> kid(MainActivity.DAYCARE, () -> a.life.closedDay(null, today())));
        item(names, go, true, "Mehreres auf einmal einfügen", () -> Capture.open(a, Capture.FAMILY, "", null));
        item(names, go, Scan.here(a), "Text aus einem Foto lesen", () -> Capture.shoot(a, Capture.FAMILY));
        new Popup(a).setTitle(T.t("Was möchtest du eintragen?")).setItems(names.toArray(new String[0]), (d, i) -> go.get(i).run()).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static void item(List<String> names, List<Runnable> go, boolean on, String name, Runnable r) {
        if (!on) return;
        names.add(T.t(name));
        go.add(r);
    }

    /** Fragt nach dem Kind und beachtet die Elternsperre der Seite, zu der es gehört. */
    private void kid(int tab, Runnable then) {
        ParentLock.guard(a, ParentLock.area(tab), () -> Take.child(a, then));
    }

    /** Aus dem Archiv zum Formular. */
    void change(Dates.Row r) {
        open(r);
    }

    private String title(long day) {
        long d = day - today();
        String date = a.life.day(day);
        return d == 0 ? T.t("Heute") : d == 1 ? T.t("Morgen") : date;
    }

    String who(List<String> l) {
        return l.isEmpty() ? T.t("Alle") : String.join(", ", l);
    }

    void row(LinearLayout page, Dates.Row r) {
        if (r.kind.equals(Birthdays.NAME)) {
            a.life.line(page, "🎂 " + T.t("Geburtstag: {0}", r.title), r.below.isEmpty() ? T.t("Ganzer Tag") : r.below, "", r.item == null || may(r.store.id) ? () -> open(r) : null);
            bin((LinearLayout) page.getChildAt(page.getChildCount() - 1), r);
            if (r.item != null) Attach.show(a, page, r.store.id, r.item);
            return;
        }
        boolean home = Homes.is(r.store.id);
        String time = r.date != null ? Dates.time(r.date, r.start, a.zone) : r.day ? T.t("Ganzer Tag") : T.t("{0} Uhr", Ui.clock(r.at));
        String below = time + (r.kind.isEmpty() ? "" : ", " + T.t(r.kind)) + (r.veiled() ? "" : " · " + who(r.who)) + (home && Homes.several(a) ? " (" + Homes.name(a, r.store.id) + ")" : "") + (r.below.isEmpty() ? "" : "\n" + r.below);
        a.life.line(page, r.title, below, "", () -> open(r));
        LinearLayout line = (LinearLayout) page.getChildAt(page.getChildCount() - 1), marks = Ui.column(a);
        // Der Name steht daneben, die Farbe ist dieselbe wie im Kalender.
        List<String> people = people(r);
        for (int i = 0; !r.veiled() && i < Math.min(4, people.size()); i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 11), Ui.dp(a, 11));
            p.setMargins(0, i == 0 ? 0 : Ui.dp(a, 3), 0, 0);
            marks.addView(new Tri(a, color(people.get(i)), Tri.way(r)), p);
        }
        LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        side.setMarginEnd(Ui.dp(a, 12));
        if (r.off) {
            TextView name = (TextView) ((LinearLayout) line.getChildAt(0)).getChildAt(0);
            name.setPaintFlags(name.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }
        line.addView(marks, 0, side);
        if (!r.veiled()) Attach.show(a, page, r.store.id, r.item);
        if ((r.item instanceof Appointment || home) && mine(r)) line.addView(Secret.icon(a, r.store.id, r.item), SendForm.size(a));
        if (r.off || (r.date != null ? !Dates.runs(r.date, r.start, System.currentTimeMillis(), a.zone) : r.day ? r.epoch(a.zone) < today() : r.at < System.currentTimeMillis()) || !Cal.here(a)) {
            bin(line, r);
            return;
        }
        int days = r.item instanceof Thing && ((Thing) r.item).kind.equals(Thing.CLOSED) ? (int) Math.max(1, ((Thing) r.item).at + Math.max(1, ((Thing) r.item).count) - r.epoch(a.zone)) : 1;
        line.addView(Cal.icon(a, () -> {
            String who = r.who.isEmpty() ? "" : who(r.who);
            if (r.date != null) Cal.add(a, r.title, who, r.date, r.start);
            else Cal.add(a, r.title, who, r.at, r.day ? 0 : 60, days, "", "", 0);
        }), SendForm.size(a));
        bin(line, r);
    }

    // ---------------------------------------------------------------- Direkt löschen

    private Dates.Row gone;
    private long goneAt;

    private boolean mine(Dates.Row r) {
        // Der Geburtstag eines Kindes steht in seinem Profil.
        if (r.item == null) return false;
        Store s = r.store;
        if (Homes.is(s.id)) return may(s.id);
        if (r.item instanceof Appointment) return s.can(Rights.DATES);
        String k = ((Thing) r.item).kind;
        return k.equals(Thing.EVENING) || k.equals(Thing.DUE) ? s.role == Role.PARENT : k.equals(Thing.TASK) ? s.can(Rights.EXAMS) : k.equals(Thing.CLOSED) && s.can(Thing.CLOSED);
    }

    /** Der Papierkorb an der Zeile, wie an der Pinnwand. */
    private void bin(LinearLayout line, Dates.Row r) {
        if (!mine(r)) return;
        Runnable away = () -> {
            Runnable go = () -> {
                Store s = store(r.store.id);
                gone = r;
                goneAt = android.os.SystemClock.elapsedRealtime();
                s.things.removeIf(x -> x.id.equals(r.item.id));
                s.appointments.removeIf(x -> x.id.equals(r.item.id));
                a.changed(s);
            };
            Runnable ask = r.date == null || r.date.repeat == 0 ? go : () -> new Popup(a).setTitle(T.t("{0} löschen?", r.title)).setMessage(T.t("Der Termin wiederholt sich. Soll er nur einmal ausfallen oder ganz weg?"))
                    .setNegativeButton(T.t("Abbrechen"), null).setNeutralButton(T.t("Nur am {0}", Ui.day(LocalDate.ofEpochDay(Dates.epoch(r.start, a.zone)))), (d, w) -> skip(r)).setPositiveButton(T.t("Alle löschen"), (d, w) -> go.run()).show();
            if (Homes.is(r.store.id)) ask.run();
            else ParentLock.guard(a, ParentLock.area(tab(r)), ask);
        };
        line.addView(Ui.icon(a, R.drawable.ic_trash, "Löschen", away), SendForm.size(a));
        // In Woche und Monat blättert die Seite, über einem Eintrag geht das Löschen vor.
        Slide.first(line, Ui.SURFACE, away);
    }

    /** Nur dieses eine Mal fällt aus. */
    private void skip(Dates.Row r) {
        Store s = store(r.store.id);
        long day = Dates.epoch(r.start, a.zone);
        for (Appointment t : s.appointments) if (t.id.equals(r.item.id)) t.skips.add(day);
        for (Thing t : s.things) if (t.id.equals(r.item.id)) {
            Appointment x = Dates.plain(t);
            x.skips.add(day);
            Dates.details(t, Dates.leads(t), Dates.loud(t), Dates.note(t));
            Dates.timing(t, x);
        }
        a.changed(s);
        a.toast(T.t("Fällt am {0} aus. Zurück geht es im Termin unter „Mehr“.", Ui.day(LocalDate.ofEpochDay(day))));
    }

    /** Aus dem Papierkorb zurück, eine Minute lang direkt hier, danach über die Suche. */
    private void undo(LinearLayout page) {
        // Liegt der Eintrag nicht mehr im Papierkorb, hat ihn schon jemand zurückgeholt.
        if (gone == null || android.os.SystemClock.elapsedRealtime() - goneAt > 60_000 || !Trash.ids(a, gone.store.id).contains(gone.item.id)) return;
        Dates.Row r = gone;
        LinearLayout row = Ui.row(a);
        TextView text = Ui.text(a, T.t("Gelöscht: {0}", r.title), 15, Ui.DIM);
        text.setMaxLines(2);
        row.addView(text, Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Rückgängig"), false, v -> {
            gone = null;
            org.json.JSONArray in = Trash.read(a, r.store.id);
            for (int i = in.length() - 1; i >= 0; i--) if (in.optJSONObject(i).optString("id").equals(r.item.id)) {
                Store s = store(r.store.id);
                String problem = s.revive(in.optJSONObject(i));
                if (!problem.isEmpty()) {
                    a.toast(problem);
                    return;
                }
                Trash.drop(a, s.id, r.item.id);
                a.changed(s);
                return;
            }
            a.render();
        }));
        page.addView(row, Ui.full(a, 12));
    }

    private static int tab(Dates.Row r) {
        return r.item instanceof Appointment ? MainActivity.CHECKUPS : r.kind.equals("Elternabend") || r.kind.equals("Frist") ? MainActivity.EVENINGS : r.kind.equals("Schließtage") ? MainActivity.DAYCARE : MainActivity.EXAMS;
    }

    private void open(Dates.Row r) {
        if (r.kind.equals(Birthdays.NAME)) {
            if (r.item != null) birthday(r.store.id, (Thing) r.item, 0);
            else ParentLock.guard(a, ParentLock.SETTINGS, () -> {
                // Der Tag eines Kindes steht in seinem Profil.
                if (r.store.id != a.store.id) a.choose(r.store.id);
                a.editProfile();
            });
            return;
        }
        if (Homes.is(r.store.id)) {
            if (may(r.store.id)) edit(r.store.id, (Thing) r.item, null, null, null);
            return;
        }
        int tab = tab(r);
        ParentLock.guard(a, ParentLock.area(tab), () -> {
            if (r.store.id != a.store.id) a.choose(r.store.id);
            // Nach dem Wechsel gilt die frisch geladene Fassung.
            if (tab == MainActivity.CHECKUPS && a.store.can(Rights.DATES)) for (Appointment t : a.store.appointments) if (t.id.equals(r.item.id)) {
                a.more.editAppointment(t.title, t);
                return;
            }
            // Gleich zum Eintrag, wo dieses Handy ihn ändern darf. Sonst zur Seite, auf der er steht.
            for (Thing t : new ArrayList<>(a.store.things)) if (t.id.equals(r.item.id)) {
                if (t.kind.equals(Thing.EVENING) && a.store.role == Role.PARENT) a.parents.evening(t);
                else if (t.kind.equals(Thing.DUE) && a.store.role == Role.PARENT) a.parents.deadline(t);
                else if (t.kind.equals(Thing.TASK) && a.store.can(Rights.EXAMS)) a.school.exam(t);
                else if (t.kind.equals(Thing.CLOSED) && a.store.can(Thing.CLOSED)) a.life.closedDay(t, t.at);
                else break;
                return;
            }
            a.open(tab);
        });
    }

    private void past(LinearLayout page) {
        List<Object[]> l = new ArrayList<>();
        for (int f : Homes.ids(a)) for (Thing t : Dates.past(store(f), System.currentTimeMillis())) if (who.isEmpty() || t.text.isEmpty() || Dates.people(t).contains(who)) l.add(new Object[] {f, t});
        if (l.isEmpty()) return;
        l.sort((x, y) -> Long.compare(((Thing) y[1]).at, ((Thing) x[1]).at));
        page.addView(Ui.button(a, past ? T.t("Vergangene ausblenden") : T.t("Vergangene Termine"), false, v -> {
            past = !past;
            a.render();
        }), Ui.full(a, 16));
        if (past) for (Object[] x : l.subList(0, Math.min(PAST, l.size()))) {
            Thing t = (Thing) x[1];
            int f = (Integer) x[0];
            boolean veil = Dates.veiled(t, System.currentTimeMillis());
            a.life.line(page, veil ? "🔒 " + T.t(Dates.PRIVATE) : t.title, when(Dates.plain(t), t.at) + (veil ? "" : "\n" + T.t("Für: {0}", who(Dates.people(t)))), "", may(f) ? () -> edit(f, t, null, null, null) : null);
            if (!veil) Attach.show(a, page, f, t);
        }
    }

    /** Was von der Familie für dieses Kind oder für alle ansteht, für die Terminseite des Kindes. */
    void forKid(LinearLayout page, Store kid) {
        String name = Children.name(a, kid.id);
        List<Dates.Row> l = new ArrayList<>();
        for (int f : Homes.of(a, kid.id)) l.addAll(Dates.home(store(f), System.currentTimeMillis(), a.zone));
        l.removeIf(r -> !r.of(name));
        if (l.isEmpty()) return;
        Dates.sort(l, a.zone);
        page.addView(Ui.title(a, T.t("Mit der Familie")));
        for (Dates.Row r : l.subList(0, Math.min(10, l.size()))) a.life.line(page, r.title, when(r) + "\n" + T.t("Für: {0}", who(r.who)) + (r.below.isEmpty() ? "" : "\n" + r.below), "", () -> open(r));
    }

    /** Tag und Uhrzeit, mit Ende, wenn es eines gibt. */
    String when(Dates.Row r) {
        return r.date == null ? a.more.when(r.at) : when(r.date, r.start);
    }

    String when(Appointment t, long at) {
        return t.span == 0 && !t.whole ? a.more.when(at) : a.life.day(Dates.epoch(at, a.zone)) + ", " + Dates.time(t, at, a.zone);
    }

    String soon() {
        String[] s = next();
        return s == null ? null : s[0];
    }

    /** Der nächste ungelesene Termin der Familie in den kommenden sieben Tagen, der dieses Handy angeht, als Text und Kennung, sonst null. */
    String[] next() {
        long now = System.currentTimeMillis();
        Store s = a.team.home();
        List<Dates.Row> l = Dates.home(s, now, a.zone);
        Dates.sort(l, a.zone);
        for (Dates.Row r : l) if (!r.off && r.at < now + 7 * SleepMath.DAY && Dates.rings((Thing) r.item, s.things, s.me, s.role) && !After.read(a, After.key(r.item.id, r.start))) return new String[] {T.t("{0} am {1}{2}", r.title, when(r), "\n" + T.t("Für: {0}", who(r.who))), After.key(r.item.id, r.start)};
        return null;
    }

    // ---------------------------------------------------------------- Eintragen

    interface Pick {
        void pick(String name);
    }

    /** „Alle“ und die Namen, drei je Zeile. Ohne Auswahl ist „Alle“ an. */
    void chips(LinearLayout box, List<String> names, Set<String> on, Pick pick) {
        List<String> all = new ArrayList<>(names);
        all.add(0, "");
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            String n = all.get(i);
            if (i % 3 == 0) {
                row = Ui.row(a);
                box.addView(row, Ui.full(a, 6));
            }
            TextView b = Ui.button(a, n.isEmpty() ? T.t("Alle") : n, false, v -> pick.pick(n));
            b.setTextSize(14);
            b.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
            Ui.select(b, n.isEmpty() ? on.isEmpty() : on.contains(n));
            row.addView(b, Ui.share(a, i % 3 == 0 ? 0 : 6));
        }
        while (row.getChildCount() < 3) row.addView(new android.view.View(a), Ui.share(a, 6));
    }

    void edit(Thing draft) {
        int f = Homes.current(a);
        if (!may(f)) for (int x : Homes.ids(a)) if (may(x)) f = x;
        edit(f, null, draft, null, null);
    }

    /** Ein Termin eines Kindes wird zu einem für mehrere. moved läuft beim Speichern. */
    void widen(Thing draft, Attach files, Runnable moved) {
        edit(Homes.current(a), null, draft, files, moved);
    }

    /** Vorschlag für einen Tag aus dem Kalender. */
    void edit(long day) {
        Thing t = a.life.make(Thing.DATE, "");
        t.at = LocalDate.ofEpochDay(day).atTime(10, 0).atZone(a.zone).toInstant().toEpochMilli();
        Dates.details(t, Collections.singleton(120), false, "");
        edit(t);
    }

    /** Die Familie, für die etwas gilt, wenn niemand eine wählt. */
    int home() {
        int f = Homes.current(a);
        if (!may(f)) for (int x : Homes.ids(a)) if (may(x)) return x;
        return f;
    }

    /** Namen der Familie, die in einem Text vorkommen. */
    Set<String> heard(int home, String text) {
        Set<String> l = new LinkedHashSet<>();
        for (String n : names(home)) if (java.util.regex.Pattern.compile("(?iu)(?<![\\p{L}\\d])" + java.util.regex.Pattern.quote(n) + "s?(?![\\p{L}\\d])").matcher(text).find()) l.add(n);
        return l;
    }

    /** Auswahl der Personen in einem eigenen Fenster. */
    void choose(int home, Set<String> chosen, Runnable done) {
        Set<String> all = names(home);
        all.addAll(chosen);
        String[] names = all.toArray(new String[0]);
        boolean[] on = new boolean[names.length];
        for (int i = 0; i < on.length; i++) on[i] = chosen.contains(names[i]);
        new Popup(a).setTitle(T.t("Für wen?")).setMultiChoiceItems(names, on, (d, i, x) -> on[i] = x).setPositiveButton(T.t("Übernehmen"), (d, w) -> {
            chosen.clear();
            for (int i = 0; i < on.length; i++) if (on[i]) chosen.add(names[i]);
            done.run();
        }).setNegativeButton(T.t("Alle"), (d, w) -> {
            chosen.clear();
            done.run();
        }).show();
    }

    /** Legt einen Termin ab: beim Kind, wenn er nur ein Kind betrifft, sonst bei der Familie. Speichern muss der Aufrufer mit a.changed(). */
    Object[] keep(int home, Thing t, Set<String> chosen, boolean fresh) {
        Dates.people(t, chosen);
        int id = fresh ? kid(home, chosen) : -1;
        Store s = store(id >= 0 ? id : home);
        if (id >= 0 && s.can(Rights.DATES)) {
            Appointment x = Dates.plain(t);
            x.id = new Appointment().id;
            s.appointments.add(x);
            return new Object[] {s, x};
        }
        if (id >= 0) s = store(home);
        // Der Abgleich kann den Eintrag inzwischen ersetzt haben.
        s.things.removeIf(x -> x.id.equals(t.id) && !t.id.isEmpty());
        s.things.add(t);
        return new Object[] {s, t};
    }

    private final Set<String> taken = new java.util.HashSet<>();
    private int takenIn;
    private long takenAt;

    /** Viele Termine auf einmal, aus einer Kalenderdatei. */
    void take(int home, List<Thing> l, Set<String> chosen) {
        int id = kid(home, chosen);
        Store s = store(id >= 0 && store(id).can(Rights.DATES) ? id : home);
        List<Item> all = new ArrayList<>();
        for (Thing t : l) {
            Dates.people(t, chosen);
            if (Homes.is(s.id)) s.things.add(t);
            else {
                Appointment x = Dates.plain(t);
                x.id = "";
                s.appointments.add(x);
                all.add(x);
            }
            if (Homes.is(s.id)) all.add(t);
        }
        s.save();
        taken.clear();
        for (Item i : all) taken.add(i.id);
        takenIn = s.id;
        takenAt = android.os.SystemClock.elapsedRealtime();
        a.changed(s);
        a.toast(T.t("Übernommen: {0}", l.size()));
    }

    /** Zehn Minuten lang lässt sich das Einlesen als Ganzes zurücknehmen. */
    private void untake(LinearLayout page) {
        if (taken.isEmpty() || android.os.SystemClock.elapsedRealtime() - takenAt > 600_000) return;
        LinearLayout row = Ui.row(a);
        row.addView(Ui.text(a, T.t("Übernommen: {0}", taken.size()), 15, Ui.DIM), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Rückgängig"), false, v -> {
            Store s = store(takenIn);
            s.things.removeIf(x -> taken.contains(x.id));
            s.appointments.removeIf(x -> taken.contains(x.id));
            taken.clear();
            a.changed(s);
        }));
        page.addView(row, Ui.full(a, 12));
    }

    private int kid(int home, Set<String> chosen) {
        if (chosen.size() != 1) return -1;
        String n = chosen.iterator().next();
        Store h = store(home);
        // Heißt jemand Großes genauso, ist nicht das Kind gemeint.
        if (n.equals(h.me)) return -1;
        for (Thing p : Person.all(h.things)) if (p.title.equals(n)) return -1;
        for (int id : Homes.kids(a, home)) if (Children.name(a, id).equals(n)) return id;
        return -1;
    }

    /** draft = Vorschlag für einen neuen Termin, sonst null. */
    private void edit(int first, Thing old, Thing draft, Attach files, Runnable moved) {
        Thing from = old != null ? old : draft;
        int[] home = {first};
        ZonedDateTime next = LocalDate.now(a.zone).plusDays(1).atTime(10, 0).atZone(a.zone);
        long[] at = {from == null ? next.toInstant().toEpochMilli() : from.at};
        int[] state = {from != null && from.state == 1 ? 1 : 0};
        boolean[] loud = {from != null && Dates.loud(from)};
        java.util.TreeSet<Integer> remind = new java.util.TreeSet<>(from == null ? Collections.singleton(120) : Dates.leads(from));
        boolean[] secret = {from != null && from.secret};
        Set<String> chosen = new LinkedHashSet<>(from == null ? new ArrayList<>() : Dates.people(from));
        LinearLayout box = a.life.form(), rest = Ui.column(a), people = Ui.column(a), leads = Ui.column(a);
        EditText title = a.field(T.t("Was steht an?"), from == null ? "" : from.title), note = a.field(T.t("Ort oder Notiz (optional)"), from == null ? "" : Dates.note(from));
        TextView hint = Ui.text(a, "", 13, Ui.DIM);
        box.addView(Speech.field(a, title, false));
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            people.removeAllViews();
            Set<String> names = names(home[0]);
            names.addAll(chosen);
            chips(people, new ArrayList<>(names), chosen, n -> {
                if (n.isEmpty()) chosen.clear();
                else if (!chosen.remove(n)) chosen.add(n);
                show[0].run();
            });
            int kid = old == null ? kid(home[0], chosen) : -1;
            hint.setText(kid >= 0 ? T.t("Der Termin steht dann beim Kind, wie bisher.") : chosen.isEmpty() ? T.t("Gilt für die ganze Familie. Tippe Namen an, wenn es nur einige betrifft.") : T.t("Erinnert werden die Handys der ausgewählten Personen. Hat niemand davon ein eigenes, erinnern die der Eltern."));
        };
        List<Integer> homes = new ArrayList<>();
        for (int f : Homes.ids(a)) if (may(f)) homes.add(f);
        if (old == null && homes.size() > 1) {
            String[] names = new String[homes.size()];
            for (int i = 0; i < names.length; i++) names[i] = Homes.name(a, homes.get(i));
            box.addView(Ui.text(a, T.t("In welcher Familie?"), 14, Ui.DIM), Ui.full(a, 12));
            box.addView(Ui.choice(a, names, homes.indexOf(first), i -> {
                home[0] = homes.get(i);
                chosen.clear();
                show[0].run();
            }), Ui.full(a, 6));
        }
        box.addView(Ui.text(a, T.t("Für wen?"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(people);
        box.addView(hint, Ui.full(a, 6));
        show[0].run();
        DateForm time = new DateForm(a, at, from == null ? null : Dates.plain(from), () -> a.more.showLeads(leads, remind, at));
        box.addView(time.view, Ui.full(a, 12));
        DateForm.fold(a, box, rest, secret[0] || state[0] != 0 || from != null && (time.timing.repeat > 0 || !Dates.note(from).isEmpty()));
        rest.addView(time.more, Ui.full(a, 12));
        TextView stays = Ui.text(a, "", 14, Ui.DIM);
        Runnable where = () -> {
            stays.setText(secret[0] ? T.t("Fotos und Aufnahmen bleiben auf diesem Handy, bei einem privaten Termin auch der Text.") : T.t("Fotos und Aufnahmen bleiben auf diesem Handy, der Text geht an die Familie."));
            hint.setVisibility(secret[0] ? android.view.View.GONE : android.view.View.VISIBLE);
        };
        Secret.ask(a, rest, secret, where);
        where.run();
        rest.addView(Ui.text(a, T.t("Erinnern vorher, auch mehrmals"), 14, Ui.DIM), Ui.full(a, 12));
        a.more.showLeads(leads, remind, at);
        rest.addView(leads);
        rest.addView(Ui.choice(a, new String[] {T.t("Benachrichtigung"), T.t("Wecker")}, loud[0] ? 1 : 0, i -> loud[0] = i == 1), Ui.full(a, 6));
        rest.addView(Speech.field(a, note, false), Ui.full(a, 12));
        Attach more = new Attach(a, first, old, note);
        more.take(files);
        rest.addView(more.view, Ui.full(a, 10));
        rest.addView(stays, Ui.full(a, 10));
        if (old != null) rest.addView(Ui.choice(a, new String[] {T.t("Findet statt"), T.t("Abgesagt")}, state[0], i -> state[0] = i), Ui.full(a, 12));
        AlertDialog d = a.life.show(T.t("Termin"), box, () -> {}, old == null ? null : () -> {
            Store s = store(home[0]);
            s.things.removeIf(x -> x.id.equals(old.id));
            a.changed(s);
        });
        // Ohne Namen bleibt das Formular offen.
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = LifePage.get(title);
            if (name.isEmpty()) {
                a.toast(T.t("Bitte schreib, wofür der Termin ist."));
                return;
            }
            if (!time.problem().isEmpty()) {
                a.toast(time.problem());
                return;
            }
            Appointment when = time.done();
            Thing t = old == null ? a.life.make(Thing.DATE, name) : old;
            // Ein neuer Tag macht aus einem erledigten Termin wieder einen offenen.
            boolean done = old != null && Dates.done(old) && old.at == at[0] && when.repeat == 0;
            t.title = name;
            t.at = at[0];
            t.secret = secret[0];
            t.state = state[0] == 0 && done ? 2 : state[0];
            Dates.details(t, remind, loud[0], LifePage.get(note));
            Dates.timing(t, when);
            d.dismiss();
            if (moved != null) moved.run();
            Object[] kept = keep(home[0], t, chosen, old == null);
            more.save((Store) kept[0], (Item) kept[1]);
            if (!remind.isEmpty() && loud[0]) a.askAlarm();
            else if (!remind.isEmpty()) a.askNotifications();
        });
    }

    // ---------------------------------------------------------------- Geburtstage

    private static String known = "";
    private static List<Dates.Row> soon = Collections.emptyList();

    /** Text und Kennung für „Heute“: der nächste ungelesene Geburtstag in den kommenden sieben Tagen, sonst null. */
    String[] cake() {
        // Steht auf „Heute“ und läuft bei jedem Neuzeichnen. Alle Kinder und Familien neu zu lesen kostet spürbar Zeit.
        String now = Store.revision + " " + today() + " " + a.store.id + " " + T.lang;
        for (int id : Children.ids(a)) now += "\n" + Children.name(a, id);
        if (!now.equals(known)) {
            soon = birthdays(today(), today() + 7);
            known = now;
        }
        for (Dates.Row r : soon) {
            String key = After.key("birth-" + r.title, r.at);
            if (After.read(a, key)) continue;
            long d = r.epoch(a.zone);
            return new String[] {"🎂 " + r.title + ": " + title(d) + (r.below.isEmpty() ? "" : "\n" + r.below), key};
        }
        return null;
    }

    void birthday(String name, long day) {
        Thing t = a.life.make(Thing.BIRTH, name == null ? "" : name);
        t.at = day;
        t.state = 1;
        birthday(home(), null, t);
    }

    /** Mit bekanntem Jahr dort, sonst in diesem Jahr beginnen. */
    private int start(LocalDate day, EditText born) {
        return LifePage.get(born).isEmpty() ? LocalDate.now(a.zone).getYear() : day.getYear();
    }

    private void birthday(int home, Thing old, long day) {
        birthday(home, old, old);
    }

    private void birthday(int first, Thing old, Thing from) {
        int[] home = {first};
        LocalDate[] day = {LocalDate.ofEpochDay(from.at)};
        boolean[] year = {old != null && Birthdays.year(old)};
        java.util.TreeSet<Integer> remind = new java.util.TreeSet<>(old == null ? java.util.Arrays.asList(0, 1) : Birthdays.leads(old));
        LinearLayout box = a.life.form(), leads = Ui.column(a);
        EditText name = a.field(T.t("Wer hat Geburtstag? Zum Beispiel Nachbarin Eva"), from.title), born = a.field(T.t("Geburtsjahr (optional)"), year[0] ? day[0].getYear() + "" : ""), note = a.life.lines(T.t("Notiz, zum Beispiel eine Geschenkidee (optional)"), Birthdays.note(from));
        born.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        box.addView(Speech.field(a, name, false));
        List<Integer> homes = new ArrayList<>();
        for (int f : Homes.ids(a)) if (may(f)) homes.add(f);
        if (old == null && homes.size() > 1) {
            String[] names = new String[homes.size()];
            for (int i = 0; i < names.length; i++) names[i] = Homes.name(a, homes.get(i));
            box.addView(Ui.text(a, T.t("In welcher Familie?"), 14, Ui.DIM), Ui.full(a, 12));
            box.addView(Ui.choice(a, names, homes.indexOf(first), i -> home[0] = homes.get(i)), Ui.full(a, 6));
        }
        TextView date = Ui.button(a, "", false, null);
        Runnable time = () -> date.setText(T.t("Am {0}", day[0].format(T.date("d. MMMM"))));
        time.run();
        date.setOnClickListener(v -> new android.app.DatePickerDialog(a, (w, y, m, d) -> {
            // Wer im Kalender bis zum Geburtsjahr blättert, muss es nicht noch einmal tippen.
            if (y != start(day[0], born) && y < LocalDate.now(a.zone).getYear()) born.setText(y + "");
            day[0] = LocalDate.of(y, m + 1, d);
            time.run();
        }, start(day[0], born), day[0].getMonthValue() - 1, day[0].getDayOfMonth()).show());
        box.addView(date, Ui.full(a, 12));
        box.addView(born, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Erinnern"), 14, Ui.DIM), Ui.full(a, 12));
        LinearLayout row = null;
        for (int i = 0; i < Birthdays.LEADS.length; i++) {
            int n = Birthdays.LEADS[i];
            if (i % 3 == 0) leads.addView(row = Ui.row(a), Ui.full(a, 6));
            TextView b = Ui.button(a, n == 0 ? T.t("Am Tag") : n == 1 ? T.t("1 Tag vorher") : T.t("{0} Tage vorher", n), false, null);
            b.setTextSize(13);
            b.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
            b.setOnClickListener(v -> {
                if (!remind.remove(n)) remind.add(n);
                Ui.select(b, remind.contains(n));
            });
            Ui.select(b, remind.contains(n));
            row.addView(b, Ui.share(a, i % 3 == 0 ? 0 : 6));
        }
        while (row.getChildCount() < 3) row.addView(new android.view.View(a), Ui.share(a, 6));
        box.addView(leads);
        box.addView(note, Ui.full(a, 12));
        a.life.hint(box, T.t("Die Notiz ist auf Handys mit der Rolle „Kind“ nicht zu sehen."));
        Attach more = new Attach(a, first, old, note);
        box.addView(more.view, Ui.full(a, 10));
        AlertDialog d = a.life.show(T.t("Geburtstag"), box, () -> {}, old == null ? null : () -> {
            Store s = store(home[0]);
            s.things.removeIf(x -> x.id.equals(old.id));
            a.changed(s);
        });
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String who = LifePage.get(name), y = LifePage.get(born);
            LocalDate now = LocalDate.now(a.zone);
            if (who.isEmpty()) {
                a.toast(T.t("Bitte schreib, wer Geburtstag hat."));
                return;
            }
            LocalDate on = day[0];
            if (!y.isEmpty()) {
                int n = y.matches("\\d{4}") ? Integer.parseInt(y) : 0;
                boolean there = n >= now.getYear() - 130 && n <= now.getYear() && (on.getMonthValue() != 2 || on.getDayOfMonth() != 29 || java.time.Year.isLeap(n));
                if (!there || on.withYear(n).isAfter(now)) {
                    a.toast(T.t("Bitte prüfe das Geburtsjahr."));
                    return;
                }
                on = on.withYear(n);
            } else on = on.withYear(Birthdays.NO_YEAR);
            Thing t = old == null ? a.life.make(Thing.BIRTH, "") : old;
            t.title = who;
            t.at = on.toEpochDay();
            t.state = y.isEmpty() ? 1 : 0;
            Birthdays.details(t, remind, LifePage.get(note));
            d.dismiss();
            Store s = store(home[0]);
            s.things.removeIf(x -> x.id.equals(t.id) && !t.id.isEmpty());
            s.things.add(t);
            more.save(s, t);
            if (!remind.isEmpty()) a.askNotifications();
        });
    }
}
