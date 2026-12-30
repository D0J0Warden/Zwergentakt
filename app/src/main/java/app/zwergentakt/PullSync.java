package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Die Seite unter dem Kopf: Oben nach unten gewischt, gleicht sie ab. Darüber zeigt eine Zeile, was gerade passiert. Zur Seite gewischt gilt, was Slide sagt. */
final class PullSync extends ScrollView {
    private static final int FAR = 90, TALL = 64;
    private static final long REST = 2_500;

    /** Gehört direkt über diese Ansicht. */
    final LinearLayout head;
    private final MainActivity a;
    private final ImageView icon;
    private final TextView text;
    private final int slop;
    private float x, y, from;
    /** ready: Von hier aus darf gezogen werden. pulling: Die Seite wird gerade gezogen. */
    private boolean ready, pulling;
    /** Ein gezogener Abgleich läuft noch. */
    private boolean busy;

    /** Die Seite selbst und der Rahmen darüber, für Slide. */
    private ViewGroup page;
    private FrameLayout over;
    /** Was sich zur Seite schieben ließe. aside: Es wird gerade geschoben. */
    private Slide.Move move;
    private boolean aside;

    PullSync(MainActivity a) {
        super(a);
        this.a = a;
        slop = ViewConfiguration.get(a).getScaledTouchSlop();
        head = Ui.row(a);
        head.setGravity(Gravity.CENTER);
        head.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
        icon = new ImageView(a);
        icon.setImageResource(R.drawable.ic_sync);
        icon.setImageTintList(ColorStateList.valueOf(Ui.ACCENT));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24));
        p.setMarginEnd(Ui.dp(a, 10));
        head.addView(icon, p);
        text = Ui.text(a, "", 14, Ui.TEXT);
        text.setMaxLines(3);
        head.addView(text);
        tall(0);
    }

    private void tall(int px) {
        head.setVisibility(px > 0 ? View.VISIBLE : View.GONE);
        head.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px));
    }

    /** Ohne gemeinsame Datei, im Guide und solange noch gezogen abgeglichen wird, gibt es nichts zu ziehen. */
    private boolean may() {
        return getScrollY() <= 0 && Sync.any(a) && !busy && a.tab != MainActivity.START && !a.spots.active();
    }

    @Override
    protected void onScrollChanged(int x, int y, int oldX, int oldY) {
        super.onScrollChanged(x, y, oldX, oldY);
        if (y > oldY) post(this::rolled);
    }

    /** Manche Seiten wachsen nach, bevor das Ende erreicht ist. */
    private void rolled() {
        if (page != null) a.diary.rolled(page.getHeight() - getScrollY() - getHeight(), getHeight());
    }

    void over(ViewGroup page, FrameLayout over) {
        this.page = page;
        this.over = over;
    }

    /** Die Seite wurde neu gezeichnet. */
    void redrawn() {
        if (move != null && aside) move.end();
        move = null;
        aside = false;
        still();
        removeCallbacks(hint);
        if (!side()) return;
        Slide.paint(a, page);
        postDelayed(hint, 900);
    }

    /** Das kurze Zucken beim ersten Mal. */
    private Slide.Move nudge;
    private final Runnable hint = this::nudge;

    private void nudge() {
        if (side() && !pulling && move == null && isShown() && hasWindowFocus()) nudge = Slide.hint(a, page, over);
    }

    private void still() {
        if (nudge != null) nudge.end();
        nudge = null;
    }

    /** Im Guide und auf der Startseite wird nicht gewischt. */
    private boolean side() {
        return page != null && a.tab != MainActivity.START && !a.spots.active();
    }

    /** x und y zählen im Fenster. */
    private boolean grab(float x, float y) {
        aside = false;
        still();
        move = side() ? Slide.at(a, page, over, x, y) : null;
        return move != null;
    }

    private void slide(float dx) {
        aside = true;
        if (move != null) move.to(dx);
    }

    private void let(float dx, boolean quick) {
        Slide.Move m = move;
        move = null;
        aside = false;
        if (m != null) m.drop(dx, quick);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        // Die Seite rutscht beim Ziehen mit, deshalb zählt die Lage auf dem Bildschirm.
        float dx = e.getRawX() - x, dy = e.getRawY() - y;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x = e.getRawX();
                y = e.getRawY();
                pulling = false;
                ready = may();
                int[] me = new int[2];
                getLocationInWindow(me);
                grab(me[0] + e.getX(), me[1] + e.getY());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!pulling) ready = false;
                if (!aside) move = null;
                break;
            case MotionEvent.ACTION_MOVE:
                if (pulling) {
                    drag(dy);
                    return true;
                }
                if (aside) {
                    slide(dx - from);
                    return true;
                }
                if (move != null && Math.abs(dy) > slop && Math.abs(dy) >= Math.abs(dx)) move = null;
                if (move != null && Math.abs(dx) > 1.5f * slop && Math.abs(dx) > 1.5f * Math.abs(dy)) {
                    if (move.can(dx)) {
                        ready = false;
                        from = dx;
                        cancel(e);
                        slide(0);
                        return true;
                    }
                    move = null;
                }
                // Zur Seite oder nach oben: Das ist etwas anderes.
                if (Math.abs(dx) > slop && Math.abs(dx) > dy || dy < -slop) ready = false;
                if (ready && dy > 2 * slop && getScrollY() <= 0) {
                    pulling = true;
                    cancel(e);
                    drag(dy);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (aside) {
                    boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                    let(up ? dx - from : 0, up && e.getEventTime() - e.getDownTime() < 300);
                    return true;
                }
                move = null;
                if (pulling) {
                    pulling = false;
                    drop(e.getActionMasked() == MotionEvent.ACTION_UP ? dy : 0);
                    return true;
                }
                break;
            default:
        }
        return super.dispatchTouchEvent(e);
    }

    /** Was darunter liegt, bekommt den Finger nicht mehr. */
    private void cancel(MotionEvent e) {
        MotionEvent off = MotionEvent.obtain(e);
        off.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(off);
        off.recycle();
    }

    /** Etwas auf der Seite braucht den Finger selbst. */
    @Override
    public void requestDisallowInterceptTouchEvent(boolean no) {
        if (no && !aside) move = null;
        super.requestDisallowInterceptTouchEvent(no);
    }

    private void drag(float dy) {
        float part = Math.max(0, Math.min(1, dy / Ui.dp(a, FAR)));
        tall(Math.max(1, Math.round(part * Ui.dp(a, TALL))));
        icon.setRotation(part * 270);
        String s = (part >= 1 ? T.t("Loslassen zum Abgleichen") : T.t("Weiterziehen zum Abgleichen")) + "\n" + Sync.last(a);
        if (!s.contentEquals(text.getText())) text.setText(s);
    }

    private void drop(float dy) {
        if (dy < Ui.dp(a, FAR)) {
            tall(0);
            return;
        }
        text.setText(T.t("Wird abgeglichen …"));
        busy = true;
        a.syncBar.sync(() -> {
            busy = false;
            text.setText(Sync.result(a));
            postDelayed(this::close, REST);
        }, () -> {
            busy = false;
            close();
        });
    }

    private void close() {
        if (!pulling) tall(0);
    }
}
