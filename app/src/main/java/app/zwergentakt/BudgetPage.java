package app.zwergentakt;

import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Budgetplaner je Familie. Ohne Freigabe sehen ihn nur Eltern, siehe Rights.BUDGET. */
final class BudgetPage {
    static final String NAME = "Budgetplaner";
    /** So viele Beträge zeigt ein Monat zuerst. */
    private static final int FIRST = 20;
    private final MainActivity a;
    /** Monate vor oder nach dem heutigen. */
    private int shift;
    private boolean more, total;
    /** Gewählter Monat im Diagramm, 0 = der laufende, und ob es zusammenzählt. */
    private int bar;
    private boolean sums = true;

    BudgetPage(MainActivity a) {
        this.a = a;
    }

    private Store home() {
        return a.team.home();
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private YearMonth month() {
        return YearMonth.from(LocalDate.now(a.zone)).plusMonths(shift);
    }

    private static String euro(long cents) {
        return LifePage.euro(cents);
    }

    private static String plain(int cents) {
        return Money.text(Math.abs((long) cents));
    }

    private static String name(Thing t) {
        return !t.title.isEmpty() ? T.t(t.title) : t.count < 0 ? T.t("Zurückbekommen") : T.t(t.state == Budget.IN ? "Einnahme" : "Ausgabe");
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.team.switcher(page);
        Store s = home();
        if (!s.opens(MainActivity.BUDGET)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        boolean may = s.can(Rights.BUDGET);
        a.life.head(page, NAME, T.t("Was hereinkommt, was hinausgeht und was übrig bleibt. Jede Familie hat ihren eigenen Plan."));
        page.addView(Ui.choice(a, new String[] {T.t("Monat"), T.t("Gespart")}, total ? 1 : 0, i -> {
            total = i == 1;
            a.render();
        }), Ui.full(a, 14));
        if (total) {
            saved(page, s);
            return;
        }
        YearMonth m = month();
        Budget.Month now = Budget.month(s.things, m);
        months(page, m);
        sum(page, s, now);
        if (may) {
            page.addView(Ui.button(a, T.t("Ausgabe eintragen"), true, v -> cost(null, draft(Thing.COST, Budget.OUT))), Ui.full(a, 12));
            page.addView(Ui.button(a, T.t("Einnahme eintragen"), false, v -> cost(null, draft(Thing.COST, Budget.IN))), Ui.full(a, 8));
        }
        categories(page, s, now, may);
        fixed(page, s, m, may);
        rows(page, s, now, may);
        a.life.hint(page, T.t("Die App rechnet nur mit dem, was ihr eintragt. Sie verbindet sich mit keiner Bank und gibt keinen Rat zu Geld."));
        if (s.role == Role.PARENT) a.life.hint(page, T.t("Wer den Budgetplaner sehen oder ändern darf, stellst du wie bei allen anderen Bereichen unter „Rollen und Berechtigungen“ ein. Am Anfang sehen ihn nur Eltern."));
    }

    private void months(LinearLayout page, YearMonth m) {
        a.flip = Slide.flip(() -> go(-1), () -> go(1));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(arrow("‹", T.t("Voriger Monat"), -1), new LinearLayout.LayoutParams(Ui.dp(a, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView name = Ui.head(a, m.atDay(1).format(T.date("LLLL yyyy")), 20);
        name.setGravity(Gravity.CENTER);
        row.addView(name, Ui.share(a, 0));
        row.addView(arrow("›", T.t("Nächster Monat"), 1), new LinearLayout.LayoutParams(Ui.dp(a, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
        page.addView(row, Ui.full(a, 16));
        if (shift != 0) page.addView(Ui.button(a, T.t("Heute"), false, v -> go(-shift)), Ui.full(a, 8));
    }

    private View arrow(String sign, String text, int step) {
        TextView b = Ui.button(a, sign, false, v -> go(step));
        b.setTextSize(24);
        b.setContentDescription(text);
        return b;
    }

    private void go(int step) {
        shift = Math.max(-240, Math.min(24, shift + step));
        more = false;
        a.render();
    }

    private void sum(LinearLayout page, Store s, Budget.Month m) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 16);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView label = Ui.text(a, m.left() < 0 ? T.t("Mehr ausgegeben als eingenommen") : T.t("Übrig in diesem Monat"), 14, Ui.DIM);
        label.setGravity(Gravity.CENTER);
        box.addView(label, Ui.full(a, 0));
        TextView left = Ui.head(a, euro(m.left()), 38);
        left.setGravity(Gravity.CENTER);
        if (m.left() < 0) left.setTextColor(Ui.ACCENT);
        box.addView(left, Ui.full(a, 2));
        pair(box, T.t("Einnahmen"), euro(m.in), 10);
        pair(box, T.t("Ausgaben"), euro(m.out), 4);
        if (m.fixed > 0) pair(box, T.t("davon regelmäßig"), euro(m.fixed), 4);
        long before = Budget.month(s.things, m.month.minusMonths(1)).out;
        if (before > 0) pair(box, T.t("Ausgaben im Vormonat"), euro(before), 4);
        page.addView(box, Ui.full(a, 10));
    }

    /** Alles Gesparte seit dem ersten Eintrag, die letzten zwölf Monate als Balken. */
    private void saved(LinearLayout page, Store s) {
        YearMonth now = YearMonth.from(LocalDate.now(a.zone)), first = Budget.first(s.things, now);
        List<YearMonth> last = new ArrayList<>();
        List<Long> own = new ArrayList<>(), sum = new ArrayList<>();
        long all = 0, year = 0, put = 0;
        boolean in = false;
        for (YearMonth m = first; !m.isAfter(now); m = m.plusMonths(1)) {
            Budget.Month x = Budget.month(s.things, m);
            long v = Budget.saved(s.things, x);
            in |= x.in > 0;
            all += v;
            put += x.in > 0 ? v - x.left() : v;
            if (m.getYear() == now.getYear()) year += v;
            last.add(m);
            own.add(v);
            sum.add(all);
        }
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 16);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView label = Ui.text(a, T.t("Gespart seit {0}", first.atDay(1).format(T.date("LLLL yyyy"))), 14, Ui.DIM), big = Ui.head(a, euro(all), 38);
        label.setGravity(Gravity.CENTER);
        big.setGravity(Gravity.CENTER);
        big.setTextColor(all < 0 ? Ui.ACCENT : Ui.LIGHT_SLEEP);
        box.addView(label, Ui.full(a, 0));
        box.addView(big, Ui.full(a, 2));
        pair(box, T.t("In diesem Jahr"), euro(year), 10);
        pair(box, T.t("Dieser Monat bisher"), euro(own.get(own.size() - 1)), 4);
        if (own.size() > 1) pair(box, T.t("Im Schnitt je Monat"), euro((all - own.get(own.size() - 1)) / (own.size() - 1)), 4);
        if (put != 0) pair(box, T.t("davon unter „{0}“", T.t(Budget.SAVE)), euro(put), 4);
        page.addView(box, Ui.full(a, 12));
        if (!in) a.life.hint(page, T.t("Trage auch eure Einnahmen ein, dann rechnet die App aus, was übrig bleibt."));

        int from = Math.max(0, last.size() - 12), n = last.size() - from;
        page.addView(Ui.title(a, T.t("Die letzten 12 Monate")));
        page.addView(Ui.choice(a, new String[] {T.t("Zusammengezählt"), T.t("Je Monat")}, sums ? 0 : 1, i -> {
            sums = i == 0;
            a.render();
        }));
        long[] values = new long[n];
        for (int i = 0; i < n; i++) values[i] = (sums ? sum : own).get(from + i);
        int at = Math.max(0, n - 1 - bar);
        TextView below = Ui.text(a, "", 15, Ui.TEXT);
        below.setGravity(Gravity.CENTER);
        Ui.IntCallback pick = i -> {
            bar = n - 1 - i;
            below.setText(T.t("{0}: gespart {1}, zusammen {2}", last.get(from + i).atDay(1).format(T.date("LLLL yyyy")), euro(own.get(from + i)), euro(sum.get(from + i))));
        };
        page.addView(new SavedView(a, last.subList(from, last.size()), values, at, pick), Ui.full(a, 12));
        pick.set(at);
        page.addView(below, Ui.full(a, 8));
        a.life.hint(page, T.t("Gespart ist, was von den Einnahmen übrig bleibt, und alles in der Kategorie „{0}“. In Monaten ohne Einnahmen zählt nur diese Kategorie. Der laufende Monat ändert sich noch.", T.t(Budget.SAVE)));
        a.life.hint(page, T.t("Die App rechnet nur mit dem, was ihr eintragt. Sie verbindet sich mit keiner Bank und gibt keinen Rat zu Geld."));
    }

    private void pair(LinearLayout box, String name, String value, int top) {
        LinearLayout row = Ui.row(a);
        row.addView(Ui.text(a, name, 15, Ui.DIM), Ui.share(a, 0));
        row.addView(Ui.text(a, value, 15, Ui.TEXT));
        box.addView(row, Ui.full(a, top));
    }

    // ---------------------------------------------------------------- Kategorien

    private void categories(LinearLayout page, Store s, Budget.Month m, boolean may) {
        List<Thing> all = Budget.categories(s.things);
        if (all.isEmpty() && !may) return;
        page.addView(Ui.title(a, T.t("Kategorien")));
        if (all.isEmpty()) a.life.hint(page, T.t("Lege fest, wofür ihr wie viel ausgeben möchtet. Zum Beispiel 500 Euro im Monat für Lebensmittel."));
        for (Thing c : all) category(page, c, m.spent(c.id), may);
        if (m.spent("") != 0) a.life.line(page, T.t("Ohne Kategorie"), "", euro(m.spent("")), null);
        if (may) page.addView(Ui.button(a, T.t("Kategorie anlegen"), false, v -> category(null, "", "")), Ui.full(a, 8));
    }

    private void category(LinearLayout page, Thing c, long spent, boolean may) {
        LinearLayout box = Ui.column(a), row = Ui.row(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        boolean over = c.count > 0 && spent > c.count;
        String amount = c.count > 0 ? T.t("{0} von {1}", euro(spent), euro(c.count)) : euro(spent);
        String below = c.count <= 0 ? "" : over ? T.t("{0} über dem Budget", euro(spent - c.count)) : T.t("Noch {0}", euro(c.count - spent));
        LinearLayout text = Ui.column(a);
        text.addView(Ui.text(a, T.t(c.title), 16, Ui.TEXT));
        text.addView(Ui.text(a, amount, 15, over ? Ui.ACCENT : Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        if (may) {
            row.addView(Attach.round(a, R.drawable.ic_remove, T.t("{0}: Betrag abziehen", T.t(c.title)), () -> quick(c, -1, null)), Attach.size(a));
            row.addView(Attach.round(a, R.drawable.ic_add, T.t("{0}: Ausgabe hinzufügen", T.t(c.title)), () -> quick(c, 1, null)), Attach.size(a));
        }
        box.addView(row);
        if (c.count > 0) {
            float part = Math.max(0, Math.min(1f, spent / (float) c.count));
            LinearLayout bar = Ui.row(a);
            bar.setBackground(Ui.box(a, Ui.RAISED, 4));
            View full = new View(a);
            full.setBackground(Ui.box(a, over ? Ui.ACCENT : Ui.SLEEP, 4));
            bar.addView(full, new LinearLayout.LayoutParams(0, Ui.dp(a, 8), part));
            bar.addView(new View(a), new LinearLayout.LayoutParams(0, Ui.dp(a, 8), 1 - part));
            box.addView(bar, Ui.full(a, 8));
            box.addView(Ui.text(a, below, 14, over ? Ui.ACCENT : Ui.DIM), Ui.full(a, 4));
        }
        box.setContentDescription(T.t(c.title) + ", " + amount + (below.isEmpty() ? "" : ", " + below));
        if (may) box.setOnClickListener(v -> category(c, T.t(c.title), plain(c.count)));
        page.addView(box, Ui.full(a, 6));
    }

    /** Plus und Minus an einer Kategorie: nur der Betrag, alles andere ist freiwillig. */
    private void quick(Thing c, int sign, Thing again) {
        Thing x = again != null ? again : draft(Thing.COST, Budget.OUT);
        x.log = c.id;
        LinearLayout box = a.life.form();
        EditText money = a.life.number(T.t("Betrag, zum Beispiel 2,50"), plain(x.count)), what = a.field(T.t("Wofür (optional)"), x.title);
        box.addView(money);
        LinearLayout row = Ui.row(a);
        for (int euro : new int[] {5, 10, 20, 50}) {
            TextView b = Ui.button(a, "+" + euro, false, v -> money.setText(Money.text(Math.min(9_999_900, Math.max(0, Life.money(LifePage.get(money))) + euro * 100L))));
            b.setPadding(0, 0, 0, 0);
            row.addView(b, Ui.share(a, euro == 5 ? 0 : 6));
        }
        box.addView(row, Ui.full(a, 8));
        box.addView(what, Ui.full(a, 8));
        box.addView(day(x, "📅  " + LifePage.date(x.at), false), Ui.full(a, 10));
        if (sign < 0) a.life.hint(box, T.t("Zum Beispiel für Pfand oder etwas, das ihr zurückgegeben habt. Der Betrag zählt dann nicht mehr als Ausgabe."));
        a.life.show(T.t(c.title) + (sign < 0 ? "  −" : "  +"), box, () -> {
            if (!read(x, money, what, null)) {
                quick(c, sign, x);
                return;
            }
            x.count *= sign;
            add(x);
        }, null);
    }

    private void category(Thing old, String title, String limit) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name der Kategorie"), title), max = a.life.number(T.t("Höchstens im Monat, leer = ohne Grenze"), limit);
        box.addView(name);
        box.addView(max, Ui.full(a, 8));
        if (old == null) {
            List<String> ideas = new ArrayList<>();
            List<Thing> have = Budget.categories(home().things);
            for (String x : Budget.IDEAS) if (have.stream().noneMatch(t -> t.title.equals(x))) ideas.add(x);
            if (!ideas.isEmpty()) {
                box.addView(Ui.text(a, T.t("Vorschläge"), 14, Ui.DIM), Ui.full(a, 14));
                box.addView(Ui.grid(a, T.all(ideas.toArray(new String[0])), -1, i -> name.setText(T.t(ideas.get(i)))), Ui.full(a, 6));
            }
        }
        a.life.show(old == null ? T.t("Kategorie anlegen") : T.t("Ändern"), box, () -> {
            String n = LifePage.get(name), l = LifePage.get(max);
            int cents = l.isEmpty() ? 0 : Life.money(l);
            if (n.isEmpty() || cents < 0) {
                a.toast(n.isEmpty() ? T.t("Bitte einen Namen eingeben.") : T.t("Bitte einen Betrag wie 2,50 eingeben."));
                category(old, n, l);
                return;
            }
            // Vorschläge bleiben unter dem deutschen Namen gespeichert, damit jedes Handy seine Sprache zeigt.
            String key = n;
            for (String x : Budget.IDEAS) if (T.t(x).equals(n)) key = x;
            String title2 = old != null && T.t(old.title).equals(n) ? old.title : key;
            if (old == null) {
                Thing t = a.life.make(Thing.BUDGET, title2);
                t.count = cents;
                add(t);
            } else change(old, t -> {
                t.title = title2;
                t.count = cents;
            });
        }, old == null ? null : () -> drop(old, T.t(old.title), T.t("Eingetragene Beträge bleiben erhalten und stehen dann unter „Ohne Kategorie“.")));
    }

    // ---------------------------------------------------------------- Regelmäßiges

    private void fixed(LinearLayout page, Store s, YearMonth m, boolean may) {
        List<Thing> all = Budget.running(s.things, m);
        if (all.isEmpty() && !may) return;
        page.addView(Ui.title(a, T.t("Regelmäßig")));
        if (all.isEmpty()) a.life.hint(page, T.t("Miete, Gehalt, Kindergeld oder Kitabeitrag trägst du einmal ein. Danach zählen sie in jedem Monat von selbst mit."));
        for (Thing t : all) {
            long next = Budget.next(t, m);
            int every = Budget.every(t), i = 0;
            while (Budget.EVERY[i] != every) i++;
            String below = T.t(Budget.RHYTHM[i]) + ", " + (Budget.end(t) == Long.MAX_VALUE ? T.t("nächstes Mal {0}", LifePage.date(next)) : T.t("bis {0}", LifePage.date(Budget.end(t))));
            a.life.line(page, name(t), below, (t.state == Budget.IN ? "+" : "") + euro(t.count), !may ? null : () -> fixed(t, copy(t)));
        }
        if (may) page.addView(Ui.button(a, T.t("Regelmäßiges eintragen"), false, v -> fixed(null, draft(Thing.FIXED, Budget.OUT))), Ui.full(a, 8));
    }

    /** x hält die Angaben des Formulars, damit nach einer falschen Eingabe nichts verloren geht. */
    private void fixed(Thing old, Thing x) {
        LinearLayout box = a.life.form(), kinds = Ui.column(a);
        box.addView(Ui.choice(a, new String[] {T.t("Ausgabe"), T.t("Einnahme")}, x.state, i -> {
            x.state = i;
            kinds.setVisibility(i == Budget.OUT ? View.VISIBLE : View.GONE);
        }));
        EditText money = a.life.number(T.t("Betrag, zum Beispiel 2,50"), plain(x.count)), what = a.field(T.t("Wofür? Zum Beispiel Miete"), T.t(x.title));
        box.addView(money, Ui.full(a, 10));
        box.addView(what, Ui.full(a, 8));
        int now = 0;
        while (Budget.EVERY[now] != Budget.every(x)) now++;
        box.addView(Ui.text(a, T.t("Wie oft?"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.grid(a, T.all(Budget.RHYTHM), now, i -> x.value = Budget.EVERY[i]), Ui.full(a, 6));
        box.addView(day(x, T.t("Zum ersten Mal: {0}", LifePage.date(x.at)), true), Ui.full(a, 10));
        pick(kinds, x);
        kinds.setVisibility(x.state == Budget.OUT ? View.VISIBLE : View.GONE);
        box.addView(kinds);
        YearMonth m = month();
        a.life.show(old == null ? T.t("Regelmäßiges eintragen") : T.t("Eintrag ändern"), box, () -> {
            if (!read(x, money, what, old)) {
                fixed(old, x);
                return;
            }
            if (old == null) add(x);
            else if (Budget.older(old, m) && (x.count != old.count || x.state != old.state || Budget.every(x) != Budget.every(old))) since(old, x, m);
            else change(old, t -> take(t, x));
        }, old == null ? null : () -> stop(old, m));
    }

    /** Ein neuer Betrag soll frühere Monate nur ändern, wenn jemand das möchte. */
    private void since(Thing old, Thing x, YearMonth m) {
        String name = m.atDay(1).format(T.date("LLLL yyyy"));
        new Popup(a).setTitle(T.t("Ab wann gilt die Änderung?")).setMessage(T.t("Frühere Monate können bleiben, wie sie waren."))
                .setPositiveButton(T.t("Ab {0}", name), (d, w) -> {
                    Store s = home();
                    Thing t = Budget.find(s.things, old.id);
                    if (t == null) return;
                    Thing next = a.life.make(Thing.FIXED, "");
                    take(next, x);
                    // Ein geändertes erstes Datum gilt nur, wenn es nicht in der Vergangenheit liegt.
                    next.at = Budget.next(x, m);
                    next.text = t.text;
                    Budget.stop(t, m);
                    next.by = s.me;
                    s.things.add(next);
                    a.changed(s);
                }).setNeutralButton(T.t("Auch rückwirkend"), (d, w) -> change(old, t -> take(t, x))).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void stop(Thing old, YearMonth m) {
        if (!Budget.older(old, m)) {
            drop(old, name(old), "");
            return;
        }
        new Popup(a).setTitle(T.t("{0} löschen?", name(old))).setMessage(T.t("Frühere Monate können bleiben, wie sie waren."))
                .setPositiveButton(T.t("Ab {0} beenden", m.atDay(1).format(T.date("LLLL yyyy"))), (d, w) -> change(old, t -> Budget.stop(t, m)))
                .setNeutralButton(T.t("Überall löschen"), (d, w) -> remove(old)).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    // ---------------------------------------------------------------- Einzelne Beträge

    private void rows(LinearLayout page, Store s, Budget.Month m, boolean may) {
        page.addView(Ui.title(a, T.t("Einträge")));
        if (m.rows.isEmpty()) a.life.hint(page, T.t("In diesem Monat ist noch nichts eingetragen."));
        int n = 0;
        for (Budget.Row r : m.rows) {
            if (n++ >= FIRST && !more) break;
            Thing t = r.thing;
            String id = Budget.category(s.things, t);
            List<String> below = new ArrayList<>();
            below.add(a.life.day(r.day));
            if (r.fixed()) below.add(T.t("Regelmäßig"));
            if (!r.in() && !id.isEmpty()) below.add(T.t(Budget.find(s.things, id).title));
            if (!t.by.isEmpty() && !r.fixed()) below.add(t.by);
            a.life.line(page, name(t), String.join(", ", below), (r.in() ? "+" : "") + euro(t.count), !may ? null : () -> {
                if (r.fixed()) fixed(t, copy(t));
                else cost(t, copy(t));
            });
        }
        if (n > FIRST && !more) page.addView(Ui.button(a, T.t("Weitere anzeigen ({0})", m.rows.size() - FIRST), false, v -> {
            more = true;
            a.render();
        }), Ui.full(a, 12));
    }

    private void cost(Thing old, Thing x) {
        boolean in = x.state == Budget.IN;
        LinearLayout box = a.life.form();
        EditText money = a.life.number(T.t("Betrag, zum Beispiel 2,50"), plain(x.count)), what = a.field(in ? T.t("Von wem oder wofür (optional)") : T.t("Wofür (optional)"), T.t(x.title));
        box.addView(money);
        box.addView(what, Ui.full(a, 8));
        box.addView(day(x, "📅  " + LifePage.date(x.at), false), Ui.full(a, 10));
        if (!in) pick(box, x);
        a.life.show(old != null ? T.t("Eintrag ändern") : in ? T.t("Einnahme eintragen") : T.t("Ausgabe eintragen"), box, () -> {
            if (!read(x, money, what, old)) cost(old, x);
            else if (old == null) add(x);
            else change(old, t -> take(t, x));
        }, old == null ? null : () -> drop(old, name(old), ""));
    }

    // ---------------------------------------------------------------- Bausteine

    private TextView day(Thing x, String text, boolean first) {
        TextView b = Ui.button(a, text, false, null);
        b.setOnClickListener(v -> a.pickDay(x.at, System.currentTimeMillis() + 730 * SleepMath.DAY, d -> {
            x.at = d;
            b.setText(first ? T.t("Zum ersten Mal: {0}", LifePage.date(d)) : "📅  " + LifePage.date(d));
        }, null));
        return b;
    }

    private void pick(LinearLayout box, Thing x) {
        List<Thing> all = Budget.categories(home().things);
        if (all.isEmpty()) return;
        String[] names = new String[all.size() + 1];
        names[0] = T.t("Ohne Kategorie");
        int now = 0;
        for (int i = 0; i < all.size(); i++) {
            names[i + 1] = T.t(all.get(i).title);
            if (all.get(i).id.equals(x.log)) now = i + 1;
        }
        box.addView(Ui.text(a, T.t("Kategorien"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.grid(a, names, now, i -> x.log = i == 0 ? "" : all.get(i - 1).id), Ui.full(a, 6));
    }

    private boolean read(Thing x, EditText money, EditText what, Thing old) {
        String n = LifePage.get(what);
        x.title = old != null && T.t(old.title).equals(n) ? old.title : n;
        int c = Life.money(LifePage.get(money));
        if (c > 0) x.count = x.count < 0 ? -c : c;
        else a.toast(T.t("Bitte einen Betrag wie 2,50 eingeben."));
        if (x.state == Budget.IN) x.log = "";
        return c > 0;
    }

    /** Der Tag für Neues: heute oder der erste des gezeigten Monats. */
    private Thing draft(String kind, int state) {
        Thing t = a.life.make(kind, "");
        t.state = state;
        t.at = shift == 0 ? today() : month().atDay(1).toEpochDay();
        if (kind.equals(Thing.FIXED)) t.value = 1;
        return t;
    }

    private Thing copy(Thing t) {
        Thing x = a.life.make(t.kind, t.title);
        take(x, t);
        x.text = t.text;
        return x;
    }

    private static void take(Thing to, Thing from) {
        to.title = from.title;
        to.count = from.count;
        to.state = from.state;
        to.value = from.value;
        to.log = from.log;
        to.at = from.at;
    }

    private void add(Thing t) {
        Store s = home();
        t.by = s.me;
        s.things.add(t);
        a.changed(s);
    }

    /** Der Abgleich kann den Eintrag seit dem Zeichnen ersetzt haben. */
    private void change(Thing old, Consumer<Thing> what) {
        Store s = home();
        Thing t = Budget.find(s.things, old.id);
        if (t == null) return;
        what.accept(t);
        a.changed(s);
    }

    private void drop(Thing t, String name, String text) {
        Popup p = new Popup(a);
        if (!text.isEmpty()) p.setMessage(text);
        p.setTitle(T.t("{0} löschen?", name)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> remove(t)).show();
    }

    private void remove(Thing t) {
        Store s = home();
        s.things.removeIf(x -> x.id.equals(t.id));
        a.changed(s);
    }
}
