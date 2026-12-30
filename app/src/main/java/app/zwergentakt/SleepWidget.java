package app.zwergentakt;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Widget für den Startbildschirm: Stand ablesen und Einschlafen oder Aufwachen antippen. */
public class SleepWidget extends AppWidgetProvider {
    private static final String TOGGLE = "app.zwergentakt.TOGGLE", LOG = "app.zwergentakt.LOG.";
    /** Taste an der Anzeige des laufenden Schlafs, mit dem Kind als „child“. */
    static final String WAKE = "app.zwergentakt.WAKE", SLEEP = "app.zwergentakt.SLEEP";

    /** Wechselt zwischen schläft und wach. Liefert eine kurze Meldung. */
    static String toggle(Context c) {
        return toggle(c, new Store(c), 0);
    }

    /** ago = so viele Millisekunden früher eintragen. */
    private static String toggle(Context c, Store s, long ago) {
        long now = System.currentTimeMillis();
        String message;
        if (s.asleep()) {
            SleepMath.Sleep last = s.last();
            if (now - last.start > SleepMath.DAY) return T.t("Der Schlaf läuft seit über 24 Stunden. Bitte in der App ändern.");
            long end = Math.max(now - ago, last.start + 1);
            boolean gone = SleepMath.tooShort(last.start, end);
            if (gone) s.sleeps.remove(last);
            else last.end = end;
            Sounds.woke();
            message = gone ? T.t("Schlaf unter 5 Minuten zählt nicht und wird nicht gespeichert.") : T.t("Aufgewacht um {0}", Ui.clock(end));
        } else {
            SleepMath.Sleep last = s.last();
            long from = last == null ? now - ago : Math.min(now, Math.max(now - ago, last.end + SleepMath.MIN));
            String problem = s.check(null, from, 0);
            if (problem != null) return problem;
            s.sleeps.add(Quick.sleep(from));
            message = T.t("Eingeschlafen um {0}", Ui.clock(from));
        }
        s.save();
        ReminderReceiver.schedule(c, s);
        update(c);
        Sync.run(c, null);
        return message;
    }

    /** Trägt eine Mahlzeit oder Windel ein, what ist ein Schlüssel aus NightForm. Liefert eine kurze Meldung. */
    static String log(Context c, String what) {
        Store s = new Store(c);
        Event e;
        switch (what) {
            case NightForm.BOTTLE:
                e = s.simple ? Quick.plain(s, Event.BOTTLE) : Quick.bottle(s);
                break;
            case NightForm.NURSING:
                e = Quick.plain(s, Event.NURSING);
                break;
            case NightForm.FOOD:
                e = Quick.plain(s, Event.FOOD);
                break;
            case NightForm.DIAPER:
                e = Quick.plain(s, Event.DIAPER);
                break;
            default:
                e = Quick.diaper(s, what.equals(NightForm.FULL));
        }
        if (e == null) return T.t("Trage die erste Flasche bitte in der App ein, danach reicht ein Tipp.");
        s.save();
        Sync.run(c, null);
        return T.t("{0} eingetragen", e.name() + (e.detail().isEmpty() ? "" : " " + e.detail()));
    }

    /** Zeigt immer das gewählte Kind. */
    static void update(Context c) {
        update(c, new Store(c));
    }

    private static void update(Context c, Store s) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, SleepWidget.class));
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        SleepMath.Sleep last = s.last();
        SleepMath.Forecast f = s.forecast();
        // Nur Uhrzeiten, keine Dauer: Die Anzeige bleibt so auch ohne Aktualisierung richtig.
        v.setTextViewText(R.id.state, last == null ? "Zwergentakt"
                : last.end == 0 ? T.t("Schläft seit {0}", Ui.clock(last.start)) : T.t("Wach seit {0}", Ui.clock(last.end)));
        String next = "";
        if (s.hasBirthDay && !s.asleep() && !f.plan.isEmpty()) {
            SleepMath.Step p = f.plan.get(0);
            next = T.t("Müde etwa {0} bis {1}", Ui.clock(p.from), Ui.clock(p.to));
        }
        if (s.hasBirthDay && f.wakeAt > 0) next = T.t("Wach gegen {0}", Ui.clock(f.wakeAt));
        if (Children.several(c)) next = Children.name(c, s.id) + (next.isEmpty() ? "" : ", " + next);
        v.setTextViewText(R.id.next, next);
        v.setTextViewText(R.id.bottle, T.t("Flasche"));
        v.setTextViewText(R.id.wet, T.t("Windel nass"));
        v.setTextViewText(R.id.full, T.t("Windel voll"));
        v.setTextViewText(R.id.button, s.asleep() ? T.t("Aufgewacht") : T.t("Eingeschlafen"));
        v.setOnClickPendingIntent(R.id.button, PendingIntent.getBroadcast(c, 2,
                new Intent(c, SleepWidget.class).setAction(TOGGLE), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 3,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        int[] button = {R.id.bottle, R.id.wet, R.id.full};
        String[] what = {"bottle", "wet", "full"};
        for (int i = 0; i < button.length; i++) {
            v.setOnClickPendingIntent(button[i], PendingIntent.getBroadcast(c, 20 + i,
                    new Intent(c, SleepWidget.class).setAction(LOG + what[i]), PendingIntent.FLAG_IMMUTABLE));
        }
        for (int id : ids) {
            // Die zweite Reihe erscheint, sobald das Widget hoch genug gezogen ist.
            v.setViewVisibility(R.id.quick, m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) >= 160
                    ? android.view.View.VISIBLE : android.view.View.GONE);
            m.updateAppWidget(id, v);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle options) {
        update(c);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String action = i.getAction();
        if (TOGGLE.equals(action)) toggle(c);
        else if (WAKE.equals(action) || SLEEP.equals(action)) {
            int child = i.getIntExtra("child", 0);
            for (int id : Children.ids(c)) {
                Store s = id == child ? new Store(c, id) : null;
                // Inzwischen kann es schon anderswo eingetragen sein.
                if (s != null && s.asleep() == WAKE.equals(action)) android.widget.Toast.makeText(c, toggle(c, s, i.getLongExtra("ago", 0)), android.widget.Toast.LENGTH_SHORT).show();
                else if (s != null) SleepNote.update(c, s);
            }
        }
        else if (action != null && action.startsWith(LOG)) android.widget.Toast.makeText(c, log(c, action.substring(LOG.length())), android.widget.Toast.LENGTH_SHORT).show();
    }
}
