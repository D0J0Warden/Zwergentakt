package app.zwergentakt;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Wer nicht Eltern ist, exportiert von sich aus nur eigene Termine. Für die der anderen geht eine Anfrage an die Eltern, über die Familien-Datei.
 * Beantworten können sie nur Eltern, das prüft jedes Handy beim Abgleich selbst, siehe Role.may.
 */
final class Asks {
    static final int OPEN = 0, YES = 1, NO = 2;
    /** So lange gilt ein Ja, und so lange bleibt eine Anfrage stehen. */
    static final long VALID = SleepMath.DAY, KEEP = 7 * SleepMath.DAY;
    private final MainActivity a;

    Asks(MainActivity a) {
        this.a = a;
    }

    static Thing make(long from, long to, String me, long now) {
        Thing t = new Thing();
        t.kind = Thing.ASK;
        t.title = T.t("Kalender exportieren");
        t.log = from + "," + to;
        t.at = now;
        t.by = me;
        return t;
    }

    /** Fragen darf jeder für sich, zurückziehen nur das Eigene. Die Antwort geben allein die Eltern. */
    static boolean may(String me, Thing before, Thing after) {
        if (before == null) return after.state == OPEN && after.value == 0;
        return after == null && !me.isEmpty() && before.by.equals(me);
    }

    /** Erster und letzter Tag, null = unlesbar. */
    static long[] span(Thing t) {
        if (!t.log.matches("\\d{1,6},\\d{1,6}")) return null;
        String[] p = t.log.split(",");
        return new long[] {Long.parseLong(p[0]), Long.parseLong(p[1])};
    }

    static boolean current(Thing t, long now) {
        return t.kind.equals(Thing.ASK) && t.state == OPEN && t.at > now - KEEP && span(t) != null;
    }

    private static boolean valid(Thing t, String me, long now) {
        return t.kind.equals(Thing.ASK) && t.state == YES && !me.isEmpty() && t.by.equals(me) && now < t.value + VALID && span(t) != null;
    }

    /** Ob Eltern dieser Person den Tag gerade freigegeben haben. */
    static boolean allows(List<Thing> things, String me, long day, long now) {
        for (Thing t : things) if (valid(t, me, now) && day >= span(t)[0] && day <= span(t)[1]) return true;
        return false;
    }

    /** Die neueste eigene Anfrage, null = keine. */
    static Thing last(List<Thing> things, String me) {
        Thing best = null;
        for (Thing t : things) if (t.kind.equals(Thing.ASK) && !me.isEmpty() && t.by.equals(me) && span(t) != null && (best == null || t.at > best.at)) best = t;
        return best;
    }

    /** Ob hier alles ohne Rückfrage in eine Datei darf. */
    static boolean free(Context c, int id) {
        return Sync.role(c, id) == Role.PARENT;
    }

    /** Ob auf diesem Handy etwas liegt, für das es eine Zustimmung braucht. */
    static boolean limited(Context c) {
        for (int id : Children.ids(c)) if (!free(c, id)) return true;
        for (int f : Homes.ids(c)) if (!free(c, f)) return true;
        return false;
    }

    /** Was in eine Datei darf, für einen Export einmal nachgesehen. */
    static final class Gate {
        private final Context c;
        private final long now = System.currentTimeMillis();
        private final java.util.Map<Integer, Boolean> free = new java.util.HashMap<>();
        private final java.util.Map<Integer, Store> homes = new java.util.HashMap<>();

        Gate(Context c) {
            this.c = c;
        }

        /** id ist ein Kind oder eine Familie. */
        boolean open(int id, long day) {
            if (free.computeIfAbsent(id, i -> free(c, i))) return true;
            for (int f : Homes.is(id) ? java.util.Collections.singletonList(id) : Homes.of(c, id)) {
                Store s = homes.computeIfAbsent(f, i -> new Store(c, i));
                if (allows(s.things, s.me, day, now)) return true;
            }
            return false;
        }

        boolean open(Dates.Row r, long day) {
            return r.item != null && r.item.secret || !r.store.me.isEmpty() && r.who.contains(r.store.me) || open(r.store.id, day);
        }
    }

    // ---------------------------------------------------------------- Wer fragt

    private static String days(long[] s) {
        return T.t("{0} bis {1}", LifePage.date(s[0]), LifePage.date(s[1]));
    }

    /** Im Fenster zum Exportieren: was ohne Rückfrage geht, und die Anfrage für diesen Zeitraum. */
    void draw(LinearLayout box, long from, long to) {
        box.removeAllViews();
        box.addView(Ui.text(a, T.t("Termine anderer"), 15, Ui.TEXT), Ui.full(a, 14));
        box.addView(Ui.text(a, T.t("Ohne Zustimmung der Eltern kommen nur deine eigenen Termine und die Müllabfuhr in die Datei."), 14, Ui.DIM), Ui.full(a, 4));
        for (int f : Homes.ids(a)) {
            if (free(a, f) || !Sync.active(a, f)) continue;
            Store s = a.team.store(f);
            Thing t = last(s.things, s.me);
            long now = System.currentTimeMillis();
            String name = Homes.several(a) ? Homes.name(a, f) + ": " : "";
            if (t != null && valid(t, s.me, now) && span(t)[0] <= from && span(t)[1] >= to) {
                box.addView(Ui.text(a, "✅ " + name + T.t("Die Eltern haben zugestimmt. Das gilt bis {0}.", a.more.when((long) t.value + VALID)), 14, Ui.ACCENT), Ui.full(a, 8));
                continue;
            }
            if (t != null && current(t, now)) {
                box.addView(Ui.text(a, "⏳ " + name + T.t("Die Eltern sind gefragt: {0}. Ihre Antwort kommt mit dem Abgleich.", days(span(t))), 14, Ui.ACCENT), Ui.full(a, 8));
                box.addView(Ui.button(a, T.t("Anfrage zurückziehen"), false, v -> {
                    Store x = a.team.store(f);
                    x.things.removeIf(i -> i.id.equals(t.id));
                    a.changed(x);
                    draw(box, from, to);
                }), Ui.full(a, 6));
                continue;
            }
            if (t != null && t.state == NO && t.value > now - VALID) box.addView(Ui.text(a, "✕ " + name + T.t("Die Eltern haben abgelehnt: {0}.", days(span(t))), 14, Ui.DIM), Ui.full(a, 8));
            box.addView(Ui.button(a, "✋  " + name + T.t("Eltern um Zustimmung bitten"), false, v -> {
                Store x = a.team.store(f);
                if (x.me.isEmpty()) {
                    a.toast(T.t("Trage zuerst unter „Familie“ deinen Namen ein."));
                    return;
                }
                x.things.removeIf(i -> i.kind.equals(Thing.ASK) && i.by.equals(x.me));
                x.things.add(make(from, to, x.me, System.currentTimeMillis()));
                a.changed(x);
                a.toast(T.t("Die Anfrage geht mit dem nächsten Abgleich an die Eltern."));
                draw(box, from, to);
            }), Ui.full(a, 8));
        }
    }

    // ---------------------------------------------------------------- Die Eltern antworten

    private List<Object[]> open() {
        List<Object[]> l = new ArrayList<>();
        for (int f : Homes.ids(a)) if (free(a, f)) for (Thing t : a.team.store(f).things) if (current(t, System.currentTimeMillis())) l.add(new Object[] {f, t});
        return l;
    }

    static String ask(Thing t) {
        return T.t("{0} möchte den Kalender exportieren.", t.by.isEmpty() ? T.t("Jemand aus der Familie") : t.by);
    }

    boolean waits() {
        return !open().isEmpty();
    }

    /** Für „Heute“: offene Anfragen an Eltern, sonst eine frische Antwort auf die eigene. null = nichts. */
    String news() {
        List<Object[]> l = open();
        if (!l.isEmpty()) return ask((Thing) l.get(0)[1]) + " " + T.t("Tippe, um zu antworten.");
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            Thing t = free(a, f) ? null : last(s.things, s.me);
            if (t != null && valid(t, s.me, System.currentTimeMillis())) return T.t("Die Eltern haben zugestimmt. Das gilt bis {0}.", a.more.when((long) t.value + VALID));
        }
        return null;
    }

    void tap() {
        List<Object[]> l = open();
        if (l.isEmpty()) {
            a.open(MainActivity.DATES);
            return;
        }
        int f = (Integer) l.get(0)[0];
        Thing t = (Thing) l.get(0)[1];
        ParentLock.guard(a, ParentLock.FAMILY, () -> new Popup(a).setTitle(T.t("Kalender exportieren"))
                .setMessage(ask(t) + "\n\n" + T.t("Zeitraum: {0}", days(span(t))) + "\n\n" + T.t("In der Datei stehen dann auch Termine anderer aus der Familie, mit Orten und Notizen, soweit {0} sie in der App sehen darf. Die Erlaubnis gilt 24 Stunden. Eine gespeicherte Datei lässt sich nicht zurückholen.", t.by.isEmpty() ? T.t("die Person") : t.by))
                .setNeutralButton(T.t("Später"), null).setNegativeButton(T.t("Ablehnen"), (d, w) -> answer(f, t.id, NO)).setPositiveButton(T.t("Erlauben"), (d, w) -> answer(f, t.id, YES)).show());
    }

    private void answer(int f, String id, int state) {
        Store s = a.team.store(f);
        long now = System.currentTimeMillis();
        for (Thing t : s.things) if (t.id.equals(id) && t.kind.equals(Thing.ASK)) {
            t.state = state;
            t.value = now;
        }
        // Alte Anfragen räumen die Eltern gleich mit weg.
        s.things.removeIf(t -> t.kind.equals(Thing.ASK) && Math.max(t.at, (long) t.value) < now - KEEP);
        a.changed(s);
        a.toast(state == YES ? T.t("Erlaubt für 24 Stunden") : T.t("Abgelehnt"));
    }
}
