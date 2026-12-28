package android.app;

import android.os.SystemClock;

import java.util.HashMap;
import java.util.Map;

import web.Js;

/** Wecker gelten, solange die Seite offen ist. Nach dem Neuladen stellt die App sie neu, wie nach einem Neustart des Handys. */
public class AlarmManager {
    public static final int RTC_WAKEUP = 0, RTC = 1, ELAPSED_REALTIME_WAKEUP = 2;
    private static final Map<String, Integer> ALL = new HashMap<>();
    /** Länger kann ein Browser nicht am Stück warten, und nach dem Ruhezustand des Computers stimmt die Zeit so wieder. */
    private static final long STEP = 60_000;

    public static final class AlarmClockInfo {
        final long at;

        public AlarmClockInfo(long at, PendingIntent show) {
            this.at = at;
        }
    }

    public boolean canScheduleExactAlarms() {
        return true;
    }

    public void cancel(PendingIntent p) {
        Integer id = ALL.remove(p.key);
        if (id != null) Js.cancel(id);
    }

    private void at(long time, PendingIntent p) {
        cancel(p);
        long left = Math.max(0, time - System.currentTimeMillis());
        ALL.put(p.key, Js.later(() -> {
            ALL.remove(p.key);
            if (System.currentTimeMillis() < time) at(time, p);
            else p.send();
        }, Math.min(STEP, left)));
    }

    private void set(int type, long at, PendingIntent p) {
        at(type == ELAPSED_REALTIME_WAKEUP ? at - SystemClock.elapsedRealtime() + System.currentTimeMillis() : at, p);
    }

    public void setAlarmClock(AlarmClockInfo i, PendingIntent p) {
        at(i.at, p);
    }

    public void setAndAllowWhileIdle(int type, long at, PendingIntent p) {
        set(type, at, p);
    }

    public void setExactAndAllowWhileIdle(int type, long at, PendingIntent p) {
        set(type, at, p);
    }
}
