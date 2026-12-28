package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Runder Knopf zum Abgleichen unten in der Ecke. Am Computer ersetzt er das Wischen, siehe PullSync. */
final class SyncCorner {
    private static final long TURN = 40, LEAST = 800;

    private final MainActivity a;
    private final FrameLayout knob;
    private final ImageView icon;
    private boolean turning, late;
    private long since;

    /** Auf dem Handy reicht Wischen. */
    static boolean here() {
        return false;
    }

    /** Legt den Knopf über die Seite. */
    SyncCorner(MainActivity a, FrameLayout over) {
        this.a = a;
        knob = new FrameLayout(a);
        knob.setOnClickListener(v -> sync());
        icon = new ImageView(a);
        icon.setImageResource(R.drawable.ic_sync);
        knob.addView(icon, new FrameLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24), Gravity.CENTER));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48), Gravity.BOTTOM | Gravity.END);
        p.setMargins(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        over.addView(knob, p);
        color(false);
    }

    private void color(boolean late) {
        this.late = late;
        knob.setBackground(Ui.box(a, late ? Ui.ACCENT : Ui.RAISED, 24));
        icon.setImageTintList(ColorStateList.valueOf(late ? Ui.ON_ACCENT : Ui.ACCENT));
    }

    /** due: Der letzte Abgleich ist lange her oder klappt nicht. */
    void show(boolean due) {
        knob.setVisibility(Sync.any(a) && a.tab != MainActivity.START ? View.VISIBLE : View.GONE);
        if (!Sync.any(a)) return;
        if (due != late) color(due);
        String problem = Sync.problem(a);
        tip(knob, T.t("Jetzt abgleichen") + "\n" + (problem.isEmpty() ? Sync.last(a) : T.t(problem)));
    }

    /** Steht am Computer neben dem Mauszeiger. */
    private static void tip(ViewGroup v, String s) {
        v.setContentDescription(s);
    }

    private void sync() {
        if (turning) return;
        turning = true;
        since = System.currentTimeMillis();
        turn();
        a.syncBar.sync();
    }

    private void turn() {
        long t = System.currentTimeMillis() - since;
        turning = Sync.running() || t < LEAST;
        icon.setRotation(turning ? t * 360 / LEAST % 360 : 0);
        if (turning) a.handler.postDelayed(this::turn, TURN);
    }
}
