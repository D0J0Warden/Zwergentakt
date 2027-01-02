package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Die Kalenderansicht unter „Alle Termine“: Woche, Monat, drei Monate und Jahr. Welche Tage es gibt, steht in Dates.first und Dates.last. */
final class Almanac {
    private static final int LIST = 0, WEEK = 1, MONTH = 2, QUARTER = 3, YEAR = 4;
    /** So viele Dreiecke passen in ein Feld des Monats und unter eine Zahl im Jahr. */
    private static final int MONTHLY = 4, YEARLY = 3;
    private final MainActivity a;
    private final DatesPage dates;
    private LocalDate at, picked;
    /** Der Tag, an dem zuletzt gezeichnet wurde, und ob der Kalender absichtlich an einem anderen Tag aufgeht. */
    private LocalDate drawn;
    private boolean kept;
    /** Die Feiertage des gezeigten Zeitraums. */
    private Map<Long, Feast.Day> feasts = new HashMap<>();

    Almanac(MainActivity a, DatesPage dates) {
        this.a = a;
        this.dates = dates;
    }

    private SharedPreferences prefs() {
        return a.getSharedPreferences("dates", Context.MODE_PRIVATE);
    }

    private int mode() {
        return Math.max(LIST, Math.min(YEAR, prefs().getInt("view", LIST)));
    }

    private void mode(int m) {
        // Jede Ansicht beginnt bei heute, auch nach dem Blättern.
        at = picked = null;
        prefs().edit().putInt("view", m).apply();
        a.render();
    }

    /** Beim Öffnen der Seite: heute, außer die Suche hat einen Tag gewählt. */
    void fresh() {
        if (!kept) at = picked = null;
        kept = false;
    }

    boolean on() {
        return mode() != LIST;
    }

    /** Der gezeigte Zeitraum, in der Liste null. */
    LocalDate[] shown() {
        return on() ? range(mode(), at == null ? today() : at) : null;
    }

    void choice(LinearLayout page) {
        page.addView(Ui.choice(a, new String[] {T.t("Liste"), T.t("Woche"), T.t("Monat"), T.t("3 Monate"), T.t("Jahr")}, mode(), this::mode), Ui.full(a, 12));
    }

    private LocalDate today() {
        return LocalDate.now(a.zone);
    }

    /** Der erste und der letzte Tag, den eine Ansicht zeigt. */
    static LocalDate[] range(int mode, LocalDate at) {
        LocalDate first = at.withDayOfMonth(1);
        if (mode == WEEK) {
            LocalDate monday = at.with(DayOfWeek.MONDAY);
            return new LocalDate[] {monday, monday.plusDays(6)};
        }
        if (mode == YEAR) return new LocalDate[] {at.withDayOfYear(1), at.withDayOfYear(1).plusYears(1).minusDays(1)};
        return new LocalDate[] {first, first.plusMonths(mode == QUARTER ? 3 : 1).minusDays(1)};
    }

    /** Eine Seite weiter oder zurück, null = dort endet der Kalender. */
    static LocalDate step(int mode, LocalDate at, int by, LocalDate today) {
        LocalDate d = range(mode, at)[0];
        d = mode == WEEK ? d.plusWeeks(by) : mode == YEAR ? d.plusYears(by) : d.plusMonths((mode == QUARTER ? 3 : 1) * by);
        LocalDate[] r = range(mode, d);
        return r[1].isBefore(Dates.first(today)) || r[0].isAfter(Dates.last(today)) ? null : d;
    }

    /** true = darunter stehen schon Knöpfe zum Eintragen an dem gewählten Tag. */
    boolean draw(LinearLayout page) {
        LocalDate today = today();
        // Lief die App über Mitternacht weiter, gilt der neue Tag.
        if (drawn != null && !drawn.equals(today)) at = picked = null;
        drawn = today;
        if (at == null || at.isBefore(Dates.first(today)) || at.isAfter(Dates.last(today))) at = today;
        int mode = mode();
        LocalDate[] r = range(mode, at);
        head(page, mode, r, today);
        List<Dates.Row> rows = dates.span(r[0].toEpochDay(), r[1].toEpochDay());
        List<Object[]> free = dates.free(r[0].toEpochDay(), r[1].toEpochDay());
        feasts = dates.feasts(r[0].toEpochDay(), r[1].toEpochDay());
        Map<Long, List<Dates.Row>> days = new HashMap<>();
        for (Dates.Row x : rows) days.computeIfAbsent(x.epoch(a.zone), k -> new ArrayList<>()).add(x);
        Set<Long> off = new HashSet<>();
        for (Object[] f : free) {
            Holidays.Span s = (Holidays.Span) f[0];
            for (long d = Math.max(s.from, r[0].toEpochDay()); d <= Math.min(s.to, r[1].toEpochDay()); d++) off.add(d);
        }
        if (mode == WEEK) {
            for (LocalDate d = r[0]; !d.isAfter(r[1]); d = d.plusDays(1)) day(page, d, days, free, today, false);
            return false;
        }
        if (mode == YEAR) {
            year(page, r[0], days, off, today);
            legend(page, r, true);
            if (dates.filtered()) dates.find.range(page, r[0].toEpochDay(), r[1].toEpochDay());
            a.life.hint(page, T.t("Tippe auf einen Monat, um ihn groß zu sehen."));
            return false;
        }
        if (picked == null || picked.isBefore(r[0]) || picked.isAfter(r[1])) picked = today.isBefore(r[0]) || today.isAfter(r[1]) ? null : today;
        for (int i = 0; i < (mode == QUARTER ? 3 : 1); i++) {
            YearMonth m = YearMonth.from(r[0]).plusMonths(i);
            if (mode == QUARTER) page.addView(Ui.title(a, m.format(T.date("LLLL yyyy"))));
            month(page, m, days, off, today);
        }
        legend(page, r, false);
        // Mit Filter steht hier alles davon. Ein angetippter Tag bleibt darüber, sonst sähe man ihn nicht.
        boolean all = dates.filtered(), low = all && today.equals(picked);
        if (all && low) dates.find.range(page, r[0].toEpochDay(), r[1].toEpochDay());
        if (picked == null) a.life.hint(page, T.t("Tippe auf einen Tag, um seine Termine zu sehen."));
        else day(page, picked, days, free, today, true);
        if (all && !low) dates.find.range(page, r[0].toEpochDay(), r[1].toEpochDay());
        if (Holidays.known() < r[1].toEpochDay() && !free.isEmpty()) a.life.hint(page, T.t("Amtliche Schulferien kennt die App erst bis {0}.", LifePage.date(Holidays.known())));
        return picked != null;
    }

    private void head(LinearLayout page, int mode, LocalDate[] r, LocalDate today) {
        String name = mode == WEEK ? T.t("Woche {0}, {1} bis {2}", r[0].get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), Ui.day(r[0]), r[1].format(T.date("d.M.yyyy")))
                : mode == YEAR ? r[0].getYear() + "" : mode == MONTH ? r[0].format(T.date("LLLL yyyy")) : T.t("{0} bis {1}", r[0].format(T.date("LLL")), r[1].format(T.date("LLL yyyy")));
        LocalDate back = step(mode, at, -1, today), next = step(mode, at, 1, today);
        a.flip = Slide.flip(back == null ? null : () -> go(back), next == null ? null : () -> go(next));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        View l = Ui.icon(a, R.drawable.ic_back, "Zurückblättern", () -> go(back)), n = Ui.icon(a, R.drawable.ic_next, "Weiterblättern", () -> go(next));
        l.setVisibility(back == null ? View.INVISIBLE : View.VISIBLE);
        n.setVisibility(next == null ? View.INVISIBLE : View.VISIBLE);
        row.addView(l, p);
        TextView title = Ui.button(a, name + "  ▾", false, v -> years(today));
        title.setContentDescription(name + ", " + T.t("Jahr wählen"));
        row.addView(title, Ui.share(a, 6));
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        q.setMarginStart(Ui.dp(a, 6));
        row.addView(n, q);
        page.addView(row, Ui.full(a, 12));
        if (today.isBefore(r[0]) || today.isAfter(r[1])) page.addView(Ui.button(a, T.t("Zu heute"), false, v -> {
            picked = today;
            go(today);
        }), Ui.full(a, 8));
    }

    /** Der Monat mit diesem Tag, der Tag ist gewählt. */
    void pick(LocalDate d) {
        prefs().edit().putInt("view", MONTH).apply();
        at = picked = d;
        kept = true;
        drawn = today();
    }

    private void go(LocalDate d) {
        at = d;
        a.render();
    }

    private void years(LocalDate today) {
        int first = Dates.first(today).getYear(), n = Dates.last(today).getYear() - first + 1;
        String[] names = new String[n];
        for (int i = 0; i < n; i++) names[i] = first + i + (first + i == today.getYear() ? " (" + T.t("dieses Jahr") + ")" : "");
        new Popup(a).setTitle(T.t("Jahr wählen")).setItems(names, (d, i) -> go(at.withYear(first + i))).show();
    }

    /** Die Dreiecke eines Tages: je Person und Art eines, {Name, Richtung}. Geburtstage haben ihr eigenes Zeichen. */
    static List<Object[]> marks(List<Dates.Row> rows) {
        List<Object[]> l = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (rows != null) for (Dates.Row r : rows) {
            if (r.kind.equals(Birthdays.NAME) || r.off) continue;
            for (String n : DatesPage.people(r)) if (seen.add(Tri.way(r) + n)) l.add(new Object[] {n, Tri.way(r)});
        }
        return l;
    }

    /** Der Wochentag, kurz und ohne Punkt. */
    private static String weekday(DayOfWeek d) {
        return d.getDisplayName(TextStyle.SHORT_STANDALONE, T.locale()).replace(".", "");
    }

    // ---------------------------------------------------------------- Monat

    private void month(LinearLayout page, YearMonth m, Map<Long, List<Dates.Row>> days, Set<Long> off, LocalDate today) {
        LinearLayout box = Ui.column(a), week = Ui.row(a);
        for (DayOfWeek d : DayOfWeek.values()) {
            TextView t = Ui.text(a, weekday(d), 12, Ui.DIM);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            week.addView(t, Ui.share(a, 0));
        }
        box.addView(week);
        LocalDate d = m.atDay(1).with(DayOfWeek.MONDAY);
        while (!d.isAfter(m.atEndOfMonth())) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < 7; i++, d = d.plusDays(1)) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 50), 1);
                p.setMargins(Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1));
                row.addView(YearMonth.from(d).equals(m) ? cell(d, days.get(d.toEpochDay()), off.contains(d.toEpochDay()), today) : new View(a), p);
            }
            box.addView(row);
        }
        page.addView(box, Ui.full(a, 10));
    }

    private View cell(LocalDate d, List<Dates.Row> rows, boolean free, LocalDate today) {
        LinearLayout c = Ui.column(a), marks = Ui.row(a);
        boolean on = d.equals(picked);
        Feast.Day feast = feasts.get(d.toEpochDay());
        c.setGravity(Gravity.CENTER);
        android.graphics.drawable.RippleDrawable back = Ui.box(a, on ? Ui.RAISED : feast != null && !feast.partly ? Ui.FEAST : free ? Ui.TODO : Ui.SURFACE, 10);
        // Der gewählte Tag bekommt einen Rand statt einer Füllung, sonst gingen die Farben der Personen unter.
        if (on) ((android.graphics.drawable.GradientDrawable) back.getDrawable(0)).setStroke(Ui.dp(a, 2), Ui.ACCENT);
        c.setBackground(back);
        TextView n = d.equals(today) ? Ui.head(a, d.getDayOfMonth() + "", 17) : Ui.text(a, d.getDayOfMonth() + "", 15, Ui.TEXT);
        n.setTextColor(d.equals(today) ? Ui.ACCENT : Ui.TEXT);
        n.setGravity(Gravity.CENTER);
        c.addView(n);
        marks.setGravity(Gravity.CENTER);
        boolean cake = false;
        if (rows != null) for (Dates.Row r : rows) cake |= r.kind.equals(Birthdays.NAME);
        List<Object[]> l = marks(rows);
        List<Thing> bins = dates.bins(d.toEpochDay());
        int room = MONTHLY - (cake ? 1 : 0);
        if (cake) marks.addView(Ui.text(a, "🎂", 10, Ui.TEXT));
        // Reicht der Platz nicht, steht statt des letzten Dreiecks ein Plus.
        for (int k = 0; k < (l.size() > room ? room - 1 : l.size()); k++) marks.addView(new Tri(a, dates.color((String) l.get(k)[0]), (Integer) l.get(k)[1]), size());
        if (l.size() > room) marks.addView(Ui.text(a, "+", 11, Ui.TEXT));
        c.addView(marks, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 16)));
        if (!bins.isEmpty()) {
            // Je Tonne ein Stück Balken am unteren Rand.
            LinearLayout bar = Ui.row(a);
            for (Thing t : bins) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(a, 6), 1);
                p.setMargins(Ui.dp(a, 1), 0, Ui.dp(a, 1), 0);
                bar.addView(strip(Bins.COLORS[Bins.kind(t)]), p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 6));
            p.setMargins(Ui.dp(a, 5), 0, Ui.dp(a, 5), 0);
            c.addView(bar, p);
        }
        c.setSelected(on);
        // Vorgelesen wird der ganze Tag, die Dreiecke allein sagen nichts.
        c.setContentDescription(d.format(T.date("EEEE, d. MMMM")) + (feast == null ? "" : ", " + feast.name) + ", " + count(rows) + (l.isEmpty() ? "" : ", " + T.t("Für: {0}", who(l))) + (cake ? ", " + T.t("Geburtstag") : "") + (free ? ", " + T.t("Schulferien") : "") + (bins.isEmpty() ? "" : ", " + T.t("Müllabfuhr") + ": " + Bins.names(bins)));
        for (int i = 0; i < c.getChildCount(); i++) c.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        c.setOnClickListener(v -> {
            picked = d;
            a.render();
        });
        return c;
    }

    private static String count(List<Dates.Row> rows) {
        int n = rows == null ? 0 : rows.size();
        return n == 0 ? T.t("Nichts eingetragen") : n == 1 ? T.t("1 Eintrag") : T.t("{0} Einträge", n);
    }

    private String who(List<Object[]> marks) {
        Set<String> l = new java.util.LinkedHashSet<>();
        for (Object[] x : marks) l.add(((String) x[0]).isEmpty() ? T.t("Alle") : (String) x[0]);
        return String.join(", ", l);
    }

    private View dot(int color) {
        View v = new View(a);
        v.setBackground(Ui.box(a, color, 4));
        return v;
    }

    private View strip(int color) {
        View v = new View(a);
        v.setBackground(Ui.box(a, color, 3));
        return v;
    }

    private LinearLayout.LayoutParams size() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 9), Ui.dp(a, 9));
        p.setMargins(Ui.dp(a, 1), 0, Ui.dp(a, 1), 0);
        return p;
    }

    /** Erst wer, dann was. */
    private void legend(LinearLayout page, LocalDate[] r, boolean year) {
        Set<String> there = dates.there(r[0].toEpochDay(), r[1].toEpochDay());
        List<View> cells = new ArrayList<>();
        List<String> all = new ArrayList<>(dates.names());
        all.add(0, "");
        for (String n : there) if (!all.contains(n)) all.add(n);
        for (String n : all) if (there.contains(n)) cells.add(sign(new Tri(a, dates.color(n), Tri.UP), n.isEmpty() ? T.t("Alle") : n, dates.picked(n), () -> dates.pick(n)));
        rows(page, cells, 8);
        cells.clear();
        cells.add(sign(new Tri(a, Ui.DIM, Tri.UP), T.t("Termin"), DatesPage.OWN));
        cells.add(sign(new Tri(a, Ui.DIM, Tri.DOWN), T.t("Schule und Kita"), DatesPage.SCHOOL));
        cells.add(sign(new Tri(a, Ui.DIM, Tri.SIDE), T.t("Schließtag"), DatesPage.CLOSED));
        cells.add(sign(year ? new Tri(a, Ui.NOTE_TITLE, Tri.UP) : Ui.text(a, "🎂", 11, Ui.TEXT), T.t("Geburtstag"), DatesPage.CAKES));
        cells.add(sign(dot(Ui.TODO), T.t("Schulferien"), DatesPage.FREE));
        if (dates.feasting()) cells.add(sign(dot(Ui.FEAST), T.t("Feiertag"), DatesPage.FEAST));
        boolean bins = a.bins.linked() || dates.bins();
        if (bins) cells.add(sign(Ui.text(a, "🗑️", 11, Ui.TEXT), T.t("Müllabfuhr"), DatesPage.BINS));
        rows(page, cells, 6);
        cells.clear();
        // Welcher Balken welche Tonne ist. Jeder davon filtert auf diese eine Tonne.
        Set<String> seen = new HashSet<>();
        if (bins) for (Thing t : Bins.all(a.bins.things())) if (seen.add(Bins.key(t))) cells.add(sign(strip(Bins.COLORS[Bins.kind(t)]), Bins.label(t), dates.picked(t), () -> dates.pick(t)));
        rows(page, cells, 6);
        a.life.hint(page, T.t("Tippe auf ein Zeichen, um nur das zu sehen. Noch ein Tipp zeigt wieder alles."));
    }

    /** Drei je Zeile, untereinander ausgerichtet. */
    private void rows(LinearLayout page, List<View> cells, int top) {
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % 3 == 0) page.addView(row = Ui.row(a), Ui.full(a, i == 0 ? top : 4));
            row.addView(cells.get(i), Ui.share(a, i % 3 == 0 ? 0 : 4));
        }
        for (int i = cells.size(); i % 3 != 0; i++) row.addView(new View(a), Ui.share(a, 4));
    }

    private View sign(View v, String name, int kind) {
        return sign(v, name, dates.picked(kind), () -> dates.pick(kind));
    }

    /** Zeichen und Name, zum Filtern antippbar. */
    private View sign(View v, String name, boolean on, Runnable tap) {
        LinearLayout one = Ui.row(a);
        one.setGravity(Gravity.CENTER_VERTICAL);
        one.setMinimumHeight(Ui.dp(a, 44));
        one.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
        android.graphics.drawable.RippleDrawable back = Ui.box(a, on ? Ui.RAISED : Ui.SURFACE, 10);
        // Die Farbe des Zeichens bleibt erkennbar, deshalb ein Rand statt einer Füllung.
        if (on) ((android.graphics.drawable.GradientDrawable) back.getDrawable(0)).setStroke(Ui.dp(a, 2), Ui.ACCENT);
        one.setBackground(back);
        LinearLayout.LayoutParams p = v instanceof TextView ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT) : new LinearLayout.LayoutParams(Ui.dp(a, 11), Ui.dp(a, 11));
        p.setMarginEnd(Ui.dp(a, 6));
        one.addView(v, p);
        one.addView(Ui.text(a, name, 13, on ? Ui.TEXT : Ui.DIM), Ui.share(a, 0));
        for (int i = 0; i < one.getChildCount(); i++) one.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        one.setSelected(on);
        one.setContentDescription(T.t("Filter: {0}", name) + ", " + (on ? T.t("An") : T.t("Aus")));
        one.setOnClickListener(x -> tap.run());
        return one;
    }

    // ---------------------------------------------------------------- Ein Tag

    private void day(LinearLayout page, LocalDate d, Map<Long, List<Dates.Row>> days, List<Object[]> free, LocalDate today, boolean add) {
        long e = d.toEpochDay();
        TextView title = Ui.title(a, (d.equals(today) ? T.t("Heute") + ", " : "") + d.format(T.date(add ? "EEEE, d. MMMM yyyy" : "EEEE, d. MMMM")));
        if (d.equals(today)) title.setTextColor(Ui.ACCENT);
        page.addView(title);
        // Haben mehrere Kinder dieselben Ferien, genügt eine Zeile.
        Map<String, List<String>> off = new LinkedHashMap<>();
        for (Object[] f : free) if (((Holidays.Span) f[0]).has(e)) off.computeIfAbsent(T.t(((Holidays.Span) f[0]).title), k -> new ArrayList<>()).add((String) f[1]);
        for (Map.Entry<String, List<String>> f : off.entrySet()) page.addView(Ui.text(a, "🏖️ " + f.getKey() + " (" + dates.who(f.getValue()) + ")", 14, Ui.DIM), Ui.full(a, 4));
        dates.meals(page, e);
        List<Dates.Row> l = days.get(e);
        if (l != null) for (Dates.Row r : l) dates.row(page, r);
        else page.addView(Ui.text(a, T.t("Nichts eingetragen"), 14, Ui.DIM), Ui.full(a, 4));
        if (!add || !dates.may()) return;
        page.addView(Ui.button(a, T.t("Termin an diesem Tag eintragen"), false, v -> dates.edit(e)), Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Geburtstag an diesem Tag eintragen"), false, v -> dates.birthday(null, e)), Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Jahr

    private void year(LinearLayout page, LocalDate first, Map<Long, List<Dates.Row>> days, Set<Long> off, LocalDate today) {
        LinearLayout row = null;
        Map<Long, List<Thing>> bins = dates.binned(first.toEpochDay(), first.plusYears(1).toEpochDay() - 1);
        for (int i = 0; i < 12; i++) {
            if (i % 3 == 0) page.addView(row = Ui.row(a), Ui.full(a, 8));
            YearMonth m = YearMonth.from(first).plusMonths(i);
            Small v = new Small(a, m, days, bins, off, feasts, today, dates);
            v.setOnClickListener(x -> {
                at = m.atDay(1);
                prefs().edit().putInt("view", MONTH).apply();
                a.render();
            });
            row.addView(v, Ui.share(a, i % 3 == 0 ? 0 : 8));
        }
    }

    /** Ein kleiner Monat in der Jahresansicht. */
    private static final class Small extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final YearMonth month;
        private final Set<Long> off;
        private final Map<Long, Feast.Day> feasts;
        private final LocalDate today;
        /** Je Tag die Farben und Richtungen, einmal ausgerechnet und nicht bei jedem Zeichnen. */
        private final int[][] tris = new int[32][];
        private final boolean[] cakes = new boolean[32];
        private final Map<Long, List<Thing>> bins;

        Small(Context c, YearMonth month, Map<Long, List<Dates.Row>> days, Map<Long, List<Thing>> bins, Set<Long> off, Map<Long, Feast.Day> feasts, LocalDate today, DatesPage dates) {
            super(c);
            this.feasts = feasts;
            this.bins = bins;
            this.month = month;
            this.off = off;
            this.today = today;
            setBackground(Ui.box(c, Ui.SURFACE, 12));
            List<Dates.Row> l = new ArrayList<>();
            for (int d = 1; d <= month.lengthOfMonth(); d++) if (days.containsKey(month.atDay(d).toEpochDay())) l.addAll(days.get(month.atDay(d).toEpochDay()));
            setContentDescription(month.format(T.date("LLLL yyyy")) + ", " + count(l));
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                List<Dates.Row> rows = days.get(month.atDay(d).toEpochDay());
                List<Object[]> marks = marks(rows);
                if (rows != null) for (Dates.Row r : rows) cakes[d] |= r.kind.equals(Birthdays.NAME);
                int n = Math.min(marks.size(), YEARLY - (cakes[d] ? 1 : 0));
                tris[d] = new int[2 * n];
                for (int k = 0; k < n; k++) {
                    tris[d][2 * k] = dates.color((String) marks.get(k)[0]);
                    tris[d][2 * k + 1] = (Integer) marks.get(k)[1];
                }
            }
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 158));
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, pad = 7 * d, wide = (getWidth() - 2 * pad) / 7, high = 21 * d, top = 27 * d;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(13 * d);
            paint.setColor(YearMonth.from(today).equals(month) ? Ui.ACCENT : Ui.TEXT);
            c.drawText(month.format(T.date("LLLL")), getWidth() / 2f, 18 * d, paint);
            paint.setTextSize(9.5f * d);
            int first = month.atDay(1).getDayOfWeek().getValue() - 1;
            for (int n = 1; n <= month.lengthOfMonth(); n++) {
                int at = first + n - 1, col = T.rtl() ? 6 - at % 7 : at % 7;
                float x = pad + (col + 0.5f) * wide, y = top + (at / 7 + 0.5f) * high;
                LocalDate day = month.atDay(n);
                Feast.Day feast = feasts.get(day.toEpochDay());
                boolean red = feast != null && !feast.partly;
                if (red || off.contains(day.toEpochDay())) {
                    paint.setColor(red ? Ui.FEAST : Ui.TODO);
                    c.drawRect(x - wide / 2, y - high / 2 + d, x + wide / 2, y + high / 2 - d, paint);
                }
                int count = tris[n].length / 2 + (cakes[n] ? 1 : 0);
                paint.setColor(day.equals(today) ? Ui.ACCENT : count > 0 ? Ui.TEXT : Ui.DIM);
                c.drawText(n + "", x, y + (count > 0 ? 0 : 3.5f * d), paint);
                // Nur mit dem Filter „Müllabfuhr“, sonst wäre es zu voll.
                List<Thing> out = bins.getOrDefault(day.toEpochDay(), java.util.Collections.emptyList());
                float piece = (wide - 3 * d) / Math.max(1, out.size());
                for (int k = 0; k < out.size(); k++) {
                    paint.setColor(Bins.COLORS[Bins.kind(out.get(k))]);
                    c.drawRect(x - wide / 2 + 1.5f * d + k * piece, y + 5.5f * d, x - wide / 2 + 1.5f * d + (k + 1) * piece, y + 8.5f * d, paint);
                }
                // Darunter wer an dem Tag etwas hat. Geburtstage stehen vorn und sind gelb.
                float gap = 0.3f * d, half = Math.min(2.4f * d, (wide - 2.4f * d - 2 * gap * (count - 1)) / (2 * count)), left = x - (count - 1) * (half + gap);
                for (int k = 0; k < count; k++) {
                    int i = cakes[n] ? k - 1 : k;
                    Tri.draw(c, paint, left + 2 * k * (half + gap), y + 6 * d, half, i < 0 ? Ui.NOTE_TITLE : tris[n][2 * i], i < 0 ? Tri.UP : tris[n][2 * i + 1]);
                }
            }
        }
    }
}
