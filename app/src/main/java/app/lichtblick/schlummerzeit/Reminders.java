package app.lichtblick.schlummerzeit;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Termine, Medikamente und Wecker. Gestellt ist immer nur die nächste Erinnerung. */
final class Reminders {
    static final String FIRE = "app.lichtblick.schlummerzeit.FIRE", DONE = "app.lichtblick.schlummerzeit.DONE",
            LATER = "app.lichtblick.schlummerzeit.LATER", GIVEN = "app.lichtblick.schlummerzeit.GIVEN";
    private static final String QUIET = "dates", LOUD = "alarm";

    private Reminders() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("reminders", Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- Eigene Wecker und "später", nur auf diesem Handy

    static List<Alarm> own(Context c) {
        List<Alarm> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("own", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Alarm(o.getLong("at"), o.getString("title"), o.getString("text"), o.getBoolean("loud"), o.getString("medicine")));
                out.get(i).child = o.optInt("child", 0);
                out.get(i).open = o.optInt("open", 0);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static void own(Context c, List<Alarm> list) {
        JSONArray a = new JSONArray();
        try {
            for (Alarm x : list) {
                a.put(new JSONObject().put("at", x.at).put("title", x.title).put("text", x.text).put("loud", x.loud).put("medicine", x.medicine).put("child", x.child).put("open", x.open));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs(c).edit().putString("own", a.toString()).apply();
    }

    static void add(Context c, Alarm a) {
        List<Alarm> l = own(c);
        l.add(a);
        l.sort((x, y) -> Long.compare(x.at, y.at));
        own(c, l);
    }

    static void remove(Context c, long at) {
        List<Alarm> l = own(c);
        l.removeIf(x -> x.at == at);
        own(c, l);
    }

    // ---------------------------------------------------------------- Stellen und Auslösen

    private static List<Alarm> after(Context c, Store s, long t) {
        List<Alarm> l = new ArrayList<>();
        boolean several = Children.several(c);
        for (int id : Children.ids(c)) {
            Store x = id == s.id ? s : new Store(c, id);
            List<Alarm> mine = Alarm.upcoming(x.appointments, x.events, t, ZoneId.systemDefault());
            mine.addAll(planned(x, t));
            for (Alarm a : mine) {
                Alarm b = several ? new Alarm(a.at, Children.name(c, id) + ": " + T.t(a.title), a.text, a.loud, a.medicine) : a;
                b.open = a.open;
                b.child = id;
                l.add(b);
            }
        }
        // Eigene Wecker werden beim Auslösen gelöscht, ein verpasster zählt deshalb noch.
        l.addAll(own(c));
        l.sort((x, y) -> Long.compare(x.at, y.at));
        return l;
    }

    /** Was sich aus den Einträgen ergibt: Milch vor dem Ablauf, zu lange Schläfchen und der Rückblick am Sonntag. */
    private static List<Alarm> planned(Store s, long t) {
        ZoneId z = ZoneId.systemDefault();
        List<Alarm> l = new ArrayList<>();
        for (Alarm a : Pantry.alarms(s.stock, t, z)) {
            a.open = MainActivity.STOCK;
            l.add(a);
        }
        if (!s.hasBirthDay) return l;
        if (s.wakeHint > 0 && s.asleep()) {
            long by = s.forecast().wakeBy;
            if (by > t) l.add(new Alarm(by, T.t("Langes Schläfchen"), T.t("Soll es mit dem Schlafen gegen {0} Uhr klappen, wäre jetzt sanftes Wecken gut. Kein Muss.", Ui.clockOf(s.settings.bed)), s.wakeHint == 2, ""));
        }
        if (s.weekly && !s.sleeps.isEmpty()) {
            Alarm a = new Alarm(Digest.next(t, z), T.t("Euer Wochenrückblick"), T.t("Schlaf, Mahlzeiten und besondere Momente der letzten sieben Tage"), false, "");
            a.open = MainActivity.WEEK;
            l.add(a);
        }
        return l;
    }

    /** Bis hierhin ist alles gemeldet. Wurde die Uhr zurückgestellt, zählt ab jetzt. */
    private static long last(Context c, long now) {
        long t = prefs(c).getLong("last", 0);
        return t == 0 || t > now + SleepMath.MIN ? now - SleepMath.MIN : t;
    }

    static void schedule(Context c, Store s) {
        long now = System.currentTimeMillis();
        // Eine Minute Luft, falls der Wecker gerade fällig, aber noch nicht zugestellt ist.
        schedule(c, after(c, s, Math.max(last(c, now), now - SleepMath.MIN)));
    }

    private static void schedule(Context c, List<Alarm> list) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 10, new Intent(c, ReminderReceiver.class).setAction(FIRE),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (list.isEmpty()) return;
        Alarm a = list.get(0);
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (a.loud && exact) {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(a.at, PendingIntent.getActivity(c, 11,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)), pi);
        } else if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi);
        }
    }

    /** Zeigt alles Fällige und stellt die nächste Erinnerung. Auch nach einem Neustart, dann mit Verpasstem. */
    static void fire(Context c, Store s) {
        long now = System.currentTimeMillis();
        List<Alarm> list = after(c, s, Math.max(last(c, now), now - 12 * 60 * SleepMath.MIN));
        List<Alarm> left = own(c);
        for (Alarm a : list) {
            if (a.at > now + 1000) break;
            show(c, a);
            left.removeIf(x -> x.at == a.at && x.title.equals(a.title));
        }
        own(c, left);
        prefs(c).edit().putLong("last", now + 1000).apply();
        schedule(c, after(c, s, now + 1000));
    }

    private static void show(Context c, Alarm a) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(QUIET, T.t("Termine und Medikamente"), NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel ring = new NotificationChannel(LOUD, T.t("Wecker"), NotificationManager.IMPORTANCE_HIGH);
        ring.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ring.enableVibration(true);
        nm.createNotificationChannel(ring);
        int id = 1000 + ((a.title + a.at).hashCode() & 0xFFFFF);
        Intent open = new Intent(c, a.loud ? AlarmActivity.class : MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        fill(open, a, id);
        PendingIntent pi = PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, a.loud ? LOUD : QUIET).setSmallIcon(R.drawable.ic_day)
                .setContentTitle(T.t(a.title)).setContentText(T.t(a.text)).setContentIntent(pi).setAutoCancel(true).setShowWhen(true).setWhen(a.at)
                .setCategory(a.loud ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
                .addAction(action(c, a, id, LATER, T.t("In 10 Min")));
        if (!a.medicine.isEmpty()) b.addAction(action(c, a, id, GIVEN, T.t("Gegeben")));
        else if (a.loud) b.addAction(action(c, a, id, DONE, T.t("Aus")));
        if (a.loud) b.setFullScreenIntent(pi, true).setTimeoutAfter(10 * SleepMath.MIN);
        Notification n = b.build();
        // Klingelt weiter, bis jemand reagiert, höchstens zehn Minuten.
        if (a.loud) n.flags |= Notification.FLAG_INSISTENT;
        nm.notify(id, n);
    }

    private static Notification.Action action(Context c, Alarm a, int id, String what, String name) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(what);
        fill(i, a, id);
        return new Notification.Action.Builder(null, name, PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build();
    }

    private static void fill(Intent i, Alarm a, int id) {
        i.putExtra("id", id).putExtra("title", a.title).putExtra("text", a.text).putExtra("loud", a.loud).putExtra("medicine", a.medicine).putExtra("child", a.child).putExtra("open", a.open);
    }

    /** Antwort auf eine Erinnerung, aus der Benachrichtigung oder dem Weckerbildschirm. */
    static void answer(Context c, Intent i, String what) {
        c.getSystemService(NotificationManager.class).cancel(i.getIntExtra("id", 0));
        int child = i.getIntExtra("child", 0);
        boolean known = false;
        for (int id : Children.ids(c)) known |= id == child;
        Store s = known ? new Store(c, child) : new Store(c);
        String medicine = i.getStringExtra("medicine");
        if (LATER.equals(what)) {
            Alarm later = new Alarm(System.currentTimeMillis() + 10 * SleepMath.MIN, i.getStringExtra("title"), i.getStringExtra("text"),
                    i.getBooleanExtra("loud", false), medicine);
            later.child = child;
            later.open = i.getIntExtra("open", 0);
            add(c, later);
        } else if (GIVEN.equals(what) && Quick.medicine(s, medicine) != null) {
            s.save();
            Sync.run(c, null);
        }
        schedule(c, s);
    }
}
