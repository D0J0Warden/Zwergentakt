package app.zwergentakt;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Tipps nebeneinander zum Wischen, im Kreis ohne Ende. Der nächste schaut am Rand hervor, Punkte zeigen, wo man ist.
 * Vor dem ersten stehen dafür noch einmal die letzten zwei, hinter dem letzten die ersten zwei, die äußeren schauen nur hervor. Wer dort ankommt, wird unbemerkt an die echte Stelle gesetzt.
 */
final class TipStrip extends LinearLayout {
    private final Strip strip;
    private final LinearLayout dots;
    private final int count, total;
    private final Ui.IntCallback moved;
    /** now zählt die Tipps, pos die Karten samt den doppelten. */
    private int now, pos;

    /** first ist die zuerst gezeigte Karte, moved bekommt jede weitere. */
    TipStrip(Context c, List<Guide.Tip> tips, int first, Ui.IntCallback moved, Runnable open) {
        super(c);
        setOrientation(VERTICAL);
        count = tips.size();
        total = count > 1 ? count + 4 : count;
        now = first;
        pos = count > 1 ? first + 2 : first;
        this.moved = moved;
        strip = new Strip(c);
        LinearLayout row = new LinearLayout(c);
        for (int i = 0; i < total; i++) {
            Guide.Tip t = tips.get(tip(i));
            LinearLayout box = Ui.column(c);
            box.setPadding(Ui.dp(c, 16), Ui.dp(c, 13), Ui.dp(c, 16), Ui.dp(c, 13));
            box.setBackground(Ui.box(c, Ui.SURFACE, Ui.ROUND));
            TextView title = Ui.text(c, t.title, 16, Ui.ACCENT);
            title.setTypeface(Ui.STRONG);
            box.addView(title);
            box.addView(Ui.text(c, t.text, 14, Ui.DIM));
            box.setOnClickListener(v -> open.run());
            if (count > 1 && (i < 2 || i > count + 1)) box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            // Die Breite steht erst fest, wenn die Seite ausgemessen ist.
            row.addView(box, new LayoutParams(0, LayoutParams.MATCH_PARENT));
        }
        strip.addView(row);
        addView(strip);
        dots = Ui.row(c);
        dots.setGravity(android.view.Gravity.CENTER);
        for (int i = 0; count > 1 && i < count; i++) {
            LayoutParams p = new LayoutParams(Ui.dp(c, 6), Ui.dp(c, 6));
            p.setMargins(Ui.dp(c, 3), 0, Ui.dp(c, 3), 0);
            dots.addView(new View(c), p);
        }
        addView(dots, Ui.full(c, 8));
        mark();
    }

    /** Der Tipp auf einer Karte. */
    private int tip(int card) {
        return count > 1 ? (card + 2 * count - 2) % count : card;
    }

    /** Um so viele Karten steht die echte neben einer doppelten. */
    private int turn() {
        return count < 2 ? 0 : pos < 2 ? count : pos > count + 1 ? -count : 0;
    }

    /** Eine andere Karte ist dran. */
    private void at(int card) {
        pos = card;
        if (tip(card) == now) return;
        now = tip(card);
        mark();
        moved.set(now);
    }

    private void mark() {
        for (int i = 0; i < dots.getChildCount(); i++) dots.getChildAt(i).setBackground(Ui.box(getContext(), i == now ? Ui.ACCENT : Ui.RAISED, 3));
        dots.setContentDescription(T.t("Tipp {0} von {1}", now + 1, count));
    }

    private final class Strip extends HorizontalScrollView {
        private int step, peek;
        private boolean flung;

        Strip(Context c) {
            super(c);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override
        protected void onMeasure(int width, int height) {
            int w = MeasureSpec.getSize(width), gap = Ui.dp(getContext(), 8), card = count > 1 ? w - Ui.dp(getContext(), 28) : w;
            LinearLayout row = (LinearLayout) getChildAt(0);
            for (int i = 0; i < total; i++) {
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) row.getChildAt(i).getLayoutParams();
                p.width = card;
                // Beim Ausmessen gesetzt, gilt nur ein fester Rand sofort.
                int end = i + 1 < total ? gap : 0;
                p.setMargins(side() < 0 ? end : 0, 0, side() < 0 ? 0 : end, 0);
            }
            step = card + gap;
            peek = w - card;
            super.onMeasure(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (changed) scrollTo(x(pos), 0);
        }

        /** 1, von rechts nach links -1. */
        private int side() {
            return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1;
        }

        private int x(int card) {
            return side() < 0 ? (total - 1 - card) * step - peek : card * step;
        }

        /** Von einer doppelten Karte zur echten, zu sehen ist davon nichts. */
        private void home() {
            int by = turn();
            if (by == 0) return;
            pos += by;
            scrollTo(getScrollX() + side() * by * step, 0);
        }

        /** Erst wenn die Bewegung zu Ende ist. */
        private final Runnable rest = () -> {
            if (turn() == 0) return;
            if (getScrollX() == x(pos)) home();
            else again();
        };

        private void again() {
            removeCallbacks(rest);
            postDelayed(rest, 120);
        }

        /** Rastet immer auf einer Karte ein, je Wisch höchstens eine weiter. */
        private void snap(int by) {
            if (by != 0) home();
            int to = Math.max(0, Math.min(total - 1, pos + by));
            smoothScrollTo(x(to), 0);
            at(to);
            if (turn() != 0) again();
        }

        @Override
        public void fling(int speed) {
            flung = true;
            // Beim Loslassen zuckt der Finger oft zurück. Wer deutlich gezogen hat, meint die Richtung des Zugs.
            int drag = getScrollX() - x(pos);
            snap(side() * (Math.abs(drag) > step / 8 ? Integer.signum(drag) : speed > 0 ? 1 : -1));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            flung = false;
            removeCallbacks(rest);
            boolean used = super.onTouchEvent(e);
            if ((e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) && !flung && step > 0) {
                int drag = getScrollX() - x(pos);
                snap(Math.abs(drag) > step / 4 ? side() * Integer.signum(drag) : 0);
            }
            return used;
        }
    }
}
