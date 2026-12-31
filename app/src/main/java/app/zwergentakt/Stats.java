package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Tageswerte und Durchschnitte. Eine Nacht zählt immer zu dem Abend, an dem sie begann. */
final class Stats {
    static final class Day {
        final LocalDate date;
        long night, naps, longest;
        /** Geschätzter Tiefschlaf nach Phases. */
        long deep;
        int napCount, nightParts;
        long bed, morning;

        Day(LocalDate date) {
            this.date = date;
        }

        /** Nur Tage mit eingetragener Nacht taugen für Durchschnitte. */
        boolean complete;
    }

    static final class Average {
        int days;
        /** Millisekunden. */
        long total, night, naps, longest, deep;
        double napCount, wakings;
        /** Minuten seit Mitternacht. */
        int bed, morning;
    }

    private Stats() {}

    static LocalDate dayOf(long start, SleepMath.Settings s, ZoneId z) {
        LocalDate d = Instant.ofEpochMilli(start).atZone(z).toLocalDate();
        return SleepMath.minuteOfDay(start, z) < SleepMath.nightEnd(s) ? d.minusDays(1) : d;
    }

    /** Der Tag, der gerade läuft: Er endet nicht um Mitternacht, sondern erst mit der Nacht. */
    static LocalDate today(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        SleepMath.mark(sleeps, s, now, z);
        for (SleepMath.Sleep x : sleeps) {
            if (x.end == 0 && now - x.start < SleepMath.DAY && SleepMath.isNight(x, s, z)) return dayOf(x.start, s, z);
        }
        return dayOf(now, s, z);
    }

    /** count Tage bis einschließlich last, auch leere. */
    static List<Day> days(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z, LocalDate last, int count) {
        SleepMath.mark(sleeps, s, now, z);
        List<Day> days = new ArrayList<>();
        for (int i = count - 1; i >= 0; i--) days.add(new Day(last.minusDays(i)));
        LocalDate first = days.get(0).date, today = dayOf(now, s, z);
        // Tragen zwei Handys denselben Schlaf ein, zählt die gemeinsame Zeit einmal.
        long done = 0;
        for (SleepMath.Sleep x : SleepMath.counted(sleeps)) {
            long end = x.end == 0 ? now : x.end, from = Math.max(x.start, done), len = end - from;
            boolean fresh = x.start >= done;
            done = Math.max(done, end);
            long i = dayOf(x.start, s, z).toEpochDay() - first.toEpochDay();
            if (i < 0 || i >= count || !fresh && len <= 0) continue;
            Day d = days.get((int) i);
            boolean night = SleepMath.isNight(x, s, z);
            d.deep += new Phases(SleepMath.age(s, x.start, z), night, s).deepIn(len);
            if (night) {
                if (d.nightParts == 0) d.bed = x.start;
                if (fresh || d.nightParts == 0) d.nightParts++;
                d.night += len;
                d.longest = Math.max(d.longest, end - x.start);
                d.morning = end;
                d.complete = d.date.isBefore(today) && x.end != 0;
            } else {
                d.naps += len;
                if (fresh) d.napCount++;
            }
        }
        return days;
    }

    /** null, wenn kein vollständiger Tag dabei ist. */
    static Average average(List<Day> days, ZoneId z) {
        Average a = new Average();
        long bed = 0, morning = 0;
        for (Day d : days) {
            if (!d.complete) continue;
            a.days++;
            a.night += d.night;
            a.naps += d.naps;
            a.deep += d.deep;
            a.longest += d.longest;
            a.napCount += d.napCount;
            a.wakings += d.nightParts - 1;
            // Ab Mittag gezählt, damit 23:50 und 0:10 im Mittel Mitternacht ergeben.
            bed += (SleepMath.minuteOfDay(d.bed, z) + 720) % 1440;
            morning += (SleepMath.minuteOfDay(d.morning, z) + 720) % 1440;
        }
        if (a.days == 0) return null;
        a.night /= a.days;
        a.naps /= a.days;
        a.deep /= a.days;
        a.total = a.night + a.naps;
        a.longest /= a.days;
        a.napCount /= a.days;
        a.wakings /= a.days;
        a.bed = (int) (bed / a.days + 720) % 1440;
        a.morning = (int) (morning / a.days + 720) % 1440;
        return a;
    }

    /** Uhrzeiten eines Eintrags am Tag day; frühe Stunden gehören zur Nacht und damit zum Folgetag. */
    static long[] span(LocalDate day, int from, int to, SleepMath.Settings s, ZoneId z) {
        LocalDate d = from < SleepMath.nightEnd(s) ? day.plusDays(1) : day;
        return new long[] {SleepMath.at(d, from, z), SleepMath.at(to <= from ? d.plusDays(1) : d, to, z)};
    }

    /** Derselbe Schlaf, um Tage verschoben, mit gleichen Uhrzeiten auch über die Zeitumstellung. */
    static SleepMath.Sleep moved(SleepMath.Sleep x, long days, ZoneId z) {
        return new SleepMath.Sleep(move(x.start, days, z), move(x.end, days, z));
    }

    private static long move(long t, long days, ZoneId z) {
        LocalDateTime l = Instant.ofEpochMilli(t).atZone(z).toLocalDateTime().plusDays(days);
        return l.atZone(z).toInstant().toEpochMilli();
    }
}
