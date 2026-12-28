package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Immer an derselben Stelle über den Reitern: wann zuletzt abgeglichen wurde. Ein Tipp gleicht sofort ab.
 * Ist der letzte Abgleich länger her, wird sie zum Hinweis, der sich wegklicken lässt.
 */
final class SyncBar {
    private static final long LATE = 20 * SleepMath.MIN;

    final LinearLayout view;
    private final MainActivity a;
    private final ImageView icon;
    private final TextView text, go, close;
    /** Der Stand, zu dem der Hinweis weggeklickt wurde. Erst nach einem neuen Abgleich kann er wiederkommen. */
    private long hushed;
    private boolean late;
    private boolean asked;

    SyncBar(MainActivity a) {
        this.a = a;
        view = Ui.row(a);
        view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(Ui.dp(a, 48));
        view.setOnClickListener(v -> tap());
        icon = new ImageView(a);
        icon.setImageResource(R.drawable.ic_sync);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24));
        p.setMarginEnd(Ui.dp(a, 10));
        view.addView(icon, p);
        text = Ui.text(a, "", 14, Ui.TEXT);
        view.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        go = Ui.text(a, T.t("Abgleichen"), 14, Ui.ACCENT);
        go.setTypeface(Ui.STRONG);
        go.setPaddingRelative(Ui.dp(a, 12), 0, 0, 0);
        view.addView(go);
        close = Ui.text(a, "✕", 18, Ui.ON_ACCENT);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription(T.t("Hinweis schließen"));
        close.setOnClickListener(v -> {
            hushed = Sync.lastAt(a);
            show();
        });
        LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        x.setMarginStart(Ui.dp(a, 8));
        view.addView(close, x);
        paint();
    }

    private void paint() {
        view.setBackground(Ui.box(a, late ? Ui.ACCENT : Ui.RAISED, 0));
        view.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 4), Ui.dp(a, late ? 4 : 16), Ui.dp(a, 4));
        go.setTextColor(late ? Ui.ON_ACCENT : Ui.ACCENT);
        close.setVisibility(late ? View.VISIBLE : View.GONE);
    }

    /** Ohne gemeinsame Datei gibt es nichts abzugleichen, und im Guide lenkt nichts ab. */
    void show() {
        boolean on = Sync.any(a) && a.tab != MainActivity.START;
        view.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        String problem = Sync.problem(a);
        boolean busy = Sync.running(), stuck = !busy && !problem.isEmpty();
        long last = Sync.lastAt(a), since = System.currentTimeMillis() - last;
        boolean now = !busy && !Sync.soon() && last != 0 && last != hushed && since >= LATE;
        if (now != late) {
            late = now;
            paint();
        }
        int color = late ? Ui.ON_ACCENT : stuck ? Ui.ACCENT : Ui.TEXT;
        icon.setImageTintList(ColorStateList.valueOf(color));
        text.setTextColor(color);
        String s = busy ? T.t("Wird abgeglichen …") : (stuck ? (Sync.offline(a) ? T.t("Keine Verbindung") : T.t("Der Abgleich steht")) + ". " : "") + (late ? T.t("Seit {0} nicht abgeglichen", Ui.span(since)) : Sync.last(a));
        if (s.contentEquals(text.getText())) return;
        text.setText(s);
        view.setContentDescription(s + ". " + T.t("Jetzt abgleichen"));
    }

    private void tap() {
        asked = true;
        // Läuft schon einer, zeigt die Leiste das an.
        if (Sync.running()) return;
        Sync.hurry(a);
        a.syncNow(this::done);
    }

    private void done() {
        if (!asked || a.isFinishing() || !a.hasWindowFocus()) return;
        asked = false;
        String problem = Sync.problem(a);
        if (problem.isEmpty()) a.toast(T.t("Abgeglichen"));
        else if (Sync.offline(a) && MobileForm.here()) MobileForm.show(a);
        else if (Sync.offline(a)) a.toast(problem);
        else {
            a.toast(problem);
            a.open(MainActivity.FAMILIES);
        }
    }
}
