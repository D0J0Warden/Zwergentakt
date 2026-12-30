package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reise-Packlisten der Familie. Jede Sache ist ein eigener Eintrag, damit zwei Handys gleichzeitig abhaken können. */
final class TripPage {
    private final MainActivity a;
    /** Kennung der offenen Reise, leer = Übersicht. */
    private String open = "";
    private boolean rest;

    TripPage(MainActivity a) {
        this.a = a;
    }

    private Store home() {
        return a.team.home();
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    void draw(LinearLayout page) {
        Thing trip = null;
        for (Thing t : Life.of(home().things, Thing.TRIP)) if (t.id.equals(open)) trip = t;
        if (trip == null) open = "";
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> {
            if (open.isEmpty()) a.back();
            else {
                open = "";
                a.render();
            }
        }));
        if (trip == null) list(page);
        else trip(page, trip);
    }

    private void list(LinearLayout page) {
        a.life.head(page, "Reise-Packlisten", T.t("Die App schlägt vor, was ihr nach Alter, Dauer und Wetter braucht. Alle in der Familie können gleichzeitig abhaken."));
        boolean may = home().can(Thing.TRIP);
        if (may) page.addView(Ui.button(a, T.t("Neue Reise"), true, v -> edit(null)), Ui.full(a, 14));
        List<Thing> all = Trip.trips(home().things, today());
        if (all.isEmpty()) a.life.hint(page, T.t("Noch keine Reise eingetragen."));
        for (Thing t : all) {
            int[] n = Trip.done(home().things, t);
            a.life.line(page, t.title, when(t) + "\n" + T.t("{0} von {1} eingepackt", n[0], n[1]), Trip.past(t, today()) ? T.t("Vorbei") : t.at <= today() ? T.t("Läuft") : a.life.day(t.at), () -> {
                open = t.id;
                a.render();
            });
        }
    }

    private static String when(Thing t) {
        return T.t("{0} bis {1}", LifePage.date(t.at), LifePage.date(t.at + Math.max(1, t.count) - 1));
    }

    private void trip(LinearLayout page, Thing t) {
        Store s = home();
        int[] n = Trip.done(s.things, t);
        a.life.head(page, "Reise-Packlisten", t.title + ", " + when(t));
        TextView state = Ui.head(a, n[1] > 0 && n[0] == n[1] ? T.t("Alles eingepackt. Gute Reise!") : T.t("{0} von {1} eingepackt", n[0], n[1]), 20);
        page.addView(state, Ui.full(a, 14));
        boolean may = s.can(Thing.TRIP);
        page.addView(Ui.choice(a, new String[] {T.t("Alles"), T.t("Was noch fehlt")}, rest ? 1 : 0, i -> {
            rest = i == 1;
            a.render();
        }), Ui.full(a, 10));
        for (Map.Entry<String, List<Thing>> e : Trip.gear(s.things, t).entrySet()) {
            List<Thing> l = new ArrayList<>(e.getValue());
            if (rest) l.removeIf(x -> x.state == 1);
            if (l.isEmpty()) continue;
            page.addView(Ui.title(a, T.t(e.getKey())));
            for (Thing g : l) a.life.tick(page, Trip.name(g), "", g.state == 1, () -> change(g, x -> x.state = 1 - x.state), may ? () -> gear(t, g) : null);
        }
        if (may) {
            page.addView(Ui.button(a, T.t("Weitere Sachen eintragen"), true, v -> more(t)), Ui.full(a, 16));
            page.addView(Ui.button(a, T.t("Reise ändern"), false, v -> edit(t)), Ui.full(a, 8));
            page.addView(Ui.button(a, T.t("Für eine neue Reise wiederverwenden"), false, v -> again(t)), Ui.full(a, 8));
        }
        page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> share(t)), Ui.full(a, 8));
        a.life.hint(page, T.t("Die Vorschläge sind nur eine Hilfe. Windeln rechnet die App nach eurem Tagebuch der letzten sieben Tage, sonst steht dort nur 1."));
        if (may) page.addView(Ui.button(a, T.t("Reise löschen"), false, v -> new Popup(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Die ganze Packliste wird bei allen in der Familie gelöscht."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
                    Store h = home();
                    h.things.removeIf(x -> x.id.equals(t.id) || x.kind.equals(Thing.GEAR) && x.log.equals(t.id));
                    open = "";
                    a.changed(h);
                }).show()), Ui.full(a, 16));
    }

    /** Der Abgleich kann den Eintrag seit dem Zeichnen ersetzt haben. */
    private void change(Thing g, java.util.function.Consumer<Thing> what) {
        Store s = home();
        for (Thing x : s.things) if (x.id.equals(g.id)) {
            what.accept(x);
            a.changed(s);
            return;
        }
    }

    private void share(Thing t) {
        StringBuilder b = new StringBuilder("🧳 " + t.title + "\n" + when(t));
        for (Map.Entry<String, List<Thing>> e : Trip.gear(home().things, t).entrySet()) {
            b.append("\n\n").append(T.t(e.getKey())).append(':');
            for (Thing g : e.getValue()) b.append('\n').append(g.state == 1 ? "✓ " : "○ ").append(Trip.name(g));
        }
        a.share(b.toString(), T.t("Packliste teilen"));
    }

    private void gear(Thing trip, Thing g) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Was?"), T.t(g.title)), count = a.field(T.t("Wie viele?"), String.valueOf(Math.max(1, g.count)));
        count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        box.addView(name);
        box.addView(count, Ui.full(a, 8));
        a.life.show(trip.title, box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            change(g, x -> {
                // Ein unveränderter Vorschlag bleibt übersetzbar.
                if (!LifePage.get(name).equals(T.t(x.title))) x.title = LifePage.get(name);
                x.count = number(count);
            });
        }, () -> {
            Store s = home();
            s.things.removeIf(x -> x.id.equals(g.id));
            a.changed(s);
        });
    }

    private static int number(EditText e) {
        String s = LifePage.get(e);
        return s.matches("\\d{1,3}") ? Math.max(1, Integer.parseInt(s)) : 1;
    }

    private List<String> people() {
        List<String> l = new ArrayList<>();
        l.add(Trip.ALL);
        for (int id : Homes.kids(a, Homes.current(a))) l.add(Children.name(a, id));
        for (Thing p : Person.all(home().things)) if (!l.contains(p.title)) l.add(p.title);
        return l;
    }

    private void more(Thing trip) {
        LinearLayout box = a.life.form();
        EditText e = a.life.lines(T.t("Je Zeile etwas, zum Beispiel 2 Handtücher"), "");
        List<String> who = people(), shown = new ArrayList<>();
        for (String s : who) shown.add(T.t(s));
        int[] at = {0};
        box.addView(Ui.grid(a, shown.toArray(new String[0]), 0, i -> at[0] = i));
        box.addView(Speech.field(a, e, true), Ui.full(a, 10));
        a.life.show(T.t("Weitere Sachen eintragen"), box, () -> {
            Store s = home();
            double last = 0;
            for (Thing g : s.things) if (g.kind.equals(Thing.GEAR) && g.log.equals(trip.id)) last = Math.max(last, g.value);
            for (String x : Life.lines(LifePage.get(e))) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,3})\\s*[x×]?\\s+(.+)").matcher(x);
                boolean many = m.matches();
                s.things.add(gear(trip.id, many ? m.group(2) : x, who.get(at[0]), many ? Integer.parseInt(m.group(1)) : 1, ++last, s.me));
            }
            a.changed(s);
        }, null);
    }

    private Thing gear(String trip, String title, String who, int count, double place, String by) {
        Thing g = a.life.make(Thing.GEAR, title);
        g.log = trip;
        g.text = who;
        g.count = count;
        g.value = place;
        g.by = by;
        return g;
    }

    private void again(Thing old) {
        a.pickFuture(d -> {
            Store s = home();
            Thing t = a.life.make(Thing.TRIP, old.title);
            t.at = d;
            t.count = old.count;
            t.state = old.state;
            t.text = old.text;
            t.by = s.me;
            s.things.add(t);
            // Erst das Speichern vergibt die Kennung, an der die Sachen hängen.
            s.save();
            if (t.id.isEmpty()) return;
            for (List<Thing> l : Trip.gear(s.things, old).values()) for (Thing g : l) s.things.add(gear(t.id, g.title, g.text, g.count, g.value, s.me));
            open = t.id;
            a.changed(s);
        });
    }

    private void edit(Thing old) {
        long[] at = {old == null ? today() + 7 : old.at};
        int[] weather = {old == null ? Trip.WARM : Math.max(0, Math.min(2, old.state))};
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Wohin? Zum Beispiel Ostsee"), old == null ? "" : old.title), days = a.field(T.t("Wie viele Tage?"), String.valueOf(old == null ? 7 : Math.max(1, old.count)));
        days.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        TextView date = Ui.button(a, T.t("Ab {0}", a.life.day(at[0])), false, null);
        date.setOnClickListener(v -> a.pickFuture(d -> {
            at[0] = d;
            date.setText(T.t("Ab {0}", a.life.day(d)));
        }));
        box.addView(name);
        box.addView(date, Ui.full(a, 10));
        box.addView(Ui.text(a, T.t("Wie viele Tage?"), 14, Ui.DIM), Ui.full(a, 10));
        box.addView(days);
        CheckBox[] extras = new CheckBox[Trip.EXTRAS.length];
        List<CheckBox> kids = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        CheckBox abroad = check(T.t("Ins Ausland"), false);
        if (old == null) {
            box.addView(Ui.text(a, T.t("Wie wird das Wetter?"), 14, Ui.DIM), Ui.full(a, 10));
            box.addView(Ui.choice(a, T.all(Trip.WEATHER), weather[0], i -> weather[0] = i), Ui.full(a, 6));
            box.addView(Ui.text(a, T.t("Was habt ihr vor?"), 14, Ui.DIM), Ui.full(a, 10));
            for (int i = 0; i < extras.length; i++) box.addView(extras[i] = check(T.t(Trip.EXTRAS[i]), false));
            box.addView(abroad);
            box.addView(Ui.text(a, T.t("Welche Kinder kommen mit?"), 14, Ui.DIM), Ui.full(a, 10));
            for (int id : Homes.kids(a, Homes.current(a))) {
                CheckBox c = check(Children.name(a, id), true);
                kids.add(c);
                ids.add(id);
                box.addView(c);
            }
        }
        a.life.show(old == null ? T.t("Neue Reise") : T.t("Reise ändern"), box, () -> {
            if (LifePage.get(name).isEmpty()) {
                a.toast(T.t("Bitte trage ein, wohin es geht."));
                return;
            }
            int n = Math.min(180, number(days));
            if (old != null) {
                change(old, x -> {
                    x.title = LifePage.get(name);
                    x.at = at[0];
                    x.count = n;
                });
                return;
            }
            Store s = home();
            List<Integer> chosen = new ArrayList<>();
            List<String> keys = new ArrayList<>();
            for (int i = 0; i < extras.length; i++) if (extras[i].isChecked()) {
                chosen.add(i);
                keys.add(i + "");
            }
            Thing t = a.life.make(Thing.TRIP, LifePage.get(name));
            t.at = at[0];
            t.count = n;
            t.state = weather[0];
            t.text = String.join(",", keys);
            t.by = s.me;
            s.things.add(t);
            // Erst das Speichern vergibt die Kennung, an der die Sachen hängen.
            s.save();
            if (t.id.isEmpty()) return;
            List<Trip.Need> l = new ArrayList<>(Trip.all(n, weather[0], chosen, abroad.isChecked()));
            for (int i = 0; i < kids.size(); i++) if (kids.get(i).isChecked()) {
                Store k = ids.get(i) == a.store.id ? a.store : new Store(a, ids.get(i));
                double months = k.hasBirthDay ? SleepMath.age(k.settings, LocalDate.ofEpochDay(at[0]).atStartOfDay(a.zone).toInstant().toEpochMilli(), a.zone) : -1;
                l.addAll(Trip.child(Children.name(a, k.id), months, n, weather[0], chosen, diapers(k)));
            }
            int place = 0;
            for (Trip.Need x : l) s.things.add(gear(t.id, x.title, x.who, x.count, ++place, s.me));
            open = t.id;
            a.changed(s);
        }, null);
    }

    /** Windeln je Tag in den letzten sieben Tagen, 0 = nichts eingetragen. */
    private static double diapers(Store s) {
        long now = System.currentTimeMillis(), first = 0;
        int n = 0;
        for (Event e : s.events) {
            if (e.type != Event.DIAPER || e.at < now - 7 * SleepMath.DAY || e.at > now) continue;
            if (first == 0) first = e.at;
            n++;
        }
        return n == 0 || now - first < SleepMath.DAY ? 0 : n * (double) SleepMath.DAY / (now - first);
    }

    private CheckBox check(String text, boolean on) {
        CheckBox c = new CheckBox(a);
        c.setText(text);
        c.setTextColor(Ui.TEXT);
        c.setTextSize(16);
        c.setMinHeight(Ui.dp(a, 46));
        c.setChecked(on);
        return c;
    }

    /** Für „Heute“: ab drei Tagen vor der Abreise, was noch fehlt. null = nichts. */
    String soon() {
        for (Thing t : Trip.trips(home().things, today())) {
            if (t.at < today() || t.at > today() + 3) continue;
            int[] n = Trip.done(home().things, t);
            if (n[0] < n[1]) return T.t("{0}, {1}: noch {2} Sachen einpacken", t.title, a.life.day(t.at), n[1] - n[0]);
        }
        return null;
    }
}
