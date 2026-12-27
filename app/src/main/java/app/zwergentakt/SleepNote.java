package app.zwergentakt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/** Zeigt auf Wunsch den laufenden Schlaf auf dem Sperrbildschirm, mit einer Taste zum Aufwachen. */
final class SleepNote {
    private static final String CHANNEL = "asleep";
    private static final int ID = 50;

    private SleepNote() {}

    static void update(Context c, Store s) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int id = ID + 100 * s.id;
        SleepMath.Sleep last = s.last();
        if (!s.sleepNote || !s.tracks(Track.SLEEP) || !s.asleep() || System.currentTimeMillis() - last.start > SleepMath.DAY || WorkMode.quiet(c) > 0) {
            nm.cancel(id);
            return;
        }
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, T.t("Laufender Schlaf"), NotificationManager.IMPORTANCE_LOW));
        String text = "";
        if (s.hasBirthDay) {
            SleepMath.Forecast f = s.forecast();
            text = T.t("Wach etwa {0} bis {1} Uhr", Ui.clock(f.wakeAt - f.wakeSpread), Ui.clock(f.wakeAt + f.wakeSpread));
            if (f.through > 0) text += T.t(", falls schon Nacht {0} Uhr", Ui.clock(f.through));
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE),
                wake = PendingIntent.getBroadcast(c, id, new Intent(c, SleepWidget.class).setAction(SleepWidget.WAKE).putExtra("child", s.id),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(id, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_day)
                .setContentTitle(T.t("{0} seit {1}", Children.several(c) ? T.t("{0} schläft", Children.name(c, s.id)) : T.t("Schläft"), Ui.clock(last.start)))
                .setContentText(text).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
                .setWhen(last.start).setShowWhen(true).setUsesChronometer(true).setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(null, T.t("Aufgewacht"), wake).build()).build());
    }
}
