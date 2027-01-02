package app.zwergentakt;

import android.app.AlertDialog;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Kinder an Babysitter, Tagesmutter oder Großeltern übergeben und zurücknehmen, über eine Datei (Hand) oder nur mit QR-Codes (Baton). Dieselbe Seite auf beiden Seiten. */
final class HandPage {
    private final MainActivity a;

    static final String CHOICE = "Ob du die Kinder nur für die Zeit der Betreuung siehst oder fest zur Familie gehörst, entscheiden die Eltern. Für die Familie schicken sie dir eine Einladung.";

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
        a.life.head(page, "Betreuung", T.t("Übergib Kinder an Babysitter, Tagesmutter oder Großeltern, für ein paar Stunden oder jeden Tag. Es genügen QR-Codes von Handy zu Handy, bei der Übergabe und bei der Rückgabe."));
        level();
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
        if (kids) page.addView(Ui.button(a, T.t("Betreuung einrichten"), mine.isEmpty() && theirs.isEmpty(), v -> guard(() -> a.families.way(() -> a.families.join("", eligible()), () -> edit(-1)))), Ui.full(a, 18));
        if (kids && theirs.isEmpty()) page.addView(Ui.button(a, T.t("Ich betreue Kinder"), false, v -> sitting()), Ui.full(a, 8));
        else sitting(page, theirs.isEmpty(), kids ? 8 : 18);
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
        if (Baton.is(t)) {
            coded(page, t, f);
            return;
        }
        boolean joined = who != null && who.count == Person.JOINED;
        String kids = a.families.names(Homes.kids(a, f)), stuck = Sync.blocked(a, f);
        LinearLayout box = box(page, t.title, kids, !stuck.isEmpty() ? stuck : joined || t.state != Hand.HOME ? state(t, true) : T.t("Eingeladen, noch nicht dabei"), !stuck.isEmpty() || t.state != Hand.HOME);
        box.addView(Ui.text(a, T.t("Sieht: {0}", shares(t)), 14, Ui.DIM), Ui.full(a, 4));
        if (!Sync.active(a, f) || !joined) button(box, T.t("Einladung zeigen"), !joined, () -> guard(() -> a.families.invite(f, who.id, false)));
        steps(box, t, joined || t.state != Hand.HOME, x -> step(f, x));
        family(box, t, f);
        button(box, T.t("Ändern"), false, () -> guard(() -> edit(f)));
    }

    /** Der andere Elternteil hat die Betreuung eingerichtet, der Stand kommt über die Familie. */
    private void other(LinearLayout page, Thing t) {
        if (Baton.is(t)) {
            coded(page, t, -1);
            return;
        }
        LinearLayout box = box(page, t.title, Hand.kids(t), state(t, true), t.state != Hand.HOME);
        box.addView(Ui.text(a, T.t("Eingerichtet von {0}. Was du hier änderst, geht über das Handy, auf dem die Betreuung eingerichtet ist.", t.text.isEmpty() ? T.t("dem anderen Elternteil") : t.text), 14, Ui.DIM), Ui.full(a, 4));
        steps(box, t, true, x -> stepOther(t.id, x));
    }

    /** Karte bei den Eltern, wenn alles über QR-Codes läuft. Der andere Elternteil (f < 0) kann dasselbe, nur ändern nicht. */
    private void coded(LinearLayout page, Thing t, int f) {
        LinearLayout box = box(page, t.title, Hand.kids(t), !Baton.ready(t) ? T.t("Noch nicht verbunden") : t.state == Hand.OFFERED ? T.t("Code gezeigt, noch nicht bestätigt") : state(t, true), t.state != Hand.HOME);
        box.addView(Ui.text(a, T.t("Sieht: {0}", shares(t)), 14, Ui.DIM), Ui.full(a, 4));
        if (!Baton.ready(t)) {
            box.addView(Ui.text(a, T.t("Auf dem anderen Handy: Zwergentakt öffnen, „Ich betreue Kinder“, „Meinen Code zeigen“. Den scannst du einmal, danach nie wieder."), 14, Ui.DIM), Ui.full(a, 4));
            button(box, "📷  " + T.t("Code von {0} scannen", t.title), true, () -> guard(a::scanParts));
        } else if (t.state == Hand.HOME) button(box, T.t("Jetzt übergeben"), true, () -> guard(() -> give(t)));
        else if (t.state == Hand.OFFERED) {
            button(box, T.t("Ist angekommen"), true, () -> guard(() -> arrived(t)));
            button(box, T.t("Code noch einmal zeigen"), false, () -> guard(() -> give(t)));
            button(box, T.t("Übergabe abbrechen"), false, () -> guard(() -> apply(t, Hand.HOME)));
        } else {
            button(box, "📷  " + T.t("Rückgabe scannen"), true, () -> guard(a::scanParts));
            button(box, T.t("Ohne Code zurücknehmen"), false, () -> guard(() -> without(t)));
        }
        family(box, t, f);
        if (f >= 0) button(box, T.t("Ändern"), false, () -> guard(() -> edit(f)));
    }

    /** Wer bisher nur betreut, kann ganz zur Familie kommen. */
    private void family(LinearLayout box, Thing t, int f) {
        List<Integer> kids = f < 0 ? eligible() : Homes.kids(a, f);
        if (!a.families.joined(t.title, kids)) button(box, T.t("Fest in die Familie aufnehmen"), false, () -> guard(() -> a.families.join(t.title, kids)));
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
        boolean lent = Sync.lent(a, f);
        if (Hand.there(t)) {
            List<Integer> kids = Homes.kids(a, f);
            if (kids.isEmpty()) box.addView(Ui.text(a, T.t("Die Angaben kommen gleich an."), 14, Ui.DIM), Ui.full(a, 4));
            for (int k : kids) button(box, T.t("{0} öffnen", Children.name(a, k)), t.state == Hand.WITH, () -> {
                a.choose(k);
                a.open(0);
            });
            if (lent) {
                if (t.state == Hand.RETURNING) button(box, T.t("Wurde eingelesen: hier entfernen"), true, () -> finish(f));
                button(box, t.state == Hand.WITH ? T.t("Zurückgeben: Code zeigen") : T.t("Code noch einmal zeigen"), false, () -> giveBack(f));
                if (t.state == Hand.RETURNING) button(box, T.t("Doch noch behalten"), false, () -> stay(f));
            } else if (t.state == Hand.WITH) button(box, T.t("Zurückgeben"), false, () -> step(f, Hand.RETURNING));
            else button(box, T.t("Doch noch behalten"), false, () -> step(f, Hand.WITH));
        }
        if (t.state == Hand.HOME) button(box, T.t("Diese Betreuung beenden"), false, () -> new Popup(a).setTitle(T.t("Diese Betreuung beenden?")).setMessage(lent ? T.t("Die Karte verschwindet hier. Übergeben dir die Eltern später wieder Kinder, scannst du einfach ihren Code.") : T.t("Danach können dir die Eltern die Kinder nur mit einer neuen Einladung übergeben."))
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
        level();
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
        sitting(page, l.isEmpty(), 14);
        a.life.hint(page, T.t("Sobald dir ein Kind übergeben ist, erscheint es hier mit Notfallkarte und Tagesplan."));
        page.addView(Ui.button(a, T.t("Eigenes Kind eintragen"), false, v -> a.editProfile()), Ui.full(a, 18));
        return true;
    }

    // ---------------------------------------------------------------- Nur mit QR-Codes: Eltern

    private void failed() {
        a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
    }

    /** Übernimmt, was der andere Elternteil in der Familie umgestellt hat. */
    private void level() {
        for (int f : Homes.cares(a)) {
            if (Sync.active(a, f) || !giver(f)) continue;
            Store s = new Store(a, f);
            Thing t = Hand.of(s.things);
            if (!Baton.is(t)) continue;
            long at = t.at;
            Sync.mirror(a, f, t);
            if (t.at != at) s.write();
        }
    }

    /** Dieselbe Betreuung steht hier und in jeder Familie der Kinder. */
    private void each(String id, java.util.function.Consumer<Thing> change) {
        List<Integer> all = Homes.cares(a);
        for (int f : Homes.ids(a)) all.add(f);
        for (int f : all) {
            if (!giver(f)) continue;
            Store s = new Store(a, f);
            boolean hit = false;
            for (Thing t : s.things) if (t.kind.equals(Thing.CARE) && t.id.equals(id)) {
                change.accept(t);
                hit = true;
            }
            if (hit) s.write();
        }
    }

    private void apply(Thing t, int state) {
        Hand.step(t, state);
        long at = t.at;
        String log = t.log;
        each(t.id, x -> {
            x.state = state;
            x.at = at;
            x.log = log;
        });
        a.reload();
        a.open(MainActivity.CARE);
        a.handler.postDelayed(a::syncNow, 300);
    }

    /** Das Kind zu einem Platz in der Übergabe, auch auf dem Handy des anderen Elternteils. */
    private int kid(Thing t, String slot) {
        for (int f : Homes.cares(a)) {
            Thing own = giver(f) ? hand(f) : null;
            if (own != null && own.id.equals(t.id)) for (int k : Homes.kids(a, f)) if (Homes.slot(a, f, k).equals(slot)) return k;
        }
        List<String> places = Arrays.asList(Baton.slots(t).getOrDefault(slot, "").split("\\|"));
        for (int k : Children.own(a)) for (int f : Homes.of(a, k)) if (places.contains(Homes.slot(a, f, k))) return k;
        return -1;
    }

    private void slots(int home, Thing t) {
        java.util.Map<String, String> m = new java.util.TreeMap<>();
        for (int k : Homes.kids(a, home)) {
            List<String> l = new ArrayList<>();
            for (int f : Homes.of(a, k)) if (!Homes.slot(a, f, k).isEmpty()) l.add(Homes.slot(a, f, k));
            m.put(Homes.slot(a, home, k), String.join("|", l));
        }
        Baton.slots(t, m);
    }

    private void give(Thing t) {
        for (int f : Homes.cares(a)) {
            Thing own = giver(f) ? hand(f) : null;
            if (own == null || !own.id.equals(t.id)) continue;
            refresh(f, t);
            slots(f, t);
        }
        java.time.LocalDate today = java.time.LocalDate.now(a.zone);
        long from = Hand.from(start(today));
        java.util.Map<String, String> kids = kids(t, from, from, false);
        if (kids.isEmpty()) {
            a.toast(T.t("Bitte wähle mindestens ein Kind."));
            return;
        }
        if (t.state == Hand.HOME || Baton.turn(t).isEmpty()) Baton.begin(t);
        // Der volle und der gekürzte Code gehören zusammen und tragen dieselbe Zeit.
        long at = System.currentTimeMillis();
        Frames.Strip codes;
        Handover.Less less = null;
        try {
            codes = Frames.split(Baton.GIVE, Baton.give(t, kids, at));
            if (codes == null || codes.size() > 1) less = less(t, today, from, at);
        } catch (GeneralSecurityException e) {
            failed();
            return;
        }
        apply(t, Hand.OFFERED);
        Handover.show(a, T.t("Übergabe an {0}", t.title), T.t("{0} tippt auf „Code der Eltern scannen“ und hält die Kamera hierauf. Nur dieses eine Handy kann den Code öffnen, und er gilt eine Stunde. Bestätige erst, wenn die Kinder dort zu sehen sind.", t.title) + "\n\n" + T.t("Prüfzahl zum Vergleichen: {0}", Pact.check(Baton.keys(t)[1])), codes, T.t("Ist angekommen"), () -> arrived(t), less);
    }

    private long start(java.time.LocalDate d) {
        return d.atStartOfDay(a.zone).toInstant().toEpochMilli();
    }

    private java.util.Map<String, String> kids(Thing t, long from, long since, boolean core) {
        java.util.Map<String, String> kids = new java.util.TreeMap<>();
        try {
            for (String slot : Baton.slots(t).keySet()) {
                int k = kid(t, slot);
                if (k < 0) continue;
                Store s = new Store(a, k);
                kids.put(slot, Baton.slim(s.share(Hand.areas(t)), s.marks(), from, since, core));
            }
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
        return kids;
    }

    /** Kürzt nur so weit, bis ein Code genügt. null = auch so nicht zu schaffen. */
    private Handover.Less less(Thing t, java.time.LocalDate today, long from, long at) throws GeneralSecurityException {
        for (int step = 0; step < 9; step++) {
            boolean core = step > 3;
            int days = core ? 9 - step : 5 - step;
            Frames.Strip one = Frames.split(Baton.GIVE, Baton.give(t, kids(t, from, start(today.minusDays(days)), core), at));
            if (one != null && one.size() == 1) return new Handover.Less(one, T.t("Gekürzt, damit ein Code genügt: Schlaf und Tagebuch erst ab {0}.", LifePage.date(today.minusDays(days).toEpochDay())) + (core ? " " + T.t("Gewohnheiten, Sterne, Packliste und Kacheln fehlen.") : ""));
        }
        return null;
    }

    private void arrived(Thing t) {
        apply(t, Hand.WITH);
        a.toast(T.t("Übergeben. Zurück geht es wieder mit einem QR-Code."));
    }

    private void without(Thing t) {
        new Popup(a).setTitle(T.t("Ohne Code zurücknehmen?")).setMessage(T.t("Was {0} eingetragen hat, fehlt euch dann, und die Angaben bleiben auf dem anderen Handy, bis sie dort jemand entfernt. Den Code der Rückgabe kannst du auch später noch scannen.", t.title))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Zurücknehmen"), (d, w) -> apply(t, Hand.HOME)).show();
    }

    /** Wer Kinder dieser Familie betreut. */
    List<String> only(int family) {
        List<String> l = new ArrayList<>();
        for (Thing t : new Store(a, family).things) if (t.kind.equals(Thing.CARE) && !t.title.isEmpty() && !l.contains(t.title)) l.add(t.title);
        return l;
    }

    /** Alle Betreuungen per QR-Code, die Eltern an diesem Handy verwalten. */
    private List<Thing> coded() {
        level();
        List<Integer> mine = Homes.cares(a);
        mine.removeIf(f -> !giver(f) || Sync.ending(a, f));
        List<Thing> l = new ArrayList<>();
        for (int f : mine) if (hand(f) != null) l.add(hand(f));
        l.addAll(mirrored(mine));
        l.removeIf(t -> !Baton.is(t));
        return l;
    }

    /** Der Code der Betreuung ist gelesen. */
    void key(byte[] raw) {
        Pact.Seat seat;
        try {
            seat = Pact.seat(raw);
        } catch (Pact.Wrong e) {
            a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen."));
            return;
        }
        if (eligible().isEmpty()) {
            a.toast(T.t("Das können in eurer Familie nur Eltern ändern."));
            return;
        }
        new Popup(a).setTitle(seat.name.isEmpty() ? T.t("Betreuung verbinden?") : T.t("Mit {0} verbinden?", seat.name))
                .setMessage(T.t("Vergleiche die Prüfzahl mit der auf dem anderen Gerät:\n\n{0}\n\nStimmt sie, kommt der Code wirklich von dort. Noch werden keine Angaben übergeben.", Pact.check(seat.pub)))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Stimmt, verbinden"), (d, w) -> guard(() -> place(seat))).show();
    }

    private void place(Pact.Seat seat) {
        List<Thing> all = coded(), open = new ArrayList<>(all);
        open.removeIf(Baton::ready);
        if (open.size() == 1) {
            bind(open.get(0), seat);
            return;
        }
        if (all.isEmpty()) {
            a.families.way(() -> a.families.join(seat.name, eligible()), () -> edit(-1, seat));
            return;
        }
        List<String> names = new ArrayList<>();
        for (Thing t : all) names.add(t.title + (Baton.ready(t) ? ", " + T.t("neues Handy") : ""));
        names.add(T.t("Neue Betreuung"));
        new Popup(a).setTitle(T.t("Zu wem gehört der Code?")).setItems(names.toArray(new String[0]), (d, i) -> {
            if (i < all.size()) bind(all.get(i), seat);
            else edit(-1, seat);
        }).show();
    }

    private void bind(Thing t, Pact.Seat seat) {
        Baton.connect(t, seat.pub);
        each(t.id, x -> Baton.connect(x, seat.pub));
        a.open(MainActivity.CARE);
        a.handler.postDelayed(a::syncNow, 300);
        if (t.state == Hand.HOME) new Popup(a).setTitle(T.t("Mit {0} verbunden", t.title)).setMessage(T.t("Geht es gleich los? Sonst tippst du später auf „Jetzt übergeben“."))
                .setNegativeButton(T.t("Später"), null).setPositiveButton(T.t("Jetzt übergeben"), (d, w) -> give(t)).show();
    }

    /** Die Rückgabe ist gelesen. */
    void back(byte[] raw) {
        for (Thing t : coded()) {
            Baton.Load l = Baton.read(t, raw);
            if (l == null) continue;
            if (!timely(l)) return;
            if (l.at <= Hand.used(a, t.id, true) || !Baton.awaited(t, l)) {
                new Popup(a).setTitle(T.t("Schon eingelesen")).setMessage(T.t("Diese Rückgabe gilt nicht mehr. Jeder Code zählt nur einmal. Eure Einträge bleiben, wie sie sind.")).setPositiveButton(T.t("Gut"), null).show();
                return;
            }
            java.util.Map<Integer, String> in = new java.util.LinkedHashMap<>();
            try {
                for (java.util.Map.Entry<String, String> e : l.kids.entrySet()) {
                    int k = kid(t, e.getKey());
                    String text = Store.returned(e.getValue(), Hand.areas(t));
                    if (k >= 0 && Store.fits(text)) text = new Store(a, k).guarded(Baton.widen(text, new Store(a, k).marks()), Hand.areas(t), System.currentTimeMillis());
                    if (!Store.fits(text)) throw new org.json.JSONException("");
                    if (k >= 0 && Sync.role(a, k) == Role.PARENT) in.put(k, text);
                }
                for (java.util.Map.Entry<Integer, String> e : in.entrySet()) {
                    Store s = new Store(a, e.getKey());
                    s.merge(e.getValue());
                    ReminderReceiver.schedule(a, s);
                }
            } catch (org.json.JSONException e) {
                a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen."));
                return;
            }
            SleepWidget.update(a);
            boolean now = l.turn.equals(Baton.turn(t));
            Hand.used(a, t.id, true, l.at);
            Baton.redeem(t, l);
            // Eine frühere Rückgabe bringt nur ihre Einträge mit.
            apply(t, now ? Hand.HOME : t.state);
            new Popup(a).setTitle(now ? T.t("Wieder bei euch") : T.t("Einträge übernommen")).setMessage(now ? T.t("Alle Einträge aus der Betreuung sind da: {0}.\n\nAuf dem anderen Handy jetzt „Wurde eingelesen“ antippen, dann verschwinden die Kinder dort.", Hand.kids(t))
                    : T.t("Der Code gehört zu einer früheren Übergabe. Die laufende bleibt, wie sie ist.")).setPositiveButton(T.t("Fertig"), null).show();
            return;
        }
        a.toast(T.t("Diese Rückgabe gehört zu keiner Betreuung auf diesem Handy."));
    }

    // ---------------------------------------------------------------- Nur mit QR-Codes: Betreuung

    private void sitting(LinearLayout page, boolean main, int top) {
        page.addView(Ui.button(a, "📷  " + T.t("Code der Eltern scannen"), main, v -> a.scanParts()), Ui.full(a, top));
        page.addView(Ui.button(a, T.t("Meinen Code zeigen"), false, v -> mine()), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Einladung mit Datei annehmen"), false, v -> a.families.invited()), Ui.full(a, 8));
    }

    private void sitting() {
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("1. Zeige den Eltern deinen Code, das braucht es nur beim ersten Mal.\n2. Scanne ihren Code, wenn sie dir die Kinder übergeben.\n3. Am Ende zeigst du den Code der Rückgabe."), 15, Ui.TEXT));
        AlertDialog[] d = new AlertDialog[1];
        String[] names = {T.t("Meinen Code zeigen"), "📷  " + T.t("Code der Eltern scannen"), T.t("Einladung mit Datei annehmen")};
        Runnable[] go = {this::mine, a::scanParts, a.families::invited};
        for (int i = 0; i < names.length; i++) {
            Runnable next = go[i];
            box.addView(Ui.button(a, names[i], i < 2, v -> {
                d[0].dismiss();
                next.run();
            }), Ui.full(a, i == 0 ? 14 : 8));
        }
        d[0] = new Popup(a).setTitle(T.t("Ich betreue Kinder")).setView(box).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Der eigene Schlüssel, damit Eltern nur für dieses Handy verschlüsseln. Er verrät nichts über andere Familien. */
    void mine() {
        try {
            byte[] pub = Sync.sitter(a)[1];
            Handover.show(a, T.t("Mein Code für die Betreuung"), T.t("Die Eltern öffnen Orga, „Beta-Module“, „Betreuung“, richten dich ein und scannen diesen Code. Das ist nur beim ersten Mal nötig.") + "\n\n" + T.t("Prüfzahl zum Vergleichen: {0}", Pact.check(pub)),
                    Frames.split(Baton.KEY, Pact.ask(pub, Sync.self(a), a.store.me)), "📷  " + T.t("Weiter: Code der Eltern scannen"), a::scanParts);
        } catch (GeneralSecurityException e) {
            failed();
        }
    }

    private int lent(Baton.Load l) {
        for (int f : Homes.cares(a)) {
            Thing t = Sync.lent(a, f) ? hand(f) : null;
            if (t != null && t.id.equals(l.id) && Arrays.equals(Baton.to(t), l.from)) return f;
        }
        return -1;
    }

    /** false = abgelaufen oder aus einer App, die das noch nicht kennt. Dann steht schon ein Hinweis da. */
    private boolean timely(Baton.Load l) {
        if (l.fresh(System.currentTimeMillis())) return true;
        new Popup(a).setTitle(l.at == 0 ? T.t("Bitte erst aktualisieren") : T.t("Code abgelaufen")).setMessage(l.at == 0 ? T.t("Der Code kommt aus einer älteren Version. Aktualisiere Zwergentakt auf dem anderen Handy und zeige den Code dort noch einmal.")
                : T.t("Ein Code gilt nur eine Stunde. Lass ihn auf dem anderen Handy noch einmal zeigen. Hilft das nicht, geht auf einem der beiden Handys die Uhr falsch.")).setPositiveButton(T.t("Gut"), null).show();
        return false;
    }

    /** Das Paar, mit dem sich die Übergabe öffnen lässt, null = für ein anderes Handy. */
    private byte[][] opens(byte[] raw) throws GeneralSecurityException {
        List<byte[][]> all = new ArrayList<>();
        for (int f : Homes.cares(a)) {
            Thing t = Sync.lent(a, f) ? hand(f) : null;
            if (Baton.is(t)) all.addAll(Baton.pairs(t));
        }
        all.addAll(Sync.sitters(a));
        for (byte[][] k : all) try {
            Baton.read(k, raw);
            return k;
        } catch (Pact.Wrong e) {
            // Vielleicht das nächste.
        }
        return null;
    }

    /** Die Übergabe der Eltern ist gelesen. */
    void take(byte[] raw) {
        Baton.Load l;
        byte[][] key;
        try {
            key = opens(raw);
            if (key == null) throw new Pact.Wrong();
            l = Baton.read(key, raw);
        } catch (Pact.Wrong e) {
            a.toast(T.t("Diese Übergabe ist für ein anderes Handy. Zeige den Eltern zuerst deinen Code."));
            return;
        } catch (GeneralSecurityException e) {
            failed();
            return;
        }
        if (!timely(l)) return;
        for (String text : l.kids.values()) if (!Store.fits(text)) {
            a.toast(T.t("Diesen Code kennt die App nicht. Vielleicht braucht sie ein Update."));
            return;
        }
        int f = lent(l);
        Thing now = f < 0 ? null : hand(f);
        boolean here = now != null && Hand.there(now) && Baton.turn(now).equals(l.turn);
        long used = Hand.used(a, l.id, false);
        if (l.at < used || l.at == used && !here) {
            new Popup(a).setTitle(T.t("Schon benutzt")).setMessage(T.t("Diese Übergabe gilt nicht mehr, jeder Code zählt nur einmal. Lass dir von den Eltern einen neuen zeigen.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        if (here) {
            adopt(l, key);
            a.toast(T.t("Angaben aktualisiert."));
            return;
        }
        Thing t = Hand.make("", l.parents);
        Hand.line(t, "areas", l.areas);
        new Popup(a).setTitle(T.t("Möchtest du übernehmen?")).setMessage(l.names + (l.parents.isEmpty() ? "" : "\n" + T.t("Eltern: {0}", l.parents)) + "\n\n" + T.t("Du siehst: {0}", shares(t))
                + (f >= 0 ? "" : "\n\n" + T.t("Das sind neue Eltern. Vergleiche die Prüfzahl mit der auf ihrem Handy:\n\n{0}", Pact.check(l.from))))
                .setNegativeButton(T.t("Ablehnen"), null).setPositiveButton(T.t("Ja, ich übernehme"), (d, w) -> adopt(l, key)).show();
    }

    private void adopt(Baton.Load l, byte[][] key) {
        Hand.used(a, l.id, false, l.at);
        int f = lent(l);
        if (f < 0) f = Homes.addCare(a, "");
        Store s = new Store(a, f);
        Thing t = Hand.of(s.things);
        if (t == null) {
            t = Hand.make(l.who, l.parents);
            t.id = l.id;
            Baton.start(t);
            Baton.connect(t, l.from);
            s.things.add(t);
        }
        // Jede Familie bekommt ein eigenes Paar. Das für neue Familien wird danach ersetzt.
        Baton.own(t, key, true);
        Sync.sitterUsed(a, key[1]);
        t.title = l.who;
        t.text = l.parents;
        Hand.line(t, "kids", l.names);
        Hand.line(t, "areas", l.areas);
        if (!Hand.there(t)) Baton.since(t, System.currentTimeMillis());
        Baton.turn(t, l.turn);
        if (t.state != Hand.WITH) Hand.step(t, Hand.WITH);
        s.write();
        Sync.lent(a, f, Hand.areas(t));
        java.util.Map<String, Integer> here = new java.util.HashMap<>();
        for (int k : Homes.kids(a, f)) here.put(Homes.slot(a, f, k), k);
        int first = -1;
        for (java.util.Map.Entry<String, String> e : l.kids.entrySet()) {
            Integer k = here.remove(e.getKey());
            int same = k == null ? Circle.same(a, f, e.getValue()) : -1;
            if (same >= 0) Homes.join(a, f, k = same, e.getKey());
            if (k == null) {
                k = Children.append(a);
                Homes.join(a, f, k, e.getKey());
                new Store(a, k).yieldProfile();
            }
            Store kid = new Store(a, k);
            try {
                // Eigene Einträge aus dieser Betreuung kommen mit kurzer Kennung zurück.
                kid.merge(Baton.widen(e.getValue(), kid.marks()));
            } catch (org.json.JSONException x) {
                // Vorher mit Store.fits geprüft.
                throw new IllegalStateException(x);
            }
            ReminderReceiver.schedule(a, kid);
            if (first < 0) first = k;
        }
        // Diese Kinder gehören nicht mehr zur Übergabe.
        for (int k : here.values()) drop(k);
        int blank = Children.blank(a);
        if (blank >= 0) Children.remove(a, blank);
        Children.select(a, first);
        a.start.finish();
        a.reload();
        SleepWidget.update(a);
        a.open(MainActivity.CARE);
        a.askNotifications();
    }

    private void drop(int k) {
        Children.leave(a, k);
        SleepNote.cancel(a, k);
    }

    private void giveBack(int f) {
        Store s = new Store(a, f);
        Thing t = Hand.of(s.things);
        java.util.Map<String, String> kids = new java.util.TreeMap<>();
        try {
            for (int k : Homes.kids(a, f)) kids.put(Homes.slot(a, f, k), Store.returned(new Store(a, k).share(Hand.areas(t), Baton.since(t)), Hand.areas(t)));
            Frames.Strip codes = Frames.split(Baton.BACK, Baton.back(t, Baton.own(t) ? Baton.keys(t) : Sync.sitter(a), kids, System.currentTimeMillis()));
            s.write();
            stay(f, Hand.RETURNING);
            Handover.show(a, T.t("Rückgabe an die Eltern"), T.t("Die Eltern tippen auf „Rückgabe scannen“ und halten ihre Kamera hierauf. Erst wenn ihr Handy die Rückgabe bestätigt, entfernst du die Kinder hier."), codes, T.t("Wurde eingelesen"), () -> finish(f));
        } catch (GeneralSecurityException e) {
            failed();
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void stay(int f) {
        stay(f, Hand.WITH);
    }

    private void stay(int f, int state) {
        Store s = new Store(a, f);
        Hand.step(Hand.of(s.things), state);
        s.write();
        a.open(MainActivity.CARE);
    }

    private void finish(int f) {
        new Popup(a).setTitle(T.t("Haben die Eltern die Rückgabe?")).setMessage(T.t("Auf ihrem Handy steht dann „Wieder bei euch“. Danach verschwinden die Kinder und alle Einträge von diesem Handy. Das lässt sich nicht zurückholen."))
                .setNegativeButton(T.t("Noch nicht"), null).setPositiveButton(T.t("Ja, hier entfernen"), (d, w) -> {
                    for (int k : Homes.kids(a, f)) drop(k);
                    a.reload();
                    SleepWidget.update(a);
                    Store s = new Store(a, f);
                    Baton.forget(Hand.of(s.things));
                    s.write();
                    stay(f, Hand.HOME);
                }).show();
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
        edit(f, null);
    }

    /** seat = der Code der Person ist schon gelesen. */
    private void edit(int f, Pact.Seat seat) {
        List<Integer> all = eligible(), in = f < 0 ? all.size() == 1 ? all : new ArrayList<>() : Homes.kids(a, f);
        Thing now = f < 0 ? null : hand(f);
        Collection<String> on = now == null ? Hand.USUAL : Hand.areas(now);
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Wer betreut?"), 14, Ui.DIM));
        EditText name = a.field(T.t("Name, zum Beispiel Tanja"), now != null ? now.title : seat == null ? "" : seat.name);
        box.addView(name, Ui.full(a, 4));
        box.addView(Ui.text(a, T.t("Welche Kinder?"), 14, Ui.DIM), Ui.full(a, 14));
        List<CheckBox> kids = new ArrayList<>(), areas = new ArrayList<>();
        for (int k : all) kids.add(check(box, Children.name(a, k), in.contains(k)));
        box.addView(Ui.text(a, T.t("Was soll die Betreuung sehen?"), 14, Ui.DIM), Ui.full(a, 14));
        CheckBox fixed = check(box, T.t("Notfallkarte und Nummern"), true);
        fixed.setEnabled(false);
        for (int i = 0; i < Hand.AREAS.length; i++) areas.add(check(box, area(i), on.contains(Hand.AREAS[i])));
        box.addView(Ui.text(a, T.t("Vom Tagebuch sind es nur die letzten sieben Tage. Familienpinnwand, Einkauf, Taschengeld und Album bleiben immer bei euch."), 14, Ui.DIM), Ui.full(a, 8));
        int[] way = {0};
        if (now == null && seat == null) {
            box.addView(Ui.text(a, T.t("Wie übergebt ihr?"), 14, Ui.DIM), Ui.full(a, 14));
            box.addView(Ui.choice(a, new String[] {T.t("Nur QR-Codes"), T.t("Gemeinsame Datei")}, 0, i -> way[0] = i), Ui.full(a, 6));
            box.addView(Ui.text(a, T.t("QR-Codes: ohne Konto und ohne Internet, aber beide Handys sind bei Übergabe und Rückgabe nebeneinander. Gemeinsame Datei: Ihr seht unterwegs, was eingetragen wird."), 14, Ui.DIM), Ui.full(a, 6));
        }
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
            save(f, who, chosen, gives, now == null ? way[0] == 0 : Baton.is(now), seat);
        });
    }

    private void save(int f, String who, List<Integer> kids, Set<String> areas, boolean coded, Pact.Seat seat) {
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
        if (coded) {
            if (fresh) Baton.start(t);
            slots(home, t);
        }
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
        if (coded && fresh && seat != null) bind(hand(home), seat);
        else if (coded && fresh) new Popup(a).setTitle(T.t("Jetzt den Code von {0} scannen", who)).setMessage(T.t("Auf dem anderen Handy: Zwergentakt öffnen, „Ich betreue Kinder“, „Meinen Code zeigen“. Den scannst du einmal, danach nie wieder."))
                .setNegativeButton(T.t("Später"), null).setPositiveButton(T.t("Code scannen"), (d, w) -> a.scanParts()).show();
        else if (coded && Hand.there(t)) a.toast(T.t("Gilt ab der nächsten Übergabe."));
        else if (fresh) a.families.invite(home, person(s).id, false);
        else a.handler.postDelayed(a::syncNow, 300);
    }

    private void end(int f, Thing t) {
        new Popup(a).setTitle(T.t("{0} entfernen?", t.title)).setMessage(Hand.there(t) ? T.t("Die Kinder sind gerade dort. Nimm sie besser erst zurück, sonst gehen Einträge verloren, die noch nicht abgeglichen sind.")
                : Baton.is(t) ? T.t("Für eine neue Übergabe richtest du die Betreuung dann noch einmal ein.") : T.t("Danach braucht {0} eine neue Einladung, um eure Kinder wieder zu übernehmen.", t.title))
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
