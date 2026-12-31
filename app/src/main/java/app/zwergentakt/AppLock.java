package app.zwergentakt;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Freiwillige Sperre für die ganze App auf diesem Handy, mit PIN, Fingerabdruck oder beidem. Sie verschlüsselt nichts.
 * Wecker, Widget, Sticker und Verknüpfungen gehen weiter, sie zeigen keine Seiten der App. Anders als die Elternsperre gilt sie beim Öffnen.
 */
final class AppLock {
    static final String NAME = "App-Sperre";
    static final int OFF = 0, PIN = 1, FINGER = 2, BOTH = 3;
    private static final int[] DELAYS = {0, 60, 300};
    /** Beim Drehen oder Wechseln der Sprache ist kurz keine Seite da. */
    private static final long BLINK = 1500;

    private static boolean locked, asking;
    /** Wann zuletzt alles verlassen wurde, -1 = seit dem Start noch nie. */
    private static long left = -1;
    /** Die Seite hinter der Sperre. */
    private static java.lang.ref.WeakReference<Activity> behind = new java.lang.ref.WeakReference<>(null);
    /** Läuft nach dem nächsten Entsperren. */
    private static Runnable then;

    private AppLock() {}

    /** Im Browser und unter Windows gibt es sie nicht. */
    static boolean here() {
        return true;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("applock", Context.MODE_PRIVATE);
    }

    static int mode(Context c) {
        return prefs(c).getInt("mode", OFF);
    }

    static boolean pin(Context c) {
        return !prefs(c).getString("hash", "").isEmpty();
    }

    static String state(Context c) {
        int m = mode(c);
        return m == OFF ? T.t("Freiwillig. PIN oder Fingerabdruck beim Öffnen der App") : T.t("Eingeschaltet: {0}", T.t(name(m)));
    }

    private static String name(int mode) {
        return mode == PIN ? "PIN" : mode == FINGER ? "Fingerabdruck" : mode == BOTH ? "Fingerabdruck und PIN" : "Aus";
    }

    // ---------------------------------------------------------------- Kommen und Gehen, siehe App

    /** Die erste Seite nach einer Pause geht auf. */
    static void back(Context c) {
        if (mode(c) != OFF && (left < 0 || SystemClock.elapsedRealtime() - left > Math.max(BLINK, prefs(c).getInt("delay", 60) * 1000L))) locked = true;
    }

    static void away() {
        left = SystemClock.elapsedRealtime();
    }

    /** Bei jeder Seite, die gezeigt wird: Ist gesperrt, verschwindet ihr Inhalt und die Sperre legt sich darüber. */
    static void guard(Activity a) {
        if (a instanceof LockActivity || a instanceof AlarmActivity || a instanceof NfcActivity || a instanceof ShortcutActivity) return;
        // In der Übersicht der zuletzt benutzten Apps soll nichts zu lesen sein.
        if (Build.VERSION.SDK_INT >= 33) a.setRecentsScreenshotEnabled(mode(a) == OFF);
        // Das Fenster selbst macht Android beim Zeigen wieder sichtbar, seinen Inhalt nicht.
        View all = a.findViewById(android.R.id.content);
        if (!locked || mode(a) == OFF) {
            locked = false;
            all.setVisibility(View.VISIBLE);
            if (then != null && a instanceof MainActivity) {
                Runnable r = then;
                then = null;
                all.post(r);
            }
            return;
        }
        all.setVisibility(View.INVISIBLE);
        behind = new java.lang.ref.WeakReference<>(a);
        if (asking) return;
        asking = true;
        a.startActivity(new Intent(a, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    static void open() {
        locked = false;
    }

    /** Die Sperre ist weg. Hat Android sie nur weggeräumt, etwa beim Tippen auf das App-Symbol, kommt sie wieder. */
    static void gone() {
        asking = false;
        Activity a = behind.get();
        if (locked && a != null && !a.isDestroyed() && !a.isFinishing() && App.shown > 0) guard(a);
    }

    /** Fragt noch einmal, bevor sich an der Sperre etwas ändern lässt. */
    private static void ask(MainActivity a, Runnable next) {
        then = next;
        locked = true;
        guard(a);
    }

    // ---------------------------------------------------------------- Einrichten

    static void show(MainActivity a) {
        if (mode(a) == OFF) settings(a);
        else ask(a, () -> settings(a));
    }

    private static void settings(MainActivity a) {
        boolean finger = ParentLock.finger(a);
        List<Integer> modes = new ArrayList<>(java.util.Arrays.asList(OFF, PIN));
        if (finger) {
            modes.add(FINGER);
            modes.add(BOTH);
        }
        int[] pick = {Math.max(0, modes.indexOf(mode(a))), prefs(a).getInt("delay", 60)};
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, T.t("Zwergentakt öffnet sich dann erst nach dem Entsperren. Wecker, Erinnerungen und Widget gehen weiter. Die Sperre gilt nur auf diesem Handy und verschlüsselt nichts."), 14, Ui.DIM));
        box.addView(Ui.text(a, T.t("Womit entsperren?"), 15, Ui.TEXT), Ui.full(a, 14));
        List<TextView> all = new ArrayList<>();
        for (int i = 0; i < modes.size(); i++) {
            int n = i;
            TextView b = Ui.button(a, T.t(name(modes.get(i))), false, v -> {
                pick[0] = n;
                for (int k = 0; k < all.size(); k++) Ui.select(all.get(k), k == n);
            });
            Ui.select(b, i == pick[0]);
            all.add(b);
            box.addView(b, Ui.full(a, 6));
        }
        a.life.hint(box, finger ? T.t("Es gilt jeder Fingerabdruck, der auf diesem Handy gespeichert ist.") : T.t("Fingerabdruck geht erst, wenn du ihn in den Einstellungen des Handys eingerichtet hast."));
        box.addView(Ui.text(a, T.t("Wann sperren?"), 15, Ui.TEXT), Ui.full(a, 14));
        int now = 0;
        for (int i = 0; i < DELAYS.length; i++) if (DELAYS[i] == pick[1]) now = i;
        box.addView(Ui.choice(a, new String[] {T.t("Sofort"), T.t("Nach 1 Minute"), T.t("Nach 5 Minuten")}, now, i -> pick[1] = DELAYS[i]), Ui.full(a, 6));
        a.life.hint(box, T.t("Gemeint ist die Zeit, in der die App nicht zu sehen war."));
        AlertDialog[] d = {null};
        if (pin(a)) box.addView(Ui.button(a, T.t("PIN ändern"), false, v -> {
            d[0].dismiss();
            ParentLock.choose(a, prefs(a), () -> settings(a));
        }), Ui.full(a, 12));
        android.widget.ScrollView s = new android.widget.ScrollView(a);
        s.addView(box);
        d[0] = new Popup(a).setTitle(T.t(NAME)).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (x, w) -> {
            int m = modes.get(pick[0]);
            prefs(a).edit().putInt("delay", pick[1]).apply();
            Runnable save = () -> {
                prefs(a).edit().putInt("mode", m).commit();
                open();
                guard(a);
                a.render();
                a.toast(m == OFF ? T.t("Die App-Sperre ist aus.") : T.t("Die App-Sperre ist an."));
            };
            if (m == OFF) {
                clear(a);
                save.run();
            } else if (m == FINGER && !pin(a)) spare(a, save);
            else if (!pin(a)) ParentLock.choose(a, prefs(a), save);
            else save.run();
        }).show();
    }

    /** Wer mit dem Finger entsperrt, braucht die PIN nur, falls das einmal nicht geht. */
    private static void spare(MainActivity a, Runnable save) {
        new Popup(a).setTitle(T.t("Ersatz-PIN festlegen?"))
                .setMessage(T.t("Die PIN brauchst du nur, falls der Fingerabdruck einmal nicht geht. Ohne Ersatz-PIN hilft dann die Bildschirmsperre des Handys."))
                .setNegativeButton(T.t("Ohne PIN"), (d, w) -> save.run()).setPositiveButton(T.t("PIN festlegen"), (d, w) -> ParentLock.choose(a, prefs(a), save)).show();
    }

    static void clear(Context c) {
        prefs(c).edit().clear().commit();
        locked = false;
    }

    /** Die Abfrage der Bildschirmsperre, null = das Handy hat keine. */
    @SuppressWarnings("deprecation")
    static Intent screen(Context c) {
        KeyguardManager k = c.getSystemService(KeyguardManager.class);
        return k == null ? null : k.createConfirmDeviceCredentialIntent(T.t("Zwergentakt entsperren"), T.t("Bestätige mit der Bildschirmsperre des Handys, dass du es bist."));
    }
}
