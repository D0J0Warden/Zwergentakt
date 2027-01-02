package app.zwergentakt;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sprechen, fotografieren oder einfügen und daraus mehrere Einträge machen: Speiseplan, Stundenplan, Hausaufgaben, Arbeiten, Schließtage, Termine, Fristen und Notizen.
 * Split schlägt vor, hier wird geprüft. Gespeichert wird erst danach.
 */
final class Capture {
    /** Wie die Arten in Split, dazu Termine des Kindes. Dort wird wie bei DATE geteilt. */
    static final int VISIT = 8;
    /** Termine für beliebige Personen der Familie, auch Geburtstage. */
    static final int FAMILY = 9;
    private static final String[] TITLES = {"Speiseplan", "Stundenplan", "Hausaufgaben", "Klassenarbeiten und Prüfungen", "Schließtage", "Notiz", "Elternabende und Gespräche", "Bis wann zu erledigen", "Termine", "Termine der Familie"};
    private static final String[] EXAMPLES = {"Zum Beispiel: Montag Nudeln, Dienstag Suppe und am Mittwoch Fisch", "Zum Beispiel: Montag Mathe, Deutsch, Sport. Dienstag Englisch und Kunst", "Zum Beispiel: Mathe Seite 12 bis morgen, Deutsch lesen bis Freitag",
            "Zum Beispiel: Am 12.3. Mathearbeit, Thema Brüche. Am Freitag Englisch Test", "Zum Beispiel: 24.12. bis 2.1. Weihnachtsferien, 15.5. Brückentag", "Zum Beispiel: Gestern gut geschlafen, heute den ersten Schritt gemacht",
            "Zum Beispiel: Elternabend am 12.3. um 19 Uhr", "Zum Beispiel: Zettel für den Ausflug bis Freitag, Kopiergeld bis 10.3.", "Zum Beispiel: Kinderturnen am Freitag um 16 Uhr",
            "Zum Beispiel: Papa Zahnarzt am Freitag um 10 Uhr, am 12.3. hat Oma Geburtstag"};

    private final MainActivity a;
    private final int kind;
    /** Erster Tag der gezeigten Woche, nur beim Speiseplan. */
    private final LocalDate monday;
    private File photo;
    private final int child, home;

    private Capture(MainActivity a, int kind, LocalDate monday, File photo) {
        this.a = a;
        this.kind = kind;
        this.monday = monday;
        this.photo = photo;
        child = a.store.id;
        home = kind == FAMILY ? a.dates.home() : -1;
    }

    /** Eine Zeile mit Mikrofon und Kamera. Das Mikrofon hört nach einem Tipp gleich zu. */
    static void row(MainActivity a, LinearLayout page, int kind, LocalDate monday) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        boolean mic = Speech.here(a), scan = Scan.here(a);
        row.addView(Ui.text(a, mic && scan ? T.t("Mehreres auf einmal: sprechen oder fotografieren") : mic ? T.t("Mehreres auf einmal: sprechen oder einfügen") : scan ? T.t("Mehreres auf einmal: fotografieren oder einfügen") : T.t("Mehreres auf einmal einfügen"), 15, Ui.TEXT), Ui.share(a, 0));
        row.addView(Attach.round(a, R.drawable.ic_text, "Text einfügen", () -> new Capture(a, kind, monday, null).write("", false)), Attach.size(a));
        if (scan) row.addView(Attach.round(a, R.drawable.ic_camera, "Text aus einem Foto lesen", () -> new Capture(a, kind, monday, null).shoot("")), Attach.size(a));
        if (mic) row.addView(new Mic(a, 48, "Mehreres auf einmal sprechen", () -> new Capture(a, kind, monday, null).write("", true)), Attach.size(a));
        page.addView(row, Ui.full(a, 10));
    }

    static void speak(MainActivity a, int kind) {
        new Capture(a, kind, null, null).write("", true);
    }

    static void shoot(MainActivity a, int kind) {
        new Capture(a, kind, null, null).shoot("");
    }

    /** Für Texte und Bilder aus anderen Apps und aus Aufnahmen. */
    static void open(MainActivity a, int kind, String text, File photo) {
        Capture c = new Capture(a, kind, null, photo);
        if (photo != null && text.isEmpty() && Scan.here(a)) c.read("");
        else if (kind == Split.NOTE) c.check(text, c.split(text));
        else c.write(text, false);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    // ---------------------------------------------------------------- Text holen

    private void write(String text, boolean listen) {
        LinearLayout box = a.life.form();
        EditText e = a.life.lines(T.t(EXAMPLES[kind]), text);
        e.setMinLines(5);
        TextView info = Ui.text(a, "", 14, Ui.DIM);
        info.setGravity(Gravity.CENTER);
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        Mic mic = null;
        AlertDialog[] d = {null};
        if (Speech.here(a)) {
            mic = Speech.mic(a, 72, "Sprechen statt tippen", info, () -> e.getText().toString().trim(), (old, s) -> {
                // Jeder neue Anlauf beginnt eine neue Zeile, so bleibt lesbar, was dazukam.
                String more = Team.upper(s.trim());
                if (more.isEmpty()) return;
                e.setText(old.isEmpty() ? more : old + "\n" + more);
                e.setSelection(e.getText().length());
            }, null, () -> {
                // Wer zum Sprechen kam und ablehnt, landet wieder dort, woher er kam.
                if (listen && d[0] != null && LifePage.get(e).isEmpty()) d[0].dismiss();
            });
            row.addView(mic, new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 72)));
        }
        if (Scan.here(a)) row.addView(Attach.round(a, R.drawable.ic_camera, "Text aus einem Foto lesen", () -> {
            Speech.leave();
            d[0].dismiss();
            shoot(LifePage.get(e));
        }), Attach.size(a));
        if (photo != null) {
            File f = photo;
            box.addView(PhotoField.image(a, f, 120, () -> PhotoField.show(a, f)));
        }
        if (row.getChildCount() > 0) box.addView(row, Ui.full(a, 4));
        box.addView(info, Ui.full(a, 4));
        box.addView(e, Ui.full(a, 6));
        a.life.hint(box, kind == Split.SCHOOL ? T.t("Nenne jeden Wochentag und danach die Stunden.") : T.t("Nenne die Tage dazu, danach teilt die App den Text auf. Du prüfst alles vor dem Speichern."));
        d[0] = dialog(T.t(TITLES[kind]), box, T.t("Aufteilen"), () -> {
            Speech.leave();
            String s = LifePage.get(e);
            if (s.isEmpty()) return false;
            check(s, split(s));
            return true;
        }, null, null);
        d[0].setOnDismissListener(x -> Speech.leave());
        if (listen && mic != null) mic.post(mic::performClick);
    }

    private void shoot(String before) {
        a.photo(Media.PAPER, f -> {
            photo = f;
            read(before);
        });
    }

    private void read(String before) {
        LinearLayout box = a.life.form();
        File f = photo;
        box.addView(PhotoField.image(a, f, 180, () -> PhotoField.show(a, f)));
        box.addView(Ui.text(a, T.t("Das Foto wird gelesen. Das kann ein paar Sekunden dauern."), 16, Ui.TEXT), Ui.full(a, 12));
        boolean[] over = {false};
        AlertDialog d = new Popup(a).setTitle(T.t(TITLES[kind])).setView(box).setCancelable(false).setNegativeButton(T.t("Abbrechen"), (x, w) -> over[0] = true).show();
        Scan.read(a, f, kind, got -> {
            if (over[0]) return;
            d.dismiss();
            String s = got == null ? "" : got.trim(), all = (before + "\n" + s).trim();
            if (s.isEmpty()) {
                a.toast(T.t("Auf dem Foto war nichts sicher zu lesen. Sprich oder tippe den Text daneben ein."));
                write(before, false);
                return;
            }
            List<Split.Part> l = split(all);
            // Ohne erkannte Tage lohnt sich erst ein Blick auf den Text.
            if (l.isEmpty()) write(all, false);
            else check(all, l);
        });
    }

    private List<Split.Part> split(String s) {
        List<String> known = new ArrayList<>();
        for (Thing t : Life.of(a.store.things, Thing.SCHOOL)) known.addAll(Life.lines(t.text));
        return Split.parts(s, kind == VISIT || kind == FAMILY ? Split.DATE : kind, LocalDate.now(a.zone), monday, known);
    }

    // ---------------------------------------------------------------- Prüfen

    /** Eine Zeile zum Prüfen. */
    private final class Row {
        long day;
        int count, type;
        boolean on = true;
        EditText text, more;
        /** Nur bei Terminen der Familie. */
        final Set<String> who = new LinkedHashSet<>();
        boolean cake;

        Row(LinearLayout list, Split.Part p) {
            day = p.day;
            type = p.type;
            count = Math.max(1, p.type);
            LinearLayout box = Ui.column(a), top = Ui.row(a);
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            int pad = Ui.dp(a, 12);
            box.setPadding(pad, pad / 2, pad, pad);
            CheckBox c = new CheckBox(a);
            c.setChecked(true);
            c.setContentDescription(T.t("Übernehmen"));
            c.setMinHeight(Ui.dp(a, 48));
            TextView when = Ui.button(a, "", false, null);
            LinearLayout below = Ui.column(a);
            c.setOnCheckedChangeListener((v, on) -> {
                this.on = on;
                below.setVisibility(on ? View.VISIBLE : View.GONE);
            });
            top.addView(c);
            top.addView(when, Ui.share(a, 4));
            box.addView(top);
            box.addView(below);
            Runnable show = () -> when.setText(name());
            show.run();
            when.setOnClickListener(v -> pick(show));
            text = kind == Split.SCHOOL || kind == Split.NOTE ? a.life.lines("", p.text) : a.field(T.t(kind == Split.CLOSED ? "Grund, zum Beispiel Sommerferien" : kind == Split.EXAM ? "Fach, zum Beispiel Mathe" : "Was?"), p.text);
            text.setInputType(text.getInputType() | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            below.addView(text, Ui.full(a, 6));
            if (kind == Split.CLOSED) {
                TextView last = Ui.button(a, "", false, null);
                Runnable end = () -> last.setText(count == 1 ? T.t("Nur an diesem Tag") : T.t("Bis {0}", a.life.day(day + count - 1)));
                end.run();
                last.setOnClickListener(v -> a.pickFuture(d -> {
                    count = (int) Math.max(1, Math.min(120, d - day + 1));
                    end.run();
                }));
                below.addView(last, Ui.full(a, 6));
            }
            if (kind == Split.EXAM) {
                below.addView(Ui.grid(a, T.all(Exams.NAMES), Math.max(1, type) - 1, i -> type = i + 1), Ui.full(a, 8));
                more = a.life.lines(T.t("Lernthemen, je Zeile eines (optional)"), p.more);
                more.setMinLines(1);
                below.addView(more, Ui.full(a, 6));
            } else if (!p.more.isEmpty() || kind == Split.DATE || kind == VISIT || kind == FAMILY) {
                more = a.life.lines(T.t("Notiz (optional)"), p.more);
                more.setMinLines(1);
                below.addView(more, Ui.full(a, 6));
            }
            if (kind == FAMILY) {
                cake = Birthdays.heard(p.text);
                if (cake) text.setText(Birthdays.name(p.text));
                else who.addAll(a.dates.heard(home, p.text + " " + p.more));
                TextView people = Ui.button(a, "", false, null);
                Runnable names = () -> {
                    people.setText(T.t("Für: {0}", a.dates.who(new ArrayList<>(who))));
                    people.setVisibility(cake ? View.GONE : View.VISIBLE);
                };
                names.run();
                people.setOnClickListener(v -> a.dates.choose(home, who, names));
                below.addView(Ui.choice(a, new String[] {T.t("Termin"), T.t("Geburtstag")}, cake ? 1 : 0, i -> {
                    cake = i == 1;
                    names.run();
                }), Ui.full(a, 6));
                below.addView(people, Ui.full(a, 6));
            }
            list.addView(box, Ui.full(a, 8));
        }

        private String name() {
            if (kind == Split.SCHOOL) return DayOfWeek.of((int) Math.max(1, Math.min(7, day))).getDisplayName(TextStyle.FULL_STANDALONE, T.locale());
            if (day == Split.NONE) return T.t("Tag wählen");
            String s = LocalDate.ofEpochDay(day).format(T.date("EEEE, d. MMMM"));
            if (kind == Split.MEAL && !SchoolPage.free(a.store, day).isEmpty()) s += "\n" + SchoolPage.free(a.store, day);
            if (kind == Split.MEAL && SchoolPage.meal(a.store, day) != null) s += "\n" + T.t("Ersetzt: {0}", SchoolPage.meal(a.store, day).title);
            return s;
        }

        private void pick(Runnable show) {
            if (kind == Split.SCHOOL) {
                String[] names = new String[6];
                for (int i = 0; i < 6; i++) names[i] = DayOfWeek.of(i + 1).getDisplayName(TextStyle.FULL_STANDALONE, T.locale());
                new Popup(a).setTitle(T.t("Tag wählen")).setItems(names, (d, i) -> {
                    day = i + 1;
                    show.run();
                }).show();
                return;
            }
            MainActivity.TimeCallback done = d -> {
                day = d;
                show.run();
            };
            if (kind == Split.NOTE) a.pickDay(day, System.currentTimeMillis(), done, null);
            else a.pickFuture(done);
        }
    }

    private void check(String source, List<Split.Part> parts) {
        LinearLayout box = a.life.form(), list = Ui.column(a);
        if (photo != null) {
            File f = photo;
            box.addView(PhotoField.image(a, f, 120, () -> PhotoField.show(a, f)));
        }
        a.life.hint(box, parts.isEmpty() ? T.t("Darin habe ich keine Tage gefunden. Trage sie hier ein oder ändere den Text.") : T.t("Bitte prüfen: Das ist ein Vorschlag nach festen Regeln und kann daneben liegen."));
        if (kind == Split.MEAL && parts.size() > 5) box.addView(Ui.text(a, T.t("{0} Tage gefunden, vom {1} bis {2}.", parts.size(), LifePage.date(parts.get(0).day), LifePage.date(parts.get(parts.size() - 1).day)), 16, Ui.TEXT), Ui.full(a, 6));
        if (kind == Split.MEAL && Meals.coded(source)) a.life.hint(box, T.t("Kürzel für Allergene und Zusatzstoffe lässt die App weg. Bei einer Allergie gilt immer der Plan der Einrichtung."));
        List<Row> rows = new ArrayList<>();
        for (Split.Part p : parts) rows.add(new Row(list, p));
        if (parts.isEmpty()) rows.add(new Row(list, new Split.Part(kind == Split.SCHOOL ? 1 : Split.NONE, Split.clean(source), "", kind == Split.EXAM || kind == Split.CLOSED ? 1 : 0)));
        box.addView(list);
        box.addView(Ui.button(a, T.t("Weiterer Eintrag"), false, v -> rows.add(new Row(list, new Split.Part(kind == Split.SCHOOL ? 1 : Split.NONE, "", "", kind == Split.EXAM || kind == Split.CLOSED ? 1 : 0)))), Ui.full(a, 8));
        CheckBox keep = new CheckBox(a);
        if (photo != null && kind == FAMILY) {
            keep.setText(T.t("Foto zu jedem Eintrag legen"));
            keep.setTextColor(Ui.TEXT);
            keep.setTextSize(15);
            keep.setChecked(true);
            box.addView(keep, Ui.full(a, 10));
        } else if (photo != null && a.store.can(Thing.PAPER)) {
            keep.setText(T.t("Foto unter Kita bei „Fotos und Dokumente“ behalten"));
            keep.setTextColor(Ui.TEXT);
            keep.setTextSize(15);
            keep.setChecked(true);
            box.addView(keep, Ui.full(a, 10));
        }
        dialog(T.t(TITLES[kind]), box, T.t("Speichern"), () -> save(rows, keep.isChecked()), T.t("Text ändern"), () -> write(source, false));
    }

    private boolean save(List<Row> rows, boolean keep) {
        if (a.store.id != child) return true;
        for (Row r : rows) {
            if (!r.on || LifePage.get(r.text).isEmpty() && kind != Split.CLOSED || r.day != Split.NONE) continue;
            a.toast(T.t("Bei „{0}“ fehlt noch der Tag.", LifePage.get(r.text)));
            return false;
        }
        int n = 0;
        if (kind == FAMILY) {
            for (Row r : rows) if (r.on && r.day != Split.NONE && !LifePage.get(r.text).isEmpty()) {
                family(r, LifePage.get(r.text).replaceAll("\\s*\\n\\s*", ", "), LifePage.get(r.more), keep);
                n++;
            }
            if (n > 0) a.toast(n == 1 ? T.t("1 Eintrag gespeichert") : T.t("{0} Einträge gespeichert", n));
            if (n > 0) a.askNotifications();
            return true;
        }
        for (Row r : rows) if (r.on && r.day != Split.NONE && (!LifePage.get(r.text).isEmpty() || kind == Split.CLOSED)) {
            put(r, LifePage.get(r.text), r.more == null ? "" : LifePage.get(r.more));
            n++;
        }
        if (n == 0) return true;
        if (photo != null && keep) {
            Thing p = a.life.make(Thing.PAPER, T.t(TITLES[kind]));
            p.at = today();
            a.store.things.add(p);
            // Beim Speichern bekommt der Eintrag seine Kennung, danach heißt das Bild.
            a.store.save();
            if (!p.id.isEmpty() && !Media.keep(photo, Media.photo(a, a.store.id, p))) a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
        }
        if (kind == Split.MEAL) {
            long first = Long.MAX_VALUE;
            for (Row r : rows) if (r.on && r.day != Split.NONE) first = Math.min(first, r.day);
            a.school.show(first);
        }
        a.changed();
        a.toast(n == 1 ? T.t("1 Eintrag gespeichert") : T.t("{0} Einträge gespeichert", n));
        if (kind != Split.NOTE && kind != Split.MEAL && kind != Split.SCHOOL) a.askNotifications();
        return true;
    }

    private void family(Row r, String title, String more, boolean keep) {
        Object[] kept;
        if (r.cake) {
            Thing t = a.life.make(Thing.BIRTH, title);
            LocalDate d = LocalDate.ofEpochDay(r.day);
            // Gesagt wird meist nur der Tag. Liegt er Jahre zurück, war es der Tag der Geburt.
            boolean year = d.isBefore(LocalDate.now(a.zone).minusYears(1));
            t.at = (year ? d : d.withYear(Birthdays.NO_YEAR)).toEpochDay();
            t.state = year ? 0 : 1;
            Birthdays.details(t, java.util.Arrays.asList(0, 1), more);
            Store s = a.dates.store(home);
            s.things.add(t);
            kept = new Object[] {s, t};
        } else {
            Thing t = a.life.make(Thing.DATE, title);
            t.at = at(r.day, minutes(LifePage.get(r.text), more, 9 * 60));
            Dates.details(t, Collections.singleton(120), false, more);
            kept = a.dates.keep(home, t, r.who, true);
        }
        Store s = (Store) kept[0];
        Item i = (Item) kept[1];
        if (keep && photo != null) {
            s.save();
            // Mehrere Einträge vom selben Zettel bekommen jeder ihr eigenes Bild.
            try {
                File copy = Media.temp(a, ".jpg");
                try (java.io.InputStream in = new java.io.FileInputStream(photo); java.io.OutputStream out = new java.io.FileOutputStream(copy)) {
                    Media.pipe(in, out);
                }
                if (!i.id.isEmpty()) Media.keep(copy, Media.photo(a, s.id, i));
            } catch (java.io.IOException e) {
                a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
            }
        }
        a.changed(s);
    }

    private void put(Row r, String text, String more) {
        Store s = a.store;
        // Einzeilige Felder der Formulare zeigen keine Umbrüche.
        String title = text.replaceAll("\\s*\\n\\s*", ", ");
        switch (kind) {
            case Split.MEAL:
                Thing old = SchoolPage.meal(s, r.day);
                a.school.keep(r.day, title, old == null ? more : old.text);
                return;
            case Split.SCHOOL:
                Thing t = Life.single(s, Thing.SCHOOL, r.day + "");
                t.state = (int) r.day;
                t.text = String.join("\n", Life.lines(text));
                Life.put(s, t);
                return;
            case Split.NOTE:
                Event e = new Event();
                e.type = Event.NOTE;
                e.text = text;
                e.at = r.day == today() ? System.currentTimeMillis() : at(r.day, 12 * 60);
                s.events.add(e);
                return;
            case VISIT:
                Appointment v = new Appointment();
                v.title = title;
                v.at = at(r.day, minutes(text, more, 9 * 60));
                v.note = more;
                s.appointments.add(v);
                return;
            default:
        }
        Thing x = a.life.make(kind == Split.TASK || kind == Split.EXAM ? Thing.TASK : kind == Split.CLOSED ? Thing.CLOSED : kind == Split.DUE ? Thing.DUE : Thing.EVENING, title);
        x.at = r.day;
        if (kind == Split.TASK) x.text = more;
        if (kind == Split.EXAM) {
            x.state = Math.max(1, r.type);
            Exams.topics(x, Life.lines(more));
        }
        if (kind == Split.CLOSED) {
            x.count = r.count;
            if (title.isEmpty()) x.title = T.t("Schließtag");
        }
        if (kind == Split.DUE && !more.isEmpty()) x.title += ", " + more.replaceAll("\\s*\\n\\s*", ", ");
        if (kind == Split.DUE) x.state = ParentPage.type(text);
        if (kind == Split.DATE) {
            x.at = at(r.day, minutes(text, more, 19 * 60));
            x.text = "\n";
            x.log = more;
        }
        s.things.add(x);
    }

    private static int minutes(String text, String more, int otherwise) {
        int m = Split.time(text + "\n" + more);
        return m < 0 ? otherwise : m;
    }

    private long at(long day, int minutes) {
        return LocalDate.ofEpochDay(day).atTime(minutes / 60, minutes % 60).atZone(a.zone).toInstant().toEpochMilli();
    }

    // ---------------------------------------------------------------- Fenster

    private interface Step {
        /** Ob das Fenster zugehen darf. */
        boolean done();
    }

    private AlertDialog dialog(String title, LinearLayout box, String yes, Step step, String other, Runnable then) {
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(title).setView(s).setCancelable(false).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(yes, null);
        if (other != null) b.setNeutralButton(other, (d, w) -> then.run());
        AlertDialog d = b.create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.show();
        Popup.fit(d);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (step.done()) d.dismiss();
        });
        return d;
    }
}
