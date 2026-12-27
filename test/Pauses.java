package app.zwergentakt;

import java.time.LocalDate;
import java.util.*;

/** Auszeit für Eltern: passende Ideen und die Summe der Woche. */
public class Pauses {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static Thing t(String kind, String title, long at, int count) {
        Thing t = new Thing();
        t.kind = kind;
        t.title = title;
        t.at = at;
        t.count = count;
        return t;
    }

    public static void main(String[] x) throws Exception {
        ok(Me.fits(3) == 0 && Me.fits(14) == 0 && Me.fits(15) == 1 && Me.fits(59) == 2 && Me.fits(300) == 3, "Stufe passt in die Zeit");
        List<Thing> l = new ArrayList<>(Arrays.asList(t(Thing.TREAT, "Gitarre", 0, 30), t(Thing.TREAT, "Tee", 0, 0)));
        boolean enough = true, alone = true;
        for (int m : Me.MINUTES) {
            enough &= Me.offer(m, false, new ArrayList<>()).size() >= 3;
            for (Me.Idea i : Me.offer(m, false, l)) alone &= !i.free;
        }
        ok(enough && alone, "immer mehrere Ideen, allein mit Kind keine zum Weggehen");
        ok(Me.offer(30, false, l).get(0).title.equals("Gitarre") && Me.offer(5, false, l).get(0).title.equals("Tee"), "eigene Ideen zuerst");
        Set<String> names = new HashSet<>();
        for (Me.Idea i : Me.IDEAS) names.add(i.title);
        ok(names.size() == Me.IDEAS.length, "keine doppelt");
        long wed = LocalDate.of(2026, 12, 30).toEpochDay();
        l.addAll(Arrays.asList(t(Thing.PAUSE, "Mama", wed - 2, 15), t(Thing.PAUSE, "Mama", wed, 30), t(Thing.PAUSE, "Papa", wed - 1, 5), t(Thing.PAUSE, "Papa", wed - 3, 60)));
        ok(Me.week(l, wed).toString().equals("{Mama=45, Papa=5}"), "Woche beginnt am Montag");
        System.out.println("Fehler: " + f);
    }
}
