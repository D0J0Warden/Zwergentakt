package app.zwergentakt;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Schaltet aus, wenn ein Timer abläuft oder jemand in der Benachrichtigung auf Ausschalten tippt. */
public class OffReceiver extends BroadcastReceiver {
    /** Andere App pausieren, deren Timer verwerfen, LED aus. */
    static final String PAUSE = "pause", STOP = "stop", TORCH = "torch";

    static PendingIntent now(Context c, String action) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, OffReceiver.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
    }

    /** at in SystemClock.elapsedRealtime(). */
    static void at(Context c, String action, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, now(c, action));
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, now(c, action));
    }

    static void cancel(Context c, String action) {
        c.getSystemService(AlarmManager.class).cancel(now(c, action));
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (TORCH.equals(i.getAction())) Torch.turnOff();
        else if (STOP.equals(i.getAction())) Sounds.forget();
        else if (PAUSE.equals(i.getAction())) {
            // Kurz wach bleiben, damit die andere App das Pausieren mitbekommt.
            PendingResult result = goAsync();
            Sounds.pauseOther(result::finish);
        }
    }
}
