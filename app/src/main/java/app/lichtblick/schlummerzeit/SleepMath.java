package app.lichtblick.schlummerzeit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Berechnet das nächste Schlaffenster. Ohne Android-Klassen, damit es sich auf dem PC testen lässt.
 *
 * Grundlage sind Wachfenster nach Alter (Cleveland Clinic, bis 12 Monate; ältere Kinder sind
 * eine vorsichtige Fortschreibung). Eigene Aufzeichnungen verschieben den Wert innerhalb der Spanne.
 */
final class SleepMath {
    static final long MIN = 60_000L;
    static final long DAY = 24 * 60 * MIN;
    static final long NO_DAY = Long.MIN_VALUE;
    /** Mehr als drei Wochen vor dem Termin, also vor der 37. Woche geboren. */
    private static final int EARLY = 21;
    /** So viele Minuten darf die gewünschte Schlafenszeit die Berechnung höchstens verschieben. */
    static final int PULL = 20;

    /** Ein Schlaf; end == 0 bedeutet: schläft noch. */
    static final class Sleep extends Item {
        long start, end;
        /** Stimmung nach dem Aufwachen, 1 bis 4 nach Mood, 0 = nicht eingetragen. */
        int mood;
        /** Was beim Einschlafen in der App spielte, sonst leer. */
        String sound = "";

        Sleep(long start, long end) {
            this.start = start;
            this.end = end;
        }
    }

    static final class Settings {
        /** Tag der Geburt als epochDay. */
        long birthDay;
        /** Errechneter Entbindungstermin als epochDay, NO_DAY = nicht eingetragen. */
        long dueDay = NO_DAY;
        /** Minuten seit Mitternacht. */
        int bed = 19 * 60 + 30, morning = 6 * 60 + 30;
        /** bed ist eine gewünschte Schlafenszeit, sonst nur eine Orientierung, ab wann es Nacht ist. */
        boolean wish = true;
        /** Ungefährer Nachtschlaf insgesamt in Minuten, 0 = nicht angegeben. */
        int night;
        /** Krankheitszeiten {von, bis}, bis == 0 bedeutet: dauert an. */
        final List<long[]> sick = new ArrayList<>();

        /** So viele Minuten sind die Zeiten gerade gegenüber den gewohnten verschoben. */
        int moved;

        /** Dieselben Angaben mit verschobener Bett- und Aufstehzeit. */
        Settings shifted(int minutes) {
            Settings s = new Settings();
            s.birthDay = birthDay;
            s.dueDay = dueDay;
            s.wish = wish;
            s.night = night;
            s.bed = Math.max(960, Math.min(1439, bed + minutes));
            s.morning = Math.max(180, Math.min(720, morning + minutes));
            s.sick.addAll(sick);
            s.moved = minutes;
            return s;
        }

        boolean sickAt(long t) {
            for (long[] p : sick) if (t >= p[0] && (p[1] == 0 || t < p[1])) return true;
            return false;
        }
    }

    static final class Step {
        final long from, to;
        final boolean night;
        /** Voraussichtliches Aufwachen. */
        final long wake;
        /** Wahrscheinlichstes Einschlafen. */
        final long at;
        /** So lange ist das Baby dann wach. */
        final long awake;

        Step(long awake, long at, long from, long to, long wake, boolean night) {
            this.awake = awake;
            this.at = at;
            this.from = from;
            this.to = to;
            this.wake = wake;
            this.night = night;
        }
    }

    static final class Forecast {
        /** Wachfenster in Minuten: Altersspanne und aktueller Wert. */
        int min, max, typical;
        /** Anzahl eigener Wachzeiten, die eingeflossen sind (0 = nur Altersrichtwert). */
        int samples;
        /** Nachts aufgewacht: kein Schlaffenster, einfach weiterschlafen. */
        boolean nightWaking;
        /** Gerade krank: Wachzeiten sind verkürzt. */
        boolean sick;
        /** Schläft gerade: voraussichtliches Aufwachen, morgens oder nach dem Schläfchen, sonst 0. */
        long wakeAt;
        /** Übliche Abweichung davon in beide Richtungen. */
        long wakeSpread;
        /** Anzahl eigener Schlafzeiten hinter wakeAt, 0 = Richtwert. */
        int wakeSamples;
        /** Spätestens dann wecken, damit die Bettzeit nicht leidet; 0 = nicht nötig oder in diesem Alter nicht sinnvoll. */
        long wakeBy;
        /** Nächste Schlafzeiten, die erste ist das aktuelle Fenster. Leer ohne Aufzeichnung. */
        final List<Step> plan = new ArrayList<>();
    }

    private SleepMath() {}

    static double months(long birthDay, long now, ZoneId z) {
        long today = Instant.ofEpochMilli(now).atZone(z).toLocalDate().toEpochDay();
        return Math.max(0, (today - birthDay) / 30.4375);
    }

    /** null, wenn der errechnete Termin zum Geburtstag passen kann, sonst der Grund. */
    static String checkDue(long birthDay, long dueDay) {
        if (dueDay == NO_DAY || dueDay - birthDay <= 126 && birthDay - dueDay <= 28) return null;
        return T.t("Geburtstag und errechneter Termin passen nicht zusammen.");
    }

    static boolean early(Settings s) {
        return s.dueDay != NO_DAY && s.dueDay - s.birthDay > EARLY;
    }

    /**
     * Alter in Monaten für Schlaf und Entwicklung: bei Frühgeborenen bis zum zweiten Geburtstag ab dem errechneten Termin.
     * Danach und bei Reifgeborenen zählt der Geburtstag.
     */
    static double age(Settings s, long now, ZoneId z) {
        double born = months(s.birthDay, now, z);
        return early(s) && born < 24 ? months(s.dueDay, now, z) : born;
    }

    /** Wachfenster in Minuten {min, max}. */
    static int[] range(double months) {
        if (months < 1) return new int[] {30, 60};
        if (months < 3) return new int[] {60, 120};
        if (months < 5) return new int[] {75, 150};
        if (months < 7) return new int[] {120, 240};
        if (months < 10) return new int[] {150, 270};
        if (months < 12) return new int[] {180, 360};
        if (months < 24) return new int[] {240, 360};
        return new int[] {300, 420};
    }

    private static final double[][] MIDDLE = {
            {0.5, 45}, {2, 90}, {4, 113}, {6, 180}, {8.5, 210}, {11, 270}, {18, 300}, {30, 360}};

    /** Mittleres Wachfenster, zwischen den Altersstufen fließend statt sprunghaft. */
    static int typicalWake(double months) {
        double v = MIDDLE[MIDDLE.length - 1][1];
        if (months <= MIDDLE[0][0]) v = MIDDLE[0][1];
        else for (int i = 1; i < MIDDLE.length; i++) {
            if (months <= MIDDLE[i][0]) {
                double[] a = MIDDLE[i - 1], b = MIDDLE[i];
                v = a[1] + (b[1] - a[1]) * (months - a[0]) / (b[0] - a[0]);
                break;
            }
        }
        int[] r = range(months);
        return (int) Math.round(clamp(v, r[0], r[1]));
    }

    /** Empfohlener Schlaf in 24 Stunden {min, max} in Stunden. */
    static int[] dailySleep(double months) {
        if (months < 4) return new int[] {11, 17};
        if (months < 12) return new int[] {12, 16};
        if (months < 36) return new int[] {11, 14};
        return new int[] {10, 13};
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static int minuteOfDay(long t, ZoneId z) {
        LocalTime l = Instant.ofEpochMilli(t).atZone(z).toLocalTime();
        return l.getHour() * 60 + l.getMinute();
    }

    static int nightEnd(Settings s) {
        return Math.max(0, s.morning - 60);
    }

    /** Nachtschlaf: Beginn ab einer Stunde vor der Bettzeit bis kurz vor dem Aufstehen. */
    static boolean isNight(long start, Settings s, ZoneId z) {
        int m = minuteOfDay(start, z);
        return m >= s.bed - 60 || m < nightEnd(s);
    }

    static long at(LocalDate day, int minutes, ZoneId z) {
        return LocalDateTime.of(day, LocalTime.of(minutes / 60, minutes % 60)).atZone(z).toInstant().toEpochMilli();
    }

    static double median(List<Double> v) {
        Collections.sort(v);
        int n = v.size();
        return n % 2 == 1 ? v.get(n / 2) : (v.get(n / 2 - 1) + v.get(n / 2)) / 2;
    }

    /** Eigene Wachzeiten in Minuten: alle, und getrennt nach morgens, tagsüber und vor der Nacht. */
    static final class Wakes {
        final List<Double> all = new ArrayList<>();
        final List<List<Double>> slot = new ArrayList<>();
    }

    static final int DAYS_USED = 14;
    private static final double SICK_FACTOR = 0.85;

    static Wakes wakes(List<Sleep> sleeps, Settings s, long now, ZoneId z, int[] r) {
        Wakes w = new Wakes();
        for (int i = 0; i < 3; i++) w.slot.add(new ArrayList<>());
        for (int i = 0; i + 1 < sleeps.size(); i++) {
            Sleep a = sleeps.get(i), b = sleeps.get(i + 1);
            if (a.start < now - DAYS_USED * DAY || a.end == 0 || minuteOfDay(a.end, z) < nightEnd(s)) continue;
            // Kranke Tage sind nicht typisch und sollen die gelernte Wachzeit nicht verschieben.
            if (s.sickAt(a.end)) continue;
            double gap = (b.start - a.end) / (double) MIN;
            // Vergessene Einträge erzeugen Lücken, die kein echtes Wachfenster sind.
            if (gap < r[0] * 0.5 || gap > r[1] * 1.4) continue;
            boolean fromNight = isNight(a.start, s, z), toNight = isNight(b.start, s, z);
            if (fromNight && toNight) continue;
            w.all.add(gap);
            w.slot.get(fromNight ? 0 : toNight ? 2 : 1).add(gap);
        }
        return w;
    }

    /** Mischt den Ausgangswert mit den eigenen Werten; ab full Werten zählen diese zu 70 Prozent. */
    private static double blend(double base, List<Double> own, int full) {
        double weight = 0.7 * Math.min(1, own.size() / (double) full);
        return base * (1 - weight) + median(new ArrayList<>(own)) * weight;
    }

    /** Ein geschätzter Wert mit üblicher Abweichung, beides in Minuten. */
    private static final class Guess {
        final double value, spread;
        final int samples;

        Guess(double value, double spread, int samples) {
            this.value = value;
            this.spread = clamp(spread, 10, 30);
            this.samples = samples;
        }
    }

    /** Mittlere Abweichung vom mittleren Wert, unempfindlich gegen einzelne Ausreißer. */
    private static double spread(List<Double> own) {
        double m = median(new ArrayList<>(own));
        List<Double> d = new ArrayList<>();
        for (double v : own) d.add(Math.abs(v - m));
        return median(d);
    }

    /** Dauer eines Schläfchens, das um diese Zeit beginnt: am liebsten aus Schläfchen zur gleichen Tageszeit. */
    private static Guess nap(List<Sleep> sleeps, Settings s, long start, long now, ZoneId z, double months) {
        List<Double> all = new ArrayList<>(), same = new ArrayList<>();
        int at = minuteOfDay(start, z);
        for (Sleep x : sleeps) {
            double len = (x.end - x.start) / (double) MIN;
            if (x.end == 0 || x.start < now - DAYS_USED * DAY || isNight(x.start, s, z) || len < 15 || len > 240) continue;
            all.add(len);
            if (Math.abs(minuteOfDay(x.start, z) - at) <= 90) same.add(len);
        }
        List<Double> own = same.size() >= 4 ? same : all;
        if (own.size() < 4) return new Guess(months < 5 ? 60 : months < 12 ? 75 : 100, 20, 0);
        return new Guess(median(new ArrayList<>(own)), spread(own), own.size());
    }

    /** Aufstehzeit in Minuten seit Mitternacht: die eingestellte, angepasst an die letzten Morgen. */
    private static Guess morning(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        List<Double> own = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS_USED)) {
            if (!d.complete || s.sickAt(d.bed)) continue;
            int m = minuteOfDay(d.morning, z);
            // Alles davor war ein nächtliches Aufwachen ohne eingetragenen weiteren Schlaf.
            if (m >= nightEnd(s) - 60 && m <= s.morning + 180) own.add((double) m + s.moved);
        }
        if (own.size() < 4) return new Guess(s.morning, 20, 0);
        return new Guess(blend(s.morning, own, 7), spread(own), own.size());
    }

    /** Übliches Einschlafen am Abend aus den letzten Nächten, ohne genug Nächte die Orientierung aus dem Profil. */
    private static int usualBed(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        List<Double> own = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS_USED)) {
            if (d.complete && !s.sickAt(d.bed)) own.add((minuteOfDay(d.bed, z) + 720.0) % 1440);
        }
        return own.size() < 4 ? s.bed : (int) Math.min(1439, 720 + median(own) + s.moved);
    }

    /** Der Morgen nach einem Nachtschlaf, der um start beginnt. */
    private static long morningAfter(long start, double minutes, Settings s, ZoneId z) {
        LocalDate d = Instant.ofEpochMilli(start).atZone(z).toLocalDate();
        // Auch eine weit vorgezogene Bettzeit endet erst am nächsten Morgen.
        if (minuteOfDay(start, z) >= 12 * 60) d = d.plusDays(1);
        return at(d, (int) Math.round(minutes), z);
    }

    /**
     * Aufwachen am Morgen. Ist der Nachtschlaf angegeben, zählt er zur Hälfte, die übliche Uhrzeit zur anderen.
     * @param done in dieser Nacht schon geschlafene Minuten
     */
    private static long nightWake(long start, double done, double minutes, Settings s, ZoneId z) {
        long clock = morningAfter(start, minutes, s, z);
        if (s.night == 0) return clock;
        double own = start + Math.max(0, s.night - done) * MIN;
        return Math.max(start + 30 * MIN, (long) clamp((clock + own) / 2, clock - 120 * MIN, clock + 120 * MIN));
    }

    /** Minuten Nachtschlaf vor dem letzten Eintrag in derselben Nacht. */
    private static double sleptTonight(List<Sleep> sleeps, Sleep last, Settings s, ZoneId z) {
        LocalDate day = Stats.dayOf(last.start, s, z);
        double sum = 0;
        for (Sleep x : sleeps) {
            if (x != last && x.end != 0 && x.end <= last.start && isNight(x.start, s, z) && Stats.dayOf(x.start, s, z).equals(day)) sum += (x.end - x.start) / (double) MIN;
        }
        return sum;
    }

    /** @param sleeps nach Beginn sortiert, ohne Überschneidungen */
    static Forecast forecast(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        return forecast(sleeps, sleeps.isEmpty() ? null : sleeps.get(sleeps.size() - 1), s, now, now, z, false);
    }

    /** Ein ganzer kommender Tag ab dem üblichen Aufwachen, gerechnet für ein gesundes Kind. */
    static Forecast day(List<Sleep> sleeps, Settings s, LocalDate day, long today, ZoneId z) {
        long woke = nightWake(at(day.minusDays(1), usualBed(sleeps, s, today, z), z), 0, morning(sleeps, s, today, z).value, s, z);
        Forecast f = forecast(sleeps, new Sleep(at(day.minusDays(1), s.bed, z), woke), s, woke, today, z, true);
        f.wakeAt = woke;
        return f;
    }

    /** @param today bis hierhin gibt es Einträge, aus denen gelernt wird; now ist der Zeitpunkt der Vorhersage */
    private static Forecast forecast(List<Sleep> sleeps, Sleep last, Settings s, long now, long today, ZoneId z, boolean ahead) {
        double months = age(s, now, z);
        int[] r = range(months);
        Forecast f = new Forecast();
        f.min = r[0];
        f.max = r[1];

        Wakes w = wakes(sleeps, s, today, z, r);
        double base = typicalWake(months);
        if (w.all.size() >= 4) {
            f.samples = w.all.size();
            base = blend(base, w.all, 12);
        }
        f.typical = (int) Math.round(clamp(base, r[0], r[1]));
        // Morgens werden Babys oft schneller müde als vor der Bettzeit, daher je Tageszeit ein eigener Wert.
        double[] slot = new double[3];
        for (int i = 0; i < 3; i++) {
            slot[i] = clamp(w.slot.get(i).size() >= 3 ? blend(base, w.slot.get(i), 7) : base, r[0], r[1]);
        }
        f.sick = !ahead && s.sickAt(now);
        if (f.sick) {
            // Vorsichtige Annahme: Kranke Kinder werden früher müde. Ein belegter Wert dafür fehlt.
            for (int i = 0; i < 3; i++) slot[i] = Math.max(r[0], slot[i] * SICK_FACTOR);
            f.typical = (int) Math.round(Math.max(r[0], f.typical * SICK_FACTOR));
        }
        if (last == null) return f;
        long wokeAt;
        double tired = 1;
        Guess morning = morning(sleeps, s, today, z);
        boolean first = isNight(last.start, s, z);
        double wake = slot[first ? 0 : 1];
        if (last.end == 0) {
            Guess g = first ? morning : nap(sleeps, s, last.start, now, z, months);
            f.wakeAt = first ? nightWake(last.start, sleptTonight(sleeps, last, s, z), g.value, s, z) : last.start + (long) (g.value * MIN);
            f.wakeSpread = Math.round(g.spread * MIN);
            f.wakeSamples = g.samples;
            // Neugeborene haben noch keinen Rhythmus, und Kranke brauchen ihren Schlaf.
            if (s.wish && !first && months >= 4 && !f.sick) {
                long by = at(Instant.ofEpochMilli(last.start).atZone(z).toLocalDate(), s.bed + 15, z) - (long) (slot[2] * MIN);
                f.wakeBy = Math.max(by, last.start + 30 * MIN);
            }
            wokeAt = f.wakeAt;
            wokeAt = Math.max(wokeAt, now);
        } else {
            wokeAt = last.end;
            // Zu alte Einträge sagen nichts mehr über jetzt aus.
            if (now - wokeAt > 16 * 60 * MIN) return f;
            if (!ahead && isNight(last.start, s, z) && isNight(last.end, s, z) && isNight(now, s, z)
                    && now - last.end < 6 * 60 * MIN) {
                f.nightWaking = true;
                return f;
            }
            // Nach einem sehr kurzen Schläfchen ist das Baby früher wieder müde.
            if (!isNight(last.start, s, z) && last.end - last.start < 30 * MIN) {
                tired = 0.85;
                wake = Math.max(f.min, wake * tired);
            }
        }

        long bed = at(Instant.ofEpochMilli(wokeAt).atZone(z).toLocalDate(), s.wish ? s.bed : usualBed(sleeps, s, today, z), z);
        long half = (f.max <= 60 ? 10 : 15) * MIN;
        for (int i = 0; i < 12; i++) {
            long t = wokeAt + (long) (wake * MIN);
            double nap = nap(sleeps, s, t, today, z, months).value;
            boolean night = t + (long) ((nap + f.min) * MIN) > bed + 45 * MIN;
            // Auch abends entscheidet die Wachzeit. Ein Wunsch zieht nur ein wenig, ein Plan zur Zeitumstellung etwas mehr.
            if (night) {
                double free = wokeAt + slot[2] * tired * MIN, pull = s.wish || s.moved != 0 ? (PULL + Math.abs(s.moved)) * MIN : 0;
                t = (long) clamp(free + clamp(bed - free, -pull, pull), wokeAt + f.min * MIN, wokeAt + f.max * MIN);
            }
            tired = 1;
            long from = Math.max(wokeAt + f.min * MIN, t - half);
            f.plan.add(new Step(t - wokeAt, t, from, Math.max(from + half, t + half),
                    night ? nightWake(t, 0, morning.value, s, z) : t + (long) (nap * MIN), night));
            if (night) break;
            wokeAt = t + (long) (nap * MIN);
            wake = slot[1];
        }
        return f;
    }

    /** Geschlafene Millisekunden zwischen from und to. Die Liste ist nach Beginn sortiert, Überschneidungen zählen einmal. */
    static long slept(List<Sleep> sleeps, long from, long to, long now) {
        long sum = 0, done = from;
        for (Sleep a : sleeps) {
            long end = Math.min(a.end == 0 ? now : a.end, to), start = Math.max(a.start, done);
            if (end <= start) continue;
            sum += end - start;
            done = end;
        }
        return sum;
    }

    /** Gesamtschlaf: immer die letzten 24 Stunden bis jetzt. */
    static long lastDay(List<Sleep> sleeps, long now) {
        return slept(sleeps, now - DAY, now, now);
    }

    /** Reichen die Einträge weiter als 24 Stunden zurück? Sonst wäre ein Vergleich mit der Empfehlung falsch. */
    static boolean fullDay(List<Sleep> sleeps, long now) {
        return !sleeps.isEmpty() && sleeps.get(0).start <= now - DAY;
    }
}
