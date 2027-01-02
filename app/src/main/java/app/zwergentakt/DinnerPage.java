package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.text.InputType;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Essensplan für zu Hause, je Familie einer. Zeigt dazu, was es in Kita oder Schule gibt, und bringt Zutaten auf die Einkaufsliste. Der zweite Reiter verwaltet Rezepte. */
final class DinnerPage {
    static final String NAME = "Essensplan";
    static final String[] SLOTS = {"Frühstück", "Mittagessen", "Abendessen", "Zwischendurch"};
    private static final String[] ICONS = {"🥐", "🍽️", "🌙", "🍎"};
    private static final int USUAL = 2;
    private final MainActivity a;
    /** Wochen vor oder nach der laufenden. */
    private int week;
    private boolean recipes;

    DinnerPage(MainActivity a) {
        this.a = a;
    }

    private long now() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    static int slot(Thing t) {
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

    /** Zutaten aus einem Zeitraum, zusammengezählt, ohne was schon offen auf einer Liste steht. */
    static List<String> needed(List<Thing> all, long from, long to) {
        List<String> l = new ArrayList<>();
        for (long d = from; d <= to; d++) for (Thing t : on(all, d)) l.addAll(Life.lines(t.log));
        return Recipe.needed(all, l);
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
        List<String> l = names(now());
        return l.isEmpty() ? null : String.join("\n", l);
    }

    private List<String> names(long day) {
        List<String> l = new ArrayList<>();
        for (Thing t : between(day, day)) l.add(T.t(SLOTS[slot(t)]) + ": " + t.title);
        return l;
    }

    /** Alles aus dem Essensplan aller Familien, was dieses Handy sehen darf. */
    List<Thing> between(long from, long to) {
        return between(from, to, null);
    }

    /** gate = was in eine Datei darf, null = alles zum Ansehen. */
    List<Thing> between(long from, long to, Asks.Gate gate) {
        List<Thing> l = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (s.sees(Rights.DINNER)) for (long d = from; d <= to; d++) if (gate == null || gate.open(f, d)) l.addAll(on(s.things, d));
        }
        return l;
    }

    // ---------------------------------------------------------------- Im Kalender

    private SharedPreferences prefs() {
        return a.getSharedPreferences("dates", Context.MODE_PRIVATE);
    }

    /** Ob „Alle Termine“ das Essen zeigt, je Handy. */
    boolean linked() {
        return prefs().getBoolean("dinner", true) && ParentLock.veil(a, MainActivity.DINNER, "").isEmpty();
    }

    List<String> plan(long day) {
        return names(day);
    }

    /** Öffnet die Woche mit diesem Tag. */
    void show(LocalDate day) {
        recipes = false;
        week = (int) ChronoUnit.WEEKS.between(LocalDate.now(a.zone).with(DayOfWeek.MONDAY), day.with(DayOfWeek.MONDAY));
        a.open(MainActivity.DINNER);
    }

    /** Ein Treffer der Suche öffnet gleich den passenden Teil. */
    void find(Thing t) {
        recipes = t.kind.equals(Thing.RECIPE);
        if (t.kind.equals(Thing.DINNER)) week = (int) ChronoUnit.WEEKS.between(LocalDate.now(a.zone).with(DayOfWeek.MONDAY), LocalDate.ofEpochDay(t.at).with(DayOfWeek.MONDAY));
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> {
            week = 0;
            recipes = false;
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
        page.addView(Ui.choice(a, new String[] {T.t("Woche"), T.t("Rezepte")}, recipes ? 1 : 0, i -> {
            recipes = i == 1;
            a.render();
        }), Ui.full(a, 14));
        if (recipes) {
            recipes(page, s, may);
            return;
        }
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
        if (!needed.isEmpty() && s.can(Thing.SHOP)) page.addView(Ui.button(a, "🛒  " + T.t("Zutaten auf die Einkaufsliste ({0})", needed.size()), true, v -> shop(needed, a.team.list())), Ui.full(a, 14));
        if (s.opens(MainActivity.SHOP)) page.addView(Ui.button(a, Look.mark("Einkaufslisten") + T.t("Einkaufslisten"), false, v -> a.open(MainActivity.SHOP)), Ui.full(a, 8));
        if (!empty) page.addView(Ui.button(a, "🖼️  " + T.t("Woche als Bild versenden"), false, v -> ParentLock.guard(a, ParentLock.DATA, () -> picture(s, monday))), Ui.full(a, 8));
        if (a.team.opens(MainActivity.DATES)) {
            page.addView(Ui.text(a, T.t("In „Alle Termine“ zeigen"), 15, Ui.TEXT), Ui.full(a, 18));
            page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, prefs().getBoolean("dinner", true) ? 0 : 1, i -> prefs().edit().putBoolean("dinner", i == 0).apply()), Ui.full(a, 6));
            page.addView(Ui.button(a, "📅  " + T.t("Kalender öffnen"), false, v -> a.open(MainActivity.DATES)), Ui.full(a, 8));
        }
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
            Thing r = Recipe.of(s.things, t.title);
            a.life.line(page, ICONS[slot(t)] + " " + t.title, String.join("\n", below), r == null ? "" : "📖", may ? () -> meal(s, d, t) : r == null ? null : () -> recipe(s, r));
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
        List<Thing> known = Recipe.all(s.things);
        int own = known.size();
        for (Thing t : known(s.things)) if (Recipe.of(known.subList(0, own), t.title) == null) known.add(t);
        if (old == null && !known.isEmpty()) box.addView(Ui.button(a, T.t("Aus Rezepten und früheren Gerichten wählen"), false, v -> {
            String[] names = new String[known.size()];
            for (int i = 0; i < names.length; i++) names[i] = (i < own ? "📖 " : "") + known.get(i).title;
            new Popup(a).setTitle(T.t("Was soll es geben?")).setItems(names, (x, i) -> {
                name.setText(known.get(i).title);
                // Die Zubereitung bleibt im Rezept, am Tag steht nur die eigene Notiz.
                text.setText(i < own ? "" : known.get(i).text);
                goods.setText(known.get(i).log);
            }).setNegativeButton(T.t("Abbrechen"), null).show();
        }), Ui.full(a, 8));
        AlertDialog[] dialog = {null};
        Thing there = old == null ? null : Recipe.of(s.things, old.title);
        if (there != null) box.addView(Ui.button(a, "📖  " + T.t("Rezept ansehen"), false, v -> {
            dialog[0].dismiss();
            recipe(s, there);
        }), Ui.full(a, 8));
        box.addView(goods, Ui.full(a, 8));
        box.addView(text, Ui.full(a, 8));
        CheckBox save = new CheckBox(a);
        save.setText(T.t("Auch als Rezept speichern"));
        save.setTextColor(Ui.TEXT);
        save.setTextSize(16);
        save.setMinHeight(Ui.dp(a, 48));
        if (there == null) box.addView(save, Ui.full(a, 8));
        dialog[0] = a.life.show(d.format(T.date("EEEE, d. MMMM")), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Store now = a.team.store(s.id);
            String title = LifePage.get(name), note = LifePage.get(text), log = String.join("\n", Life.lines(LifePage.get(goods)));
            if (save.isChecked() && Recipe.of(now.things, title) == null) {
                Thing r = a.life.make(Thing.RECIPE, title);
                r.by = now.me;
                r.log = log;
                now.things.add(r);
            }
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

    /** Was schon im Haus ist, lässt sich abwählen, und die Zutaten können auf jede Liste. */
    private void shop(List<String> needed, String list) {
        if (needed.isEmpty()) {
            a.toast(T.t("Steht schon alles auf der Einkaufsliste"));
            return;
        }
        boolean[] on = new boolean[needed.size()];
        java.util.Arrays.fill(on, true);
        new Popup(a).setTitle(T.t("Was kommt auf die Liste „{0}“?", T.t(list))).setMultiChoiceItems(needed.toArray(new String[0]), on, (d, i, now) -> on[i] = now)
                .setNegativeButton(T.t("Abbrechen"), null).setNeutralButton(T.t("Andere Liste"), (d, w) -> {
                    List<String> lists = a.team.lists(), names = new ArrayList<>();
                    for (String x : lists) names.add(T.t(x));
                    new Popup(a).setTitle(T.t("Andere Liste")).setItems(names.toArray(new String[0]), (x, i) -> shop(needed, lists.get(i))).setNegativeButton(T.t("Abbrechen"), null).show();
                }).setPositiveButton(T.t("Auf die Liste"), (d, w) -> {
                    List<String> l = new ArrayList<>();
                    for (int i = 0; i < on.length; i++) if (on[i]) l.add(needed.get(i));
                    if (l.isEmpty()) return;
                    a.team.goods(l, list);
                    a.toast(T.t("Steht auf der Einkaufsliste"));
                }).show();
    }

    // ---------------------------------------------------------------- Rezepte

    private void recipes(LinearLayout page, Store s, boolean may) {
        List<Thing> all = Recipe.all(s.things);
        if (may) page.addView(Ui.button(a, T.t("Rezept hinzufügen"), true, v -> edit(s, null, null)), Ui.full(a, 14));
        if (may) page.addView(Ui.button(a, "🌐  " + T.t("Aus dem Internet übernehmen"), false, v -> web(s, "", "")), Ui.full(a, 8));
        if (all.isEmpty()) a.life.hint(page, T.t("Noch keine Rezepte. Beim Eintragen in den Essensplan lässt sich ein Gericht auch gleich als Rezept speichern."));
        for (Thing t : all) {
            List<String> below = new ArrayList<>();
            if (t.count > 0) below.add(T.t("Für {0} Personen", t.count));
            if (!t.log.isEmpty()) below.add(T.t("Zutaten: {0}", String.join(", ", Life.lines(t.log))));
            a.life.line(page, "📖 " + t.title, String.join("\n", below), "", () -> recipe(s, t));
        }
        List<Thing> goods = new ArrayList<>(all);
        goods.removeIf(t -> t.log.isEmpty());
        if (goods.size() > 1 && s.can(Thing.SHOP)) page.addView(Ui.button(a, "🛒  " + T.t("Mehrere Rezepte einkaufen"), false, v -> several(s, goods)), Ui.full(a, 14));
        if (may) a.life.hint(page, T.t("Alle in dieser Familie sehen die Rezepte. Gib nur eigene weiter oder solche, die du weitergeben darfst."));
    }

    /** Gleiche Zutaten aus mehreren Rezepten werden zusammengezählt. */
    private void several(Store s, List<Thing> all) {
        String[] names = new String[all.size()];
        boolean[] on = new boolean[names.length];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).title;
        new Popup(a).setTitle(T.t("Welche Rezepte?")).setMultiChoiceItems(names, on, (d, i, now) -> on[i] = now).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
            List<String> l = new ArrayList<>();
            for (int i = 0; i < on.length; i++) if (on[i]) l.addAll(Life.lines(all.get(i).log));
            if (!l.isEmpty()) shop(Recipe.needed(a.team.store(s.id).things, l), a.team.list());
        }).show();
    }

    private void recipe(Store s, Thing t) {
        LinearLayout box = a.life.form();
        int[] n = {t.count};
        TextView goods = Ui.text(a, "", 16, Ui.TEXT), people = Ui.text(a, "", 16, Ui.TEXT);
        Runnable show = () -> {
            people.setText(T.t("Für {0} Personen", n[0]));
            goods.setText("• " + String.join("\n• ", goods(t, n[0])));
        };
        show.run();
        if (t.count > 0) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            people.setGravity(Gravity.CENTER);
            for (int by : new int[] {-1, 1}) {
                TextView b = Ui.button(a, by < 0 ? "−" : "+", false, v -> {
                    n[0] = Math.max(1, Math.min(Recipe.MOST, n[0] + by));
                    show.run();
                });
                b.setContentDescription(by < 0 ? T.t("Eine Person weniger") : T.t("Eine Person mehr"));
                row.addView(b, new LinearLayout.LayoutParams(Ui.dp(a, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
                if (by < 0) row.addView(people, Ui.share(a, 0));
            }
            box.addView(row);
        }
        if (!t.log.isEmpty()) {
            box.addView(Ui.text(a, T.t("Zutaten"), 14, Ui.DIM), Ui.full(a, 10));
            box.addView(goods, Ui.full(a, 4));
        }
        if (!t.text.isEmpty()) {
            box.addView(Ui.text(a, T.t("Zubereitung"), 14, Ui.DIM), Ui.full(a, 14));
            box.addView(Ui.text(a, t.text, 16, Ui.TEXT), Ui.full(a, 4));
        }
        AlertDialog[] d = {null};
        boolean may = s.can(Rights.DINNER);
        if (!t.log.isEmpty() && s.can(Thing.SHOP)) act(box, d, "🛒  " + T.t("Auf die Einkaufsliste"), () -> shop(Recipe.needed(a.team.store(s.id).things, goods(t, n[0])), a.team.list()));
        if (may) act(box, d, "📅  " + T.t("In den Essensplan"), () -> plan(s, t, n[0]));
        act(box, d, "🖼️  " + T.t("Als Bild versenden"), () -> ParentLock.guard(a, ParentLock.DATA, () -> picture(t, n[0])));
        String link = WebRecipe.link(t.text);
        if (!link.isEmpty()) act(box, d, "🌐  " + T.t("Seite mit dem Rezept öffnen"), () -> a.browse(link));
        if (may) act(box, d, "✏️  " + T.t("Ändern"), () -> edit(s, t, null));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(t.title).setView(scroll).setNegativeButton(T.t("Schließen"), null).show();
    }

    private void act(LinearLayout box, AlertDialog[] d, String name, Runnable then) {
        box.addView(Ui.button(a, name, false, v -> {
            d[0].dismiss();
            then.run();
        }), Ui.full(a, 8));
    }

    private static List<String> goods(Thing t, int people) {
        return Recipe.scale(Life.lines(t.log), t.count, people);
    }

    /** Die nächsten zwei Wochen zur Auswahl, danach die Mahlzeit. */
    private void plan(Store s, Thing t, int people) {
        LocalDate today = LocalDate.now(a.zone);
        String[] days = new String[14];
        for (int i = 0; i < days.length; i++) {
            List<String> there = new ArrayList<>();
            for (Thing x : on(s.things, today.toEpochDay() + i)) there.add(x.title);
            days[i] = today.plusDays(i).format(T.date("EEEE, d. MMMM")) + (there.isEmpty() ? "" : " (" + String.join(", ", there) + ")");
        }
        new Popup(a).setTitle(T.t("An welchem Tag?")).setItems(days, (x, i) -> new Popup(a).setTitle(T.t("Zu welcher Mahlzeit?")).setItems(T.all(SLOTS), (y, slot) -> {
            Store now = a.team.store(s.id);
            long day = today.toEpochDay() + i;
            String title = t.title, note = "", log = String.join("\n", goods(t, people));
            for (Thing o : on(now.things, day)) if (slot(o) == slot) {
                title = o.title + ", " + title;
                note = o.text;
                log = join(o.log, log);
            }
            keep(now, day, slot, title, note, log);
            a.changed(now);
            a.toast(T.t("Steht im Essensplan"));
        }).setNegativeButton(T.t("Abbrechen"), null).show()).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Fragt nach Link oder kopiertem Text. Geladen wird erst auf den Knopf, gespeichert erst nach der Durchsicht. */
    void web(Store s, String link, String text) {
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, WebPage.can() ? T.t("Mit dem Link lädt die App einmal diese Seite. Deren Betreiber sieht dabei die IP-Adresse, eure Einträge nicht.") : T.t("Im Browser kann die App fremde Seiten nicht selbst lesen. Markiere auf der Seite die Zutaten, kopiere sie und füge sie hier ein."), 14, Ui.DIM));
        EditText at = a.field(WebPage.can() ? T.t("Link zum Rezept") : T.t("Link zum Rezept (optional)"), link), copied = a.life.lines(WebPage.can() ? T.t("Oder kopierter Text mit den Zutaten") : T.t("Kopierter Text mit den Zutaten"), text);
        box.addView(at, Ui.full(a, 8));
        box.addView(copied, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Übernommen werden Name, Personen und Zutaten. Die Anleitung bleibt auf der Seite, der Link dorthin steht im Rezept."), 14, Ui.DIM), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Rezepte gehören ihren Autorinnen und Autoren. Nutze nur Seiten, deren Bedingungen das erlauben, und gib die Rezepte nur in deiner Familie weiter."), 14, Ui.DIM), Ui.full(a, 8));
        new Popup(a).setTitle(T.t("Aus dem Internet übernehmen")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
            String words = LifePage.get(copied), typed = LifePage.get(at), to = WebRecipe.link(typed.isEmpty() || typed.contains("://") ? typed : "https://" + typed);
            if (!words.isEmpty()) {
                found(s, to, words, WebRecipe.text(words, to));
                return;
            }
            if (to.isEmpty()) return;
            if (!WebPage.can() || !WebRecipe.open(to)) {
                a.toast(WebPage.can() ? T.t("Das ist kein Link zu einer öffentlichen Seite.") : T.t("Füge bitte noch den kopierten Text mit den Zutaten ein."));
                web(s, typed, "");
                return;
            }
            a.toast(T.t("Die Seite wird geladen …"));
            new Thread(() -> {
                WebRecipe r = null;
                try {
                    r = WebRecipe.page(WebPage.load(to), to);
                } catch (java.io.IOException | RuntimeException | StackOverflowError | OutOfMemoryError e) {
                    // Dann bleibt der kopierte Text.
                }
                WebRecipe got = r;
                a.runOnUiThread(() -> {
                    if (!a.isDestroyed()) found(s, to, "", got);
                });
            }).start();
        }).show();
    }

    private void found(Store s, String link, String words, WebRecipe r) {
        if (r == null || r.goods.isEmpty()) {
            a.toast(r == null ? T.t("Die Seite ließ sich nicht laden. Kopiere dort die Zutaten und füge sie hier ein.") : T.t("Darin stehen keine Zutaten, die die App erkennt. Kopiere am besten nur die Zutaten."));
            web(s, link, words);
            return;
        }
        Thing t = a.life.make(Thing.RECIPE, r.name);
        t.count = r.people;
        t.log = String.join("\n", r.goods);
        t.text = r.source();
        edit(s, null, t);
    }

    /** draft = Vorschlag für ein neues Rezept, null = leer. */
    private void edit(Store s, Thing old, Thing draft) {
        Thing from = old == null ? draft : old;
        LinearLayout box = a.life.form();
        if (draft != null) box.addView(Ui.text(a, T.t("Prüfe die Zutaten bitte, bevor du speicherst."), 14, Ui.DIM));
        EditText name = a.field(T.t("Name des Rezepts"), from == null ? "" : from.title), people = a.field(T.t("Für wie viele Personen? (optional)"), from == null || from.count == 0 ? "" : from.count + "");
        people.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText goods = a.life.lines(T.t("Zutaten, je Zeile eine, zum Beispiel 200 g Nudeln"), from == null ? "" : from.log), text = a.life.lines(T.t("Zubereitung (optional)"), from == null ? "" : from.text);
        box.addView(name);
        box.addView(people, Ui.full(a, 8));
        box.addView(goods, Ui.full(a, 8));
        List<String> open = new ArrayList<>();
        for (Thing t : Life.of(s.things, Thing.SHOP)) if (t.state == 0) open.add(t.title);
        if (!open.isEmpty() && s.sees(Rights.SHOP)) box.addView(Ui.button(a, "🛒  " + T.t("Von der Einkaufsliste übernehmen"), false, v -> {
            boolean[] on = new boolean[open.size()];
            new Popup(a).setTitle(T.t("Einkaufslisten")).setMultiChoiceItems(open.toArray(new String[0]), on, (d, i, now) -> on[i] = now).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), (d, w) -> {
                String l = LifePage.get(goods);
                for (int i = 0; i < on.length; i++) if (on[i]) l = join(l, open.get(i));
                goods.setText(l);
            }).show();
        }), Ui.full(a, 8));
        box.addView(Speech.field(a, text, true), Ui.full(a, 8));
        a.life.show(old == null ? T.t("Rezept hinzufügen") : old.title, box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Store now = a.team.store(s.id);
            Thing t = a.life.make(Thing.RECIPE, LifePage.get(name));
            t.by = now.me;
            if (old != null) {
                t.id = old.id;
                t.by = old.by;
            }
            String n = LifePage.get(people);
            t.count = n.matches("\\d{1,4}") ? Math.min(Recipe.MOST, Integer.parseInt(n)) : 0;
            t.log = String.join("\n", Life.lines(LifePage.get(goods)));
            t.text = LifePage.get(text);
            if (old == null) now.things.add(t);
            else Life.put(now, t);
            a.changed(now);
        }, old == null ? null : () -> new Popup(a).setTitle(T.t("{0} löschen?", old.title)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
            Store now = a.team.store(s.id);
            now.things.removeIf(t -> t.id.equals(old.id));
            a.changed(now);
        }).show());
    }

    // ---------------------------------------------------------------- Als Bild

    private void picture(Thing t, int people) {
        List<String[]> parts = new ArrayList<>();
        if (!t.log.isEmpty()) parts.add(new String[] {T.t("Zutaten"), "• " + String.join("\n• ", goods(t, people))});
        if (!t.text.isEmpty()) parts.add(new String[] {T.t("Zubereitung"), t.text});
        send("Zwergentakt-Rezept.png", t.title, t.count > 0 ? T.t("Für {0} Personen", people) : "", parts);
    }

    private void picture(Store s, LocalDate monday) {
        List<String[]> parts = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            List<String> l = new ArrayList<>();
            for (Thing t : on(s.things, monday.toEpochDay() + i)) l.add(T.t(SLOTS[slot(t)]) + ": " + t.title + (t.text.isEmpty() ? "" : " (" + t.text.replace("\n", ", ") + ")"));
            if (!l.isEmpty()) parts.add(new String[] {monday.plusDays(i).format(T.date("EEEE, d. MMMM")), String.join("\n", l)});
        }
        send("Zwergentakt-Essensplan.png", T.t(NAME), T.t("{0} bis {1}", monday.format(T.date("d.M.")), monday.plusDays(6).format(T.date("d.M.yyyy"))), parts);
    }

    private void send(String file, String title, String below, List<String[]> parts) {
        Bitmap b = null;
        try {
            b = Recipe.image(title, below, parts);
            java.io.File f = Media.shared(a, file);
            try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                if (!b.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new java.io.IOException("Bild");
            }
            Files.share(a, f, T.t("Als Bild versenden"));
        } catch (java.io.IOException | OutOfMemoryError | android.content.ActivityNotFoundException e) {
            a.toast(T.t("Das Bild konnte nicht erstellt werden."));
        } finally {
            if (b != null) b.recycle();
        }
    }
}
