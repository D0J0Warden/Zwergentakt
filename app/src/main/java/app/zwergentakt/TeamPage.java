package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Pinnwand, Aufgabenverteilung, Einkaufslisten, Abstimmungen und Rollen. Sie gelten für alle, die sich dieselben Kinder teilen.
 * Gespeichert sind sie beim ersten Kind der gemeinsamen Datei, gelesen werden alle Kinder darin.
 */
final class TeamPage {
    private static final String[] JOBS = {"Müll rausbringen", "Spülmaschine ausräumen", "Einkaufen", "Wäsche", "Kochen", "Staubsaugen", "Kind hinbringen", "Kind abholen"};
    private static final String[] LISTS = {"Supermarkt", "Drogerie", "Baumarkt"};
    private static final String[] GOODS = {"Milch", "Brot", "Eier", "Obst", "Gemüse", "Feuchttücher", "Waschmittel"};
    private final MainActivity a;
    /** Gewählte Einkaufsliste. */
    private String shop = LISTS[0];
    /** Andere Kinder, gültig bis zum nächsten Speichern. */
    private final Map<Integer, Store> others = new HashMap<>();
    private int revision = -1;
    /** Für wen gerade abgestimmt wird, leer = der eigene Name. */
    private String voter = "";
    /** Zeigt auch beendete Abstimmungen. */
    private boolean past;
    /** Kind, dessen gemeinsame Datei die Seite Rollen zeigt, -1 = das gewählte. */
    private int rolesOf = -1;

    TeamPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        if (tab == MainActivity.JOBS) jobs(page);
        else if (tab == MainActivity.POLLS) polls(page);
        else if (tab == MainActivity.SHOP) shop(page);
        else if (tab == MainActivity.ROLES) roles(page);
        else board(page);
    }

    // ---------------------------------------------------------------- Einträge der ganzen Familie

    /** Bei gemeinsamem Profil alle Kinder der Datei, sonst alle ungeteilten auf diesem Handy. Das erste nimmt Neues auf. */
    private List<Integer> kids() {
        List<Integer> ids = new ArrayList<>();
        if (Sync.active(a)) {
            ids.addAll(Sync.circle(a, a.store.id));
            ids.sort((x, y) -> Sync.slot(a, x).compareTo(Sync.slot(a, y)));
        } else for (int id : Children.ids(a)) if (!Sync.active(a, id)) ids.add(id);
        return ids;
    }

    private Store store(int id) {
        if (id == a.store.id) return a.store;
        if (revision != Store.revision) others.clear();
        revision = Store.revision;
        return others.computeIfAbsent(id, x -> new Store(a, x));
    }

    private List<Thing> all() {
        List<Thing> l = new ArrayList<>();
        for (int id : kids()) l.addAll(store(id).things);
        return l;
    }

    private void add(Thing t) {
        Store s = store(kids().get(0));
        s.things.add(t);
        a.changed(s);
    }

    /** Ändert einen Eintrag dort, wo er gerade liegt. Der Abgleich kann ihn seit dem Zeichnen ersetzt haben. */
    private void edit(Thing t, Consumer<Thing> change) {
        for (int id : kids()) {
            Store s = store(id);
            for (Thing x : s.things) {
                if (!x.id.equals(t.id)) continue;
                change.accept(x);
                a.changed(s);
                return;
            }
        }
    }

    private void drop(Thing t) {
        for (int id : kids()) {
            Store s = store(id);
            int n = s.things.size();
            Team.drop(s.things, t.id);
            if (s.things.size() != n) a.changed(s);
        }
    }

    private void ask(Thing t, String name) {
        new AlertDialog.Builder(a).setTitle(T.t("{0} löschen?", name)).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> drop(t)).show();
    }

    private boolean parent() {
        return a.store.role == Role.PARENT;
    }

    private boolean own(Thing t) {
        return parent() || !a.store.me.isEmpty() && t.by.equals(a.store.me);
    }

    private long today() {
        return LocalDate.now(a.zone).toEpochDay();
    }

    /** Alle, die mitmachen: dieses Handy, die anderen Handys, die Kinder und wer schon irgendwo eingetragen ist. */
    private List<String> people() {
        Set<String> l = new LinkedHashSet<>();
        if (!a.store.me.isEmpty()) l.add(a.store.me);
        if (Sync.active(a)) l.addAll(Sync.names(a, a.store.id).values());
        for (int id : kids()) l.add(Children.name(a, id));
        for (Thing t : all()) {
            if (t.kind.equals(Thing.JOB)) l.addAll(Team.people(t));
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
    private void rules(Runnable then) {
        if (prefs().getBoolean("rules", false)) {
            then.run();
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("Unsere Regeln"))
                .setMessage(T.t("Was du hier schreibst, sehen alle in eurem gemeinsamen Profil.\n\nNicht erlaubt sind Beleidigungen, Drohungen, Hass, Gewalt, sexuelle Inhalte und private Angaben über andere.\n\nStört dich ein Beitrag, tippe auf die drei Punkte und dann auf „Melden“. Er ist dann ausgeblendet, bis Eltern entscheiden. Eltern können Beiträge löschen und Handys aus dem gemeinsamen Profil entfernen.\n\nDie Beiträge liegen nur auf euren Handys und in eurer gemeinsamen Datei. Der Entwickler der App kann sie nicht sehen."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Einverstanden"), (d, w) -> {
                    prefs().edit().putBoolean("rules", true).apply();
                    then.run();
                }).show();
    }

    private void report(Thing t) {
        new AlertDialog.Builder(a).setTitle(T.t("Beitrag melden?")).setMessage(T.t("Er wird ausgeblendet, bis Eltern entscheiden, ob er bleibt."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Melden"), (d, w) -> edit(t, x -> {
                    x.count = 1;
                    x.log = a.store.me;
                })).show();
    }

    /** true, wenn der Beitrag gemeldet ist und damit erledigt gezeichnet. */
    private boolean reported(LinearLayout page, Thing t) {
        if (t.count != 1) return false;
        if (!parent()) {
            a.life.hint(page, T.t("Ein Beitrag wurde gemeldet. Eltern schauen ihn sich an."));
            return true;
        }
        a.life.line(page, t.title, (t.log.isEmpty() ? T.t("Gemeldet") : T.t("Gemeldet von {0}", t.log)) + (t.by.isEmpty() ? "" : "\n" + T.t("Geschrieben von {0}", t.by)), T.t("Entscheiden"),
                () -> new AlertDialog.Builder(a).setTitle(T.t("Gemeldeter Beitrag")).setMessage(t.title).setNeutralButton(T.t("Abbrechen"), null)
                        .setNegativeButton(T.t("Behalten"), (d, w) -> edit(t, x -> {
                            x.count = 0;
                            x.log = "";
                        })).setPositiveButton(T.t("Löschen"), (d, w) -> drop(t)).show());
        return true;
    }

    // ---------------------------------------------------------------- Pinnwand

    private void board(LinearLayout page) {
        a.life.head(page, "Familienpinnwand", Sync.active(a) ? T.t("Kurze Nachrichten für alle, die sich diese Kinder teilen.") : T.t("Kurze Notizen für die Familie. Teilst du ein Kind, sehen sie auch die anderen."));
        if (a.store.can(Thing.PIN)) page.addView(Ui.button(a, T.t("Nachricht anpinnen"), true, v -> rules(() -> pin(null))), Ui.full(a, 14));
        List<Thing> pins = Team.pins(all(), today());
        if (pins.isEmpty()) a.life.hint(page, T.t("Noch nichts angepinnt."));
        for (Thing t : pins) if (!reported(page, t)) pin(page, t);
        prefs().edit().putLong("board", System.currentTimeMillis()).apply();
    }

    private void pin(LinearLayout page, Thing t) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, t.state == 1 ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
        TextView words = Ui.text(a, (t.state == 1 ? "📌 " : "") + t.title, 17, Ui.TEXT);
        text.addView(words);
        String when = a.life.day(Instant.ofEpochMilli(t.at).atZone(a.zone).toLocalDate().toEpochDay()) + ", " + Ui.clock(t.at);
        text.addView(Ui.text(a, (t.by.isEmpty() ? "" : t.by + ", ") + when + (t.value > 0 ? ", " + T.t("bis {0}", a.life.day((long) t.value)) : ""), 13, Ui.DIM), Ui.full(a, 4));
        row.addView(text, Ui.share(a, 0));
        if (a.store.role != Role.VIEWER) row.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> pinMenu(t)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(row, Ui.full(a, 8));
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
        if (!t.by.equals(a.store.me)) {
            names.add(T.t("Melden"));
            does.add(() -> report(t));
        }
        new AlertDialog.Builder(a).setItems(names.toArray(new String[0]), (d, i) -> does.get(i).run()).show();
    }

    private void pin(Thing old) {
        LinearLayout box = a.life.form();
        EditText text = a.life.lines(T.t("Zum Beispiel: Oma kommt am Samstag"), old == null ? "" : old.title);
        box.addView(text);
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

    /** Neue Nachrichten von anderen, null = keine. */
    String news() {
        long seen = prefs().getLong("board", 0);
        List<String> l = new ArrayList<>();
        for (Thing t : Team.pins(all(), today())) if (t.count == 0 && t.at > seen && !t.by.equals(a.store.me)) l.add((t.by.isEmpty() ? "" : t.by + ": ") + t.title);
        return l.isEmpty() ? null : String.join("\n", l.subList(0, Math.min(3, l.size())));
    }

    // ---------------------------------------------------------------- Aufgabenverteilung

    private void jobs(LinearLayout page) {
        a.life.head(page, "Aufgabenverteilung", T.t("Wer macht was? Mehrere Personen wechseln sich ab: Nach dem Abhaken ist die nächste dran."));
        List<Thing> list = Life.of(all(), Thing.JOB), now = new ArrayList<>(), later = new ArrayList<>(), done = new ArrayList<>();
        for (Thing t : list) (Life.ticked(t, today()) ? done : Life.due(t, today()) ? now : later).add(t);
        jobs(page, T.t("Heute dran"), now);
        jobs(page, T.t("Später dran"), later);
        jobs(page, T.t("Erledigt"), done);
        if (!a.store.can(Thing.JOB)) return;
        String[] ideas = T.all(JOBS);
        a.life.suggest(page, ideas, list, s -> job(null, s), () -> job(null, ""));
        a.life.hint(page, T.t("Am Tag selbst erinnert die App um {0} Uhr das Handy der Person, die dran ist. Dafür muss dort derselbe Name eingetragen sein.", Life.EVENING));
        if (a.store.me.isEmpty()) page.addView(Ui.button(a, T.t("Deinen Namen eintragen"), false, v -> name(T.t("Dein Name"), T.t("Dein Name, zum Beispiel Mama"), s -> {
            a.store.me = s;
            a.changed();
        })), Ui.full(a, 8));
    }

    private void jobs(LinearLayout page, String title, List<Thing> list) {
        if (list.isEmpty()) return;
        page.addView(Ui.title(a, title));
        for (Thing t : list) {
            String who = Team.turn(t, today()), below = (who.isEmpty() ? T.t("Wer Zeit hat") : "👤 " + who) + "\n" + a.life.rhythm(t);
            a.life.tick(page, t.title, below, Life.ticked(t, today()), () -> edit(t, x -> Life.check(x, today())), !a.store.can(Thing.JOB) ? null : () -> jobMenu(t));
        }
    }

    private void jobMenu(Thing t) {
        if (Team.people(t).size() < 2) {
            job(t, t.title);
            return;
        }
        new AlertDialog.Builder(a).setTitle(t.title).setItems(new String[] {T.t("Diesmal tauschen"), T.t("Ändern")}, (d, i) -> {
            if (i == 0) edit(t, x -> Team.skip(x, today()));
            else job(t, t.title);
        }).show();
    }

    private void job(Thing old, String title) {
        LinearLayout box = a.life.form(), list = Ui.column(a);
        EditText name = a.field(T.t("Was ist zu tun?"), title);
        box.addView(name);
        box.addView(Ui.text(a, T.t("Wer? Mehrere wechseln sich ab, ohne Auswahl macht es, wer Zeit hat."), 14, Ui.DIM), Ui.full(a, 12));
        List<String> chosen = new ArrayList<>(old == null ? new ArrayList<>() : Team.people(old)), known = people();
        for (String s : chosen) if (!known.contains(s)) known.add(s);
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            list.removeAllViews();
            for (String s : known) {
                CheckBox c = check(s, chosen.contains(s));
                c.setOnCheckedChangeListener((v, on) -> {
                    if (on) chosen.add(s);
                    else chosen.remove(s);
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
        })), Ui.full(a, 6));
        LifePage.Rhythm often = a.life.new Rhythm(box, old);
        a.life.show(T.t("Aufgabe"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Consumer<Thing> fill = t -> {
                t.title = LifePage.get(name);
                t.text = String.join("\n", chosen);
                often.save(t);
            };
            if (old == null) {
                Thing t = a.life.make(Thing.JOB, "");
                fill.accept(t);
                add(t);
            } else edit(old, fill);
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
        for (Thing t : Life.of(all(), Thing.JOB)) if (Life.due(t, today()) && Team.mine(t, a.store.me, today())) l.add(t.title);
        return l.isEmpty() ? null : String.join(", ", l);
    }

    // ---------------------------------------------------------------- Einkaufslisten

    private void shop(LinearLayout page) {
        a.life.head(page, "Einkaufslisten", T.t("Eine Liste je Geschäft, für alle, die sich die Kinder teilen. Im Laden antippen, was im Wagen liegt."));
        List<Thing> all = Life.of(all(), Thing.SHOP);
        Set<String> lists = new LinkedHashSet<>(Arrays.asList(LISTS));
        for (Thing t : all) lists.add(t.log);
        lists.add(shop);
        List<String> names = new ArrayList<>(lists), shown = new ArrayList<>();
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
        boolean may = a.store.can(Thing.SHOP);
        if (may) page.addView(Ui.button(a, T.t("Eintragen"), true, v -> goods()), Ui.full(a, 12));

        List<Thing> open = new ArrayList<>(), done = new ArrayList<>();
        for (Thing t : all) if (t.log.equals(shop)) (t.state == 0 ? open : done).add(t);
        done.sort((x, y) -> Long.compare(y.at, x.at));
        for (Thing t : open) good(page, t, may);
        if (open.isEmpty()) a.life.hint(page, T.t("Auf dieser Liste steht nichts mehr."));
        if (may) stock(page, all);
        if (!open.isEmpty()) {
            List<String> l = new ArrayList<>();
            for (Thing t : open) l.add("• " + t.title);
            page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> a.share(T.t(shop) + "\n\n" + String.join("\n", l), T.t("Einkaufsliste teilen"))), Ui.full(a, 10));
        }
        if (!done.isEmpty()) {
            page.addView(Ui.title(a, T.t("Gekauft")));
            for (Thing t : done) good(page, t, may);
            if (may) page.addView(Ui.button(a, T.t("Gekauftes entfernen"), false, v -> bought(shop)), Ui.full(a, 8));
        }
        if (may) a.life.suggest(page, T.all(GOODS), open, this::good, this::goods);
    }

    private void good(LinearLayout page, Thing t, boolean may) {
        a.life.tick(page, t.title, "", t.state == 1, () -> edit(t, x -> {
            x.state = 1 - x.state;
            x.at = System.currentTimeMillis();
        }), may ? () -> ask(t, t.title) : null);
    }

    /** Was laut Inventar zur Neige geht, kommt mit einem Tipp auf die Liste. */
    private void stock(LinearLayout page, List<Thing> all) {
        Set<String> low = new LinkedHashSet<>();
        for (int id : kids()) for (String s : Pantry.missing(store(id).stock, store(id).events, System.currentTimeMillis(), a.zone)) low.add(T.t(s));
        for (Thing t : all) if (t.state == 0) low.remove(t.title);
        for (String s : low) a.life.line(page, s, T.t("Wird laut Inventar knapp"), "+", () -> good(s));
    }

    private void good(String title) {
        Thing t = a.life.make(Thing.SHOP, title);
        t.log = shop;
        add(t);
    }

    private void goods() {
        LinearLayout box = a.life.form();
        EditText e = a.life.lines(T.t("Je Zeile etwas, zum Beispiel 2 Milch"), "");
        box.addView(e);
        a.life.show(T.t(shop), box, () -> {
            Store s = store(kids().get(0));
            for (String x : Life.lines(LifePage.get(e))) {
                Thing t = a.life.make(Thing.SHOP, x);
                t.log = shop;
                s.things.add(t);
            }
            a.changed(s);
        }, null);
    }

    private void bought(String list) {
        for (int id : kids()) {
            Store s = store(id);
            if (s.things.removeIf(t -> t.kind.equals(Thing.SHOP) && t.state == 1 && t.log.equals(list))) a.changed(s);
        }
    }

    // ---------------------------------------------------------------- Abstimmungen

    /** Auf Kinderhandys stimmt nur das Kind selbst ab. */
    private String voter() {
        return voter.isEmpty() || a.store.role != Role.PARENT ? a.store.me : voter;
    }

    private void polls(LinearLayout page) {
        a.life.head(page, "Abstimmungen", T.t("Was essen wir, wohin geht der Ausflug? Jede Person hat eine Stimme und kann sie bis zum Ende ändern."));
        if (a.store.can(Thing.VOTE)) page.addView(Ui.button(a, T.t("Neue Abstimmung"), true, v -> rules(this::poll)), Ui.full(a, 14));
        List<Thing> all = all(), open = Life.of(all, Thing.POLL), done = new ArrayList<>();
        for (Thing t : open) if (Team.closed(t, today())) done.add(t);
        open.removeAll(done);
        if (!open.isEmpty() && a.store.can(Thing.VOTE)) voters(page);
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
        if (a.store.me.isEmpty() || parent()) {
            LinearLayout row = Ui.row(a);
            row.addView(Ui.text(a, voter().isEmpty() ? T.t("Wer stimmt ab?") : T.t("Es stimmt ab: {0}", voter()), 15, Ui.TEXT), Ui.share(a, 0));
            row.addView(Ui.button(a, voter().isEmpty() ? T.t("Auswählen") : T.t("Wechseln"), false, v -> who(() -> {})));
            page.addView(row, Ui.full(a, 12));
        }
    }

    private void who(Runnable then) {
        List<String> l = parent() ? people() : new ArrayList<>();
        l.add(T.t("Weitere Person"));
        new AlertDialog.Builder(a).setTitle(T.t("Wer stimmt ab?")).setItems(l.toArray(new String[0]), (d, i) -> {
            if (i < l.size() - 1) {
                voter = l.get(i);
                a.render();
                then.run();
            } else name(T.t("Wer stimmt ab?"), T.t("Name"), s -> {
                voter = s;
                if (a.store.me.isEmpty() && !parent()) {
                    a.store.me = s;
                    a.store.save();
                }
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
        if (a.store.can(Thing.VOTE)) top.addView(Ui.icon(a, R.drawable.ic_more, "Ändern", () -> pollMenu(t, open)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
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
            if (open && a.store.can(Thing.VOTE)) row.setOnClickListener(v -> {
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
        // Die Stimme liegt beim selben Kind wie die Abstimmung.
        for (int id : kids()) {
            Store s = store(id);
            boolean here = false;
            for (Thing t : s.things) here |= t.id.equals(poll.id);
            if (!here) continue;
            Thing t = Team.vote(s.things, poll, who);
            if (t != null && t.state == option) s.things.remove(t);
            else {
                if (t == null) {
                    t = a.life.make(Thing.VOTE, poll.id);
                    t.id = Team.voteId(poll, who);
                    t.text = who;
                    t.by = a.store.me;
                    s.things.add(t);
                }
                t.state = option;
            }
            a.changed(s);
            return;
        }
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
        if (!t.by.equals(a.store.me)) {
            names.add(T.t("Melden"));
            does.add(() -> report(t));
        }
        new AlertDialog.Builder(a).setTitle(t.title).setItems(names.toArray(new String[0]), (d, i) -> does.get(i).run()).show();
    }

    private void poll() {
        LinearLayout box = a.life.form();
        EditText title = a.field(T.t("Frage, zum Beispiel: Was essen wir am Sonntag?"), ""), options = a.life.lines(T.t("Je Zeile eine Möglichkeit"), "");
        box.addView(title);
        box.addView(options, Ui.full(a, 8));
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
        if (a.store.me.isEmpty() || !a.store.can(Thing.VOTE)) return null;
        List<Thing> all = all();
        List<String> l = new ArrayList<>();
        for (Thing t : Life.of(all, Thing.POLL)) if (t.count == 0 && !Team.closed(t, today()) && Team.vote(all, t, a.store.me) == null) l.add(t.title);
        return l.isEmpty() ? null : String.join("\n", l);
    }

    // ---------------------------------------------------------------- Rollen

    void openRoles(int id) {
        rolesOf = id;
        a.open(MainActivity.ROLES);
    }

    /** Rollen, die sich in dieser Fassung vergeben lassen. Die Google-Play-Fassung richtet sich nur an Erwachsene. */
    private static List<Integer> choices() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Role.NAMES.length; i++) if (i != Role.CHILD || Edition.medical) l.add(i);
        return l;
    }

    private void roles(LinearLayout page) {
        a.life.head(page, "Rollen", T.t("Lege fest, wer in eurem gemeinsamen Profil was ändern darf. Eltern sind die Verwalter."));
        int id = rolesOf >= 0 && Sync.active(a, rolesOf) ? rolesOf : a.store.id;
        rolesOf = -1;
        // Ist das gewählte Kind nicht geteilt, geht es um das erste geteilte.
        if (!Sync.active(a, id)) for (int x : Children.ids(a)) if (!Sync.active(a, id) && Sync.active(a, x)) id = x;
        roles(page, id);
    }

    private void roles(LinearLayout page, int id) {
        if (!Sync.active(a, id)) {
            a.life.hint(page, T.t("Rollen gibt es, sobald du ein Kind mit anderen Personen teilst."));
            page.addView(Ui.button(a, T.t("Kinder und Profile"), true, v -> a.open(MainActivity.FAMILIES)), Ui.full(a, 12));
            return;
        }
        int me = Sync.role(a, id);
        page.addView(Ui.title(a, a.families.names(Sync.circle(a, id))));
        a.life.line(page, a.store.me.isEmpty() ? T.t("Dieses Handy") : a.store.me, T.t("Dieses Handy"), Sync.roleName(a, id), null);
        Map<String, String> phones = Sync.names(a, id);
        for (Map.Entry<String, String> p : phones.entrySet()) {
            Thing t = role(id, p.getKey());
            Thing own = t == null || t.state != Role.OWN ? null : rights(id, t.text);
            String role = t == null ? T.t(Role.NAMES[Role.PARENT]) : t.state != Role.OWN ? T.t(Role.NAMES[t.state]) : own == null ? T.t(Role.NAMES[Role.VIEWER]) : own.title;
            a.life.line(page, p.getValue(), me == Role.PARENT ? T.t("Tippe, um die Rolle zu ändern") : "", role, me != Role.PARENT ? null : () -> pick(id, p.getValue(), t, (r, x) -> role(id, p.getKey(), p.getValue(), r, x)));
        }
        if (phones.isEmpty()) a.life.hint(page, T.t("Noch niemand dabei. Beim Einladen wählst du die Rolle gleich mit aus."));
        if (me == Role.PARENT && !Sync.locked(a, id)) page.addView(Ui.button(a, T.t("Einladen"), true, v -> a.more.familyCreated(id)), Ui.full(a, 14));
        if (Sync.unruly(a, id)) page.addView(Ui.text(a, T.t("Mindestens ein Handy hat noch eine ältere Version. Rollen wirken dort erst ab Version 4.0."), 14, Ui.ACCENT), Ui.full(a, 12));
        if (me == Role.PARENT) {
            page.addView(Ui.title(a, T.t("Eigene Rollen")));
            List<Thing> own = rights(id);
            if (own.isEmpty()) a.life.hint(page, T.t("Passt keine der Rollen unten? Lege selbst eine an und bestimme je Bereich, was sie sieht und ändern darf."));
            for (Thing t : own) a.life.line(page, t.title, summary(Rights.read(t.log)), T.t("Ändern"), () -> edit(id, t));
            page.addView(Ui.button(a, T.t("Eigene Rolle anlegen"), false, v -> edit(id, (Thing) null)), Ui.full(a, 10));
        }
        page.addView(Ui.title(a, T.t("Was die Rollen bedeuten")));
        for (int r : choices()) a.life.hint(page, T.t(Role.NAMES[r]) + ": " + T.t(Role.TEXTS[r]) + ".");
        a.life.hint(page, T.t("Die Rollen verhindern versehentliche Änderungen in der App, sie sind keine Verschlüsselung. Wer den Einladungscode hat, könnte die Datei auch anders öffnen. Soll jemand sicher nichts ändern können, gib die Datei in Google Drive nur als „Betrachter“ frei."));
    }

    private Thing role(int id, String phone) {
        Thing best = null;
        for (int x : Sync.circle(a, id)) {
            Thing t = Role.of(store(x).things, phone);
            if (t != null && (best == null || t.mod > best.mod)) best = t;
        }
        return best;
    }

    /** own ist die Kennung einer selbst angelegten Rolle, sonst leer. */
    private void role(int id, String phone, String name, int role, String own) {
        List<Integer> ids = new ArrayList<>(Sync.circle(a, id));
        ids.sort((x, y) -> Sync.slot(a, x).compareTo(Sync.slot(a, y)));
        Store s = store(ids.get(0));
        // Lag die Rolle bei einem anderen Kind, zählt danach die neuere.
        Thing t = Role.of(s.things, phone);
        if (t == null) {
            t = a.life.make(Thing.ROLE, name);
            t.id = Role.id(phone);
            s.things.add(t);
        }
        t.title = name;
        t.state = role;
        t.text = own;
        t.at = System.currentTimeMillis();
        rolesOf = id;
        a.changed(s);
        a.handler.postDelayed(a::syncNow, 300);
    }

    /** Alle selbst angelegten Rollen eines gemeinsamen Profils. */
    private List<Thing> rights(int id) {
        List<Thing> l = new ArrayList<>();
        for (int x : Sync.circle(a, id)) l.addAll(Life.of(store(x).things, Thing.RIGHTS));
        l.sort((x, y) -> x.title.compareToIgnoreCase(y.title));
        return l;
    }

    private Thing rights(int id, String own) {
        return Rights.of(rights(id), own);
    }

    private static final String[] LEVELS = {"Nicht zeigen", "Ansehen", "Abhaken", "Ändern"};

    /** Je Stufe die Bereiche, etwa „Ändern: Einkaufslisten“. */
    private static String summary(Rights r) {
        List<String> lines = new ArrayList<>();
        for (int level = Rights.EDIT; level > Rights.HIDE; level--) {
            List<String> names = new ArrayList<>();
            for (int i = 0; i < Rights.AREAS.length; i++) if (r.levels[i] == level) names.add(T.t(Rights.AREAS[i]));
            if (!names.isEmpty()) lines.add(T.t(LEVELS[level]) + ": " + String.join("; ", names));
        }
        if (r.plain) lines.add(T.t("Einfache Ansicht mit Kacheln"));
        return String.join("\n", lines);
    }

    /** Legt eine eigene Rolle an oder ändert sie. t == null legt an. */
    private void edit(int id, Thing t) {
        Rights r = t == null ? new Rights() : Rights.read(t.log);
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 8), pad, Ui.dp(a, 8));
        android.widget.EditText name = new android.widget.EditText(a);
        name.setHint(T.t("Name der Rolle, zum Beispiel Babysitter"));
        name.setTextSize(16);
        name.setSingleLine();
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (t != null) name.setText(t.title);
        box.addView(name);
        for (int i = 0; i < Rights.AREAS.length; i++) {
            int area = i, now = 0;
            int[] all = Rights.choices(i);
            String[] names = new String[all.length];
            for (int k = 0; k < all.length; k++) {
                names[k] = T.t(LEVELS[all[k]]);
                if (all[k] == r.levels[i]) now = k;
            }
            box.addView(Ui.text(a, T.t(Rights.AREAS[i]), 15, Ui.TEXT), Ui.full(a, 16));
            box.addView(all.length > 3 ? Ui.grid(a, names, now, k -> r.levels[area] = all[k]) : Ui.choice(a, names, now, k -> r.levels[area] = all[k]), Ui.full(a, 6));
        }
        box.addView(Ui.text(a, T.t("Aussehen"), 15, Ui.TEXT), Ui.full(a, 16));
        box.addView(Ui.choice(a, new String[] {T.t("Alle Seiten"), T.t("Nur Kacheln")}, r.plain ? 1 : 0, k -> r.plain = k == 1), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Angaben zum Kind, Elternabende und Rollen ändern immer nur Eltern.") + " " + T.t("Nicht gezeigte Bereiche sind nur ausgeblendet, ihre Einträge liegen trotzdem auf dem Handy."), 13, Ui.DIM), Ui.full(a, 12));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(t == null ? T.t("Eigene Rolle") : t.title).setView(scroll).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    String s = name.getText().toString().trim();
                    if (s.isEmpty()) {
                        a.toast(T.t("Bitte gib der Rolle einen Namen."));
                        return;
                    }
                    change(id, t == null ? null : t.id, x -> {
                        x.title = s;
                        x.log = r.text();
                    });
                });
        if (t != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> new AlertDialog.Builder(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Handys mit dieser Rolle können danach nur noch ansehen, bis du ihnen eine andere gibst."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (e, v) -> change(id, t.id, null)).show());
        b.show();
    }

    /** Ändert eine eigene Rolle dort, wo sie liegt. own == null legt sie an, change == null löscht sie. */
    private void change(int id, String own, Consumer<Thing> change) {
        List<Integer> ids = new ArrayList<>(Sync.circle(a, id));
        ids.sort((x, y) -> Sync.slot(a, x).compareTo(Sync.slot(a, y)));
        for (int x : ids) {
            Store s = store(x);
            Thing t = own == null ? a.life.make(Thing.RIGHTS, "") : Rights.of(s.things, own);
            if (t == null) continue;
            if (own == null) s.things.add(t);
            if (change == null) s.things.remove(t);
            else change.accept(t);
            rolesOf = id;
            a.changed(s);
            a.handler.postDelayed(a::syncNow, 300);
            return;
        }
    }

    private interface Picked {
        void set(int role, String own);
    }

    private void pick(int id, String name, Thing now, Picked done) {
        List<Integer> l = choices();
        List<Thing> own = rights(id);
        String[] names = new String[l.size() + own.size()];
        for (int i = 0; i < l.size(); i++) names[i] = T.t(Role.NAMES[l.get(i)]) + "\n" + T.t(Role.TEXTS[l.get(i)]);
        for (int i = 0; i < own.size(); i++) names[l.size() + i] = own.get(i).title;
        new AlertDialog.Builder(a).setTitle(T.t("Rolle für {0}", name)).setSingleChoiceItems(names, index(l, own, now), (d, i) -> {
            d.dismiss();
            choose(l, own, i, done);
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static int index(List<Integer> l, List<Thing> own, Thing now) {
        if (now == null) return l.indexOf(Role.PARENT);
        for (int i = 0; now.state == Role.OWN && i < own.size(); i++) if (own.get(i).id.equals(now.text)) return l.size() + i;
        return l.indexOf(now.state);
    }

    private static void choose(List<Integer> l, List<Thing> own, int i, Picked done) {
        if (i < l.size()) done.set(l.get(i), "");
        else done.set(Role.OWN, own.get(i - l.size()).id);
    }

    private static String explain(List<Integer> l, List<Thing> own, int i) {
        return i < l.size() ? T.t(Role.TEXTS[l.get(i)]) + "." : summary(Rights.read(own.get(i - l.size()).log));
    }

    /** Im Einladen-Dialog: die Rolle für das nächste neue Handy. */
    void invite(LinearLayout box, int id) {
        if (Sync.role(a, id) != Role.PARENT) return;
        List<Integer> l = choices();
        List<Thing> own = rights(id);
        String[] names = new String[l.size() + own.size()];
        for (int i = 0; i < names.length; i++) names[i] = i < l.size() ? T.t(Role.NAMES[l.get(i)]) : own.get(i - l.size()).title;
        TextView text = Ui.text(a, "", 14, Ui.DIM);
        int now = Math.max(0, index(l, own, role(id, Role.NEXT)));
        text.setText(explain(l, own, now));
        box.addView(Ui.text(a, T.t("Wen lädst du ein?"), 15, Ui.TEXT), 0);
        box.addView(Ui.grid(a, names, now, i -> {
            text.setText(explain(l, own, i));
            choose(l, own, i, (r, x) -> role(id, Role.NEXT, "", r, x));
        }), 1, Ui.full(a, 6));
        box.addView(text, 2, Ui.full(a, 6));
        ((LinearLayout.LayoutParams) text.getLayoutParams()).bottomMargin = Ui.dp(a, 16);
    }
}
