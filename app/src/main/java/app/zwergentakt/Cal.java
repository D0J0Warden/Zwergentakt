package app.zwergentakt;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.provider.CalendarContract;
import android.widget.ImageView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Übernimmt einen Termin in den Kalender des Handys. Die App öffnet dafür nur dessen Formular mit den Angaben, gespeichert wird dort.
 * Ein Recht auf den Kalender braucht sie nicht, und lesen kann sie ihn auch nicht.
 */
final class Cal {
    static final String NAME = "In den Handykalender übernehmen";
    /** Wiederholungen aus Alarm.REPEATS in der Schreibweise von RFC 5545. */
    private static final String[] RULES = {"", "FREQ=DAILY", "FREQ=WEEKLY", "FREQ=MONTHLY", "FREQ=WEEKLY;INTERVAL=2", "FREQ=YEARLY"};

    private Cal() {}

    static boolean here(MainActivity a) {
        return !Switches.off(a, Switches.CALENDAR);
    }

    static ImageView icon(MainActivity a, Runnable action) {
        return Ui.icon(a, R.drawable.ic_calendar, NAME, action);
    }

    static String rule(int repeat) {
        return repeat > 0 && repeat < RULES.length ? RULES[repeat] : "";
    }

    /** Ein Termin mit seiner Dauer, at = welches Mal. Ohne Ende gilt eine Stunde. */
    static void add(MainActivity a, String title, String child, Appointment t, long at) {
        String name = child.isEmpty() ? title : title + " (" + child + ")";
        if (t.whole) add(a, title, child, at, 0, t.span / 1440 + 1, "", t.note, t.repeat);
        else open(a, name, at, t.span == 0 ? at + 60 * SleepMath.MIN : Dates.end(t, at, a.zone), false, "", t.note, rule(t.repeat));
    }

    /** minutes = 0 heißt den ganzen Tag, dann zählt days. */
    static void add(MainActivity a, String title, String child, long at, int minutes, int days, String place, String note, int repeat) {
        String name = child.isEmpty() ? title : title + " (" + child + ")";
        long from = at, to = at + minutes * SleepMath.MIN;
        if (minutes == 0) {
            // Ganztägiges erwartet der Kalender in UTC.
            LocalDate d = Instant.ofEpochMilli(at).atZone(a.zone).toLocalDate();
            from = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
            to = d.plusDays(Math.max(1, days)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        }
        open(a, name, from, to, minutes == 0, place, note, rule(repeat));
    }

    private static void open(MainActivity a, String title, long from, long to, boolean all, String place, String note, String rule) {
        Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, from).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, to)
                .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, all).putExtra(CalendarContract.Events.TITLE, title).putExtra(CalendarContract.Events.EVENT_LOCATION, place).putExtra(CalendarContract.Events.DESCRIPTION, note);
        if (!rule.isEmpty()) i.putExtra(CalendarContract.Events.RRULE, rule);
        try {
            a.startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            a.toast(T.t("Auf diesem Handy ist keine Kalender-App eingerichtet."));
        }
    }
}
