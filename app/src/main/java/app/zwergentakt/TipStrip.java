package app.zwergentakt;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Tipps nebeneinander zum Wischen. Der nächste schaut am Rand hervor, Punkte zeigen, wo man ist. */
final class TipStrip extends LinearLayout {
    private final Strip strip;
    private final LinearLayout dots;
    private final int count;
    private final Ui.IntCallback moved;
    private int now;

    /** first ist die zuerst gezeigte Karte, moved bekommt jede weitere. */
    TipStrip(Context c, List<Guide.Tip> tips, int first, Ui.IntCallback moved, Runnable open) {
        super(c);
        setOrientation(VERTICAL);
        count = tips.size();
        now = first;
        this.moved = moved;
        strip = new Strip(c);
        LinearLayout row = new LinearLayout(c);
        for (Guide.Tip t : tips) {
            LinearLayout box = Ui.column(c);
            box.setPadding(Ui.dp(c, 16), Ui.dp(c, 13), Ui.dp(c, 16), Ui.dp(c, 13));
            box.setBackground(Ui.box(c, Ui.SURFACE, Ui.ROUND));
            TextView title = Ui.text(c, t.title, 16, Ui.ACCENT);
            title.setTypeface(Ui.STRONG);
            box.addView(title);
            box.addView(Ui.text(c, t.text, 14, Ui.DIM));
            box.setOnClickListener(v -> open.run());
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

    private void mark() {
        for (int i = 0; i < dots.getChildCount(); i++) dots.getChildAt(i).setBackground(Ui.box(getContext(), i == now ? Ui.ACCENT : Ui.RAISED, 3));
        dots.setContentDescription(T.t("Tipp {0} von {1}", now + 1, count));
    }

    private final class Strip extends HorizontalScrollView {
        private int step;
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
            for (int i = 0; i < count; i++) {
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) row.getChildAt(i).getLayoutParams();
                p.width = card;
                p.rightMargin = i + 1 < count ? gap : 0;
            }
            step = card + gap;
            super.onMeasure(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (changed) scrollTo(now * step, 0);
        }

        /** Rastet immer auf einer Karte ein, je Wisch höchstens eine weiter. */
        private void snap(int to) {
            to = Math.max(0, Math.min(count - 1, to));
            smoothScrollTo(to * step, 0);
            if (to == now) return;
            now = to;
            mark();
            moved.set(to);
        }

        @Override
        public void fling(int speed) {
            flung = true;
            // Beim Loslassen zuckt der Finger oft zurück. Wer deutlich gezogen hat, meint die Richtung des Zugs.
            int drag = getScrollX() - now * step;
            snap(now + (Math.abs(drag) > step / 8 ? Integer.signum(drag) : speed > 0 ? 1 : -1));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            flung = false;
            boolean used = super.onTouchEvent(e);
            if ((e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) && !flung && step > 0) {
                int drag = getScrollX() - now * step;
                snap(now + (Math.abs(drag) > step / 4 ? Integer.signum(drag) : 0));
            }
            return used;
        }
    }
}
