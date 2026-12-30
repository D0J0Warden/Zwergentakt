package app.zwergentakt;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Geschenke für ein Kind: Ideen, was besorgt ist und wer es schenkt. Zu sehen für Eltern und Großeltern, siehe Rights.GIFTS. */
final class GiftPage {
    static final String NAME = "Geschenkliste";
    static final String[] STATES = {"Idee", "Besorgt", "Verschenkt"};
    private final MainActivity a;
    private boolean given;

    GiftPage(MainActivity a) {
        this.a = a;
    }

    static String who(Thing t) {
        int i = t.log.indexOf('\n');
        return i < 0 ? t.log : t.log.substring(0, i);
    }

    static String note(Thing t) {
        int i = t.log.indexOf('\n');
        return i < 0 ? "" : t.log.substring(i + 1);
    }

    /** Nach Anlass, die üblichen zuerst. */
    static Map<String, List<Thing>> by(List<Thing> all, boolean given) {
        Map<String, List<Thing>> m = new LinkedHashMap<>();
        for (String o : LifePage.OCCASIONS) m.put(o, new ArrayList<>());
        for (Thing t : Life.of(all, Thing.GIFT)) if (t.state == 2 == given) m.computeIfAbsent(t.text, k -> new ArrayList<>()).add(t);
        m.values().removeIf(List::isEmpty);
        for (List<Thing> l : m.values()) l.sort((x, y) -> x.state != y.state ? Integer.compare(x.state, y.state) : x.title.compareToIgnoreCase(y.title));
        return m;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        a.life.head(page, NAME, T.t("Geschenke für {0}: Ideen, was schon besorgt ist und wer es schenkt. Zu sehen für Eltern sowie Großeltern und Betreuung, nicht auf Handys mit der Rolle „Kind“.", a.babyName()));
        boolean may = a.store.can(Rights.GIFTS);
        if (!ParentLock.guards(a, ParentLock.GIFTS)) {
            a.life.hint(page, T.t("Nutzt dein Kind manchmal dieses Handy? Die Elternsperre hält diese Seite geschlossen."));
            page.addView(Ui.button(a, T.t("Elternsperre einrichten"), false, v -> a.open(MainActivity.SETTINGS)), Ui.full(a, 8));
        }
        if (may) page.addView(Ui.button(a, T.t("Geschenk eintragen"), true, v -> gift(null, "", LifePage.OCCASIONS[0])), Ui.full(a, 12));
        Map<String, List<Thing>> open = by(a.store.things, false), done = by(a.store.things, true);
        if (open.isEmpty()) a.life.hint(page, T.t("Noch keine Geschenke eingetragen."));
        list(page, open, may);
        if (may) wishes(page);
        if (done.isEmpty()) return;
        page.addView(Ui.button(a, given ? T.t("Verschenktes ausblenden") : T.t("Schon verschenkt"), false, v -> {
            given = !given;
            a.render();
        }), Ui.full(a, 18));
        if (given) list(page, done, may);
    }

    private void list(LinearLayout page, Map<String, List<Thing>> all, boolean may) {
        for (Map.Entry<String, List<Thing>> e : all.entrySet()) {
            page.addView(Ui.title(a, T.t(e.getKey())));
            long sum = 0;
            for (Thing t : e.getValue()) {
                sum += t.count;
                List<String> below = new ArrayList<>();
                below.add(T.t(STATES[Math.max(0, Math.min(2, t.state))]) + (who(t).isEmpty() ? "" : ", " + T.t("von {0}", who(t))));
                if (!note(t).isEmpty()) below.add(note(t));
                a.life.line(page, (t.state == 0 ? "💡 " : t.state == 1 ? "🎁 " : "✓ ") + t.title, String.join("\n", below), t.count > 0 ? LifePage.euro(t.count) : "", may ? () -> gift(t, "", t.text) : null);
                Attach.show(a, page, t);
            }
            if (sum > 0) page.addView(Ui.text(a, T.t("Zusammen {0}", LifePage.euro(sum)), 14, Ui.DIM), Ui.full(a, 8));
        }
    }

    /** Wünsche, zu denen noch nichts auf der Liste steht. */
    private void wishes(LinearLayout page) {
        List<Thing> l = new ArrayList<>();
        if (a.store.sees(Rights.WISHES)) for (Thing w : Life.of(a.store.things, Thing.WISH)) {
            boolean there = false;
            for (Thing g : Life.of(a.store.things, Thing.GIFT)) there |= g.title.equalsIgnoreCase(w.title) && g.text.equals(w.text);
            if (!there) l.add(w);
        }
        if (l.isEmpty()) return;
        page.addView(Ui.title(a, T.t("Von der Wunschliste")));
        a.life.hint(page, T.t("Tippe auf einen Wunsch, um ihn als Geschenk vorzumerken. Auf der Wunschliste ist davon nichts zu sehen."));
        for (Thing w : l) a.life.line(page, w.title, T.t(w.text) + (w.log.isEmpty() ? "" : "\n" + w.log), "+", () -> {
            Thing t = a.life.make(Thing.GIFT, w.title);
            t.text = w.text;
            t.log = "\n" + w.log;
            gift(null, t, w.text);
        });
    }

    private void gift(Thing old, String title, String occasion) {
        gift(old, old != null ? old : a.life.make(Thing.GIFT, title), occasion);
    }

    /** from = womit das Formular gefüllt ist. */
    private void gift(Thing old, Thing from, String first) {
        LinearLayout box = a.life.form();
        EditText name = a.life.names(box, T.t("Was soll es sein?"), old, from.title), who = a.field(T.t("Wer schenkt es? (optional)"), who(from)), price = a.life.number(T.t("Preis (optional)"), Money.text(from.count));
        EditText note = a.life.lines(T.t("Geschäft, Größe oder Link (optional)"), note(from));
        int[] state = {Math.max(0, Math.min(2, from.state))};
        String[] occasion = {first};
        box.addView(Ui.choice(a, T.all(STATES), state[0], i -> state[0] = i), Ui.full(a, 10));
        List<String> all = new ArrayList<>(Arrays.asList(LifePage.OCCASIONS));
        for (Thing t : a.store.things) if ((t.kind.equals(Thing.GIFT) || t.kind.equals(Thing.WISH)) && !t.text.isEmpty() && !all.contains(t.text)) all.add(t.text);
        TextView when = Ui.button(a, T.t("Anlass: {0}", T.t(first)), false, null);
        when.setOnClickListener(v -> {
            String[] names = new String[all.size() + 1];
            for (int i = 0; i < all.size(); i++) names[i] = T.t(all.get(i));
            names[all.size()] = T.t("Eigener Anlass");
            new Popup(a).setTitle(T.t("Anlass")).setItems(names, (d, i) -> {
                if (i < all.size()) {
                    occasion[0] = all.get(i);
                    when.setText(T.t("Anlass: {0}", names[i]));
                    return;
                }
                EditText own = a.field(T.t("Anlass, zum Beispiel Taufe"), "");
                LinearLayout one = a.life.form();
                one.addView(own);
                a.life.show(T.t("Eigener Anlass"), one, () -> {
                    if (LifePage.get(own).isEmpty()) return;
                    occasion[0] = LifePage.get(own);
                    when.setText(T.t("Anlass: {0}", occasion[0]));
                }, null);
            }).show();
        });
        box.addView(when, Ui.full(a, 8));
        box.addView(who, Ui.full(a, 8));
        box.addView(price, Ui.full(a, 8));
        box.addView(note, Ui.full(a, 8));
        Attach more = new Attach(a, old, note);
        box.addView(more.view, Ui.full(a, 10));
        a.life.hint(box, T.t("Fotos und Aufnahmen bleiben auf diesem Handy, der Text geht an die Familie."));
        a.life.show(T.t("Geschenk"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            List<String> named = old == null ? Life.lines(LifePage.get(name)) : java.util.Collections.singletonList(LifePage.get(name));
            for (int i = 0; i < named.size(); i++) {
                Thing t = old == null ? a.life.make(Thing.GIFT, "") : old;
                t.title = named.get(i);
                t.text = occasion[0];
                t.state = state[0];
                // Preis, Notiz, Foto und Aufnahme gehören zu dem, was zuerst genannt wurde.
                if (i == 0) t.count = Math.max(0, Life.money(LifePage.get(price)));
                t.log = LifePage.get(who) + "\n" + (i == 0 ? LifePage.get(note) : "");
                Life.put(a.store, t);
                if (i == 0) more.save(t);
                else a.changed();
            }
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }
}
