package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Termine mit U-Untersuchung und mehreren Impfungen. */
public class Visits {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static String keys(List<Visit.Option> l, boolean due) {
        StringJoiner j = new StringJoiner(",");
        for (Visit.Option o : l) if (o.due == due) j.add(o.key);
        return j.toString();
    }

    public static void main(String[] x) throws Exception {
        LocalDate birth = LocalDate.of(2026, 8, 20), day = LocalDate.of(2026, 12, 28);
        long now = SleepMath.at(day.minusDays(2), 1200, Z);
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = birth.toEpochDay();
        Set<String> done = new TreeSet<>(Arrays.asList("U2", "U3", "I-six1", "I-pneu1", "I-menb1", "I-rsv", "I-rota1", "I-rota2", "I-rota3"));
        List<Appointment> dates = new ArrayList<>();

        List<Visit.Option> l = Visit.options(s, done, dates, null, day, now, Z);
        ok(keys(l, true).equals("U4,U5,I-six2,I-pneu2,I-menb2") && keys(l, false).isEmpty(), "Mit vier Monaten: " + keys(l, true));
        ok(keys(Visit.options(s, done, dates, null, day.minusDays(20), now, Z), true).equals("U4,U5"), "Vor dem Alter keine Impfung");

        l = Visit.options(s, new TreeSet<>(), dates, null, day, now, Z);
        ok(keys(l, true).equals("U4,U5,I-rota2,I-six2,I-pneu2,I-menb2") && keys(l, false).contains("I-six1") && !keys(l, false).contains("U"), "Nichts abgehakt: Früheres nur zum Nachholen, " + keys(l, false));
        ok(!keys(Visit.options(s, new TreeSet<>(), dates, null, LocalDate.of(2027, 3, 1), now, Z), false).contains("rota"), "Rotaviren nicht nach der Altersgrenze");

        List<String> parts = new ArrayList<>(Collections.singletonList("U4"));
        for (Vaccines.Dose d : Vaccines.of(s)) if (d.key.matches("I-(six|pneu|menb)2")) parts.add(Visit.VACCINE + d.name);
        parts.add("Fragen zur Beikost");
        Appointment a = new Appointment();
        a.title = Visit.title(parts);
        a.at = SleepMath.at(day, 600, Z);
        ok(Visit.parts(a.title).equals(parts), "Titel lässt sich wieder zerlegen");
        ok(Visit.label(a.title).equals("U4, Fragen zur Beikost, 3 Impfungen"), Visit.label(a.title));
        ok(Visit.detail(a.title).equals("Sechsfach, 2. Dosis\nPneumokokken, 2. Dosis\nMeningokokken B, 2. Dosis"), Visit.detail(a.title).replace("\n", " | "));
        ok(Visit.keys(a.title, s).equals(new LinkedHashSet<>(Arrays.asList("U4", "I-six2", "I-pneu2", "I-menb2"))), "Abhaken trifft alles");
        ok(Visit.label("Impfung: Pneumokokken, 2. Dosis").equals("Impfung: Pneumokokken, 2. Dosis") && Visit.label("Kinderarzt").equals("Kinderarzt") && Visit.keys("Kinderarzt", s).isEmpty(), "Alte Termine bleiben gleich");
        dates.add(a);
        ok(keys(Visit.options(s, done, dates, null, day, now, Z), true).equals("U5"), "Geplantes wird nicht noch einmal vorgeschlagen");
        ok(keys(Visit.options(s, done, dates, a, day, now, Z), true).equals("U4,U5,I-six2,I-pneu2,I-menb2"), "Beim Ändern schon");
        a.cancelled = 1;
        ok(keys(Visit.options(s, done, dates, null, day, now, Z), true).startsWith("U4,"), "Abgesagtes wieder");
        a.cancelled = 0;

        ok(Visit.open(dates, done, s, now).isEmpty() && Visit.open(dates, done, s, a.at + 1).size() == 1, "Nach dem Termin abzuhaken");
        done.addAll(Visit.keys(a.title, s));
        ok(Visit.open(dates, done, s, a.at + 1).isEmpty(), "Danach erledigt");
        System.out.println("Fehler: " + f);
    }
}
