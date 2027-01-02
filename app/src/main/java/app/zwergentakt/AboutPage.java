package app.zwergentakt;

import android.content.Intent;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Notizen zu einem Kind oder einer Person der Familie: Lieblingsessen, Lieblingsfarbe, was tröstet und Eigenes. Felder siehe Thing.LIKES. */
final class AboutPage {
    static final String NAME = "Vorlieben und Notizen";
    /** Vorschläge mit ihrem Bild. Die Überschrift steht so in der Datei und wird erst beim Zeigen übersetzt. */
    static final String[][] KIDS = {{"Lieblingsessen", "🍝"}, {"Mag nicht essen", "🙅"}, {"Lieblingsfarbe", "🎨"}, {"Lieblingstier", "🐾"}, {"Kuscheltier", "🧸"}, {"Lieblingsspielzeug", "🪀"},
            {"Lieblingsbuch", "📖"}, {"Lieblingslied", "🎶"}, {"Das tröstet", "🤗"}, {"Einschlafritual", "🌙"}, {"Macht Angst", "🫣"}, {"Beste Freunde", "👫"}, {"Kleidergröße", "👕"}, {"Schuhgröße", "👟"}};
    static final String[][] ADULTS = {{"Lieblingsessen", "🍝"}, {"Mag nicht essen", "🙅"}, {"Lieblingsfarbe", "🎨"}, {"Kaffee oder Tee", "☕"}, {"Lieblingsblumen", "💐"}, {"Lieblingsmusik", "🎶"},
            {"Lieblingsbuch", "📖"}, {"Macht Freude", "✨"}, {"Kleidergröße", "👕"}, {"Schuhgröße", "👟"}};
    /** In Thing.state: Das dürfen auch Babysitter und Betreuung lesen. Eltern geben jede Notiz einzeln frei. */
    static final int SHARED = 1;
    /** Nicht in der Fassung für Google Play, dort klänge es nach Gesundheitsangaben. */
    private static final String FEAR = "Macht Angst";
    private final MainActivity a;
    /** Gezeigte Person und ihre Familie, leer = das gewählte Kind. */
    private String person = "";
    private int home, kid = -1;

    AboutPage(MainActivity a) {
        this.a = a;
    }

    // ---------------------------------------------------------------- Ohne Oberfläche

    /** Notizen zum Kind, zuerst die vorgeschlagenen in ihrer Reihenfolge. */
    static List<Thing> of(List<Thing> things) {
        return sort(Life.of(things, Thing.LIKES), KIDS);
    }

    /** Notizen zu einer Person in den Einträgen der Familie. */
    static List<Thing> of(List<Thing> things, Thing who) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : Life.of(things, Thing.TRAIT)) if (t.log.equals(who.id)) l.add(t);
        return sort(l, ideas(who));
    }

    static String[][] ideas(Thing who) {
        return who.state == Role.CHILD ? KIDS : ADULTS;
    }

    private static List<Thing> sort(List<Thing> l, String[][] ideas) {
        List<Thing> out = new ArrayList<>(l);
        out.sort((x, y) -> at(ideas, x.title) != at(ideas, y.title) ? Integer.compare(at(ideas, x.title), at(ideas, y.title)) : x.title.compareToIgnoreCase(y.title));
        return out;
    }

    private static int at(String[][] ideas, String title) {
        for (int i = 0; i < ideas.length; i++) if (ideas[i][0].equals(title)) return i;
        return ideas.length;
    }

    static String emoji(String title) {
        for (String[][] all : new String[][][] {KIDS, ADULTS}) for (String[] x : all) if (x[0].equals(title)) return x[1];
        return "📝";
    }

    /** Für die Babysitter-Ansicht, je Notiz eine Zeile. */
    static List<String> sitter(Store s) {
        List<String> l = new ArrayList<>();
        if (s.sees(Rights.ABOUT)) for (Thing t : of(s.things)) if (t.state == SHARED) l.add(words(t));
        return l;
    }

    private static String words(Thing t) {
        return T.t("{0}: {1}", T.t(t.title), t.text.replace("\n", ", "));
    }

    // ---------------------------------------------------------------- Seite

    void child(int k) {
        person = "";
        a.choose(k);
        a.open(MainActivity.ABOUT);
    }

    void person(int f, String id) {
        pick(f, id);
        a.open(MainActivity.ABOUT);
    }

    /** Aus der Suche: gleich die richtige Person zeigen. */
    void find(Store s, Thing t) {
        if (t.kind.equals(Thing.TRAIT)) pick(s.id, t.log);
        else if (t.kind.equals(Thing.LIKES)) person = "";
    }

    private void pick(int f, String id) {
        person = id;
        home = f;
        kid = a.store.id;
    }

    private static Thing who(Store s, String id) {
        for (Thing t : s.things) if (t.kind.equals(Thing.PERSON) && t.id.equals(id)) return t;
        return null;
    }

    private Store store() {
        return person.isEmpty() ? a.store : a.team.store(home);
    }

    void draw(LinearLayout page) {
        // Oben wurde ein anderes Kind gewählt, oder die Person gehört nicht mehr dazu.
        if (!person.isEmpty() && (kid != a.store.id || Arrays.stream(Homes.ids(a)).noneMatch(f -> f == home) || !store().sees(Rights.ABOUT) || who(store(), person) == null)) person = "";
        Store s = store();
        Thing who = person.isEmpty() ? null : who(s, person);
        String name = who == null ? a.babyName() : a.families.called(who);
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, NAME, T.t("Was {0} mag, braucht oder gar nicht leiden kann. So wissen es alle in der Familie.", name));
        people(page);
        if (!s.sees(Rights.ABOUT)) {
            a.life.hint(page, T.t("Diese Seite ist in dieser Familie für dich ausgeblendet."));
            return;
        }
        boolean may = Role.level(s.role, s.rights, Rights.ABOUT) == Rights.EDIT;
        List<Thing> have = who == null ? of(s.things) : of(s.things, who);
        page.addView(Ui.title(a, name));
        if (have.isEmpty()) a.life.hint(page, may ? T.t("Noch nichts notiert. Tippe unten auf einen Vorschlag.") : T.t("Noch nichts notiert."));
        for (Thing t : have) a.life.line(page, emoji(t.title) + " " + T.t(t.title), t.text + (who == null && t.state == SHARED ? "\n" + T.t("Auch für Babysitter und Betreuung") : ""), "", may ? () -> edit(t, t.title, false) : null);
        if (may) {
            String[][] all = who == null ? KIDS : ideas(who);
            List<String> ideas = new ArrayList<>();
            for (String[] x : all) if (Edition.medical || !x[0].equals(FEAR)) ideas.add(x[0]);
            a.life.suggest(page, ideas.toArray(new String[0]), have, x -> edit(null, x, false), () -> edit(null, "", true));
        }
        if (!have.isEmpty()) page.addView(Ui.button(a, T.t("Als Nachricht teilen"), false, v -> {
            List<String> l = new ArrayList<>();
            l.add(T.t("Notizen zu {0}:", name));
            for (Thing t : have) l.add(words(t));
            a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, String.join("\n", l)), T.t("Als Nachricht teilen")));
        }), Ui.full(a, 16));
        a.life.hint(page, who == null ? T.t("Babysitter und Betreuung sehen nur Notizen, die du einzeln dafür freigibst.") : T.t("Das sehen alle in dieser Familie, deren Rolle es erlaubt, auch {0}.", name));
        if (Edition.medical) a.life.hint(page, T.t("Allergien und Medikamente gehören auf die Notfallkarte."));
    }

    /** Zum Wechseln zwischen dem Kind und den Personen. Ohne Personen fehlt die Reihe. */
    private void people(LinearLayout page) {
        List<String> names = new ArrayList<>();
        List<Runnable> does = new ArrayList<>();
        int on = 0;
        names.add(a.babyName());
        does.add(() -> person = "");
        for (int f : Homes.ids(a)) {
            Store s = a.team.store(f);
            // Im Team einer Organisation haben solche Notizen nichts verloren.
            if (Homes.org(a, f) || !s.sees(Rights.ABOUT)) continue;
            Homes.self(a, s);
            for (Thing t : Person.all(s.things)) {
                if (t.id.equals(person) && f == home) on = names.size();
                String called = a.families.called(t);
                // Wer in zwei Familien steht, hat in jeder eigene Notizen.
                names.add(Homes.several(a) ? called + "\n" + Homes.name(a, f) : called);
                does.add(() -> pick(f, t.id));
            }
        }
        if (names.size() == 1) return;
        LinearLayout row = null;
        for (int i = 0; i < names.size(); i++) {
            int at = i;
            if (i % 3 == 0) {
                row = Ui.row(a);
                page.addView(row, Ui.full(a, i == 0 ? 14 : 6));
            }
            android.widget.TextView b = Ui.button(a, names.get(i), false, v -> {
                does.get(at).run();
                a.render();
            });
            b.setTextSize(14);
            b.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
            Ui.select(b, i == on);
            row.addView(b, Ui.share(a, i % 3 == 0 ? 0 : 6));
        }
        while (row.getChildCount() < 3) row.addView(new android.view.View(a), Ui.share(a, 6));
    }

    private void edit(Thing old, String title, boolean own) {
        boolean named = own || emoji(title).equals("📝");
        int id = store().id;
        String about = person;
        LinearLayout box = a.life.form();
        EditText name = named ? a.field(T.t("Worum geht es?"), title) : null, text = a.life.lines(T.t("Ein paar Worte"), old == null ? "" : old.text);
        text.setMinLines(2);
        box.addView(Ui.text(a, T.t("Schreib nur auf, was im Alltag hilft. Wer es in der Familie liest, legst du unter „Rollen und Berechtigungen“ fest."), 14, Ui.DIM));
        int[] open = {old == null ? 0 : old.state == SHARED ? SHARED : 0};
        if (named) box.addView(Speech.field(a, name, false), Ui.full(a, 8));
        box.addView(Speech.field(a, text, true), Ui.full(a, 8));
        if (about.isEmpty()) box.addView(Ui.choice(a, new String[] {T.t("Nur Familie"), T.t("Auch Betreuung")}, open[0], i -> open[0] = i), Ui.full(a, 12));
        a.life.show(named ? T.t("Eigene Notiz") : T.t(title), box, () -> {
            String head = named ? LifePage.get(name) : title, words = LifePage.get(text);
            if (head.isEmpty() || words.isEmpty()) {
                a.toast(T.t("Bitte fülle alles aus."));
                return;
            }
            Store s = at(id);
            Thing t = null;
            // Der Abgleich kann den Eintrag inzwischen ersetzt haben, deshalb noch einmal suchen.
            if (old != null) for (Thing x : s.things) if (x.id.equals(old.id)) t = x;
            if (t == null) {
                t = a.life.make(about.isEmpty() ? Thing.LIKES : Thing.TRAIT, "");
                t.log = about;
                s.things.add(t);
            }
            t.title = head;
            t.text = words;
            t.state = about.isEmpty() ? open[0] : 0;
            a.changed(s);
        }, old == null ? null : () -> new Popup(a).setTitle(T.t("{0} löschen?", T.t(old.title))).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
            Store s = at(id);
            s.things.removeIf(x -> x.id.equals(old.id));
            a.changed(s);
        }).show());
    }

    private Store at(int id) {
        return Homes.is(id) ? a.team.store(id) : id == a.store.id ? a.store : new Store(a, id);
    }
}
