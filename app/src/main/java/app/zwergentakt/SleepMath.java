package app.zwergentakt;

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
        /** Läuft noch, begann vor der Nacht und wird wohl zur Nacht. Wird bei jeder Berechnung neu gesetzt und nicht gespeichert. */
        boolean tonight;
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
        /** Aus den Antworten der Eltern, siehe Learn: Zykluslänge und Beginn des Tiefschlafs im Vergleich zum Durchschnitt. */
        double scale = 1, later;
        /** Enden der Schlafzeiten, bei denen das Kind geweckt wurde. */
        final java.util.Set<Long> woken = new java.util.HashSet<>();
        /** Beginn eines Schlafs und wie das Einschlafen lief. */
        final java.util.Map<Long, Integer> onset = new java.util.HashMap<>();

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
            s.scale = scale;
            s.later = later;
            s.woken.addAll(woken);
            s.onset.putAll(onset);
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
        /** Schläft nur noch nachts: Dann zählt die Uhrzeit statt der Wachzeit. */
        boolean napless;
        /** Gerade krank: Wachzeiten sind verkürzt. */
        boolean sick;
        /** Schläft gerade: voraussichtliches Aufwachen, morgens oder nach dem Schläfchen, sonst 0. */
        long wakeAt;
        /** Schläfchen am Abend: voraussichtliches Aufwachen, falls es zur Nacht wird, sonst 0. */
        long through;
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
        if (months < 72) return new int[] {10, 13};
        return months < 156 ? new int[] {9, 12} : new int[] {8, 10};
    }

    /** Schläft das Kind nur noch nachts? Ab zweieinhalb Jahren entscheiden die Einträge, ab fünf gilt es ohne Schläfchen immer. */
    private static boolean napless(List<Sleep> sleeps, Settings s, long today, ZoneId z, double months) {
        if (months < 30) return false;
        int nights = 0;
        for (Sleep x : sleeps) {
            if (x.start < today - DAYS_USED * DAY) continue;
            if (!isNight(x, s, z)) return false;
            nights++;
        }
        return months >= 60 || nights >= 5;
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

    /** So viele Minuten vor der Bettzeit kann ein Schlaf beginnen und trotzdem zur Nacht werden. */
    private static final int LATE = 240;

    /** Beginnt so spät am Tag, dass daraus die Nacht werden kann. */
    private static boolean late(long start, Settings s, ZoneId z) {
        int m = minuteOfDay(start, z);
        return m >= s.bed - LATE && m < s.bed - 60;
    }

    /** Ein Schlaf vom frühen Abend, der mindestens bis eine Stunde nach der Bettzeit dauert, ist schon die Nacht. */
    private static boolean intoNight(long start, long end, Settings s, ZoneId z) {
        return late(start, s, z) && end >= at(Instant.ofEpochMilli(start).atZone(z).toLocalDate(), s.bed, z) + 60 * MIN;
    }

    static boolean isNight(Sleep x, Settings s, ZoneId z) {
        return isNight(x.start, s, z) || (x.end == 0 ? x.tonight : intoNight(x.start, x.end, s, z));
    }

    /**
     * Prüft den laufenden Schlaf: Dauert ein Schläfchen am Abend deutlich länger als sonst um diese Zeit, gilt es ab einer Stunde
     * vor der Bettzeit als Nacht. Wacht das Baby doch noch früh auf, zählt der Eintrag wieder als Schläfchen.
     */
    static void mark(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        for (Sleep x : sleeps) {
            x.tonight = false;
            if (x.end != 0 || !late(x.start, s, z)) continue;
            Guess nap = nap(sleeps, s, x.start, now, z, age(s, now, z));
            x.tonight = intoNight(x.start, now, s, z) || isNight(now, s, z) && now - x.start > (nap.value + Math.max(15, nap.spread)) * MIN;
        }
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
    /** So viele Minuten früher wäre ein überdrehtes Kind wohl leichter eingeschlafen. Eigene Annahme. */
    private static final int TIRED = 15;

    static Wakes wakes(List<Sleep> sleeps, Settings s, long now, ZoneId z, int[] r) {
        Wakes w = new Wakes();
        for (int i = 0; i < 3; i++) w.slot.add(new ArrayList<>());
        for (int i = 0; i + 1 < sleeps.size(); i++) {
            Sleep a = sleeps.get(i), b = sleeps.get(i + 1);
            if (a.start < now - DAYS_USED * DAY || !usable(a, b, s, z, r)) continue;
            double gap = (b.start - a.end) / (double) MIN;
            boolean fromNight = isNight(a, s, z), toNight = isNight(b, s, z);
            if (fromNight && toNight) continue;
            w.all.add(gap);
            w.slot.get(fromNight ? 0 : toNight ? 2 : 1).add(gap);
        }
        return w;
    }

    /** Nach so vielen Tagen zählt ein Eintrag nur noch halb, weil sich der Rhythmus mit dem Alter ändert. */
    private static final double HALF_LIFE = 7;

    private static double weight(long at, long now) {
        return Math.pow(0.5, Math.max(0, now - at) / (double) DAY / HALF_LIFE);
    }

    /** Median, bei dem neuere Werte mehr zählen. own enthält Paare {Wert, Gewicht}. */
    private static double middle(List<double[]> own) {
        List<double[]> v = new ArrayList<>(own);
        v.sort((a, b) -> Double.compare(a[0], b[0]));
        double sum = 0, half = 0;
        for (double[] x : v) half += x[1] / 2;
        for (int i = 0; i < v.size(); i++) {
            sum += v.get(i)[1];
            if (Math.abs(sum - half) < 1e-9 && i + 1 < v.size()) return (v.get(i)[0] + v.get(i + 1)[0]) / 2;
            if (sum > half) return v.get(i)[0];
        }
        return v.get(v.size() - 1)[0];
    }

    /** Mischt den Richtwert mit den eigenen Werten. Je mehr eigene es gibt, desto weniger zählt der Richtwert; ab weight Werten überwiegen sie. */
    private static double blend(double base, List<double[]> own, double weight) {
        double n = own.size();
        return n == 0 ? base : (base * weight + middle(own) * n) / (n + weight);
    }

    /** Übliche Abweichung in Minuten. Wenige Werte gelten als unsicher, daher zählen drei gedachte mit 25 Minuten mit. */
    private static double error(List<double[]> own, double middle) {
        double sum = 0, w = 0;
        for (double[] x : own) {
            sum += Math.abs(x[0] - middle) * x[1];
            w += x[1];
        }
        double n = own.size();
        return n == 0 ? 25 : (sum / w * n + 3 * 25) / (n + 3);
    }

    /** Eine eigene Wachzeit mit dem, was sie beeinflusst. */
    private static final class Sample {
        /** Wach in Minuten, Schlaf davor in Minuten, Uhrzeit des Einschlafens in Minuten ab Mittag des Vortags. */
        double awake, before, clock, weight;
        /** 0 = nach der Nacht, 1 = tagsüber, 2 = vor der Nacht. */
        int slot;
        /** Das wievielte Schläfchen des Tages folgte. */
        int nth;
    }

    /** Schlaf der ganzen Nacht, zu der x gehört, bis zu seinem Ende. */
    private static double before(List<Sleep> sleeps, Sleep x, Settings s, ZoneId z) {
        double own = (x.end - x.start) / (double) MIN;
        return isNight(x, s, z) ? own + sleptTonight(sleeps, x, s, z) : own;
    }

    /**
     * Schätzt, wann das Baby wieder einschläft. Die Wachzeit ist dabei nur ein Richtwert: Wie lang der Schlaf davor war, und
     * die Uhrzeit, zu der es sonst einschläft, rechnen mit. Was sich bei diesem Kind als verlässlicher zeigt, zählt mehr.
     */
    private static final class Rhythm {
        final List<Sample> samples = new ArrayList<>();
        final Settings s;
        final ZoneId z;
        final double base, lo, hi;
        final boolean sick;

        Rhythm(List<Sleep> sleeps, Settings s, long today, ZoneId z, int[] r, double typical, boolean sick) {
            this.s = s;
            this.z = z;
            this.sick = sick;
            int nth = 0;
            for (int i = 0; i + 1 < sleeps.size(); i++) {
                Sleep a = sleeps.get(i), b = sleeps.get(i + 1);
                if (a.start < today - DAYS_USED * DAY || a.end == 0) continue;
                boolean fromNight = isNight(a, s, z), toNight = isNight(b, s, z);
                nth = fromNight ? 0 : nth + 1;
                if (!usable(a, b, s, z, r) || fromNight && toNight) continue;
                Sample x = new Sample();
                x.awake = (b.start - a.end) / (double) MIN;
                x.before = before(sleeps, a, s, z);
                x.clock = minuteOfDay(b.start, z) + (toNight && minuteOfDay(b.start, z) < 720 ? 1440 : 0);
                x.weight = weight(b.start, today);
                Integer onset = s.onset.get(b.start);
                // Leicht eingeschlafen war es zur passenden Zeit. Überdreht wäre etwas früher besser gewesen.
                if (onset != null && onset == Learn.EASY) x.weight *= 2;
                if (onset != null && onset == Learn.WIRED) x.awake = Math.max(r[0] * 0.5, x.awake - TIRED);
                x.slot = fromNight ? 0 : toNight ? 2 : 1;
                x.nth = nth;
                samples.add(x);
            }
            List<double[]> all = new ArrayList<>();
            for (Sample x : samples) all.add(new double[] {x.awake, x.weight});
            boolean own = all.size() >= 4;
            // Eigene Werte dürfen die Altersspanne etwas verlassen, denn auch die ist nur ein Richtwert.
            lo = own ? r[0] * 0.75 : r[0];
            hi = own ? r[1] * 1.25 : r[1];
            base = clamp(own ? blend(typical, all, 4) : typical, lo, hi);
        }

        /**
         * @param before so lange hat es zuletzt geschlafen, in Minuten
         * @return Wachzeit in Minuten mit üblicher Abweichung
         */
        Guess next(int slot, int nth, double before, long woke) {
            List<double[]> awake = new ArrayList<>(), slept = new ArrayList<>(), clock = new ArrayList<>();
            List<Sample> own = new ArrayList<>();
            for (Sample x : samples) {
                if (x.slot != slot) continue;
                own.add(x);
                awake.add(new double[] {x.awake, x.weight});
                slept.add(new double[] {x.before, x.weight});
                if (slot != 1 || x.nth == nth) clock.add(new double[] {x.clock, x.weight});
            }
            double value = own.size() >= 3 ? blend(base, awake, 2) : base, wrong = error(awake, own.isEmpty() ? value : middle(awake));
            if (own.size() >= 4) {
                // Wie stark verkürzt weniger Schlaf die nächste Wachzeit? Ausgangspunkt nach Schläfchen: 9 Minuten je fehlender Stunde.
                double usual = middle(slept), center = middle(awake), start = slot == 0 ? 0 : 0.15, trust = 3 * (slot == 0 ? 3600 : 900);
                double up = start * trust, down = trust;
                for (Sample x : own) {
                    double d = clamp(x.before - usual, -120, 120);
                    up += d * (x.awake - center) * x.weight;
                    down += d * d * x.weight;
                }
                double slope = clamp(up / down, 0, 0.6);
                List<double[]> rest = new ArrayList<>();
                for (Sample x : own) rest.add(new double[] {x.awake - slope * clamp(x.before - usual, -120, 120), x.weight});
                wrong = error(rest, center);
                value += clamp(slope * clamp(before - usual, -120, 120), -value / 4, value / 4);
            } else if (slot != 0 && before < 30) {
                // Nach einem sehr kurzen Schläfchen ist das Baby früher wieder müde.
                value *= 0.85;
            }
            if (sick) {
                // Vorsichtige Annahme: Kranke Kinder werden früher müde. Ein belegter Wert dafür fehlt.
                value *= SICK_FACTOR;
            } else if (clock.size() >= 4) {
                double usual = middle(clock) + s.moved, off = error(clock, middle(clock)), n = clock.size();
                // Morgens darf die gewohnte Uhrzeit überwiegen, danach entscheidet die Wachzeit.
                double most = slot == 0 ? 0.7 : 0.4, share = Math.min(most, wrong * wrong / (wrong * wrong + off * off) * n / (n + 2));
                double at = minuteOfDay(woke, z) + value;
                value += clamp((usual - at) * share, -45, 45);
                wrong = wrong * (1 - share) + off * share;
            }
            return new Guess(clamp(value, lo, hi), wrong, own.size());
        }
    }

    /** Taugt die Wachzeit zwischen zwei Einträgen zum Lernen? */
    private static boolean usable(Sleep a, Sleep b, Settings s, ZoneId z, int[] r) {
        // Kranke Tage sind nicht typisch und sollen die gelernte Wachzeit nicht verschieben.
        if (a.end == 0 || minuteOfDay(a.end, z) < nightEnd(s) || s.sickAt(a.end)) return false;
        double gap = (b.start - a.end) / (double) MIN;
        // Vergessene Einträge erzeugen Lücken, die kein echtes Wachfenster sind.
        return gap >= r[0] * 0.5 && gap <= r[1] * 1.4;
    }

    /** Ein geschätzter Wert mit üblicher Abweichung, beides in Minuten. */
    private static final class Guess {
        final double value, spread, error;
        final int samples;

        Guess(double value, double spread, int samples) {
            this.value = value;
            error = spread;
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
        Guess free = s.woken.isEmpty() ? null : nap(sleeps, s, start, now, z, months, true);
        // Wer geweckt wurde, hätte länger geschlafen. Gibt es sonst zu wenig Einträge, zählen diese trotzdem.
        return free != null && free.samples >= 4 ? free : nap(sleeps, s, start, now, z, months, false);
    }

    private static Guess nap(List<Sleep> sleeps, Settings s, long start, long now, ZoneId z, double months, boolean free) {
        List<Double> all = new ArrayList<>(), same = new ArrayList<>();
        int at = minuteOfDay(start, z);
        for (Sleep x : sleeps) {
            double len = (x.end - x.start) / (double) MIN;
            if (x.end == 0 || x.start < now - DAYS_USED * DAY || isNight(x, s, z) || len < 15 || len > 240 || free && s.woken.contains(x.end)) continue;
            all.add(len);
            if (Math.abs(minuteOfDay(x.start, z) - at) <= 90) same.add(len);
        }
        List<Double> own = same.size() >= 4 ? same : all;
        if (own.size() < 4) return new Guess(months < 5 ? 60 : months < 12 ? 75 : 100, 20, 0);
        return new Guess(median(new ArrayList<>(own)), spread(own), own.size());
    }

    /** Aufstehzeit in Minuten seit Mitternacht: die eingestellte, angepasst an die letzten Morgen. */
    private static Guess morning(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        List<double[]> own = new ArrayList<>(), free = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS_USED)) {
            if (!d.complete || s.sickAt(d.bed)) continue;
            int m = minuteOfDay(d.morning, z);
            // Alles davor war ein nächtliches Aufwachen ohne eingetragenen weiteren Schlaf.
            if (m >= nightEnd(s) - 60 && m <= s.morning + 180) own.add(new double[] {m + s.moved, weight(d.morning, now)});
            else continue;
            if (!s.woken.contains(d.morning)) free.add(own.get(own.size() - 1));
        }
        if (free.size() >= 4) own = free;
        if (own.size() < 4) return new Guess(s.morning, 20, 0);
        return new Guess(blend(s.morning, own, 2), error(own, middle(own)), own.size());
    }

    /** Übliches Einschlafen am Abend aus den letzten Nächten, ohne genug Nächte die Orientierung aus dem Profil. */
    private static int usualBed(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        List<double[]> own = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS_USED)) {
            if (d.complete && !s.sickAt(d.bed)) own.add(new double[] {(minuteOfDay(d.bed, z) + 720.0) % 1440, weight(d.bed, now)});
        }
        return own.size() < 4 ? s.bed : (int) Math.min(1439, 720 + middle(own) + s.moved);
    }

    /** Übliche Dauer der Nacht vom Einschlafen bis zum Morgen, samples == 0 heißt unbekannt. */
    private static Guess usualNight(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        List<double[]> own = new ArrayList<>(), free = new ArrayList<>();
        for (Stats.Day d : Stats.days(sleeps, s, now, z, Stats.dayOf(now, s, z), DAYS_USED)) {
            int m = minuteOfDay(d.morning, z);
            if (d.complete && !s.sickAt(d.bed) && m >= nightEnd(s) - 60 && m <= s.morning + 180) own.add(new double[] {(d.morning - d.bed) / (double) MIN, weight(d.bed, now)});
            else continue;
            if (!s.woken.contains(d.morning)) free.add(own.get(own.size() - 1));
        }
        if (free.size() >= 4) own = free;
        if (own.size() < 4) return new Guess(0, 30, 0);
        return new Guess(middle(own), error(own, middle(own)), own.size());
    }

    /** Beginn der Nacht, zu der x gehört. */
    private static long nightStart(List<Sleep> sleeps, Sleep x, Settings s, ZoneId z) {
        LocalDate day = Stats.dayOf(x.start, s, z);
        for (Sleep y : sleeps) if (y.start < x.start && x.start - y.start < 16 * 60 * MIN && isNight(y, s, z) && Stats.dayOf(y.start, s, z).equals(day)) return y.start;
        return x.start;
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
     * Sonst zählt neben der Uhrzeit, wie lange die Nächte üblicherweise dauern, je nachdem, was verlässlicher ist.
     * @param began Beginn der Nacht, start Beginn des laufenden Schlafs
     * @param done in dieser Nacht schon geschlafene Minuten
     */
    private static long nightWake(long began, long start, double done, Guess morning, Guess length, Settings s, ZoneId z) {
        long clock = morningAfter(start, morning.value, s, z);
        if (s.night == 0) {
            if (length.samples == 0 || s.moved != 0) return clock;
            double a = morning.error * morning.error, b = length.error * length.error, share = Math.min(0.5, a / (a + b));
            long at = clock + (long) (clamp((began + length.value * MIN - clock) * share, -45 * MIN, 45 * MIN));
            return Math.max(start + 30 * MIN, at);
        }
        double own = start + Math.max(0, s.night - done) * MIN;
        return Math.max(start + 30 * MIN, (long) clamp((clock + own) / 2, clock - 120 * MIN, clock + 120 * MIN));
    }

    /** Minuten Nachtschlaf vor dem letzten Eintrag in derselben Nacht. */
    private static double sleptTonight(List<Sleep> sleeps, Sleep last, Settings s, ZoneId z) {
        LocalDate day = Stats.dayOf(last.start, s, z);
        double sum = 0;
        for (Sleep x : sleeps) {
            if (x != last && x.end != 0 && x.end <= last.start && isNight(x, s, z) && Stats.dayOf(x.start, s, z).equals(day)) sum += (x.end - x.start) / (double) MIN;
        }
        return sum;
    }

    /** @param sleeps nach Beginn sortiert, ohne Überschneidungen */
    static Forecast forecast(List<Sleep> sleeps, Settings s, long now, ZoneId z) {
        mark(sleeps, s, now, z);
        return forecast(sleeps, sleeps.isEmpty() ? null : sleeps.get(sleeps.size() - 1), s, now, now, z, false);
    }

    /** Ein ganzer kommender Tag ab dem üblichen Aufwachen, gerechnet für ein gesundes Kind. */
    static Forecast day(List<Sleep> sleeps, Settings s, LocalDate day, long today, ZoneId z) {
        mark(sleeps, s, today, z);
        Guess length = usualNight(sleeps, s, today, z);
        long bed = at(day.minusDays(1), usualBed(sleeps, s, today, z), z), woke = nightWake(bed, bed, 0, morning(sleeps, s, today, z), length, s, z);
        Forecast f = forecast(sleeps, new Sleep(isNight(new Sleep(bed, woke), s, z) ? bed : at(day.minusDays(1), s.bed, z), woke), s, woke, today, z, true);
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

        f.sick = !ahead && s.sickAt(now);
        Rhythm rhythm = new Rhythm(sleeps, s, today, z, r, typicalWake(months), f.sick);
        if (rhythm.samples.size() >= 4) f.samples = rhythm.samples.size();
        f.typical = (int) Math.round(Math.max(rhythm.lo, rhythm.base * (f.sick ? SICK_FACTOR : 1)));
        f.napless = napless(sleeps, s, today, z, months);
        if (last == null) return f;
        long wokeAt;
        Guess morning = morning(sleeps, s, today, z), length = usualNight(sleeps, s, today, z);
        boolean first = isNight(last, s, z);
        if (last.end == 0) {
            Guess g = first ? morning : nap(sleeps, s, last.start, now, z, months);
            f.wakeAt = first ? nightWake(nightStart(sleeps, last, s, z), last.start, sleptTonight(sleeps, last, s, z), g, length, s, z) : last.start + (long) (g.value * MIN);
            f.wakeSpread = Math.round(g.spread * MIN);
            f.wakeSamples = g.samples;
            if (!first && late(last.start, s, z)) f.through = nightWake(last.start, last.start, 0, morning, length, s, z);
            // Neugeborene haben noch keinen Rhythmus, und Kranke brauchen ihren Schlaf.
            if (s.wish && !first && months >= 4 && !f.sick) {
                long by = at(Instant.ofEpochMilli(last.start).atZone(z).toLocalDate(), s.bed + 15, z) - (long) (rhythm.next(2, 0, g.value, f.wakeAt).value * MIN);
                f.wakeBy = Math.max(by, last.start + 30 * MIN);
            }
            wokeAt = f.wakeAt;
            wokeAt = Math.max(wokeAt, now);
        } else {
            wokeAt = last.end;
            // Zu alte Einträge sagen nichts mehr über jetzt aus.
            if (now - wokeAt > 16 * 60 * MIN) return f;
            if (!ahead && isNight(last, s, z) && isNight(last.end, s, z) && isNight(now, s, z)
                    && now - last.end < 6 * 60 * MIN) {
                f.nightWaking = true;
                return f;
            }
        }

        long bed = at(Instant.ofEpochMilli(wokeAt).atZone(z).toLocalDate(), s.wish ? s.bed : usualBed(sleeps, s, today, z), z);
        if (f.napless && first) {
            int usual = usualBed(sleeps, s, today, z);
            // Ein Wunsch zieht wie sonst nur ein wenig.
            int minute = s.wish ? usual + (int) clamp(s.bed - usual, -PULL, PULL) : usual;
            long t = Math.max(wokeAt + 60 * MIN, at(Instant.ofEpochMilli(wokeAt).atZone(z).toLocalDate(), minute, z)), half = 20 * MIN;
            f.plan.add(new Step(t - wokeAt, t, t - half, t + half, nightWake(t, t, 0, morning, length, s, z), true));
            return f;
        }
        double slept = last.end == 0 ? (wokeAt - last.start) / (double) MIN : (last.end - last.start) / (double) MIN;
        if (first) slept += sleptTonight(sleeps, last, s, z);
        int nth = 0;
        // Wie viele Schläfchen gab es heute schon?
        if (!first) for (Sleep x : sleeps) if (x.start <= last.start && last.start - x.start < 16 * 60 * MIN && !isNight(x, s, z) && Stats.dayOf(x.start, s, z).equals(Stats.dayOf(last.start, s, z))) nth++;
        for (int i = 0; i < 12; i++) {
            Guess guess = rhythm.next(first ? 0 : 1, nth, slept, wokeAt);
            long t = wokeAt + (long) (guess.value * MIN);
            double nap = nap(sleeps, s, t, today, z, months).value;
            boolean night = t + (long) ((nap + f.min) * MIN) > bed + 45 * MIN;
            // Auch abends entscheidet die Wachzeit. Ein Wunsch zieht nur ein wenig, ein Plan zur Zeitumstellung etwas mehr.
            if (night) {
                guess = rhythm.next(2, nth, slept, wokeAt);
                double free = wokeAt + guess.value * MIN, pull = s.wish || s.moved != 0 ? (PULL + Math.abs(s.moved)) * MIN : 0;
                t = (long) clamp(free + clamp(bed - free, -pull, pull), wokeAt + rhythm.lo * MIN, wokeAt + rhythm.hi * MIN);
            }
            // Je unregelmäßiger das Baby bisher war, desto breiter das Fenster.
            long half = f.max <= 60 ? 10 * MIN : guess.samples < 3 ? 15 * MIN : (long) (clamp(guess.error, 15, 30) * MIN);
            long from = Math.max(wokeAt + (long) (rhythm.lo * MIN), t - half);
            f.plan.add(new Step(t - wokeAt, t, from, Math.max(from + half, t + half),
                    night ? nightWake(t, t, 0, morning, length, s, z) : t + (long) (nap * MIN), night));
            if (night) break;
            wokeAt = t + (long) (nap * MIN);
            slept = nap;
            first = false;
            nth++;
        }
        return f;
    }

    /** Was ein Eintrag zu einem Zeitraum beiträgt. */
    static final class Part {
        final Sleep sleep;
        /** Davon zählt, liegt vor dem Zeitraum, war durch einen anderen Eintrag schon gezählt. */
        final long counted, before, twice;

        Part(Sleep sleep, long counted, long before, long twice) {
            this.sleep = sleep;
            this.counted = counted;
            this.before = before;
            this.twice = twice;
        }
    }

    /** Alle Einträge, die in den Zeitraum ragen. Die Liste ist nach Beginn sortiert, Überschneidungen zählen einmal. */
    static List<Part> parts(List<Sleep> sleeps, long from, long to, long now) {
        List<Part> l = new ArrayList<>();
        long done = from;
        for (Sleep a : sleeps) {
            long end = Math.min(a.end == 0 ? now : a.end, to), start = Math.max(a.start, from);
            if (end <= start) continue;
            long counted = Math.max(0, end - Math.max(start, done));
            l.add(new Part(a, counted, start - a.start, end - start - counted));
            done = Math.max(done, end);
        }
        return l;
    }

    /** Geschlafene Millisekunden zwischen from und to. */
    static long slept(List<Sleep> sleeps, long from, long to, long now) {
        long sum = 0;
        for (Part p : parts(sleeps, from, to, now)) sum += p.counted;
        return sum;
    }

    /** Kürzerer Schlaf ist meist ein Versehen. Er wird nicht gespeichert, und was es davon schon gibt, zählt nicht mit. */
    static final long SHORT = 5 * MIN;

    static boolean tooShort(long start, long end) {
        return end != 0 && end - start < SHORT;
    }

    /** Nur der Schlaf, der zählt. */
    static List<Sleep> counted(List<Sleep> sleeps) {
        List<Sleep> l = new ArrayList<>();
        for (Sleep s : sleeps) if (!tooShort(s.start, s.end)) l.add(s);
        return l;
    }

    /** Gesamtschlaf: immer die letzten 24 Stunden bis jetzt. */
    static long lastDay(List<Sleep> sleeps, long now) {
        return slept(counted(sleeps), now - DAY, now, now);
    }

    /** Reichen die Einträge weiter als 24 Stunden zurück? Sonst wäre ein Vergleich mit der Empfehlung falsch. */
    static boolean fullDay(List<Sleep> sleeps, long now) {
        return !sleeps.isEmpty() && sleeps.get(0).start <= now - DAY;
    }
}
