package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Pinnwand, Aufgabenverteilung, Einkaufslisten, Abstimmungen und Rollen. Sie gehören zu einer Familie, siehe Homes.
 */
final class TeamPage {
    private static final String[] JOBS = {"Müll rausbringen", "Spülmaschine ausräumen", "Einkaufen", "Wäsche", "Kochen", "Staubsaugen", "Kind hinbringen", "Kind abholen"};
    private static final String[] LISTS = {"Supermarkt", "Drogerie", "Baumarkt"};
    private static final String[] GOODS = {"Milch", "Brot", "Eier", "Obst", "Gemüse", "Feuchttücher", "Waschmittel"};
    /** So viele Zeilen zeigt eine Karte auf „Heute“. */
    private static final int CARD = 4;
    private final MainActivity a;
    /** Gewählte Einkaufsliste. */
    private String shop = LISTS[0];
    /** Familien, gültig bis zum nächsten Speichern. */
    private final Map<Integer, Store> homes = new HashMap<>();
    private int revision = -1;
    /** Für wen gerade abgestimmt wird, leer = der eigene Name. */
    private String voter = "";
    /** Zeigt auch beendete Abstimmungen. */
    private boolean past;

    TeamPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        switcher(page);
        seen(tab);
        if (!home().opens(tab)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        if (tab == MainActivity.JOBS) jobs(page);
        else if (tab == MainActivity.POLLS) polls(page);
        else if (tab == MainActivity.SHOP) shop(page);
        else if (tab == MainActivity.ROLES) roles(page);
        else board(page);
    }

    // ---------------------------------------------------------------- Einträge der ganzen Familie

    /** Die gewählte Familie mit ihren Einträgen, gültig bis zum nächsten Speichern. */
    Store home() {
        return store(Homes.current(a));
    }

    Store store(int id) {
        if (revision != Store.revision) homes.clear();
        revision = Store.revision;
        return homes.computeIfAbsent(id, x -> new Store(a, x));
    }

    private List<Thing> all() {
        return home().things;
    }

    private String me() {
        return home().me;
    }

    private void add(Thing t) {
        Store s = home();
        t.by = s.me;
        s.things.add(t);
        a.changed(s);
    }

    /** Ändert einen Eintrag. Der Abgleich kann ihn seit dem Zeichnen ersetzt haben. */
    private void edit(Thing t, Consumer<Thing> change) {
        Store s = home();
        for (Thing x : s.things) {
            if (!x.id.equals(t.id)) continue;
            change.accept(x);
            a.changed(s);
            return;
        }
    }

    /** Die zuletzt am Symbol gelöschte Nachricht. */
    private Thing gone;
    private int goneHome;
    private long goneAt;

    private void drop(Thing t) {
        Store s = home();
        int n = s.things.size();
        Team.drop(s.things, t.id);
        if (s.things.size() != n) a.changed(s);
    }

    /** Ob wenigstens eine Familie die Seite zeigt. */
    boolean opens(int tab) {
        for (int f : Homes.ids(a)) if (store(f).opens(tab)) return true;
        return false;
    }

    boolean shows(String name) {
        for (int f : Homes.ids(a)) if (store(f).shows(name)) return true;
        return false;
    }

    /** Bei mehreren Familien oben zum Wechseln. */
    void switcher(LinearLayout page) {
        int[] ids = Homes.ids(a);
        if (ids.length < 2) return;
        String[] names = new String[ids.length];
        int now = 0;
        for (int i = 0; i < ids.length; i++) {
            boolean on = ids[i] == Homes.current(a);
            names[i] = Homes.name(a, ids[i]) + (on || waiting(ids[i]) < 0 ? "" : "  🔔");
            if (on) now = i;
        }
        page.addView(Ui.grid(a, names, now, i -> {
            Homes.select(a, ids[i]);
            voter = "";
            a.render();
        }), Ui.full(a, 12));
    }

    private void ask(Thing t, String name) {
        new Popup(a).setTitle(T.t("{0} löschen?", name)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> drop(t)).show();
    }

    private boolean parent() {
        return home().role == Role.PARENT;
    }

    private boolean own(Thing t) {
        return parent() || !me().isEmpty() && t.by.equals(me());
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    /** Alle Personen und Kinder der Familie und wer schon irgendwo eingetragen ist. */
    private List<String> people() {
        Set<String> l = new LinkedHashSet<>();
        if (!me().isEmpty()) l.add(me());
        for (Thing t : Person.all(all())) l.add(t.title);
        for (int id : Homes.kids(a, Homes.current(a))) l.add(Children.name(a, id));
        for (Thing t : all()) {
            if (t.kind.equals(Thing.JOB)) l.addAll(Team.people(t));
            if (t.kind.equals(Thing.DATE)) l.addAll(Dates.people(t));
            if (t.kind.equals(Thing.VOTE)) l.add(t.text);
        }
        l.remove("");
        l.remove(T.t("Anderes Handy"));
        return new ArrayList<>(l);
    }

    private void name(String title, String hint, Consumer<String> done) {
        LinearLayout box = a.life.form();
        EditText e = a.field(hint, "");
        box.addView(e);
        a.life.show(title, box, () -> {
            String s = LifePage.get(e);
            if (!s.isEmpty()) done.accept(s);
        }, null);
    }

    // ---------------------------------------------------------------- Regeln und Melden

    private SharedPreferences prefs() {
        return a.getSharedPreferences("team", Context.MODE_PRIVATE);
    }

    /** Vor dem ersten eigenen Beitrag. Google Play verlangt das für alles, was andere Personen in einer App lesen. */
    void rules(Runnable then) {
        if (prefs().getBoolean("rules", false)) {
            then.run();
            return;
        }
        new Popup(a).setTitle(T.t("Unsere Regeln"))
                .setMessage(T.t("Was du hier schreibst, sehen alle in dieser Familie.\n\nNicht erlaubt sind Beleidigungen, Drohungen, Hass, Gewalt, sexuelle Inhalte und private Angaben über andere.\n\nStört dich ein Beitrag, tippe auf die drei Punkte und dann auf „Melden“. Er ist dann ausgeblendet, bis Eltern entscheiden. Eltern können Beiträge löschen und Personen aus der Familie nehmen.\n\nDie Beiträge liegen nur auf euren Handys und in eurer gemeinsamen Datei. Der Entwickler der App kann sie nicht sehen."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einverstanden"), (d, w) -> {
                    prefs().edit().putBoolean("rules", true).apply();
                    then.run();
                }).show();
    }

    private void report(Thing t) {
        new Popup(a).setTitle(T.t("Beitrag melden?")).setMessage(T.t("Er wird ausgeblendet, bis Eltern entscheiden, ob er bleibt."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Melden"), (d, w) -> edit(t, x -> {
                    x.count = 1;
                    Team.reporter(x, me());
                })).show();
    }

    /** true, wenn der Beitrag gemeldet ist und damit erledigt gezeichnet. */
    private boolean reported(LinearLayout page, Thing t) {
        if (t.count != 1) return false;
        if (!parent()) {
            a.life.hint(page, T.t("Ein Beitrag wurde gemeldet. Eltern schauen ihn sich an."));
            return true;
        }
        a.life.line(page, t.title, (Team.reporter(t).isEmpty() ? T.t("Gemeldet") : T.t("Gemeldet von {0}", Team.reporter(t))) + (t.by.isEmpty() ? "" : "\n" + T.t("Geschrieben von {0}", t.by)), T.t("Entscheiden"),
                () -> new Popup(a).setTitle(T.t("Gemeldeter Beitrag")).setMessage(t.title).setNeutralButton(T.t("Abbrechen"), null)
                        .setNegativeButton(T.t("Behalten"), (d, w) -> edit(t, x -> {
                            x.count = 0;
                            Team.reporter(x, "");
                        })).setPositiveButton(T.t("Löschen"), (d, w) -> drop(t)).show());
        return true;
    }

    // ---------------------------------------------------------------- Pinnwand

    /** Ob die älteren Nachrichten aufgeklappt sind. */
    private boolean aged;

    private void board(LinearLayout page) {
        a.life.head(page, "Familienpinnwand", T.t("Kurze Nachrichten für alle in dieser Familie. Andere Familien sehen sie nicht."));
        if (home().can(Thing.PIN)) {
            LinearLayout row = Ui.row(a);
            row.addView(Ui.button(a, T.t("Nachricht anpinnen"), true, v -> rules(() -> pin(null))), Ui.share(a, 0));
            row.addView(new Mic(a, 52, "Sprachnachricht aufnehmen", () -> rules(this::speak)), Mic.beside(a, 52));
            page.addView(row, Ui.full(a, 14));
        }
        clean();
        undo(page);
        List<Thing> pins = Team.pins(all(), today());
        if (pins.isEmpty()) a.life.hint(page, T.t("Noch nichts angepinnt."));
        long month = Instant.now().atZone(a.zone).minusMonths(1).toInstant().toEpochMilli();
        List<Thing> old = new ArrayList<>(pins);
        // Gemeldetes wartet auf eine Entscheidung und bleibt deshalb sichtbar.
        old.removeIf(t -> t.at >= month || t.count == 1);
        pins.removeAll(old);
        for (Thing t : pins) if (!reported(page, t)) pin(page, t);
        if (!old.isEmpty()) {
            page.addView(Ui.button(a, (aged ? "▾  " : "▸  ") + T.t("Älter als ein Monat ({0})", old.size()), false, v -> {
                aged = !aged;
                a.render();
            }), Ui.full(a, 16));
            if (aged) for (Thing t : old) pin(page, t);
        }
        prefs().edit().putLong("board_" + Homes.current(a), System.currentTimeMillis()).apply();
    }

    /** Der Papierkorb an der Nachricht löscht ohne Rückfrage, dafür lässt es sich kurz zurücknehmen. */
    private void undo(LinearLayout page) {
        if (gone == null || goneHome != Homes.current(a) || android.os.SystemClock.elapsedRealtime() - goneAt > 60_000) return;
        Thing t = gone;
        LinearLayout row = Ui.row(a);
        TextView text = Ui.text(a, T.t("Gelöscht: {0}", t.title), 15, Ui.DIM);
        text.setMaxLines(2);
        row.addView(text, Ui.share(a, 0));
        TextView b = Ui.button(a, T.t("Rückgängig"), false, v -> {
            gone = null;
            Store s = home();
            // Eine neue Kennung, denn die alte gilt auf den anderen Handys schon als gelöscht.
            Thing x = a.life.make(Thing.PIN, t.title);
            x.at = t.at;
            x.by = t.by;
            x.text = t.text;
            x.log = t.log;
            x.state = t.state;
            x.value = t.value;
            x.count = t.count;
            s.things.add(x);
            a.changed(s);
        });
        row.addView(b);
        page.addView(row, Ui.full(a, 12));
    }

    private void pin(LinearLayout page, Thing t) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, t.state == 1 ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
        text.addView(Ui.text(a, (t.state == 1 ? "📌 " : "") + (Team.voice(t) ? "🎙️ " : "") + t.title, 17, Ui.TEXT));
        String when = a.life.day(Instant.ofEpochMilli(t.at).atZone(a.zone).toLocalDate().toEpochDay()) + ", " + Ui.clock(t.at);
        text.addView(Ui.text(a, (t.by.isEmpty() ? "" : t.by + ", ") + when + (t.value > 0 ? ", " + T.t("bis {0}", a.life.day((long) t.value)) : ""), 13, Ui.DIM), Ui.full(a, 4));
        if (Team.voice(t)) {
            java.io.File sound = sound(t);
            if (sound != null) {
                boolean mine = own(t) && t.title.equals(T.t("Sprachnachricht"));
                text.addView(DiaryPage.play(a, sound, t.title.equals(T.t("Sprachnachricht")), mine ? s -> edit(t, x -> x.title = s) : null), Ui.full(a, 8));
            }
        }
        SendForm.offer(a, text, t, Homes.current(a));
        row.addView(text, Ui.share(a, 0));
        if (SendForm.here(home())) row.addView(SendForm.icon(a, () -> SendForm.pin(a, t, Homes.current(a))), SendForm.size(a));
        if (own(t) && home().can(Thing.PIN)) {
            Runnable away = () -> {
                gone = t;
                goneHome = Homes.current(a);
                goneAt = android.os.SystemClock.elapsedRealtime();
                drop(t);
            };
            row.addView(Ui.icon(a, R.drawable.ic_trash, "Löschen", away), SendForm.size(a));
            Slide.row(row, t.state == 1 ? Ui.RAISED : Ui.SURFACE, away, null, false);
        }
        if (home().role != Role.VIEWER) row.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> pinMenu(t)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(row, Ui.full(a, 8));
    }

    /** Der Ton liegt im Eintrag, zum Abspielen braucht es eine Datei. null = nicht lesbar. */
    private java.io.File sound(Thing t) {
        java.io.File f = Media.shared(a, "Pinnwand " + t.id.replaceAll("[^A-Za-z0-9-]", "_") + ".m4a");
        if (Media.has(f)) return f;
        try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
            out.write(java.util.Base64.getDecoder().decode(t.text));
            return f;
        } catch (java.io.IOException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Kommt aus einer anderen Familie auf diesem Handy, siehe SendForm. */
    void receive(int home, Thing t) {
        Store s = store(home);
        int n = 0;
        for (Thing x : Team.pins(s.things, today())) if (Team.voice(x)) n++;
        if (Team.voice(t) && n >= Team.VOICES) {
            a.toast(T.t("Es hängen schon {0} Sprachnachrichten. Lösche zuerst eine alte.", n));
            return;
        }
        t.at = System.currentTimeMillis();
        t.by = s.me;
        s.things.add(t);
        a.changed(s);
        a.toast(T.t("Gesendet: {0}", Homes.name(a, home)));
    }

    /** Eine kurze Aufnahme, die alle in der Familie abspielen können. Sie hängt eine Woche. */
    private void speak() {
        int n = 0;
        for (Thing t : Team.pins(all(), today())) if (Team.voice(t)) n++;
        if (n >= Team.VOICES) {
            a.toast(T.t("Es hängen schon {0} Sprachnachrichten. Lösche zuerst eine alte.", n));
            return;
        }
        int home = Homes.current(a);
        java.io.File f = Media.shared(a, "Aufnahme.m4a");
        f.delete();
        Voice.message(a, f, words -> {
            String text;
            try (java.io.InputStream in = new java.io.FileInputStream(f)) {
                java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int k; (k = in.read(b)) > 0; ) all.write(b, 0, k);
                text = java.util.Base64.getEncoder().encodeToString(all.toByteArray());
            } catch (java.io.IOException e) {
                text = "";
            }
            f.delete();
            if (text.isEmpty()) {
                a.toast(T.t("Die Aufnahme konnte nicht gespeichert werden."));
                return;
            }
            Store s = store(home);
            Thing t = a.life.make(Thing.PIN, words.equals(Voice.NAME) ? T.t("Sprachnachricht") : words);
            t.text = text;
            t.at = System.currentTimeMillis();
            t.value = today() + 7;
            t.by = s.me;
            s.things.add(t);
            a.changed(s);
        });
    }

    private void pinMenu(Thing t) {
        List<String> names = new ArrayList<>();
        List<Runnable> does = new ArrayList<>();
        if (own(t)) {
            names.add(T.t("Ändern"));
            does.add(() -> pin(t));
            names.add(t.state == 1 ? T.t("Nicht mehr oben") : T.t("Oben anheften"));
            does.add(() -> edit(t, x -> x.state = 1 - x.state));
            names.add(T.t("Löschen"));
            does.add(() -> ask(t, T.t("Nachricht")));
        }
        if (!t.by.equals(me())) {
            names.add(T.t("Melden"));
            does.add(() -> report(t));
        }
        new Popup(a).setItems(names.toArray(new String[0]), (d, i) -> does.get(i).run()).show();
    }

    private void pin(Thing old) {
        LinearLayout box = a.life.form();
        EditText text = a.life.lines(T.t("Zum Beispiel: Oma kommt am Samstag"), old == null ? "" : old.title);
        box.addView(Speech.field(a, text, false));
        long[] end = {old == null ? 0 : (long) old.value};
        int[] days = {0, 1, 7, 30};
        int now = end[0] == 0 ? 0 : -1;
        box.addView(Ui.text(a, T.t("Wie lange soll sie hängen?"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(Ui.grid(a, new String[] {T.t("Bleibt"), T.t("Bis morgen"), T.t("1 Woche"), T.t("1 Monat")}, now, i -> end[0] = i == 0 ? 0 : today() + days[i]), Ui.full(a, 6));
        a.life.show(T.t("Nachricht"), box, () -> {
            if (LifePage.get(text).isEmpty()) return;
            if (old != null) {
                edit(old, x -> {
                    x.title = LifePage.get(text);
                    x.value = end[0];
                });
                return;
            }
            Thing t = a.life.make(Thing.PIN, LifePage.get(text));
            t.at = System.currentTimeMillis();
            t.value = end[0];
            add(t);
        }, null);
    }

    /** Löscht, was seine Zeit hinter sich hat. */
    void clean() {
        for (int f : Homes.ids(a)) {
            Store s = store(f);
            List<Thing> l = Team.stale(s.things, today(), a.zone);
            l.removeIf(t -> !s.can(t.kind));
            if (l.isEmpty()) continue;
            for (Thing t : l) Team.drop(s.things, t.id);
            s.save();
        }
    }

    /** Neue Nachrichten von anderen in einer Familie. */
    private List<Thing> unread(int home) {
        Store s = store(home);
        if (s.rights != null && !s.rights.opens(MainActivity.BOARD)) return new ArrayList<>();
        long seen = prefs().getLong("board_" + home, prefs().getLong("board", 0));
        List<Thing> l = Team.pins(s.things, today());
        l.removeIf(t -> t.count != 0 || t.at <= seen || t.by.equals(s.me));
        return l;
    }

    /** Ob „Heute“ dafür eine eigene Karte hat. Sonst steht es bei den Hinweisen. */
    boolean card(int tab) {
        return !ParentLock.closed(a, ParentLock.area(tab)) && a.fits(tab == MainActivity.BOARD ? "Familienpinnwand" : "Aufgabenverteilung");
    }

    /** Neue Nachrichten auf „Heute“ als Notizzettel. */
    void notes(LinearLayout page) {
        if (!card(MainActivity.BOARD)) return;
        LinearLayout note = Ui.column(a);
        int n = 0;
        int f = Homes.current(a);
        for (Thing t : unread(f)) {
            if (++n > CARD) continue;
            TextView text = Ui.text(a, (Team.voice(t) ? "🎙️ " : "") + t.title, 17, Ui.TEXT);
            text.setMaxLines(4);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            note.addView(text, Ui.full(a, n == 1 ? 6 : 12));
            note.addView(Ui.text(a, from(f) + (t.by.isEmpty() ? "" : t.by + ", ") + a.life.day(Instant.ofEpochMilli(t.at).atZone(a.zone).toLocalDate().toEpochDay()) + ", " + Ui.clock(t.at), 13, Ui.DIM), Ui.full(a, 2));
        }
        if (n == 0) return;
        more(note, n);
        LinearLayout head = Ui.row(a);
        TextView title = Ui.text(a, "📌  " + T.t("Familienpinnwand"), 15, Ui.NOTE_TITLE);
        title.setTypeface(Ui.STRONG);
        head.addView(title, Ui.share(a, 0));
        TextView read = Ui.text(a, T.t("Gelesen"), 15, Ui.NOTE_TITLE);
        read.setTypeface(Ui.STRONG);
        read.setGravity(Gravity.CENTER);
        read.setMinHeight(Ui.dp(a, 48));
        read.setPaddingRelative(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
        read.setOnClickListener(v -> {
            prefs().edit().putLong("board_" + f, System.currentTimeMillis()).apply();
            a.render();
        });
        head.addView(read);
        note.addView(head, 0);
        note.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 2), 0, Ui.dp(a, 14));
        // Fast eckig wie ein Zettel, damit er zwischen den runden Karten auffällt.
        note.setBackground(Ui.box(a, Ui.NOTE, 5));
        note.setOnClickListener(v -> a.open(MainActivity.BOARD));
        page.addView(note, Ui.full(a, 8));
    }

    /** Was heute für mich ansteht, auf „Heute“ zum Abhaken. */
    void turns(LinearLayout page) {
        if (!card(MainActivity.JOBS)) return;
        LinearLayout list = Ui.column(a);
        int n = 0;
        int f = Homes.current(a);
        Store s = store(f);
        for (Thing t : turns(s)) {
            if (++n > CARD) continue;
            LinearLayout row = Ui.row(a), text = Ui.column(a);
            row.setMinimumHeight(Ui.dp(a, 48));
            boolean may = s.can(Thing.JOB);
            TextView mark = Ui.text(a, may ? "○" : "•", 24, Ui.LIGHT_SLEEP);
            mark.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(mark, new LinearLayout.LayoutParams(Ui.dp(a, 36), LinearLayout.LayoutParams.WRAP_CONTENT));
            text.addView(Ui.text(a, t.title, 17, Ui.TEXT));
            List<String> turn = Team.turn(t, today());
            String below = from(f) + (turn.size() > 1 ? T.t("Wer Zeit hat: {0}", String.join(", ", turn)) : "");
            if (!below.isEmpty()) text.addView(Ui.text(a, turn.size() > 1 ? below : Homes.name(a, f), 13, Ui.DIM));
            row.addView(text, Ui.share(a, 0));
            row.setContentDescription(t.title + T.t(", offen"));
            row.setOnClickListener(v -> {
                if (may) done(f, t.id);
                else a.open(MainActivity.JOBS);
            });
            list.addView(row);
        }
        if (n == 0) return;
        more(list, n);
        TextView title = Ui.text(a, "🧹  " + T.t("Du bist dran") + " (" + n + ")", 15, Ui.LIGHT_SLEEP);
        title.setTypeface(Ui.STRONG);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(Ui.dp(a, 48));
        list.addView(title, 0);
        list.setPaddingRelative(Ui.dp(a, 14), 0, Ui.dp(a, 12), Ui.dp(a, 8));
        LinearLayout card = Ui.row(a);
        // Der grüne Streifen am Rand unterscheidet die Karte von Einkauf und Pinnwand.
        android.view.View stripe = new android.view.View(a);
        stripe.setBackground(Ui.box(a, Ui.SLEEP, 3));
        card.addView(stripe, new LinearLayout.LayoutParams(Ui.dp(a, 6), LinearLayout.LayoutParams.MATCH_PARENT));
        card.addView(list, Ui.share(a, 0));
        card.setPaddingRelative(Ui.dp(a, 8), Ui.dp(a, 8), 0, Ui.dp(a, 8));
        card.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        card.setOnClickListener(v -> a.open(MainActivity.JOBS));
        page.addView(card, Ui.full(a, 8));
    }

    private void more(LinearLayout box, int n) {
        if (n > CARD) box.addView(Ui.text(a, T.t("Noch {0} weitere", n - CARD), 14, Ui.DIM), Ui.full(a, 8));
    }

    private List<Thing> turns(Store s) {
        List<Thing> l = Life.of(s.things, Thing.JOB);
        l.removeIf(t -> !Life.due(t, today()) || !Team.mine(t, s.me, today()));
        return l;
    }

    private void tick(Store s, Thing job) {
        Done.check(job, s.events, a.store.doneLog, System.currentTimeMillis(), a.zone);
    }

    /** Der Abgleich kann den Eintrag seit dem Zeichnen ersetzt haben. */
    private void done(int home, String id) {
        Store s = store(home);
        for (Thing t : s.things) {
            if (!t.id.equals(id)) continue;
            if (Life.due(t, today())) tick(s, t);
            a.toast(t.title + T.t(", erledigt"));
            a.changed(s);
            return;
        }
    }

    /** Neue Nachrichten von anderen in der gewählten Familie, null = keine. */
    String news() {
        List<String> l = new ArrayList<>();
        int f = Homes.current(a);
        for (Thing t : unread(f)) l.add(from(f) + (t.by.isEmpty() ? "" : t.by + ": ") + t.title);
        return l.isEmpty() ? null : String.join("\n", l.subList(0, Math.min(3, l.size())));
    }

    /** Bei mehreren Familien steht dabei, aus welcher etwas kommt. */
    String from(int home) {
        return Homes.several(a) ? Homes.name(a, home) + ", " : "";
    }

    /** Was andere in einer Familie Neues für mich haben, je Eintrag die Seite dazu. */
    private Map<String, Integer> fresh(int home) {
        Store s = store(home);
        Map<String, Integer> m = new LinkedHashMap<>();
        if (visible(s, MainActivity.BOARD, "Familienpinnwand")) for (Thing t : unread(home)) m.put(t.id, MainActivity.BOARD);
        if (visible(s, MainActivity.JOBS, "Aufgabenverteilung")) for (Thing t : turns(s)) m.put(t.id, MainActivity.JOBS);
        if (visible(s, MainActivity.POLLS, "Abstimmungen")) for (Thing t : Life.of(s.things, Thing.POLL)) if (open(s, t)) m.put(t.id, MainActivity.POLLS);
        if (visible(s, MainActivity.SHOP, Shopping.NAME)) for (Thing t : Life.of(s.things, Thing.SHOP)) if (t.state == 0) m.put(t.id, MainActivity.SHOP);
        for (Thing t : s.things) if (t.by.equals(s.me)) m.remove(t.id);
        return m;
    }

    private boolean visible(Store s, int tab, String name) {
        return s.opens(tab) && !ParentLock.closed(a, ParentLock.area(tab)) && a.fits(name);
    }

    /** Was auf der Seite steht, ist gesehen. „Heute“ (0) zeigt alles aus der gewählten Familie. */
    private void seen(int tab) {
        int f = Homes.current(a);
        Set<String> before = prefs().getStringSet("seen_" + f, new HashSet<>()), now = new HashSet<>();
        for (Map.Entry<String, Integer> e : fresh(f).entrySet()) if (tab == 0 || e.getValue() == tab || before.contains(e.getKey())) now.add(e.getKey());
        if (!now.equals(before)) prefs().edit().putStringSet("seen_" + f, now).apply();
    }

    /** Die Seite mit dem ersten Neuen, das hier noch nicht zu sehen war, -1 = nichts. */
    private int waiting(int home) {
        Set<String> seen = prefs().getStringSet("seen_" + home, new HashSet<>());
        for (Map.Entry<String, Integer> e : fresh(home).entrySet()) if (!seen.contains(e.getKey())) return e.getValue();
        return -1;
    }

    /** Die kleine Glocke auf „Heute“: In einer anderen Familie gibt es Neues. null = keine Glocke. */
    ImageView bell() {
        seen(0);
        List<Integer> homes = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            if (f == Homes.current(a) || waiting(f) < 0) continue;
            homes.add(f);
            names.add(Homes.name(a, f));
        }
        if (homes.isEmpty()) return null;
        String title = T.t("Neues in: {0}", String.join(", ", names));
        ImageView i = Ui.icon(a, R.drawable.ic_bell, "Familie", () -> {
            if (homes.size() == 1) visit(homes.get(0));
            else new Popup(a).setTitle(title).setItems(names.toArray(new String[0]), (d, n) -> visit(homes.get(n))).show();
        });
        i.setContentDescription(title);
        i.setImageTintList(android.content.res.ColorStateList.valueOf(Homes.color(a, homes.get(0))));
        i.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        return i;
    }

    private void visit(int home) {
        int tab = waiting(home);
        Homes.select(a, home);
        a.open(tab < 0 ? MainActivity.BOARD : tab);
    }

    private boolean open(Store s, Thing poll) {
        return !s.me.isEmpty() && s.can(Thing.VOTE) && poll.count == 0 && !Team.closed(poll, today()) && Team.vote(s.things, poll, s.me) == null;
    }

    // ---------------------------------------------------------------- Aufgabenverteilung

    private void jobs(LinearLayout page) {
        a.life.head(page, "Aufgabenverteilung", T.t("Wer macht was? Im Wechsel, an festen Tagen oder einfach, wer aus der Liste Zeit hat."));
        List<Thing> list = Life.of(all(), Thing.JOB), now = new ArrayList<>(), later = new ArrayList<>(), done = new ArrayList<>();
        for (Thing t : list) (Life.ticked(t, today()) ? done : Life.due(t, today()) ? now : later).add(t);
        jobs(page, T.t("Heute dran"), now);
        jobs(page, T.t("Später dran"), later);
        jobs(page, T.t("Erledigt"), done);
        if (!home().can(Thing.JOB)) return;
        String[] ideas = T.all(JOBS);
        a.life.suggest(page, ideas, list, s -> job(null, s), () -> job(null, ""));
        a.life.hint(page, T.t("Am Tag selbst erinnert die App um {0} Uhr das Handy der Person, die dran ist. Dafür muss dort derselbe Name eingetragen sein.", Life.EVENING));
        if (me().isEmpty()) page.addView(Ui.button(a, T.t("Deinen Namen eintragen"), false, v -> name(T.t("Dein Name"), T.t("Dein Name, zum Beispiel Mama"), a.families::me)), Ui.full(a, 8));
    }

    private void jobs(LinearLayout page, String title, List<Thing> list) {
        if (list.isEmpty()) return;
        page.addView(Ui.title(a, title));
        for (Thing t : list) {
            String below = who(t) + (t.state == Team.FIXED ? "" : "\n" + a.life.rhythm(t));
            a.life.tick(page, t.title, below, Life.ticked(t, today()), () -> edit(t, x -> tick(home(), x)), !home().can(Thing.JOB) ? null : () -> jobMenu(t));
        }
    }

    /** Wer dran ist. Bei festen Tagen steht darunter die ganze Woche, damit auch die nächsten Tage klar sind. */
    private String who(Thing t) {
        List<String> turn = Team.turn(t, today());
        String now = turn.isEmpty() ? T.t("Wer Zeit hat") : turn.size() == 1 ? "👤 " + turn.get(0) : "👥 " + T.t("Wer Zeit hat: {0}", String.join(", ", turn));
        if (t.state == Team.FIXED) {
            List<String> l = new ArrayList<>();
            if (!turn.isEmpty()) l.add(now);
            for (Map.Entry<String, Integer> e : Team.days(t).entrySet()) {
                List<String> days = new ArrayList<>();
                for (int d = 0; d < 7; d++) if ((e.getValue() >> d & 1) == 1) days.add(LifePage.shortDay(d));
                if (!days.isEmpty()) l.add(e.getKey() + ": " + String.join(", ", days));
            }
            return String.join("\n", l);
        }
        return now;
    }

    private void jobMenu(Thing t) {
        if (!Team.swaps(t)) {
            job(t, t.title);
            return;
        }
        new Popup(a).setTitle(t.title).setItems(new String[] {T.t("Diesmal tauschen"), T.t("Ändern")}, (d, i) -> {
            if (i == 0) edit(t, x -> Team.skip(x, today()));
            else job(t, t.title);
        }).show();
    }

    void job(Thing old, String title) {
        LinearLayout box = a.life.form(), list = Ui.column(a);
        EditText name = a.life.names(box, T.t("Was ist zu tun?"), old, title);
        box.addView(Ui.text(a, T.t("Wer? Ohne Auswahl macht es, wer Zeit hat."), 14, Ui.DIM), Ui.full(a, 12));
        List<String> chosen = new ArrayList<>(old == null ? new ArrayList<>() : Team.people(old)), known = people();
        for (String s : chosen) if (!known.contains(s)) known.add(s);
        int[] mode = {old == null ? Team.TURNS : old.state};
        Map<String, Integer> week = new HashMap<>(old == null ? new HashMap<>() : Team.days(old));
        LinearLayout split = Ui.column(a), fixed = Ui.column(a), often = Ui.column(a);
        Runnable[] show = new Runnable[1], days = new Runnable[1];
        days[0] = () -> {
            // Allein oder ohne Namen gibt es nichts aufzuteilen.
            split.setVisibility(chosen.size() > 1 ? android.view.View.VISIBLE : android.view.View.GONE);
            boolean fix = mode[0] == Team.FIXED && chosen.size() > 1;
            often.setVisibility(fix ? android.view.View.GONE : android.view.View.VISIBLE);
            fixed.removeAllViews();
            if (!fix) return;
            for (String s : chosen) {
                fixed.addView(Ui.text(a, s, 15, Ui.TEXT), Ui.full(a, 10));
                fixed.addView(a.life.week(week.getOrDefault(s, 0), bits -> {
                    week.put(s, bits);
                    days[0].run();
                }), Ui.full(a, 4));
            }
            a.life.hint(fixed, T.t("Tippe bei jeder Person ihre Tage an. Sind an einem Tag mehrere eingetragen, reicht eine davon."));
        };
        show[0] = () -> {
            list.removeAllViews();
            for (String s : known) {
                CheckBox c = check(s, chosen.contains(s));
                c.setOnCheckedChangeListener((v, on) -> {
                    if (on) chosen.add(s);
                    else chosen.remove(s);
                    days[0].run();
                });
                list.addView(c);
            }
        };
        show[0].run();
        box.addView(list);
        box.addView(Ui.button(a, T.t("Weitere Person"), false, v -> name(T.t("Weitere Person"), T.t("Name"), s -> {
            if (!known.contains(s)) known.add(s);
            if (!chosen.contains(s)) chosen.add(s);
            show[0].run();
            days[0].run();
        })), Ui.full(a, 6));
        split.addView(Ui.text(a, T.t("Wie teilt ihr es auf?"), 14, Ui.DIM), Ui.full(a, 12));
        split.addView(Ui.grid(a, new String[] {T.t("Im Wechsel"), T.t("Wer Zeit hat"), T.t("Feste Tage je Person")}, mode[0], i -> {
            mode[0] = i;
            days[0].run();
        }), Ui.full(a, 6));
        box.addView(split);
        box.addView(fixed);
        LifePage.Rhythm rhythm = a.life.new Rhythm(often, old);
        box.addView(often);
        days[0].run();
        a.life.show(T.t("Aufgabe"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Consumer<Thing> fill = t -> {
                rhythm.save(t);
                t.state = chosen.size() > 1 ? mode[0] : Team.TURNS;
                t.text = String.join("\n", chosen);
                if (t.state != Team.FIXED) return;
                Map<String, Integer> l = new java.util.LinkedHashMap<>();
                for (String s : chosen) l.put(s, week.getOrDefault(s, 0));
                Team.fix(t, l);
            };
            if (old == null) {
                for (String s : Life.lines(LifePage.get(name))) {
                    Thing t = a.life.make(Thing.JOB, s);
                    fill.accept(t);
                    add(t);
                }
            } else edit(old, t -> {
                t.title = LifePage.get(name);
                fill.accept(t);
            });
            a.askNotifications();
        }, old == null ? null : () -> ask(old, old.title));
    }

    private CheckBox check(String text, boolean on) {
        CheckBox c = new CheckBox(a);
        c.setText(text);
        c.setTextColor(Ui.TEXT);
        c.setTextSize(16);
        c.setMinHeight(Ui.dp(a, 48));
        c.setChecked(on);
        return c;
    }

    /** Was heute für mich ansteht, null = nichts. */
    String myJobs() {
        List<String> l = new ArrayList<>();
        int f = Homes.current(a);
        for (Thing t : turns(store(f))) l.add(from(f) + t.title);
        return l.isEmpty() ? null : String.join(Homes.several(a) ? "\n" : ", ", l);
    }

    // ---------------------------------------------------------------- Einkaufslisten

    private void shop(LinearLayout page) {
        a.shopping.remember();
        a.life.head(page, "Einkaufslisten", T.t("Eine Liste je Geschäft, für alle in dieser Familie. Im Laden antippen, was im Wagen liegt."));
        clean();
        List<Thing> all = Life.of(all(), Thing.SHOP);
        List<String> names = lists(), shown = new ArrayList<>();
        for (String n : names) {
            int open = 0;
            for (Thing t : all) if (t.log.equals(n) && t.state == 0) open++;
            shown.add(T.t(n) + (open == 0 ? "" : " (" + open + ")"));
        }
        shown.add(T.t("Neue Liste"));
        page.addView(Ui.grid(a, shown.toArray(new String[0]), names.indexOf(shop), i -> {
            if (i < names.size()) shop = names.get(i);
            else name(T.t("Neue Liste"), T.t("Name der Liste, zum Beispiel Wochenmarkt"), s -> {
                shop = s;
                a.render();
            });
            a.render();
        }), Ui.full(a, 14));
        boolean may = home().can(Thing.SHOP);
        if (may) page.addView(Ui.button(a, T.t("Eintragen"), true, v -> goods(home(), shop)), Ui.full(a, 12));

        if (Team.goods(all, Long.MAX_VALUE).size() > 1) page.addView(Ui.button(a, "🛒  " + T.t("Alle Listen auf einmal"), false, v -> a.shopping.open()), Ui.full(a, 8));

        List<Thing> open = new ArrayList<>(), done = new ArrayList<>();
        for (Thing t : all) if (t.log.equals(shop) && !Team.past(t, today(), a.zone)) (t.state == 0 ? open : done).add(t);
        done.sort((x, y) -> Long.compare(y.at, x.at));
        for (Thing t : open) good(page, t, may);
        if (open.isEmpty()) a.life.hint(page, T.t("Auf dieser Liste steht nichts mehr."));
        if (may) stock(page, all);
        if (!open.isEmpty()) {
            List<String> l = new ArrayList<>();
            for (Thing t : open) l.add("• " + t.title);
            page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> a.share(T.t(shop) + "\n\n" + String.join("\n", l), T.t("Einkaufsliste teilen"))), Ui.full(a, 10));
            page.addView(Ui.button(a, "📤  " + T.t("An andere App geben"), false, v -> give(open)), Ui.full(a, 8));
        }
        if (!done.isEmpty()) {
            page.addView(Ui.title(a, T.t("Gekauft")));
            for (Thing t : done) good(page, t, may);
            if (may) page.addView(Ui.button(a, T.t("Einkauf abschließen"), false, v -> bought(shop)), Ui.full(a, 8));
        }
        if (may) a.life.suggest(page, T.all(GOODS), open, this::good, () -> goods(home(), shop));
        history(page, may);
    }

    /** Für andere Einkaufs-Apps: nur die Sachen, je Zeile eine. Mit Überschrift oder Punkten davor landete beides dort als Ware. */
    private void give(List<Thing> open) {
        List<String> l = new ArrayList<>();
        for (Thing t : open) l.add(t.title.replace('\n', ' ').trim());
        String text = String.join("\n", l);
        new Popup(a).setTitle(T.t("An andere App geben")).setMessage(T.t("Jede Sache steht in einer eigenen Zeile, ohne Überschrift. „Teilen“ zeigt die Apps auf deinem Handy, die Text annehmen. Fehlt eine, wähle „Kopieren“ und füge die Liste dort ein."))
                .setNeutralButton(T.t("Abbrechen"), null).setNegativeButton(T.t("Kopieren"), (d, w) -> {
                    a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText(T.t("Einkaufsliste teilen"), text));
                    a.toast(T.t("Liste kopiert"));
                }).setPositiveButton(T.t("Teilen"), (d, w) -> a.share(text, T.t("Einkaufsliste teilen"))).show();
    }

    private void good(LinearLayout page, Thing t, boolean may) {
        a.life.tick(page, t.title, t.state == 1 && !t.text.isEmpty() ? T.t("Abgehakt von {0}", t.text) : "", t.state == 1, () -> edit(t, x -> Team.buy(home().things, x, me(), System.currentTimeMillis())), may ? () -> ask(t, t.title) : null);
        if (may) Slide.row(page.getChildAt(page.getChildCount() - 1), t.state == 1 ? Ui.SURFACE : Ui.RAISED, () -> ask(t, t.title), () -> edit(t, x -> Team.buy(home().things, x, me(), System.currentTimeMillis())), t.state == 1);
    }

    List<Store> kids() {
        List<Store> l = new ArrayList<>();
        for (int id : Homes.kids(a, Homes.current(a))) l.add(id == a.store.id ? a.store : new Store(a, id));
        return l;
    }

    /** Was laut Inventar zur Neige geht, kommt mit einem Tipp auf die Liste. */
    private void stock(LinearLayout page, List<Thing> all) {
        Set<String> low = new LinkedHashSet<>();
        for (Store k : kids()) for (String s : Pantry.missing(k.stock, k.events, System.currentTimeMillis(), a.zone)) low.add(T.t(s));
        for (Thing t : all) if (t.state == 0) low.remove(t.title);
        for (String s : low) a.life.line(page, s, T.t("Wird laut Inventar knapp"), "+", () -> good(s));
    }

    private void good(String title) {
        Thing t = a.life.make(Thing.SHOP, title);
        t.log = shop;
        add(t);
    }

    /** Aus dem Essensplan, ohne was schon offen auf einer Liste steht. */
    void goods(List<String> names, String list) {
        Store s = home();
        for (String x : names) {
            Thing t = a.life.make(Thing.SHOP, x);
            t.log = list;
            t.by = s.me;
            s.things.add(t);
        }
        a.changed(s);
    }

    String list() {
        return shop;
    }

    /** Alle Einkaufslisten dieser Familie, auch leere. */
    List<String> lists() {
        Set<String> l = new LinkedHashSet<>(Arrays.asList(LISTS));
        for (Thing t : Life.of(all(), Thing.SHOP)) l.add(t.log);
        l.add(shop);
        return new ArrayList<>(l);
    }

    void goods(Store to, String list) {
        goods(to, list, "");
    }

    /** Ein Text aus einer Aufnahme oder einer anderen App, schon in Zeilen getrennt. */
    void goods(String text) {
        goods(home(), shop, String.join("\n", Say.things(text, T.lang)));
    }

    private void goods(Store to, String list, String text) {
        LinearLayout box = a.life.form();
        EditText e = a.life.lines(T.t("Je Zeile etwas, zum Beispiel 2 Milch"), text);
        box.addView(Speech.field(a, e, true));
        if (Speech.here(a)) a.life.hint(box, T.t("Sag alles hintereinander, zum Beispiel: 2 Milch, Brot, Butter. Kurze Pausen, „und“ und Mengen trennen die Einträge von selbst."));
        a.life.show(T.t(list), box, () -> {
            Store s = store(to.id);
            for (String x : Life.lines(LifePage.get(e))) {
                Thing t = a.life.make(Thing.SHOP, x);
                t.log = list;
                t.by = s.me;
                s.things.add(t);
            }
            a.changed(s);
        }, null);
    }

    private void bought(String list) {
        Store s = home();
        Team.close(s.things, list);
        a.changed(s);
    }

    /** Abgeschlossene Einkäufe aller Listen dieser Familie. */
    private void history(LinearLayout page, boolean may) {
        List<List<Thing>> trips = Team.trips(all(), today(), a.zone);
        if (trips.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Verlauf")));
        for (List<Thing> l : trips) {
            Set<String> who = new LinkedHashSet<>();
            for (Thing t : l) if (!t.text.isEmpty()) who.add(t.text);
            List<String> lines = new ArrayList<>();
            lines.add(a.life.day(Instant.ofEpochMilli(l.get(0).at).atZone(a.zone).toLocalDate().toEpochDay()) + ", " + Ui.clock(l.get(0).at));
            if (!who.isEmpty()) lines.add(T.t("Abgehakt von {0}", String.join(", ", who)));
            // Waren mehrere dabei, steht der Name hinter jeder Sache.
            for (Thing t : l) lines.add("✓ " + t.title + (who.size() > 1 && !t.text.isEmpty() ? " (" + t.text + ")" : ""));
            a.life.line(page, T.t(l.get(0).log), String.join("\n", lines), "", !may ? null : () -> again(l));
        }
        a.life.hint(page, T.t("Einkäufe bleiben {0} Tage im Verlauf und werden dann gelöscht.", Team.HISTORY));
    }

    /** Aus dem Verlauf zurück auf die Liste oder ganz weg. */
    private void again(List<Thing> trip) {
        String[] names = new String[trip.size()];
        boolean[] on = new boolean[names.length];
        for (int i = 0; i < names.length; i++) names[i] = trip.get(i).title;
        new Popup(a).setTitle(T.t("Was soll wieder auf die Liste?")).setMultiChoiceItems(names, on, (d, i, now) -> on[i] = now)
                .setNegativeButton(T.t("Abbrechen"), null).setNeutralButton(T.t("Löschen"), (d, w) -> {
                    Store s = home();
                    for (Thing t : trip) Team.drop(s.things, t.id);
                    a.changed(s);
                }).setPositiveButton(T.t("Auf die Liste"), (d, w) -> {
                    Store s = home();
                    for (int i = 0; i < on.length; i++) {
                        if (!on[i]) continue;
                        Thing t = a.life.make(Thing.SHOP, names[i]);
                        t.log = trip.get(i).log;
                        t.by = s.me;
                        s.things.add(t);
                    }
                    a.changed(s);
                }).show();
    }

    /** Auf Kinderhandys stimmt nur das Kind selbst ab. */
    private String voter() {
        return voter.isEmpty() || !parent() ? me() : voter;
    }

    private void polls(LinearLayout page) {
        a.life.head(page, "Abstimmungen", T.t("Was essen wir, wohin geht der Ausflug? Jede Person hat eine Stimme und kann sie bis zum Ende ändern."));
        if (home().can(Thing.VOTE)) page.addView(Ui.button(a, T.t("Neue Abstimmung"), true, v -> rules(this::poll)), Ui.full(a, 14));
        List<Thing> all = all(), open = Life.of(all, Thing.POLL), done = new ArrayList<>();
        for (Thing t : open) if (Team.closed(t, today())) done.add(t);
        open.removeAll(done);
        if (!open.isEmpty() && home().can(Thing.VOTE)) voters(page);
        if (open.isEmpty()) a.life.hint(page, T.t("Gerade läuft keine Abstimmung."));
        for (Thing t : open) poll(page, all, t, true);
        if (done.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Beendet")));
        for (Thing t : done.subList(0, past ? done.size() : Math.min(3, done.size()))) poll(page, all, t, false);
        if (!past && done.size() > 3) page.addView(Ui.button(a, T.t("Alle anzeigen"), false, v -> {
            past = true;
            a.render();
        }), Ui.full(a, 8));
    }

    /** Eltern tippen auch für alle, die kein eigenes Handy haben. */
    private void voters(LinearLayout page) {
        if (me().isEmpty() || parent()) {
            LinearLayout row = Ui.row(a);
            row.addView(Ui.text(a, voter().isEmpty() ? T.t("Wer stimmt ab?") : T.t("Es stimmt ab: {0}", voter()), 15, Ui.TEXT), Ui.share(a, 0));
            row.addView(Ui.button(a, voter().isEmpty() ? T.t("Auswählen") : T.t("Wechseln"), false, v -> who(() -> {})));
            page.addView(row, Ui.full(a, 12));
        }
    }

    private void who(Runnable then) {
        List<String> l = parent() ? people() : new ArrayList<>();
        l.add(T.t("Weitere Person"));
        new Popup(a).setTitle(T.t("Wer stimmt ab?")).setItems(l.toArray(new String[0]), (d, i) -> {
            if (i < l.size() - 1) {
                voter = l.get(i);
                a.render();
                then.run();
            } else name(T.t("Wer stimmt ab?"), T.t("Name"), s -> {
                voter = s;
                if (me().isEmpty() && !parent()) a.families.me(s);
                a.render();
                then.run();
            });
        }).show();
    }

    private void poll(LinearLayout page, List<Thing> all, Thing t, boolean open) {
        if (reported(page, t)) return;
        LinearLayout box = Ui.column(a), top = Ui.row(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        top.addView(Ui.head(a, t.title, 18), Ui.share(a, 0));
        if (home().can(Thing.VOTE)) top.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> pollMenu(t, open)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        box.addView(top);
        Map<String, List<String>> result = Team.result(all, t);
        List<String> best = Team.winners(result);
        Thing mine = Team.vote(all, t, voter());
        int votes = 0, i = 0;
        for (List<String> l : result.values()) votes += l.size();
        for (Map.Entry<String, List<String>> e : result.entrySet()) {
            int option = i++;
            List<String> who = e.getValue();
            boolean on = open ? mine != null && mine.state == option : best.contains(e.getKey());
            LinearLayout row = Ui.column(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
            row.setMinimumHeight(Ui.dp(a, 48));
            row.setBackground(Ui.box(a, on ? Ui.ACCENT : Ui.RAISED, Ui.ROUND));
            row.addView(Ui.text(a, (on ? open ? "✓ " : "🏆 " : "") + e.getKey() + (who.isEmpty() ? "" : "  ·  " + who.size()), 16, on ? Ui.ON_ACCENT : Ui.TEXT));
            if (!who.isEmpty()) row.addView(Ui.text(a, String.join(", ", who), 13, on ? Ui.ON_ACCENT : Ui.DIM));
            row.setSelected(on);
            if (open && home().can(Thing.VOTE)) row.setOnClickListener(v -> {
                if (voter().isEmpty()) who(() -> vote(t, option));
                else vote(t, option);
            });
            box.addView(row, Ui.full(a, 8));
        }
        String end = open ? t.at > 0 ? T.t("Läuft bis {0}", a.life.day(t.at)) : T.t("Läuft, bis jemand sie beendet") : votes == 0 ? T.t("Niemand hat abgestimmt.") : best.size() > 1 ? T.t("Gleichstand") : T.t("Gewonnen hat: {0}", best.get(0));
        box.addView(Ui.text(a, (t.by.isEmpty() ? "" : t.by + ". ") + end, 13, Ui.DIM), Ui.full(a, 8));
        page.addView(box, Ui.full(a, 10));
    }

    /** Ein zweiter Tipp nimmt die Stimme zurück. */
    private void vote(Thing poll, int option) {
        String who = voter();
        if (who.isEmpty()) return;
        Store s = home();
        Thing t = Team.vote(s.things, poll, who);
        if (t != null && t.state == option) s.things.remove(t);
        else {
            if (t == null) {
                t = a.life.make(Thing.VOTE, poll.id);
                t.id = Team.voteId(poll, who);
                t.text = who;
                t.by = s.me;
                s.things.add(t);
            }
            t.state = option;
        }
        a.changed(s);
    }

    private void pollMenu(Thing t, boolean open) {
        List<String> names = new ArrayList<>();
        List<Runnable> does = new ArrayList<>();
        if (own(t)) {
            if (open || t.state == 1) {
                names.add(open ? T.t("Jetzt beenden") : T.t("Wieder öffnen"));
                does.add(() -> edit(t, x -> {
                    x.state = open ? 1 : 0;
                    // Ein vergangener letzter Tag würde sie gleich wieder schließen.
                    if (!open && x.at < today()) x.at = 0;
                }));
            }
            names.add(T.t("Löschen"));
            does.add(() -> ask(t, T.t("Abstimmung")));
        }
        if (!t.by.equals(me())) {
            names.add(T.t("Melden"));
            does.add(() -> report(t));
        }
        new Popup(a).setTitle(t.title).setItems(names.toArray(new String[0]), (d, i) -> does.get(i).run()).show();
    }

    private void poll() {
        LinearLayout box = a.life.form();
        EditText title = a.field(T.t("Frage, zum Beispiel: Was essen wir am Sonntag?"), ""), options = a.life.lines(T.t("Je Zeile eine Möglichkeit"), "");
        box.addView(Speech.field(a, title, false));
        box.addView(Speech.field(a, options, true), Ui.full(a, 8));
        if (Speech.here(a)) a.life.hint(box, T.t("Beim Sprechen trennt „oder“ die Möglichkeiten, zum Beispiel: Zoo oder Schwimmbad."));
        box.addView(Ui.button(a, T.t("Ja oder Nein"), false, v -> options.setText(T.t("Ja") + "\n" + T.t("Nein"))), Ui.full(a, 8));
        long[] end = {0};
        int[] days = {0, 1, 3, 7};
        box.addView(Ui.text(a, T.t("Wie lange?"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(Ui.grid(a, new String[] {T.t("Offen"), T.t("Bis morgen"), T.t("3 Tage"), T.t("1 Woche")}, 0, i -> end[0] = i == 0 ? 0 : today() + days[i]), Ui.full(a, 6));
        a.life.show(T.t("Abstimmung"), box, () -> {
            List<String> l = new ArrayList<>(new LinkedHashSet<>(Life.lines(LifePage.get(options))));
            if (LifePage.get(title).isEmpty() || l.size() < 2) {
                a.toast(T.t("Es braucht eine Frage und mindestens zwei Möglichkeiten."));
                return;
            }
            Thing t = a.life.make(Thing.POLL, LifePage.get(title));
            t.text = String.join("\n", l);
            t.at = end[0];
            add(t);
        }, null);
    }

    /** Offene Abstimmungen ohne eigene Stimme, null = keine. */
    String openVotes() {
        List<String> l = new ArrayList<>();
        int f = Homes.current(a);
        for (Thing t : Life.of(store(f).things, Thing.POLL)) if (open(store(f), t)) l.add(from(f) + t.title);
        return l.isEmpty() ? null : String.join("\n", l);
    }

    // ---------------------------------------------------------------- Rollen

    /** Rollen, die sich in dieser Fassung vergeben lassen. Die Google-Play-Fassung richtet sich nur an Erwachsene. */
    private static List<Integer> choices() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Role.NAMES.length; i++) if (i != Role.CHILD || Edition.medical) l.add(i);
        return l;
    }

    private void roles(LinearLayout page) {
        a.life.head(page, "Rollen", T.t("Jede Person hat eine Rolle. Sie bestimmt, was die Person sieht und ändern darf. Eltern sind die Verwalter."));
        boolean may = parent();
        page.addView(Ui.title(a, T.t("Wer hat welche Rolle?")));
        for (Thing t : Person.all(all())) a.life.line(page, t.title.isEmpty() ? T.t("Dieses Handy") : t.title, may ? T.t("Tippe, um die Rolle zu ändern") : "", Role.name(all(), t), !may ? null : () -> a.families.person(Homes.current(a), t));
        if (may) page.addView(Ui.button(a, T.t("Personen verwalten"), false, v -> a.families.open(Homes.current(a))), Ui.full(a, 10));
        if (may) a.life.hint(page, T.t("Eine Rolle wirkt erst, wenn die Person mit einer Einladung auf dem eigenen Handy zur Familie gehört. Wer nur über „Betreuung“ verbunden ist, sieht außerhalb einer Übergabe nichts."));
        page.addView(Ui.title(a, T.t("Was die Rollen sehen und dürfen")));
        a.life.line(page, T.t(Role.NAMES[Role.PARENT]), T.t(Role.TEXTS[Role.PARENT]), "", null);
        for (int r : choices()) {
            if (r == Role.PARENT) continue;
            Thing own = Rights.of(all(), Role.standard(r));
            a.life.line(page, T.t(Role.NAMES[r]), own == null ? T.t(Role.TEXTS[r]) : summary(Rights.read(own.log)), may ? T.t("Anpassen") : "", !may ? null : () -> edit(own, r));
        }
        for (Thing t : own()) a.life.line(page, t.title, summary(Rights.read(t.log)), may ? T.t("Ändern") : "", !may ? null : () -> edit(t, Role.OWN));
        if (may) {
            a.life.hint(page, T.t("Sollen Großeltern zum Beispiel die Einkaufsliste nicht sehen, tippe auf die Rolle und wähle dort „Nicht zeigen“. Für einzelne Personen legst du eine eigene Rolle an."));
            page.addView(Ui.button(a, T.t("Eigene Rolle anlegen"), false, v -> edit(null, Role.OWN)), Ui.full(a, 10));
        }
        a.life.hint(page, T.t("Jedes Handy prüft selbst, ob eine Änderung erlaubt war, auch wenn jemand eine veränderte App benutzt. Das gilt, sobald alle Handys mindestens Version 6.0.32 haben und jede Person ihren eigenen Schlüssel hat. Vorher verhindern die Rollen nur versehentliche Änderungen."));
    }

    /** Selbst angelegte Rollen, ohne angepasste feste. */
    private List<Thing> own() {
        List<Thing> l = Life.of(all(), Thing.RIGHTS);
        for (int r = 0; r < Role.NAMES.length; r++) {
            String fixed = Role.standard(r);
            l.removeIf(t -> t.id.equals(fixed));
        }
        l.sort((x, y) -> x.title.compareToIgnoreCase(y.title));
        return l;
    }

    private static final String[] LEVELS = {"Nicht zeigen", "Ansehen", "Abhaken", "Ändern"};

    /** So viele Kategorien nennt die Übersicht mit Namen, sonst nur ihre Zahl. */
    private static final int NAMED = 5;

    /** Kategorien dieser Fassung, Nummern wie in Rights. */
    private static List<Integer> areas() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Rights.AREAS.size(); i++) if (Edition.has(Rights.AREAS.get(i).name) && (Edition.medical || i != Rights.CHECKUPS)) l.add(i);
        return l;
    }

    /** Je Stufe die Kategorien, etwa „Ändern: Einkaufslisten“. */
    private static String summary(Rights r) {
        List<String> lines = new ArrayList<>();
        List<Integer> areas = areas();
        for (int level = Rights.EDIT; level >= Rights.HIDE; level--) {
            List<String> names = new ArrayList<>();
            for (int i : areas) if (r.levels[i] == level) names.add(T.t(Rights.AREAS.get(i).name));
            if (names.isEmpty()) continue;
            lines.add(T.t(LEVELS[level]) + ": " + (names.size() == areas.size() ? T.t("alle Kategorien") : names.size() <= NAMED ? String.join("; ", names) : T.t("{0} Kategorien", names.size())));
        }
        if (r.plain) lines.add(T.t("Einfache Ansicht mit Kacheln"));
        return String.join("\n", lines);
    }

    /** Eine Zeile je Kategorie, rechts die Stufe. Je Gruppe und für alles lassen sich mehrere auf einmal stellen. */
    private void levels(LinearLayout box, Rights r) {
        List<Runnable> fresh = new ArrayList<>();
        box.addView(Ui.text(a, T.t("Klappe ein Thema auf und stelle jede Kategorie einzeln ein."), 14, Ui.DIM), Ui.full(a, 14));
        List<Integer> areas = areas(), every = new ArrayList<>();
        for (int i = 0; i < Rights.AREAS.size(); i++) every.add(i);
        box.addView(Ui.button(a, T.t("Alle Kategorien auf einmal"), false, v -> several(T.t("Alle Kategorien auf einmal"), r, every, fresh)), Ui.full(a, 10));
        String group = "";
        LinearLayout inside = null;
        for (int i : areas) {
            Rights.Area x = Rights.AREAS.get(i);
            if (!x.group.equals(group)) {
                group = x.group;
                inside = group(box, r, areas, group, fresh);
            }
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(a, 48));
            row.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
            row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            row.addView(Ui.text(a, T.t(x.name), 15, Ui.TEXT), Ui.share(a, 0));
            TextView level = Ui.text(a, "", 15, Ui.DIM);
            row.addView(level, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            Runnable show = () -> {
                level.setText(T.t(LEVELS[r.levels[i]]));
                level.setTextColor(r.levels[i] >= Rights.TICK ? Ui.ACCENT : r.levels[i] == Rights.SEE ? Ui.TEXT : Ui.DIM);
            };
            show.run();
            fresh.add(show);
            row.setOnClickListener(v -> level(T.t(x.name), x.choices, r.levels[i], l -> {
                r.levels[i] = l;
                for (Runnable f : fresh) f.run();
            }));
            inside.addView(row, Ui.full(a, 6));
        }
    }

    /** Eine Gruppe zum Aufklappen, damit nicht alle Kategorien auf einmal dastehen. Darunter steht, was gerade gilt. */
    private LinearLayout group(LinearLayout box, Rights r, List<Integer> areas, String name, List<Runnable> fresh) {
        List<Integer> same = new ArrayList<>(areas), every = new ArrayList<>();
        same.removeIf(k -> !Rights.AREAS.get(k).group.equals(name));
        for (int k = 0; k < Rights.AREAS.size(); k++) if (Rights.AREAS.get(k).group.equals(name)) every.add(k);
        LinearLayout head = Ui.row(a), words = Ui.column(a), inside = Ui.column(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
        head.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        TextView title = Ui.head(a, "", 17), state = Ui.text(a, "", 14, Ui.DIM);
        words.addView(title);
        words.addView(state);
        head.addView(words, Ui.share(a, 0));
        TextView all = Ui.button(a, T.t("Alle"), false, v -> several(T.t(name), r, every, fresh));
        all.setContentDescription(T.t(name) + ": " + T.t("Alle"));
        head.addView(all);
        inside.setVisibility(android.view.View.GONE);
        Runnable show = () -> {
            title.setText((inside.getVisibility() == android.view.View.VISIBLE ? "▾  " : "▸  ") + T.t(name));
            List<String> l = new ArrayList<>();
            for (int level = Rights.EDIT; level >= Rights.HIDE; level--) {
                int n = 0;
                for (int k : same) if (r.levels[k] == level) n++;
                if (n > 0) l.add(T.t(LEVELS[level]) + ": " + n);
            }
            state.setText(String.join(", ", l));
        };
        head.setOnClickListener(v -> {
            inside.setVisibility(inside.getVisibility() == android.view.View.VISIBLE ? android.view.View.GONE : android.view.View.VISIBLE);
            show.run();
        });
        show.run();
        fresh.add(show);
        box.addView(head, Ui.full(a, 10));
        box.addView(inside);
        return inside;
    }

    private void several(String title, Rights r, List<Integer> areas, List<Runnable> fresh) {
        level(title, new int[] {Rights.HIDE, Rights.SEE, Rights.EDIT}, -1, l -> {
            for (int i : areas) r.set(i, l);
            for (Runnable f : fresh) f.run();
        });
    }

    private void level(String title, int[] choices, int now, java.util.function.IntConsumer done) {
        String[] names = new String[choices.length];
        for (int k = 0; k < names.length; k++) names[k] = (choices[k] == now ? "✓ " : "") + T.t(LEVELS[choices[k]]);
        new Popup(a).setTitle(title).setItems(names, (d, k) -> done.accept(choices[k])).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Legt eine eigene Rolle an, ändert sie oder passt eine feste an. t == null legt an. */
    private void edit(Thing t, int role) {
        edit(t, role, t != null ? Rights.read(t.log) : role != Role.OWN ? Rights.standard(role) : new Rights(), "", null);
    }

    /** then bekommt die Kennung nach dem Speichern, called ist der Vorschlag für den Namen. */
    private void edit(Thing t, int role, Rights r, String called, Consumer<String> then) {
        boolean fixed = role != Role.OWN;
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 8), pad, Ui.dp(a, 8));
        android.widget.EditText name = new android.widget.EditText(a);
        name.setHint(T.t("Name der Rolle, zum Beispiel Babysitter"));
        name.setTextSize(16);
        name.setSingleLine();
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setText(t != null ? t.title : called);
        if (!fixed) box.addView(name);
        box.addView(Ui.text(a, T.t("Aussehen"), 15, Ui.TEXT), Ui.full(a, 16));
        box.addView(Ui.choice(a, new String[] {T.t("Alle Seiten"), T.t("Nur Kacheln")}, r.plain ? 1 : 0, k -> r.plain = k == 1), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Angaben zum Kind, Elternabende und Rollen ändern immer nur Eltern.") + " " + T.t("Hat jede Person ihren eigenen Schlüssel, kann das Handy nicht gezeigte Bereiche auch in der Datei nicht lesen. Den Stand zeigt die Seite „Familie“ beim Abgleich."), 13, Ui.DIM), Ui.full(a, 12));
        levels(box, r);
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(fixed ? T.t(Role.NAMES[role]) : t == null ? T.t("Eigene Rolle") : t.title).setView(scroll).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    String s = fixed ? T.t(Role.NAMES[role]) : name.getText().toString().trim();
                    if (s.isEmpty()) {
                        a.toast(T.t("Bitte gib der Rolle einen Namen."));
                        return;
                    }
                    String id = t != null ? t.id : fixed ? Role.standard(role) : java.util.UUID.randomUUID().toString();
                    change(t == null ? null : id, id, x -> {
                        x.title = s;
                        x.log = r.text();
                    });
                    if (then != null) then.accept(id);
                });
        if (t != null && fixed) b.setNeutralButton(T.t("Zurücksetzen"), (d, w) -> change(t.id, "", null));
        else if (t != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> new Popup(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Personen mit dieser Rolle können danach nur noch ansehen, bis du ihnen eine andere gibst."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (e, v) -> change(t.id, "", null)).show());
        b.show();
    }

    /** own == null legt mit der Kennung id an, change == null löscht. */
    private void change(String own, String id, Consumer<Thing> change) {
        Store s = home();
        Thing t = own == null ? a.life.make(Thing.RIGHTS, "") : Rights.of(s.things, own);
        if (t == null) return;
        if (own == null) {
            t.id = id;
            s.things.add(t);
        }
        if (change == null) s.things.remove(t);
        else change.accept(t);
        a.changed(s);
        a.handler.postDelayed(a::syncNow, 300);
    }

    /** Zum Auswählen der Rolle einer Person. */
    interface Picked {
        void set(int role, String own);
    }

    /** name liefert den Namen, wie er gerade im Formular steht. */
    void pick(LinearLayout box, Store s, Thing now, java.util.function.Supplier<String> name, Picked done) {
        LinearLayout inside = Ui.column(a);
        box.addView(inside);
        choose(inside, now, name, done);
    }

    private void choose(LinearLayout box, Thing now, java.util.function.Supplier<String> name, Picked done) {
        box.removeAllViews();
        Store s = home();
        int[] role = {now.state};
        String[] mine = {now.text};
        List<Integer> l = choices();
        List<Thing> own = own();
        String[] names = new String[l.size() + own.size()];
        for (int i = 0; i < names.length; i++) names[i] = i < l.size() ? T.t(Role.NAMES[l.get(i)]) : own.get(i - l.size()).title;
        int at = l.indexOf(now.state);
        for (int i = 0; now.state == Role.OWN && i < own.size(); i++) if (own.get(i).id.equals(now.text)) at = l.size() + i;
        TextView text = Ui.text(a, at < 0 ? "" : explain(s, l, own, at), 14, Ui.DIM);
        TextView single = Ui.button(a, "🎚️  " + T.t("Selbst festlegen, was zu sehen ist"), false, null);
        box.addView(Ui.text(a, T.t("Was darf die Person sehen und ändern?"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.grid(a, names, at, i -> {
            text.setText(explain(s, l, own, i));
            role[0] = i < l.size() ? l.get(i) : Role.OWN;
            mine[0] = i < l.size() ? "" : own.get(i - l.size()).id;
            single.setVisibility(role[0] == Role.PARENT ? android.view.View.GONE : android.view.View.VISIBLE);
            done.set(role[0], mine[0]);
        }), Ui.full(a, 6));
        box.addView(text, Ui.full(a, 6));
        box.addView(single, Ui.full(a, 8));
        single.setVisibility(role[0] == Role.PARENT ? android.view.View.GONE : android.view.View.VISIBLE);
        single.setOnClickListener(v -> {
            Thing own1 = role[0] == Role.OWN ? Rights.of(s.things, mine[0]) : null, base = own1 != null ? own1 : Rights.of(s.things, Role.standard(role[0]));
            // Gilt die eigene Rolle auch für andere, bekommt diese Person eine eigene Kopie.
            boolean shared = false;
            for (Thing p : Person.all(s.things)) shared |= own1 != null && !p.id.equals(now.id) && p.state == Role.OWN && p.text.equals(own1.id);
            Rights r = base != null ? Rights.read(base.log) : Rights.standard(role[0] == Role.OWN ? Role.VIEWER : role[0]);
            String called = name.get().isEmpty() ? T.t("Eigene Rechte") : T.t("Nur für {0}", name.get());
            edit(shared ? null : own1, Role.OWN, r, called, id -> {
                now.state = Role.OWN;
                now.text = id;
                done.set(Role.OWN, id);
                choose(box, now, name, done);
            });
        });
    }

    private static String explain(Store s, List<Integer> l, List<Thing> own, int i) {
        Thing r = i < l.size() ? Rights.of(s.things, Role.standard(l.get(i))) : own.get(i - l.size());
        return r == null ? T.t(Role.TEXTS[l.get(i)]) + "." : summary(Rights.read(r.log));
    }
}
