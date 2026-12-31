package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.ScrollView;

/**
 * Jedes Fenster der App. Passen die Knöpfe nicht nebeneinander, stapelt Android sie, gibt ihnen neben einer langen Liste aber nur Platz für einen.
 * Die übrigen sind dann abgeschnitten. Hier bekommen sie so viel Höhe, wie sie brauchen, und die Liste darüber gibt nach.
 */
final class Popup extends AlertDialog.Builder {
    /** Höchstens dieser Teil der Fensterhöhe geht an die Knöpfe, sonst bliebe bei großer Schrift im Querformat nichts für den Inhalt. */
    private static final float MOST = 0.5f;

    Popup(Context c) {
        super(c);
    }

    @Override
    public AlertDialog show() {
        AlertDialog d = super.show();
        fit(d);
        return d;
    }

    /** Für Fenster aus create(), nach show(). */
    static void fit(AlertDialog d) {
        for (int which : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            View b = d.getButton(which);
            if (b == null || !(b.getParent() instanceof View)) continue;
            View row = (View) b.getParent();
            if (!(row.getParent() instanceof ScrollView)) continue;
            View panel = (View) row.getParent();
            panel.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, ob) -> {
                int need = height(row.getMeasuredHeight() + panel.getPaddingTop() + panel.getPaddingBottom(), panel.getRootView().getHeight());
                if (panel.getMinimumHeight() == need) return;
                panel.setMinimumHeight(need);
                // Mitten im Anordnen ginge die neue Höhe verloren.
                panel.post(panel::requestLayout);
            });
            return;
        }
    }

    static int height(int buttons, int window) {
        return Math.min(buttons, Math.round(window * MOST));
    }
}
