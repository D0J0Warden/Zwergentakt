package app.zwergentakt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * Zeigt auf Wunsch den laufenden Schlaf auf dem Sperrbildschirm, mit einer Taste zum Aufwachen.
 * Für die Smartwatch steht dort auch, seit wann ein Kind wach ist, mit einer Taste zum Einschlafen.
 */
final class SleepNote {
    private static final String CHANNEL = "asleep", WATCH = "watch";
    private static final int ID = 50;
    private static final long LATER = 10 * SleepMath.MIN;

    private SleepNote() {}

    static void cancel(Context c, int child) {
        c.getSystemService(NotificationManager.class).cancel(ID + 100 * child);
    }

    static void all(Context c) {
        for (int id : Children.ids(c)) update(c, new Store(c, id));
    }

    static void update(Context c, Store s) {
        SleepMath.Sleep last = s.last();
        long now = System.currentTimeMillis();
        boolean asleep = s.asleep(), fits = s.tracks(Track.SLEEP) && WorkMode.quiet(c) == 0;
        if (asleep) fits &= (s.sleepNote || s.watch) && now - last.start <= SleepMath.DAY;
        // Ein größeres Geschwister, dessen Schlaf niemand einträgt, braucht keine Mitteilung.
        else fits &= s.watch && s.hasBirthDay && (last == null ? !Children.several(c) : now - last.end <= 2 * SleepMath.DAY);
        if (!fits) {
            cancel(c, s.id);
            return;
        }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(s.watch ? WATCH : CHANNEL, s.watch ? T.t("Smartwatch") : T.t("Laufender Schlaf"), s.watch ? NotificationManager.IMPORTANCE_DEFAULT : NotificationManager.IMPORTANCE_LOW);
        // Am Handy bleibt es still.
        channel.setSound(null, null);
        channel.enableVibration(false);
        nm.createNotificationChannel(channel);
        String text = "", who = Children.several(c) ? Children.name(c, s.id) + ": " : "";
        if (s.hasBirthDay && last != null) {
            SleepMath.Forecast f = s.forecast();
            if (asleep) {
                text = T.t("Wach etwa {0} bis {1} Uhr", Ui.clock(f.wakeAt - f.wakeSpread), Ui.clock(f.wakeAt + f.wakeSpread));
                if (f.through > 0) text += T.t(", falls schon Nacht {0} Uhr", Ui.clock(f.through));
            } else if (!f.plan.isEmpty()) text = T.t("Müde etwa {0} bis {1}", Ui.clock(f.plan.get(0).from), Ui.clock(f.plan.get(0).to));
        }
        String title = last == null ? T.t("Beim Einschlafen antippen") : asleep ? T.t("{0} seit {1}", Children.several(c) ? T.t("{0} schläft", Children.name(c, s.id)) : T.t("Schläft"), Ui.clock(last.start))
                : who + T.t("Wach seit {0}", Ui.clock(last.end));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, s.watch ? WATCH : CHANNEL).setSmallIcon(R.drawable.ic_day).setContentTitle(title)
                // Uhren übernehmen nur Mitteilungen, die sich wegwischen lassen.
                .setContentText(text).setContentIntent(open).setOngoing(!s.watch).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(action(c, s, asleep, 0, asleep ? T.t("Aufgewacht") : T.t("Eingeschlafen")));
        if (s.watch) b.addAction(action(c, s, asleep, LATER, T.t("Vor 10 Min")));
        if (last != null) b.setWhen(asleep ? last.start : last.end).setShowWhen(true).setUsesChronometer(true);
        nm.notify(ID + 100 * s.id, b.build());
    }

    private static Notification.Action action(Context c, Store s, boolean asleep, long ago, String name) {
        Intent i = new Intent(c, SleepWidget.class).setAction(asleep ? SleepWidget.WAKE : SleepWidget.SLEEP).putExtra("child", s.id).putExtra("ago", ago);
        return new Notification.Action.Builder(null, name, PendingIntent.getBroadcast(c, ID + 100 * s.id + (ago > 0 ? 1 : 0), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build();
    }
}
