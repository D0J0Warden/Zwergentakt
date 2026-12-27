package app.zwergentakt;

import android.content.*;
import java.time.*;
import java.util.*;

/** Hobbys: Packliste, Kalender mit Wiederholungen, Erinnerung und Abgleich. */
public class Hobbies {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static long at(LocalDate d, int h, ZoneId z) {
        return d.atTime(h, 0).atZone(z).toInstant().toEpochMilli();
    }

    static Appointment date(String title, long at, int repeat) {
        Appointment a = new Appointment();
        a.title = title;
        a.at = at;
        a.repeat = repeat;
        return a;
    }

    public static void main(String[] x) throws Exception {
        ZoneId z = ZoneId.of("Europe/Berlin");
        Thing t = new Thing();
        t.kind = Thing.HOBBY;
        t.title = "Turnen";
        Hobby.needs(t, Arrays.asList("Schuhe", "Flasche", "Schuhe"));
        ok(Hobby.needs(t).equals(Arrays.asList("Schuhe", "Flasche")), "Liste ohne Doppeltes");
        Hobby.pack(t, "Schuhe", 100);
        ok(Hobby.missing(t, 100).equals(Arrays.asList("Flasche")), "eingepackt");
        ok(Hobby.missing(t, 107).size() == 2, "naechstes Mal wieder offen");
        Hobby.needs(t, Arrays.asList("Handtuch", "Schuhe"));
        ok(Hobby.missing(t, 100).equals(Arrays.asList("Handtuch")), "Haken bleibt beim Aendern der Liste");
        Hobby.pack(t, "Schuhe", 100);
        ok(Hobby.missing(t, 100).size() == 2, "Haken wieder weg");
        Hobby.pack(t, "Schuhe", 107);
        ok(Hobby.missing(t, 107).equals(Arrays.asList("Handtuch")), "neuer Tag, neue Haken");
        ok(Hobby.name("Tanz + Musik").equals("Tanz & Musik"), "Name ohne Trenner");

        // Ueber die Zeitumstellung am 28. Maerz 2027 hinweg.
        LocalDate start = LocalDate.of(2027, 3, 2);
        List<Thing> things = new ArrayList<>(Arrays.asList(t));
        List<Appointment> dates = new ArrayList<>(Arrays.asList(date("Turnen", at(start, 16, z), 2), date("Turnen", at(start.plusDays(1), 9, z), 0), date("Zahnarzt", at(start, 10, z), 1)));
        List<Hobby.Date> l = Hobby.between(things, dates, LocalDate.of(2027, 3, 1).toEpochDay(), LocalDate.of(2027, 4, 6).toEpochDay(), z);
        boolean four = true;
        for (Hobby.Date d : l) if (d.date.repeat == 2) four &= Instant.ofEpochMilli(d.at).atZone(z).getHour() == 16;
        ok(l.size() == 7 && four, "Kalender mit Wiederholung und Zeitumstellung: " + l.size());
        ok(Hobby.between(things, dates, LocalDate.of(2027, 2, 1).toEpochDay(), LocalDate.of(2027, 3, 1).toEpochDay(), z).isEmpty(), "nichts vor dem ersten Termin");
        ok(Hobby.next(t, dates, at(start, 17, z), z) == at(start.plusDays(1), 9, z), "naechster Termin");
        dates.get(1).cancelled = 1;
        ok(Hobby.next(t, dates, at(start, 17, z), z) == at(start.plusDays(7), 16, z), "abgesagter zaehlt nicht");

        Alarm.leads(dates.get(0), Arrays.asList(1440));
        Hobby.pack(t, "Schuhe", 107);
        Hobby.pack(t, "Schuhe", start.toEpochDay());
        List<Alarm> up = Alarm.upcoming(dates, new ArrayList<>(), things, at(start.minusDays(3), 8, z), z);
        ok(up.size() == 1 && up.get(0).text.contains("Handtuch") && !up.get(0).text.contains("Schuhe") && up.get(0).open == 45, "Erinnerung nennt, was fehlt: " + up.get(0).text);

        Store a = new Store(new Context(new SharedPreferences())), b = new Store(new Context(new SharedPreferences()));
        a.things.add(t);
        a.appointments.add(dates.get(0));
        a.save();
        b.merge(a.share());
        ok(b.things.size() == 1 && b.things.get(0).content().equals(t.content()) && Hobby.next(b.things.get(0), b.appointments, at(start, 8, z), z) > 0, "Abgleich");
        Thread.sleep(3);
        Hobby.rename(b, b.things.get(0), "Ballett");
        b.save();
        a.merge(b.share());
        ok(a.things.get(0).title.equals("Ballett") && a.appointments.get(0).title.equals("Ballett"), "Umbenennen nimmt Termine mit");
        System.out.println("Fehler: " + f);
    }
}
