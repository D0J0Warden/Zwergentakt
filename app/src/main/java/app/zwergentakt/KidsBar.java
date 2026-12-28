package app.zwergentakt;

import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** Alle Kinder oben auf der Seite: ein Tipp wechselt. Darunter steht der Profilname, auf Heute auch, wer schläft. */
final class KidsBar {
    /** Bis hierhin passen die Kinder nebeneinander, danach lässt sich die Reihe schieben. */
    private static final int FIT = 3;
    /** Kind zu Beginn des laufenden Schlafs, sonst negativ das Ende des letzten, 0 = nichts. Gilt für einen Stand der Einträge. */
    private static final Map<Integer, Long> STATE = new HashMap<>();
    private static int revision = -1;

    private KidsBar() {}

    private static long state(MainActivity a, int id) {
        if (revision != Store.revision) STATE.clear();
        revision = Store.revision;
        return STATE.computeIfAbsent(id, k -> {
            Store s = k == a.store.id ? a.store : new Store(a, k);
            SleepMath.Sleep last = s.tracks(Track.SLEEP) ? s.last() : null;
            return last == null ? 0 : last.end == 0 ? last.start : -last.end;
        });
    }

    /** Seit wann ein Kind schläft oder wach ist, leer nach mehr als einem Tag ohne Eintrag. */
    static String words(long state, long now) {
        if (state == 0 || now - Math.abs(state) > SleepMath.DAY) return "";
        return state > 0 ? T.t("schläft seit {0}", Ui.clock(state)) : T.t("wach seit {0}", Ui.clock(-state));
    }

    /** Nur bei mehreren Kindern. Mit every steht vorn „Alle“. */
    static void draw(MainActivity a, LinearLayout page, boolean today, boolean every) {
        int[] ids = Children.ids(a);
        if (ids.length < 2) return;
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.FILL_VERTICAL);
        long now = System.currentTimeMillis();
        View chosen = null;
        boolean fit = ids.length <= FIT;
        if (every) {
            TextView all = line(a, T.t("Alle"), 15, a.all ? Ui.ON_ACCENT : Ui.TEXT);
            all.setTypeface(Ui.STRONG);
            all.setMinimumHeight(Ui.dp(a, 48));
            all.setBackground(Ui.box(a, a.all ? Ui.ACCENT : Ui.RAISED, Ui.ROUND));
            all.setSelected(a.all);
            all.setContentDescription(T.t("Alle Kinder"));
            if (!a.all) all.setOnClickListener(v -> a.everyone());
            row.addView(all, fit ? new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.7f) : new LinearLayout.LayoutParams(Ui.dp(a, 84), LinearLayout.LayoutParams.MATCH_PARENT));
            if (a.all) chosen = all;
        }
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            boolean on = !a.all && id == a.store.id;
            String name = Children.name(a, id), group = Children.group(a, id), state = today ? words(state(a, id), now) : "";
            boolean asleep = !state.isEmpty() && state(a, id) > 0, stuck = !Sync.blocked(a, id).isEmpty();
            LinearLayout box = Ui.column(a);
            box.setGravity(Gravity.CENTER);
            box.setMinimumHeight(Ui.dp(a, 48));
            box.setPadding(Ui.dp(a, 8), Ui.dp(a, 7), Ui.dp(a, 8), Ui.dp(a, 7));
            RippleDrawable back = Ui.box(a, on ? Ui.ACCENT : Ui.RAISED, Ui.ROUND);
            int color = Children.color(a, id);
            if (color != 0) ((GradientDrawable) back.getDrawable(0)).setStroke(Ui.dp(a, 2), color);
            box.setBackground(back);
            TextView head = line(a, (stuck ? "⚠️ " : asleep ? "😴 " : "") + name, 15, on ? Ui.ON_ACCENT : Ui.TEXT);
            head.setTypeface(Ui.STRONG);
            box.addView(head);
            if (!state.isEmpty()) box.addView(line(a, state, 12, on ? Ui.ON_ACCENT : Ui.DIM));
            if (!group.isEmpty()) box.addView(line(a, group, 12, on ? Ui.ON_ACCENT : color));
            box.setContentDescription(name + (state.isEmpty() ? "" : ", " + state) + (group.isEmpty() ? "" : ", " + group) + (stuck ? ", " + Sync.blocked(a, id) : ""));
            box.setSelected(on);
            if (!on) box.setOnClickListener(v -> a.choose(id));
            LinearLayout.LayoutParams p = fit ? new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1)
                    : new LinearLayout.LayoutParams(Ui.dp(a, 124), LinearLayout.LayoutParams.MATCH_PARENT);
            p.setMarginStart(Ui.dp(a, i == 0 && !every ? 0 : 8));
            row.addView(box, p);
            if (on) chosen = box;
        }
        LinearLayout.LayoutParams below = Ui.full(a, 0);
        below.bottomMargin = Ui.dp(a, 14);
        if (fit) {
            page.addView(row, below);
            return;
        }
        HorizontalScrollView slide = new HorizontalScrollView(a);
        slide.setHorizontalScrollBarEnabled(false);
        slide.addView(row);
        page.addView(slide, below);
        // Das gewählte Kind soll zu sehen sein.
        View show = chosen;
        if (show != null) slide.post(() -> slide.scrollTo(Math.max(0, show.getLeft() - (slide.getWidth() - show.getWidth()) / 2), 0));
    }

    private static TextView line(MainActivity a, String text, float size, int color) {
        TextView v = Ui.text(a, text, size, color);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(1);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return v;
    }
}
