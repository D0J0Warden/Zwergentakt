package app.zwergentakt;

import android.app.AlertDialog;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Kinder an Babysitter, Tagesmutter oder Großeltern übergeben und zurücknehmen. Dieselbe Seite auf beiden Seiten, siehe Hand. */
final class HandPage {
    private final MainActivity a;

    HandPage(MainActivity a) {
        this.a = a;
    }

    /** Ob dieses Handy in einer Betreuung zu den Eltern gehört. */
    private boolean giver(int home) {
        return Sync.role(a, home) == Role.PARENT;
    }

    private Thing hand(int home) {
        return Hand.of(new Store(a, home).things);
    }

    // ---------------------------------------------------------------- Seite

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Betreuung", T.t("Übergib Kinder an Babysitter, Tagesmutter oder Großeltern, für ein paar Stunden oder jeden Tag. Ihr bestätigt beide, und du kannst sie jederzeit zurücknehmen."));
        List<Integer> mine = Homes.cares(a), theirs = new ArrayList<>(mine);
        mine.removeIf(f -> !giver(f));
        theirs.removeAll(mine);
        mine.removeIf(f -> Sync.ending(a, f));
        if (!theirs.isEmpty()) {
            page.addView(Ui.title(a, T.t("Kinder, die du betreust")));
            for (int f : theirs) carer(page, f);
        }
        List<Thing> others = mirrored(mine);
        if (!mine.isEmpty() || !others.isEmpty()) page.addView(Ui.title(a, T.t("Wer deine Kinder betreut")));
        for (int f : mine) parent(page, f);
        for (Thing t : others) other(page, t);
        boolean kids = !eligible().isEmpty();
        if (kids) page.addView(Ui.button(a, T.t("Betreuung einrichten"), mine.isEmpty() && theirs.isEmpty(), v -> guard(() -> edit(-1))), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Ich betreue Kinder: Einladung annehmen"), !kids && theirs.isEmpty(), v -> a.families.invited()), Ui.full(a, kids ? 8 : 18));
        page.addView(Ui.button(a, T.t("Benachrichtigungen"), false, v -> Notes.choose(a)), Ui.full(a, 8));
        a.life.hint(page, T.t("Die Betreuung sieht nur, was du auswählst. Nach der Rückgabe verschwinden die Kinder von ihrem Handy."));
    }

    private LinearLayout box(LinearLayout page, String title, String below, String state, boolean waiting) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        box.addView(Ui.head(a, title, 19));
        if (!below.isEmpty()) box.addView(Ui.text(a, below, 15, Ui.TEXT), Ui.full(a, 4));
        box.addView(Ui.text(a, state, 15, waiting ? Ui.ACCENT : Ui.DIM), Ui.full(a, 4));
        page.addView(box, Ui.full(a, 10));
        return box;
    }

    private void button(LinearLayout box, String text, boolean main, Runnable action) {
        box.addView(Ui.button(a, text, main, v -> action.run()), Ui.full(a, main ? 12 : 8));
    }

    /** Karte auf dem Handy der Eltern. */
    private void parent(LinearLayout page, int f) {
        Store s = new Store(a, f);
        Thing t = Hand.of(s.things);
        if (t == null) return;
        Thing who = person(s);
        boolean joined = who != null && who.count == Person.JOINED;
        String kids = a.families.names(Homes.kids(a, f)), stuck = Sync.blocked(a, f);
        LinearLayout box = box(page, t.title, kids, !stuck.isEmpty() ? stuck : joined || t.state != Hand.HOME ? state(t, true) : T.t("Eingeladen, noch nicht dabei"), !stuck.isEmpty() || t.state != Hand.HOME);
        box.addView(Ui.text(a, T.t("Sieht: {0}", shares(t)), 14, Ui.DIM), Ui.full(a, 4));
        if (!Sync.active(a, f) || !joined) button(box, T.t("Einladung zeigen"), !joined, () -> guard(() -> a.families.invite(f, who.id, false)));
        steps(box, t, joined || t.state != Hand.HOME, x -> step(f, x));
        button(box, T.t("Ändern"), false, () -> guard(() -> edit(f)));
    }

    /** Der andere Elternteil hat die Betreuung eingerichtet, der Stand kommt über die Familie. */
    private void other(LinearLayout page, Thing t) {
        LinearLayout box = box(page, t.title, Hand.kids(t), state(t, true), t.state != Hand.HOME);
        box.addView(Ui.text(a, T.t("Eingerichtet von {0}. Was du hier änderst, geht über das Handy, auf dem die Betreuung eingerichtet ist.", t.text.isEmpty() ? T.t("dem anderen Elternteil") : t.text), 14, Ui.DIM), Ui.full(a, 4));
        steps(box, t, true, x -> stepOther(t.id, x));
    }

    private void steps(LinearLayout box, Thing t, boolean ready, java.util.function.IntConsumer go) {
        if (!ready) return;
        if (t.state == Hand.HOME) button(box, T.t("Jetzt übergeben"), true, () -> guard(() -> go.accept(Hand.OFFERED)));
        else if (t.state == Hand.OFFERED) button(box, T.t("Übergabe abbrechen"), false, () -> guard(() -> go.accept(Hand.HOME)));
        else if (t.state == Hand.RETURNING) button(box, T.t("Bestätigen: wieder bei uns"), true, () -> guard(() -> go.accept(Hand.HOME)));
        else button(box, T.t("Zurücknehmen"), true, () -> guard(() -> go.accept(Hand.HOME)));
    }

    /** Karte auf dem Handy der Betreuung. */
    private void carer(LinearLayout page, int f) {
        Thing t = hand(f);
        String stuck = Sync.problem(a, f);
        if (t == null) {
            LinearLayout box = box(page, T.t("Betreuung"), "", stuck.isEmpty() ? T.t("Wird gerade geladen.") : stuck, !stuck.isEmpty());
            button(box, T.t("Entfernen"), false, () -> quit(f));
            return;
        }
        boolean out = Sync.locked(a, f);
        LinearLayout box = box(page, Hand.kids(t), t.text.isEmpty() ? "" : T.t("Eltern: {0}", t.text), stuck.isEmpty() ? state(t, false) : stuck, !stuck.isEmpty() || t.state == Hand.OFFERED);
        if (out) {
            button(box, T.t("Entfernen"), false, () -> quit(f));
            return;
        }
        if (t.state == Hand.OFFERED) {
            box.addView(Ui.text(a, T.t("Du siehst: {0}", shares(t)), 14, Ui.DIM), Ui.full(a, 4));
            button(box, T.t("Ja, ich übernehme"), true, () -> step(f, Hand.WITH));
            button(box, T.t("Ablehnen"), false, () -> step(f, Hand.HOME));
        }
        if (Hand.there(t)) {
            List<Integer> kids = Homes.kids(a, f);
            if (kids.isEmpty()) box.addView(Ui.text(a, T.t("Die Angaben kommen gleich an."), 14, Ui.DIM), Ui.full(a, 4));
            for (int k : kids) button(box, T.t("{0} öffnen", Children.name(a, k)), t.state == Hand.WITH, () -> {
                a.choose(k);
                a.open(0);
            });
            if (t.state == Hand.WITH) button(box, T.t("Zurückgeben"), false, () -> step(f, Hand.RETURNING));
            else button(box, T.t("Doch noch behalten"), false, () -> step(f, Hand.WITH));
        }
        if (t.state == Hand.HOME) button(box, T.t("Diese Betreuung beenden"), false, () -> new AlertDialog.Builder(a).setTitle(T.t("Diese Betreuung beenden?")).setMessage(T.t("Danach können dir die Eltern die Kinder nur mit einer neuen Einladung übergeben."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Beenden"), (d, w) -> quit(f)).show());
    }

    private static String state(Thing t, boolean parents) {
        String at = Ui.since(t.at);
        switch (t.state) {
            case Hand.OFFERED:
                return parents ? T.t("Angeboten seit {0}, wartet auf die Bestätigung", at) : T.t("Möchtest du übernehmen?");
            case Hand.WITH:
                return parents ? T.t("Dort seit {0}", at) : T.t("Bei dir seit {0}", at);
            case Hand.RETURNING:
                return parents ? T.t("Soll zurück, seit {0}", at) : T.t("Zurückgegeben, wartet auf die Bestätigung der Eltern");
            default:
                return parents ? T.t("Gerade bei euch") : T.t("Gerade bei den Eltern");
        }
    }

    private static String shares(Thing t) {
        List<String> l = new ArrayList<>(Arrays.asList(T.t("Notfallkarte und Nummern")));
        Set<String> on = Hand.areas(t);
        for (int i = 0; i < Hand.AREAS.length; i++) if (on.contains(Hand.AREAS[i])) l.add(area(i));
        return String.join("; ", l);
    }

    private static String area(int i) {
        return T.t(!Edition.medical && Hand.AREAS[i].equals(Hand.DATES) ? "Termine" : Hand.NAMES[i]);
    }

    private void guard(Runnable then) {
        ParentLock.guard(a, ParentLock.FAMILY, then);
    }

    // ---------------------------------------------------------------- Auf „Heute“

    /** Was gerade offen ist, null = nichts. Ein fertiges „bei der Betreuung“ steht dabei, damit niemand rätselt. */
    String news() {
        List<String> l = new ArrayList<>();
        List<Integer> mine = new ArrayList<>();
        for (int f : Homes.cares(a)) {
            Thing t = hand(f);
            if (giver(f)) mine.add(f);
            if (t == null) continue;
            if (giver(f)) add(l, t);
            else if (t.state == Hand.OFFERED) l.add(T.t("Du sollst übernehmen: {0}. Bitte bestätigen.", Hand.kids(t)));
            else if (t.state == Hand.RETURNING) l.add(Hand.kids(t) + ": " + state(t, false));
        }
        for (Thing t : mirrored(mine)) add(l, t);
        return l.isEmpty() ? null : String.join("\n", l);
    }

    private static void add(List<String> l, Thing t) {
        if (t.state != Hand.HOME) l.add(Hand.kids(t) + ", " + t.title + ": " + state(t, true));
    }

    /** Auf „Heute“ bei einem Kind, das gerade nur zur Betreuung hier ist. */
    void quick(LinearLayout page) {
        if (!Homes.guest(a, a.store.id)) return;
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, "🆘  " + T.t("Notfallkarte"), false, v -> a.open(MainActivity.EMERGENCY)), Ui.share(a, 0));
        row.addView(Ui.button(a, "🧸  " + T.t("Tagesplan"), false, v -> a.open(MainActivity.SITTER)), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Zurückgeben"), false, v -> a.open(MainActivity.CARE)), Ui.full(a, 8));
    }

    /** Statt der Frage nach dem Geburtstag, wenn auf diesem Handy nur betreut wird. true = gezeichnet. */
    boolean only(LinearLayout page) {
        List<Integer> l = Homes.cares(a);
        l.removeIf(this::giver);
        if (l.isEmpty() && !StartPage.carer(a)) return false;
        page.addView(Ui.title(a, T.t("Kinder, die du betreust")));
        for (int f : l) carer(page, f);
        if (l.isEmpty()) page.addView(Ui.button(a, T.t("Einladung annehmen"), true, v -> a.families.invited()), Ui.full(a, 14));
        a.life.hint(page, T.t("Sobald dir ein Kind übergeben ist, erscheint es hier mit Notfallkarte und Tagesplan."));
        page.addView(Ui.button(a, T.t("Eigenes Kind eintragen"), false, v -> a.editProfile()), Ui.full(a, 18));
        return true;
    }

    // ---------------------------------------------------------------- Umstellen

    private void step(int f, int to) {
        Store s = new Store(a, f);
        Thing t = Hand.of(s.things);
        if (t == null) return;
        if (giver(f)) refresh(f, t);
        Hand.step(t, to);
        Hand.moved(a, t, true);
        a.changed(s);
        if (giver(f)) Sync.mirror(a, f, t);
        if (to == Hand.OFFERED || to == Hand.WITH) a.askNotifications();
        a.toast(giver(f) ? to == Hand.OFFERED ? T.t("Angeboten. {0} bekommt eine Nachricht und bestätigt in der App.", t.title) : T.t("Wieder bei euch. Auf dem anderen Handy verschwinden die Einträge beim nächsten Abgleich.")
                : to == Hand.WITH ? T.t("Übernommen. Die Eltern sehen es beim nächsten Abgleich.") : to == Hand.RETURNING ? T.t("Zurückgegeben. Die Eltern bestätigen noch.") : T.t("Abgelehnt. Die Eltern sehen es beim nächsten Abgleich."));
        a.handler.postDelayed(a::syncNow, 300);
    }

    private void stepOther(String id, int to) {
        for (int f : Homes.ids(a)) {
            Store s = new Store(a, f);
            boolean hit = false;
            for (Thing t : s.things) if (t.kind.equals(Thing.CARE) && t.id.equals(id)) {
                Hand.step(t, to);
                hit = true;
            }
            if (hit) a.changed(s);
        }
        a.handler.postDelayed(a::syncNow, 300);
    }

    /** Übergaben, die der andere Elternteil eingerichtet hat. */
    private List<Thing> mirrored(List<Integer> mine) {
        Set<String> seen = new HashSet<>();
        for (int f : mine) if (hand(f) != null) seen.add(hand(f).id);
        List<Thing> l = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            if (!giver(f)) continue;
            for (Thing t : new Store(a, f).things) if (t.kind.equals(Thing.CARE) && seen.add(t.id)) l.add(t);
        }
        return l;
    }

    private void refresh(int f, Thing t) {
        List<String> names = new ArrayList<>();
        for (int k : Homes.kids(a, f)) names.add(Children.name(a, k));
        Hand.set(t, names, Hand.areas(t));
        t.text = new Store(a, f).me;
    }

    // ---------------------------------------------------------------- Einrichten und Ändern

    /** Kinder, die Eltern an diesem Handy weitergeben dürfen. */
    private List<Integer> eligible() {
        List<Integer> l = Children.own(a);
        l.removeIf(k -> !new Store(a, k).hasBirthDay || Sync.role(a, k) != Role.PARENT);
        return l;
    }

    private static Thing person(Store s) {
        for (Thing t : Person.all(s.things)) if (t.state != Role.PARENT) return t;
        return null;
    }

    private CheckBox check(LinearLayout box, String text, boolean on) {
        CheckBox c = new CheckBox(a);
        c.setText(text);
        c.setTextSize(16);
        c.setTextColor(Ui.TEXT);
        c.setMinHeight(Ui.dp(a, 48));
        c.setChecked(on);
        box.addView(c);
        return c;
    }

    /** f < 0 richtet eine neue Betreuung ein. */
    private void edit(int f) {
        List<Integer> all = eligible(), in = f < 0 ? all.size() == 1 ? all : new ArrayList<>() : Homes.kids(a, f);
        Thing now = f < 0 ? null : hand(f);
        Collection<String> on = now == null ? Hand.USUAL : Hand.areas(now);
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Wer betreut?"), 14, Ui.DIM));
        EditText name = a.field(T.t("Name, zum Beispiel Tanja"), now == null ? "" : now.title);
        box.addView(name, Ui.full(a, 4));
        box.addView(Ui.text(a, T.t("Welche Kinder?"), 14, Ui.DIM), Ui.full(a, 14));
        List<CheckBox> kids = new ArrayList<>(), areas = new ArrayList<>();
        for (int k : all) kids.add(check(box, Children.name(a, k), in.contains(k)));
        box.addView(Ui.text(a, T.t("Was soll die Betreuung sehen?"), 14, Ui.DIM), Ui.full(a, 14));
        CheckBox fixed = check(box, T.t("Notfallkarte und Nummern"), true);
        fixed.setEnabled(false);
        for (int i = 0; i < Hand.AREAS.length; i++) areas.add(check(box, area(i), on.contains(Hand.AREAS[i])));
        box.addView(Ui.text(a, T.t("Vom Tagebuch sind es nur die letzten sieben Tage. Familienpinnwand, Einkauf, Taschengeld und Album bleiben immer bei euch."), 14, Ui.DIM), Ui.full(a, 8));
        AlertDialog d = a.life.show(now == null ? T.t("Betreuung einrichten") : now.title, box, () -> {}, now == null ? null : () -> end(f, now));
        // Bei einer fehlenden Angabe bleibt das Fenster offen.
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String who = LifePage.get(name);
            List<Integer> chosen = new ArrayList<>();
            Set<String> gives = new HashSet<>();
            for (int i = 0; i < kids.size(); i++) if (kids.get(i).isChecked()) chosen.add(all.get(i));
            for (int i = 0; i < areas.size(); i++) if (areas.get(i).isChecked()) gives.add(Hand.AREAS[i]);
            if (who.isEmpty() || chosen.isEmpty()) {
                a.toast(who.isEmpty() ? T.t("Bitte gib der Person einen Namen.") : T.t("Bitte wähle mindestens ein Kind."));
                return;
            }
            d.dismiss();
            save(f, who, chosen, gives);
        });
    }

    private void save(int f, String who, List<Integer> kids, Set<String> areas) {
        boolean fresh = f < 0;
        int home = fresh ? Homes.addCare(a, T.t("Betreuung {0}", who)) : f;
        Store s = new Store(a, home);
        if (fresh) {
            Homes.self(a, s);
            s.things.add(Hand.make(who, s.me));
            s.things.add(Person.make(who, Role.CARER, ""));
        }
        for (int k : Homes.kids(a, home)) if (!kids.contains(k)) Homes.part(a, home, k);
        for (int k : kids) if (Homes.slot(a, home, k).isEmpty()) Homes.join(a, home, k, Circle.newSlot());
        Thing t = Hand.of(s.things), person = person(s), rights = Rights.of(s.things, Role.standard(Role.CARER));
        List<String> names = new ArrayList<>();
        for (int k : kids) names.add(Children.name(a, k));
        t.title = who;
        if (person != null) person.title = who;
        Hand.set(t, names, areas);
        if (rights == null) {
            rights = new Thing();
            rights.kind = Thing.RIGHTS;
            rights.id = Role.standard(Role.CARER);
            s.things.add(rights);
        }
        rights.title = T.t("Betreuung");
        rights.log = Hand.rights(areas).text();
        s.write();
        Sync.mirror(a, home, t);
        a.open(MainActivity.CARE);
        if (fresh) a.families.invite(home, person(s).id, false);
        else a.handler.postDelayed(a::syncNow, 300);
    }

    private void end(int f, Thing t) {
        new AlertDialog.Builder(a).setTitle(T.t("{0} entfernen?", t.title)).setMessage(Hand.there(t) ? T.t("Die Kinder sind gerade dort. Nimm sie besser erst zurück, sonst gehen Einträge verloren, die noch nicht abgeglichen sind.")
                : T.t("Danach braucht {0} eine neue Einladung, um eure Kinder wieder zu übernehmen.", t.title))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    for (int h : Homes.ids(a)) {
                        Store s = new Store(a, h);
                        if (s.things.removeIf(x -> x.kind.equals(Thing.CARE) && x.id.equals(t.id))) s.write();
                    }
                    Sync.end(a, f);
                    a.open(MainActivity.CARE);
                    a.handler.postDelayed(a::syncNow, 300);
                }).show();
    }

    /** Die Betreuung selbst hört auf. */
    private void quit(int f) {
        for (int k : Homes.kids(a, f)) {
            Children.leave(a, k);
            SleepNote.cancel(a, k);
        }
        Homes.remove(a, f);
        a.reload();
        a.open(MainActivity.CARE);
    }

    // ---------------------------------------------------------------- Einladung angenommen

    void joined(Uri uri, String code) {
        int f = Homes.addCare(a, "");
        try {
            Sync.connect(a, f, uri, code);
        } catch (SecurityException e) {
            Homes.remove(a, f);
            a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
            return;
        }
        Sync.carer(a, f);
        a.start.finish();
        a.reload();
        a.open(MainActivity.CARE);
        a.askNotifications();
        a.handler.postDelayed(a::syncNow, 300);
    }
}
