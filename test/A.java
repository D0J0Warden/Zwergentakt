package app.lichtblick.schlummerzeit;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Vorhersage ganzer Tage, auch über die Zeitumstellung. */
public class A {
    public static void main(String[] args) {
        ZoneId z = ZoneId.of("Europe/Berlin");
        LocalDate today = LocalDate.of(2026, 3, 25);
        int errors = 0;
        for (int months : new int[] {0, 2, 7, 16, 30}) for (int own = 0; own < 2; own++) {
            SleepMath.Settings s = new SleepMath.Settings();
            s.birthDay = today.minusMonths(months).toEpochDay();
            List<SleepMath.Sleep> sleeps = new ArrayList<>();
            for (int i = 14; own == 1 && i >= 1; i--) {
                LocalDate d = today.minusDays(i);
                int[][] naps = {{540, 600}, {750, 840}, {960, 1000}};
                for (int[] n : naps) sleeps.add(new SleepMath.Sleep(SleepMath.at(d, n[0], z), SleepMath.at(d, n[1], z)));
                sleeps.add(new SleepMath.Sleep(SleepMath.at(d, 1200, z), SleepMath.at(d.plusDays(1), 420, z)));
            }
            long now = SleepMath.at(today, 480, z);
            s.sick.add(new long[] {now - 3_600_000, 0});
            for (int k = 1; k <= 7; k++) {
                LocalDate day = today.plusDays(k);
                SleepMath.Forecast f = SleepMath.day(sleeps, s, day, now, z);
                boolean ok = !f.sick && !f.nightWaking && !f.plan.isEmpty() && f.plan.get(f.plan.size() - 1).night;
                long before = f.wakeAt;
                for (SleepMath.Step p : f.plan) {
                    ok &= p.at > before && p.from <= p.at && p.at <= p.to && p.wake > p.at;
                    before = p.wake;
                }
                if (!ok) errors++;
                if (!ok || k == 1) System.out.println((ok ? "ok   " : "FEHLER ") + months + " Monate, " + (own == 1 ? "eigene Werte" : "Richtwerte") + ", " + day);
            }
        }
        // Der Wunsch verschiebt höchstens um 20 Minuten, ohne Wunsch ist er egal.
        for (int nap : new int[] {900, 960, 1010}) {
            long[] at = new long[4];
            for (int k = 0; k < 4; k++) {
                SleepMath.Settings s = new SleepMath.Settings();
                s.birthDay = today.minusMonths(7).toEpochDay();
                s.wish = k < 2;
                s.bed = k % 2 == 0 ? 18 * 60 + 30 : 21 * 60;
                List<SleepMath.Sleep> one = new ArrayList<>();
                one.add(new SleepMath.Sleep(SleepMath.at(today, nap, z), SleepMath.at(today, nap + 45, z)));
                List<SleepMath.Step> plan = SleepMath.forecast(one, s, SleepMath.at(today, nap + 50, z), z).plan;
                at[k] = plan.get(plan.size() - 1).at;
                System.out.println("nap bis " + (nap + 45) + (s.wish ? " Wunsch " : " Orientierung ") + s.bed + ": Nacht " + java.time.Instant.ofEpochMilli(at[k]).atZone(z).toLocalTime() + ", Schritte " + plan.size());
            }
        }
        // Nachtschlaf: zählt zur Hälfte, schon geschlafene Stunden derselben Nacht werden abgezogen.
        SleepMath.Settings n = new SleepMath.Settings();
        n.birthDay = today.minusMonths(7).toEpochDay();
        n.night = 10 * 60;
        List<SleepMath.Sleep> night = new ArrayList<>();
        night.add(new SleepMath.Sleep(SleepMath.at(today, 1170, z), 0));
        long whole = SleepMath.forecast(night, n, SleepMath.at(today, 1200, z), z).wakeAt;
        if (whole != SleepMath.at(today.plusDays(1), 360, z)) errors++;
        night.get(0).end = SleepMath.at(today, 1410, z);
        night.add(new SleepMath.Sleep(SleepMath.at(today.plusDays(1), 30, z), 0));
        long rest = SleepMath.forecast(night, n, SleepMath.at(today.plusDays(1), 60, z), z).wakeAt;
        if (rest != SleepMath.at(today.plusDays(1), 390, z)) errors++;
        System.out.println("10 Std ab 19:30: " + java.time.Instant.ofEpochMilli(whole).atZone(z).toLocalTime() + ", nach einer Stunde Wachphase: " + java.time.Instant.ofEpochMilli(rest).atZone(z).toLocalTime());
        System.out.println("Fehler: " + errors);
    }
}
