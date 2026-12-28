package app.zwergentakt;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/** Ideen für die App per Mail. Die App öffnet nur den Entwurf, abgeschickt wird er selbst im Mailprogramm. */
final class IdeaForm {
    private static final String TO = "d0j0warden+zwergentaktideen@gmail.com", LAST = "last";

    private IdeaForm() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ideas", Context.MODE_PRIVATE);
    }

    private static long installed(MainActivity a) {
        try {
            return Event.day(a.getPackageManager().getPackageInfo(a.getPackageName(), 0).firstInstallTime, a.zone).toEpochDay();
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Wie viel schon eingerichtet ist. */
    private static int configured(MainActivity a) {
        Store s = a.store;
        boolean tiles = false, tasks = false;
        for (Thing t : s.things) {
            tiles |= t.kind.equals(Thing.TILE);
            tasks |= t.kind.equals(Thing.HABIT);
        }
        int n = 0;
        for (boolean on : new boolean[] {s.hasBirthDay, !s.me.isEmpty(), !s.favorites.isEmpty(), !s.track.isEmpty(), Children.several(a), Sync.active(a, s.id), AutoBackup.active(a), Keys.password(a),
                !s.appointments.isEmpty(), !s.stock.isEmpty(), !s.videos.isEmpty(), s.simple, s.remind > 0, tiles, tasks}) if (on) n++;
        return n;
    }

    /** Hängt den Knopf an, sobald er freigeschaltet ist. */
    static void add(MainActivity a, LinearLayout page) {
        long today = LocalDate.now(a.zone).toEpochDay(), next = IdeaTime.next(prefs(a).getLong(LAST, 0), today);
        if (!IdeaTime.known(installed(a), today, configured(a))) return;
        TextView b = Ui.button(a, Look.mark("Idee senden") + (next > today ? T.t("Nächste Idee ab {0}", MainActivity.DAY.format(LocalDate.ofEpochDay(next))) : T.t("Idee senden")), false, v -> ParentLock.guard(a, ParentLock.SETTINGS, () -> show(a)));
        b.setEnabled(next <= today);
        b.setAlpha(next <= today ? 1 : 0.5f);
        page.addView(b, Ui.full(a, 8));
    }

    private static void show(MainActivity a) {
        new AlertDialog.Builder(a).setTitle(T.t("Idee senden"))
                .setMessage(T.t("Was fehlt dir in der App, was könnte einfacher sein? Dein Mailprogramm öffnet sich, du schreibst deine Idee und schickst sie selbst ab. Der Empfänger sieht dabei deine Mailadresse. Danach geht es in 14 Tagen wieder."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Mail öffnen"), (d, w) -> {
                    try {
                        a.startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, new String[] {TO})
                                .putExtra(Intent.EXTRA_SUBJECT, "Zwergentakt " + a.version() + ": " + T.t("Meine Idee")).putExtra(Intent.EXTRA_TEXT, T.t("Meine Idee") + ":\n\n"));
                    } catch (ActivityNotFoundException e) {
                        a.toast(T.t("Kein Mailprogramm gefunden"));
                        return;
                    }
                    prefs(a).edit().putLong(LAST, LocalDate.now(a.zone).toEpochDay()).apply();
                    a.render();
                }).show();
    }
}
