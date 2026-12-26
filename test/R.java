package app.zwergentakt;

import java.lang.reflect.*;
import java.time.*;
import java.util.*;

/**
 * Rückblick: Wie weit lag die Vorhersage bei erfundenen Kindern neben dem, was danach geschah?
 * Die Kinder folgen einfachen Regeln mit Zufall. Echte Kinder sind unregelmäßiger, der Test vergleicht nur Berechnungen miteinander.
 */
public class R {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static final LocalDate START = LocalDate.of(2026, 4, 10);
    static final String[] KIDS = {"nach Wachzeit", "nach Uhrzeit", "gemischt", "wach länger als die Tabelle", "Wachzeit wächst schnell", "sehr unregelmäßig"};

    /** Bettzeit des zuletzt erfundenen Kindes, wie sie auch im Profil stünde. */
    static int bedOf;

    static List<SleepMath.Sleep> baby(int kind, long seed, int days) {
        Random r = new Random(seed * 31 + kind);
        List<SleepMath.Sleep> l = new ArrayList<>();
        double noise = kind == 5 ? 30 : 12, wake = kind == 3 ? 290 : 140 + r.nextInt(70), first = wake * (0.75 + r.nextDouble() * 0.2);
        double rise = 380 + r.nextInt(60), firstClock = rise + first, bed = 1140 + r.nextInt(60);
        bedOf = (int) bed;
        double up = rise, night = 660;
        for (int d = 0; d < days; d++) {
            if (kind == 4) { wake += 2.5; first += 2.5; }
            LocalDate day = START.plusDays(d);
            double t = up, slept = night, usual = 660;
            for (int n = 0; n < 8; n++) {
                double w = (n == 0 ? first + 0.1 * (slept - usual) : wake + 0.3 * (slept - 70)) + r.nextGaussian() * noise;
                double on = t + w;
                if (n == 0 && kind != 0) on = kind == 1 ? firstClock + r.nextGaussian() * noise : (on + firstClock) / 2;
                on = Math.max(t + 30, on);
                if (on > bed - 60) {
                    if (kind == 1) on = Math.max(t + 60, bed + r.nextGaussian() * noise);
                    double next = 1440 + (kind == 1 || kind == 2 ? rise : (rise + on - bed + rise) / 2) + r.nextGaussian() * (noise * 2);
                    l.add(new SleepMath.Sleep(t(day, on), t(day, next)));
                    up = next - 1440;
                    night = next - on;
                    break;
                }
                slept = Math.max(20, 70 + r.nextGaussian() * 25);
                l.add(new SleepMath.Sleep(t(day, on), t(day, on + slept)));
                t = on + slept;
            }
        }
        return l;
    }

    static long t(LocalDate d, double m) {
        return d.atStartOfDay(Z).toInstant().toEpochMilli() + (long) (m * 60000);
    }

    /** {morgens, tagsüber, abends, Aufwachen} jeweils mittlerer Fehler in Minuten. pkg erlaubt den Vergleich mit einer älteren Fassung. */
    static double[] errors(String pkg, int kind) throws Exception {
        Class<?> math = Class.forName(pkg + ".SleepMath"), sl = Class.forName(pkg + ".SleepMath$Sleep"), se = Class.forName(pkg + ".SleepMath$Settings");
        Constructor<?> make = sl.getDeclaredConstructor(long.class, long.class), set = se.getDeclaredConstructor();
        Method fc = math.getDeclaredMethod("forecast", List.class, se, long.class, ZoneId.class);
        for (AccessibleObject o : new AccessibleObject[] {make, set, fc}) o.setAccessible(true);
        double[] sum = new double[4], n = new double[4];
        for (int seed = 0; seed < 12; seed++) {
            Object s = set.newInstance();
            put(s, "birthDay", START.minusMonths(6).toEpochDay());
            put(s, "wish", false);
            List<SleepMath.Sleep> l = baby(kind, seed, 24);
            put(s, "bed", bedOf);
            List<Object> known = new ArrayList<>();
            for (int i = 0; i + 1 < l.size(); i++) {
                SleepMath.Sleep a = l.get(i), b = l.get(i + 1);
                boolean fromNight = SleepMath.minuteOfDay(a.start, Z) > 1050 || SleepMath.minuteOfDay(a.start, Z) < 240, toNight = SleepMath.minuteOfDay(b.start, Z) > 1050 || SleepMath.minuteOfDay(b.start, Z) < 240;
                boolean count = i > 25;
                if (count && fromNight) {
                    known.add(make.newInstance(a.start, 0L));
                    add(sum, n, 3, get(fc.invoke(null, known, s, a.start + 3600000, Z), "wakeAt") - a.end);
                    known.remove(known.size() - 1);
                }
                known.add(make.newInstance(a.start, a.end));
                if (!count) continue;
                List<?> plan = (List<?>) field(fc.invoke(null, known, s, a.end + 60000, Z), "plan");
                if (!plan.isEmpty()) add(sum, n, fromNight ? 0 : toNight ? 2 : 1, get(plan.get(0), "at") - b.start);
            }
        }
        for (int i = 0; i < 4; i++) sum[i] /= Math.max(1, n[i]);
        return sum;
    }

    static void add(double[] sum, double[] n, int i, long wrong) {
        sum[i] += Math.abs(wrong) / 60000.0;
        n[i]++;
    }

    static Object field(Object o, String f) throws Exception {
        Field x = o.getClass().getDeclaredField(f);
        x.setAccessible(true);
        return x.get(o);
    }

    static long get(Object o, String f) throws Exception {
        return (Long) field(o, f);
    }

    static void put(Object o, String f, Object v) throws Exception {
        Field x = o.getClass().getDeclaredField(f);
        x.setAccessible(true);
        x.set(o, v);
    }

    public static void main(String[] a) throws Exception {
        int wrong = 0;
        for (int k = 0; k < KIDS.length; k++) {
            StringBuilder b = new StringBuilder(String.format("%-28s", KIDS[k]));
            for (String p : a.length > 0 ? new String[] {a[0], "app.zwergentakt"} : new String[] {"app.zwergentakt"}) {
                double[] e = errors(p, k);
                b.append(String.format("  morgens %4.1f  tags %4.1f  abends %4.1f  Aufwachen %4.1f |", e[0], e[1], e[2], e[3]));
                // Grobe Grenze, damit eine Änderung nicht unbemerkt schlechter wird.
                if (p.equals("app.zwergentakt")) for (double x : e) if (x > (k == 5 ? 60 : 42)) wrong++;
            }
            System.out.println(b);
        }
        System.out.println("Fehler: " + wrong);
    }
}
