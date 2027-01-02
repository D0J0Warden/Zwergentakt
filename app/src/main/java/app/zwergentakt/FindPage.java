package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Die Seiten „Einträge durchsuchen“ und „Papierkorb“, beide über alle Kinder und Familien dieses Handys. */
final class FindPage {
    static final String SEARCH = "Einträge durchsuchen", TRASH = "Papierkorb";
    private static final int MOST = 60;
    private final MainActivity a;
    private EditText field;
    private String query = "";
    private List<Find.Hit> all = new ArrayList<>();
    /** Zu welchem Stand die Liste gehört. */
    private int revision = -1;

    FindPage(MainActivity a) {
        this.a = a;
    }

    boolean typing() {
        return field != null && field.isAttachedToWindow() && field.hasFocus();
    }

    /** Beim Verlassen: Suche leeren und Tastatur schließen. */
    void close() {
        query = "";
        if (typing()) a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(), 0);
        field = null;
        all = new ArrayList<>();
        revision = -1;
    }

    void draw(LinearLayout page, int tab) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        if (tab == MainActivity.TRASH) trash(page);
        else search(page);
    }

    /** Alle Kinder und Familien, die dieses Handy zeigt. */
    private List<Store> stores() {
        List<Store> l = new ArrayList<>();
        for (int id : Children.ids(a)) l.add(id == a.store.id ? a.store : new Store(a, id));
        for (int f : Homes.ids(a)) l.add(a.team.store(f));
        return l;
    }

    // ---------------------------------------------------------------- Suche

    private void search(LinearLayout page) {
        a.life.head(page, SEARCH, T.t("Findet Schlaf, Tagebuch, Termine, Schule, Vorrat und Listen von allen Kindern. Suchen kannst du nach Wörtern, Bereichen und Tagen, zum Beispiel „Elternabend März“."));
        LinearLayout list = Ui.column(a);
        TextView count = Ui.text(a, "", 14, Ui.DIM);
        field = a.field(T.t("Wonach suchst du?"), query);
        field.setSingleLine();
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                query = s.toString();
                field.removeCallbacks(again);
                // Beim schnellen Tippen erst suchen, wenn kurz Ruhe ist.
                field.postDelayed(again = () -> show(list, count), 200);
            }
        });
        page.addView(Speech.field(a, field, false), Ui.full(a, 12));
        page.addView(count, Ui.full(a, 10));
        page.addView(list);
        show(list, count);
    }

    private Runnable again = () -> {};

    private void show(LinearLayout list, TextView count) {
        if (revision != Store.revision) {
            revision = Store.revision;
            all = new ArrayList<>();
            for (Store s : stores()) all.addAll(Find.all(s, a.zone));
            // Was die Elternsperre schützt, verrät auch die Suche nicht.
            all.removeIf(h -> ParentLock.closed(a, area(h)));
        }
        List<Find.Hit> hits = Find.search(all, query, a.zone);
        list.removeAllViews();
        count.setText(query.trim().isEmpty() ? T.t("{0} Einträge auf diesem Handy", all.size()) : hits.isEmpty() ? T.t("Nichts gefunden.") : hits.size() == 1 ? T.t("1 Treffer") : T.t("{0} Treffer", hits.size()));
        for (Find.Hit h : hits.subList(0, Math.min(MOST, hits.size()))) row(list, h, () -> open(h));
        if (hits.size() > MOST) a.life.hint(list, T.t("Gezeigt werden die neuesten {0}. Mit einem weiteren Wort wird es genauer.", MOST));
    }

    private static String area(Find.Hit h) {
        return ParentLock.area(h.tab >= 0 ? h.tab : h.item instanceof Appointment ? MainActivity.CHECKUPS : MainActivity.DIARY);
    }

    private void row(LinearLayout list, Find.Hit h, Runnable tap) {
        a.life.line(list, h.title, (h.below.isEmpty() ? "" : h.below + "\n") + where(h), "", tap);
    }

    /** Bereich, Kind oder Familie und Tag. */
    private String where(Find.Hit h) {
        String who = Homes.is(h.store.id) ? Homes.several(a) ? Homes.name(a, h.store.id) : "" : Children.several(a) ? h.store.name : "";
        String day = Find.day(h, a.zone);
        return T.t(h.place) + (who.isEmpty() ? "" : ", " + who) + (day.isEmpty() ? "" : ", " + day);
    }

    private void open(Find.Hit h) {
        ParentLock.guard(a, area(h), () -> {
            if (Homes.is(h.store.id)) Homes.select(a, h.store.id);
            else if (h.store.id != a.store.id) a.choose(h.store.id);
            if (h.item instanceof Thing) {
                a.dinner.find((Thing) h.item);
                a.about.find(h.store, (Thing) h.item);
            }
            if (h.tab >= 0) {
                a.open(h.tab);
                return;
            }
            // Das Kind kann gerade gewechselt haben, deshalb den Eintrag dort noch einmal suchen.
            for (Event e : a.store.events) if (e.id.equals(h.item.id)) {
                a.edit(e);
                return;
            }
            for (Appointment t : a.store.appointments) if (t.id.equals(h.item.id)) {
                a.more.editAppointment(t.title, t);
                return;
            }
            for (SleepMath.Sleep s : a.store.sleeps) if (s.id.equals(h.item.id)) {
                a.editSleep(s);
                return;
            }
        });
    }

    // ---------------------------------------------------------------- Papierkorb

    private void trash(LinearLayout page) {
        a.life.head(page, TRASH, T.t("Gelöschte Einträge bleiben {0} Tage hier, auch wenn ein anderes Handy der Familie sie gelöscht hat. Tippe auf einen, um ihn zurückzuholen.", Trash.DAYS));
        List<Object[]> l = new ArrayList<>();
        for (Store s : stores()) {
            JSONArray in = Trash.read(a, s.id);
            for (int i = 0; i < in.length(); i++) {
                JSONObject o = in.optJSONObject(i);
                Item item = Store.item(o);
                Find.Hit h = item == null ? null : Find.of(s, item, a.zone);
                if (h != null && (s.sees(item instanceof Thing ? Rights.area((Thing) item) : item instanceof Event ? Rights.area((Event) item) : item instanceof Stock ? Rights.STOCK : item instanceof Appointment ? Rights.DATES : Rights.SLEEP)) && !ParentLock.closed(a, area(h))) l.add(new Object[] {h, o});
            }
        }
        l.sort((x, y) -> Long.compare(((JSONObject) y[1]).optLong("t"), ((JSONObject) x[1]).optLong("t")));
        if (l.isEmpty()) a.life.hint(page, T.t("Der Papierkorb ist leer."));
        for (Object[] x : l.subList(0, Math.min(200, l.size()))) {
            Find.Hit h = (Find.Hit) x[0];
            long t = ((JSONObject) x[1]).optLong("t");
            LinearLayout box = Ui.column(a);
            row(box, h, () -> new Popup(a).setTitle(h.title).setMessage((h.below.isEmpty() ? "" : h.below + "\n\n") + T.t("Gelöscht am {0}", a.more.when(t)))
                    .setPositiveButton(T.t("Zurückholen"), (d, w) -> back(h, (JSONObject) x[1])).setNeutralButton(T.t("Endgültig löschen"), (d, w) -> {
                        Trash.drop(a, h.store.id, h.item.id);
                        a.render();
                    }).setNegativeButton(T.t("Abbrechen"), null).show());
            page.addView(box);
        }
        if (!l.isEmpty()) page.addView(Ui.button(a, T.t("Papierkorb leeren"), false, v -> new Popup(a).setTitle(T.t("Papierkorb leeren?")).setMessage(T.t("Danach lassen sich diese Einträge nicht mehr zurückholen. Dazu gehörende Fotos und Aufnahmen werden ebenfalls gelöscht."))
                .setPositiveButton(T.t("Leeren"), (d, w) -> {
                    for (Object[] x : l) Trash.drop(a, ((Find.Hit) x[0]).store.id, ((Find.Hit) x[0]).item.id);
                    Media.tidy(a, a.store);
                    a.render();
                }).setNegativeButton(T.t("Abbrechen"), null).show()), Ui.full(a, 16));
        a.life.hint(page, T.t("Der Papierkorb liegt nur auf diesem Handy, nicht in der Familien-Datei und nicht in Sicherungen."));
    }

    private void back(Find.Hit h, JSONObject o) {
        Store s = h.store.id == a.store.id ? a.store : Homes.is(h.store.id) ? a.team.store(h.store.id) : new Store(a, h.store.id);
        String problem = s.revive(o);
        if (!problem.isEmpty()) {
            a.toast(problem);
            return;
        }
        a.changed(s);
        for (Item i : s.items()) if (i.id.equals(h.item.id)) {
            Trash.drop(a, s.id, h.item.id);
            a.render();
            // Oft liegt der Eintrag bei einem anderen Kind oder an einem späteren Tag. Ohne diese Angabe sieht er aus wie verschwunden.
            new Popup(a).setTitle(T.t("Zurückgeholt")).setMessage(h.title + "\n" + where(h)).setPositiveButton(T.t("Anzeigen"), (d, w) -> show(h)).setNegativeButton(T.t("Fertig"), null).show();
            return;
        }
        a.render();
    }

    /** Was im Kalender steht, zeigt der Kalender an seinem Tag. Alles andere öffnet sich wie aus der Suche. */
    private void show(Find.Hit h) {
        java.time.LocalDate day = a.dates.day(h);
        if (day != null && a.dates.opens()) a.dates.show(day);
        else open(h);
    }
}
