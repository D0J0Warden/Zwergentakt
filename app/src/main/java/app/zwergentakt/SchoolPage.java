package app.zwergentakt;

import android.app.AlertDialog;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Speiseplan, Schulferien sowie Klassenarbeiten und Prüfungen, je Kind. */
final class SchoolPage {
    private final MainActivity a;
    /** Wochen vor oder nach der aktuellen auf dem Speiseplan. */
    private int week;
    /** Zuletzt gelöscht, eine Minute lang direkt hier zurückzuholen. */
    private Thing gone;
    private long goneAt;

    SchoolPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> {
            week = 0;
            a.back();
        }));
        if (tab == MainActivity.MEALS) meals(page);
        else if (tab == MainActivity.HOLIDAYS) holidays(page);
        else exams(page);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    /** Ob dieses Handy hier etwas eintragen darf. */
    private boolean writes() {
        return a.store.can(Thing.MEAL);
    }

    private static String days(long n) {
        return n == 0 ? T.t("heute") : n == 1 ? T.t("morgen") : T.t("in {0} Tagen", n);
    }

    // ---------------------------------------------------------------- Speiseplan

    private Thing meal(long day) {
        return meal(a.store, day);
    }

    static Thing meal(Store s, long day) {
        for (Thing t : s.things) if (t.kind.equals(Thing.MEAL) && t.at == day) return t;
        return null;
    }

    /** Am Wochenende zählt schon die nächste Woche. */
    private LocalDate monday() {
        LocalDate d = LocalDate.now(a.zone);
        if (d.getDayOfWeek().getValue() >= 6) d = d.plusDays(2);
        return d.with(DayOfWeek.MONDAY).plusWeeks(week);
    }

    private void meals(LinearLayout page) {
        a.life.head(page, "Speiseplan", T.t("Was es in Kita oder Schule zu essen gibt. Das Gericht von heute steht auch auf der Seite Heute."));
        LocalDate monday = week(page);
        if (writes()) Capture.row(a, page, Split.MEAL, monday);
        undo(page);
        boolean empty = true, before = false;
        for (int i = 0; i < 5; i++) {
            LocalDate d = monday.plusDays(i);
            long day = d.toEpochDay();
            Thing t = meal(day);
            String free = free(a.store, day);
            empty &= t == null;
            before |= meal(day - 7) != null;
            String name = d.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, T.locale()) + (day == today() ? ", " + T.t("heute") : "");
            a.life.line(page, t == null ? name : t.title, t == null ? free : name + (t.text.isEmpty() ? "" : "\n" + t.text), t == null && free.isEmpty() && writes() ? "+" : "", writes() ? () -> meal(d, t) : null);
            if (t != null && writes()) Slide.first(page.getChildAt(page.getChildCount() - 1), Ui.SURFACE, () -> drop(t));
            Attach.show(a, page, t);
        }
        if (empty && before && writes()) page.addView(Ui.button(a, T.t("Von letzter Woche übernehmen"), false, v -> {
            for (int i = 0; i < 5; i++) {
                Thing old = meal(monday.toEpochDay() + i - 7);
                if (old != null) keep(monday.toEpochDay() + i, old.title, old.text);
            }
            a.changed();
        }), Ui.full(a, 10));
        if (!empty && writes()) a.life.hint(page, T.t("Zum Löschen den Eintrag nach links wischen oder antippen. Zwischen den Wochen wechselst du mit den Pfeilen oder einem Wisch daneben."));
        a.life.hint(page, T.t("Ein Foto vom Speiseplan kannst du unter Kita bei „Fotos und Dokumente“ ablegen."));
    }

    /** Feiertag, Ferien oder Schließtag, leer = nichts davon. */
    static String free(Store s, long day) {
        Holidays.Span off = Holidays.on(s.things, day);
        Thing closed = Life.closed(s.things, day);
        Feast.Day feast = Feast.on(Holidays.land(s.things), day);
        return feast != null ? T.t(feast.name) : off != null ? T.t(off.title) : closed != null ? closed.title : "";
    }

    private void drop(Thing t) {
        gone = t;
        goneAt = android.os.SystemClock.elapsedRealtime();
        a.store.things.removeIf(x -> x.id.equals(t.id));
        a.changed();
    }

    private void undo(LinearLayout page) {
        if (gone == null || android.os.SystemClock.elapsedRealtime() - goneAt > 60_000) return;
        Thing t = gone;
        if (meal(t.at) != null) return;
        LinearLayout row = Ui.row(a);
        TextView text = Ui.text(a, T.t("Gelöscht: {0}", t.title), 15, Ui.DIM);
        text.setMaxLines(2);
        row.addView(text, Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Rückgängig"), false, v -> {
            gone = null;
            keep(t.at, t.title, t.text);
            a.changed();
        }));
        page.addView(row, Ui.full(a, 12));
    }

    /** Zeigt nach dem Übernehmen die Woche, in der der Plan anfängt, wenn sie noch kommt. */
    void show(long day) {
        week = 0;
        long by = day - monday().toEpochDay();
        if (by >= 7 && by < 400) week = (int) (by / 7);
    }

    /** Die gezeigte Woche mit Pfeilen zum Blättern. */
    LocalDate week(LinearLayout page) {
        LocalDate monday = monday();
        a.flip = Slide.flip(() -> turn(-1), () -> turn(1));
        LinearLayout row = Ui.row(a);
        row.addView(arrow(-1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        TextView title = Ui.text(a, T.t("{0} bis {1}", monday.format(T.date("d.M.")), monday.plusDays(4).format(T.date("d.M.yyyy"))), 17, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        row.addView(title, Ui.share(a, 0));
        row.addView(arrow(1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(row, Ui.full(a, 10));
        return monday;
    }

    private ImageView arrow(int by) {
        return Ui.icon(a, by < 0 ? R.drawable.ic_back : R.drawable.ic_next, by < 0 ? T.t("Eine Woche zurück") : T.t("Eine Woche weiter"), () -> turn(by));
    }

    private void turn(int by) {
        week += by;
        a.render();
    }

    /** Ein Eintrag je Tag mit fester Kennung, damit zwei Handys ihn nicht doppelt anlegen. */
    Thing keep(long day, String title, String text) {
        Thing t = Life.single(a.store, Thing.MEAL, "" + day);
        t.at = day;
        t.title = title;
        t.text = text;
        Life.put(a.store, t);
        return t;
    }

    private void meal(LocalDate day, Thing old) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Gericht, zum Beispiel Nudeln mit Tomatensoße"), old == null ? "" : old.title), text = a.field(T.t("Notiz (optional), zum Beispiel ohne Nüsse"), old == null ? "" : old.text);
        box.addView(name);
        box.addView(text, Ui.full(a, 8));
        Attach more = new Attach(a, old, text);
        box.addView(more.view, Ui.full(a, 10));
        a.life.show(day.format(T.date("EEEE, d. MMMM")), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            more.save(keep(day.toEpochDay(), LifePage.get(name), LifePage.get(text)));
        }, old == null ? null : () -> {
            a.store.things.removeIf(x -> x.id.equals(old.id));
            a.changed();
        });
    }

    /** Ob für heute oder später etwas auf dem Speiseplan steht. */
    boolean planned() {
        for (Thing t : a.store.things) if (t.kind.equals(Thing.MEAL) && t.at >= today()) return true;
        return false;
    }

    /** Das Gericht von heute, null = nichts eingetragen. */
    String mealToday() {
        Thing t = meal(today());
        return t == null ? null : t.title + (t.text.isEmpty() ? "" : " (" + t.text + ")");
    }

    // ---------------------------------------------------------------- Schulferien

    private void holidays(LinearLayout page) {
        a.life.head(page, "Schulferien", T.t("Für jedes Kind eigene, falls die Schule in einem anderen Bundesland liegt. In den Ferien erinnert der Stundenplan nicht ans Packen."));
        a.dates.link(page);
        String land = Holidays.land(a.store.things);
        boolean parent = a.store.role == Role.PARENT;
        if (parent || !land.isEmpty()) page.addView(Ui.button(a, land.isEmpty() ? T.t("Bundesland wählen") : T.t("Bundesland: {0}", Holidays.name(land)), land.isEmpty(), v -> {
            if (parent) land();
        }), Ui.full(a, 14));
        List<Holidays.Span> list = Holidays.from(a.store.things, today());
        for (Holidays.Span s : list) {
            String when = s.from == s.to ? LifePage.date(s.from) : T.t("{0} bis {1}", LifePage.date(s.from), LifePage.date(s.to));
            String right = s.has(today()) ? T.t("noch {0} Tage", s.to - today() + 1) : s.from - today() <= 100 ? days(s.from - today()) : "";
            a.life.line(page, T.t(s.title), when, right, s.own == null || !writes() ? null : () -> a.life.remove(s.own, s.title));
        }
        if (list.isEmpty()) a.life.hint(page, T.t("Noch keine Ferien eingetragen."));
        if (writes()) page.addView(Ui.button(a, T.t("Eigenen freien Tag eintragen"), false, v -> a.pickFuture(this::off)), Ui.full(a, 10));
        a.life.hint(page, T.t("Bewegliche Ferientage legt jede Schule selbst fest, trage sie hier ein. Auf den Nordseeinseln und Halligen in Schleswig-Holstein gelten teils andere Termine."));
        a.life.hint(page, T.t("Quelle: Kultusministerkonferenz, Stand {0}, bis Sommer {1}. Ohne Gewähr, im Zweifel gilt die Auskunft der Schule. Zwergentakt gehört zu keiner Behörde.", LifePage.date(LocalDate.parse(Holidays.AS_OF).toEpochDay()), LocalDate.ofEpochDay(Holidays.known()).getYear() + ""));
        page.addView(Ui.button(a, T.t("Quelle öffnen"), false, v -> a.browse(Holidays.URL)), Ui.full(a, 8));
    }

    private void land() {
        String[] names = new String[Holidays.NAMES.length + 1];
        System.arraycopy(Holidays.NAMES, 0, names, 0, Holidays.NAMES.length);
        names[names.length - 1] = T.t("Keines");
        new Popup(a).setTitle(T.t("Wo geht {0} zur Schule?", a.babyName())).setItems(names, (d, i) -> {
            Thing t = Life.single(a.store, Thing.LAND, "school");
            t.text = i < Holidays.CODES.length ? Holidays.CODES[i] : "";
            Life.put(a.store, t);
            a.changed();
            a.askNotifications();
        }).show();
    }

    private void off(long first) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Zum Beispiel beweglicher Ferientag"), "");
        box.addView(name);
        int[] count = {1};
        box.addView(Ui.text(a, T.t("Wie viele Tage ab {0}?", LifePage.date(first)), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(Ui.choice(a, new String[] {"1", "2", "3", "4", "5"}, 0, i -> count[0] = i + 1), Ui.full(a, 6));
        a.life.show(T.t("Freier Tag"), box, () -> {
            Thing t = a.life.make(Thing.OFF, LifePage.get(name).isEmpty() ? T.t("Freier Tag") : LifePage.get(name));
            t.at = first;
            t.count = count[0];
            a.store.things.add(t);
            a.changed();
        }, null);
    }

    /** Die laufenden oder nächsten Ferien, null ohne Angaben. */
    String next() {
        List<Holidays.Span> l = Holidays.from(a.store.things, today());
        if (l.isEmpty()) return null;
        Holidays.Span s = l.get(0);
        return s.has(today()) ? T.t("{0} bis {1}", T.t(s.title), a.life.day(s.to)) : T.t("{0}: {1}", T.t(s.title), days(s.from - today()));
    }

    /** Für die Seite Heute: ab zwei Wochen vorher, null = nichts. */
    String holidaySoon() {
        List<Holidays.Span> l = Holidays.from(a.store.things, today());
        return l.isEmpty() || l.get(0).from - today() > 14 ? null : next();
    }

    // ---------------------------------------------------------------- Klassenarbeiten und Prüfungen

    private void exams(LinearLayout page) {
        a.life.head(page, "Klassenarbeiten und Prüfungen", T.t("Trage ein, was gelernt werden soll. Die App verteilt die Themen auf die Tage davor. Was liegen bleibt, rückt weiter."));
        a.dates.link(page);
        boolean may = a.store.can(Rights.EXAMS);
        if (may) page.addView(Ui.button(a, T.t("Neue Arbeit oder Prüfung"), true, v -> exam(null)), Ui.full(a, 14));
        if (may) Capture.row(a, page, Split.EXAM, null);
        List<Thing> open = Exams.open(a.store.things), done = Life.of(a.store.things, Thing.TASK);
        if (open.isEmpty()) a.life.hint(page, T.t("Nichts offen."));
        for (Thing t : open) {
            long left = t.at - today();
            LinearLayout box = Ui.column(a), top = Ui.row(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 14));
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            LinearLayout words = Ui.column(a);
            words.addView(Ui.head(a, t.title, 18));
            words.addView(Ui.text(a, T.t(Exams.type(t)) + ", " + a.life.day(t.at) + (left > 1 ? ", " + days(left) : left < 0 ? ". " + T.t("Schon vorbei, trage das Ergebnis ein.") : ""), 14, left <= 3 ? Ui.ACCENT : Ui.DIM));
            if (!t.text.isEmpty()) words.addView(Ui.text(a, t.text, 14, Ui.DIM));
            top.addView(words, Ui.share(a, 0));
            if (left >= 0 && Cal.here(a)) top.addView(Cal.icon(a, () -> Cal.add(a, T.t(Exams.type(t)) + ": " + t.title, a.store.name, Find.time(t, a.zone), 0, 1, "", t.text, 0)), SendForm.size(a));
            if (may) top.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> exam(t)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
            box.addView(top);
            List<String> now = Exams.today(t, today());
            List<Exams.Topic> topics = Exams.topics(t);
            int learned = 0;
            for (Exams.Topic x : topics) if (x.done > 0) learned++;
            if (!topics.isEmpty()) box.addView(Ui.text(a, T.t("{0} von {1} Themen gelernt", learned, topics.size()), 14, Ui.DIM), Ui.full(a, 6));
            for (Exams.Topic x : topics) a.life.tick(box, x.name, now.contains(x.name) ? T.t("Heute dran") : "", x.done > 0, () -> {
                if (!may) return;
                Exams.toggle(t, x.name, today());
                Life.put(a.store, t);
                a.changed();
            }, null);
            Attach.show(a, box, t);
            if (may && left <= 0) box.addView(Ui.button(a, T.t("Geschrieben, Ergebnis eintragen"), true, v -> grade(t)), Ui.full(a, 10));
            page.addView(box, Ui.full(a, 10));
        }
        done.removeIf(t -> !Exams.is(t) || t.count == 0);
        done.sort((x, y) -> Long.compare(y.at, x.at));
        if (done.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Geschafft")));
        for (Thing t : done) a.life.line(page, t.title, T.t(Exams.type(t)) + ", " + LifePage.date(t.at), t.value > 0 ? grade(t.value) : "", may ? () -> grade(t) : null);
    }

    private static String grade(double tenths) {
        double v = tenths / 10;
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(T.locale(), "%.1f", v);
    }

    private void grade(Thing t) {
        LinearLayout box = a.life.form();
        EditText e = a.field(T.t("Note oder Punkte (optional)"), t.value > 0 ? grade(t.value) : "");
        box.addView(e);
        AlertDialog.Builder b = new Popup(a).setTitle(t.title).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> {
            int n = Exams.grade(LifePage.get(e));
            if (n < 0) {
                a.toast(T.t("Diese Note verstehe ich nicht. Möglich sind zum Beispiel 2, 2,5, 2- oder Punkte bis 15."));
                return;
            }
            t.count = 1;
            t.value = n;
            Life.put(a.store, t);
            a.changed();
        });
        if (t.count == 1) b.setNeutralButton(T.t("Wieder offen"), (d, w) -> {
            t.count = 0;
            Life.put(a.store, t);
            a.changed();
        });
        b.show();
    }

    void exam(Thing old) {
        long[] at = {old == null ? today() + 7 : old.at};
        int[] type = {old == null ? 1 : old.state};
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Fach, zum Beispiel Mathe"), old == null ? "" : old.title), text = a.field(T.t("Notiz (optional)"), old == null ? "" : old.text);
        List<String> known = new ArrayList<>();
        if (old != null) for (Exams.Topic x : Exams.topics(old)) known.add(x.name);
        EditText topics = a.life.lines(T.t("Lernthemen, je Zeile eines (optional)"), String.join("\n", known));
        box.addView(name);
        box.addView(Ui.grid(a, T.all(Exams.NAMES), Math.min(type[0], Exams.NAMES.length) - 1, i -> type[0] = i + 1), Ui.full(a, 10));
        TextView date = Ui.button(a, T.t("Am {0}", a.life.day(at[0])), false, null);
        date.setOnClickListener(v -> a.pickFuture(d -> {
            at[0] = d;
            date.setText(T.t("Am {0}", a.life.day(d)));
        }));
        box.addView(date, Ui.full(a, 12));
        box.addView(Speech.field(a, topics, true), Ui.full(a, 12));
        box.addView(text, Ui.full(a, 8));
        Attach more = new Attach(a, old, text);
        box.addView(more.view, Ui.full(a, 10));
        box.addView(Ui.text(a, T.t("Erinnert wird drei Tage und einen Tag vorher um {0} Uhr, ans Lernen an jedem Tag mit einem Thema um {1} Uhr.", Life.EVENING, Life.EVENING - 1), 14, Ui.DIM), Ui.full(a, 10));
        a.life.show(T.t("Arbeit oder Prüfung"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Thing t = old == null ? a.life.make(Thing.TASK, "") : old;
            t.state = type[0];
            t.title = LifePage.get(name);
            t.text = LifePage.get(text);
            t.at = at[0];
            Exams.topics(t, Life.lines(LifePage.get(topics)));
            Life.put(a.store, t);
            more.save(t);
            a.askNotifications();
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }

    /** Was heute zu lernen ist, null = nichts. */
    String learning() {
        List<String> l = new ArrayList<>();
        for (Thing t : Exams.open(a.store.things)) {
            List<String> now = Exams.today(t, today());
            if (!now.isEmpty()) l.add(t.title + ": " + String.join(", ", now));
        }
        return l.isEmpty() ? null : String.join("\n", l);
    }
}
