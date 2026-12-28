package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Die Seite unter dem Kopf: Oben nach unten gewischt, gleicht sie ab. Darüber zeigt eine Zeile, was gerade passiert. */
final class PullSync extends ScrollView {
    private static final int FAR = 90, TALL = 64;
    private static final long REST = 2_500;

    /** Gehört direkt über diese Ansicht. */
    final LinearLayout head;
    private final MainActivity a;
    private final ImageView icon;
    private final TextView text;
    private final int slop;
    private float x, y;
    /** ready: Von hier aus darf gezogen werden. pulling: Die Seite wird gerade gezogen. */
    private boolean ready, pulling;
    /** Ein gezogener Abgleich läuft noch. */
    private boolean busy;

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
    public boolean dispatchTouchEvent(MotionEvent e) {
        // Die Seite rutscht beim Ziehen mit, deshalb zählt die Lage auf dem Bildschirm.
        float dx = e.getRawX() - x, dy = e.getRawY() - y;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x = e.getRawX();
                y = e.getRawY();
                pulling = false;
                ready = may();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!pulling) ready = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (pulling) {
                    drag(dy);
                    return true;
                }
                // Zur Seite oder nach oben: Das ist etwas anderes.
                if (Math.abs(dx) > slop && Math.abs(dx) > dy || dy < -slop) ready = false;
                if (ready && dy > 2 * slop && getScrollY() <= 0) {
                    pulling = true;
                    MotionEvent off = MotionEvent.obtain(e);
                    off.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(off);
                    off.recycle();
                    drag(dy);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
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
