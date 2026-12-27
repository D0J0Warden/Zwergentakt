package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Die ersten Wochen: Lebenstag, Fristen, Abhaken und Geburtsgewicht. */
public class First {
    static final ZoneId Z = ZoneId.of("Europe/Berlin");
    static int fails;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) fails++;
    }

    static Event weight(LocalDate d, double kilo) {
        Event e = new Event();
        e.type = Event.WEIGHT;
        e.value = kilo;
        e.at = d.atTime(9, 0).atZone(Z).toInstant().toEpochMilli();
        return e;
    }

    public static void main(String[] args) {
        LocalDate born = LocalDate.of(2026, 11, 30);
        ok(Weeks.day(born, born) == 1 && Weeks.day(born, born.plusDays(7)) == 8, "Lebenstag");
        List<Thing> l = new ArrayList<>();
        ok(Weeks.TASKS[0].due(born).equals(LocalDate.of(2026, 12, 7)), "Standesamt eine Woche");
        ok(Weeks.TASKS[2].due(born).equals(LocalDate.of(2027, 2, 28)), "Elterngeld drei Monate, Monatsende");
        ok(Weeks.urgent(l, born, born) == Weeks.TASKS[0], "erste Frist in der ersten Woche");
        Weeks.toggle(l, Weeks.TASKS[0], 5);
        ok(Weeks.done(l, Weeks.TASKS[0]) && Weeks.urgent(l, born, born) == null, "erledigt, keine Frist mehr nah");
        Weeks.toggle(l, Weeks.TASKS[0], 6);
        ok(!Weeks.done(l, Weeks.TASKS[0]) && l.isEmpty(), "wieder offen");
        ok(Weeks.urgent(l, born, born.plusDays(8)) == null, "abgelaufene Frist drängt nicht täglich");
        ok(Weeks.born(new ArrayList<>(Arrays.asList(weight(born.plusDays(1), 3.3), weight(born, 3.45), weight(born.plusDays(9), 3.5))), born, Z) == 3.45, "Geburtsgewicht ist der erste Eintrag");
        ok(Weeks.born(new ArrayList<>(Arrays.asList(weight(born.plusDays(9), 3.5))), born, Z) == 0, "später Gewogenes zählt nicht als Geburtsgewicht");
        for (int d = 1; d < 120; d++) {
            int n = 0;
            for (Weeks.Fact f : Weeks.FACTS) if (d >= f.from && d <= f.to) n++;
            if (n == 0) ok(false, "Tag " + d + " ohne Inhalt");
        }
        System.out.println("Fehler: " + fails);
    }
}
