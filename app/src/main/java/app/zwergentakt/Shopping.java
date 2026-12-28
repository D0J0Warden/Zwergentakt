package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Alle Einkaufslisten in einem Fenster zum Abhaken. Es öffnet sich über die Karte auf „Heute“ und auf Wunsch von selbst,
 * wenn jemand anderes etwas aufgeschrieben hat.
 */
final class Shopping {
    static final String NAME = "Einkaufslisten";
    private static final String POP = "shopPop", SEEN = "shopSeen";
    private final MainActivity a;
    private AlertDialog window;
    private LinearLayout box;
    /** Was seit dem Öffnen gekauft wurde, bleibt zum Zurücknehmen stehen. */
    private long since;
    private String checked = "";

    Shopping(MainActivity a) {
        this.a = a;
    }

    private SharedPreferences prefs() {
        return a.getSharedPreferences("team", Context.MODE_PRIVATE);
    }

    private boolean closed() {
        return ParentLock.closed(a, ParentLock.area(MainActivity.SHOP));
    }

    /** Die gewählte Familie, wenn dieses Handy ihre Listen sehen darf. */
    private List<Store> homes() {
        List<Store> l = new ArrayList<>();
        Store s = a.team.store(Homes.current(a));
        if (s.rights == null || s.rights.opens(MainActivity.SHOP)) l.add(s);
        return l;
    }

    /** Ob andere hier seit dem letzten Mal etwas aufgeschrieben haben. */
    boolean fresh(Store s) {
        Set<String> seen = prefs().getStringSet(SEEN, null);
        return seen != null && Team.newGoods(s.things, seen, s.me);
    }

    // ---------------------------------------------------------------- Karte auf „Heute“

    /** Zeigt je Liste, was fehlt. Ohne offene Einträge bleibt der Platz frei. */
    void card(LinearLayout page) {
        if (closed() || !a.fits(NAME)) return;
        List<String> lines = new ArrayList<>();
        int open = 0;
        for (Store s : homes()) {
            for (Map.Entry<String, List<Thing>> e : Team.goods(s.things, Long.MAX_VALUE).entrySet()) {
                List<String> names = new ArrayList<>();
                for (Thing t : e.getValue()) names.add(t.title);
                open += names.size();
                int more = names.size() - 3;
                lines.add(a.team.from(s.id) + T.t(e.getKey()) + ": " + String.join(", ", more > 0 ? names.subList(0, 3) : names) + (more > 0 ? " +" + more : ""));
            }
        }
        if (open == 0) return;
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        android.graphics.drawable.RippleDrawable back = Ui.box(a, Ui.RAISED, Ui.ROUND);
        ((android.graphics.drawable.GradientDrawable) back.getDrawable(0)).setStroke(Ui.dp(a, 1.5f), Ui.ACCENT);
        row.setBackground(back);
        Look.lead(row, Look.badge(a, NAME, 40));
        TextView title = Ui.text(a, T.t(NAME), 17, Ui.TEXT);
        title.setTypeface(Ui.STRONG);
        text.addView(title);
        text.addView(Ui.text(a, String.join("\n", lines), 14, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        TextView count = Ui.text(a, "" + open, 22, Ui.ACCENT);
        count.setTypeface(Ui.STRONG);
        row.addView(count);
        row.setContentDescription(T.t(NAME) + ", " + String.join(", ", lines));
        row.setOnClickListener(v -> open());
        page.addView(row, Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Fenster

    void open() {
        if (window != null && window.isShowing()) return;
        since = System.currentTimeMillis();
        box = a.life.form();
        fill();
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        window = new AlertDialog.Builder(a).setTitle("🛒  " + T.t(NAME)).setView(scroll).setPositiveButton(T.t("Fertig"), null)
                .setNeutralButton(T.t("Zur Seite"), (d, w) -> a.open(MainActivity.SHOP)).show();
        remember();
    }

    /** Nach jedem Zeichnen der App: Das Fenster folgt dem Abgleich, sonst erscheint es bei Neuem. */
    void redrawn() {
        if (window != null && window.isShowing()) {
            fill();
            remember();
        } else pop();
    }

    private void fill() {
        box.removeAllViews();
        boolean any = false;
        for (Store s : homes()) {
            boolean may = s.can(Thing.SHOP);
            for (Map.Entry<String, List<Thing>> e : Team.goods(s.things, since).entrySet()) {
                any = true;
                int open = 0;
                for (Thing t : e.getValue()) if (t.state == 0) open++;
                LinearLayout head = Ui.row(a);
                TextView name = Ui.text(a, a.team.from(s.id) + T.t(e.getKey()) + " (" + open + ")", 18, Ui.ACCENT);
                name.setTypeface(Ui.STRONG);
                head.addView(name, Ui.share(a, 0));
                if (may) {
                    TextView plus = Ui.button(a, "+", false, v -> a.team.goods(s, e.getKey()));
                    plus.setContentDescription(T.t("Eintragen") + ", " + T.t(e.getKey()));
                    head.addView(plus, new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 48)));
                }
                box.addView(head, Ui.full(a, 12));
                for (Thing t : e.getValue()) a.life.tick(box, t.title, "", t.state == 1, () -> tick(s.id, t.id), null);
            }
        }
        if (!any) a.life.hint(box, T.t("Auf keiner Liste steht etwas."));
        CheckBox pop = new CheckBox(a);
        pop.setText(T.t("Von selbst öffnen, wenn jemand etwas aufschreibt"));
        pop.setTextColor(Ui.DIM);
        pop.setTextSize(14);
        pop.setMinHeight(Ui.dp(a, 48));
        pop.setChecked(pops());
        pop.setOnCheckedChangeListener((v, on) -> pops(on));
        box.addView(pop, Ui.full(a, 16));
    }

    /** Der Abgleich kann den Eintrag seit dem Zeichnen ersetzt haben. */
    private void tick(int home, String id) {
        Store s = a.team.store(home);
        for (Thing t : s.things) {
            if (!t.id.equals(id)) continue;
            Team.buy(s.things, t, s.me, System.currentTimeMillis());
            a.changed(s);
            return;
        }
    }

    // ---------------------------------------------------------------- Von selbst

    /** Ob sich das Fenster auf diesem Handy von selbst öffnet. */
    boolean pops() {
        return prefs().getBoolean(POP, true);
    }

    void pops(boolean on) {
        prefs().edit().putBoolean(POP, on).apply();
    }

    /** Öffnet das Fenster auf „Heute“, wenn andere seit dem letzten Mal etwas aufgeschrieben haben. */
    void pop() {
        if (a.tab != 0 || !a.hasWindowFocus() || a.spots.active() || closed() || !a.fits(NAME)) return;
        String now = Store.revision + " " + Homes.current(a);
        if (checked.equals(now)) return;
        a.team.clean();
        checked = Store.revision + " " + Homes.current(a);
        boolean fresh = false;
        for (Store s : homes()) fresh |= fresh(s);
        if (fresh && pops()) open();
        else remember();
    }

    /** Was in anderen Familien neu ist, bleibt neu, bis jemand dort nachsieht. */
    void remember() {
        Set<String> ids = new HashSet<>(), seen = prefs().getStringSet(SEEN, null);
        for (int f : Homes.ids(a)) {
            for (Thing t : Life.of(a.team.store(f).things, Thing.SHOP)) if (f == Homes.current(a) || seen == null || seen.contains(t.id)) ids.add(t.id);
        }
        if (!ids.equals(seen)) prefs().edit().putStringSet(SEEN, ids).apply();
    }
}
