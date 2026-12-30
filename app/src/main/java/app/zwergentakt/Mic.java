package app.zwergentakt;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.ImageView;

/**
 * Das Mikrofon, überall gleich: farbig heißt bereit, rot und pulsierend heißt, die App hört zu, gelb heißt Pause.
 * Ein Tipp startet, der nächste hält an, noch einer macht weiter.
 */
final class Mic extends ImageView {
    static final int OFF = 0, ON = 1, PAUSED = 2;
    private static final int RED = 0xFFE5383B, LIGHT = 0xFFFF7B7D;
    private final String name;
    private final int size;
    private int state = -1;
    private boolean bright;
    /** Läuft, wenn das Mikrofon verschwindet, während es an ist. */
    private Runnable gone;
    private final Runnable pulse = this::pulse;

    /** @param size Durchmesser in dp */
    Mic(Context c, int size, String name, Runnable tap) {
        super(c);
        this.name = name;
        this.size = size;
        setImageResource(R.drawable.ic_mic);
        setScaleType(ScaleType.CENTER);
        setOnClickListener(v -> tap.run());
        state(OFF);
    }

    /** Platz rechts neben einem Knopf. */
    static android.widget.LinearLayout.LayoutParams beside(Context c, int size) {
        android.widget.LinearLayout.LayoutParams p = new android.widget.LinearLayout.LayoutParams(Ui.dp(c, size), Ui.dp(c, size));
        p.setMarginStart(Ui.dp(c, 10));
        return p;
    }

    void gone(Runnable r) {
        gone = r;
    }

    int state() {
        return state;
    }

    void state(int s) {
        if (s == state) return;
        state = s;
        bright = false;
        color();
        setContentDescription(s == ON ? T.t("Hört zu. Tippen macht eine Pause") : s == PAUSED ? T.t("Pause. Tippen macht weiter") : T.t(name));
        removeCallbacks(pulse);
        if (s != OFF) postDelayed(pulse, 600);
    }

    private void color() {
        setBackground(Ui.box(getContext(), state == ON ? bright ? LIGHT : RED : state == PAUSED ? Ui.NOTE_TITLE : Ui.ACCENT, size / 2f));
        setImageTintList(ColorStateList.valueOf(state == ON ? 0xFFFFFFFF : Ui.ON_ACCENT));
    }

    private void pulse() {
        if (state == OFF) return;
        if (!isAttachedToWindow()) {
            state(OFF);
            if (gone != null) gone.run();
            return;
        }
        bright = !bright;
        if (state == ON) color();
        postDelayed(pulse, 600);
    }
}
