package app.zwergentakt;

import android.widget.LinearLayout;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Dieselbe Seite für alle Kinder zusammen, erreichbar über „Alle“ in der Kinderleiste. Ein Tipp öffnet sie beim Kind. */
final class AllPage {
    /** Weiter in der Zukunft wird die Terminliste unübersichtlich. */
    private static final int VISITS = 30;
    private final MainActivity a;
    private final List<Store> kids = new ArrayList<>();

    private AllPage(MainActivity a) {
        this.a = a;
        for (int id : Children.ids(a)) kids.add(id == a.store.id ? a.store : new Store(a, id));
    }

    static boolean has(int tab) {
        return tab == MainActivity.CHECKUPS || tab == MainActivity.WISHES || tab == MainActivity.DAYCARE || tab == MainActivity.TASKS || tab == MainActivity.MEALS || tab == MainActivity.HOLIDAYS || tab == MainActivity.EXAMS || tab == MainActivity.EVENINGS;
    }

    static void draw(MainActivity a, LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        AllPage p = new AllPage(a);
        // Bei anderen Kindern kann eine andere Rolle gelten.
        p.kids.removeIf(s -> s.rights != null && !s.rights.opens(tab));
        if (tab == MainActivity.CHECKUPS) p.visits(page);
        else if (tab == MainActivity.WISHES) p.wishes(page);
        else if (tab == MainActivity.DAYCARE) p.daycare(page);
        else if (tab == MainActivity.TASKS) p.tasks(page, "Hausaufgaben", false);
        else if (tab == MainActivity.MEALS) p.meals(page);
        else if (tab == MainActivity.HOLIDAYS) p.holidays(page);
        else if (tab == MainActivity.EVENINGS) p.parents(page);
        else p.tasks(page, "Klassenarbeiten und Prüfungen", true);
    }

    private void head(LinearLayout page, String title) {
        a.life.head(page, title, T.t("Alle Kinder zusammen. Tippe auf einen Eintrag, um ihn beim Kind zu öffnen und zu ändern."));
        if (title.equals("Elternabende und Fristen") || title.equals("Klassenarbeiten und Prüfungen") || title.equals("Schulferien")) a.dates.link(page);
    }

    private String name(Store s) {
        return Children.name(a, s.id);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private void line(LinearLayout page, Store kid, String title, String below, String right) {
        a.life.line(page, title, below, right, () -> a.choose(kid.id));
    }

    /** Ein Eintrag eines Kindes, um alle nach Zeit zu ordnen. */
    private static final class Row {
        final Store kid;
        final long at;
        final String title, below;

        Row(Store kid, long at, String title, String below) {
            this.kid = kid;
            this.at = at;
            this.title = title;
            this.below = below;
        }
    }

    private void rows(LinearLayout page, List<Row> rows, String empty) {
        rows.sort((x, y) -> Long.compare(x.at, y.at));
        for (Row r : rows) line(page, r.kid, r.title, r.below, name(r.kid));
        if (rows.isEmpty()) a.life.hint(page, empty);
    }

    // ---------------------------------------------------------------- Termine

    private void visits(LinearLayout page) {
        head(page, "Termine");
        long now = System.currentTimeMillis();
        List<Row> rows = new ArrayList<>();
        for (Store s : kids) {
            for (Appointment t : s.seenAppointments()) {
                long at = Alarm.next(t, now, a.zone);
                if (at <= now) continue;
                String below = a.dates.when(t, at) + (t.note.isEmpty() ? "" : "\n" + t.note) + (t.cancelled == 0 ? "" : "\n" + t.cancelText());
                rows.add(new Row(s, at, Visit.label(t.title), below));
            }
        }
        rows.sort((x, y) -> Long.compare(x.at, y.at));
        rows(page, new ArrayList<>(rows.subList(0, Math.min(VISITS, rows.size()))), T.t("Keine kommenden Termine."));
        if (a.dates.opens()) page.addView(Ui.button(a, T.t("Alle Termine der Familie"), false, v -> a.open(MainActivity.DATES)), Ui.full(a, 12));
    }

    // ---------------------------------------------------------------- Wunschlisten

    private void wishes(LinearLayout page) {
        head(page, "Wunschliste");
        for (Store s : kids) {
            page.addView(Ui.title(a, name(s)));
            Map<String, List<Thing>> all = Life.wishes(s.things, LifePage.OCCASIONS);
            for (Map.Entry<String, List<Thing>> e : all.entrySet()) {
                List<String> l = new ArrayList<>();
                for (Thing t : e.getValue()) l.add((t.state == 1 ? "★ " : "• ") + t.title);
                line(page, s, T.t(e.getKey()), String.join("\n", l), "");
            }
            if (all.isEmpty()) line(page, s, T.t("Noch keine Wünsche."), "", "+");
        }
    }

    // ---------------------------------------------------------------- Kita

    private void daycare(LinearLayout page) {
        head(page, "Kita");
        for (Store s : kids) {
            page.addView(Ui.title(a, name(s)));
            List<String> missing = new ArrayList<>(), pickup = new ArrayList<>();
            for (Thing t : Life.of(s.things, Thing.PACK)) if (t.count == 1) missing.add(T.t(t.title));
            for (Thing t : Life.of(s.things, Thing.PICKUP)) pickup.add(t.title + (t.text.isEmpty() ? "" : ", " + t.text));
            List<Thing> closed = Life.of(s.things, Thing.CLOSED);
            closed.removeIf(t -> t.at + Math.max(1, t.count) <= today());
            closed.sort((x, y) -> Long.compare(x.at, y.at));
            if (!missing.isEmpty()) line(page, s, T.t("Fehlt, bitte mitbringen"), String.join(", ", missing), "");
            for (Thing t : closed) line(page, s, t.title, T.t("Schließtage"), t.count > 1 ? T.t("{0} bis {1}", a.life.day(t.at), a.life.day(t.at + t.count - 1)) : a.life.day(t.at));
            if (!pickup.isEmpty()) line(page, s, T.t("Wer abholen darf"), String.join("\n", pickup), "");
            if (missing.isEmpty() && closed.isEmpty() && pickup.isEmpty()) line(page, s, T.t("Nichts eingetragen."), "", "+");
        }
    }

    private void parents(LinearLayout page) {
        head(page, "Elternabende und Fristen");
        long now = System.currentTimeMillis(), cents = 0;
        List<Row> evenings = new ArrayList<>(), open = new ArrayList<>();
        for (Store s : kids) {
            for (Thing t : Life.of(s.things, Thing.EVENING)) if (t.at > now) evenings.add(new Row(s, t.at, t.title, a.parents.below(t)));
            for (Thing t : ParentPage.open(s.things)) {
                open.add(new Row(s, t.at, t.title, a.parents.detail(t)));
                cents += (long) t.value;
            }
        }
        page.addView(Ui.title(a, T.t("Elternabende und Gespräche")));
        rows(page, evenings, T.t("Gerade steht nichts an."));
        page.addView(Ui.title(a, T.t("Bis wann zu erledigen")));
        rows(page, open, T.t("Nichts offen."));
        if (cents > 0) a.life.hint(page, T.t("Noch zu bezahlen: {0}", LifePage.euro(cents)));
    }

    // ---------------------------------------------------------------- Schule

    private void tasks(LinearLayout page, String title, boolean exams) {
        head(page, title);
        List<Row> rows = new ArrayList<>();
        for (Store s : kids) {
            for (Thing t : Life.open(s.things)) {
                if (Exams.is(t) != exams) continue;
                String below = exams ? T.t(Exams.type(t)) + ", " + a.life.day(t.at) : t.at > 0 ? T.t("Bis {0}", a.life.day(t.at)) : "";
                List<String> learn = Exams.today(t, today());
                if (!learn.isEmpty()) below += "\n" + T.t("Heute lernen: {0}", String.join(", ", learn));
                rows.add(new Row(s, t.at, t.title, below));
            }
        }
        rows(page, rows, T.t("Nichts offen."));
    }

    private void meals(LinearLayout page) {
        head(page, "Speiseplan");
        LocalDate monday = a.school.week(page);
        for (int i = 0; i < 5; i++) {
            LocalDate d = monday.plusDays(i);
            page.addView(Ui.title(a, d.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, T.locale()) + (d.toEpochDay() == today() ? ", " + T.t("heute") : "")));
            for (Store s : kids) {
                Thing t = SchoolPage.meal(s, d.toEpochDay());
                Holidays.Span off = Holidays.on(s.things, d.toEpochDay());
                line(page, s, name(s), t != null ? t.title + (t.text.isEmpty() ? "" : "\n" + t.text) : off != null ? T.t(off.title) : T.t("Nichts eingetragen."), "");
            }
        }
    }

    private void holidays(LinearLayout page) {
        head(page, "Schulferien");
        List<List<Holidays.Span>> all = new ArrayList<>();
        List<Store> with = new ArrayList<>();
        for (Store s : kids) {
            List<Holidays.Span> l = Holidays.from(s.things, today());
            if (l.isEmpty()) continue;
            all.add(l);
            with.add(s);
        }
        if (with.size() > 1) {
            page.addView(Ui.title(a, T.t("Gemeinsam frei")));
            List<long[]> free = Holidays.common(all);
            for (long[] f : free.subList(0, Math.min(6, free.size()))) a.life.line(page, dates(f[0], f[1]), "", f[1] == f[0] ? T.t("1 Tag") : T.t("{0} Tage", f[1] - f[0] + 1), null);
            if (free.isEmpty()) a.life.hint(page, T.t("Keine gemeinsamen freien Tage."));
        }
        for (Store s : kids) {
            page.addView(Ui.title(a, name(s)));
            int i = with.indexOf(s);
            if (i < 0) line(page, s, T.t("Noch keine Ferien eingetragen."), "", "+");
            else for (Holidays.Span x : all.get(i).subList(0, Math.min(4, all.get(i).size()))) line(page, s, T.t(x.title), dates(x.from, x.to), "");
        }
    }

    private static String dates(long from, long to) {
        return from == to ? LifePage.date(from) : T.t("{0} bis {1}", LifePage.date(from), LifePage.date(to));
    }
}
