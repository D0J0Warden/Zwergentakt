package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Was nach einem Termin kommt: die Frage, ob er erledigt ist, und das Archiv. Dazu „Gelesen“ für Termine auf „Heute“. */
final class After {
    /** So oft wird ohne neue Einträge höchstens nachgesehen. */
    private static final long EVERY = 5 * 60_000;
    private static final int MOST = 30;
    private final MainActivity a;
    private AlertDialog shown;
    private int revision = -1;
    private long looked;
    private boolean archive;

    After(MainActivity a) {
        this.a = a;
    }

    /** Gelesen und „Später“ gelten nur auf diesem Handy, wie bei der Pinnwand. */
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("dates", Context.MODE_PRIVATE);
    }

    /** Mit der Zeit darin, damit ein verschobener Termin wieder auftaucht. */
    static String key(String id, long at) {
        return id + "@" + at;
    }

    static boolean read(Context c, String key) {
        return prefs(c).contains("read_" + key);
    }

    void read(String key) {
        SharedPreferences.Editor e = prefs(a).edit();
        // Was längst vorbei ist, braucht keinen Merker mehr.
        long old = System.currentTimeMillis() - 60 * SleepMath.DAY;
        for (String k : prefs(a).getAll().keySet()) {
            String at = k.substring(k.lastIndexOf('@') + 1);
            if (at.matches("\\d{1,18}") && Long.parseLong(at) < old) e.remove(k);
        }
        e.putBoolean("read_" + key, true).apply();
        a.render();
    }

    private Store store(int id) {
        return id == a.store.id ? a.store : new Store(a, id);
    }

    private static final class Open {
        final int store;
        final Item item;
        final long at;
        final String title, who;

        Open(int store, Item item, long at, String title, String who) {
            this.store = store;
            this.item = item;
            this.at = at;
            this.title = title;
            this.who = who;
        }
    }

    private boolean waits(String id, long at, long now) {
        return prefs(a).getLong("later_" + key(id, at), 0) > now;
    }

    /** Der älteste Termin, nach dem noch zu fragen ist, sonst null. Gefragt wird nur, wer ihn auch ändern darf. */
    private Open next(long now) {
        Open best = null;
        if (!ParentLock.closed(a, ParentLock.area(MainActivity.CHECKUPS))) for (int id : Children.ids(a)) {
            Store s = store(id);
            for (Appointment t : s.seenAppointments()) {
                if (!Dates.asks(t, now) || best != null && best.at <= t.at || !s.edits(t) || waits(t.id, t.at, now)) continue;
                best = new Open(id, t, t.at, Visit.label(t.title), Children.name(a, id));
            }
        }
        if (!ParentLock.closed(a, ParentLock.area(MainActivity.DATES))) for (int f : Homes.ids(a)) {
            Store s = store(f);
            if (!s.can(Thing.DATE)) continue;
            for (Thing t : s.things) {
                if (!t.kind.equals(Thing.DATE) || !Dates.asks(Dates.plain(t), now) || best != null && best.at <= t.at || !Dates.rings(t, s.things, s.me, s.role) || waits(t.id, t.at, now)) continue;
                best = new Open(f, t, t.at, t.title, String.join(", ", Dates.people(t)));
            }
        }
        return best;
    }

    /** Läuft nebenher und fragt nur, wenn gerade nichts anderes offen ist. */
    void ask() {
        long now = System.currentTimeMillis();
        if (shown != null && shown.isShowing() || Sync.child(a) || revision == Store.revision && Math.abs(now - looked) < EVERY) return;
        revision = Store.revision;
        looked = now;
        if (waste(now)) return;
        Open o = next(now);
        if (o == null) return;
        shown = new Popup(a).setTitle(T.t("Ist der Termin erledigt?"))
                .setMessage(o.title + "\n" + a.more.when(o.at) + "\n" + T.t("Für: {0}", o.who.isEmpty() ? T.t("Alle") : o.who) + "\n\n" + T.t("Erledigte Termine kommen ins Archiv."))
                .setPositiveButton(T.t("Erledigt"), (d, w) -> done(o.store, o.item.id, true))
                .setNegativeButton(T.t("Verschieben"), (d, w) -> move(o))
                .setNeutralButton(T.t("Später"), (d, w) -> later(o)).show();
        shown.setOnCancelListener(d -> later(o));
    }

    /** Nach der Müllabfuhr fragt niemand: Solche Termine sind danach von selbst erledigt. */
    private boolean waste(long now) {
        boolean any = false;
        for (int id : Children.ids(a)) {
            Store s = store(id);
            boolean one = false;
            for (Appointment t : s.appointments) if (Bins.waste(t.title) && Dates.asks(t, now) && s.edits(t)) {
                Dates.done(t, true);
                one = true;
            }
            if (one) a.changed(s);
            any |= one;
        }
        for (int f : Homes.ids(a)) {
            Store s = store(f);
            boolean one = false;
            if (s.can(Thing.DATE)) for (Thing t : s.things) if (t.kind.equals(Thing.DATE) && Bins.waste(t.title) && Dates.asks(Dates.plain(t), now) && Dates.sees(t, s.me, s.role)) {
                Dates.done(t, true);
                one = true;
            }
            if (one) a.changed(s);
            any |= one;
        }
        return any;
    }

    /** Morgen noch einmal. */
    private void later(Open o) {
        prefs(a).edit().putLong("later_" + key(o.item.id, o.at), System.currentTimeMillis() + 20 * 60 * SleepMath.MIN).apply();
        revision = -1;
    }

    /** Der Abgleich kann den Eintrag inzwischen ersetzt haben, deshalb wird er hier frisch gesucht. */
    private void change(int id, String item, Consumer<Appointment> visit, Consumer<Thing> date) {
        Store s = store(id);
        for (Appointment t : s.appointments) if (t.id.equals(item)) visit.accept(t);
        for (Thing t : s.things) if (t.id.equals(item) && t.kind.equals(Thing.DATE)) date.accept(t);
        a.changed(s);
    }

    private void done(int id, String item, boolean on) {
        change(id, item, t -> Dates.done(t, on), t -> Dates.done(t, on));
        if (!on) return;
        a.toast(T.t("Der Termin ist im Archiv."));
        // War etwas aus der Vorsorge dabei, fehlt dort noch das Häkchen.
        if (Edition.medical && id == a.store.id && a.store.hasBirthDay) for (Appointment t : a.store.appointments)
            if (t.id.equals(item) && !Visit.open(java.util.Collections.singletonList(t), a.store.checkups, a.store.settings, System.currentTimeMillis()).isEmpty()) a.more.askTick(t);
    }

    private void move(Open o) {
        long start = LocalDate.now(a.zone).plusDays(1).atTime(Instant.ofEpochMilli(o.at).atZone(a.zone).toLocalTime()).atZone(a.zone).toInstant().toEpochMilli();
        a.pickTime(start, true, x -> {
            if (x <= System.currentTimeMillis()) {
                a.toast(T.t("Bitte wähle einen Zeitpunkt in der Zukunft."));
                revision = -1;
                return;
            }
            change(o.store, o.item.id, t -> {
                Dates.done(t, false);
                t.at = x;
            }, t -> {
                Dates.done(t, false);
                t.at = x;
            });
            a.toast(T.t("Verschoben auf {0}", a.more.when(x)));
        });
    }

    /** Ein Tipp auf einen Termin aus dem Archiv. */
    void menu(int id, Item item, Runnable edit) {
        boolean may = item instanceof Appointment ? store(id).edits((Appointment) item) : store(id).can(Thing.DATE);
        long then = item instanceof Appointment ? ((Appointment) item).at : ((Thing) item).at;
        // Am alten Tag wäre die Müllabfuhr gleich wieder von selbst erledigt.
        boolean waste = Bins.waste(item instanceof Appointment ? ((Appointment) item).title : ((Thing) item).title);
        if (may) new Popup(a).setItems(new String[] {waste ? T.t("Zurückholen und verschieben") : T.t("Doch nicht erledigt"), T.t("Ändern")}, (d, i) -> {
            if (i == 1) edit.run();
            else if (waste) move(new Open(id, item, then, "", ""));
            else {
                // Sonst käme gleich wieder die Frage.
                prefs(a).edit().putLong("later_" + key(item.id, then), System.currentTimeMillis() + 20 * 60 * SleepMath.MIN).apply();
                done(id, item.id, false);
            }
        }).show();
    }

    /** Knopf und Liste unter den Terminen, neueste zuerst. */
    void archive(LinearLayout page, List<Dates.Row> l) {
        if (l.isEmpty()) return;
        l.sort((x, y) -> Long.compare(y.at, x.at));
        page.addView(Ui.button(a, archive ? T.t("Archiv ausblenden") : T.t("Archiv"), false, v -> {
            archive = !archive;
            a.render();
        }), Ui.full(a, 8));
        if (!archive) return;
        a.life.hint(page, l.size() > MOST ? T.t("Hier stehen die neuesten {0} erledigten Termine. Ältere findet die Suche unter „Mehr“.", MOST) : T.t("Erledigte Termine, für alle in der Familie."));
        for (Dates.Row r : l.subList(0, Math.min(MOST, l.size()))) {
            a.life.line(page, (r.veiled() ? "🔒 " : "✓ ") + r.title, a.dates.when(r) + (r.veiled() ? "" : "\n" + T.t("Für: {0}", r.who.isEmpty() ? T.t("Alle") : String.join(", ", r.who)) + (r.below.isEmpty() ? "" : "\n" + r.below)), "",
                () -> menu(r.store.id, r.item, () -> a.dates.change(r)));
            if (!r.veiled()) Attach.show(a, page, r.store.id, r.item);
        }
    }

    private static java.time.ZoneId z() {
        return java.time.ZoneId.systemDefault();
    }

    static List<Dates.Row> kid(Store s, String name) {
        List<Dates.Row> l = new ArrayList<>();
        for (Appointment t : s.seenAppointments()) if (Dates.done(t)) l.add(new Dates.Row(s, t, t, t.at, Dates.epoch(t.at, z()), Visit.label(t.title), t.note, java.util.Collections.singletonList(name), z()));
        return l;
    }

    static List<Dates.Row> home(Store s) {
        List<Dates.Row> l = new ArrayList<>();
        if (s.rights != null && !s.sees(Rights.FAMILY_DATES)) return l;
        for (Thing t : s.things) if (t.kind.equals(Thing.DATE) && Dates.done(t) && Dates.sees(t, s.me, s.role)) l.add(new Dates.Row(s, t, Dates.plain(t), t.at, Dates.epoch(t.at, z()), t.title, Dates.note(t), Dates.people(t), z()));
        return l;
    }
}
