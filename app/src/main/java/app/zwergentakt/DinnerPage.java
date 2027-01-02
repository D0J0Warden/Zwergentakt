package app.zwergentakt;

import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Essensplan für zu Hause, je Familie einer. Zeigt dazu, was es in Kita oder Schule gibt, und bringt Zutaten auf die Einkaufsliste. */
final class DinnerPage {
    static final String NAME = "Essensplan";
    static final String[] SLOTS = {"Frühstück", "Mittagessen", "Abendessen", "Zwischendurch"};
    private static final String[] ICONS = {"🥐", "🍽️", "🌙", "🍎"};
    private static final int USUAL = 2;
    private final MainActivity a;
    /** Wochen vor oder nach der laufenden. */
    private int week;

    DinnerPage(MainActivity a) {
        this.a = a;
    }

    private long now() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    private static int slot(Thing t) {
        return Math.max(0, Math.min(SLOTS.length - 1, t.state));
    }

    /** Was es an einem Tag gibt, nach Mahlzeit. */
    static List<Thing> on(List<Thing> all, long day) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : all) if (t.kind.equals(Thing.DINNER) && t.at == day) l.add(t);
        // „Zwischendurch“ steht am Ende.
        l.sort((x, y) -> slot(x) - slot(y));
        return l;
    }

    /** Zutaten aus einem Zeitraum, jede einmal, ohne was schon offen auf einer Liste steht. */
    static List<String> needed(List<Thing> all, long from, long to) {
        Set<String> there = new LinkedHashSet<>();
        for (Thing t : all) if (t.kind.equals(Thing.SHOP) && t.state == 0) there.add(t.title.trim().toLowerCase(Locale.ROOT));
        List<String> out = new ArrayList<>();
        for (long d = from; d <= to; d++) for (Thing t : on(all, d)) for (String x : Life.lines(t.log)) if (there.add(x.trim().toLowerCase(Locale.ROOT))) out.add(x.trim());
        return out;
    }

    /** Frühere Gerichte, das neueste zuerst, jedes einmal. */
    static List<Thing> known(List<Thing> all) {
        List<Thing> l = new ArrayList<>(Life.of(all, Thing.DINNER));
        l.sort((x, y) -> Long.compare(y.at, x.at));
        Map<String, Thing> out = new LinkedHashMap<>();
        for (Thing t : l) {
            Thing x = out.putIfAbsent(t.title.toLowerCase(Locale.ROOT), t);
            // Ohne Zutaten hilft ein älterer Eintrag mit Zutaten mehr.
            if (x != null && x.log.isEmpty() && !t.log.isEmpty()) out.put(t.title.toLowerCase(Locale.ROOT), t);
        }
        return new ArrayList<>(out.values());
    }

    boolean any() {
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (s.sees(Rights.DINNER)) for (Thing t : s.things) if (t.kind.equals(Thing.DINNER)) return true;
        }
        return false;
    }

    /** Für „Heute“, null = nichts geplant. */
    String today() {
        List<String> l = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (s.sees(Rights.DINNER)) for (Thing t : on(s.things, now())) l.add(T.t(SLOTS[slot(t)]) + ": " + t.title);
        }
        return l.isEmpty() ? null : String.join("\n", l);
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> {
            week = 0;
            a.back();
        }));
        a.team.switcher(page);
        Store s = a.team.home();
        if (!s.sees(Rights.DINNER)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        boolean may = s.can(Rights.DINNER);
        a.life.head(page, NAME, T.t("Was es bei euch zu Hause gibt, für alle in dieser Familie. Dazu steht, was es an dem Tag in Kita oder Schule gibt."));
        LocalDate monday = LocalDate.now(a.zone).with(DayOfWeek.MONDAY).plusWeeks(week);
        weeks(page, monday);
        List<Store> kids = a.team.kids();
        kids.removeIf(k -> !k.sees(Rights.MEALS));
        long first = monday.toEpochDay();
        boolean empty = true, before = false;
        for (int i = 0; i < 7; i++) {
            long day = first + i;
            List<Thing> l = on(s.things, day);
            empty &= l.isEmpty();
            before |= !on(s.things, day - 7).isEmpty();
            // Leere Tage, die vorbei sind, stehen nur im Weg.
            if (day < now() && week == 0 && l.isEmpty()) continue;
            day(page, s, monday.plusDays(i), l, kids, may);
        }
        if (may && empty && before) page.addView(Ui.button(a, T.t("Von letzter Woche übernehmen"), false, v -> {
            for (int i = 0; i < 7; i++) for (Thing t : on(s.things, first + i - 7)) keep(s, first + i, slot(t), t.title, t.text, t.log);
            a.changed(s);
        }), Ui.full(a, 12));
        List<String> needed = needed(s.things, Math.max(first, now()), first + 6);
        if (!needed.isEmpty() && s.can(Thing.SHOP)) page.addView(Ui.button(a, "🛒  " + T.t("Zutaten auf die Einkaufsliste ({0})", needed.size()), true, v -> shop(needed)), Ui.full(a, 14));
        if (s.opens(MainActivity.SHOP)) page.addView(Ui.button(a, Look.mark("Einkaufslisten") + T.t("Einkaufslisten"), false, v -> a.open(MainActivity.SHOP)), Ui.full(a, 8));
        if (may) a.life.hint(page, T.t("Ob ein Gericht zu Alter und Allergien passt, entscheidet ihr. Die App prüft das nicht."));
    }

    private void day(LinearLayout page, Store s, LocalDate d, List<Thing> l, List<Store> kids, boolean may) {
        long day = d.toEpochDay();
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String name = d.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, T.locale()) + ", " + d.format(T.date("d. MMMM")) + (day == now() ? " · " + T.t("heute") : "");
        row.addView(Ui.text(a, name, 16, day == now() ? Ui.ACCENT : Ui.TEXT), Ui.share(a, 0));
        if (may) {
            TextView add = Ui.button(a, "+", false, v -> meal(s, d, null));
            add.setContentDescription(T.t("Essen eintragen: {0}", name));
            row.addView(add, new LinearLayout.LayoutParams(Ui.dp(a, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        page.addView(row, Ui.full(a, 14));
        for (Store k : kids) {
            Thing t = SchoolPage.meal(k, day);
            if (t != null) page.addView(Ui.text(a, "🍝 " + T.t("{0} in Kita oder Schule: {1}", Children.name(a, k.id), t.title), 14, Ui.DIM), Ui.full(a, 4));
        }
        for (Thing t : l) {
            List<String> below = new ArrayList<>();
            below.add(T.t(SLOTS[slot(t)]));
            if (!t.text.isEmpty()) below.add(t.text);
            if (!t.log.isEmpty()) below.add(T.t("Zutaten: {0}", String.join(", ", Life.lines(t.log))));
            a.life.line(page, ICONS[slot(t)] + " " + t.title, String.join("\n", below), "", may ? () -> meal(s, d, t) : null);
        }
    }

    private void weeks(LinearLayout page, LocalDate monday) {
        a.flip = Slide.flip(() -> turn(-1), () -> turn(1));
        LinearLayout row = Ui.row(a);
        row.addView(arrow(-1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        TextView title = Ui.text(a, T.t("{0} bis {1}", monday.format(T.date("d.M.")), monday.plusDays(6).format(T.date("d.M.yyyy"))), 17, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        row.addView(title, Ui.share(a, 0));
        row.addView(arrow(1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(row, Ui.full(a, 10));
    }

    private ImageView arrow(int by) {
        return Ui.icon(a, by < 0 ? R.drawable.ic_back : R.drawable.ic_next, by < 0 ? T.t("Eine Woche zurück") : T.t("Eine Woche weiter"), () -> turn(by));
    }

    private void turn(int by) {
        week += by;
        a.render();
    }

    /** Je Tag und Mahlzeit ein Eintrag mit fester Kennung, damit zwei Handys ihn nicht doppelt anlegen. */
    private static void keep(Store s, long day, int slot, String title, String text, String log) {
        Thing t = Life.single(s, Thing.DINNER, day + "-" + slot);
        t.at = day;
        t.state = slot;
        t.title = title;
        t.text = text;
        t.log = log;
        Life.put(s, t);
    }

    private void meal(Store s, LocalDate d, Thing old) {
        long day = d.toEpochDay();
        LinearLayout box = a.life.form();
        int[] slot = {old == null ? USUAL : slot(old)};
        if (old == null) {
            // Die erste Mahlzeit, die an dem Tag noch fehlt, das Abendessen zuerst.
            Set<Integer> full = new LinkedHashSet<>();
            for (Thing t : on(s.things, day)) full.add(slot(t));
            for (int i : new int[] {3, 0, 1, 2}) if (!full.contains(i)) slot[0] = i;
        }
        EditText name = a.field(T.t("Gericht, zum Beispiel Nudeln mit Tomatensoße"), old == null ? "" : old.title), text = a.field(T.t("Notiz (optional), zum Beispiel ohne Nüsse"), old == null ? "" : old.text);
        EditText goods = a.life.lines(T.t("Zutaten (optional), je Zeile eine"), old == null ? "" : old.log);
        box.addView(Ui.grid(a, T.all(SLOTS), slot[0], i -> slot[0] = i));
        box.addView(name, Ui.full(a, 10));
        List<Thing> known = known(s.things);
        if (old == null && !known.isEmpty()) box.addView(Ui.button(a, T.t("Aus früheren Gerichten wählen"), false, v -> {
            String[] names = new String[known.size()];
            for (int i = 0; i < names.length; i++) names[i] = known.get(i).title;
            new Popup(a).setTitle(T.t("Frühere Gerichte")).setItems(names, (x, i) -> {
                name.setText(known.get(i).title);
                text.setText(known.get(i).text);
                goods.setText(known.get(i).log);
            }).setNegativeButton(T.t("Abbrechen"), null).show();
        }), Ui.full(a, 8));
        box.addView(goods, Ui.full(a, 8));
        box.addView(text, Ui.full(a, 8));
        a.life.show(d.format(T.date("EEEE, d. MMMM")), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Store now = a.team.store(s.id);
            String title = LifePage.get(name), note = LifePage.get(text), log = String.join("\n", Life.lines(LifePage.get(goods)));
            for (Thing t : on(now.things, day)) if (slot(t) == slot[0] && (old == null || !t.id.equals(old.id))) {
                // Zwei Gerichte zur selben Mahlzeit stehen zusammen in einem Eintrag.
                title = t.title + ", " + title;
                note = join(t.text, note);
                log = join(t.log, log);
            }
            if (old != null && slot(old) != slot[0]) now.things.removeIf(t -> t.id.equals(old.id));
            keep(now, day, slot[0], title, note, log);
            a.changed(now);
        }, old == null ? null : () -> {
            Store now = a.team.store(s.id);
            now.things.removeIf(t -> t.id.equals(old.id));
            a.changed(now);
        });
    }

    private static String join(String x, String y) {
        return x.isEmpty() ? y : y.isEmpty() ? x : x + "\n" + y;
    }

    /** Was schon im Haus ist, lässt sich abwählen. */
    private void shop(List<String> needed) {
        boolean[] on = new boolean[needed.size()];
        java.util.Arrays.fill(on, true);
        new Popup(a).setTitle(T.t("Was kommt auf die Liste „{0}“?", T.t(a.team.list()))).setMultiChoiceItems(needed.toArray(new String[0]), on, (d, i, now) -> on[i] = now)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Auf die Liste"), (d, w) -> {
                    List<String> l = new ArrayList<>();
                    for (int i = 0; i < on.length; i++) if (on[i]) l.add(needed.get(i));
                    if (l.isEmpty()) return;
                    a.team.goods(l);
                    a.toast(T.t("Steht auf der Einkaufsliste"));
                }).show();
    }
}
