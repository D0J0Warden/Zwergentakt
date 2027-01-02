package app.zwergentakt;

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
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Termine, Medikamente und Wecker. Gestellt ist immer nur die nächste Erinnerung. */
final class Reminders {
    static final String FIRE = "app.zwergentakt.FIRE", DONE = "app.zwergentakt.DONE",
            LATER = "app.zwergentakt.LATER", GIVEN = "app.zwergentakt.GIVEN";
    private static final String QUIET = "dates", LOUD = "alarm", DEEP = "deep";
    private static final int MISSED = 900, DEEP_ID = 901, ALL = Integer.MIN_VALUE, KEPT = 20;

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
                out.get(i).first = o.optLong("first", 0);
                out.get(i).own = true;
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
                a.put(new JSONObject().put("at", x.at).put("title", x.title).put("text", x.text).put("loud", x.loud).put("medicine", x.medicine).put("child", x.child).put("open", x.open).put("first", x.first));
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
        List<Alarm> l = entered(c, s, ALL, t, new java.util.HashMap<>());
        // Eigene Wecker werden beim Auslösen gelöscht, ein verpasster zählt deshalb noch.
        l.addAll(own(c));
        // Ohne Titel: weckt nur, damit sich zum Beginn und Ende des Arbeitsmodus alles umstellt.
        long change = WorkMode.load(c).next(t, ZoneId.systemDefault());
        if (change > 0) l.add(new Alarm(change, "", "", false, ""));
        l.sort((x, y) -> Long.compare(x.at, y.at));
        return l;
    }

    /** Was aus den Einträgen folgt. s ist ein Kind mit dem neuesten Stand oder null, only ein Kind oder eine Familie oder ALL, loaded merkt sich Geladenes für den nächsten Aufruf. */
    private static List<Alarm> entered(Context c, Store s, int only, long t, java.util.Map<Integer, Store> loaded) {
        List<Alarm> l = new ArrayList<>();
        boolean several = Children.several(c);
        for (int id : Children.ids(c)) {
            if (only != ALL && only != id) continue;
            Store x = s != null && id == s.id ? s : loaded.computeIfAbsent(id, i -> new Store(c, i));
            List<Alarm> mine = x.role == Role.CHILD ? new ArrayList<>() : Alarm.upcoming(x.seenAppointments(), x.seenEvents(), x.things, t, ZoneId.systemDefault());
            mine.addAll(planned(x, t));
            for (Alarm a : mine) {
                Alarm b = several ? new Alarm(a.at, Children.name(c, id) + ": " + T.t(a.title), a.text, a.loud, a.medicine) : a;
                b.open = a.open;
                b.glance = a.glance;
                b.child = id;
                l.add(b);
            }
        }
        // Aufgaben gehören zu einer Familie, nicht zu einem Kind.
        for (int f : Homes.ids(c)) {
            if (only != ALL && only != f) continue;
            Store x = loaded.computeIfAbsent(f, i -> new Store(c, i));
            List<Alarm> mine = new ArrayList<>(Life.alarms(x.things, x.me, x.role, x.rights, t, ZoneId.systemDefault()));
            if (x.sees(Rights.BINS)) mine.addAll(Bins.alarms(Bins.shown(c, x.id, x.things), Bins.time(c, x.role), t, ZoneId.systemDefault()));
            boolean bins = !Life.of(x.things, Thing.BIN).isEmpty();
            // Sind alle Abfallkalender ausgeblendet, fehlt hier auch keiner.
            if (x.can(Rights.BINS) && Bins.yearly(c, x.role, bins) && !(bins && Bins.shown(c, x.id, x.things).isEmpty())) mine.addAll(Bins.yearly(Bins.shown(c, x.id, x.things), t, ZoneId.systemDefault()));
            for (Alarm b : mine) {
                Alarm n = Homes.several(c) ? new Alarm(b.at, Homes.name(c, f) + ": " + b.title, b.text, b.loud, b.medicine) : b;
                n.open = b.open;
                n.child = f;
                l.add(n);
            }
        }
        for (Alarm a : l) a.first = a.at;
        return l;
    }

    /** Was sich aus den Einträgen ergibt: Milch vor dem Ablauf, zu lange Schläfchen und der Rückblick am Sonntag. */
    private static List<Alarm> planned(Store s, long t) {
        ZoneId z = ZoneId.systemDefault();
        List<Alarm> l = new ArrayList<>(Life.alarms(s.things, s.me, s.role, s.rights, t, z));
        if (s.role == Role.CHILD) return l;
        for (Alarm a : Pantry.alarms(s.seenStock(), t, z)) {
            a.open = MainActivity.STOCK;
            l.add(a);
        }
        if (!s.hasBirthDay) return l;
        boolean sleep = s.tracks(Track.SLEEP);
        if (sleep && s.phases && s.deepNote && s.asleep()) {
            long at = Phases.first(s.last(), s.settings, z);
            if (at > t) {
                Alarm a = new Alarm(at, T.t("Vermutlich Tiefschlaf"), T.t("Geschätzt nach Alter und Schlafdauer. Vielleicht ein guter Moment zum Ablegen oder Rausschleichen."), false, "");
                a.glance = true;
                l.add(a);
            }
        }
        if (sleep && s.wakeHint > 0 && s.asleep()) {
            long by = s.forecast().wakeBy;
            if (by > t) l.add(new Alarm(by, T.t("Langes Schläfchen"), T.t("Soll es mit dem Schlafen gegen {0} Uhr klappen, wäre jetzt sanftes Wecken gut. Kein Muss.", Ui.clockOf(s.settings.bed)), s.wakeHint == 2, ""));
        }
        if (s.weekly && !s.seenSleeps().isEmpty() && s.sees(Rights.WEEK)) {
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
        if (!s.asleep()) awake(c);
        tidy(c, s);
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
        List<Alarm> silent = new ArrayList<>(), shown = new ArrayList<>();
        java.util.Map<Integer, Store> loaded = new java.util.HashMap<>();
        Work work = WorkMode.load(c);
        boolean quiet = work.quiet(now + 1000, ZoneId.systemDefault()) > 0;
        for (Alarm a : list) {
            if (a.at > now + 1000) break;
            if (a.title.isEmpty()) continue;
            if (a.own && a.first != 0 && !a.stands(entered(c, s, a.child, a.since(), loaded), now, ZoneId.systemDefault())) {
                // „In 10 Min“ und inzwischen erledigt.
                left.removeIf(x -> x.at == a.at && x.title.equals(a.title));
                continue;
            }
            if (a.glance) {
                // Nach einem Neustart oder einer Verspätung stimmt die Schätzung nicht mehr.
                if (!quiet && now - a.at < 5 * SleepMath.MIN) glance(c, a);
            } else if (quiet && !a.own && (a.medicine.isEmpty() || !work.medicine)) silent.add(a);
            else {
                show(c, a);
                if (a.first != 0) shown.add(a);
            }
            left.removeIf(x -> x.at == a.at && x.title.equals(a.title));
        }
        own(c, left);
        prefs(c).edit().putLong("last", now + 1000).apply();
        keep(c, "missed", silent);
        keep(c, "shown", shown);
        tidy(c, s);
        if (!quiet) missed(c);
        schedule(c, after(c, s, now + 1000));
    }

    // ---------------------------------------------------------------- Erledigtes verschwindet

    /** Was im Arbeitsmodus still blieb („missed“), danach gesammelt steht („gathered“) oder einzeln gezeigt wird („shown“). */
    private static synchronized List<Alarm> kept(Context c, String key) {
        List<Alarm> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Alarm x = new Alarm(o.getLong("at"), o.getString("title"), "", false, o.getString("medicine"));
                x.child = o.getInt("child");
                x.open = o.getInt("open");
                x.first = o.optLong("first", x.at);
                l.add(x);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return l;
    }

    private static synchronized void put(Context c, String key, List<Alarm> l) {
        JSONArray a = new JSONArray();
        try {
            for (Alarm x : l) a.put(new JSONObject().put("at", x.at).put("title", x.title).put("medicine", x.medicine).put("child", x.child).put("open", x.open).put("first", x.first));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        if (l.isEmpty()) prefs(c).edit().remove(key).apply();
        else prefs(c).edit().putString(key, a.toString()).apply();
    }

    private static synchronized void keep(Context c, String key, List<Alarm> more) {
        if (more.isEmpty()) return;
        List<Alarm> l = kept(c, key);
        l.addAll(more);
        // Ältere hat längst jemand gesehen oder weggewischt.
        l.removeIf(x -> x.at < System.currentTimeMillis() - 3 * SleepMath.DAY);
        if (l.size() > KEPT) l = new ArrayList<>(l.subList(l.size() - KEPT, l.size()));
        put(c, key, l);
    }

    static void tidy(Context c) {
        tidy(c, null);
    }

    /** Nimmt Benachrichtigungen weg, deren Anlass erledigt ist, auch wenn das ein anderes Handy war. s wie bei entered. */
    private static synchronized void tidy(Context c, Store s) {
        List<Alarm> shown = kept(c, "shown"), gathered = kept(c, "gathered");
        if (shown.isEmpty() && gathered.isEmpty()) return;
        java.util.Map<Integer, Store> loaded = new java.util.HashMap<>();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        List<Alarm> left = open(c, s, shown, loaded);
        if (left.size() < shown.size()) {
            for (Alarm a : shown) if (!left.contains(a)) nm.cancel(id(a));
            put(c, "shown", left);
        }
        // Die gesammelte verschwindet erst, wenn alles darin erledigt ist. Neu zeigen käme ungelegen, falls sie schon weggewischt ist.
        if (!gathered.isEmpty() && open(c, s, gathered, loaded).isEmpty()) {
            nm.cancel(MISSED);
            put(c, "gathered", new ArrayList<>());
        }
    }

    private static List<Alarm> open(Context c, Store s, List<Alarm> all, java.util.Map<Integer, Store> loaded) {
        long now = System.currentTimeMillis();
        java.util.Map<String, List<Alarm>> fresh = new java.util.HashMap<>();
        List<Alarm> l = new ArrayList<>();
        for (Alarm a : all) if (a.stands(fresh.computeIfAbsent(a.child + "," + a.since(), t -> entered(c, s, a.child, a.since(), loaded)), now, ZoneId.systemDefault())) l.add(a);
        return l;
    }

    private static int id(Alarm a) {
        return 1000 + ((a.title + a.at).hashCode() & 0xFFFFF);
    }

    /** Zeigt nach dem Arbeitsmodus gesammelt, was still blieb und noch offen ist. */
    static void missed(Context c) {
        List<Alarm> missed = kept(c, "missed");
        if (missed.isEmpty() || WorkMode.quiet(c) > 0) return;
        put(c, "missed", new ArrayList<>());
        List<Alarm> open = open(c, null, missed, new java.util.HashMap<>());
        if (open.isEmpty()) return;
        put(c, "gathered", open);
        java.util.Map<String, String> lines = new java.util.LinkedHashMap<>();
        for (Alarm a : open) lines.put(a.title, T.t("{0} Uhr: {1}", Ui.clock(a.at), T.t(a.title)));
        String all = String.join("\n", lines.values());
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        channel(nm);
        nm.notify(MISSED, new Notification.Builder(c, QUIET).setSmallIcon(R.drawable.ic_day).setContentTitle(T.t("Während der Arbeit war dran"))
                .setContentText(all.replace("\n", ", ")).setStyle(new Notification.BigTextStyle().bigText(all)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
    }

    private static void channel(NotificationManager nm) {
        nm.createNotificationChannel(new NotificationChannel(QUIET, T.t("Termine und Medikamente"), NotificationManager.IMPORTANCE_HIGH));
    }

    private static void show(Context c, Alarm a) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        channel(nm);
        NotificationChannel ring = new NotificationChannel(LOUD, T.t("Wecker"), NotificationManager.IMPORTANCE_HIGH);
        ring.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ring.enableVibration(true);
        nm.createNotificationChannel(ring);
        int id = id(a);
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

    /** Ohne Ton und Vibration, denn das Kind schläft oft auf dem Arm. */
    private static void glance(Context c, Alarm a) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel deep = new NotificationChannel(DEEP, T.t("Tiefschlaf"), NotificationManager.IMPORTANCE_DEFAULT);
        deep.setSound(null, null);
        deep.enableVibration(false);
        nm.createNotificationChannel(deep);
        nm.notify(DEEP_ID, new Notification.Builder(c, DEEP).setSmallIcon(R.drawable.ic_day).setContentTitle(a.title).setContentText(a.text)
                .setStyle(new Notification.BigTextStyle().bigText(a.text)).setAutoCancel(true).setTimeoutAfter(20 * SleepMath.MIN).setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        if (!nm.areNotificationsEnabled()) return;
        // Danach geht der Bildschirm so aus, wie es am Handy eingestellt ist.
        PowerManager.WakeLock w = c.getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "zwergentakt:deep");
        w.acquire(5000);
    }

    /** Nach dem Aufwachen ist die Mitteilung überholt. */
    static void awake(Context c) {
        c.getSystemService(NotificationManager.class).cancel(DEEP_ID);
    }

    private static Notification.Action action(Context c, Alarm a, int id, String what, String name) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(what);
        fill(i, a, id);
        return new Notification.Action.Builder(null, name, PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build();
    }

    private static void fill(Intent i, Alarm a, int id) {
        i.putExtra("id", id).putExtra("title", a.title).putExtra("text", a.text).putExtra("loud", a.loud).putExtra("medicine", a.medicine).putExtra("child", a.child).putExtra("open", a.open).putExtra("first", a.first);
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
            later.first = i.getLongExtra("first", 0);
            add(c, later);
        } else if (GIVEN.equals(what) && Quick.medicine(s, medicine) != null) {
            s.save();
            Sync.run(c, null);
        }
        schedule(c, s);
    }
}
