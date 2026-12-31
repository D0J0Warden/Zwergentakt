package app.zwergentakt;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Elternabende mit Fragen und Notizen und alles, was Kita oder Schule bis zu einem Tag von den Eltern brauchen. Ändern können es nur Eltern, siehe Role. */
final class ParentPage {
    /** Thing.state bei DUE. */
    static final String[] TYPES = {"Unterschreiben", "Bezahlen", "Anmelden", "Besorgen", "Anderes"};
    private static final String[] MEETINGS = {"Elternabend", "Elterngespräch", "Elternbeirat", "Schulfest"};
    private final MainActivity a;

    ParentPage(MainActivity a) {
        this.a = a;
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private boolean parent() {
        return a.store.role == Role.PARENT;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Elternabende und Fristen", T.t("Was Kita oder Schule von euch Eltern braucht. Eintragen und ändern können es nur Eltern."));
        a.dates.link(page);
        long now = System.currentTimeMillis();
        List<Thing> all = Life.of(a.store.things, Thing.EVENING), coming = new ArrayList<>(), past = new ArrayList<>();
        for (Thing t : all) (t.at > now - 3 * 60 * SleepMath.MIN ? coming : past).add(t);
        coming.sort((x, y) -> Long.compare(x.at, y.at));
        past.sort((x, y) -> Long.compare(y.at, x.at));

        page.addView(Ui.title(a, T.t("Elternabende und Gespräche")));
        for (Thing t : coming) {
            a.life.line(page, t.title, below(t), "", parent() ? () -> evening(t) : null);
            String place = parts(t)[0];
            if (t.at > now && Cal.here(a)) ((LinearLayout) page.getChildAt(page.getChildCount() - 1)).addView(Cal.icon(a, () -> Cal.add(a, t.title, a.store.name, t.at, 120, 1, place == null ? "" : place, t.log, 0)), SendForm.size(a));
            if (t.at > now && SendForm.here(a.store)) ((LinearLayout) page.getChildAt(page.getChildCount() - 1)).addView(SendForm.icon(a, () -> SendForm.date(a, t.title, t.title, a.store.name, t.at, place == null ? "" : place)), SendForm.size(a));
            Attach.show(a, page, t);
        }
        if (coming.isEmpty()) a.life.hint(page, T.t("Gerade steht nichts an."));
        if (parent()) page.addView(Ui.button(a, T.t("Elternabend eintragen"), true, v -> evening(null)), Ui.full(a, 10));
        if (parent()) Capture.row(a, page, Split.DATE, null);

        page.addView(Ui.title(a, T.t("Bis wann zu erledigen")));
        List<Thing> open = open(a.store.things), done = Life.of(a.store.things, Thing.DUE);
        for (Thing t : open) due(page, t);
        if (open.isEmpty()) a.life.hint(page, T.t("Nichts offen."));
        if (parent()) page.addView(Ui.button(a, T.t("Frist eintragen"), true, v -> deadline(null)), Ui.full(a, 10));
        if (parent()) Capture.row(a, page, Split.DUE, null);
        a.life.hint(page, T.t("Erinnert wird einen Tag vorher um {0} Uhr, an Fristen auch drei Tage vorher und an Elternabende noch einmal zwei Stunden vorher. Zettel kannst du unter Kita bei „Fotos und Dokumente“ ablegen.", Life.EVENING));

        done.removeIf(t -> t.count == 0);
        done.sort((x, y) -> Long.compare(y.at, x.at));
        if (!done.isEmpty()) page.addView(Ui.title(a, T.t("Erledigt")));
        for (Thing t : done.subList(0, Math.min(10, done.size()))) due(page, t);
        if (!past.isEmpty()) page.addView(Ui.title(a, T.t("Vergangene Elternabende")));
        for (Thing t : past) a.life.line(page, t.title, below(t), "", parent() ? () -> evening(t) : null);
    }

    /** Was laut Text zu tun ist, für Vorschläge aus gesprochenem oder fotografiertem Text. */
    static int type(String s) {
        String t = s.toLowerCase(java.util.Locale.ROOT);
        return t.matches("(?s).*(geld|bezahl|überweis|euro|€|pay).*") ? 1 : t.matches("(?s).*(anmeld|abmeld|rückmeld|register).*") ? 2 : t.matches("(?s).*(unterschr|zettel|einverständnis|formular|sign).*") ? 0 : t.matches("(?s).*(besorg|kaufen|mitbring|mitnehmen|buy|bring).*") ? 3 : 4;
    }

    static List<Thing> open(List<Thing> all) {
        List<Thing> l = Life.of(all, Thing.DUE);
        l.removeIf(t -> t.count != 0);
        l.sort((x, y) -> Long.compare(x.at, y.at));
        return l;
    }

    private static String[] parts(Thing t) {
        return Arrays.copyOf(t.text.split("\n", 2), 2);
    }

    /** Wann, wo, wer hingeht, und die Notizen. */
    String below(Thing t) {
        String[] p = parts(t);
        return a.more.when(t.at) + (p[0] == null || p[0].isEmpty() ? "" : "\n📍 " + p[0]) + (p[1] == null || p[1].isEmpty() ? "" : "\n👤 " + p[1]) + (t.log.isEmpty() ? "" : "\n" + t.log);
    }

    String detail(Thing t) {
        String when = t.count == 0 && t.at < today() ? T.t("War fällig: {0}", a.life.day(t.at)) : T.t("Bis {0}", a.life.day(t.at));
        return T.t(TYPES[Math.max(0, Math.min(TYPES.length - 1, t.state))]) + (t.value > 0 ? ", " + LifePage.euro((long) t.value) : "") + "\n" + when + (t.text.isEmpty() ? "" : "\n👤 " + t.text);
    }

    private void due(LinearLayout page, Thing t) {
        a.life.tick(page, t.title, detail(t), t.count == 1, () -> {
            if (!parent()) return;
            t.count = 1 - t.count;
            Life.put(a.store, t);
            a.changed();
        }, parent() ? () -> deadline(t) : null);
        if (t.count == 0) Attach.show(a, page, t);
    }

    void evening(Thing old) {
        long[] at = {old == null ? LocalDate.now(a.zone).plusDays(7).atTime(19, 0).atZone(a.zone).toInstant().toEpochMilli() : old.at};
        String[] p = old == null ? new String[] {"", ""} : parts(old);
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Was? Zum Beispiel Elternabend"), old == null ? T.t(MEETINGS[0]) : old.title);
        box.addView(name);
        if (old == null) box.addView(Ui.grid(a, T.all(MEETINGS), 0, i -> name.setText(T.t(MEETINGS[i]))), Ui.full(a, 8));
        TextView date = Ui.button(a, a.more.when(at[0]), false, null);
        date.setOnClickListener(v -> a.pickTime(at[0], true, t -> {
            at[0] = t;
            date.setText(a.more.when(t));
        }));
        box.addView(date, Ui.full(a, 10));
        EditText where = a.field(T.t("Wo? (optional)"), p[0] == null ? "" : p[0]), who = a.field(T.t("Wer geht hin? (optional)"), p[1] == null ? "" : p[1]);
        EditText notes = a.life.lines(T.t("Fragen und Notizen (optional)"), old == null ? "" : old.log);
        box.addView(where, Ui.full(a, 8));
        box.addView(who, Ui.full(a, 8));
        box.addView(Speech.field(a, notes, false), Ui.full(a, 8));
        Attach more = new Attach(a, old, notes);
        box.addView(more.view, Ui.full(a, 10));
        a.life.show(T.t("Elternabend"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Thing t = old == null ? a.life.make(Thing.EVENING, "") : old;
            t.title = LifePage.get(name);
            t.at = at[0];
            t.text = LifePage.get(where) + "\n" + LifePage.get(who);
            t.log = LifePage.get(notes);
            Life.put(a.store, t);
            more.save(t);
            a.askNotifications();
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }

    void deadline(Thing old) {
        long[] at = {old == null ? today() + 7 : old.at};
        int[] type = {old == null ? 0 : old.state};
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Zum Beispiel Zettel für den Ausflug"), old == null ? "" : old.title);
        EditText money = a.life.number(T.t("Betrag in Euro (optional)"), old == null ? "" : Money.text((long) old.value)), who = a.field(T.t("Wer kümmert sich? (optional)"), old == null ? "" : old.text);
        box.addView(name);
        box.addView(Ui.grid(a, T.all(TYPES), Math.min(type[0], TYPES.length - 1), i -> type[0] = i), Ui.full(a, 8));
        TextView date = Ui.button(a, T.t("Bis {0}", a.life.day(at[0])), false, null);
        date.setOnClickListener(v -> a.pickFuture(d -> {
            at[0] = d;
            date.setText(T.t("Bis {0}", a.life.day(d)));
        }));
        box.addView(date, Ui.full(a, 10));
        box.addView(money, Ui.full(a, 8));
        box.addView(who, Ui.full(a, 8));
        Attach more = new Attach(a, old, null);
        box.addView(more.view, Ui.full(a, 10));
        a.life.show(T.t("Frist"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Thing t = old == null ? a.life.make(Thing.DUE, "") : old;
            t.title = LifePage.get(name);
            t.state = type[0];
            t.at = at[0];
            t.text = LifePage.get(who);
            t.value = LifePage.get(money).isEmpty() ? 0 : Math.max(0, Life.money(LifePage.get(money)));
            Life.put(a.store, t);
            more.save(t);
            a.askNotifications();
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }

    /** Für „Heute“: Elternabende in den nächsten sieben Tagen und Fristen in den nächsten drei. Nur für Eltern, null = nichts. */
    String soon() {
        if (!parent()) return null;
        long now = System.currentTimeMillis();
        List<String> l = new ArrayList<>();
        for (Thing t : Life.of(a.store.things, Thing.EVENING)) if (t.at > now && t.at < now + 7 * SleepMath.DAY) l.add(t.title + ", " + a.more.when(t.at));
        for (Thing t : open(a.store.things)) if (t.at <= today() + 3) l.add(t.title + ", " + (t.at < today() ? T.t("War fällig: {0}", a.life.day(t.at)) : T.t("Bis {0}", a.life.day(t.at))));
        return l.isEmpty() ? null : String.join("\n", l);
    }
}
