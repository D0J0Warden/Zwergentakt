package app.zwergentakt;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Erinnert kurz vor dem Schlaffenster und stellt den Wecker nach einem Neustart neu. */
public class ReminderReceiver extends BroadcastReceiver {
    private static final String ACTION = "app.zwergentakt.REMIND";
    private static final String CHANNEL = "reminder", SOUND = "app.zwergentakt.SOUND";
    /** Abstand der Nummern je Kind bei Benachrichtigungen und Weckern. */
    private static final int ID = 2, FIRST = 100;

    static void schedule(Context c, Store store) {
        Reminders.schedule(c, store);
        SleepNote.update(c, store);
        SleepTile.refresh(c);
        // Nach einem Eintrag über Widget, Sticker oder Benachrichtigung.
        if (!MainActivity.visible && Sync.any(c) && Sync.due(c)) SyncJob.soon(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, FIRST * store.id,
                new Intent(c, ReminderReceiver.class).setAction(ACTION).putExtra("child", store.id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        scheduleSound(c, store, am);
        if (store.asleep() || store.last() == null) {
            c.getSystemService(NotificationManager.class).cancel(ID + FIRST * store.id);
            return;
        }
        if (store.remind == 0 || !store.hasBirthDay || !store.tracks(Track.SLEEP)) return;
        SleepMath.Forecast f = store.forecast();
        if (f.plan.isEmpty()) return;
        long at = f.plan.get(0).from - store.remind * SleepMath.MIN;
        if (at <= System.currentTimeMillis()) return;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** Das leise Geräusch vor dem Aufwachen. Nur mit exaktem Wecker darf es aus dem Hintergrund starten. */
    private static void scheduleSound(Context c, Store store, AlarmManager am) {
        PendingIntent pi = PendingIntent.getBroadcast(c, FIRST * store.id + 1, new Intent(c, ReminderReceiver.class).setAction(SOUND).putExtra("child", store.id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (!store.soundAgain || !store.tracks(Track.SLEEP) || !store.asleep() || !store.hasBirthDay || Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return;
        SleepMath.Forecast f = store.forecast();
        long at = f.wakeAt - f.wakeSpread - 5 * SleepMath.MIN;
        if (at > System.currentTimeMillis()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    private static void sound(Context c, Store s) {
        if (!s.soundAgain || !s.asleep() || SoundService.playing != SoundService.NONE || WorkMode.quiet(c) > 0) return;
        SleepMath.Forecast f = s.forecast();
        SoundService.setVolume(s.volume);
        try {
            SoundService.startGently(c, s.lastSound, Math.max(20 * SleepMath.MIN, f.wakeAt + f.wakeSpread - System.currentTimeMillis()));
        } catch (IllegalStateException e) {
            // Android hat den Start aus dem Hintergrund abgelehnt; dann bleibt es still.
        }
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Reminders.DONE.equals(action) || Reminders.LATER.equals(action) || Reminders.GIVEN.equals(action)) {
            Reminders.answer(c, intent, action);
            return;
        }
        int child = intent.getIntExtra("child", -1);
        boolean known = false;
        for (int id : Children.ids(c)) known |= id == child;
        // Das Kind kann inzwischen gelöscht sein.
        if ((ACTION.equals(action) || SOUND.equals(action)) && child >= 0 && !known) return;
        Store store = known ? new Store(c, child) : new Store(c);
        if (SOUND.equals(action)) {
            sound(c, store);
            return;
        }
        if (Reminders.FIRE.equals(action)) {
            Reminders.fire(c, store);
            // Auch der Beginn und das Ende des Arbeitsmodus kommen hier an.
            for (int id : Children.ids(c)) SleepNote.update(c, new Store(c, id));
            return;
        }
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) Reminders.fire(c, store);
        if (!ACTION.equals(intent.getAction())) {
            for (int id : Children.ids(c)) schedule(c, new Store(c, id));
            return;
        }
        SleepMath.Forecast f = store.forecast();
        if (store.asleep() || !store.tracks(Track.SLEEP) || f.plan.isEmpty() || WorkMode.quiet(c) > 0) return;
        SleepMath.Step s = f.plan.get(0);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, T.t("Müdigkeit"), NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(ID + FIRST * store.id, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_day)
                .setContentTitle((Children.several(c) ? Children.name(c, store.id) + ": " : "") + (s.night ? T.t("Bald wohl müde für die Nacht") : T.t("Bald wohl müde für ein Schläfchen")))
                .setContentText(T.t("Nach üblicher Wachzeit etwa {0} bis {1} Uhr", Ui.clock(s.from), Ui.clock(s.to)))
                .setContentIntent(open).setAutoCancel(true).build());
    }
}
