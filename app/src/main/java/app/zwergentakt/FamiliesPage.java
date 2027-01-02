package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Familien mit ihren Kindern und Personen. Bei nur einer Familie steht sie gleich offen da. */
final class FamiliesPage {
    private final MainActivity a;
    /** Die geöffnete Familie, -1 = Übersicht. */
    private int open = -1;
    /** Wer eingeladen wird, sobald die Datei angelegt ist. */
    private String waiting = "";

    FamiliesPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        int[] ids = Homes.ids(a);
        boolean known = false;
        for (int f : ids) known |= f == open;
        int home = ids.length == 1 ? ids[0] : known ? open : -1;
        if (home >= 0) {
            boolean inside = ids.length > 1;
            page.addView(Ui.button(a, inside ? T.t("Alle Familien") : T.t("Zurück"), false, v -> {
                if (!inside) {
                    a.back();
                    return;
                }
                open = -1;
                a.render();
            }));
            family(page, home, inside);
            return;
        }
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, "Familie", T.t("Jede Familie hat eigene Personen, eine eigene Pinnwand und eigene Listen. Ein Kind kann in mehreren Familien sein, zum Beispiel bei Mama und bei Papa."));
        for (int f : ids) card(page, f);
        more(page);
    }

    void open(int home) {
        open = home;
        Homes.select(a, home);
        a.open(MainActivity.FAMILIES);
    }

    private void more(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Einladung annehmen"), false, v -> invited()), Ui.full(a, 18));
        page.addView(Ui.button(a, T.t("Weitere Familie anlegen"), false, v -> ParentLock.guard(a, ParentLock.FAMILY, () -> ask(T.t("Weitere Familie"), T.t("Zum Beispiel: Bei Papa"), "", s -> {
            open(Homes.add(a, s));
        }))), Ui.full(a, 8));
        a.life.hint(page, T.t("Eine weitere Familie brauchst du nur, wenn verschiedene Menschen Verschiedenes sehen sollen, etwa in Patchwork-Familien oder als Tagesmutter."));
    }

    private void ask(String title, String hint, String now, java.util.function.Consumer<String> done) {
        LinearLayout box = a.life.form();
        EditText e = a.field(hint, now);
        e.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Homes.LENGTH)});
        box.addView(e);
        a.life.show(title, box, () -> {
            String s = LifePage.get(e);
            if (!s.isEmpty()) done.accept(s);
        }, null);
    }

    /** Eine Familie in der Übersicht. */
    private void card(LinearLayout page, int f) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        String kids = names(Homes.kids(a, f)), people = people(f), stuck = Sync.blocked(a, f);
        box.addView(Ui.text(a, "●", 14, Homes.color(a, f)));
        box.addView(Ui.head(a, Homes.name(a, f), 19));
        box.addView(Ui.text(a, T.t("Kinder") + ": " + (kids.isEmpty() ? T.t("noch keine") : kids), 15, Ui.TEXT), Ui.full(a, 4));
        box.addView(Ui.text(a, T.t("Personen") + ": " + people, 15, Ui.TEXT), Ui.full(a, 2));
        box.addView(Ui.text(a, stuck.isEmpty() ? Sync.state(a, f) : stuck, 14, stuck.isEmpty() ? Ui.DIM : Ui.ACCENT), Ui.full(a, 4));
        // Bei mehreren Familien steht gleich in der Übersicht, welche schon umgestellt ist und welche noch wartet.
        if (Sync.active(a, f)) box.addView(Ui.text(a, T.t("Dateiformat") + " .zwergenfile: " + Sync.format(a, f), 14, Ui.DIM), Ui.full(a, 4));
        box.addView(Ui.button(a, T.t("Öffnen"), false, v -> open(f)), Ui.full(a, 10));
        page.addView(box, Ui.full(a, 10));
    }

    String names(List<Integer> ids) {
        List<String> l = new ArrayList<>();
        for (int x : ids) l.add(Children.name(a, x));
        return String.join(", ", l);
    }

    private String people(int f) {
        Store s = new Store(a, f);
        Homes.self(a, s);
        List<String> l = new ArrayList<>();
        for (Thing t : Person.all(s.things)) l.add(called(t));
        return String.join(", ", l);
    }

    String called(Thing t) {
        return !t.title.isEmpty() ? t.title : Person.phone(t).equals(Sync.self(a)) ? T.t("Du") : T.t("Person ohne Namen");
    }

    // ---------------------------------------------------------------- Eine Familie

    private void family(LinearLayout page, int f, boolean several) {
        Store s = new Store(a, f);
        Thing self = Homes.self(a, s);
        boolean parent = s.role == Role.PARENT, shared = Sync.active(a, f);
        a.life.head(page, "Familie", T.t("Hier legst du fest, wer zur Familie gehört. Pinnwand, Aufgaben, Einkauf und Abstimmungen sieht nur diese Familie."));
        a.life.line(page, Homes.name(a, f), T.t("Name der Familie"), parent ? T.t("Ändern") : "", !parent ? null : () -> guard(() -> ask(T.t("Name der Familie"), T.t("Zum Beispiel: Familie Sommer"), Homes.called(a, f), x -> {
            Homes.name(a, f, x);
            sync();
        })));

        page.addView(Ui.title(a, T.t("Kinder")));
        for (int k : Homes.kids(a, f)) {
            List<String> also = new ArrayList<>();
            for (int o : Homes.of(a, k)) if (o != f) also.add(Homes.name(a, o));
            a.life.line(page, Children.name(a, k), also.isEmpty() ? "" : T.t("Auch in: {0}", String.join(", ", also)), "", () -> kid(f, k));
        }
        if (Homes.kids(a, f).isEmpty()) a.life.hint(page, T.t("In dieser Familie ist noch kein Kind."));
        String wait = Sync.waiting(a, Sync.file(a, f));
        if (!wait.isEmpty()) page.addView(Ui.button(a, T.t("Neu geteilt: {0}. Hinzufügen", wait), true, v -> accept(Uri.parse(Sync.file(a, f)))), Ui.full(a, 10));
        if (parent) page.addView(Ui.button(a, T.t("Kind hinzufügen"), false, v -> guard(() -> addKid(f))), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Personen")));
        List<String> phones = new ArrayList<>();
        for (Thing t : Person.all(s.things)) {
            phones.add(Person.phone(t));
            boolean me = self != null && t.id.equals(self.id);
            String state = me ? T.t("Dieses Handy") : t.count == Person.JOINED ? T.t("Dabei mit eigenem Handy") : t.count == Person.INVITED ? T.t("Eingeladen, noch nicht dabei") : T.t("Ohne eigenes Handy");
            a.life.line(page, called(t), Role.name(s.things, t) + "\n" + state, parent || me ? T.t("Ändern") : "", parent || me ? () -> person(f, t) : s.sees(Rights.ABOUT) ? () -> a.about.person(f, t.id) : null);
        }
        if (shared) for (Map.Entry<String, String> p : Sync.names(a, f).entrySet()) {
            if (!phones.contains(p.getKey())) a.life.line(page, p.getValue(), T.t("Hat noch eine ältere Version. Ab 5.0 gleicht das Handy wieder ab und bekommt einen eigenen Code."), "", null);
        }
        if (parent) for (String who : a.hands.only(f)) if (!joined(who, Homes.kids(a, f))) a.life.line(page, who, T.t("Nur zur Betreuung") + "\n" + T.t("Sieht die Kinder nur während einer Übergabe"), T.t("Öffnen"), () -> a.open(MainActivity.CARE));
        if (parent) page.addView(Ui.button(a, T.t("Person hinzufügen"), true, v -> guard(() -> way(() -> person(f, null), () -> a.open(MainActivity.CARE)))), Ui.full(a, 10));
        a.life.hint(page, T.t("Eine Person braucht kein Handy, um Aufgaben zu bekommen oder abzustimmen. Mit einer Einladung ist sie auf dem eigenen Handy dabei."));
        page.addView(Ui.button(a, Look.mark("Rollen") + T.t("Rollen und Berechtigungen"), false, v -> guard(() -> {
            Homes.select(a, f);
            a.open(MainActivity.ROLES);
        })), Ui.full(a, 10));

        if (shared) shared(page, f, parent);
        else a.life.hint(page, T.t("Noch liegt alles nur auf diesem Handy. Bei der ersten Einladung legst du eine gemeinsame Datei an, zum Beispiel in Google Drive, danach gleichen sich eure Handys von selbst ab."));
        if (several) page.addView(Ui.button(a, T.t("Familie von diesem Handy entfernen"), false, v -> guard(() -> remove(f))), Ui.full(a, 18));
        else more(page);
    }

    private void guard(Runnable then) {
        ParentLock.guard(a, ParentLock.FAMILY, then);
    }

    private void sync() {
        a.render();
        a.handler.postDelayed(a::syncNow, 300);
    }

    private static final String OWN = "Jede Familie hat ihre eigene Datei und stellt für sich um. Andere Familien sind davon nicht betroffen.";

    /** Abgleich über die gemeinsame Datei. */
    private void shared(LinearLayout page, int f, boolean parent) {
        page.addView(Ui.title(a, T.t("Abgleich")));
        String wrong = Sync.versions(a, f), list = Sync.list(a, f);
        page.addView(Ui.text(a, Sync.state(a, f), 15, Sync.problem(a, f).isEmpty() ? Ui.DIM : Ui.ACCENT), Ui.full(a, 6));
        String proof = Sync.proof(a, f);
        if (!proof.isEmpty()) page.addView(Ui.text(a, proof, 15, Ui.DIM), Ui.full(a, 4));
        long got = Sync.got(a, f);
        if (got != 0) page.addView(Ui.text(a, T.t("Zuletzt Neues von den anderen: {0}", Ui.since(got)), 15, Ui.DIM), Ui.full(a, 4));
        if (Sync.unsent(a)) page.addView(Ui.text(a, T.t("Ein Eintrag von diesem Handy wartet noch auf den Abgleich."), 15, Ui.ACCENT), Ui.full(a, 4));
        page.addView(Ui.button(a, T.t("Jetzt abgleichen"), false, v -> a.syncBar.sync()), Ui.full(a, 8));
        a.life.hint(page, T.t("Das geht auch auf jeder Seite: oben mit dem Finger nach unten wischen."));
        if (!proof.isEmpty()) a.life.hint(page, T.t("„Abgeglichen“ heißt: Dieses Handy hatte Internet und hat die gemeinsame Datei gelesen und geschrieben. Übertragen muss sie der Speicherort, zum Beispiel Google Drive. Ob dein Stand bei den anderen ist, bestätigen deshalb deren Handys."));
        if (Sync.locked(a, f)) page.addView(Ui.button(a, T.t("Einladungscode eingeben"), true, v -> VaultForm.enterCode(a, f)), Ui.full(a, 8));
        check(page, f);
        Updates.family(a, page, f);
        if (!list.isEmpty()) page.addView(Ui.text(a, list, 14, Ui.DIM), Ui.full(a, 6));
        if (!wrong.isEmpty()) page.addView(Ui.text(a, wrong, 14, Ui.ACCENT), Ui.full(a, 6));
        page.addView(Ui.text(a, T.t("Dateiformat") + " .zwergenfile: " + Sync.format(a, f), 14, Ui.DIM), Ui.full(a, 6));
        page.addView(Ui.text(a, "🔑 " + Sync.guard(a, f), 14, Ui.DIM), Ui.full(a, 6));
        boolean more = Homes.ids(a).length > 1;
        if (more) a.life.hint(page, T.t(OWN));
        if (!Sync.modern(a, f)) {
            page.addView(Ui.button(a, "🎬  " + T.t("Umstellung als Simulation ansehen"), false, v -> Simulation.show(a, f, "", null)), Ui.full(a, 8));
            a.life.hint(page, T.t("Zeigt Schritt für Schritt, was bei der Umstellung passiert. Gerechnet wird nur mit einer Kopie, eure Datei bleibt, wie sie ist."));
        }
        if (parent && !Sync.modern(a, f) && !Sync.behind(a, f).isEmpty()) page.addView(Ui.button(a, T.t("Trotzdem umstellen"), false, v -> guard(() -> new Popup(a).setTitle(T.t("Trotzdem umstellen?"))
                .setMessage(T.t("Handys mit einer Version vor 6.0 können die gemeinsame Datei danach nicht mehr lesen, bis sie aktualisiert sind. Sinnvoll ist das nur, wenn ein Handy nicht mehr benutzt wird: {0}", String.join(", ", Sync.behind(a, f))) + (more ? "\n\n" + T.t(OWN) : ""))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Umstellen"), (d, w) -> {
                    Sync.force(a, f);
                    sync();
                }).show())), Ui.full(a, 8));
        a.life.hint(page, T.t("Bei geschlossener App wird etwa alle 5 Minuten abgeglichen. Ruht das Handy länger oder spart es Strom, macht Android das seltener."));
        if (AwakeForm.here()) page.addView(Ui.button(a, Look.mark(AwakeForm.NAME) + T.t(AwakeForm.NAME), false, v -> AwakeForm.show(a)), Ui.full(a, 8));
        if (MobileForm.here()) page.addView(Ui.button(a, T.t("Abgleich im Mobilfunk"), false, v -> MobileForm.show(a)), Ui.full(a, 8));
        if (parent && !Sync.others(a, f).isEmpty()) page.addView(Ui.button(a, T.t("Handys entfernen"), false, v -> guard(() -> forget(f))), Ui.full(a, 8));
        page.addView(Ui.button(a, T.t("Nicht mehr gemeinsam nutzen"), false, v -> guard(() -> new Popup(a).setTitle(T.t("Nicht mehr gemeinsam nutzen?"))
                .setMessage(T.t("Alle Einträge bleiben auf diesem Handy, gleichen sich aber nicht mehr ab. Die anderen machen ohne dich weiter."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Trennen"), (d, w) -> {
                    Sync.leave(a, f);
                    a.familyReady();
                    a.toast(T.t("Getrennt. Deine Einträge bleiben auf diesem Handy."));
                }).show())), Ui.full(a, 8));
    }

    /** Was dieses Handy selbst prüfen kann, und die Antworten der anderen. */
    private void check(LinearLayout page, int f) {
        page.addView(Ui.button(a, T.t("Abgleich prüfen"), false, v -> {
            Sync.ask(a, f);
            a.syncBar.sync(a::render, a::render);
            a.toast(T.t("Die anderen Handys werden gefragt."));
        }), Ui.full(a, 8));
        String net = MobileForm.net(a), problem = Sync.problem(a, f);
        Map<String, Boolean> reach = Sync.reach(a, f);
        if (!net.isEmpty() && !Sync.nonet(a)) mark(page, net, false);
        if (AwakeForm.limited(a)) mark(page, T.t("Dieses Handy lässt Zwergentakt im Hintergrund nicht arbeiten. Was hilft, steht unter „Energiesparen“."), false);
        if (problem.isEmpty() && net.isEmpty()) mark(page, T.t("Dieses Handy erreicht die gemeinsame Datei."), true);
        for (Map.Entry<String, Boolean> r : reach.entrySet()) mark(page, r.getKey(), r.getValue());
        if (reach.isEmpty()) a.life.hint(page, T.t("Noch hat sich kein anderes Handy gemeldet."));
        else if (reach.containsValue(false) || reach.containsValue(null)) a.life.hint(page, T.t("Ein Handy antwortet, sobald es abgleicht. Am schnellsten geht es, wenn dort Zwergentakt offen ist. Kommt nach 15 Minuten nichts, prüft auf beiden Handys, ob euer Speicherort, zum Beispiel Google Drive, Dateien nur über WLAN überträgt, und öffnet ihn dort einmal."));
    }

    /** ok = null heißt: noch offen. */
    private void mark(LinearLayout page, String text, Boolean ok) {
        page.addView(Ui.text(a, (ok == null ? "… " : ok ? "✓ " : "✕ ") + text, 15, ok == null ? Ui.DIM : ok ? Ui.TEXT : Ui.ACCENT), Ui.full(a, 8));
    }

    /** Alte Handys und deinstallierte Apps aus der Liste nehmen. */
    private void forget(int f) {
        Map<String, String> others = Sync.others(a, f);
        List<String> ids = new ArrayList<>(others.keySet()), gone = new ArrayList<>();
        new Popup(a).setTitle(T.t("Handys entfernen"))
                .setMultiChoiceItems(others.values().toArray(new String[0]), null, (d, i, on) -> {
                    if (on) gone.add(ids.get(i));
                    else gone.remove(ids.get(i));
                })
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    if (gone.isEmpty()) return;
                    Sync.forget(a, gone);
                    sync();
                    a.toast(T.t("Entfernt. Einträge bleiben erhalten. Benutzt jemand die App dort weiter, erscheint das Handy wieder."));
                }).show();
    }

    private void remove(int f) {
        new Popup(a).setTitle(T.t("{0} entfernen?", Homes.name(a, f)))
                .setMessage(T.t("Pinnwand, Aufgaben, Listen und Personen dieser Familie werden auf diesem Handy gelöscht. Die Kinder und ihre Einträge bleiben. Auf anderen Handys ändert sich nichts."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    Homes.remove(a, f);
                    open = -1;
                    a.familyReady();
                }).show();
    }

    // ---------------------------------------------------------------- Kinder

    private void kid(int f, int k) {
        List<String> names = new ArrayList<>();
        List<Runnable> does = new ArrayList<>();
        names.add(T.t("Anzeigen"));
        does.add(() -> {
            a.choose(k);
            a.open(0);
        });
        boolean parent = Sync.role(a, k) == Role.PARENT;
        if (parent) {
            names.add(T.t("Name, Geburtstag und Schlaf"));
            does.add(() -> {
                a.choose(k);
                a.editProfile();
            });
        }
        if (new Store(a, k).sees(Rights.ABOUT)) {
            names.add(Look.mark(AboutPage.NAME) + T.t(AboutPage.NAME));
            does.add(() -> a.about.child(k));
        }
        if (Homes.of(a, k).size() > 1) {
            names.add(T.t("Aus dieser Familie nehmen"));
            does.add(() -> guard(() -> {
                Sync.stop(a, f, k);
                a.familyReady();
            }));
        }
        if (Children.several(a)) {
            names.add(T.t("Von diesem Handy entfernen"));
            does.add(() -> guard(() -> removeKid(k)));
        }
        new Popup(a).setTitle(Children.name(a, k)).setItems(names.toArray(new String[0]), (d, i) -> does.get(i).run()).show();
    }

    private void removeKid(int k) {
        new Popup(a).setTitle(T.t("{0} entfernen?", Children.name(a, k)))
                .setMessage(T.t("Alle Einträge zu diesem Kind werden auf diesem Handy gelöscht. Speichere vorher eine Sicherung, falls du sie noch brauchst. Auf anderen Handys und in der gemeinsamen Datei bleiben sie."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (e, w) -> {
                    Children.remove(a, k);
                    SleepNote.cancel(a, k);
                    a.choose(Children.active(a));
                    ReminderReceiver.schedule(a, a.store);
                }).show();
    }

    /** Ein neues Kind oder eines, das schon in einer anderen Familie ist. */
    private void addKid(int f) {
        List<Integer> others = new ArrayList<>();
        // Wer ein Kind nur ansehen oder betreuen darf, gibt es nicht weiter.
        for (int k : Children.ids(a)) if (!Homes.of(a, k).contains(f) && new Store(a, k).hasBirthDay && Sync.role(a, k) == Role.PARENT) others.add(k);
        if (others.isEmpty()) {
            born(f);
            return;
        }
        String[] names = new String[others.size() + 1];
        for (int i = 0; i < others.size(); i++) names[i] = Children.name(a, others.get(i));
        names[others.size()] = T.t("Neues Kind");
        new Popup(a).setTitle(T.t("Kind hinzufügen")).setItems(names, (d, i) -> {
            if (i == others.size()) {
                born(f);
                return;
            }
            Runnable join = () -> {
                Homes.join(a, f, others.get(i), Circle.newSlot());
                a.familyReady();
            };
            if (!Sync.active(a, f)) join.run();
            else new Popup(a).setTitle(T.t("{0} teilen?", names[i])).setMessage(T.t("Danach sehen alle in dieser Familie die Einträge von {0}: {1}", names[i], people(f)))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Teilen"), (e, w) -> join.run()).show();
        }).show();
    }

    private void born(int f) {
        int k = Children.append(a);
        Homes.join(a, f, k, Circle.newSlot());
        Children.select(a, k);
        a.born();
    }

    /** Aus dem Menü: Bei mehreren Familien ist erst zu klären, wohin das Kind gehört. */
    void newKid() {
        int[] ids = Homes.ids(a);
        if (ids.length == 1) {
            born(ids[0]);
            return;
        }
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) names[i] = Homes.name(a, ids[i]);
        new Popup(a).setTitle(T.t("Zu welcher Familie gehört das Kind?")).setItems(names, (d, i) -> born(ids[i])).show();
    }

    // ---------------------------------------------------------------- Personen

    private void change(int f, String id, java.util.function.Consumer<Thing> change) {
        Store s = new Store(a, f);
        for (Thing t : new ArrayList<>(s.things)) if (t.id.equals(id)) change.accept(t);
        a.changed(s);
        a.handler.postDelayed(a::syncNow, 300);
    }

    /** Der Name der Person an diesem Handy, für alle Familien, in denen sie bisher so hieß. */
    void me(String name) {
        String before = a.store.me;
        a.store.me = name;
        a.store.save();
        Homes.renamed(a, before, name);
        a.render();
    }

    /** Eltern entscheiden für jede Person: fest in der Familie mit einer Rolle oder nur für die Zeit einer Übergabe. */
    void way(Runnable family, Runnable care) {
        LinearLayout box = a.life.form();
        AlertDialog[] d = new AlertDialog[1];
        String[] names = {T.t("In der Familie"), T.t("Nur zur Betreuung")}, texts = {
                T.t("Die Person sieht jederzeit, was du mit ihrer Rolle erlaubst. Das geht auch mit einer eigenen Rolle. Für ihr eigenes Handy braucht ihr eine gemeinsame Datei, zum Beispiel in Google Drive."),
                T.t("Die Person sieht die Kinder nur von der Übergabe bis zur Rückgabe. Dafür genügen QR-Codes. Rollen gelten hier nicht.")};
        for (int i = 0; i < names.length; i++) {
            Runnable next = i == 0 ? family : care;
            box.addView(Ui.button(a, (i == 0 ? "👨‍👩‍👧  " : "🧸  ") + names[i], i == 0, v -> {
                d[0].dismiss();
                next.run();
            }), Ui.full(a, i == 0 ? 4 : 20));
            box.addView(Ui.text(a, texts[i], 14, Ui.DIM), Ui.full(a, 6));
        }
        box.addView(Ui.text(a, T.t("Das entscheidest du für jede Person einzeln, auch bei Großeltern. Beides zusammen geht auch."), 14, Ui.DIM), Ui.full(a, 20));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        d[0] = new Popup(a).setTitle(T.t("Wie soll die Person dabei sein?")).setView(scroll).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    /** Familien dieser Kinder, die von diesem Handy aus verwaltet werden. */
    private List<Integer> homes(List<Integer> kids) {
        java.util.Set<Integer> l = new java.util.LinkedHashSet<>();
        for (int k : kids) for (int f : Homes.of(a, k)) if (Sync.role(a, f) == Role.PARENT) l.add(f);
        return new ArrayList<>(l);
    }

    private static Thing named(Store s, String name) {
        for (Thing t : Person.all(s.things)) if (!name.isEmpty() && t.state != Role.PARENT && t.title.trim().equalsIgnoreCase(name.trim())) return t;
        return null;
    }

    /** Ob jemand mit diesem Namen schon mit eigenem Handy zur Familie gehört. */
    boolean joined(String name, List<Integer> kids) {
        for (int f : homes(kids)) {
            Thing t = named(new Store(a, f), name);
            if (t != null && t.count == Person.JOINED) return true;
        }
        return false;
    }

    /** Nimmt jemanden in die Familie dieser Kinder auf. Bei mehreren Familien ist erst zu klären, in welche. */
    void join(String name, List<Integer> kids) {
        List<Integer> l = homes(kids);
        if (l.isEmpty()) return;
        java.util.function.IntConsumer go = f -> person(f, named(new Store(a, f), name), name);
        if (l.size() == 1) {
            go.accept(l.get(0));
            return;
        }
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = Homes.name(a, l.get(i));
        new Popup(a).setTitle(T.t("In welche Familie?")).setItems(names, (d, i) -> go.accept(l.get(i))).show();
    }

    /** t == null legt eine Person an. */
    void person(int f, Thing t) {
        person(f, t, "");
    }

    private void person(int f, Thing t, String called) {
        Homes.select(a, f);
        Store s = new Store(a, f);
        boolean parent = s.role == Role.PARENT, me = t != null && Person.phone(t).equals(Sync.self(a));
        Thing now = t == null ? Person.make(called, Role.CARER, "") : Person.bare(t);
        LinearLayout box = a.life.form();
        AlertDialog[] shown = new AlertDialog[1];
        EditText name = a.field(T.t("Name, zum Beispiel Oma Inge"), now.title);
        box.addView(Ui.text(a, T.t("Name"), 14, Ui.DIM));
        box.addView(name, Ui.full(a, 4));
        // Sich selbst nimmt niemand die Verwaltung weg, sonst bliebe vielleicht kein Elternteil übrig.
        if (parent && !me) a.team.pick(box, s, now, () -> LifePage.get(name), (role, own) -> {
            now.state = role;
            now.text = own;
        });
        else box.addView(Ui.text(a, T.t("Rolle") + ": " + Role.name(s.things, now), 15, Ui.TEXT), Ui.full(a, 12));
        java.util.function.Function<Boolean, String> save = quiet -> {
            String written = LifePage.get(name);
            if (written.isEmpty()) {
                if (!quiet) a.toast(T.t("Bitte gib der Person einen Namen."));
                return null;
            }
            if (t == null) {
                now.title = written;
                Store x = new Store(a, f);
                x.things.add(now);
                a.changed(x);
                a.handler.postDelayed(a::syncNow, 300);
                return now.id;
            }
            if (me) rename(f, t.id, written);
            else change(f, t.id, x -> {
                x.title = written;
                x.state = now.state;
                x.text = now.text;
            });
            return t.id;
        };
        if (t != null && !Homes.org(a, f) && s.sees(Rights.ABOUT)) box.addView(Ui.button(a, Look.mark(AboutPage.NAME) + T.t(AboutPage.NAME), false, v -> {
            if (save.apply(false) == null) return;
            shown[0].dismiss();
            a.about.person(f, t.id);
        }), Ui.full(a, 16));
        if (parent && !me) {
            int state = t == null ? Person.ALONE : t.count;
            box.addView(Ui.button(a, state == Person.INVITED ? T.t("Einladung zeigen") : state == Person.JOINED ? T.t("Auf ein neues Handy einladen") : T.t("Aufs eigene Handy einladen"), state != Person.JOINED, v -> {
                String id = save.apply(false);
                if (id == null) return;
                shown[0].dismiss();
                invite(f, id, state == Person.JOINED);
            }), Ui.full(a, 16));
            if (state == Person.INVITED) box.addView(Ui.button(a, T.t("Einladung zurücknehmen"), false, v -> {
                shown[0].dismiss();
                change(f, t.id, Person::alone);
                a.toast(T.t("Der Code gilt nicht mehr."));
            }), Ui.full(a, 8));
            if (state == Person.JOINED && !Person.code(t).isEmpty()) box.addView(Ui.button(a, T.t("Code für die Sicherungen dieser Person"), false, v -> new Popup(a).setTitle(called(t))
                    .setMessage(T.t("Ohne eigenes Passwort öffnet dieser Code die Sicherungen vom Handy dieser Person, falls es verloren geht:\n\n{0}\n\nEinladen kann man damit niemanden.", Person.code(t)))
                    .setPositiveButton(T.t("Schließen"), null).show()), Ui.full(a, 8));
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        AlertDialog.Builder b = new Popup(a).setTitle(t == null ? T.t("Neue Person") : called(t)).setView(scroll)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> save.apply(false));
        if (t != null && parent && !me) b.setNeutralButton(T.t("Entfernen"), (d, w) -> dismiss(f, t));
        shown[0] = b.show();
    }

    /** In der einzigen Familie heißt die Person überall so, sonst nur in dieser. */
    private void rename(int f, String id, String name) {
        if (!Homes.several(a) && !a.store.me.equals(name)) {
            a.store.me = name;
            a.store.save();
        }
        // Den eigenen Namen darf jede Rolle ändern.
        Store s = new Store(a, f);
        for (Thing t : s.things) if (t.id.equals(id)) t.title = name;
        s.write();
        sync();
    }

    private void dismiss(int f, Thing t) {
        boolean joined = t.count == Person.JOINED;
        new Popup(a).setTitle(T.t("{0} entfernen?", called(t)))
                .setMessage(joined ? T.t("Das Handy dieser Person gleicht danach nicht mehr ab. Was schon darauf ist, bleibt dort. Nimm der Person auch am Speicherort, zum Beispiel in Google Drive, den Zugriff auf „{0}“. Offene Einladungen musst du neu verschicken.", Sync.fileName(a, f)) : T.t("Aufgaben und Stimmen dieser Person bleiben erhalten."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Entfernen"), (d, w) -> {
                    Store s = new Store(a, f);
                    // Den früheren gemeinsamen Code kennt die Person auch, er fällt deshalb mit weg.
                    s.things.removeIf(x -> x.id.equals(t.id) || x.kind.equals(Thing.TRAIT) && x.log.equals(t.id) || t.count != Person.ALONE && x.kind.equals(Thing.KEY));
                    if (joined && Sync.active(a, f)) {
                        Person.renew(s.things);
                        Sync.forget(a, f, Person.phone(t));
                    }
                    a.changed(s);
                    a.handler.postDelayed(a::syncNow, 300);
                }).show();
    }

    // ---------------------------------------------------------------- Einladen

    void invite(int f, String person, boolean again) {
        if (!Sync.active(a, f)) {
            LinearLayout box = a.life.form();
            box.addView(Ui.text(a, Homes.org(a, f) ? T.t("So geht es: Du legst eine verschlüsselte Datei an, zum Beispiel in Google Drive, am besten mit einem Konto der Organisation. Danach gleichen sich eure Geräte von selbst ab. Familien bekommen diese Datei nie.") : T.t("So geht es: Du legst eine Datei in einem Cloud-Speicher an, zum Beispiel in Google Drive, und lädst die andere Person ein. Danach gleichen sich eure Handys von selbst ab."), 15, Ui.DIM));
            EditText me = a.field(Homes.org(a, f) ? T.t("Name, zum Beispiel Tablet Marienkäfer") : T.t("Dein Name, zum Beispiel Mama"), Homes.org(a, f) ? a.place.me() : new Store(a, f).me);
            box.addView(me, Ui.full(a, 12));
            new Popup(a).setTitle(T.t("Einmal vorbereiten")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
                if (Homes.org(a, f)) a.place.me(LifePage.get(me));
                else if (!LifePage.get(me).isEmpty()) me(LifePage.get(me));
                waiting = f + "\n" + person;
                a.pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(Zwergenfile.TYPE)
                        .putExtra(Intent.EXTRA_TITLE, "Zwergentakt " + Homes.name(a, f).replaceAll("[\\\\/:*?\"<>|]", " ") + Zwergenfile.END), MainActivity.NEW_FAMILY);
            }).show();
            return;
        }
        change(f, person, t -> {
            if (again || t.count != Person.INVITED || Sync.invite(a, f, t).isEmpty()) Person.invite(t);
        });
        invitation(f, person);
    }

    /** Die Datei ist ausgesucht. */
    void created(Uri uri) {
        if (Sync.home(a, uri.toString()) >= 0) {
            a.toast(T.t("Diese Datei wird schon benutzt."));
            return;
        }
        String[] w = waiting.split("\n");
        waiting = "";
        int f = w.length < 2 ? Homes.current(a) : Integer.parseInt(w[0]);
        Sync.create(a, f, uri);
        a.askNotifications();
        if (Homes.care(a, f)) {
            a.reload();
            a.open(MainActivity.CARE);
            a.handler.postDelayed(a::syncNow, 300);
        } else if (Homes.org(a, f)) {
            a.reload();
            a.open(MainActivity.ORG);
            a.handler.postDelayed(a::syncNow, 300);
        } else {
            open = f;
            a.familyReady();
        }
        if (w.length == 2) invite(f, w[1], false);
    }

    private void invitation(int f, String person) {
        Store s = new Store(a, f);
        Thing t = null;
        for (Thing x : s.things) if (x.id.equals(person)) t = x;
        if (t == null) return;
        boolean org = Homes.org(a, f);
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, Homes.care(a, f) ? T.t("Dieser Code gilt nur für {0} und für ein Handy. Nach dem Annehmen verfällt er. Danach tippst du auf „Jetzt übergeben“.", called(t)) : org ? T.t("Dieser Code gilt nur für {0} und für ein Gerät. Nach dem Annehmen verfällt er.", called(t)) : T.t("Dieser Code gilt nur für {0}, für ein Handy und mit der Rolle „{1}“. Nach dem Annehmen verfällt er.", called(t), Role.name(s.things, t)), 15, Ui.TEXT));
        box.addView(Ui.text(a, Homes.care(a, f) ? T.t("1. Öffne den Speicherort, zum Beispiel Google Drive, und suche „{0}“.\n2. Tippe auf Teilen, gib die Adresse der Person ein und wähle „Mitbearbeiter“.\n3. Auf dem anderen Handy Zwergentakt installieren und „Ich betreue Kinder“ wählen, sonst Orga, Betreuung, Ich betreue Kinder, Einladung mit Datei annehmen. In Google Drive zum Beispiel liegt die Datei unter „Für mich freigegeben“.\n4. Dort den Code scannen oder eintippen.\n\nTeile die Datei nur mit einzelnen Personen und nicht über einen offenen Link.", Sync.fileName(a, f)) : org ? T.t("1. Öffne den Speicherort, zum Beispiel Google Drive, und suche „{0}“. Nutzt ihr überall dasselbe Konto, geht es gleich mit 3 weiter.\n2. Tippe auf Teilen, gib die Adresse der Person ein und wähle „Mitbearbeiter“.\n3. Auf dem anderen Gerät Zwergentakt installieren und „Ich habe eine Einladung“ wählen.\n4. Dort den Code scannen oder eintippen.\n\nTeile die Datei nur mit dem Team, nie mit Familien und nicht über einen offenen Link.", Sync.fileName(a, f)) : T.t("1. Öffne den Speicherort, zum Beispiel Google Drive, und suche „{0}“.\n2. Tippe auf Teilen, gib die Adresse der Person ein und wähle „Mitbearbeiter“.\n3. Auf dem anderen Handy Zwergentakt installieren, dann Mehr, Familie, Einladung annehmen. In Google Drive zum Beispiel liegt die Datei unter „Für mich freigegeben“.\n4. Dort den Code scannen oder eintippen.\n\nTeile die Datei nur mit einzelnen Personen und nicht über einen offenen Link.", Sync.fileName(a, f)), 15, Ui.DIM), Ui.full(a, 10));
        TextView state = Ui.text(a, "", 15, Ui.ACCENT);
        box.addView(state, Ui.full(a, 10));
        VaultForm.invitation(a, box, Sync.invite(a, f, t), message(f, t));
        if (Sync.older(a, f)) box.addView(Ui.text(a, T.t("Ein Handy in eurer Familie hat noch eine ältere Version. Es gleicht erst wieder ab, wenn dort mindestens Version 5.0 läuft."), 14, Ui.ACCENT), Ui.full(a, 10));
        if (Sync.guarded(a, f)) box.addView(Ui.text(a, T.t("Die Einladung gilt 7 Tage. Auf dem anderen Handy muss mindestens Version 6.0.32 installiert sein."), 14, Ui.DIM), Ui.full(a, 10));
        else if (Sync.modern(a, f)) box.addView(Ui.text(a, T.t("Auf dem anderen Handy muss mindestens Version 6.0 installiert sein."), 14, Ui.DIM), Ui.full(a, 10));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        deliver(f, person, Sync.invite(a, f, t), state, new Popup(a).setTitle(T.t("Einladen: {0}", called(t))).setView(scroll).setPositiveButton(T.t("Fertig"), null).show());
    }

    /** Fertige Nachricht für WhatsApp, Mail und Co. Die Datei selbst gibt nur Google Drive frei, deshalb steht hier kein Link dazu. */
    private String message(int f, Thing t) {
        boolean care = Homes.care(a, f);
        String hello = t.title.isEmpty() ? T.t("Hallo!") : T.t("Hallo {0}!", t.title);
        return "👶 " + T.t("Zwergentakt - die Familienapp") + "\n" + T.t("Die App von Klein bis Groß") + "\n\n👋 " + hello + " " + (care ? T.t("Ich möchte dir mit der App Zwergentakt zeigen, was bei der Betreuung wichtig ist.") : Homes.org(a, f) ? T.t("Wir arbeiten im Team mit der App Zwergentakt, damit alle dieselben Kinder und Dokumente sehen.") : T.t("Wir organisieren unseren Familienalltag mit der App Zwergentakt und laden dich in unsere Familie ein."))
                + "\n\n📲 " + T.t("1. App installieren") + "\n▶️ " + T.t("Google Play: {0}", "https://play.google.com/store/apps/details?id=app.zwergentakt") + "\n💻 " + T.t("GitHub: {0}", Edition.medical ? Edition.URL + "/releases/latest" : Edition.URL)
                + (Sync.guarded(a, f) ? "\nℹ️ " + T.t("Bitte nimm mindestens Version 6.0.32.") : Sync.modern(a, f) ? "\nℹ️ " + T.t("Bitte nimm mindestens Version 6.0.") : "")
                + "\n\n💌 " + T.t("2. App öffnen und „Ich habe eine Einladung“ antippen. Nutzt du die App schon, findest du „Einladung annehmen“ unter Mehr.")
                + "\n\n📂 " + T.t("3. Diese freigegebene Datei öffnen, zum Beispiel in Google Drive unter „Für mich freigegeben“: {0}", Sync.fileName(a, f))
                + "\n\n🔑 " + T.t("4. Diesen Code eingeben: {0}", Sync.invite(a, f, t))
                + "\n\n🔒 " + T.t("Der Code gilt nur für dich und nur einmal. Bitte schick diese Nachricht nicht weiter.");
    }

    /** Solange ein Fenster offen ist, ruht der Abgleich der Seite dahinter. Die Einladung muss trotzdem gleich in die Datei, deshalb gleicht das Fenster selbst ab, bis die Person dabei ist. */
    private void deliver(int f, String person, String code, TextView state, AlertDialog d) {
        Runnable[] step = new Runnable[1];
        long[] last = {0};
        step[0] = () -> {
            if (a.isDestroyed() || !d.isShowing()) return;
            Thing now = null;
            for (Thing t : new Store(a, f).things) if (t.id.equals(person)) now = t;
            if (now != null && now.count == Person.JOINED) {
                d.dismiss();
                a.toast(T.t("{0} ist jetzt dabei.", called(now)));
                return;
            }
            boolean there = Sync.holds(a, f, code);
            String problem = Sync.problem(a, f);
            state.setText(!problem.isEmpty() ? T.t(problem) : there ? T.t("✓ Der Code steht in der gemeinsamen Datei. Bis er auf dem anderen Handy ankommt, kann es etwas dauern. Lass dieses Fenster so lange offen.") : T.t("Der Code wird in die gemeinsame Datei geschrieben …"));
            state.setTextColor(problem.isEmpty() && there ? Ui.TEXT : Ui.ACCENT);
            long time = android.os.SystemClock.elapsedRealtime();
            if (MainActivity.visible && !Sync.running() && (last[0] == 0 || time - last[0] > (there && MobileForm.metered(a) ? 60_000 : 10_000))) {
                last[0] = time;
                if (there) Sync.hurry(a);
                Sync.run(a, null);
            }
            a.handler.postDelayed(step[0], 1000);
        };
        step[0].run();
    }

    // ---------------------------------------------------------------- Einladung annehmen

    void invited() {
        guard(() -> {
            LinearLayout box = a.life.form();
            box.addView(Ui.text(a, T.t("1. Öffne die Datei, die für dich freigegeben wurde. In Google Drive zum Beispiel liegt sie unter „Für mich freigegeben“, deine eigene unter „Meine Ablage“.\n2. Scanne den Einladungscode vom anderen Handy oder tippe ihn ein.\n\nDeine bisherigen Einträge bleiben erhalten."), 15, Ui.DIM));
            new Popup(a).setTitle(T.t("Einladung annehmen")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                    .setPositiveButton(T.t("Datei öffnen"), (d, w) -> a.pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), MainActivity.OPEN_FAMILY)).show();
        });
    }

    /** Liest die Datei und fragt nur, was sich nicht von selbst ergibt. */
    void accept(Uri uri) {
        a.toast(T.t("Die Familie wird geladen."));
        new Thread(() -> {
            String text;
            try {
                text = Sync.fresh(a, uri);
            } catch (java.io.IOException | RuntimeException e) {
                text = null;
            }
            String file = text;
            a.handler.post(() -> {
                if (a.isDestroyed()) return;
                if (file == null) a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
                else VaultForm.openFamily(a, uri, file, (plain, code) -> admits(uri, plain, code), (plain, code) -> kids(uri, plain, code));
            });
        }).start();
    }

    /** Ob der Code hier noch gilt. Kaputte und fremde Dateien meldet kids. */
    private boolean admits(Uri uri, String plain, String code) {
        try {
            String home = Circle.read(plain).home;
            return home.isEmpty() || admits(uri, Thing.read(new org.json.JSONObject(home).optJSONArray("things")), code);
        } catch (JSONException e) {
            return true;
        }
    }

    private boolean admits(Uri uri, List<Thing> home, String code) {
        Thing key = Person.key(home), asked = Person.byCode(home, code);
        return home.isEmpty() || Person.mine(home, Sync.self(a)) != null || Sync.home(a, uri.toString()) >= 0 || asked != null && asked.count == Person.INVITED || key != null && key.title.equals(code);
    }

    private void kids(Uri uri, String plain, String code) {
        Circle circle;
        List<Thing> home;
        try {
            circle = Circle.read(plain);
            // Prüft vorab, ob sich alles lesen lässt.
            for (String k : circle.kids.values()) Store.checkShared(k);
            if (!circle.home.isEmpty()) Store.checkShared(circle.home);
            home = circle.home.isEmpty() ? new ArrayList<>() : Thing.read(new org.json.JSONObject(circle.home).optJSONArray("things"));
        } catch (JSONException e) {
            a.toast("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.") : T.t("Die gewählte Datei gehört zu keiner Familie."));
            return;
        }
        if (circle.kids.isEmpty() && home.isEmpty()) {
            a.toast(T.t("Die Datei ist noch leer. Öffne die App zuerst auf dem anderen Handy und warte kurz."));
            return;
        }
        if (!admits(uri, home, code)) {
            a.toast(T.t("Dieser Einladungscode gilt nicht mehr. Bitte lass dir eine neue Einladung geben."));
            return;
        }
        if (Place.org(home) != null) {
            if (Sync.home(a, uri.toString()) >= 0) a.toast(T.t("Diese Organisation ist hier schon eingerichtet."));
            else {
                Thing seat = Person.byCode(home, code);
                a.place.asked(uri, code, seat == null ? "" : seat.title);
            }
            return;
        }
        if (Hand.of(home) != null && !Hand.family(home)) {
            if (Sync.home(a, uri.toString()) >= 0) a.toast(T.t("Diese Betreuung ist hier schon eingerichtet."));
            else a.hands.joined(uri, code);
            return;
        }
        int f = Sync.home(a, uri.toString());
        if (f >= 0) circle.kids.keySet().removeIf(slot -> Sync.taken(a, f, slot));
        if (f >= 0 && circle.kids.isEmpty()) {
            a.toast(T.t("Diese Familie ist hier schon eingerichtet."));
            return;
        }
        next(uri, f, new TreeMap<>(circle.kids), code, new LinkedHashMap<>());
    }

    /** Ein Kind nach dem anderen. done: je Platz das Kind auf diesem Handy, -1 = neu. */
    private void next(Uri uri, int f, TreeMap<String, String> kids, String code, Map<String, Integer> done) {
        if (kids.isEmpty()) {
            connect(uri, f, code, done);
            return;
        }
        String slot = kids.firstKey(), kid = kids.remove(slot);
        int same = Circle.match(a, f, kid);
        if (same < 0 || done.containsValue(same)) {
            done.put(slot, -1);
            next(uri, f, kids, code, done);
            return;
        }
        String name = Circle.name(kid), here = Children.name(a, same);
        new Popup(a).setTitle(T.t("Ist {0} dasselbe Kind?", name.isEmpty() ? T.t("Kind") : name)).setCancelable(false)
                .setMessage(T.t("Auf diesem Handy gibt es schon {0}. Bei demselben Kind werden die Einträge zusammengeführt. Das lässt sich nicht rückgängig machen.", here))
                .setNegativeButton(T.t("Nein, anderes Kind"), (d, w) -> {
                    done.put(slot, -1);
                    next(uri, f, kids, code, done);
                })
                .setPositiveButton(T.t("Ja, zusammenführen"), (d, w) -> {
                    done.put(slot, same);
                    next(uri, f, kids, code, done);
                }).show();
    }

    private void connect(Uri uri, int home, String code, Map<String, Integer> kids) {
        int f = home >= 0 ? home : Homes.add(a, "");
        // Wer zur Familie gehört, betreut nicht nur.
        StartPage.carer(a, false);
        if (home < 0) {
            try {
                Sync.connect(a, f, uri, code);
            } catch (SecurityException e) {
                Homes.remove(a, f);
                a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
                return;
            }
            Sync.fresh(a, f);
        }
        int first = -1;
        for (Map.Entry<String, Integer> k : kids.entrySet()) {
            int id = k.getValue() < 0 ? Children.blank(a) : k.getValue();
            if (id < 0) id = Children.append(a);
            // Aus einer Familie nur auf diesem Handy zieht das Kind um, sonst stünde es doppelt da.
            for (int o : Homes.of(a, id)) if (!Sync.active(a, o)) Homes.part(a, o, id);
            Homes.join(a, f, id, k.getKey());
            // Die Angaben zum Kind kommen aus der Datei.
            new Store(a, id).yieldProfile();
            if (first < 0) first = id;
        }
        Sync.welcome(a, uri.toString());
        Homes.settle(a);
        Homes.tidy(a);
        if (first >= 0) Children.select(a, first);
        Homes.select(a, f);
        open = f;
        a.askNotifications();
        a.familyReady();
    }
}
