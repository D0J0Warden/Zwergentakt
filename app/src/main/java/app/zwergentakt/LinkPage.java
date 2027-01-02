package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONObject;

import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Beta: Seite der Familie. Ausgewählte Angaben gehen als verschlüsselter QR-Code an Kita oder Schule, Dokumente kommen genauso zurück, siehe Place. */
final class LinkPage {
    private final MainActivity a;

    LinkPage(MainActivity a) {
        this.a = a;
    }

    private Store home() {
        return a.team.home();
    }

    private void changed(Store s) {
        a.changed(s);
        a.handler.postDelayed(a::syncNow, 300);
    }

    private void guard(Runnable then) {
        ParentLock.guard(a, ParentLock.SCHOOL, then);
    }

    /** Für die Hinweise auf „Heute“, null = nichts. */
    String news() {
        int n = 0;
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            if (s.role == Role.PARENT) n += Place.open(s.things);
        }
        return n == 0 ? null : n == 1 ? T.t("Kita oder Schule wartet auf eine Antwort.") : T.t("Kita oder Schule wartet auf {0} Antworten.", n);
    }

    // ---------------------------------------------------------------- Seite

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.team.switcher(page);
        a.life.head(page, Place.FAMILY, T.t("Gib Kita, Schule oder Verein ausgewählte Angaben und bekomme Elternbriefe, Termine und mehr zurück. Alles wandert als verschlüsselter QR-Code von Bildschirm zu Kamera. Von zu Hause geht es nur, wenn die Einrichtung das anbietet und du zustimmst."));
        Handover.beta(a, page);
        Store s = home();
        if (!s.opens(MainActivity.LINKS)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        boolean parent = s.role == Role.PARENT;
        List<Thing> links = Life.of(s.things, Thing.LINK);
        if (parent) page.addView(Ui.button(a, "📷  " + T.t("Code scannen"), true, v -> guard(a::scanParts)), Ui.full(a, 14));
        if (links.isEmpty()) {
            page.addView(new android.view.View(a), new LinearLayout.LayoutParams(1, Ui.dp(a, 8)));
            a.start.point(page, "1️⃣", T.t("Verbinden"), T.t("Kita oder Schule nutzt Zwergentakt auch und zeigt dir ihren Verbindungscode. Den scannst du einmal."));
            a.start.point(page, "2️⃣", T.t("Auswählen"), T.t("Du wählst Kind und Angaben einzeln aus. Nichts geht ohne deine Auswahl hinaus."));
            a.start.point(page, "3️⃣", T.t("Zeigen"), T.t("Du hältst den QR-Code vor die Kamera der Einrichtung. Nur sie kann ihn öffnen."));
        } else {
            page.addView(Ui.title(a, T.t("Verbunden mit")));
            for (Thing t : links) link(page, s, t, parent);
        }
        List<Thing> letters = Place.letters(s.things);
        if (!links.isEmpty() || !letters.isEmpty()) {
            page.addView(Ui.title(a, T.t("Dokumente")));
            if (letters.isEmpty()) a.life.hint(page, T.t("Zeigt dir die Einrichtung ein Dokument als QR-Code, tippe oben auf „Code scannen“."));
            for (Thing t : letters) {
                Thing link = Place.find(s.things, Place.detail(t, "link"));
                String who = Place.detail(t, "who"), below = (link == null ? "" : link.title + ", ") + Ui.since(t.at) + (who.isEmpty() ? "" : ", " + who);
                boolean open = Place.asks(t) && t.state == 0;
                a.life.line(page, Look.sign(a, Place.SIGNS[Place.type(t)], 40), t.title, below + (open ? "\n" + T.t("Antwort fehlt noch") : t.state == Place.YES ? "\n✓ " + T.t("Mit Ja beantwortet") : t.state == Place.NO ? "\n✕ " + T.t("Mit Nein beantwortet") : ""), "", () -> letter(s.id, t.id));
            }
        }
        a.life.hint(page, T.t("Was die Einrichtung einmal gelesen hat, liegt auf ihren Geräten. Zurückholen kannst du es nicht, aber um Löschung bitten."));
    }

    private void link(LinearLayout page, Store s, Thing t, boolean parent) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        LinearLayout row = Ui.row(a);
        Look.lead(row, Look.sign(a, Place.EMOJI[t.state], 44));
        row.addView(Ui.head(a, t.title, 19), Ui.share(a, 0));
        box.addView(row);
        List<String> gave = new ArrayList<>();
        for (Map.Entry<String, Integer> k : kids(s.id).entrySet()) if (Place.given(t, k.getKey()) != null) gave.add(Children.name(a, k.getValue()));
        box.addView(Ui.text(a, gave.isEmpty() ? T.t("Noch keine Angaben gezeigt") : T.t("Angaben gezeigt für: {0}", String.join(", ", gave)), 15, Ui.DIM), Ui.full(a, 6));
        if (parent) {
            box.addView(Ui.button(a, T.t("Angaben auswählen und zeigen"), gave.isEmpty(), v -> guard(() -> choose(s.id, t.id))), Ui.full(a, 10));
            home(box, s, t, !gave.isEmpty());
            box.addView(Ui.button(a, T.t("Verwalten"), false, v -> guard(() -> manage(s.id, t.id))), Ui.full(a, 8));
        }
        page.addView(box, Ui.full(a, 10));
    }

    // ---------------------------------------------------------------- Post von zu Hause

    private void home(LinearLayout box, Store s, Thing t, boolean gave) {
        if (!Post.on(Post.way(t)) || !Mail.can()) return;
        if (!Mail.ready(a, s.id, t)) {
            box.addView(Ui.button(a, "📬  " + T.t("Auch von zu Hause antworten"), false, v -> guard(() -> agree(s.id, t.id))), Ui.full(a, 8));
            return;
        }
        int n = Mail.waiting(a, s.id, t.id);
        long last = Mail.last(a, s.id, t.id);
        box.addView(Ui.text(a, (last == 0 ? T.t("Post von zu Hause ist an.") : T.t("Post zuletzt geholt: {0}", Ui.since(last))) + (n == 0 ? "" : "\n" + T.t("Wartet auf Versand oder Bestätigung: {0}", n)), 14, n == 0 ? Ui.DIM : Ui.ACCENT), Ui.full(a, 8));
        if (!gave) box.addView(Ui.text(a, T.t("Das erste Mal zeigst du eure Angaben vor Ort als QR-Code. Danach geht es von zu Hause."), 14, Ui.DIM), Ui.full(a, 4));
        box.addView(Ui.button(a, "📬  " + T.t("Jetzt senden und holen"), n > 0, v -> Mail.run(a, s.id, t.id)), Ui.full(a, 8));
    }

    /** Erst mit dieser Zustimmung verlässt etwas das Handy auf einem anderen Weg als dem QR-Code. */
    private void agree(int f, String id) {
        Store s = new Store(a, f);
        Thing t = Place.find(s.things, id);
        if (t == null) return;
        JSONObject way = Post.way(t);
        List<String> l = new ArrayList<>();
        l.add(T.t("{0} bietet an, dass du auch von zu Hause antwortest und Dokumente bekommst. Alles ist verschlüsselt, lesen kann es nur die Einrichtung. Die App nimmt von selbst den Weg, der gerade geht:", t.title));
        if (Post.cloud(way)) l.add("☁️ " + T.t("Cloud der Einrichtung ({0}): Sie sieht deine Internetadresse, Zeit und Größe.", way.optString("url").substring(8)));
        if (!Post.onion(way).isEmpty() && Tor.can()) l.add("📮 " + T.t("Direkte Leitung über das Tor-Netz: Niemand dazwischen sieht, wer wem schreibt. Das dauert bis zu zwei Minuten."));
        if (!Post.matrix(way).isEmpty()) l.add("💬 " + T.t("Matrix-Messenger: Du brauchst dort ein eigenes Konto. Der Server sieht, wann du der Einrichtung schreibst."));
        l.add(T.t("Beim Öffnen der App sieht sie danach alle paar Stunden nach neuer Post. Du kannst das jederzeit unter „Verwalten“ ausschalten."));
        boolean account = !Post.cloud(way) && (Post.onion(way).isEmpty() || !Tor.can()) && !Post.matrix(way).isEmpty();
        new Popup(a).setTitle(T.t("Post von zu Hause")).setMessage(String.join("\n\n", l)).setNegativeButton(T.t("Nein"), null).setPositiveButton(T.t("Zustimmen"), (d, w) -> {
            // Geht es nur mit einem Konto, gilt die Zustimmung erst nach der Anmeldung.
            if (account && Mail.account(a, f, id).isEmpty()) account(f, id);
            else agreed(f, id);
        }).show();
    }

    private void agreed(int f, String id) {
        Store now = new Store(a, f);
        Thing x = Place.find(now.things, id);
        if (x == null) return;
        if (!Post.agreed(x)) {
            Post.agree(x, true);
            changed(now);
        }
        a.render();
    }

    private void account(int f, String id) {
        Mail.login(a, T.t("Matrix-Messenger"), T.t("Melde dich mit deinem eigenen Konto an, zum Beispiel dem vom Messenger der Schule. Die App legt dort nur einen eigenen Raum für diese Post an und liest nichts anderes."), m -> {
            Mail.account(a, f, id, m);
            agreed(f, id);
        });
    }

    /** Fragt, wie es hinausgeht, wenn beides möglich ist. first = die Einrichtung kennt das Kind vielleicht noch nicht. */
    private void out(int f, Thing link, boolean first, JSONObject data, Runnable code) {
        if (first || !Mail.ready(a, f, link)) {
            code.run();
            return;
        }
        new Popup(a).setTitle(T.t("Für {0}", link.title)).setItems(new String[] {"📬  " + T.t("Von hier aus senden"), "🔳  " + T.t("QR-Code zeigen")}, (d, i) -> {
            if (i == 1) {
                code.run();
                return;
            }
            Mail.add(a, f, link.id, data);
            Mail.run(a, f, link.id);
        }).show();
    }

    /** Wie das Kind bei dieser Organisation heißt. */
    private String called(Thing link, String slot, int child) {
        String s = Place.alias(link, slot);
        return s.isEmpty() ? Children.name(a, child) : s;
    }

    /** Platz in der Familie und Kind. Der Platz ist auf allen Handys der Familie gleich. */
    private Map<String, Integer> kids(int f) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int k : Homes.kids(a, f)) if (new Store(a, k).hasBirthDay && Sync.role(a, k) == Role.PARENT) m.put(Homes.slot(a, f, k), k);
        return m;
    }

    // ---------------------------------------------------------------- Verbinden

    /** Der Verbindungscode einer Organisation ist gelesen. */
    void connect(byte[] raw) {
        Pact.Org o;
        try {
            o = Pact.org(raw);
        } catch (Pact.Wrong e) {
            a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen."));
            return;
        }
        Store s = home();
        if (s.role != Role.PARENT) {
            a.toast(T.t("Das können in eurer Familie nur Eltern ändern."));
            return;
        }
        Thing former = Place.former(s.things, o);
        if (former != null) {
            new Popup(a).setTitle(T.t("Neuer Schlüssel von {0}?", o.name)).setMessage(T.t("Ihr seid schon mit einer Einrichtung dieses Namens verbunden, aber der Schlüssel ist ein anderer. Das ist richtig, wenn sie ihn erneuert hat. Frag dort nach und vergleiche die Prüfzahl:\n\n{0}", Pact.check(o.pub)))
                    .setNegativeButton(T.t("Abbrechen"), null).setNeutralButton(T.t("Andere Einrichtung"), (d, w) -> connect(o)).setPositiveButton(T.t("Stimmt, erneuern"), (d, w) -> {
                        Store now = home();
                        Thing t = Place.find(now.things, former.id);
                        if (t == null) return;
                        Place.relink(t, o);
                        changed(now);
                        if (a.tab != MainActivity.LINKS) a.open(MainActivity.LINKS);
                        choose(now.id, t.id);
                    }).show();
            return;
        }
        connect(o);
    }

    private void connect(Pact.Org o) {
        new Popup(a).setTitle(T.t("Mit {0} verbinden?", o.name))
                .setMessage(T.t("Vergleiche die Prüfzahl mit der auf dem anderen Gerät:\n\n{0}\n\nStimmt sie, kommt der Code wirklich von dort. Noch werden keine Angaben übergeben.", Pact.check(o.pub)))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Stimmt, verbinden"), (d, w) -> {
                    try {
                        Store now = home();
                        Thing t = Place.link(now.things, o, System.currentTimeMillis());
                        changed(now);
                        if (a.tab != MainActivity.LINKS) a.open(MainActivity.LINKS);
                        choose(now.id, t.id);
                    } catch (GeneralSecurityException e) {
                        a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
                    }
                }).show();
    }

    /** Ob sich die eigene Familie mit der Organisation auf demselben Gerät verbinden kann. */
    boolean free() {
        Store s = home();
        return s.role == Role.PARENT && !kids(s.id).isEmpty();
    }

    /** Ob ein Dokument für eine Familie auf diesem Gerät ist. */
    boolean opens(byte[] raw) {
        for (int f : Homes.ids(a)) {
            Store s = new Store(a, f);
            if (s.role == Role.PARENT) for (Thing link : Life.of(s.things, Thing.LINK)) {
                try {
                    Pact.open(Place.keys(link), Place.other(link), raw);
                    return true;
                } catch (Pact.Wrong e) {
                    // Vielleicht die nächste.
                }
            }
        }
        return false;
    }

    private void manage(int f, String id) {
        Store s = new Store(a, f);
        Thing t = Place.find(s.things, id);
        if (t == null) return;
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Prüfzahl: {0}", Pact.check(Place.other(t))), 15, Ui.TEXT));
        AlertDialog[] shown = new AlertDialog[1];
        for (Map.Entry<String, Integer> k : kids(f).entrySet()) {
            if (Place.given(t, k.getKey()) == null) continue;
            String name = called(t, k.getKey(), k.getValue());
            box.addView(Ui.button(a, T.t("Um Löschung bitten: {0}", name), false, v -> {
                shown[0].dismiss();
                JSONObject bye = Place.bye(k.getKey(), name, System.currentTimeMillis());
                out(f, t, false, bye, () -> {
                    try {
                        Handover.show(a, T.t("Um Löschung bitten: {0}", name), T.t("Zeige diesen Code der Einrichtung. Dort steht dann, dass alles zu {0} gelöscht werden soll. Löschen muss es jemand mit dem Recht dazu.", name), Place.seal(t, bye));
                    } catch (GeneralSecurityException e) {
                        a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
                    }
                });
            }), Ui.full(a, 10));
        }
        if (Post.agreed(t)) {
            boolean matrix = !Post.matrix(Post.way(t)).isEmpty();
            String me = Mail.account(a, f, id);
            if (matrix && Mail.can()) box.addView(Ui.button(a, me.isEmpty() ? T.t("Mit Matrix-Konto anmelden") : T.t("Anderes Matrix-Konto statt {0}", me), false, v -> {
                shown[0].dismiss();
                account(f, id);
            }), Ui.full(a, 10));
            box.addView(Ui.button(a, T.t("Post von zu Hause ausschalten"), false, v -> {
                shown[0].dismiss();
                Mail.forget(a, f, id);
                Store now = new Store(a, f);
                Thing x = Place.find(now.things, id);
                if (x != null) Post.agree(x, false);
                changed(now);
                a.render();
            }), Ui.full(a, 10));
        }
        shown[0] = new Popup(a).setTitle(t.title).setView(box).setPositiveButton(T.t("Schließen"), null)
                .setNeutralButton(T.t("Verbindung entfernen"), (d, w) -> new Popup(a).setTitle(T.t("Verbindung entfernen?"))
                        .setMessage(T.t("Danach kannst du neue Dokumente von dort nicht mehr öffnen. Bitte vorher um Löschung, wenn die Einrichtung eure Angaben nicht behalten soll. Schon gelesene Dokumente bleiben hier."))
                        .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (e, x) -> {
                            Store now = new Store(a, f);
                            now.things.removeIf(y -> y.id.equals(id));
                            Mail.forget(a, f, id);
                            changed(now);
                        }).show()).show();
    }

    // ---------------------------------------------------------------- Angaben auswählen

    private void choose(int f, String link) {
        Map<String, Integer> kids = kids(f);
        if (kids.isEmpty()) {
            a.toast(T.t("In dieser Familie gibt es noch kein Kind mit Geburtstag."));
            return;
        }
        List<String> slots = new ArrayList<>(kids.keySet());
        if (slots.size() == 1) {
            select(f, link, slots.get(0), kids.get(slots.get(0)));
            return;
        }
        String[] names = new String[slots.size()];
        for (int i = 0; i < names.length; i++) names[i] = Children.name(a, kids.get(slots.get(i)));
        new Popup(a).setTitle(T.t("Für welches Kind?")).setItems(names, (d, i) -> select(f, link, slots.get(i), kids.get(slots.get(i)))).show();
    }

    /** Alles, was sich übergeben lässt. Fotos, Tagebuch und Schlaf gehören mit Absicht nicht dazu. */
    static List<Place.Fact> facts(Store kid) {
        List<Place.Fact> l = new ArrayList<>();
        List<String> who = new ArrayList<>();
        for (Thing t : Life.of(kid.things, Thing.PICKUP)) who.add(t.title + (t.text.isEmpty() ? "" : ", " + t.text));
        if (!who.isEmpty()) l.add(new Place.Fact("pickup", "Wer abholen darf", String.join("\n", who), false));
        // Kontakte zuerst, Gesundheit nur in der vollständigen Fassung.
        for (int i : new int[] {6, 7, 5, 0, 1, 2, 3, 4}) {
            if (i < 5 && !Edition.medical) continue;
            for (Thing t : Life.of(kid.things, Thing.INFO)) if (t.title.isEmpty() && t.id.equals("info-" + i) && !t.text.isEmpty()) l.add(new Place.Fact("info" + i, LifePage.INFOS[i], t.text, i < 5));
        }
        for (Thing t : Life.of(kid.things, Thing.INFO)) {
            boolean health = t.title.equals(LifePage.FIELDS[0]);
            if (!t.title.isEmpty() && !t.text.isEmpty() && (!health || Edition.medical)) l.add(new Place.Fact(t.id, t.title, t.text, health));
        }
        return l;
    }

    private void select(int f, String id, String slot, int child) {
        Store s = new Store(a, f), kid = new Store(a, child);
        Thing link = Place.find(s.things, id);
        if (link == null) return;
        Set<String> before = Place.given(link, slot);
        List<Place.Fact> facts = facts(kid);
        String name = Children.name(a, child);
        EditText called = a.field(T.t("Name für die Einrichtung"), called(link, slot, child));
        called.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(60)});
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Was darf {0} über {1} wissen? Jede Übergabe ersetzt die vorige.", link.title, name), 15, Ui.TEXT));
        box.addView(Ui.text(a, T.t("Du entscheidest frei, was du gibst. Für die Angaben dort ist die Einrichtung verantwortlich, um Löschung kannst du jederzeit bitten. Frage andere Personen, bevor du ihre Namen und Nummern weitergibst."), 14, Ui.DIM), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Name für die Einrichtung"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(called);
        box.addView(Ui.text(a, T.t("So heißt das Kind nur dort. In eurer Familie ändert sich nichts."), 14, Ui.DIM), Ui.full(a, 4));
        CheckBox born = Handover.check(a, box, T.t("Geburtstag: {0}", LifePage.date(kid.settings.birthDay)), before != null && before.contains("born"));
        List<CheckBox> checks = new ArrayList<>();
        boolean health = false;
        for (Place.Fact x : facts) {
            if (x.health && !health) box.addView(Ui.text(a, T.t("Gesundheit: nur ankreuzen, was die Einrichtung wirklich braucht."), 14, Ui.ACCENT), Ui.full(a, 10));
            health |= x.health;
            checks.add(Handover.check(a, box, T.t(x.name) + ": " + x.text.replace("\n", "; "), before != null && before.contains(x.key)));
        }
        if (facts.isEmpty()) box.addView(Ui.text(a, T.t("Kontakte und weitere Angaben trägst du auf der Notfallkarte ein, Abholberechtigte unter „Kita“."), 14, Ui.DIM), Ui.full(a, 8));
        EditText note = a.life.lines(T.t("Nachricht (optional), zum Beispiel: Wird heute von Oma abgeholt"), "");
        note.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(2000)});
        box.addView(Speech.field(a, note, false), Ui.full(a, 12));
        AlertDialog d = a.life.show(T.t("Angaben für {0}", link.title), box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Weiter"));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<Place.Fact> out = new ArrayList<>();
            List<String> keys = new ArrayList<>();
            if (born.isChecked()) keys.add("born");
            for (int i = 0; i < facts.size(); i++) if (checks.get(i).isChecked()) {
                out.add(facts.get(i));
                keys.add(facts.get(i).key);
            }
            String alias = Pact.clean(LifePage.get(called), 60).replace('\n', ' ');
            if (alias.isEmpty()) {
                a.toast(T.t("Bitte gib einen Namen ein."));
                return;
            }
            d.dismiss();
            JSONObject data = Place.gift(slot, alias, born.isChecked() ? kid.settings.birthDay : SleepMath.NO_DAY, out, LifePage.get(note), System.currentTimeMillis());
            try {
                Store now = new Store(a, f);
                Thing t = Place.find(now.things, id);
                if (t == null) return;
                Frames.Strip codes = Place.seal(t, data);
                if (codes != null) {
                    Place.given(t, slot, keys);
                    Place.alias(t, slot, alias.equals(name) ? "" : alias);
                    changed(now);
                }
                if (codes == null) Handover.show(a, "", "", null);
                else out(f, t, before == null, data, () -> Handover.show(a, T.t("Für {0}", link.title), T.t("Die Einrichtung tippt auf „Code einer Familie scannen“ und hält ihre Kamera hierauf. Nur sie kann den Code öffnen."), codes));
            } catch (GeneralSecurityException e) {
                a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
            }
        });
    }

    // ---------------------------------------------------------------- Dokumente

    /** Das Dokument einer Organisation ist gelesen. Es kann zu jeder Familie auf diesem Handy gehören. */
    void receive(byte[] raw) {
        List<Integer> homes = new ArrayList<>();
        homes.add(Homes.current(a));
        for (int f : Homes.ids(a)) if (f != homes.get(0)) homes.add(f);
        for (int f : homes) {
            Store s = new Store(a, f);
            if (s.role != Role.PARENT) continue;
            try {
                Thing t = Place.letter(s.things, raw, System.currentTimeMillis());
                Homes.select(a, f);
                changed(s);
                if (a.tab != MainActivity.LINKS) a.open(MainActivity.LINKS);
                letter(f, t.id);
                return;
            } catch (Pact.Wrong e) {
                // Vielleicht für eine andere Familie auf diesem Handy.
            }
        }
        new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(T.t("Dieses Dokument ist nicht für eure Familie bestimmt. Hast du der Einrichtung schon Angaben gezeigt? Erst danach kann sie euch etwas schicken.")).setPositiveButton(T.t("Gut"), null).show();
    }

    private void letter(int f, String id) {
        Store s = new Store(a, f);
        Thing t = Place.find(s.things, id);
        if (t == null) return;
        boolean parent = s.role == Role.PARENT;
        Thing link = Place.find(s.things, Place.detail(t, "link"));
        int type = Place.type(t);
        long day = Place.day(t), until = Place.until(t);
        LinearLayout box = a.life.form();
        String who = Place.detail(t, "who");
        box.addView(Ui.text(a, T.t(Place.TYPES[type]) + (link == null ? "" : ", " + link.title) + (who.isEmpty() ? "" : ", " + T.t("für {0}", who)), 14, Ui.DIM));
        if (day != 0) box.addView(Ui.text(a, type == Place.DATE ? a.more.when(day) : until > day ? T.t("{0} bis {1}", LifePage.date(day), LifePage.date(until)) : LifePage.date(day), 16, Ui.ACCENT), Ui.full(a, 6));
        if (!t.text.isEmpty()) {
            android.widget.TextView text = Ui.text(a, t.text, 16, Ui.TEXT);
            text.setTextIsSelectable(true);
            box.addView(text, Ui.full(a, 8));
        }
        AlertDialog[] shown = new AlertDialog[1];
        if (parent && type == Place.CLOSED && day != 0) box.addView(Ui.button(a, T.t("Als Schließtage bei der Kita eintragen"), true, v -> {
            shown[0].dismiss();
            closed(f, t);
        }), Ui.full(a, 14));
        else if (parent && day != 0) box.addView(Ui.button(a, T.t("In die Termine übernehmen"), type == Place.DATE, v -> {
            shown[0].dismiss();
            Thing date = a.life.make(Thing.DATE, t.title);
            date.at = type == Place.DATE ? day : java.time.LocalDate.ofEpochDay(day).atTime(8, 0).atZone(a.zone).toInstant().toEpochMilli();
            Dates.details(date, java.util.Collections.singleton(120), false, "");
            Homes.select(a, f);
            a.dates.edit(date);
        }), Ui.full(a, 14));
        if (parent && Place.asks(t) && link != null) {
            box.addView(Ui.text(a, t.state == 0 ? T.t("Die Einrichtung bittet um eine Antwort.") : t.state == Place.YES ? T.t("Deine Antwort: Ja") : T.t("Deine Antwort: Nein"), 15, Ui.ACCENT), Ui.full(a, 14));
            box.addView(Ui.button(a, t.state == 0 ? T.t("Antworten") : T.t("Antwort ändern oder noch einmal zeigen"), t.state == 0, v -> {
                shown[0].dismiss();
                guard(() -> answer(f, id));
            }), Ui.full(a, 8));
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(t.title).setView(scroll).setPositiveButton(T.t("Schließen"), null);
        if (parent) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            Store now = new Store(a, f);
            Thing from = Place.find(now.things, Place.detail(t, "link"));
            if (from != null) Post.hide(from, t);
            now.things.removeIf(x -> x.id.equals(id));
            changed(now);
        });
        shown[0] = b.show();
    }

    /** Kinder, zu denen die Organisation Angaben hat. */
    private List<Integer> known(int f, Thing letter) {
        Store s = new Store(a, f);
        Thing link = Place.find(s.things, Place.detail(letter, "link"));
        String who = Place.detail(letter, "who");
        List<Integer> l = new ArrayList<>(), named = new ArrayList<>();
        for (Map.Entry<String, Integer> k : kids(f).entrySet()) if (link == null || Place.given(link, k.getKey()) != null) {
            l.add(k.getValue());
            if (java.util.Arrays.asList(who.split(", ")).contains(link == null ? Children.name(a, k.getValue()) : called(link, k.getKey(), k.getValue()))) named.add(k.getValue());
        }
        return named.isEmpty() ? l : named;
    }

    private void pick(int f, Thing letter, java.util.function.IntConsumer done) {
        List<Integer> l = known(f, letter);
        if (l.isEmpty()) a.toast(T.t("In dieser Familie gibt es noch kein Kind mit Geburtstag."));
        else if (l.size() == 1) done.accept(l.get(0));
        else {
            String[] names = new String[l.size()];
            for (int i = 0; i < names.length; i++) names[i] = Children.name(a, l.get(i));
            new Popup(a).setTitle(T.t("Für welches Kind?")).setItems(names, (d, i) -> done.accept(l.get(i))).show();
        }
    }

    private void closed(int f, Thing letter) {
        pick(f, letter, child -> {
            Store s = child == a.store.id ? a.store : new Store(a, child);
            String id = "closed-" + letter.id;
            s.things.removeIf(x -> x.id.equals(id));
            Thing t = a.life.make(Thing.CLOSED, letter.title);
            t.id = id;
            t.at = Place.day(letter);
            t.count = (int) Math.max(1, Math.min(120, Place.until(letter) - t.at + 1));
            s.things.add(t);
            a.changed(s);
            a.askNotifications();
            a.toast(T.t("Eingetragen bei „Kita“ für {0}.", Children.name(a, child)));
        });
    }

    private void answer(int f, String id) {
        Store s = new Store(a, f);
        Thing t = Place.find(s.things, id);
        if (t == null) return;
        pick(f, t, child -> {
            LinearLayout box = a.life.form();
            int[] state = {t.state == Place.NO ? Place.NO : t.state == Place.YES ? Place.YES : 0};
            box.addView(Ui.text(a, t.title, 16, Ui.TEXT));
            box.addView(Ui.choice(a, new String[] {T.t("Ja"), T.t("Nein")}, state[0] - 1, i -> state[0] = i + 1), Ui.full(a, 10));
            EditText text = a.life.lines(T.t("Dazu möchte ich sagen (optional)"), Place.detail(t, "reply"));
            text.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(1000)});
            box.addView(Speech.field(a, text, false), Ui.full(a, 10));
            box.addView(Ui.text(a, T.t("Eine Antwort in der App ist keine Unterschrift. Verlangt die Einrichtung eine, gib sie auf Papier."), 14, Ui.DIM), Ui.full(a, 8));
            AlertDialog d = a.life.show(T.t("Antwort für {0}", Children.name(a, child)), box, () -> {}, null);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Weiter"));
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (state[0] == 0) {
                    a.toast(T.t("Bitte wähle Ja oder Nein."));
                    return;
                }
                d.dismiss();
                Store now = new Store(a, f);
                Thing x = Place.find(now.things, id), link = x == null ? null : Place.find(now.things, Place.detail(x, "link"));
                if (link == null) return;
                x.state = state[0];
                try {
                    JSONObject data = Place.answer(Homes.slot(a, f, child), called(link, Homes.slot(a, f, child), child), Place.detail(x, "doc"), state[0], LifePage.get(text), System.currentTimeMillis());
                    Frames.Strip codes = Place.seal(link, data);
                    changed(now);
                    out(f, link, false, data, () -> Handover.show(a, T.t("Antwort für {0}", link.title), T.t("Zeige diesen Code der Einrichtung. Erst wenn sie ihn gescannt hat, ist deine Antwort dort."), codes));
                } catch (GeneralSecurityException e) {
                    a.toast(T.t("Dieses Gerät kann die Verschlüsselung nicht einrichten."));
                }
            });
        });
    }
}
