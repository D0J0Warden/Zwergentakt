package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Immer an derselben Stelle über den Reitern: wann zuletzt abgeglichen wurde. Ein Tipp gleicht sofort ab. */
final class SyncBar {
    final LinearLayout view;
    private final MainActivity a;
    private final ImageView icon;
    private final TextView text;
    private boolean asked;

    SyncBar(MainActivity a) {
        this.a = a;
        view = Ui.row(a);
        view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(Ui.dp(a, 48));
        view.setPadding(Ui.dp(a, 16), Ui.dp(a, 4), Ui.dp(a, 16), Ui.dp(a, 4));
        view.setBackground(Ui.box(a, Ui.RAISED, 0));
        view.setOnClickListener(v -> tap());
        icon = new ImageView(a);
        icon.setImageResource(R.drawable.ic_sync);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24));
        p.setMarginEnd(Ui.dp(a, 10));
        view.addView(icon, p);
        text = Ui.text(a, "", 14, Ui.TEXT);
        view.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView go = Ui.text(a, T.t("Abgleichen"), 14, Ui.ACCENT);
        go.setTypeface(Ui.STRONG);
        go.setPaddingRelative(Ui.dp(a, 12), 0, 0, 0);
        view.addView(go);
    }

    /** Ohne gemeinsame Datei gibt es nichts abzugleichen, und im Guide lenkt nichts ab. */
    void show() {
        boolean on = Sync.any(a) && a.tab != MainActivity.START;
        view.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        String problem = Sync.problem(a);
        boolean busy = Sync.running(), stuck = !busy && !problem.isEmpty();
        int color = stuck ? Ui.ACCENT : Ui.TEXT;
        icon.setImageTintList(ColorStateList.valueOf(color));
        text.setTextColor(color);
        String s = busy ? T.t("Wird abgeglichen …") : (stuck ? (Sync.offline(a) ? T.t("Keine Verbindung") : T.t("Der Abgleich steht")) + ". " : "") + Sync.last(a);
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
