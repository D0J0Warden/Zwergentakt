package app.zwergentakt;

import android.app.AlertDialog;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Beta: die Seite für Kita, Schule und andere Organisationen. Kinder und Dokumente gleichen sich nur mit den eigenen Geräten ab, siehe Place. */
final class PlacePage {
    private final MainActivity a;

    PlacePage(MainActivity a) {
        this.a = a;
    }

    /** null = auf diesem Gerät gibt es keine Organisation. */
    private Store home() {
        int f = Homes.org(a);
        if (f < 0) return null;
        String now = Store.raw(a, f);
        // Bei Tausenden Kindern dauert das Laden, deshalb nur, wenn sich etwas geändert hat.
        if (kept != null && kept.id == f && now.equals(stand) && kept.role == Sync.role(a, f)) return kept;
        kept = new Store(a, f);
        stand = now;
        Place.tidy(kept.things);
        return kept;
    }

    private Store kept;
    private String stand = "";
    /** Ab so vielen Kindern gibt es Suche und eingeklappte Gruppen. */
    private static final int MANY = 40;
    /** Aufgeklappte Gruppen und der Suchtext, beides bleibt beim Neuzeichnen. */
    private final Set<String> open = new HashSet<>();
    private String wanted = "";

    /** Zeigt den Anfang einer langen Liste, der Rest kommt auf Tipp. */
    private <E> void some(LinearLayout page, List<E> all, java.util.function.BiConsumer<LinearLayout, E> draw) {
        some(page, all, MANY, draw);
    }

    private <E> void some(LinearLayout page, List<E> all, int first, java.util.function.BiConsumer<LinearLayout, E> draw) {
        LinearLayout list = Ui.column(a);
        page.addView(list);
        int[] at = {0};
        TextView next = Ui.button(a, "", false, null);
        Runnable more = () -> {
            for (int end = Math.min(all.size(), at[0] + (at[0] == 0 ? first : MANY)); at[0] < end; at[0]++) draw.accept(list, all.get(at[0]));
            next.setText(T.t("Weitere anzeigen: {0}", all.size() - at[0]));
            next.setVisibility(at[0] < all.size() ? android.view.View.VISIBLE : android.view.View.GONE);
        };
        next.setOnClickListener(v -> more.run());
        page.addView(next, Ui.full(a, 8));
        more.run();
    }

    private EditText search(LinearLayout box, String text, Runnable then) {
        EditText e = a.field(T.t("Kind suchen"), text);
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                then.run();
            }
        });
        box.addView(e, Ui.full(a, 8));
        return e;
    }

    private static List<Thing> matching(List<Thing> kids, String text) {
        String q = text.trim().toLowerCase(java.util.Locale.ROOT);
        List<Thing> l = new ArrayList<>();
        for (Thing p : kids) if (p.title.toLowerCase(java.util.Locale.ROOT).contains(q)) l.add(p);
        return l;
    }

    /** Kinder zum Ankreuzen. chosen ändert sich dabei. */
    private void pick(LinearLayout box, Store s, Set<String> chosen, String own) {
        List<Thing> kids = Place.pupils(s.things);
        Map<String, Thing> groups = new java.util.HashMap<>();
        for (Thing g : Place.groups(s.things)) groups.put(g.id, g);
        LinearLayout list = Ui.column(a);
        EditText[] field = new EditText[1];
        TextView count = Ui.text(a, "", 14, Ui.DIM);
        Runnable say = () -> count.setText(T.t("{0} ausgewählt", chosen.size()));
        Runnable draw = () -> {
            list.removeAllViews();
            List<Thing> found = field[0] == null ? kids : matching(kids, LifePage.get(field[0]));
            // Was schon angekreuzt ist, steht oben.
            if (field[0] != null) found.sort((x, y) -> Boolean.compare(chosen.contains(y.id), chosen.contains(x.id)));
            some(list, found, (to, p) -> {
                Thing g = groups.get(p.text);
                Handover.check(a, to, p.title + (g == null || g.id.equals(own) ? "" : ", " + Place.label(g)), chosen.contains(p.id)).setOnCheckedChangeListener((v, on) -> {
                    if (on) chosen.add(p.id);
                    else chosen.remove(p.id);
                    say.run();
                });
            });
        };
        if (kids.size() > MANY) {
            field[0] = search(box, "", draw);
            box.addView(count, Ui.full(a, 4));
        }
        box.addView(list);
        say.run();
        draw.run();
    }

    /** Was dieses Gerät im Team darf, siehe Place. */
    private boolean can(Store s, int right) {
        return (rights(s) & right) != 0;
    }

    private int rights(Store s) {
        return s.role == Role.PARENT ? Place.ALL : Place.rights(Person.mine(s.things, Sync.self(a)));
    }

    /** Der eigene Name im Team, getrennt von dem in der Familie. */
    String me() {
        Store s = home();
        Thing t = s == null ? null : Homes.self(a, s);
        return t == null ? "" : t.title;
    }

    void me(String name) {
        Store s = home();
        Thing t = s == null || name.isEmpty() ? null : Homes.self(a, s);
        if (t == null) return;
        t.title = name;
        changed(s);
    }

    private static final String ONLY = "So sieht dich nur das Team. In deiner Familie heißt du weiter wie bisher.";

    private EditText own() {
        EditText e = a.field(T.t("Dein Name im Team, zum Beispiel Frau Sommer"), "");
        e.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(40)});
        return e;
    }

    private static String clean(EditText e) {
        return Pact.clean(LifePage.get(e), 40).replace('\n', ' ');
    }

    /** Ob der Code einer Familie für die Organisation auf diesem Gerät ist und es ihn lesen darf. */
    boolean opens(byte[] raw) {
        Store s = home();
        Thing org = s == null ? null : Place.org(s.things);
        if (org == null || !can(s, Place.SCAN)) return false;
        try {
            Pact.take(Place.keys(org), raw);
            return true;
        } catch (Pact.Wrong e) {
            return false;
        }
    }

    /** Wer Familie und Organisation auf einem Gerät hat, wechselt oben mit einem Tipp. */
    void switcher(LinearLayout page, boolean org) {
        int f = Homes.org(a);
        if (f < 0 || !a.store.hasBirthDay || a.store.role == Role.CHILD) return;
        Store s = home();
        Thing t = Place.org(s.things);
        LinearLayout row = Ui.choice(a, new String[] {"🏠 " + T.t("Familie"), (t == null ? "🏫" : sign(t)) + " " + (t == null ? T.t("Organisation") : t.title)}, org ? 1 : 0, i -> {
            if (i == 1 && !org) a.open(MainActivity.ORG);
            if (i == 0 && org) a.open(0);
        });
        LinearLayout.LayoutParams p = Ui.full(a, 10);
        p.bottomMargin = Ui.dp(a, 10);
        page.addView(row, p);
    }

    private static String sign(Thing org) {
        return Place.EMOJI[Math.max(0, Math.min(org.state, Place.EMOJI.length - 1))];
    }

    /** Ein Brief von zu Hause, siehe Mail. Nur mit dem Recht, Codes von Familien zu lesen. */
    Post.Served serve(byte[] raw, boolean answer) throws Pact.Wrong {
        Store s = home();
        if (s == null || Place.org(s.things) == null || !can(s, Place.SCAN)) throw new Pact.Wrong();
        Post.Served r = Post.serve(s.things, raw, answer, System.currentTimeMillis());
        if (r.changed()) changed(s);
        return r;
    }

    /** Der Stand für den Versand. stacks bekommt, was in der Cloud liegen soll, null = egal. */
    List<Thing> things(Map<String, Post.Stack> stacks) {
        Store s = new Store(a, Homes.org(a));
        if (stacks != null) stacks.putAll(Post.stacks(s.things, System.currentTimeMillis()));
        return s.things;
    }

    void onion(String address) {
        Store s = home();
        Thing org = s == null ? null : Place.org(s.things);
        if (org == null || Post.onion(Post.way(org)).equals(address)) return;
        Post.onion(org, address, System.currentTimeMillis());
        changed(s);
    }

    private void changed(Store s) {
        a.changed(s);
        kept = null;
        a.handler.postDelayed(a::syncNow, 300);
    }

    private void guard(Runnable then) {
        ParentLock.guard(a, ParentLock.FAMILY, then);
    }

    private static String kind(Thing org) {
        return T.t(Place.KINDS[org.state >= 0 && org.state < Place.KINDS.length ? org.state : Place.KINDS.length - 1]);
    }

    // ---------------------------------------------------------------- Seite

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        switcher(page, true);
        body(page);
    }

    /** Auf „Heute“, wenn auf diesem Gerät kein eigenes Kind eingetragen ist. true = gezeichnet. */
    boolean only(LinearLayout page) {
        if (Homes.org(a) < 0) return false;
        body(page);
        page.addView(Ui.button(a, T.t("Eigenes Kind eintragen"), false, v -> a.editProfile()), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Einladung in eine Familie annehmen"), false, v -> a.families.invited()), Ui.full(a, 8));
        a.life.hint(page, T.t("Familie und Organisation gehen auf demselben Gerät. Beides bleibt getrennt, mit eigenen Dateien, Personen und Rechten."));
        return true;
    }

    private void body(LinearLayout page) {
        a.life.head(page, Place.NAME, T.t("Für Kitas, Schulen, Vereine und andere. Familien geben euch Angaben per QR-Code, und ihr gebt ihnen Dokumente auf demselben Weg."));
        Handover.beta(a, page);
        a.life.hint(page, T.t("Private und geschäftliche Nutzung sind gleichgestellt: Auch Einrichtungen nutzen die aktuellen Versionen kostenlos."));
        Store s = home();
        if (s == null) {
            intro(page);
            return;
        }
        Thing org = Place.org(s.things);
        String stuck = Sync.problem(a, s.id);
        if (org == null) {
            a.life.hint(page, Sync.locked(a, s.id) ? T.t("Dieses Gerät gehört nicht mehr zu dieser Organisation. Kinder und Dokumente sind hier entfernt.") : stuck.isEmpty() ? T.t("Wird gerade geladen.") : stuck);
            page.addView(Ui.button(a, T.t("Von diesem Gerät entfernen"), false, v -> leave(s.id)), Ui.full(a, 10));
            return;
        }
        boolean lead = s.role == Role.PARENT;
        a.life.line(page, Look.sign(a, sign(org), 44), org.title, kind(org), lead ? T.t("Ändern") : "", !lead ? null : () -> guard(this::rename));
        boolean ready = Place.ready(s.things);
        if (!ready) missing(page, s, lead);
        if (can(s, Place.SCAN)) page.addView(Ui.button(a, "📷  " + T.t("Code einer Familie scannen"), ready, v -> {
            if (!ready && Place.pupils(s.things).isEmpty()) locked();
            else guard(a::scanParts);
        }), Ui.full(a, 14));
        page.addView(Ui.button(a, "🔗  " + T.t("Verbindungscode zeigen"), false, v -> connect(org)), Ui.full(a, 8));
        List<Thing> old = Place.old(s.things, System.currentTimeMillis());
        if (!old.isEmpty() && can(s, Place.ERASE)) {
            List<String> names = new ArrayList<>();
            for (Thing t : old) if (names.size() < 8) names.add(t.title);
            a.life.hint(page, "🗑️ " + T.t("Braucht ihr das noch? Seit einem Jahr ohne neue Angaben: {0}", String.join(", ", names) + (old.size() > 8 ? " …" : "")));
        }
        groups(page, s, can(s, Place.GROUPS));
        kids(page, s);
        documents(page, s);
        team(page, s, lead, stuck);
        post(page, org, lead);
        page.addView(Ui.title(a, T.t("Gut zu wissen")));
        a.life.hint(page, T.t("Angaben und Dokumente wandern als verschlüsselte QR-Codes von Bildschirm zu Kamera. Nur wenn ihr es einschaltet und die Familie zustimmt, geht es auch von zu Hause, ebenso verschlüsselt. Eure eigenen Geräte gleichen sich ebenso per QR-Code ab, direkt im selben WLAN oder, wenn ihr das wählt, über eure eigene verschlüsselte Datei."));
        page.addView(Ui.button(a, "🛡️  " + T.t("Datenschutz in eurer Organisation"), false, v -> privacy()), Ui.full(a, 10));
        page.addView(Ui.button(a, T.t("Organisation von diesem Gerät entfernen"), false, v -> leave(s.id)), Ui.full(a, 18));
    }

    /** Was die App nicht abnehmen kann. Quellen stehen in INFOBLATT-DATENSCHUTZ.md. */
    private void privacy() {
        LinearLayout box = a.life.form();
        a.start.point(box, "🏛️", T.t("Wer verantwortlich ist"), T.t("Eure Organisation, bei Kitas und Schulen meist der Träger. Der Entwickler der App bekommt keine Daten. Klärt den Einsatz vorher mit Leitung, Träger und Datenschutzbeauftragten, auch ob eine Datenschutz-Folgenabschätzung nötig ist."));
        a.start.point(box, "📝", T.t("Familien informieren"), T.t("Sagt den Familien vorher, wer die Angaben bekommt, wofür und wie lange. Mitmachen ist freiwillig, Papier muss weiter möglich sein. Für Angaben zur Gesundheit klärt die Rechtsgrundlage, je nach Träger braucht ihr eine ausdrückliche Einwilligung."));
        a.start.point(box, "🔎", T.t("Nur, was nötig ist"), T.t("Fragt nur nach Angaben, die ihr wirklich braucht. Gebt im Team jeder Person nur die Rechte, die sie für ihre Arbeit braucht."));
        a.start.point(box, "📱", T.t("Eigene Geräte der Organisation"), T.t("Nehmt keine privaten Handys. Schützt die Geräte mit einer Bildschirmsperre und Zwergentakt zusätzlich mit der Elternsperre."));
        a.start.point(box, "🔳", T.t("Am sparsamsten ohne Datei"), T.t("Gleicht ihr euch per QR-Code oder direkt im selben WLAN ab, bleibt alles auf euren Geräten. Bei einer gemeinsamen Datei liegt sie verschlüsselt bei dem Anbieter, den ihr aussucht. Klärt, ob ihr mit ihm einen Vertrag zur Auftragsverarbeitung braucht."));
        a.start.point(box, "📮", T.t("Post von zu Hause"), T.t("Bleibt aus, bis ihr sie einschaltet. Eure Cloud oder euer Matrix-Server sieht Zeit, Größe und Absenderadresse, aber keinen Inhalt. Nehmt nur Anbieter, mit denen ihr einen Vertrag habt, und nennt den Weg in eurer Information für die Familien."));
        a.start.point(box, "🗑️", T.t("Löschen"), T.t("Löscht Kinder, die nicht mehr kommen, und erledigte Dokumente. Sie landen nicht im Papierkorb und verschwinden beim nächsten Abgleich auch auf den anderen Geräten. Nach einem Jahr ohne neue Angaben fragt die App nach."));
        a.start.point(box, "💾", T.t("Sicherungen"), T.t("Eure Organisation steht nur in Sicherungen mit eigenem Passwort. In der lesbaren Kopie fehlt sie immer."));
        a.start.point(box, "🚨", T.t("Wenn ein Gerät verloren geht"), T.t("Entfernt es im Team und sagt sofort eurem Träger Bescheid. Eine Meldung an die Datenschutzaufsicht kann innerhalb von 72 Stunden nötig sein. Das verlorene Gerät behält den bisherigen Schlüssel eurer Organisation. Nehmt danach einen neuen, die App fragt beim Entfernen. Dann scannen die Familien euren Verbindungscode einmal neu."));
        a.life.hint(box, T.t("Diese Hinweise ersetzen keine Rechtsberatung."));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        new Popup(a).setTitle(T.t("Datenschutz in eurer Organisation")).setView(scroll).setPositiveButton(T.t("Gut"), null).show();
    }

    /** Ohne zweiten Admin nimmt die Organisation keine Kinder auf. */
    private void missing(LinearLayout page, Store s, boolean lead) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        box.addView(Look.heading(a, "🔑", T.t("Ein zweiter Admin fehlt noch")));
        box.addView(Ui.text(a, T.t(WHY), 15, Ui.DIM), Ui.full(a, 8));
        Thing open = null;
        for (Thing t : Person.all(s.things)) if (t.state == Role.PARENT && t.count == Person.INVITED) open = t;
        Thing asked = open;
        if (open != null) box.addView(Ui.text(a, T.t("{0} ist eingeladen, aber noch nicht dabei.", open.title), 15, Ui.ACCENT), Ui.full(a, 8));
        if (lead) box.addView(Ui.button(a, open == null ? T.t("Zweiten Admin hinzufügen") : T.t("Einladung zeigen"), true, v -> guard(() -> {
            if (asked == null) add(true);
            else a.families.invite(s.id, asked.id, false);
        })), Ui.full(a, 12));
        page.addView(box, Ui.full(a, 14));
    }

    private static final String WHY = "Eine Organisation braucht mindestens zwei Admins mit eigenem Gerät, bevor sie neue Kinder aufnimmt. So kommt ihr auch dann an alles heran, wenn ein Gerät oder eine Person ausfällt. Nehmt dafür zwei verschiedene Menschen.";

    private void locked() {
        new Popup(a).setTitle(T.t("Ein zweiter Admin fehlt noch")).setMessage(T.t(WHY)).setPositiveButton(T.t("Gut"), null).show();
    }

    private void intro(LinearLayout page) {
        page.addView(new android.view.View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
        points(page);
        page.addView(Ui.button(a, T.t("Organisation anlegen"), true, v -> guard(() -> create(() -> a.open(MainActivity.ORG)))), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Einem Team beitreten"), false, v -> enter()), Ui.full(a, 8));
        a.life.hint(page, T.t("Bist du Mutter oder Vater? Dann öffne in Orga „Kita und Schule per QR-Code“."));
    }

    /** Auch auf der Seite der Einrichtung. */
    void points(LinearLayout page) {
        a.start.point(page, "🔗", T.t("Einmal verbinden"), T.t("Ihr zeigt euren Verbindungscode, die Familie scannt ihn. Darin stehen nur euer Name und euer öffentlicher Schlüssel."));
        a.start.point(page, "🧒", T.t("Familie wählt aus"), T.t("Die Familie bestimmt, welche Angaben ihr bekommt, und zeigt sie als verschlüsselten QR-Code. Nur eure Organisation kann ihn öffnen."));
        a.start.point(page, "✉️", T.t("Dokumente zurückgeben"), T.t("Elternbriefe, Termine, Schließtage oder Einverständnisse schreibt ihr in der App und zeigt sie als QR-Code, für ein Kind, eine Gruppe oder alle."));
        a.start.point(page, "🔑", T.t("Zwei Admins und eigene Rechte"), T.t("Kinder nehmt ihr auf, sobald zwei Admins dabei sind. Für alle anderen im Team legen Admins einzeln fest, was sie dürfen."));
        a.start.point(page, "📱", T.t("Mehrere Geräte"), T.t("Das Team arbeitet auf mehreren Handys oder Computern mit denselben Kindern und Dokumenten."));
    }

    // ---------------------------------------------------------------- Anlegen

    void create(Runnable done) {
        if (Homes.org(a) >= 0) {
            done.run();
            return;
        }
        String[] own = {""};
        form(null, own, (name, kind) -> {
            try {
                Thing org = Place.create(name, kind, System.currentTimeMillis());
                int f = Homes.addOrg(a, name);
                Store s = new Store(a, f);
                Homes.self(a, s).title = own[0];
                s.things.add(org);
                s.write();
                done.run();
            } catch (GeneralSecurityException e) {
                a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
            }
        });
    }

    /** own nimmt beim Anlegen den eigenen Namen auf. */
    private void form(Thing now, String[] own, java.util.function.ObjIntConsumer<String> done) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Kita Sonnenschein"), now == null ? "" : now.title);
        name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(60)});
        int[] kind = {now == null ? 0 : now.state};
        String[] names = new String[Place.KINDS.length];
        for (int i = 0; i < names.length; i++) names[i] = Place.EMOJI[i] + " " + T.t(Place.KINDS[i]);
        box.addView(Ui.text(a, T.t("Wie heißt eure Einrichtung? Diesen Namen sehen die Familien."), 14, Ui.DIM));
        box.addView(name, Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Was seid ihr?"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.grid(a, names, kind[0], i -> kind[0] = i), Ui.full(a, 6));
        EditText mine = own();
        if (own != null) {
            box.addView(Ui.text(a, T.t("Wie möchtest du in der Organisation heißen?"), 14, Ui.DIM), Ui.full(a, 14));
            box.addView(mine, Ui.full(a, 6));
            box.addView(Ui.text(a, T.t(ONLY), 14, Ui.DIM), Ui.full(a, 4));
        }
        AlertDialog d = a.life.show(now == null ? T.t("Organisation anlegen") : T.t("Organisation"), box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = Pact.clean(LifePage.get(name), 60);
            if (s.isEmpty()) {
                a.toast(T.t("Bitte gib einen Namen ein."));
                return;
            }
            if (own != null) {
                own[0] = clean(mine);
                if (own[0].isEmpty()) {
                    a.toast(T.t("Bitte gib auch deinen eigenen Namen ein."));
                    return;
                }
            }
            d.dismiss();
            done.accept(s, kind[0]);
        });
    }

    private void rename() {
        Thing org = Place.org(home().things);
        form(org, null, (name, kind) -> {
            Store s = home();
            Thing t = Place.org(s.things);
            t.title = name;
            t.state = kind;
            changed(s);
            Homes.name(a, s.id, name);
        });
    }

    private void connect(Thing org) {
        Handover.show(a, T.t("Verbindungscode"), T.t("Die Familie öffnet in Zwergentakt „Kita und Schule per QR-Code“ und scannt diesen Code. Er enthält nur euren Namen und den öffentlichen Schlüssel.\n\nPrüfzahl, auf beiden Geräten gleich: {0}", Pact.check(Place.keys(org)[1])), Place.code(org));
    }

    private void leave(int f) {
        boolean shared = Sync.active(a, f) || Sync.paired(a, f);
        List<Thing> team = Life.of(new Store(a, f).things, Thing.PERSON);
        team.removeIf(t -> t.count != Person.JOINED);
        if (shared && !Sync.locked(a, f) && Sync.role(a, f) == Role.PARENT && Place.admins(team) == 1 && team.size() > 1) {
            a.toast(T.t("Du bist der letzte Admin. Bitte mache vorher jemand anderen aus dem Team zum Admin."));
            return;
        }
        guard(() -> new Popup(a).setTitle(T.t("Organisation entfernen?"))
                .setMessage(shared ? T.t("Kinder und Dokumente verschwinden von diesem Gerät. Auf den anderen Geräten des Teams und in eurer Datei bleiben sie. Bitte danach einen Admin, dieses Gerät auch aus dem Team zu entfernen.")
                        : T.t("Kinder, Dokumente und der Schlüssel werden endgültig gelöscht. Danach müssen sich alle Familien neu verbinden."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    Mail.close(a);
                    Homes.remove(a, f);
                    a.reload();
                    a.open(0);
                }).show());
    }

    // ---------------------------------------------------------------- Gruppen

    private static String count(int n) {
        return T.t("Kinder: {0}", n);
    }

    private void groups(LinearLayout page, Store s, boolean lead) {
        List<Thing> all = Place.groups(s.things);
        if (all.isEmpty() && !lead) return;
        page.addView(Ui.title(a, T.t("Gruppen und Klassen")));
        if (all.isEmpty()) a.life.hint(page, T.t("Legt eure Gruppen oder Klassen mit Namen und Icon an. Dann seht ihr die Kinder sortiert und schreibt Dokumente gleich für eine ganze Gruppe."));
        Map<String, List<Thing>> kids = Place.sorted(s.things);
        some(page, all, all.size() > MANY ? 6 : MANY, (to, g) -> a.life.line(to, Look.sign(a, g.text, 40), g.title, count(kids.get(g.id).size()), lead ? T.t("Ändern") : "", !lead ? null : () -> guard(() -> group(g.id, null))));
        if (lead) page.addView(Ui.button(a, T.t("Gruppe anlegen"), false, v -> guard(() -> group("", null))), Ui.full(a, 8));
    }

    /** id leer = neu. kid = dieses Kind gehört gleich dazu, danach geht seine Seite wieder auf. */
    private void group(String id, String kid) {
        Store s = home();
        Thing g = id.isEmpty() ? null : Place.find(s.things, id);
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Marienkäfer oder Klasse 2b"), g == null ? "" : g.title);
        name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(40)});
        box.addView(name);
        // Neue Gruppen bekommen das erste Icon, das noch frei ist.
        String[] icon = {g == null ? Place.ICONS[0] : g.text};
        if (g == null) {
            Set<String> used = new HashSet<>();
            for (Thing x : Place.groups(s.things)) used.add(x.text);
            for (String x : Place.ICONS) if (!used.contains(x)) {
                icon[0] = x;
                break;
            }
        }
        box.addView(Ui.text(a, T.t("Icon"), 14, Ui.DIM), Ui.full(a, 14));
        List<TextView> signs = new ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < Place.ICONS.length; i++) {
            String x = Place.ICONS[i];
            TextView b = Ui.button(a, x, false, v -> {
                icon[0] = x;
                for (TextView y : signs) Ui.select(y, y == v);
            });
            b.setTextSize(22);
            b.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            Ui.select(b, x.equals(icon[0]));
            signs.add(b);
            if (i % 6 == 0) box.addView(row = Ui.row(a), Ui.full(a, 6));
            row.addView(b, Ui.share(a, i % 6 == 0 ? 0 : 6));
        }
        Set<String> chosen = new HashSet<>();
        if (kid != null) chosen.add(kid);
        List<Thing> kids = Place.pupils(s.things);
        if (!kids.isEmpty()) box.addView(Ui.text(a, T.t("Wer gehört dazu?"), 14, Ui.DIM), Ui.full(a, 14));
        if (g != null) for (Thing p : kids) if (p.text.equals(g.id)) chosen.add(p.id);
        if (!kids.isEmpty()) pick(box, s, chosen, id);
        AlertDialog d = a.life.show(g == null ? T.t("Gruppe anlegen") : Place.label(g), box, () -> {}, g == null ? null : () -> new Popup(a).setTitle(T.t("{0} löschen?", g.title)).setMessage(T.t("Die Kinder bleiben und sind danach ohne Gruppe."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (e, w) -> {
                    Store x = home();
                    Thing now = Place.find(x.things, id);
                    if (now != null) Place.ungroup(x.things, now);
                    changed(x);
                }).show());
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = Pact.clean(LifePage.get(name), 40).replace('\n', ' ');
            Store x = home();
            if (n.isEmpty() || Place.group(x.things, id, n, icon[0], chosen) == null) {
                a.toast(n.isEmpty() ? T.t("Bitte gib einen Namen ein.") : T.t("Diese Gruppe gibt es schon."));
                return;
            }
            d.dismiss();
            changed(x);
            if (kid != null) kid(kid);
        });
    }

    // ---------------------------------------------------------------- Kinder

    private void kids(LinearLayout page, Store s) {
        page.addView(Ui.title(a, T.t("Kinder")));
        List<Thing> all = Place.pupils(s.things);
        if (all.isEmpty()) a.life.hint(page, T.t("Noch kein Kind. Sobald eine Familie ihren Code zeigt und du ihn scannst, steht es hier."));
        Map<String, List<Thing>> by = Place.sorted(s.things);
        if (all.size() > MANY) {
            LinearLayout list = Ui.column(a);
            EditText[] field = new EditText[1];
            Runnable draw = () -> {
                list.removeAllViews();
                wanted = field[0] == null ? wanted : LifePage.get(field[0]);
                if (wanted.trim().isEmpty()) folded(list, s, by);
                else some(list, matching(all, wanted), this::kid);
            };
            field[0] = search(page, wanted, draw);
            page.addView(list);
            draw.run();
            return;
        }
        // Neue Kinder ohne Gruppe stehen oben, damit sie auffallen.
        List<Thing> groups = Place.groups(s.things);
        kids(page, groups.isEmpty() ? "" : T.t("Ohne Gruppe"), by.get(""));
        for (Thing g : groups) kids(page, Place.label(g), by.get(g.id));
    }

    private void kids(LinearLayout page, String head, List<Thing> some) {
        if (!some.isEmpty() && !head.isEmpty()) page.addView(Ui.text(a, head, 16, Ui.ACCENT), Ui.full(a, 12));
        for (Thing t : some) kid(page, t);
    }

    /** Je Gruppe eine Zeile, die ihre Kinder erst auf Tipp zeigt. */
    private void folded(LinearLayout page, Store s, Map<String, List<Thing>> by) {
        List<Thing> groups = Place.groups(s.things);
        if (groups.isEmpty()) {
            some(page, by.get(""), this::kid);
            return;
        }
        if (!by.get("").isEmpty()) fold(page, "", T.t("Ohne Gruppe"), by.get(""));
        some(page, groups, (to, g) -> fold(to, g.id, Place.label(g), by.get(g.id)));
    }

    private void fold(LinearLayout page, String id, String name, List<Thing> kids) {
        LinearLayout box = Ui.column(a);
        Runnable draw = () -> {
            box.removeAllViews();
            boolean on = open.contains(id);
            a.life.line(box, name, count(kids.size()), on ? "▴" : "▾", () -> {
                if (!open.remove(id)) open.add(id);
                ((Runnable) box.getTag()).run();
            });
            if (on) some(box, kids, this::kid);
        };
        box.setTag(draw);
        page.addView(box);
        draw.run();
    }

    private void kid(LinearLayout page, Thing t) {
        int n = Place.facts(t).size();
        String below = t.count == 1 ? T.t("Die Familie bittet darum, alles zu löschen.") : (n == 1 ? T.t("1 Angabe") : T.t("{0} Angaben", n)) + ", " + T.t("Stand {0}", Ui.since(t.at));
        a.life.line(page, Look.sign(a, t.count == 1 ? "🗑️" : "🧒", 40), t.title, below, "", () -> guard(() -> kid(t.id)));
    }

    private void kid(String id) {
        Store s = home();
        Thing t = s == null ? null : Place.find(s.things, id);
        if (t == null) return;
        boolean erase = can(s, Place.ERASE), sort = can(s, Place.SORT) || can(s, Place.GROUPS);
        boolean details = can(s, Place.DETAILS);
        LinearLayout box = a.life.form();
        if (!details) box.addView(Ui.text(a, T.t("Die Angaben zu diesem Kind darfst du nicht ansehen. Das legen eure Admins fest."), 15, Ui.DIM));
        if (t.count == 1) box.addView(Ui.text(a, T.t("Die Familie bittet darum, alles zu löschen."), 15, Ui.ACCENT));
        long born = Place.born(t);
        if (details && born != SleepMath.NO_DAY) fact(box, T.t("Geburtstag"), LifePage.date(born) + ", " + MainActivity.ageSince(LocalDate.ofEpochDay(born), LocalDate.now(a.zone)));
        boolean hidden = false;
        if (details) for (Place.Fact f : Place.facts(t)) {
            if (f.health && !Edition.medical) hidden = true;
            else fact(box, T.t(f.name), f.text);
        }
        // Eine fehlende Allergie darf nie wie „keine“ aussehen.
        if (hidden) box.addView(Ui.text(a, T.t("Die Familie hat auch Angaben zur Gesundheit übergeben. Diese Fassung der App zeigt sie nicht. Bitte fragt die Familie danach oder nutzt die vollständige Fassung von GitHub."), 15, Ui.ACCENT), Ui.full(a, 12));
        if (details && !Place.note(t).isEmpty()) fact(box, T.t("Nachricht der Familie"), Place.note(t));
        box.addView(Ui.text(a, T.t("Stand {0}", Ui.since(t.at)), 14, Ui.DIM), Ui.full(a, 12));
        List<Thing> groups = Place.groups(s.things);
        AlertDialog[] shown = new AlertDialog[1];
        String[] group = {null};
        Thing in = Place.group(s.things, t);
        if (!sort && in != null) box.addView(Ui.text(a, Place.label(in), 15, Ui.TEXT), Ui.full(a, 8));
        if (sort && !groups.isEmpty()) {
            box.addView(Ui.text(a, T.t("Gruppe oder Klasse"), 14, Ui.DIM), Ui.full(a, 14));
            String[] names = new String[groups.size() + 1];
            names[0] = T.t("Ohne Gruppe");
            int at = 0;
            for (int i = 1; i < names.length; i++) {
                names[i] = Place.label(groups.get(i - 1));
                if (groups.get(i - 1).id.equals(t.text)) at = i;
            }
            box.addView(Ui.grid(a, names, at, i -> group[0] = i == 0 ? "" : groups.get(i - 1).id), Ui.full(a, 6));
        }
        if (can(s, Place.GROUPS)) box.addView(Ui.button(a, T.t("Gruppe anlegen"), false, v -> {
            shown[0].dismiss();
            group("", id);
        }), Ui.full(a, 8));
        shown[0] = a.life.show(t.title, box, () -> {
            Store x = home();
            Thing now = Place.find(x.things, id);
            if (now == null || group[0] == null) return;
            now.text = group[0];
            changed(x);
        }, !erase ? null : () -> new Popup(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Angaben und Antworten sind danach auf allen Geräten des Teams weg und lassen sich nicht zurückholen."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
                    Store x = home();
                    Thing now = Place.find(x.things, id);
                    if (now != null) Place.remove(x.things, now);
                    changed(x);
                }).show());
    }

    private void fact(LinearLayout box, String name, String text) {
        box.addView(Ui.text(a, name, 14, Ui.DIM), Ui.full(a, 10));
        TextView t = Ui.text(a, text, 16, Ui.TEXT);
        t.setTextIsSelectable(true);
        box.addView(t, Ui.full(a, 2));
    }

    /** Der Code einer Familie ist gelesen. */
    void receive(byte[] raw) {
        Store s = home();
        if (s == null || Place.org(s.things) == null) {
            a.toast(T.t("Diesen Code kann nur eine Kita, Schule oder andere Organisation lesen."));
            return;
        }
        if (!can(s, Place.SCAN)) {
            a.toast(T.t("Das darfst du in eurem Team nicht. Admins können es ändern."));
            return;
        }
        Place.Result r;
        try {
            r = Place.receive(s.things, raw, System.currentTimeMillis());
        } catch (Pact.Wrong e) {
            new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(T.t("Dieser Code ist nicht für eure Organisation bestimmt. Bitte lasst die Familie euren Verbindungscode noch einmal scannen.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        if (r.what == Place.Result.LOCKED) {
            locked();
            return;
        }
        if (r.what == Place.Result.LATE) {
            new Popup(a).setTitle(T.t("Code abgelaufen")).setMessage(T.t("Ein Code gilt nur eine Stunde. Lass ihn auf dem anderen Handy noch einmal zeigen. Hilft das nicht, geht auf einem der beiden Handys die Uhr falsch.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        if (r.what == Place.Result.UNKNOWN || r.what == Place.Result.OLD) {
            a.toast(r.what == Place.Result.OLD ? T.t("Diesen Stand habt ihr schon.") : T.t("Dazu gibt es hier kein Kind oder Dokument. Bitte lasst die Familie die Angaben noch einmal übergeben."));
            return;
        }
        changed(s);
        if (a.tab != MainActivity.ORG && a.tab != 0) a.open(MainActivity.ORG);
        if (r.what == Place.Result.ANSWER) {
            Thing doc = Place.find(s.things, r.extra.log);
            new Popup(a).setTitle(T.t("Antwort von {0}", r.pupil.title)).setMessage((doc == null ? "" : doc.title + "\n") + answer(r.extra)).setPositiveButton(T.t("Gut"), null).show();
        } else kid(r.pupil.id);
    }

    private static String answer(Thing r) {
        return (r.state == Place.YES ? "✓ " + T.t("Ja") : "✕ " + T.t("Nein")) + (r.text.isEmpty() ? "" : "\n" + r.text);
    }

    // ---------------------------------------------------------------- Dokumente

    private void documents(LinearLayout page, Store s) {
        page.addView(Ui.title(a, T.t("Dokumente")));
        List<Thing> all = Life.of(s.things, Thing.SHEET);
        all.sort((x, y) -> Long.compare(y.at, x.at));
        if (all.isEmpty()) a.life.hint(page, T.t("Schreibt einen Elternbrief, einen Termin oder ein Einverständnis und zeigt es den Familien als QR-Code."));
        List<Thing> kids = Place.pupils(s.things);
        Map<String, int[]> replies = new java.util.HashMap<>();
        for (Thing r : Life.of(s.things, Thing.REPLY)) {
            int[] n = replies.computeIfAbsent(r.log, k -> new int[2]);
            n[0]++;
            if (r.state == Place.YES) n[1]++;
        }
        some(page, all, (to, t) -> {
            int[] r = replies.getOrDefault(t.id, new int[2]);
            int n = Place.among(kids, t).size(), back = r[0], yes = r[1];
            String below = T.t(Place.TYPES[t.state]) + ", " + people(s, t) + (t.count == 1 ? "\n" + T.t("{0} von {1} haben geantwortet, {2} mit Ja", back, n, yes) : "");
            a.life.line(to, Look.sign(a, Place.SIGNS[t.state], 40), t.title, below, "", () -> guard(() -> document(t.id)));
        });
        if (can(s, Place.WRITE)) page.addView(Ui.button(a, T.t("Dokument erstellen"), all.isEmpty() && !Place.pupils(s.things).isEmpty(), v -> guard(this::type)), Ui.full(a, 8));
    }

    private String people(Store s, Thing sheet) {
        String to = Place.to(sheet);
        if (to.isEmpty()) return T.t("für alle Familien");
        if (to.startsWith("g:")) {
            Thing g = Place.find(s.things, to.substring(2));
            return g == null ? T.t("Ohne Gruppe") : T.t("für Gruppe {0}", Place.label(g));
        }
        List<String> l = new ArrayList<>();
        List<Thing> all = Place.addressees(s.things, sheet);
        for (Thing p : all) if (l.size() < 8) l.add(p.title);
        return T.t("für {0}", String.join(", ", l) + (all.size() > 8 ? " +" + (all.size() - 8) : ""));
    }

    private void type() {
        String[] names = new String[Place.TYPES.length];
        for (int i = 0; i < names.length; i++) names[i] = Place.SIGNS[i] + "  " + T.t(Place.TYPES[i]);
        new Popup(a).setTitle(T.t("Was möchtet ihr schreiben?")).setItems(names, (d, i) -> {
            Thing t = a.life.make(Thing.SHEET, "");
            t.id = "sheet-" + Circle.newSlot();
            t.state = i;
            t.text = Place.TEXTS[i].isEmpty() ? "" : T.t(Place.TEXTS[i]);
            t.count = i == Place.CONSENT ? 1 : 0;
            write(t, true);
        }).show();
    }

    private void write(Thing t, boolean fresh) {
        Store s = home();
        LinearLayout box = a.life.form();
        EditText title = a.field(T.t("Überschrift"), t.title), text = a.life.lines(T.t("Text"), t.text);
        title.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(100)});
        text.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(4000)});
        text.setMinLines(5);
        box.addView(Speech.field(a, title, false));
        box.addView(Speech.field(a, text, false), Ui.full(a, 8));
        long[] day = {Place.day(t), Place.until(t)};
        boolean date = t.state == Place.DATE, closed = t.state == Place.CLOSED;
        TextView from = Ui.button(a, "", false, null), last = Ui.button(a, "", false, null);
        Runnable show = () -> {
            from.setText(day[0] == 0 ? date ? T.t("Tag und Uhrzeit wählen") : closed ? T.t("Erster Tag") : T.t("Tag oder Frist (optional)") : date ? a.more.when(day[0]) : a.life.day(day[0]));
            last.setText(day[1] == 0 ? T.t("Letzter Tag (optional)") : T.t("bis {0}", a.life.day(day[1])));
        };
        from.setOnClickListener(v -> {
            if (date) a.pickTime(day[0] == 0 ? LocalDate.now(a.zone).plusDays(1).atTime(9, 0).atZone(a.zone).toInstant().toEpochMilli() : day[0], true, x -> {
                day[0] = x;
                show.run();
            });
            else a.pickFuture(x -> {
                day[0] = x;
                show.run();
            });
        });
        last.setOnClickListener(v -> a.pickFuture(x -> {
            day[1] = x;
            show.run();
        }));
        show.run();
        box.addView(from, Ui.full(a, 10));
        if (closed) box.addView(last, Ui.full(a, 8));

        box.addView(Ui.text(a, T.t("Für wen?"), 14, Ui.DIM), Ui.full(a, 14));
        String to = Place.to(t);
        List<Thing> groups = Place.groups(s.things);
        List<String> names = new ArrayList<>();
        names.add(T.t("Alle"));
        for (Thing g : groups) names.add(Place.label(g));
        names.add(T.t("Einzelne Kinder"));
        int[] pick = {to.startsWith("p:") ? names.size() - 1 : 0};
        for (int i = 0; i < groups.size(); i++) if (to.equals("g:" + groups.get(i).id)) pick[0] = i + 1;
        LinearLayout list = Ui.column(a);
        Set<String> chosen = new HashSet<>();
        if (to.startsWith("p:")) for (String x : to.substring(2).split(",")) chosen.add(x);
        pick(list, s, chosen, null);
        list.setVisibility(pick[0] == names.size() - 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        box.addView(Ui.grid(a, names.toArray(new String[0]), pick[0], i -> {
            pick[0] = i;
            list.setVisibility(i == names.size() - 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        }), Ui.full(a, 6));
        box.addView(list);
        CheckBox ask = Handover.check(a, box, T.t("Die Familie soll mit Ja oder Nein antworten"), t.count == 1);
        AlertDialog d = a.life.show(Place.SIGNS[t.state] + " " + T.t(Place.TYPES[t.state]), box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = LifePage.get(title);
            boolean some = pick[0] == names.size() - 1;
            if (name.isEmpty() || some && chosen.isEmpty() || (date || closed) && day[0] == 0) {
                a.toast(name.isEmpty() ? T.t("Bitte gib eine Überschrift ein.") : some && chosen.isEmpty() ? T.t("Bitte wähle mindestens ein Kind.") : T.t("Bitte wähle einen Tag."));
                return;
            }
            d.dismiss();
            Store x = home();
            Thing now = fresh ? t : Place.find(x.things, t.id);
            if (now == null) return;
            now.title = name;
            now.text = LifePage.get(text);
            now.count = ask.isChecked() ? 1 : 0;
            now.at = System.currentTimeMillis();
            Place.details(now, some ? "p:" + String.join(",", chosen) : pick[0] == 0 ? "" : "g:" + groups.get(pick[0] - 1).id, day[0], closed ? day[1] : 0);
            if (fresh) x.things.add(now);
            changed(x);
            document(now.id);
        });
    }

    private String when(int type, long day, long until) {
        return day == 0 ? "" : type == Place.DATE ? a.more.when(day) : until > day ? T.t("{0} bis {1}", LifePage.date(day), LifePage.date(until)) : LifePage.date(day);
    }

    private void document(String id) {
        Store s = home();
        Thing t = s == null ? null : Place.find(s.things, id);
        if (t == null) return;
        LinearLayout box = a.life.form();
        String when = when(t.state, Place.day(t), Place.until(t));
        box.addView(Ui.text(a, T.t(Place.TYPES[t.state]) + ", " + people(s, t), 14, Ui.DIM));
        if (!when.isEmpty()) box.addView(Ui.text(a, when, 16, Ui.ACCENT), Ui.full(a, 6));
        if (!t.text.isEmpty()) box.addView(Ui.text(a, t.text, 16, Ui.TEXT), Ui.full(a, 8));
        AlertDialog[] shown = new AlertDialog[1];
        box.addView(Ui.button(a, "🔳  " + T.t("Als QR-Code zeigen"), true, v -> {
            shown[0].dismiss();
            publish(id);
        }), Ui.full(a, 14));
        if (can(s, Place.WRITE)) box.addView(Ui.button(a, T.t("Bearbeiten"), false, v -> {
            shown[0].dismiss();
            write(t, false);
        }), Ui.full(a, 8));
        if (t.count == 1) {
            Map<String, Thing> by = new LinkedHashMap<>();
            for (Thing r : Place.replies(s.things, t)) by.put(r.title, r);
            box.addView(Ui.text(a, T.t("Antworten"), 14, Ui.DIM), Ui.full(a, 14));
            List<Thing> all = Place.addressees(s.things, t);
            int back = 0;
            for (Thing p : all) if (by.containsKey(p.id)) back++;
            if (all.size() > MANY) {
                box.addView(Ui.text(a, T.t("{0} von {1} haben geantwortet", back, all.size()) + ". " + T.t("Wer noch fehlt, steht oben."), 15, Ui.TEXT), Ui.full(a, 6));
                all.sort((x, y) -> Boolean.compare(by.containsKey(x.id), by.containsKey(y.id)));
            }
            some(box, all, (to, p) -> {
                Thing r = by.get(p.id);
                to.addView(Ui.text(a, p.title + ": " + (r == null ? T.t("noch offen") : answer(r)), 15, r == null ? Ui.DIM : Ui.TEXT), Ui.full(a, 6));
            });
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(t.title).setView(scroll).setPositiveButton(T.t("Schließen"), null);
        if (can(s, Place.ERASE)) b.setNeutralButton(T.t("Löschen"), (d, w) -> new Popup(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Auch die Antworten dazu werden gelöscht. Bei den Familien, die es schon haben, bleibt es."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (e, x) -> {
                    Store now = home();
                    now.things.removeIf(y -> y.id.equals(id) || y.kind.equals(Thing.REPLY) && y.log.equals(id));
                    changed(now);
                }).show());
        shown[0] = b.show();
    }

    /** Bei sehr vielen Familien geht es je Gruppe deutlich schneller, deshalb die Wahl. */
    private void publish(String id) {
        Store s = home();
        Thing t = Place.find(s.things, id);
        if (t == null) return;
        List<Thing> groups = Place.groups(s.things);
        if (!Place.to(t).isEmpty() || groups.isEmpty() || Place.addressees(s.things, t).size() <= CROWD) {
            publish(t, "");
            return;
        }
        Map<String, List<Thing>> by = Place.sorted(s.things);
        groups.removeIf(g -> by.get(g.id).isEmpty());
        String[] names = new String[groups.size() + 1];
        names[0] = "👪  " + T.t("Alle auf einmal, dauert beim Scannen länger");
        for (int i = 1; i < names.length; i++) names[i] = Place.label(groups.get(i - 1)) + ", " + count(by.get(groups.get(i - 1).id).size());
        new Popup(a).setTitle(T.t("Wem zeigt ihr die Codes gerade?")).setItems(names, (d, i) -> publish(t, i == 0 ? "" : groups.get(i - 1).id)).show();
    }

    private static final int CROWD = 200;

    private void publish(Thing t, String group) {
        Store s = home();
        List<Thing> to = Place.addressees(s.things, t);
        if (!group.isEmpty()) to.removeIf(p -> !p.text.equals(group));
        int n = to.size();
        Handover.work(a, () -> new Frames.Strip[] {Place.publish(s.things, t, group)}, r -> {
            if (r == null) a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
            else if (r[0] != null && r[0].isEmpty()) a.toast(T.t("Dafür ist noch keine Familie verbunden."));
            else Handover.show(a, t.title, (n == 1 ? T.t("Verschlüsselt für 1 Kind.") : T.t("Verschlüsselt für {0} Kinder.", n)) + " " + T.t("Die Familien scannen den Code in der App unter „Kita und Schule per QR-Code“. Alle anderen können ihn nicht lesen."), r[0]);
        });
    }

    // ---------------------------------------------------------------- Post von zu Hause

    private static final String POST = "Familien, die euch schon einmal ihren Code gezeigt haben, können dann auch von zu Hause antworten und bekommen dort eure Dokumente. Alles bleibt verschlüsselt, nur eure Organisation und die jeweilige Familie können es lesen. Ab Werk ist das aus. Ihr entscheidet, welchen Weg ihr anbietet, und jede Familie stimmt für sich zu.";

    private void post(LinearLayout page, Thing org, boolean lead) {
        org.json.JSONObject way = Post.way(org);
        if (!lead && !Post.on(way)) return;
        page.addView(Ui.title(a, T.t("Post von zu Hause")));
        if (!Mail.can()) {
            a.life.hint(page, T.t("Das geht nur in der Android-App. Hier bleiben die QR-Codes."));
            return;
        }
        a.life.hint(page, T.t(POST));
        if (Mail.hosts(a)) page.addView(Ui.button(a, "📮  " + T.t("Briefkasten öffnen"), true, v -> guard(() -> Mail.host(a))), Ui.full(a, 10));
        if (Mail.serves(a)) page.addView(Ui.button(a, "📬  " + T.t("Post jetzt holen und Dokumente bereitlegen"), false, v -> guard(() -> Mail.fetch(a))), Ui.full(a, 8));
        if (!lead) return;
        String on = T.t("Eingeschaltet"), off = T.t("Aus");
        boolean cloud = Post.cloud(way), onion = !Post.onion(way).isEmpty() || Mail.hosts(a), matrix = !Post.matrix(way).isEmpty();
        a.life.line(page, Look.sign(a, "☁️", 40), T.t("Cloud der Einrichtung"), cloud ? on + ": " + way.optString("url").substring(8) : off, T.t("Ändern"), () -> guard(() -> cloud(cloud)));
        if (Tor.can()) a.life.line(page, Look.sign(a, "📮", 40), T.t("Direkte Leitung zu diesem Gerät"), onion ? on : off, T.t("Ändern"), () -> guard(() -> line(onion)));
        a.life.line(page, Look.sign(a, "💬", 40), T.t("Matrix-Messenger"), matrix ? on + ": " + Post.matrix(way) : off, T.t("Ändern"), () -> guard(() -> matrix(matrix)));
    }

    /** Ein Weg ändert sich. Familien erfahren es mit dem nächsten Dokument oder Verbindungscode. */
    private void way(java.util.function.Consumer<Thing> change) {
        Store s = home();
        Thing org = s == null ? null : Place.org(s.things);
        if (org == null) return;
        change.accept(org);
        changed(s);
        a.render();
    }

    private static final String TELL = "Eingeschaltet. Familien erfahren davon, sobald sie euren Verbindungscode oder ein neues Dokument scannen.";

    private void ask(String title, String text, String yes, Runnable then) {
        new Popup(a).setTitle(title).setMessage(text).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(yes, (d, w) -> then.run()).show();
    }

    private void cloud(boolean on) {
        if (on) {
            ask(T.t("Cloud der Einrichtung"), T.t("Abschalten löscht den Ordner „{0}“ in eurer Cloud, wenn dieses Gerät ihn angelegt hat. Sonst löscht ihn dort bitte selbst.", Cloud.FOLDER), T.t("Ausschalten"), () -> {
                Mail.uncloud(a);
                way(org -> Post.cloud(org, "", "", "", System.currentTimeMillis()));
            });
            return;
        }
        LinearLayout box = a.life.form();
        EditText url = a.field(T.t("Adresse, zum Beispiel cloud.kita.de"), ""), user = a.field(T.t("Benutzername"), ""), pass = a.field(T.t("App-Passwort"), "");
        url.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(Ui.text(a, T.t("Für eine Nextcloud ab Version 29, die eurer Organisation oder ihrem Anbieter gehört. Die App legt dort zwei Ordner an: In den Eingang legen Familien ihre Briefe, ohne etwas zu sehen. Aus dem Ausgang holen sie Dokumente. Ein Konto brauchen sie nicht."), 15, Ui.TEXT));
        box.addView(url, Ui.full(a, 12));
        box.addView(user, Ui.full(a, 8));
        box.addView(pass, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Ein App-Passwort legt ihr in der Nextcloud unter „Einstellungen“ und „Sicherheit“ an. Es bleibt auf diesem Gerät, das auch die Post holt. Am besten nehmt ihr ein eigenes Konto nur dafür."), 14, Ui.DIM), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Eure Cloud sieht, wann von welcher Internetadresse etwas kommt und wie groß es ist, aber nie den Inhalt. Klärt mit eurem Anbieter, ob ihr einen Vertrag zur Auftragsverarbeitung braucht."), 14, Ui.DIM), Ui.full(a, 8));
        AlertDialog d = a.life.show(T.t("Cloud der Einrichtung"), box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Einschalten"));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String at = Cloud.tidy(LifePage.get(url)), name = LifePage.get(user), word = LifePage.get(pass);
            if (at.isEmpty() || name.isEmpty() || word.isEmpty()) {
                a.toast(at.isEmpty() ? T.t("Bitte gib die Adresse eurer Cloud ein. Sie muss mit https gehen.") : T.t("Bitte gib Benutzername und App-Passwort ein."));
                return;
            }
            int[] status = {0};
            Handover.work(a, () -> {
                try {
                    return Mail.cloud(a, at, name, word);
                } catch (Http.Failed e) {
                    status[0] = e.status;
                    return null;
                }
            }, t -> {
                if (t == null) {
                    a.toast(status[0] == 401 ? T.t("Benutzername oder App-Passwort stimmen nicht.") : status[0] == Cloud.LIMITED ? T.t("Eure Cloud erlaubt öffentliche Links nicht, nur mit Passwort oder nur auf Zeit. Bitte lasst das dort für dieses Konto ändern.") : T.t("Unter dieser Adresse antwortet keine passende Nextcloud."));
                    return;
                }
                d.dismiss();
                way(org -> Post.cloud(org, at, t[0], t[1], System.currentTimeMillis()));
                a.toast(T.t(TELL));
                a.handler.postDelayed(() -> Mail.fetch(a), 500);
            });
        });
    }

    private void line(boolean on) {
        if (on) {
            ask(T.t("Direkte Leitung zu diesem Gerät"), T.t("Danach ist das Gerät für Familien nicht mehr erreichbar. Schaltet ihr es später wieder ein, bekommt es eine neue Adresse."), T.t("Ausschalten"), () -> {
                Mail.hosts(a, false);
                new Thread(() -> Tor.forget(a)).start();
                way(org -> Post.onion(org, "", System.currentTimeMillis()));
            });
            return;
        }
        ask(T.t("Direkte Leitung zu diesem Gerät"), T.t("Ein übriges Android-Gerät wird zum Briefkasten: Es bleibt am Strom und im WLAN, und die Handys der Familien erreichen es direkt, ohne Konto und ohne Einstellungen am Router.\n\nDafür nutzt die App das freie Tor-Netz. Weder der Anbieter des Internets noch das Netz sieht, wer wem schreibt oder was. Euer Gerät leitet nie fremden Verkehr weiter. Fragt vorher eure Leitung oder IT, manche Netze sperren Tor.\n\nNur ein Gerät eurer Organisation kann der Briefkasten sein."), T.t("Einschalten"), () -> {
            Mail.hosts(a, true);
            a.render();
            Mail.host(a);
        });
    }

    private void matrix(boolean on) {
        if (on) {
            ask(T.t("Matrix-Messenger"), T.t("Danach holt die App dort keine Post mehr, und dieses Gerät meldet sich ab."), T.t("Ausschalten"), () -> {
                Mail.unmatrix(a);
                way(org -> Post.matrix(org, "", System.currentTimeMillis()));
            });
            return;
        }
        Mail.login(a, T.t("Matrix-Messenger"), T.t("Für Schulen und Träger mit eigenem Matrix-Server. Matrix ist ein freier, offener Standard für Messenger. Ihr und die Familien braucht je ein Konto, am besten legt ihr eines nur dafür an.\n\nDer Server sieht, welche Konten sich wann schreiben, aber nie den Inhalt. Gelesene Post löscht die App dort."), m -> {
            Mail.matrix(a, m);
            way(org -> Post.matrix(org, m.user, System.currentTimeMillis()));
            a.toast(T.t(TELL));
        });
    }

    // ---------------------------------------------------------------- Team

    private void team(LinearLayout page, Store s, boolean lead, String stuck) {
        page.addView(Ui.title(a, T.t("Team und Geräte")));
        Thing self = Homes.self(a, s);
        for (Thing t : Person.all(s.things)) {
            boolean me = self != null && t.id.equals(self.id);
            String state = me ? T.t("Dieses Gerät") : t.count == Person.JOINED ? T.t("Dabei mit eigenem Gerät") : t.count == Person.INVITED ? T.t("Eingeladen, noch nicht dabei") : T.t("Ohne eigenes Gerät");
            a.life.line(page, t.title.isEmpty() ? me ? T.t("Du") : T.t("Person ohne Namen") : t.title, role(t) + "\n" + state, lead || me ? T.t("Ändern") : "", !lead && !me ? null : () -> guard(() -> {
                if (me) self();
                else person(s.id, t, false, null);
            }));
        }
        if (lead) page.addView(Ui.button(a, T.t("Gerät oder Person hinzufügen"), false, v -> guard(() -> add(false))), Ui.full(a, 8));
        if (Sync.paired(a, s.id)) {
            long last = Sync.last(a, s.id), told = Sync.told(a, s);
            int n = 0;
            for (Thing t : s.things) if (t.mod > told) n++;
            page.addView(Ui.text(a, T.t("Zuletzt im Team abgeglichen: {0}", Ui.since(last)) + (n == 0 ? "" : "\n" + T.t("Seitdem hier geändert: {0}", n)), 14, n == 0 ? Ui.DIM : Ui.ACCENT), Ui.full(a, 10));
            page.addView(Ui.button(a, "🔳  " + T.t("Meinen Stand zeigen"), n > 0, v -> guard(this::tell)), Ui.full(a, 8));
            page.addView(Ui.button(a, "📷  " + T.t("Stand vom Team scannen"), false, v -> guard(a::scanParts)), Ui.full(a, 8));
            a.life.hint(page, T.t("Euer Team gleicht sich ohne Datei ab: per QR-Code oder direkt im selben WLAN. Übertragen wird nur, was das andere Gerät noch nicht hat. Am besten einmal am Tag und nach wichtigen Änderungen."));
        } else if (Sync.active(a, s.id)) {
            page.addView(Ui.text(a, stuck.isEmpty() ? Sync.state(a, s.id) : stuck, 14, stuck.isEmpty() ? Ui.DIM : Ui.ACCENT), Ui.full(a, 8));
            if (Sync.locked(a, s.id)) page.addView(Ui.button(a, T.t("Einladungscode eingeben"), true, v -> VaultForm.enterCode(a, s.id)), Ui.full(a, 8));
            page.addView(Ui.button(a, T.t("Jetzt abgleichen"), false, v -> a.syncBar.sync()), Ui.full(a, 8));
        } else a.life.hint(page, T.t("Noch liegt alles nur auf diesem Gerät. Beim ersten weiteren Gerät wählt ihr, ob ihr euch nur per QR-Code oder über eine gemeinsame Datei abgleicht."));
    }

    private static String role(Thing t) {
        return t.state == Role.PARENT ? T.t("Admin: darf alles") : T.t("Team mit {0} von {1} Rechten", Integer.bitCount(Place.rights(t)), Place.RIGHTS.length);
    }

    /** Beim eigenen Platz lässt sich nur der Name ändern. Rechte nimmt sich niemand selbst, das macht ein anderer Admin. */
    private void self() {
        LinearLayout box = a.life.form();
        EditText name = own();
        name.setText(me());
        box.addView(Ui.text(a, T.t("Wie möchtest du in der Organisation heißen?"), 14, Ui.DIM));
        box.addView(name, Ui.full(a, 6));
        box.addView(Ui.text(a, T.t(ONLY), 14, Ui.DIM), Ui.full(a, 4));
        box.addView(Ui.text(a, T.t("Deine Rechte kann nur ein anderer Admin ändern."), 14, Ui.DIM), Ui.full(a, 8));
        a.life.show(T.t("Dieses Gerät"), box, () -> me(clean(name)), null);
    }

    // ---------------------------------------------------------------- Team nur mit QR-Codes

    /** Für das nächste gescannte Gerät: als Admin vorgewählt und zu welcher Person es gehört. */
    private boolean admit;
    private String place = "";

    /** Zwei Wege, einer genügt. Danach bleibt das Team dabei. */
    private void ways(String title, String quick, Runnable codes, String slow, Runnable file) {
        LinearLayout box = a.life.form();
        AlertDialog[] shown = new AlertDialog[1];
        box.addView(Ui.button(a, "🔳  " + T.t("Nur mit QR-Codes"), true, v -> {
            shown[0].dismiss();
            codes.run();
        }));
        box.addView(Ui.text(a, quick, 14, Ui.DIM), Ui.full(a, 6));
        box.addView(Ui.button(a, "📄  " + T.t("Über eine gemeinsame Datei"), false, v -> {
            shown[0].dismiss();
            file.run();
        }), Ui.full(a, 18));
        box.addView(Ui.text(a, slow, 14, Ui.DIM), Ui.full(a, 6));
        shown[0] = new Popup(a).setTitle(title).setView(box).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void add(boolean admin) {
        Store s = home();
        if (Sync.active(a, s.id)) person(s.id, null, admin, null);
        else if (Sync.paired(a, s.id)) welcome(admin, "");
        else ways(T.t("Wie soll sich euer Team abgleichen?"), T.t("Am einfachsten: ohne Datei, ohne Konto, ohne Internet. Ihr zeigt euch die Codes gegenseitig, sobald sich etwas geändert hat."), () -> welcome(admin, ""),
                T.t("Gleicht von selbst ab. Dafür legt ihr eine verschlüsselte Datei an einen Ort, den alle Geräte erreichen, zum Beispiel in Google Drive."), () -> person(s.id, null, admin, null));
    }

    private void welcome(boolean admin, String person) {
        admit = admin;
        place = person;
        new Popup(a).setTitle(T.t("Gerät per QR-Code aufnehmen")).setMessage(T.t("1. Öffne auf dem anderen Gerät Zwergentakt, dann „Orga“, „Beta-Module“ und „Organisation (Beta)“.\n2. Tippe dort auf „Einem Team beitreten“ und „Nur mit QR-Codes“.\n3. Scanne hier den Code, den es zeigt.\n4. Danach zeigt dieses Gerät einen Code zurück."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Code scannen"), (d, w) -> a.scanParts()).show();
    }

    /** Dieses Gerät möchte in ein Team. */
    void enter() {
        if (Homes.org(a) >= 0) {
            a.toast(T.t("Auf diesem Gerät gibt es schon eine Organisation."));
            return;
        }
        ways(T.t("Einem Team beitreten"), T.t("Das andere Gerät liegt neben dir. Ihr scannt euch gegenseitig einmal."), () -> name("", this::apply),
                T.t("Du hast eine Einladung mit Code und Zugriff auf die Datei des Teams."), () -> a.families.invited());
    }

    private void apply(String name) {
        try {
            Handover.show(a, T.t("Dein Beitrittscode"), T.t("Ein Admin tippt in der Organisation auf „Gerät oder Person hinzufügen“ und scannt diesen Code. Danach zeigt das andere Gerät einen Code, den du hier scannst."),
                    Frames.split(Pact.JOIN, Pact.ask(Sync.device(a)[1], Sync.self(a), name)), T.t("Weiter: Code vom Team scannen"), a::scanParts);
        } catch (GeneralSecurityException e) {
            a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
        }
    }

    /** Ein Gerät bittet um Aufnahme. */
    void request(byte[] raw) {
        Store s = home();
        if (s == null || s.role != Role.PARENT || Sync.active(a, s.id)) {
            a.toast(s == null || s.role != Role.PARENT ? T.t("Geräte nimmt nur ein Admin auf.") : T.t("Euer Team nutzt eine gemeinsame Datei. Lade das Gerät bitte darüber ein."));
            return;
        }
        try {
            Pact.Seat seat = Pact.seat(raw);
            Thing old = Person.mine(s.things, seat.phone);
            if (old == null && !place.isEmpty()) old = Place.find(s.things, place);
            boolean me = old != null && seat.phone.equals(Sync.self(a));
            Thing now = old;
            if (me) a.toast(T.t("Das ist der Code dieses Geräts."));
            else guard(() -> person(s.id, now, admit, seat));
        } catch (Pact.Wrong e) {
            a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen."));
        }
        place = "";
    }

    /** Zeigt allen im Team, was ihnen fehlt. */
    private void tell() {
        tell("");
    }

    /** only = nur für diese Person, leer = für alle. */
    private void tell(String only) {
        int f = Homes.org(a);
        Handover.work(a, () -> {
            byte[] b = stand(f, only);
            return b.length == 0 ? Frames.Strip.EMPTY : Frames.split(Pact.TEAM, b);
        }, r -> {
            if (r == null) a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
            else if (r == Frames.Strip.EMPTY) a.toast(T.t("Im Team ist noch kein anderes Gerät."));
            else {
                Sync.told(a, f);
                a.render();
                show(only, r);
            }
        });
    }

    /** Beide Geräte sprechen direkt miteinander, dann hat danach jedes alles. */
    private void show(String only, Frames.Strip codes) {
        Store s = home();
        int others = 0;
        Thing me = Homes.self(a, s);
        for (Thing t : s.things) if (t.kind.equals(Thing.PERSON) && t.count == Person.JOINED && (me == null || !t.id.equals(me.id))) others++;
        boolean one = !only.isEmpty() || others == 1;
        Handover.show(a, T.t("Stand für das Team"), T.t("Auf dem anderen Gerät „Code scannen“ oder „Stand vom Team scannen“ antippen. Nur Geräte eures Teams können ihn lesen."), codes, "", null, new Handover.Service() {
            private int done;

            @Override
            public Direct.Talk talk() {
                return new Talk(true, only);
            }

            @Override
            public boolean served(Direct.Talk t, AlertDialog d, TextView say, int n) {
                Heard last = ((Talk) t).last;
                if (last == null) return false;
                int now = ++done;
                a.handler.post(() -> {
                    if (a.isDestroyed()) return;
                    if (one) {
                        d.dismiss();
                        told(last, last.owes == 0 && !last.lacks);
                    } else say.setText("✓ " + T.t("Direkt abgeglichen: {0}", now));
                });
                return one;
            }
        });
    }

    /** Der verschlüsselte Stand für eine Person oder alle. Merkt sich dabei, was hier neu ist. */
    private byte[] stand(int f, String only) throws GeneralSecurityException {
        Store s = new Store(a, f);
        Thing me = Homes.self(a, s);
        Known k = Sync.known(a, f);
        byte[] b = me == null ? new byte[0] : Place.stand(s, k, me.id, only, Sync.device(a), System.currentTimeMillis());
        Sync.known(a, f, k);
        return b;
    }

    // ---------------------------------------------------------------- Direkt von Gerät zu Gerät

    /** Beide Seiten schicken sich ihren Stand, bis keiner mehr etwas fehlt. */
    private final class Talk implements Direct.Talk {
        private final boolean host;
        private String only;
        Heard last;

        Talk(boolean host, String only) {
            this.host = host;
            this.only = only;
        }

        @Override
        public byte[] tell() throws Exception {
            // Hat das andere Gerät alles bestätigt, ist Schluss.
            if (host && last != null && last.owes == 0 && !last.lacks) return new byte[0];
            return stand(Homes.org(a), only);
        }

        @Override
        public void hear(byte[] raw) throws Exception {
            boolean fresh = last != null && last.fresh;
            last = take(raw);
            last.near = true;
            last.fresh |= fresh;
            only = last.from;
        }
    }

    /** Das andere Gerät wartet auf eine Verbindung. */
    void near(Near near) {
        Talk talk = new Talk(false, "");
        Handover.work(a, () -> {
            try {
                Handover.join(a, near, talk);
                return "";
            } catch (Stop e) {
                return e;
            }
        }, r -> {
            if (r instanceof Stop) ((Stop) r).say.run();
            else if (talk.last != null) told(talk.last, "".equals(r) || talk.last.owes == 0 && !talk.last.lacks);
            else Handover.unreachable(a);
        });
    }

    // ---------------------------------------------------------------- Stand übernehmen

    /** Was beim Übernehmen herauskam. */
    private static final class Heard {
        int home, news, owes;
        boolean fresh, lacks, near;
        String from, title;
    }

    /** Der Stand passt nicht. Warum, steht in say. */
    private static final class Stop extends Exception {
        final transient Runnable say;

        Stop(Runnable say) {
            this.say = say;
        }
    }

    /** Übernimmt den Stand eines anderen Geräts im Team, auch auf einem Gerät, das gerade beitritt. */
    void hear(byte[] raw) {
        Handover.<Runnable>work(a, () -> {
            try {
                Heard h = take(raw);
                return () -> told(h, true);
            } catch (Stop e) {
                return e.say;
            }
        }, Runnable::run);
    }

    /** Läuft im Hintergrund. */
    private Heard take(byte[] raw) throws Stop {
        Heard h = new Heard();
        int f = Homes.org(a);
        h.fresh = f < 0;
        try {
            Store s = h.fresh ? null : new Store(a, f);
            byte[] org = Pact.sender(raw);
            if (!h.fresh && (Place.org(s.things) == null || !Sync.paired(a, f))) throw new Stop(() -> a.toast(T.t("Dieser Code gehört zu einem anderen Team.")));
            org.json.JSONObject o = Pact.hear(Sync.device(a), raw);
            h.from = o.optString("from");
            if (!h.fresh && s.gone(h.from)) throw new Stop(() -> a.toast(T.t("Dieses Gerät habt ihr aus dem Team entfernt.")));
            if (!h.fresh) {
                Thing me = Person.mine(s.things, Sync.self(a));
                boolean same = java.util.Arrays.equals(org, Place.keys(Place.org(s.things))[1]);
                if (me == null || !Place.proven(s.things, o, org, Sync.device(a), me.id, System.currentTimeMillis())) throw new Stop(() -> new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(same || !o.has("seals") ? T.t("Dieses Gerät kann nicht prüfen, von wem der Code kommt. Zeigt ihn noch einmal neu, er gilt eine Stunde. Ist das andere Gerät neu im Team oder hat es eine ältere Version, gleicht euch zuerst mit dem Gerät eines Admins ab.")
                        : T.t("Dieser Code gehört zu einem anderen Team.")).setPositiveButton(T.t("Gut"), null).show());
            }
            if (h.fresh) {
                // Erst prüfen, dann anlegen.
                Store.checkShared(o.getJSONObject("all").toString());
                s = new Store(a, f = Homes.addOrg(a, ""));
            }
            Known k = Sync.known(a, f);
            h.home = f;
            h.news = Place.hear(s, k, o);
            h.owes = k.owes(h.from);
            h.lacks = k.lacks(h.from);
            Sync.known(a, f, k);
            Sync.paired(a, s);
            // Hat das andere Gerät schon alles von hier, muss niemand zurückzeigen.
            if (h.owes == 0) Sync.told(a, f);
            Thing t = Place.org(s.things);
            h.title = t == null ? "" : t.title;
            return h;
        } catch (Pact.Wrong e) {
            throw new Stop(() -> new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(T.t("Dieser Code ist nicht für dieses Gerät. Vielleicht kennt das andere Gerät deines noch nicht, oder es gehört nicht mehr zum Team. Gleicht euch zuerst mit dem Gerät eines Admins ab.")).setPositiveButton(T.t("Gut"), null).show());
        } catch (GeneralSecurityException | org.json.JSONException e) {
            throw new Stop(() -> a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen.")));
        }
    }

    /** whole = im WLAN bis zum Ende gekommen oder per QR-Code. */
    private void told(Heard h, boolean whole) {
        if (!h.title.isEmpty()) Homes.name(a, h.home, h.title);
        a.start.finish();
        a.reload();
        a.open(MainActivity.ORG);
        String done = h.fresh ? T.t("Dieses Gerät kennt jetzt alle Kinder, Gruppen und Dokumente eurer Organisation.") : h.news > 0 || h.near ? T.t("Alles Neue ist übernommen.") : T.t("Hier war schon alles auf diesem Stand.");
        Popup d = new Popup(a);
        d.setTitle(h.lacks ? T.t("Es fehlt noch etwas") : h.fresh ? T.t("Willkommen im Team") : T.t("Abgeglichen"));
        if (h.near && whole) {
            Sync.told(a, h.home);
            d.setMessage(done + "\n\n" + T.t("Beide Geräte sind jetzt gleich.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        d.setMessage(h.lacks ? T.t("Dieses Gerät war länger nicht dabei. Zeige jetzt deinen Stand zurück, dann weiß das andere Gerät, was hier fehlt, und zeigt es dir.")
                : done + "\n\n" + (h.owes > 0 ? T.t("Zeige jetzt deinen Stand zurück, damit auch das andere Gerät deine Änderungen bekommt.") : T.t("Beide Geräte sind jetzt gleich.") + (h.news > 0 ? " " + T.t("Zeige zur Bestätigung noch deinen Code zurück, meist ist es nur einer. Dann überträgt das andere Gerät beim nächsten Mal nur Neues.") : "")));
        if (h.owes == 0 && !h.lacks && h.news == 0) d.setPositiveButton(T.t("Gut"), null).show();
        else d.setNegativeButton(h.owes > 0 || h.lacks ? T.t("Später") : T.t("Gut"), null).setPositiveButton(T.t("Meinen Stand zeigen"), (x, w) -> tell(h.from)).show();
    }

    /** admin = für neue Personen vorgewählt. seat = ein gescanntes Gerät, das jetzt dazukommt, sonst null. */
    private void person(int f, Thing old, boolean admin, Pact.Seat seat) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Tablet Marienkäfer"), old != null ? old.title : seat != null ? seat.name : "");
        int[] role = {old == null ? admin ? 1 : 0 : old.state == Role.PARENT ? 1 : 0}, rights = {old == null || old.state == Role.PARENT ? Place.TEAM : Place.rights(old)};
        box.addView(name);
        LinearLayout list = Ui.column(a);
        box.addView(Ui.choice(a, new String[] {T.t("Team"), T.t("Admin")}, role[0], i -> {
            role[0] = i;
            list.setVisibility(i == 0 ? android.view.View.VISIBLE : android.view.View.GONE);
        }), Ui.full(a, 10));
        box.addView(Ui.text(a, T.t("Admins dürfen alles. Nur sie laden ein und vergeben Rechte."), 14, Ui.DIM), Ui.full(a, 6));
        list.addView(Ui.text(a, T.t("Was darf diese Person?"), 14, Ui.DIM));
        for (int i = 0; i < Place.RIGHTS.length; i++) {
            int bit = 1 << i;
            Handover.check(a, list, T.t(Place.RIGHTS[i]), (rights[0] & bit) != 0).setOnCheckedChangeListener((v, on) -> rights[0] = on ? rights[0] | bit : rights[0] & ~bit);
        }
        list.setVisibility(role[0] == 0 ? android.view.View.VISIBLE : android.view.View.GONE);
        box.addView(list, Ui.full(a, 14));
        AlertDialog[] shown = new AlertDialog[1];
        java.util.function.Supplier<String> save = () -> {
            if (LifePage.get(name).isEmpty()) {
                a.toast(T.t("Bitte gib einen Namen ein."));
                return null;
            }
            Store s = new Store(a, f);
            Thing t = old == null ? null : Place.find(s.things, old.id);
            if (t == null) s.things.add(t = Person.make("", Role.CARER, ""));
            t.title = LifePage.get(name);
            boolean before = Place.ready(s.things);
            t.state = role[0] == 1 ? Role.PARENT : Role.CARER;
            t.text = role[0] == 1 || rights[0] == Place.TEAM ? "" : rights[0] + "";
            if (before && !Place.ready(s.things)) a.toast(T.t("Jetzt gibt es nur noch einen Admin. Neue Kinder nehmt ihr erst wieder mit zwei Admins auf."));
            if (seat != null) {
                try {
                    Person.pair(t, seat.phone, seat.pub);
                    Thing me = Homes.self(a, s);
                    Person.pair(me, Sync.self(a), Sync.device(a)[1]);
                } catch (GeneralSecurityException e) {
                    a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
                    return null;
                }
            }
            changed(s);
            if (seat != null) {
                Sync.paired(a, new Store(a, f));
                a.render();
                Known k = Sync.known(a, f);
                k.forget(t.id);
                Sync.known(a, f, k);
                tell(t.id);
            }
            return t.id;
        };
        boolean paired = Sync.paired(a, f);
        if (seat == null && paired && (old == null || old.count != Person.JOINED)) box.addView(Ui.button(a, T.t("Gerät per QR-Code aufnehmen"), true, v -> {
            String id = save.get();
            if (id == null) return;
            shown[0].dismiss();
            welcome(role[0] == 1, id);
        }), Ui.full(a, 14));
        if (seat == null && !paired) box.addView(Ui.button(a, old != null && old.count == Person.INVITED ? T.t("Einladung zeigen") : T.t("Gerät einladen"), old == null || old.count != Person.JOINED, v -> {
            String id = save.get();
            if (id == null) return;
            shown[0].dismiss();
            a.families.invite(f, id, old != null && old.count == Person.JOINED);
        }), Ui.full(a, 14));
        shown[0] = a.life.show(old == null ? T.t("Gerät oder Person hinzufügen") : old.title, box, save::get, old == null ? null : () -> new Popup(a).setTitle(T.t("{0} entfernen?", old.title))
                .setMessage((paired ? T.t("Neue Codes eures Teams kann dieses Gerät dann nicht mehr lesen. Was schon darauf ist, kann die App ohne gemeinsame Datei dort nicht löschen: Entfernt die Organisation bitte auf dem Gerät selbst. Zeigt danach allen anderen Geräten euren Stand.") : T.t("Beim nächsten Abgleich verschwinden Kinder und Dokumente von diesem Gerät. Nehmt der Person auch den Zugriff auf eure Datei. Offene Einladungen müsst ihr neu verschicken.")) + (old.state == Role.PARENT && old.count == Person.JOINED && Place.admins(new Store(a, f).things) <= Place.ADMINS ? "\n\n" + T.t("Danach gibt es nur noch einen Admin. Neue Kinder nehmt ihr erst wieder mit zwei Admins auf.") : ""))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    Store s = new Store(a, f);
                    s.things.removeIf(x -> x.id.equals(old.id));
                    if (old.count == Person.JOINED && Sync.active(a, f)) {
                        Person.renew(s.things);
                        Sync.forget(a, f, Person.phone(old));
                    }
                    changed(s);
                    if (old.count == Person.JOINED) renewed(f);
                }).show());
    }

    /** Ein entferntes Gerät kennt den Schlüssel der Organisation noch. */
    private void renewed(int f) {
        new Popup(a).setTitle(T.t("Neuer Schlüssel für die Organisation?")).setMessage(T.t("Das entfernte Gerät kennt euren bisherigen Schlüssel noch. Mit einem neuen kann es nichts mehr lesen, was Familien euch ab jetzt schicken.\n\nDanach zeigt ihr den anderen Geräten euren Stand, und jede Familie scannt euren Verbindungscode einmal neu. Kinder und Dokumente bleiben."))
                .setNegativeButton(T.t("Später"), null).setPositiveButton(T.t("Neuer Schlüssel"), (d, w) -> renew(f)).show();
    }

    private void renew(int f) {
        try {
            Store s = new Store(a, f);
            Place.renew(s.things);
            changed(s);
            new Popup(a).setTitle(T.t("Neuer Schlüssel gilt")).setMessage(T.t("Zeigt jetzt allen Geräten im Team euren Stand und den Familien beim nächsten Mal den Verbindungscode.")).setPositiveButton(T.t("Gut"), null).show();
        } catch (GeneralSecurityException e) {
            a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
        }
    }

    /** Einladung in das Team: erst nach dem Namen fragen. name = was in der Einladung steht. */
    void asked(Uri uri, String code, String name) {
        name(name, x -> joined(uri, code, x));
    }

    /** Fragt vor dem Beitritt nach dem Namen im Team. */
    private void name(String name, java.util.function.Consumer<String> done) {
        LinearLayout box = a.life.form();
        EditText mine = own();
        mine.setText(name);
        box.addView(Ui.text(a, T.t("Wie möchtest du in der Organisation heißen?"), 15, Ui.TEXT));
        box.addView(mine, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t(ONLY), 14, Ui.DIM), Ui.full(a, 4));
        AlertDialog d = a.life.show(T.t("Einem Team beitreten"), box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Weiter"));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (clean(mine).isEmpty()) {
                a.toast(T.t("Bitte gib einen Namen ein."));
                return;
            }
            d.dismiss();
            done.accept(clean(mine));
        });
    }

    private void joined(Uri uri, String code, String name) {
        if (Homes.org(a) >= 0) {
            a.toast(T.t("Auf diesem Gerät gibt es schon eine Organisation."));
            return;
        }
        int f = Homes.addOrg(a, "");
        try {
            Sync.connect(a, f, uri, code);
        } catch (SecurityException e) {
            Homes.remove(a, f);
            a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
            return;
        }
        Sync.carer(a, f);
        Sync.called(a, f, name);
        a.start.finish();
        a.reload();
        a.open(MainActivity.ORG);
        a.askNotifications();
        a.handler.postDelayed(a::syncNow, 300);
    }
}
