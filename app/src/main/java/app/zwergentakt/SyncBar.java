package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Meldet sich über den Reitern, wenn der letzte Abgleich länger her ist. Ein Tipp gleicht ab, das Kreuz schließt den Hinweis.
 * Sonst reicht Wischen, siehe PullSync.
 */
final class SyncBar {
    private static final long LATE = 10 * SleepMath.MIN;

    final LinearLayout view;
    private final MainActivity a;
    private final TextView text;
    private final SyncCorner corner;
    /** Der Stand, zu dem der Hinweis weggeklickt wurde. Erst nach einem neuen Abgleich kann er wiederkommen. */
    private long hushed = -1;

    /** corner gibt es nur am Computer, sonst null. */
    SyncBar(MainActivity a, SyncCorner corner) {
        this.a = a;
        this.corner = corner;
        view = Ui.row(a);
        view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(Ui.dp(a, 48));
        view.setBackground(Ui.box(a, Ui.ACCENT, 0));
        view.setPaddingRelative(Ui.dp(a, 16), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
        view.setOnClickListener(v -> sync());
        ImageView icon = new ImageView(a);
        icon.setImageResource(R.drawable.ic_sync);
        icon.setImageTintList(ColorStateList.valueOf(Ui.ON_ACCENT));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24));
        p.setMarginEnd(Ui.dp(a, 10));
        view.addView(icon, p);
        text = Ui.text(a, "", 14, Ui.ON_ACCENT);
        view.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView go = Ui.text(a, T.t("Abgleichen"), 14, Ui.ON_ACCENT);
        go.setTypeface(Ui.STRONG);
        go.setPaddingRelative(Ui.dp(a, 12), 0, 0, 0);
        view.addView(go);
        TextView close = Ui.text(a, "✕", 18, Ui.ON_ACCENT);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription(T.t("Hinweis schließen"));
        close.setOnClickListener(v -> {
            hushed = Sync.lastAt(a);
            show();
        });
        LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        x.setMarginStart(Ui.dp(a, 8));
        view.addView(close, x);
    }

    /** Ohne gemeinsame Datei gibt es nichts abzugleichen, und im Guide lenkt nichts ab. */
    void show() {
        long last = Sync.any(a) ? Sync.lastAt(a) : 0, since = System.currentTimeMillis() - last;
        String problem = Sync.any(a) ? Sync.problem(a) : "";
        // Gleich nach dem Öffnen läuft der erste Abgleich noch an.
        boolean on = a.tab != MainActivity.START && last != hushed && !Sync.soon() && (last == 0 ? !problem.isEmpty() : since >= LATE);
        if (corner != null) corner.show(!problem.isEmpty() || last != 0 && since >= LATE);
        view.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        String s = Sync.running() ? T.t("Wird abgeglichen …") : (problem.isEmpty() ? "" : (Sync.offline(a) ? T.t("Keine Verbindung") : T.t("Der Abgleich steht")) + ". ")
                + (last == 0 ? T.t("Noch nie abgeglichen") : T.t("Seit {0} nicht abgeglichen", Ui.span(since)));
        if (s.contentEquals(text.getText())) return;
        text.setText(s);
        view.setContentDescription(s + ". " + T.t("Jetzt abgleichen"));
    }

    void sync() {
        sync(() -> a.toast(Sync.result(a)), () -> {});
    }

    /** Abgleich auf Wunsch: Geht etwas schief, steht danach da, was hilft. Genau eines von beiden läuft am Ende. */
    void sync(Runnable good, Runnable bad) {
        sync(good, bad, 20);
    }

    private void sync(Runnable good, Runnable bad, int tries) {
        // Läuft gerade einer von selbst, kommt der gewünschte gleich danach.
        if (Sync.running() && tries > 0) {
            view.postDelayed(() -> sync(good, bad, tries - 1), 500);
            return;
        }
        Sync.hurry(a);
        Sync.wish(a);
        boolean started = a.syncNow(() -> {
            String problem = Sync.problem(a);
            if (problem.isEmpty()) {
                good.run();
                // Kommt die neue Fassung erst später an, geht es ohne zweites Ziehen weiter.
                Sync.peek(a, 12_000, () -> {
                    if (MainActivity.visible && !a.isFinishing()) a.syncNow();
                });
                return;
            }
            bad.run();
            if (a.isFinishing() || !a.hasWindowFocus()) return;
            if (Sync.nonet(a)) a.toast(problem);
            else if (Sync.offline(a) && MobileForm.here()) MobileForm.show(a);
            else {
                a.toast(problem);
                if (!Sync.offline(a)) a.open(MainActivity.FAMILIES);
            }
        });
        if (!started) bad.run();
    }
}
