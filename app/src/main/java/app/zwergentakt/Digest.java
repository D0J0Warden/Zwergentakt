package app.zwergentakt;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fasst Einträge in kurzen Sätzen zusammen: für die Übergabe zwischen den Eltern und den Rückblick am Sonntag. */
final class Digest {
    /** Der Rückblick kommt sonntags um diese Uhrzeit. */
    static final int HOUR = 18;

    private Digest() {}

    private static String clock(long t, ZoneId z) {
        return Instant.ofEpochMilli(t).atZone(z).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }

    private static String span(long ms) {
        long m = ms / SleepMath.MIN;
        return m < 60 ? T.t("{0} Min", m) : String.format(T.locale(), T.t("%d:%02d Std"), m / 60, m % 60);
    }

    /** Was in dieser Zeit passiert ist. Beide Listen nach Zeit sortiert. */
    static List<String> handover(List<SleepMath.Sleep> sleeps, List<Event> events, ZoneId z) {
        List<String> out = new ArrayList<>();
        List<String> naps = new ArrayList<>();
        for (SleepMath.Sleep s : sleeps) naps.add(s.end == 0 ? T.t("schläft seit {0}", clock(s.start, z)) : T.t("{0} bis {1}", clock(s.start, z), clock(s.end, z)));
        if (!naps.isEmpty()) out.add(T.t("Schlaf: {0}", String.join(", ", naps)));
        int bottles = 0, nursed = 0, diapers = 0;
        double ml = 0;
        Event lastBottle = null, lastNursed = null, lastDiaper = null;
        List<String> other = new ArrayList<>();
        for (Event e : events) {
            if (Done.untimed(e)) continue;
            if (e.type == Event.BOTTLE) {
                bottles++;
                ml += e.value;
                lastBottle = e;
            } else if (e.type == Event.NURSING) {
                nursed++;
                lastNursed = e;
            } else if (e.type == Event.DIAPER) {
                diapers++;
                lastDiaper = e;
            } else other.add(clock(e.at, z) + " " + (Tile.is(e) || Done.is(e) ? e.name() : T.t(Event.NAMES[e.type])) + (e.detail().isEmpty() ? "" : ": " + e.detail()));
        }
        if (bottles > 0) out.add(T.t("{0}, zuletzt um {1}", Event.bottles(bottles, ml), clock(lastBottle.at, z)));
        if (nursed > 0) out.add(T.t("{0} Mal gestillt, zuletzt um {1}{2}", nursed, clock(lastNursed.at, z), lastNursed.text.isEmpty() ? "" : " " + T.list(lastNursed.text)));
        if (diapers > 0) out.add(T.t("{0}, zuletzt um {1}{2}", diapers == 1 ? T.t("1 Windel") : T.t("{0} Windeln", diapers), clock(lastDiaper.at, z), lastDiaper.text.isEmpty() ? "" : " " + T.list(lastDiaper.text)));
        out.addAll(other);
        return out;
    }

    /** Nächster Sonntagabend nach t. */
    static long next(long t, ZoneId z) {
        ZonedDateTime n = Instant.ofEpochMilli(t).atZone(z);
        ZonedDateTime d = n.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(HOUR, 0).atZone(z);
        if (d.toInstant().toEpochMilli() <= t) d = d.plusWeeks(1);
        return d.toInstant().toEpochMilli();
    }

    /** Anstieg oder Rückgang in Worten, leer bei kleinen Unterschieden. */
    private static String change(long now, long before) {
        long d = now - before;
        if (Math.abs(d) < 15 * SleepMath.MIN) return T.t(", ungefähr wie in der Woche davor");
        return d > 0 ? T.t(", {0} mehr als in der Woche davor", span(d)) : T.t(", {0} weniger als in der Woche davor", span(-d));
    }

    /** Die sieben Tage bis einschließlich last. */
    static List<String> week(List<SleepMath.Sleep> sleeps, List<Event> events, List<Stock> stock, SleepMath.Settings s, LocalDate last, long now, ZoneId z) {
        List<String> out = new ArrayList<>();
        Stats.Average a = Stats.average(Stats.days(sleeps, s, now, z, last, 7), z), b = Stats.average(Stats.days(sleeps, s, now, z, last.minusDays(7), 7), z);
        if (a != null) {
            out.add(T.t("Schlaf: {0} am Tag{1}.", span(a.total), b == null ? "" : change(a.total, b.total)));
            out.add(T.t("Längster Schlaf am Stück: im Schnitt {0}{1}.", span(a.longest), b == null ? "" : change(a.longest, b.longest)));
            out.add(String.format(T.locale(), T.t("Nachts im Schnitt %.1f Mal wach, am Tag %.1f Schläfchen."), a.wakings, a.napCount));
        }
        long from = last.minusDays(6).atStartOfDay(z).toInstant().toEpochMilli(), to = last.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli();
        int[] n = new int[Event.NAMES.length];
        double ml = 0;
        List<String> moments = new ArrayList<>(), teeth = new ArrayList<>(), foods = new ArrayList<>();
        java.util.Set<String> known = new java.util.HashSet<>();
        for (Event e : Edition.visible(events)) {
            if (e.type == Event.FOOD && e.at < to) {
                for (String p : e.text.split("[,\\n]")) {
                    String f = p.trim();
                    if (!f.isEmpty() && known.add(f.toLowerCase(Locale.GERMAN)) && e.at >= from) foods.add(f);
                }
            }
            if (e.at < from || e.at >= to) continue;
            n[e.type]++;
            if (e.type == Event.BOTTLE) ml += e.value;
            if (e.type == Event.MILESTONE) moments.add(e.text);
            if (e.type == Event.TOOTH) teeth.add(Teeth.name(e.text));
        }
        if (n[Event.BOTTLE] > 0) out.add(ml == 0 ? T.t("Getrunken: {0} Mal.", n[Event.BOTTLE]) : T.t("Flasche: {0} Mal, zusammen {1} ml.", n[Event.BOTTLE], Event.number(ml)));
        if (n[Event.NURSING] > 0) out.add(T.t("Gestillt: {0} Mal.", n[Event.NURSING]));
        if (n[Event.DIAPER] > 0) out.add(T.t("Windeln: {0}.", n[Event.DIAPER]));
        double pumped = 0;
        for (Stock x : stock) if (x.kind == Stock.MILK && x.at >= from && x.at < to) pumped += x.amount;
        if (pumped > 0) out.add(T.t("Abgepumpt: {0} ml.", Event.number(pumped)));
        if (!foods.isEmpty()) out.add(T.t("Neu probiert: {0}.", String.join(", ", foods)));
        if (!teeth.isEmpty()) out.add((teeth.size() == 1 ? T.t("Neuer Zahn: ") : T.t("Neue Zähne: ")) + String.join("; ", teeth) + ".");
        if (!moments.isEmpty()) out.add(T.t("Meilensteine: {0}.", String.join("; ", moments)));
        return out;
    }
}
