package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Alles unter dem Schlafknopf auf der Seite Heute, dazu das Blättern zu anderen Tagen. */
final class TodayPage {
    private static final int DAYS = 7;
    private static final DateTimeFormatter DATE = T.date("EEEE, d. MMMM");

    private final MainActivity a;
    /** Tage vor oder nach heute. */
    private int offset;
    /** Der gerade gezeigte Tipp, damit er beim Neuzeichnen stehen bleibt. */
    private int tip;
    /** Alle Punkte mit Sternen, alle Hinweise aufgeklappt. */
    private boolean all, hints;

    /** Ein Punkt der Seite. Ohne button ist es eine Anzeige, die show zeichnet. */
    private static final class Entry {
        final String name, text, button;
        final int type;
        final Runnable action, show;

        Entry(String name, String text, String button, int type, Runnable action, Runnable show) {
            this.name = name;
            this.text = text;
            this.button = button;
            this.type = type;
            this.action = action;
            this.show = show;
        }
    }

    TodayPage(MainActivity a) {
        this.a = a;
    }

    void reset() {
        offset = tip = 0;
        all = hints = false;
    }

    // ---------------------------------------------------------------- Blättern

    /** Die Pfeile über dem Bogen. false: ein anderer Tag ist gewählt und schon fertig gezeichnet. */
    boolean arrows(LinearLayout page) {
        ZoneId z = ZoneId.systemDefault();
        LocalDate today = Stats.today(a.store.sleeps, a.store.settings, System.currentTimeMillis(), z), day = today.plusDays(offset);
        LinearLayout row = Ui.row(a);
        row.addView(arrow(-1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        TextView title = Ui.text(a, name(day, today, DATE), 17, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        row.addView(title, Ui.share(a, 0));
        row.addView(arrow(1), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(row, Ui.full(a, 10));
        Slide days = Slide.flip(offset > -DAYS ? () -> move(-1) : null, offset < DAYS ? () -> move(1) : null);
        a.days = days;
        a.daysFrom = a.daysTo = row;
        if (offset == 0) return true;
        if (offset < 0) past(page, day, z);
        else ahead(page, day, z);
        page.addView(Ui.button(a, T.t("Zurück zu jetzt"), true, v -> move(-offset)), Ui.full(a, 16));
        return false;
    }

    /** Der laufende Tag today endet erst mit der Nacht. Nach Mitternacht heißt er deshalb nach ihr, sonst wären heute und gestern vertauscht. */
    static String name(LocalDate day, LocalDate today, DateTimeFormatter format) {
        LocalDate date = LocalDate.now();
        if (day.equals(today) && !today.equals(date)) return T.t("Nacht auf {0}", today.plusDays(1).format(T.date("EEEE, d.M.")));
        long d = day.toEpochDay() - date.toEpochDay();
        return d == 0 ? T.t("Heute, {0}", Ui.day(day)) : d == -1 ? T.t("Gestern, {0}", Ui.day(day)) : d == 1 ? T.t("Morgen, {0}", Ui.day(day)) : day.format(format);
    }

    private ImageView arrow(int by) {
        boolean on = Math.abs(offset + by) <= DAYS;
        ImageView i = Ui.icon(a, by < 0 ? R.drawable.ic_back : R.drawable.ic_next, by < 0 ? T.t("Ein Tag zurück") : T.t("Ein Tag weiter"), () -> move(by));
        i.setEnabled(on);
        i.setAlpha(on ? 1 : 0.25f);
        return i;
    }

    private void move(int by) {
        offset += by;
        a.render();
    }

    /** Der Bogen eines Tages beginnt zur vollen Stunde vor dem üblichen Aufstehen. */
    private ArcView arc(LinearLayout page, LocalDate day, ZoneId z, List<long[]> spans) {
        int from = a.store.settings.morning / 60 * 60;
        long start = SleepMath.at(day, from, z);
        ArcView arc = new ArcView(a);
        arc.day(start, SleepMath.at(day.plusDays(1), from, z) - start, spans);
        page.addView(arc, Ui.full(a, 4));
        a.daysTo = arc;
        return arc;
    }

    private void past(LinearLayout page, LocalDate day, ZoneId z) {
        long now = System.currentTimeMillis();
        SleepMath.Settings s = a.store.settings;
        List<long[]> spans = new ArrayList<>();
        List<SleepMath.Sleep> own = new ArrayList<>();
        for (SleepMath.Sleep x : a.store.sleeps) {
            spans.add(new long[] {x.start, x.end == 0 ? now : x.end});
            if (Stats.dayOf(x.start, s, z).equals(day)) own.add(x);
        }
        ArcView arc = arc(page, day, z, spans);
        Stats.Day d = Stats.days(a.store.sleeps, s, now, z, day, 1).get(0);
        if (own.isEmpty()) arc.show(T.t("Geschlafen"), T.t("Nichts"), T.t("Für diesen Tag ist nichts eingetragen"));
        else arc.show(T.t("Geschlafen"), Ui.span(d.night + d.naps), naps(d.napCount) + (d.nightParts > 0 ? T.t(", Nacht ab {0}", Ui.clock(d.bed)) : T.t(", keine Nacht eingetragen")));
        LinearLayout box = box();
        for (SleepMath.Sleep x : own) {
            boolean night = SleepMath.isNight(x, s, z);
            String span = Ui.span((x.end == 0 ? now : x.end) - x.start), when = x.end == 0 ? T.t("{0} bis jetzt", Ui.since(x.start)) : Ui.range(x.start, x.end);
            // Mit Datum ist die Zeit zu lang für den Platz rechts und steht deshalb unter dem Namen.
            boolean dates = !Instant.ofEpochMilli(x.start).atZone(z).toLocalDate().equals(Instant.ofEpochMilli(x.end == 0 ? now : x.end).atZone(z).toLocalDate());
            LinearLayout row = line(box, night ? "Nacht" : "Schläfchen", night ? T.t("Nachtschlaf") : T.t("Schläfchen"), dates ? when : span, dates ? span : when, night);
            row.setOnClickListener(v -> a.editSleep(x));
        }
        if (!own.isEmpty()) {
            page.addView(box, Ui.full(a, 8));
            a.daysTo = box;
            page.addView(Ui.text(a, T.t("Tippe auf eine Zeile, um sie zu ändern."), 14, Ui.DIM), Ui.full(a, 8));
        }
        page.addView(Ui.button(a, T.t("Schlaf nachtragen"), false, v -> a.open(MainActivity.CATCH_UP)), Ui.full(a, 12));
    }

    private void ahead(LinearLayout page, LocalDate day, ZoneId z) {
        SleepMath.Forecast f = a.store.forecast(day);
        List<long[]> spans = new ArrayList<>();
        // Die Nacht davor ragt links in den Bogen hinein.
        spans.add(new long[] {f.wakeAt - 6 * 60 * SleepMath.MIN, f.wakeAt});
        long sum = 0, bed = 0;
        int count = 0;
        for (SleepMath.Step s : f.plan) {
            spans.add(new long[] {s.at, s.wake});
            sum += s.wake - s.at;
            if (s.night) bed = s.at;
            else count++;
        }
        long ten = 10 * SleepMath.MIN;
        arc(page, day, z, spans).show(T.t("Berechnet, etwa"), Ui.span(Math.round(sum / (double) ten) * ten), naps(count) + (bed == 0 ? "" : T.t(", Nacht ab etwa {0}", Ui.clock(bed))));
        LinearLayout box = box();
        line(box, "Aufwachen", T.t("Aufwachen"), "", T.t("gegen {0}", Ui.clock(f.wakeAt)), false);
        plan(box, f);
        page.addView(box, Ui.full(a, 8));
        a.daysTo = box;
        wish(page);
        page.addView(Ui.text(a, T.t("Gerechnet aus euren letzten zwei Wochen und dem Alter. Je weiter der Tag weg ist, desto ungenauer. Eine Krankheit ist nicht eingerechnet."), 14, Ui.DIM), Ui.full(a, 8));
    }

    private static String naps(int n) {
        return n == 0 ? T.t("Kein Schläfchen") : n == 1 ? T.t("1 Schläfchen") : T.t("{0} Schläfchen", n);
    }

    private LinearLayout box() {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 6), Ui.dp(a, 16), Ui.dp(a, 6));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        return box;
    }

    private LinearLayout line(LinearLayout box, String picture, String name, String below, String time, boolean night) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        Look.lead(row, Look.badge(a, picture, 36));
        text.addView(Ui.text(a, name, 16, night ? Ui.ACCENT : Ui.TEXT));
        if (!below.isEmpty()) text.addView(Ui.text(a, below, 14, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        row.addView(Ui.text(a, time, 16, Ui.TEXT));
        box.addView(row);
        return row;
    }

    private void plan(LinearLayout box, SleepMath.Forecast f) {
        for (SleepMath.Step s : f.plan) {
            line(box, s.night ? "Nacht" : "Schläfchen", s.night ? T.t("Nacht") : T.t("Schläfchen"), T.t("Nach {0} Wachzeit, schläft bis etwa {1}", Ui.span(s.awake), Ui.clock(s.wake)), T.t("{0} bis {1}", Ui.clock(s.from), Ui.clock(s.to)), s.night);
        }
    }

    /** Der Wunsch steht als Info unter dem Ablauf. */
    private void wish(LinearLayout page) {
        SleepMath.Settings s = a.store.settings;
        String t = (s.wish ? T.t("Gewünschte Schlafenszeit: {0}. ", Ui.clockOf(s.bed)) : "") + (s.night > 0 ? T.t("Nachtschlaf etwa {0}. ", Ui.span(s.night * SleepMath.MIN)) : "");
        if (!t.isEmpty()) page.addView(Ui.text(a, T.t("{0}Entscheidend bleibt die Wachzeit.", t), 14, Ui.DIM), Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Heute

    void draw(LinearLayout page, SleepMath.Forecast f) {
        Store store = a.store;
        long now = System.currentTimeMillis();
        // Das Essen steht vor allen Hinweisen, damit es ohne langes Rollen zu sehen ist.
        food(page);
        // Was sofort zählt, steht unabhängig von den Sternen hier.
        String stuck = Sync.blocked(a, store.id);
        if (!stuck.isEmpty()) a.card(T.t("Der Abgleich mit der Familie steht"), stuck, a::family);
        else if (!Sync.silent(a, store.id).isEmpty()) a.card(T.t("Der Abgleich kommt nicht überall an"), T.t("Seit über einem Tag keine Antwort von: {0}. Tippe, um nachzusehen.", Sync.silent(a, store.id)), a::family);
        else if (HomeForm.open(a)) a.card(T.t("Auf den Startbildschirm"), T.t("So öffnest du Zwergentakt wie eine App, auch ohne Internet. Am besten gleich, bevor du etwas einträgst."), () -> HomeForm.show(a));
        else if (AwakeForm.open(a)) a.card(T.t(AwakeForm.NAME), T.t("Dieses Handy bremst Apps, die nicht offen sind. Tippe, damit Erinnerungen und Einträge pünktlich ankommen."), () -> AwakeForm.show(a));
        else if (MobileForm.open(a)) a.card(T.t("Abgleich im Mobilfunk"), T.t("Du bist gerade ohne WLAN unterwegs. Tippe, damit eure Handys sich auch so abgleichen."), () -> MobileForm.show(a));
        Sync.movedCard(a);
        sleepy(now);
        Switches.card(a);
        Updates.card(a);
        if (StartPage.supportOpen(a)) a.card(T.t("Nur eine Unterstützung"), T.t("Alle Werte sind nur Richtwerte, nehmt sie nicht zu ernst. Tippe, um mehr zu lesen."), () -> StartPage.support(a));
        a.running();
        if (store.tracks(Track.SLEEP) && !store.sleeps.isEmpty()) total(page, f, now);

        List<Entry> entries = entries(page, f, now);
        int before = entries.size();
        entries.removeIf(e -> !a.fits(e.name) || LOGS.contains(e.name) && !store.enters(e.name));
        boolean fewer = entries.size() < before;
        a.team.notes(page);
        habits(page);
        a.team.turns(page);
        a.shopping.card(page);
        LinearLayout row = null;
        List<Entry> own = new ArrayList<>();
        for (String name : store.today()) for (Entry e : entries) if (e.name.equals(name)) own.add(e);
        for (Entry e : own) {
            // Beim Entfernen stehen auch die Karten als Kachel da, sonst ließen sie sich nicht wegnehmen.
            if (!a.edit.on() && (e.button == null || e.name.equals("Stillen") && store.nurseStart != 0)) continue;
            boolean left = row == null || row.getChildCount() == 2;
            if (left) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, 8));
            }
            String words = Beta.name(e.button == null ? e.name : e.button);
            if (a.edit.on()) {
                row.addView(a.edit.remove(e.name, words, true), Ui.share(a, left ? 0 : 8));
                continue;
            }
            TextView b = e.type >= 0 ? a.quickButton(Look.mark(e.name) + words, e.type, e.action) : Ui.button(a, Look.mark(e.name) + words, false, v -> e.action.run());
            b.setContentDescription(words);
            b.setMinHeight(Ui.dp(a, 56));
            row.addView(b, Ui.share(a, left ? 0 : 8));
        }
        if (store.can(Rights.TILE)) for (Thing t : Tile.home(store.things)) {
            boolean left = row == null || row.getChildCount() == 2;
            if (left) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, 8));
            }
            row.addView(a.edit.on() ? a.edit.own(t) : a.tiles.button(t), Ui.share(a, left ? 0 : 8));
        }
        a.edit.bar(page, 0);
        if (!a.edit.on()) for (Entry e : own) if (e.show != null) e.show.run();

        if (all) {
            page.addView(Ui.title(a, T.t("Alle Punkte")));
            page.addView(Ui.text(a, T.t("Ein Stern holt den Punkt auf diese Seite, noch ein Tipp nimmt ihn wieder weg."), 14, Ui.DIM));
            for (Entry e : entries) {
                page.addView(Ui.starred(a, e.name, e.text, own.contains(e), () -> star(e.name), e.action), Ui.full(a, 6));
            }
            if (fewer) page.addView(Ui.text(a, T.t("Was nicht zum Alter passt, ist ausgeblendet. Ganz unten im Reiter Orga lässt sich alles einblenden."), 14, Ui.DIM), Ui.full(a, 12));
            page.addView(Ui.text(a, T.t("Alle Zeiten sind Richtwerte und kein medizinischer Rat. Gähnen, Augenreiben oder ins Leere schauen zählen mehr als die Uhr."), 14, Ui.DIM), Ui.full(a, 12));
        }
        if (all) page.addView(Ui.button(a, T.t("Menüs anpassen"), false, v -> a.open(MainActivity.MENUS)), Ui.full(a, 16));
        page.addView(Ui.button(a, all ? T.t("Weniger anzeigen") : T.t("Alle Punkte und Sterne"), false, v -> {
            all = !all;
            a.render();
        }), Ui.full(a, 16));
    }

    /** Ob das Essen als eigene Karte dasteht. Gesperrt bleibt es ein Hinweis ohne Inhalt. */
    private boolean food() {
        return sees(MainActivity.MEALS) && !ParentLock.closed(a, ParentLock.area(MainActivity.MEALS)) && a.school.mealToday() != null;
    }

    /** Das Gericht von heute groß und farbig, darunter klein das von morgen. */
    private void food(LinearLayout page) {
        if (!food()) return;
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        android.graphics.drawable.RippleDrawable box = Ui.box(a, Ui.NOTE, Ui.ROUND);
        ((android.graphics.drawable.GradientDrawable) box.getDrawable(0)).setStroke(Ui.dp(a, 1.5f), Ui.NOTE_TITLE);
        row.setBackground(box);
        Look.lead(row, Look.badge(a, "Speiseplan", 52));
        TextView head = Ui.text(a, T.t("Heute gibt es"), 14, Ui.NOTE_TITLE);
        head.setTypeface(Ui.STRONG);
        text.addView(head);
        TextView dish = Ui.text(a, a.school.mealToday(), 20, Ui.TEXT);
        dish.setTypeface(Ui.STRONG);
        text.addView(dish, Ui.full(a, 2));
        Thing next = SchoolPage.meal(a.store, LocalDate.now(a.zone).toEpochDay() + 1);
        if (next != null) text.addView(Ui.text(a, T.t("Morgen: {0}", next.title), 14, Ui.DIM), Ui.full(a, 6));
        row.addView(text, Ui.share(a, 0));
        row.setOnClickListener(v -> a.open(MainActivity.MEALS));
        page.addView(row, Ui.full(a, 10));
    }

    /** Deutlich mehr Schlaf als sonst: meistens harmlos, aber gut zu wissen, worauf es ankommt. */
    private void sleepy(long now) {
        Store store = a.store;
        android.content.SharedPreferences read = a.getSharedPreferences("phone", android.content.Context.MODE_PRIVATE);
        if (!Edition.medical || !store.tracks(Track.SLEEP) || !store.sees(Rights.SICK) || now - read.getLong("sleepy_" + store.id, 0) < SleepMath.DAY) return;
        long piece = Insights.longest(store.sleeps, store.settings, now, a.zone), more = Insights.more(store.sleeps, now);
        if (piece == 0 && more == 0) return;
        String what = piece > 0 ? T.t("Schon {0} am Stück. Ist dein Kind längst wach, trage das nach.", Ui.span(piece)) : T.t("In den letzten 24 Stunden {0} mehr als an den Tagen davor.", Ui.span(more));
        a.card(T.t(Where.LONG), what + " " + T.t("Tippe, um zu lesen, worauf du achten solltest."), () -> {
            for (Where.Topic t : Where.TOPICS) if (t.name.equals(Where.LONG)) new Popup(a).setTitle(t.emoji + "  " + T.t(t.name))
                    .setMessage(T.t(t.home) + "\n\n" + T.t("Notruf 112 und Notaufnahme") + "\n" + T.t(t.now) + "\n\n" + T.t("Kinderarztpraxis oder 116 117") + "\n" + T.t(t.doctor) + (store.hasBirthDay && store.months() < 3 ? " " + T.t(Where.SMALL) : "") + "\n\n" + T.t("Nur Richtwerte. Hast du ein ungutes Gefühl, hol dir Hilfe."))
                    .setPositiveButton(T.t("Verstanden"), (d, w) -> {
                        read.edit().putLong("sleepy_" + store.id, System.currentTimeMillis()).apply();
                        a.render();
                    }).setNeutralButton(T.t("Infos zu Krankheit und Unfall"), (d, w) -> a.open(MainActivity.WHERE)).show();
        });
    }

    /** Was heute noch abzuhaken ist, ein Tipp genügt. */
    private void habits(LinearLayout page) {
        LinearLayout row = null;
        if (ParentLock.closed(a, ParentLock.FREE)) return;
        for (Thing t : a.life.openHabits()) {
            boolean left = row == null || row.getChildCount() == 2;
            if (left) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, 8));
            }
            // Grün mit hellem Rand, damit Offenes zwischen den blauen Knöpfen auffällt.
            TextView b = Ui.button(a, "○  " + T.t(t.title), false, v -> a.life.toggle(t));
            android.graphics.drawable.RippleDrawable box = Ui.box(a, Ui.TODO, Ui.ROUND);
            ((android.graphics.drawable.GradientDrawable) box.getDrawable(0)).setStroke(Ui.dp(a, 1.5f), Ui.LIGHT_SLEEP);
            b.setBackground(box);
            b.setContentDescription(T.t(t.title) + T.t(", offen"));
            row.addView(b, Ui.share(a, left ? 0 : 8));
        }
    }

    /** Öffnet eine Seite aus dem Reiter Orga. */
    private Entry page(String name, String text, int tab) {
        return new Entry(name, text, name, -1, () -> {
            Often.used(a, name);
            a.open(tab);
        }, null);
    }

    /** Gesamtschlaf der letzten 24 Stunden, ein Tipp zeigt die Empfehlung und die Grundlage der Rechnung. */
    private void total(LinearLayout page, SleepMath.Forecast f, long now) {
        String t = T.t("Gesamtschlaf der letzten 24 Stunden: {0}", Ui.slept(SleepMath.lastDay(a.store.sleeps, now)));
        TextView v = Ui.text(a, t, 15, Ui.DIM);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(Ui.dp(a, 48));
        v.setOnClickListener(x -> new Popup(a).setTitle(T.t("Letzte 24 Stunden")).setMessage(t + ". " + basis(f, a.store.last(), now, ZoneId.systemDefault())).setPositiveButton(T.t("Gut"), null).setNeutralButton(T.t("So wurde gezählt"), (d, i) -> StatsPage.counted(a)).show());
        page.addView(v, Ui.full(a, 4));
    }

    private void star(String name) {
        a.store.ownMenu();
        if (!a.store.home.remove(name)) a.store.show(a.store.home, name);
        a.store.save();
        a.render();
    }

    /** Trägt ohne weitere Angaben ein. */
    private Entry plain(String name, String button, String text, int type) {
        return new Entry(name, text, button, type, () -> a.logged(Quick.plain(a.store, type)), null);
    }

    /** Öffnet das Formular zum Eintragen. */
    private Entry event(String name, String text, int type) {
        return new Entry(name, text, name, -1, () -> a.diary.edit(type, null), null);
    }

    /** Diese Punkte tragen etwas ein. Wer nur ansehen darf, braucht sie nicht. */
    private static final List<String> LOGS = java.util.Arrays.asList("Flasche", "Stillen", "Windel", "Windel nass", "Windel voll", "Essen", "Medikament", "Krankheit", "Gewicht", "Größe", "Mehr eintragen", "Notiz");

    private List<Entry> entries(LinearLayout page, SleepMath.Forecast f, long now) {
        Store store = a.store;
        ZoneId z = ZoneId.systemDefault();
        SleepMath.Sleep last = store.last();
        List<Entry> l = new ArrayList<>();
        Event bottle = Quick.lastBottle(store);
        if (store.simple) {
            String how = T.t("Ein Tipp genügt, lange drücken für Angaben");
            l.add(plain("Flasche", "Trinken", how, Event.BOTTLE));
            l.add(plain("Stillen", "Stillen", how, Event.NURSING));
            l.add(plain("Windel", "Windel", how, Event.DIAPER));
            l.add(plain("Essen", "Essen", how, Event.FOOD));
        } else {
            l.add(new Entry("Flasche", "Mit einem Tipp so viel wie zuletzt", bottle == null ? "Flasche" : T.t("Flasche {0} ml", Event.number(bottle.value)), Event.BOTTLE, () -> {
                if (bottle == null) a.diary.edit(Event.BOTTLE, null);
                else a.logged(Quick.bottle(store));
            }, null));
            boolean right = Quick.nextIsRight(store);
            l.add(new Entry("Stillen", "Stoppuhr für links und rechts", right ? "Stillen rechts" : "Stillen links", Event.NURSING, () -> {
                if (store.nurseStart == 0) Quick.nurse(store, right, System.currentTimeMillis());
                store.save();
                a.render();
                a.tick.run();
            }, null));
            l.add(new Entry("Windel nass", "", "Windel nass", Event.DIAPER, () -> a.logged(Quick.diaper(store, false)), null));
            l.add(new Entry("Windel voll", "", "Windel voll", Event.DIAPER, () -> a.logged(Quick.diaper(store, true)), null));
            l.add(new Entry("Essen", "Was es gab und wie es vertragen wurde", "Essen", Event.FOOD, () -> a.diary.edit(Event.FOOD, null), null));
        }
        l.add(event("Medikament", "Was, wie viel und wann", Event.MEDICINE));
        l.add(event("Krankheit", "Symptome, höchste Temperatur und was geholfen hat", Event.SICK));
        l.add(event("Gewicht", "Mit Kurve im Vergleich zur WHO", Event.WEIGHT));
        l.add(event("Größe", "Mit Kurve im Vergleich zur WHO", Event.HEIGHT));
        l.add(new Entry("Mehr eintragen", "Krankheit, Brei, Medikament und alles andere", "Mehr eintragen", -1, () -> a.diary.menu(), null));
        l.add(new Entry("Weinen", "Was bisher geholfen hat", "Baby weint", -1, () -> a.open(MainActivity.CALM), null));
        l.add(new Entry("Notiz", "Sprachnotiz aufnehmen", "Sprachnotiz", -1, a::speak, null));
        l.add(new Entry("Scannen", "Code auf Packung oder Milchbeutel", "Scannen", -1, () -> a.scan(a.stock::scanned), null));
        boolean plays = Sounds.playing != Sounds.NONE;
        l.add(new Entry("Musik", Synth.NAMES[store.lastSound], plays ? "Musik stoppen" : "Musik", -1, () -> {
            if (Sounds.playing != Sounds.NONE) Sounds.stop();
            else a.playSound(store.lastSound);
        }, null));
        l.add(new Entry("Licht", "Nachtlicht und LED mit Timer", "Licht", -1, () -> a.startActivity(new Intent(a, LightActivity.class)), null));
        l.add(new Entry("Nachtmodus", "Fast schwarz, mit bis zu fünf großen Feldern", "Nachtmodus", -1, () -> a.startActivity(new Intent(a, NightActivity.class)), null));

        l.add(page("Abpumpen", "Mit Stoppuhr", MainActivity.PUMP));
        l.add(page("Töpfchen", "Mit Stickern für jeden Erfolg", MainActivity.POTTY));
        l.add(page("Bildkarten", "Der Ablauf am Morgen und Abend in Bildern", MainActivity.CARDS));
        l.add(page("Sanduhr", "Zeit zum Sehen, für „noch fünf Minuten spielen“", MainActivity.SAND));
        l.add(page("Stundenplan", "Mit Packliste für den nächsten Tag", MainActivity.SCHOOL));
        l.add(page("Aufgaben und Sterne", "Mithelfen und Belohnungen sammeln", MainActivity.CHORES));
        l.add(page("Medienzeit", "Fernsehen, Tablet und Spiele am Tag", MainActivity.MEDIA));
        l.add(page("Hausaufgaben und Arbeiten", "Mit Erinnerung am Tag davor", MainActivity.TASKS));
        l.add(page("Taschengeld", "Bekommen, ausgegeben und was übrig ist", MainActivity.MONEY));
        l.add(page("Hobbys", "Kalender, Erinnerungen und was ihr dafür braucht", MainActivity.HOBBIES));
        l.add(page("Kita", "Mitbringliste, Schließtage und wer abholen darf", MainActivity.DAYCARE));
        l.add(page("Kita und Schule per QR-Code (Beta)", "Ausgewählte Angaben verschlüsselt übergeben und Dokumente bekommen", MainActivity.LINKS));
        l.add(page("Klassenarbeiten und Prüfungen", "Mit Lernplan, Countdown und Noten", MainActivity.EXAMS));
        l.add(page("Speiseplan", "Was es in Kita oder Schule zu essen gibt", MainActivity.MEALS));
        l.add(page("Schulferien", "Ferien eures Bundeslandes, für jedes Kind eigene", MainActivity.HOLIDAYS));
        l.add(page("Elternabende und Fristen", "Elternabende, Zettel, Geld und Anmeldungen im Blick", MainActivity.EVENINGS));
        l.add(page("Familienpinnwand", "Kurze Nachrichten für die ganze Familie", MainActivity.BOARD));
        l.add(page("Aufgabenverteilung", "Wer macht was, auf Wunsch immer abwechselnd", MainActivity.JOBS));
        l.add(page("Alle Termine", "Für Mama, Papa, die Kinder oder alle, mit Übersicht", MainActivity.DATES));
        l.add(page("Vorlieben und Notizen", "Lieblingsessen, Lieblingsfarbe, was tröstet: für Kinder und Familie", MainActivity.ABOUT));
        l.add(page("Einkaufslisten", "Gemeinsam einkaufen, je Geschäft eine Liste", MainActivity.SHOP));
        l.add(page("Essensplan", "Was es zu Hause gibt, mit Zutaten für die Einkaufsliste", MainActivity.DINNER));
        l.add(page("Müllkalender", "Welche Tonne wann dran ist, mit Erinnerung am Abend vorher", MainActivity.BINS));
        l.add(page("Budgetplaner", "Einnahmen, Ausgaben und Grenzen je Kategorie", MainActivity.BUDGET));
        l.add(page("Reise-Packlisten", "Vorschläge nach Alter und Dauer, gemeinsam abhaken", MainActivity.TRIP));
        l.add(page("Abstimmungen", "Gemeinsam entscheiden, zum Beispiel über den Ausflug", MainActivity.POLLS));
        l.add(page("Wörter und Sprüche", "Erste Wörter und lustige Sätze mit Datum", MainActivity.WORDS));
        l.add(page("Termine und U-Untersuchungen", "Mit Erinnerung oder Wecker", MainActivity.CHECKUPS));
        l.add(page("Notfallkarte", "Allergien, Medikamente, Krankenkasse und Kontakte zum Vorzeigen", MainActivity.EMERGENCY));
        l.add(page("Album", "Fotos mit Ereignissen, auch als Fotobuch zum Drucken", MainActivity.ALBUM));

        // Bis zum nächsten Schlaf lässt sich die Stimmung hier antippen; älter geht über das Tagebuch.
        l.add(new Entry("Stimmung", "Vier Gesichter zum Antippen nach dem Aufwachen", null, -1, () -> star("Stimmung"), () -> {
            if (last == null || last.end == 0 || now - last.end >= 4 * 60 * SleepMath.MIN) return;
            page.addView(Ui.title(a, T.t("Stimmung nach dem Aufwachen")));
            page.addView(Ui.moodRow(a, last.mood, m -> {
                last.mood = m;
                store.save();
                a.render();
            }));
        }));
        l.add(new Entry("Hinweise", "Termine, Impfungen, Einkauf und Neues vom anderen Elternteil", null, -1, () -> star("Hinweise"), () -> hints(page, f, now, z)));
        Feeding fed = Feeding.of(store.seenEvents(), store.settings, now, z);
        String drink = fed.last == 0 ? T.t("Noch nichts eingetragen") : a.feeding(fed, now);
        String duty = DutyPage.tonight(store, z);
        l.add(new Entry("Nachtdienst", duty.isEmpty() ? "Planen, wer nachts aufsteht" : duty, null, -1, () -> a.open(MainActivity.DUTY), () -> {
            if (!duty.isEmpty()) a.card(T.t("Nachtdienst"), T.t("{0}, morgen {1}", duty, store.duty.who(Duty.night(now, z) + 1)), () -> a.open(MainActivity.DUTY));
        }));
        l.add(new Entry("Abendritual", Ritual.state(a), null, -1, () -> a.open(MainActivity.RITUAL), () -> {
            // Nur am Abend, sonst wäre es im Weg.
            if (store.tracks(Track.SLEEP) && !f.plan.isEmpty() && f.plan.get(0).night && f.plan.get(0).from - now < 2 * 60 * SleepMath.MIN) a.card(T.t("Abendritual"), Ritual.state(a), () -> a.open(MainActivity.RITUAL));
        }));
        l.add(new Entry("Trinken", drink, null, -1, () -> a.open(MainActivity.DIARY), () -> {
            if (fed.last != 0) a.card(T.t("Trinken"), drink, () -> a.open(MainActivity.DIARY));
        }));
        l.add(new Entry("Ablauf", "Wachzeiten und die nächsten Schlafzeiten", null, -1, () -> star("Ablauf"), () -> {
            if (f.plan.isEmpty()) return;
            page.addView(Ui.title(a, store.asleep() ? T.t("Danach voraussichtlich") : T.t("So geht es voraussichtlich weiter")));
            LinearLayout box = box();
            plan(box, f);
            page.addView(box);
            wish(page);
        }));
        List<Guide.Tip> fit = new ArrayList<>();
        for (Guide.Tip t : Guide.TIPS) if (Guide.fits(t, store.settings, now, z)) fit.add(t);
        if (!fit.isEmpty()) {
            // Jeden Tag beginnt die Reihe mit einem anderen Tipp.
            java.util.Collections.rotate(fit, -(int) (LocalDate.now(z).toEpochDay() % fit.size()));
            l.add(new Entry("Tipp des Tages", fit.get(0).title, null, -1, () -> a.open(MainActivity.TIPS),
                    () -> page.addView(new TipStrip(a, fit, Math.min(tip, fit.size() - 1), i -> tip = i, () -> a.open(MainActivity.TIPS)), Ui.full(a, 10))));
        }
        return l;
    }

    /** Womit gerade gerechnet wird. */
    private String basis(SleepMath.Forecast f, SleepMath.Sleep last, long now, ZoneId z) {
        Store store = a.store;
        int[] need = SleepMath.dailySleep(SleepMath.age(store.settings, now, z));
        if (f.napless) return T.t("Empfohlen sind {0} bis {1} Stunden.", need[0], need[1]) + "\n\n" + T.t("Ohne Schläfchen am Tag rechnet die App nur noch die Nacht, nach der Uhrzeit, zu der dein Kind sonst einschläft.");
        String s = T.t("Empfohlen sind {0} bis {1} Stunden, Schläfchen eingerechnet.\n\nÜbliche Wachzeit in diesem Alter: {2} bis {3}. Gerechnet wird mit {4}{5}", need[0], need[1], Ui.span(f.min * SleepMath.MIN), Ui.span(f.max * SleepMath.MIN), Ui.span(f.typical * SleepMath.MIN), f.samples > 0 ? T.t(", angepasst an {0} eigene Wachzeiten.", f.samples) : T.t(". Nach einigen Einträgen passt sich der Wert an dein Baby an."))
                + "\n\n" + T.t("Die Wachzeit ist nur ein Richtwert, auch nach der Nacht. Die App rechnet mit, wie lange dein Baby zuletzt geschlafen hat und wann sonst Schlafenszeit ist. Achte immer auch auf Zeichen von Müdigkeit.");
        if (!store.asleep()) return s;
        return s + "\n\n" + (f.wakeSamples > 0 ? SleepMath.isNight(last, store.settings, z) ? T.t("Die Aufwachzeit stammt aus {0} eigenen Morgen.", f.wakeSamples) : T.t("Die Aufwachzeit stammt aus {0} eigenen Schläfchen.", f.wakeSamples)
                : T.t("Die Aufwachzeit ist noch ein Richtwert. Ab vier eigenen Einträgen rechnet die App mit euren Zeiten."));
    }

    /** Ob die Rolle dieses Handys zu einer Seite gehört, siehe Rights. */
    private boolean sees(int tab) {
        return a.store.rights == null || a.store.rights.opens(tab);
    }

    private void hint(List<String[]> texts, List<Runnable> actions, String title, String text, int tab) {
        if (sees(tab)) hint(texts, actions, title, ParentLock.veil(a, tab, text), () -> a.open(tab));
    }

    /** Ein Termin als Text und Kennung, lässt sich als gelesen weglegen. */
    private void date(List<String[]> texts, List<Runnable> actions, java.util.Map<Integer, String> read, String title, String[] next, int tab) {
        if (next == null || !sees(tab)) return;
        read.put(texts.size(), next[1]);
        hint(texts, actions, title, next[0], tab);
    }

    /** Ein Hinweis steht direkt da, mehrere sind zu einer Karte zusammengefasst. */
    private void hints(LinearLayout page, SleepMath.Forecast f, long now, ZoneId z) {
        Store store = a.store;
        List<String[]> texts = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        java.util.Map<Integer, String> read = new java.util.HashMap<>();
        Event sick = store.sickNow();
        if (sick != null && store.sees(Rights.SICK)) hint(texts, actions, T.t("Krank, {0}. Tag", sick.days(now, z)), T.t("{0}Tippe, um etwas zu ergänzen oder wenn es wieder gut ist.", sick.detail().isEmpty() ? "" : sick.detail() + ". "), () -> a.diary.edit(Event.SICK, sick));
        boolean sleep = store.tracks(Track.SLEEP);
        if (sleep && f.wakeBy > 0 && f.wakeAt + f.wakeSpread > f.wakeBy - 15 * SleepMath.MIN) {
            hint(texts, actions, T.t("Gewünschte Schlafenszeit {0}", Ui.clockOf(store.settings.bed)), T.t("Dafür wäre Aufwachen bis {0} Uhr günstig. Das ist kein Muss: Schläft dein Baby länger, kommt die Müdigkeit abends einfach später.", Ui.clock(f.wakeBy)), MainActivity.SETTINGS);
        }
        if (StartPage.backupOpen(a, store)) {
            long saved = AutoBackup.saved(a);
            String others = Sync.backups(a, store.id);
            hint(texts, actions, saved > 0 ? T.t("Letzte Sicherung am {0}", java.time.LocalDate.ofEpochDay(saved).format(MorePage.DATE)) : others.isEmpty() ? T.t("Noch keine Sicherung") : T.t("Auf diesem Handy noch keine Sicherung"),
                    others.isEmpty() ? T.t("Eure Einträge liegen nur auf diesem Handy. Tippe, um sie jeden Tag automatisch zu sichern.") : others + " " + T.t("Tippe, um auch dieses Handy jeden Tag automatisch zu sichern."), a.start::askBackup);
        }
        List<Sources.Source> fresh = Sources.news(a);
        if (!fresh.isEmpty()) hint(texts, actions, T.t("Quelle geändert"), T.t("{0}. Tippe für Einzelheiten.", fresh.get(0).name + (fresh.size() == 1 ? "" : T.t(" und {0} weitere", fresh.size() - 1))), MainActivity.SOURCES);
        String other = Sync.versions(a, store.id);
        if (!other.isEmpty()) hint(texts, actions, T.t("Verschiedene App-Versionen"), other, a::family);
        hint(texts, actions, T.t("Neu vom anderen Elternteil"), a.keep.news(), MainActivity.HANDOVER);
        // Darauf wartet jemand, das soll nicht zwischen anderen Hinweisen untergehen.
        if (a.dates.asks.waits()) a.card(T.t("Kalender exportieren"), a.dates.asks.news(), a.dates.asks::tap);
        else hint(texts, actions, T.t("Kalender exportieren"), a.dates.asks.news(), a.dates.asks::tap);
        hint(texts, actions, T.t("Betreuung"), a.hands.news(), MainActivity.CARE);
        if (!a.team.card(MainActivity.BOARD)) hint(texts, actions, T.t("Familienpinnwand"), ParentLock.veil(a, MainActivity.BOARD, a.team.news()), MainActivity.BOARD);
        if (!a.team.card(MainActivity.JOBS)) hint(texts, actions, T.t("Du bist dran"), ParentLock.veil(a, MainActivity.JOBS, a.team.myJobs()), MainActivity.JOBS);
        hint(texts, actions, T.t("Abstimmungen"), ParentLock.veil(a, MainActivity.POLLS, a.team.openVotes()), MainActivity.POLLS);
        hint(texts, actions, T.t("Heute lernen"), a.school.learning(), MainActivity.EXAMS);
        hint(texts, actions, T.t("Schulferien"), a.school.holidaySoon(), MainActivity.HOLIDAYS);
        hint(texts, actions, T.t("Elternabende und Fristen"), a.parents.soon(), MainActivity.EVENINGS);
        if (!food()) hint(texts, actions, T.t("Heute gibt es"), a.school.mealToday(), MainActivity.MEALS);
        hint(texts, actions, T.t("Heute zu Hause"), ParentLock.veil(a, MainActivity.DINNER, a.dinner.today()), MainActivity.DINNER);
        hint(texts, actions, T.t("Müllabfuhr"), ParentLock.veil(a, MainActivity.BINS, a.bins.soon()), MainActivity.BINS);
        hint(texts, actions, T.t(Bins.NEW), a.bins.fresh(), MainActivity.BINS);
        hint(texts, actions, T.t("Reise-Packlisten"), ParentLock.veil(a, MainActivity.TRIP, a.trips.soon()), MainActivity.TRIP);
        hint(texts, actions, T.t("Hausaufgaben und Arbeiten"), a.life.tasksDue(), MainActivity.TASKS);
        hint(texts, actions, T.t("Stundenplan"), a.life.schoolBag(), MainActivity.SCHOOL);
        hint(texts, actions, T.t("Kita"), a.life.daycareSoon(), MainActivity.DAYCARE);
        hint(texts, actions, T.t("Dokument mit Antwort"), a.links.news(), MainActivity.LINKS);
        hint(texts, actions, T.t("Hobbys"), a.hobbies.soon(), MainActivity.HOBBIES);
        hint(texts, actions, T.t("Taschengeld"), a.life.allowanceDue(), MainActivity.MONEY);
        Appointment visit = store.hasBirthDay ? a.more.toTick() : null;
        if (visit != null && sees(MainActivity.CHECKUPS)) hint(texts, actions, T.t("Termin war da"), T.t("{0}. Tippe, um alles abzuhaken.", Visit.label(visit.title)), () -> a.more.askTick(visit));
        date(texts, actions, read, T.t("Geburtstag"), a.dates.cake(), MainActivity.DATES);
        date(texts, actions, read, T.t("Termin der Familie"), a.dates.next(), MainActivity.DATES);
        date(texts, actions, read, T.t("Nächster Termin"), a.more.nextAppointment(), MainActivity.CHECKUPS);
        if (store.sees(Rights.CHECKUPS)) hint(texts, actions, T.t("U-Untersuchung"), a.more.checkupDue(), MainActivity.CHECKUPS);
        Weeks.Task first = store.hasBirthDay ? Weeks.urgent(store.things, LocalDate.ofEpochDay(store.settings.birthDay), LocalDate.now(z)) : null;
        hint(texts, actions, T.t("Die ersten Wochen"), first == null ? null : T.t("{0} bis {1}", T.t(first.name), first.due(LocalDate.ofEpochDay(store.settings.birthDay)).format(MorePage.DATE)), MainActivity.WEEKS);
        hint(texts, actions, T.t("Impfungen"), a.care.vaccineDue(), MainActivity.VACCINES);
        hint(texts, actions, T.t("Muttermilch"), !sees(MainActivity.STOCK) ? null : a.stock.milkDue(), () -> a.stock.show(1));
        hint(texts, actions, T.t("Einkaufen"), !sees(MainActivity.STOCK) ? null : a.stock.shopping(), () -> a.stock.show(2));
        hint(texts, actions, T.t("Bettzeit verschieben"), sleep ? a.care.shiftToday() : null, MainActivity.SHIFT);
        int fewer = Insights.fewerNaps(store.sleeps, store.settings, now, z);
        if (sleep && fewer >= 0) hint(texts, actions, T.t("Weniger Schläfchen?"), T.t("Dein Baby kommt an manchen Tagen schon mit {0} aus, an anderen noch nicht. Das passt zum Alter. Lass es wechseln, wie es kommt, und zieh an kurzen Tagen die Bettzeit etwas vor.", fewer == 0 ? T.t("keinem Schläfchen") : fewer == 1 ? T.t("einem Schläfchen") : T.t("{0} Schläfchen", fewer)), () -> a.open(3));
        // Ohne Bogen ist Platz für alle.
        if (texts.size() < 2 || hints || !sleep) {
            for (int i = 0; i < texts.size(); i++) {
                String key = read.get(i);
                a.card(texts.get(i)[0], texts.get(i)[1], actions.get(i), key == null ? null : () -> a.after.read(key));
            }
            return;
        }
        List<String> names = new ArrayList<>();
        for (String[] t : texts) names.add(t[0]);
        a.card(T.t("{0} Hinweise", texts.size()), String.join(", ", names), () -> {
            hints = true;
            a.render();
        });
    }

    private static void hint(List<String[]> texts, List<Runnable> actions, String name, String text, Runnable action) {
        if (text == null) return;
        texts.add(new String[] {name, text});
        actions.add(action);
    }
}
