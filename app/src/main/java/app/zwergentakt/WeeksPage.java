package app.zwergentakt;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Seiten „Die ersten Wochen“ und „Hebamme“. Alle Einträge sind Things und gehören zum gemeinsamen Profil. */
final class WeeksPage {
    private static final DateTimeFormatter DATE = MorePage.DATE, SHORT = T.date("EE d.M.");
    private final MainActivity a;

    WeeksPage(MainActivity a) {
        this.a = a;
    }

    private LocalDate born() {
        return LocalDate.ofEpochDay(a.store.settings.birthDay);
    }

    private boolean needsBirthDay(LinearLayout page) {
        if (a.store.hasBirthDay) return false;
        page.addView(Ui.button(a, T.t("Geburtstag eintragen"), true, v -> a.editProfile()), Ui.full(a, 16));
        return true;
    }

    // ---------------------------------------------------------------- Die ersten Wochen

    void first(LinearLayout page) {
        a.life.head(page, "Die ersten Wochen", T.t("Das Wichtigste für den Anfang. Ihr müsst nicht alles heute schaffen."));
        LifePage.heart(a, page);
        if (needsBirthDay(page)) return;
        LocalDate today = LocalDate.now(a.zone), born = born();
        int day = Weeks.day(born, today);
        if (day <= 84) page.addView(Ui.head(a, T.t("Tag {0}, Woche {1}", day, (day + 6) / 7), 20), Ui.full(a, 12));

        if (Edition.medical) {
            page.addView(Ui.title(a, T.t("Hilfe holen")));
            for (Weeks.Fact f : Weeks.ALARMS) if (day <= f.to) fact(page, f);
            LinearLayout calls = Ui.row(a);
            calls.addView(Ui.button(a, "112", false, v -> a.more.dial("112")), Ui.share(a, 0));
            calls.addView(Ui.button(a, "116 117", false, v -> a.more.dial("116117")), Ui.share(a, 8));
            page.addView(calls, Ui.full(a, 8));
            page.addView(Ui.button(a, T.t("Infos zu Krankheit und Unfall"), false, v -> a.open(MainActivity.WHERE)), Ui.full(a, 8));
            page.addView(Ui.button(a, T.t("Hebamme"), false, v -> a.open(MainActivity.MIDWIFE)), Ui.full(a, 8));

            page.addView(Ui.title(a, T.t("Was jetzt normal ist")));
            for (Weeks.Fact f : Weeks.FACTS) if (day >= f.from && day <= f.to) a.start.fold(page, f.emoji, f.name, f.text, T.t("Quelle: {0}", f.source), () -> a.browse(f.url));
        }

        page.addView(Ui.title(a, T.t("Zu erledigen")));
        a.life.hint(page, T.t("Gilt für Deutschland. Antippen hakt ab, über die drei Punkte stellst du eine Erinnerung."));
        List<Weeks.Task> done = new ArrayList<>();
        for (Weeks.Task t : Weeks.tasks()) {
            if (Weeks.done(a.store.things, t)) done.add(t);
            else task(page, t, born, today, false);
        }
        for (Weeks.Task t : done) task(page, t, born, today, true);
        page.addView(Ui.button(a, T.t("Quelle: {0}", "familienportal.de"), false, v -> a.browse(Weeks.OFFICE_URL)), Ui.full(a, 12));
    }

    private void task(LinearLayout page, Weeks.Task t, LocalDate born, LocalDate today, boolean done) {
        LocalDate due = t.due(born);
        String text = T.t(t.text), limit = due == null ? "" : today.isAfter(due) ? T.t("Die Frist war am {0}, fragt am besten gleich nach.", due.format(DATE)) : T.t("Bis {0}", due.format(DATE));
        a.life.tick(page, T.t(t.name), done ? "" : limit.isEmpty() ? text : limit + "\n" + text, done, () -> {
            Weeks.toggle(a.store.things, t, System.currentTimeMillis());
            a.changed();
        }, done ? null : () -> {
            // Drei Tage vor der Frist, damit noch Luft bleibt.
            LocalDate when = due == null ? null : due.minusDays(3);
            a.more.editAppointment(T.t(t.name), null, when == null || !when.isAfter(today) ? null : when);
        });
    }

    private void fact(LinearLayout page, Weeks.Fact f) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView picture = Ui.text(a, f.emoji, 28, Ui.TEXT), name = Ui.text(a, f.name, 17, Ui.TEXT);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
        name.setTypeface(Ui.STRONG);
        words.addView(name);
        words.addView(Ui.text(a, f.text, 15, Ui.DIM));
        words.addView(Ui.text(a, T.t("Quelle: {0}", f.source), 13, Ui.ACCENT), Ui.full(a, 6));
        row.addView(words, Ui.share(a, 0));
        row.setOnClickListener(v -> a.browse(f.url));
        page.addView(row, Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Hebamme

    private String day(long t) {
        return Instant.ofEpochMilli(t).atZone(a.zone).toLocalDate().format(SHORT);
    }

    void midwife(LinearLayout page) {
        a.life.head(page, "Hebamme", T.t("Alles für den nächsten Besuch: Zahlen zum Zeigen, eure Fragen und was besprochen wurde."));
        if (needsBirthDay(page)) return;
        List<Thing> found = Life.of(a.store.things, Thing.MIDWIFE);
        Thing contact = found.isEmpty() ? null : found.get(0);
        if (contact == null) page.addView(Ui.button(a, T.t("Hebamme eintragen"), false, v -> contact(null)), Ui.full(a, 14));
        else {
            LinearLayout row = Ui.row(a);
            boolean call = !contact.text.isEmpty();
            row.addView(Ui.button(a, call ? T.t("{0} anrufen", contact.title) : contact.title, false, v -> {
                if (call) a.more.dial(contact.text.replaceAll("[^0-9+]", ""));
                else contact(contact);
            }), Ui.share(a, 0));
            if (call) row.addView(Ui.button(a, T.t("Ändern"), false, v -> contact(contact)));
            page.addView(row, Ui.full(a, 14));
        }

        page.addView(Ui.title(a, T.t("Nächste Besuche")));
        String visit = T.t("Hebamme");
        boolean any = false;
        long now = System.currentTimeMillis();
        for (Appointment x : a.store.appointments) {
            if (!x.title.startsWith(visit) || x.repeat == 0 && x.at < now) continue;
            page.addView(a.more.appointmentRow(x, false), Ui.full(a, 6));
            any = true;
        }
        if (!any) a.life.hint(page, T.t("Noch kein Termin eingetragen."));
        page.addView(Ui.button(a, T.t("Besuch eintragen"), false, v -> a.more.editAppointment(visit, null)), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Unsere Fragen")));
        for (Thing q : Life.of(a.store.things, Thing.QUESTION)) {
            a.life.tick(page, title(q), voiceInfo(q), q.count == 1, () -> {
                q.count = 1 - q.count;
                a.changed();
            }, () -> write(Thing.QUESTION, T.t("Frage für den nächsten Besuch"), q));
            play(page, q);
        }
        both(page, Thing.QUESTION, T.t("Frage notieren"), T.t("Frage für den nächsten Besuch"), true);

        page.addView(Ui.title(a, T.t("Auf einen Blick")));
        for (String[] l : overview()) a.life.line(page, l[0], l[2], l[1], null);
        page.addView(Ui.button(a, T.t("Gewicht eintragen"), false, v -> a.edit(Event.WEIGHT)), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> share()), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Ausführlich als PDF"), false, v -> a.saveReport()), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Was besprochen wurde")));
        List<Thing> notes = Life.of(a.store.things, Thing.ADVICE);
        for (int i = notes.size() - 1; i >= 0; i--) {
            Thing n = notes.get(i);
            a.life.line(page, title(n), voiceInfo(n).isEmpty() ? day(n.at) : voiceInfo(n), "", () -> write(Thing.ADVICE, T.t("Was besprochen wurde"), n));
            play(page, n);
        }
        both(page, Thing.ADVICE, T.t("Notiz zum Besuch"), T.t("Was besprochen wurde"), false);
        a.life.hint(page, T.t("Aufnahmen bleiben auf diesem Handy. Nimm ein Gespräch nur auf, wenn alle vorher zugestimmt haben."));

        page.addView(Ui.title(a, T.t("Das steht euch zu")));
        a.life.hint(page, T.t("Gesetzlich Versicherte: in den ersten zehn Tagen bis zu 20 Besuche, danach bis zur zwölften Woche bis zu 16 weitere Besuche oder Telefonate. Bei Fragen zum Stillen hilft die Hebamme bis zum Ende der Stillzeit. Wer nicht stillt, kann sich bis zum Ende des neunten Monats noch bis zu achtmal melden."));
        page.addView(Ui.button(a, T.t("Quelle: {0}", "gesund.bund.de"), false, v -> a.browse(Weeks.MIDWIFE_URL)), Ui.full(a, 8));
    }

    /** Ohne eigenen Text heißt eine Aufnahme in jeder Sprache „Sprachnotiz“. */
    private static String title(Thing t) {
        return t.title.equals(Voice.NAME) ? T.t(Voice.NAME) : t.title;
    }

    private boolean here(Thing t) {
        return Media.has(Media.voice(a, a.store.id, t));
    }

    /** Tag der Aufnahme oder warum sie sich hier nicht abspielen lässt, leer bei reinem Text. */
    private String voiceInfo(Thing t) {
        return here(t) ? day(t.at) : t.title.equals(Voice.NAME) ? T.t("Die Aufnahme liegt auf einem anderen Handy.") : "";
    }

    private void play(LinearLayout page, Thing t) {
        if (here(t)) page.addView(DiaryPage.play(a, Media.voice(a, a.store.id, t), t.title.equals(Voice.NAME), a.store.can(t.kind) ? s -> {
            for (Thing x : a.store.things) if (x.id.equals(t.id)) x.title = s;
            a.changed();
        } : null), Ui.full(a, 6));
    }

    /** Schreiben oder Aufnehmen nebeneinander. */
    private void both(LinearLayout page, String kind, String name, String title, boolean primary) {
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, name, primary, v -> write(kind, title, null)), Ui.share(a, 0));
        row.addView(new Mic(a, 52, "Aufnehmen", () -> Voice.record(a, text -> {
            Thing t = a.life.make(kind, text);
            t.at = System.currentTimeMillis();
            a.store.things.add(t);
            // Erst das Speichern vergibt die Kennung, nach der die Datei heißt.
            a.store.save();
            return Media.voice(a, a.store.id, t);
        }, a::changed)), Mic.beside(a, 52));
        page.addView(row, Ui.full(a, 8));
    }

    /** Zeilen aus Name, Wert und Erklärung für die letzten 24 Stunden. */
    private List<String[]> overview() {
        Store s = a.store;
        long now = System.currentTimeMillis(), from = now - SleepMath.DAY;
        List<String[]> l = new ArrayList<>();
        int breast = 0, bottles = 0, wet = 0, full = 0;
        double ml = 0;
        Event heat = null, weight = null, before = null;
        for (Event e : s.events) {
            if (e.type == Event.WEIGHT && (weight == null || e.at >= weight.at)) {
                before = weight;
                weight = e;
            }
            if (e.at < from || e.at > now) continue;
            if (e.type == Event.NURSING) breast++;
            if (e.type == Event.BOTTLE) {
                bottles++;
                ml += e.value;
            }
            if (e.type == Event.DIAPER) {
                // Ohne nähere Angabe zählt sie als nass.
                if (e.text.isEmpty() || !e.text.equals(Event.CHOICES[Event.DIAPER][1])) wet++;
                if (e.text.equals(Event.CHOICES[Event.DIAPER][1]) || Event.CHOICES[Event.DIAPER].length > 2 && e.text.equals(Event.CHOICES[Event.DIAPER][2])) full++;
            }
            if (e.type == Event.TEMPERATURE && (heat == null || e.value > heat.value)) heat = e;
        }
        String last = T.t("In den letzten 24 Stunden");
        if (weight != null) {
            double birth = Weeks.born(s.events, born(), a.zone);
            String below = day(weight.at);
            if (birth > 0 && Weeks.day(born(), LocalDate.now(a.zone)) <= 84) below += ", " + T.t("{0} Prozent des Geburtsgewichts von {1} kg", Math.round(weight.value / birth * 100), Event.number(birth));
            if (before != null) {
                long grams = Math.round((weight.value - before.value) * 1000);
                below += "\n" + T.t("{0} g seit {1}", (grams > 0 ? "+" : "") + grams, day(before.at));
            }
            l.add(new String[] {T.t("Gewicht"), Event.number(weight.value) + " kg", below});
        }
        if (breast > 0) l.add(new String[] {T.t("Gestillt"), T.t("{0} Mal", breast), last});
        if (bottles > 0) l.add(new String[] {T.t("Flasche"), T.t("{0} Mal", bottles) + (ml > 0 ? ", " + Event.number(ml) + " ml" : ""), last});
        l.add(new String[] {T.t("Windeln"), T.t("{0} nass, {1} voll", wet, full), last});
        if (!s.sleeps.isEmpty()) l.add(new String[] {T.t("Schlaf"), Ui.slept(SleepMath.lastDay(s.sleeps, now)), last});
        if (heat != null) l.add(new String[] {T.t("Höchste Temperatur"), Event.number(heat.value) + " °C", last});
        return l;
    }

    private void share() {
        List<String> t = new ArrayList<>();
        t.add((a.store.name.isEmpty() ? T.t("Unser Baby") : a.store.name) + ", " + T.t("geboren am {0}", born().format(DATE)));
        for (String[] l : overview()) t.add(l[0] + ": " + l[1] + " (" + l[2].replace("\n", ", ") + ")");
        List<String> open = new ArrayList<>();
        for (Thing q : Life.of(a.store.things, Thing.QUESTION)) if (q.count == 0) open.add("• " + title(q));
        if (!open.isEmpty()) {
            t.add("\n" + T.t("Unsere Fragen") + ":");
            t.addAll(open);
        }
        a.share(String.join("\n", t), T.t("Hebamme"));
    }

    private void contact(Thing old) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name"), old == null ? "" : old.title), phone = a.field(T.t("Telefon"), old == null ? "" : old.text);
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        box.addView(name);
        box.addView(phone, Ui.full(a, 8));
        a.life.show(T.t("Hebamme"), box, () -> {
            Thing t = old == null ? a.life.make(Thing.MIDWIFE, "") : old;
            t.title = name.getText().toString().trim();
            t.text = phone.getText().toString().trim();
            if (t.title.isEmpty()) t.title = T.t("Hebamme");
            if (old == null) a.store.things.add(t);
            a.changed();
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }

    private void write(String kind, String title, Thing old) {
        LinearLayout box = a.life.form();
        EditText words = a.life.lines(title, old == null ? "" : title(old));
        box.addView(Speech.field(a, words, false));
        AlertDialog d = a.life.show(title, box, () -> {
            String s = words.getText().toString().trim();
            if (s.isEmpty() || old != null && s.equals(title(old))) return;
            Thing t = old == null ? a.life.make(kind, s) : old;
            t.title = s;
            if (old == null) {
                t.at = System.currentTimeMillis();
                a.store.things.add(t);
            }
            a.changed();
        }, old == null ? null : () -> a.life.remove(old, kind.equals(Thing.QUESTION) ? T.t("Frage") : T.t("Notiz")));
        words.requestFocus();
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
}
