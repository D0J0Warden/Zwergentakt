package app.zwergentakt;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Was ein Wisch zur Seite tut: bei einer Zeile (als Tag an ihr) löschen oder abhaken, bei einer Seite (MainActivity.flip) blättern oder zur nächsten Seite wechseln.
 * Den Finger verfolgt PullSync, hier steht, was sich dabei bewegt. Für alles gibt es weiter einen Knopf, denn mit Vorlesehilfe oder Maus wischt niemand.
 * Vorwärts heißt gegen die Leserichtung gezogen, also bei Deutsch nach links.
 */
final class Slide {
    /** Vorwärts und zurück, null = geht in diese Richtung nicht. */
    final Runnable next, back;
    private final String nextName, backName;
    private final int nextColor, backColor;
    /** Farbe der Zeile in Ruhe. */
    private int base;
    /** Die Zeile geht vor, auch wenn sich die Seite daneben blättern lässt. */
    private boolean first;

    private Slide(Runnable next, String nextName, int nextColor, Runnable back, String backName, int backColor) {
        this.next = next;
        this.nextName = nextName;
        this.nextColor = nextColor;
        this.back = back;
        this.backName = backName;
        this.backColor = backColor;
    }

    /** Von einer Hauptseite zur nächsten oder eine Seite zurück. Schwächer als alles, was auf der Seite selbst liegt. */
    static Slide pages(Runnable back, Runnable next) {
        return new Slide(next, "", 0, back, "", 1);
    }

    private boolean pages() {
        return nextName.isEmpty() && backColor == 1;
    }

    private boolean flips() {
        return nextName.isEmpty();
    }

    static Slide flip(Runnable back, Runnable next) {
        return new Slide(next, "", 0, back, "", 0);
    }

    static final int DELETE = 0xFFC0392B, DONE = 0xFF2E8B57, AGAIN = 0xFF53648F;

    /** Vorwärts löscht, zurück hakt ab. Was null ist, geht nicht. */
    static void row(View row, int base, Runnable delete, Runnable done, boolean was) {
        if (delete == null && done == null) return;
        Slide s = new Slide(delete, "🗑️  " + T.t("Löschen"), DELETE, done, was ? "○  " + T.t("Wieder offen") : "✓  " + T.t("Erledigt"), was ? AGAIN : DONE);
        s.base = base;
        row.setTag(s);
    }

    /** Löschen auf einer Seite, die sich blättern lässt. In die andere Richtung blättert der Wisch weiter. */
    static void first(View row, int base, Runnable delete) {
        row(row, base, delete, null, false);
        ((Slide) row.getTag()).first = true;
    }

    private static boolean rtl(View v) {
        return v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    /** In Ruhe zeigt der Rand, wohin sich wischen lässt: grün auf der Seite zum Abhaken, rot auf der zum Löschen. Beim Ziehen färbt sich die ganze Zeile. */
    private void paint(MainActivity a, View row, float dx) {
        boolean turn = rtl(row);
        if (dx != 0) {
            boolean forward = dx < 0 != turn;
            float part = Math.min(1, Math.abs(dx) / Math.max(1, row.getWidth() * Move.ROW));
            row.setBackground(Ui.box(a, Ui.mix(base, forward ? nextColor : backColor, 0.25f + 0.45f * part), Ui.ROUND));
            return;
        }
        int start = back != null && backColor == DONE ? Ui.mix(base, DONE, 0.6f) : base, end = next != null ? Ui.mix(base, nextColor, 0.6f) : base;
        row.setBackground(Ui.box(a, new int[] {turn ? end : start, base, base, turn ? start : end}, Ui.ROUND));
    }

    /** Färbt alle Zeilen einer Seite, die sich wischen lassen. Dieselben Zeilen in einem Fenster bleiben, wie sie sind, denn dort geht es nicht. */
    static void paint(MainActivity a, ViewGroup g) {
        boolean turns = a.flip != null && !a.flip.pages();
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getTag() instanceof Slide && !((Slide) c.getTag()).flips()) {
                if (!turns || ((Slide) c.getTag()).first) ((Slide) c.getTag()).paint(a, c, 0);
            }
            else if (c instanceof ViewGroup) paint(a, (ViewGroup) c);
        }
    }

    /** Ein Finger auf dem Weg zur Seite. */
    static final class Move {
        /** Anteil der Breite, ab dem Loslassen zählt. */
        private static final float ROW = 0.35f, PAGE = 0.22f;
        private static final int STEPS = 8;
        private final MainActivity a;
        private final FrameLayout over;
        private final View whole;
        private Slide what;
        private View view;
        private boolean page;
        /** Beim Blättern der Tage auf „Heute“ bleibt alles über dem Datum stehen: Kinder, Name und Orte. */
        private final boolean days;
        private final int dir;
        private TextView label;
        private int shown;
        private boolean dead;

        private Move(MainActivity a, Slide what, View view, FrameLayout over, boolean page) {
            whole = a.sheet();
            this.a = a;
            this.what = what;
            this.view = view;
            this.over = over;
            this.page = page;
            days = page && what == a.days;
            dir = rtl(view) ? -1 : 1;
        }

        private Runnable action(float dx) {
            return dx * dir < 0 ? what.next : what.back;
        }

        /** Eine Zeile bewegt sich nur, wo etwas passiert. Eine Seite federt am Ende. */
        boolean can(float dx) {
            if (!page && action(dx) == null && a.flip != null) {
                // Die Zeile kann in diese Richtung nichts, dann wechselt die Seite.
                what = a.flip;
                view = whole;
                page = true;
            }
            return page || action(dx) != null;
        }

        private void shift(float dx) {
            if (!days) {
                view.setTranslationX(dx);
                return;
            }
            // Nach dem Blättern sind es neue Ansichten, deshalb jedes Mal nachsehen.
            ViewGroup g = (ViewGroup) view;
            int from = a.daysFrom == null ? -1 : g.indexOfChild(a.daysFrom);
            for (int i = Math.max(0, from); from >= 0 && i < g.getChildCount(); i++) g.getChildAt(i).setTranslationX(dx);
        }

        private float limit() {
            return view.getWidth() * (page ? PAGE : ROW);
        }

        void to(float dx) {
            if (dead) return;
            if (action(dx) == null) dx = page ? dx / 5 : 0;
            shift(dx);
            if (!page) {
                label(dx);
                what.paint(a, view, dx);
            }
        }

        /** Das Feld, das neben der Zeile frei wird, sagt, was beim Loslassen passiert. */
        private void label(float dx) {
            int wide = Math.round(Math.abs(dx));
            if (wide < 2) {
                clear();
                return;
            }
            boolean next = dx * dir < 0;
            if (label == null) {
                label = Ui.text(a, "", 16, 0xFFFFFFFF);
                label.setTypeface(Ui.STRONG);
                label.setSingleLine(true);
                label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                over.addView(label);
                shown = 0;
            }
            if (shown != (next ? 1 : 2)) {
                shown = next ? 1 : 2;
                label.setText(next ? what.nextName : what.backName);
                label.setGravity(Gravity.CENTER_VERTICAL | (dx < 0 ? Gravity.RIGHT : Gravity.LEFT));
                label.setPadding(dx < 0 ? 0 : Ui.dp(a, 18), 0, dx < 0 ? Ui.dp(a, 18) : 0, 0);
            }
            int color = next ? what.nextColor : what.backColor;
            // Erst mit voller Farbe zählt das Loslassen.
            label.setBackground(Ui.box(a, wide >= limit() ? color : Color.argb(150, Color.red(color), Color.green(color), Color.blue(color)), Ui.ROUND));
            int[] v = new int[2], o = new int[2];
            view.getLocationInWindow(v);
            over.getLocationInWindow(o);
            int left = v[0] - o[0] + (dx < 0 ? view.getWidth() : -wide);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(wide, view.getHeight(), Gravity.TOP | Gravity.LEFT);
            p.leftMargin = left;
            p.topMargin = v[1] - o[1];
            label.setLayoutParams(p);
        }

        private void clear() {
            if (label != null) over.removeView(label);
            label = null;
        }

        /** quick: Ein kurzer Schwung blättert auch ohne langen Weg. */
        void drop(float dx, boolean quick) {
            if (dead) return;
            Runnable act = action(dx);
            boolean enough = act != null && (Math.abs(dx) >= limit() || page && quick && Math.abs(dx) > Ui.dp(a, 40));
            if (!enough) {
                run(act == null ? dx / 5 : dx, 0, this::end);
                return;
            }
            if (page) {
                float out = Math.signum(dx) * view.getWidth() * 0.6f;
                run(dx, out, () -> {
                    // Das Datum des neuen Tags muss zu sehen sein, weiter oben rührt sich nichts.
                    int top = days && a.daysFrom != null ? a.daysFrom.getTop() : 0;
                    act.run();
                    if (days && view.getParent() instanceof View && ((View) view.getParent()).getScrollY() > top) ((View) view.getParent()).scrollTo(0, top);
                    // Welcher Tag oder Monat jetzt zu sehen ist, steht oben.
                    if (!days && !what.pages() && view.getParent() instanceof View) ((View) view.getParent()).scrollTo(0, 0);
                    dead = false;
                    run(-out / 2, 0, this::end);
                });
            } else if (act == what.next) run(dx, Math.signum(dx) * view.getWidth(), () -> {
                end();
                act.run();
            });
            else run(dx, 0, () -> {
                end();
                act.run();
            });
        }

        private void run(float from, float to, Runnable then) {
            run(from, to, 1, then);
        }

        private void run(float from, float to, int step, Runnable then) {
            if (dead) return;
            float part = (float) step / STEPS;
            float at = from + (to - from) * (1 - (1 - part) * (1 - part));
            shift(at);
            if (!page) {
                label(at);
                what.paint(a, view, at);
            }
            if (step >= STEPS) then.run();
            else a.handler.postDelayed(() -> run(from, to, step + 1, then), 14);
        }

        void end() {
            dead = true;
            shift(0);
            if (!page) what.paint(a, view, 0);
            clear();
        }

        /** Zeigt einmal von selbst, dass sich hier wischen lässt. */
        private void nudge(float far) {
            run(0, far, () -> a.handler.postDelayed(() -> run(far, 0, this::end), 700));
        }
    }

    /** Was unter dem Finger liegt, null = hier wird nicht gewischt. x und y zählen im Fenster. */
    static Move at(MainActivity a, ViewGroup page, FrameLayout over, float x, float y) {
        View[] hit = new View[1];
        if (!find(page, x, y, hit)) return null;
        if (a.days != null && a.daysFrom != null && a.daysFrom.isAttachedToWindow() && a.daysTo.isAttachedToWindow() && y >= top(a.daysFrom) && y < top(a.daysTo) + a.daysTo.getHeight()) return new Move(a, a.days, page, over, true);
        Slide on = hit[0] == null ? null : (Slide) hit[0].getTag();
        if (on != null && on.flips()) return new Move(a, on, page, over, true);
        if (on != null && on.first) return new Move(a, on, hit[0], over, false);
        if (a.flip != null && !a.flip.pages()) return new Move(a, a.flip, page, over, true);
        if (on != null) return new Move(a, on, hit[0], over, false);
        return a.flip == null ? null : new Move(a, a.flip, page, over, true);
    }

    private static int top(View v) {
        int[] p = new int[2];
        v.getLocationInWindow(p);
        return p[1];
    }

    /** false = darunter liegt etwas, das selbst zur Seite geht. */
    private static boolean find(View v, float x, float y, View[] hit) {
        if (v instanceof HorizontalScrollView || v instanceof SeekBar || v instanceof EditText) return false;
        if (v.getTag() instanceof Slide) hit[0] = v;
        if (!(v instanceof ViewGroup)) return true;
        ViewGroup g = (ViewGroup) v;
        int[] p = new int[2];
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            c.getLocationInWindow(p);
            if (x >= p[0] && x < p[0] + c.getWidth() && y >= p[1] && y < p[1] + c.getHeight()) return find(c, x, y, hit);
        }
        return true;
    }

    // ---------------------------------------------------------------- Beim ersten Mal

    /** Eine Seite oder Zeile zuckt beim ersten Mal kurz zur Seite, sonst fände das Wischen niemand. */
    static Move hint(MainActivity a, ViewGroup page, FrameLayout over) {
        android.content.SharedPreferences p = a.getSharedPreferences("slide", android.content.Context.MODE_PRIVATE);
        boolean own = a.flip != null && !a.flip.pages();
        View row = own ? null : first(page, over);
        boolean flip = own || row == null;
        if (flip && a.flip == null) return null;
        Slide s = flip ? a.flip : (Slide) row.getTag();
        if (flip) row = page;
        String key = flip ? s.pages() ? "pages" : "flip" : s.next != null ? "delete" : "done";
        if (p.getBoolean(key, false)) return null;
        p.edit().putBoolean(key, true).apply();
        Move m = new Move(a, s, row, over, flip);
        m.nudge((flip ? (s.next == null ? 1 : -1) * Ui.dp(a, 36) : s.next != null ? -Ui.dp(a, 120) : Ui.dp(a, 130)) * m.dir);
        return m;
    }

    private static View first(ViewGroup g, FrameLayout over) {
        int[] p = new int[2], o = new int[2];
        over.getLocationInWindow(o);
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            c.getLocationInWindow(p);
            if (c.getTag() instanceof Slide && !((Slide) c.getTag()).flips() && c.getHeight() > 0 && p[1] >= o[1] && p[1] + c.getHeight() <= o[1] + over.getHeight()) return c;
            View in = c instanceof ViewGroup ? first((ViewGroup) c, over) : null;
            if (in != null) return in;
        }
        return null;
    }
}
