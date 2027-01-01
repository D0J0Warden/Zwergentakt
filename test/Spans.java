package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Ab 6.0.31: Termine mit Ende und über mehrere Tage, neue Wiederholungen, Ausfälle, fremde Kalenderdateien und die Kita in der Auswahl. */
public class Spans {
    static int bad;
    static final ZoneId Z = ZoneId.of("Europe/Berlin");

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) bad++;
    }

    static long day(int y, int m, int d) {
        return LocalDate.of(y, m, d).toEpochDay();
    }

    static long time(int y, int m, int d, int h, int min) {
        return ZonedDateTime.of(y, m, d, h, min, 0, 0, Z).toInstant().toEpochMilli();
    }

    static Appointment date(long at, int span, int repeat) {
        Appointment a = new Appointment();
        a.title = "Test";
        a.at = at;
        a.span = span;
        a.repeat = repeat;
        return a;
    }

    static Store store(int id) {
        Store s = new Store(new android.content.Context(new android.content.SharedPreferences()), id);
        s.role = Role.PARENT;
        return s;
    }

    static Thing thing(Appointment a, String title) {
        Thing t = new Thing();
        t.kind = Thing.DATE;
        t.id = title;
        t.title = title;
        t.at = a.at;
        Dates.details(t, Arrays.asList(30, 120), true, "Halle 3\nmit Ball");
        Dates.timing(t, a);
        return t;
    }

    static String file(String... events) {
        StringBuilder b = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VTIMEZONE\r\nTZID:Europe/Berlin\r\nBEGIN:STANDARD\r\nDTSTART:19701025T030000\r\nRRULE:FREQ=YEARLY;BYMONTH=10;BYDAY=-1SU\r\nEND:STANDARD\r\nEND:VTIMEZONE\r\n");
        for (String e : events) b.append("BEGIN:VEVENT\r\n").append(e.replace("\n", "\r\n")).append("\r\nEND:VEVENT\r\n");
        return b + "END:VCALENDAR\r\n";
    }

    static Ics.Found one(String event, LocalDate today) {
        List<Ics.Found> l = Ics.read(file(event), today, Z);
        return l.size() == 1 ? l.get(0) : null;
    }

    static String days(Ics.Found f) {
        StringBuilder b = new StringBuilder();
        if (f != null) for (Appointment a : f.dates) b.append(Instant.ofEpochMilli(a.at).atZone(Z).toLocalDateTime()).append(a.repeat == 0 ? "" : "r" + a.repeat).append(' ');
        return b.toString().trim();
    }

    static void storage() throws Exception {
        for (int repeat = 0; repeat < Alarm.REPEATS.length; repeat++) {
            Appointment a = date(time(2027, 1, 4, 15, 0), 90, repeat);
            if (repeat > 0) a.skips.add(day(2027, 1, 18));
            Thing t = thing(a, "Turnen");
            Appointment b = Dates.plain(t);
            check(b.repeat == repeat && b.span == 90 && b.skips.equals(a.skips) && b.note.equals("Halle 3\nmit Ball") && Dates.loud(t) && Dates.leads(t).equals(Arrays.asList(30, 120)), "Termin der Familie, " + Alarm.REPEATS[repeat] + ": " + t.log.split("\n")[0]);
            check(t.count >= 0 && t.count <= 3, "alte Nummer " + t.count);
            // So liest Version 6.0 die Zeile.
            check(Alarm.clean(t.log.substring(0, t.log.indexOf('\n')).replace("!", "")).equals("30,120"), "6.0 findet die Erinnerungen");
            Appointment c = new Appointment();
            c.repeat = Appointment.old(a.repeat);
            c.stored(a.stored());
            check(c.code().equals(a.code()) && c.who.isEmpty() && c.repeat == repeat, "Termin des Kindes " + a.code());
        }
        Appointment a = date(time(2027, 1, 4, 15, 0), 90, 0);
        a.who = Appointment.DONE;
        Appointment b = new Appointment();
        b.stored(a.stored());
        check(Dates.done(b) && b.span == 90, "erledigt mit Ende");
        a.who = "Trainer krank";
        b.stored(a.stored());
        check(b.who.equals("Trainer krank") && b.span == 90, "Grund der Absage bleibt");
        b.stored("Oma");
        check(b.who.equals("Oma") && b.span == 0 && b.code().isEmpty(), "alter Eintrag bleibt wie er ist");
        check(new Appointment().stored().isEmpty(), "ohne Neues nichts Neues in der Datei");
        b.stored("\n⏱e99999999,x1,quatsch,e-3,d,d");
        check(b.span == 0 && b.whole, "Unsinn zählt nicht");
        // Zweimal durch die Datei, auch über das Lesen und Schreiben des ganzen Kindes.
        Store s = store(3);
        Appointment d = date(time(2027, 1, 4, 8, 0), 2880, Alarm.YEARLY);
        d.whole = true;
        d.id = "a1";
        s.appointments.add(d);
        String once = s.backup();
        check(once.contains("\"repeat\": 0") || once.contains("\"repeat\":0"), "jährlich steht für alte Apps als einmalig da");
        // Eine alte App hakt Jährliches ab.
        Thing t = thing(date(time(2026, 1, 4, 15, 0), 0, Alarm.YEARLY), "Jahrestag");
        t.state = 2;
        check(!Dates.done(t) && !Dates.done(Dates.plain(t)), "Jährliches ist nie ganz erledigt");
    }

    static void repeats() {
        Appointment a = date(time(2027, 1, 4, 9, 0), 0, Alarm.FORTNIGHT);
        List<Long> l = Dates.times(a, day(2027, 1, 1), day(2027, 2, 15), Z);
        check(l.equals(Arrays.asList(time(2027, 1, 4, 9, 0), time(2027, 1, 18, 9, 0), time(2027, 2, 1, 9, 0), time(2027, 2, 15, 9, 0))), "alle zwei Wochen");
        check(Dates.times(a, day(2027, 3, 29), day(2027, 4, 12), Z).equals(Arrays.asList(time(2027, 3, 29, 9, 0), time(2027, 4, 12, 9, 0))), "über die Zeitumstellung");
        a.skips.add(day(2027, 1, 18));
        check(Dates.times(a, day(2027, 1, 1), day(2027, 2, 1), Z).size() == 2 && Alarm.next(a, time(2027, 1, 4, 9, 0), Z) == time(2027, 2, 1, 9, 0), "einmal ausgefallen");
        Alarm.leads(a, Arrays.asList(1440));
        List<Alarm> r = Alarm.upcoming(Arrays.asList(a), new ArrayList<>(), time(2027, 1, 5, 9, 0), Z);
        check(r.size() == 1 && r.get(0).at == time(2027, 1, 31, 9, 0), "keine Erinnerung an das ausgefallene Mal");
        a.skips.add(day(2027, 1, 4));
        check(Alarm.next(a, 0, Z) == time(2027, 2, 1, 9, 0), "auch das erste Mal kann ausfallen");
        a = date(time(2024, 2, 29, 9, 0), 0, Alarm.YEARLY);
        check(Dates.times(a, day(2024, 1, 1), day(2028, 12, 31), Z).equals(Arrays.asList(time(2024, 2, 29, 9, 0), time(2025, 2, 28, 9, 0), time(2026, 2, 28, 9, 0), time(2027, 2, 28, 9, 0), time(2028, 2, 29, 9, 0))), "jährlich am 29. Februar");
        for (int k = 1; k < Alarm.REPEATS.length; k++) {
            a = date(time(2020, 3, 31, 2, 30), 0, k);
            List<Long> all = new ArrayList<>();
            ZonedDateTime f = Instant.ofEpochMilli(a.at).atZone(Z);
            for (int n = 0; n < 4000; n++) {
                ZonedDateTime x = k == 1 ? f.plusDays(n) : k == 2 ? f.plusWeeks(n) : k == 3 ? f.plusMonths(n) : k == 4 ? f.plusWeeks(2 * n) : f.plusYears(n);
                if (x.getYear() > 2027) break;
                all.add(x.toInstant().toEpochMilli());
            }
            check(Dates.times(a, day(2020, 1, 1), day(2027, 12, 31), Z).equals(all), "jedes Mal einzeln nachgezählt, " + Alarm.REPEATS[k]);
            boolean same = true;
            for (int i = 1; i < all.size(); i += 7) same &= Alarm.next(a, all.get(i) - 1, Z) == all.get(i) && Alarm.next(a, all.get(i - 1), Z) == all.get(i);
            check(same, "nächstes Mal stimmt");
        }
        a = date(time(2027, 1, 4, 9, 0), 0, 2);
        a.skips.addAll(Arrays.asList(day(2027, 1, 11), day(2027, 1, 12), day(2026, 12, 28)));
        Dates.tidy(a, Z);
        check(a.skips.size() == 1 && a.skips.contains(day(2027, 1, 11)), "nur echte Ausfälle bleiben");
    }

    static void length() {
        Store home = store(Homes.BASE);
        Thing camp = thing(date(time(2027, 1, 8, 15, 0), 45 * 60, 0), "Freizeit");
        home.things.add(camp);
        List<Dates.Row> l = Dates.span(home, null, day(2027, 1, 1), day(2027, 1, 31), Z);
        check(l.size() == 3 && !l.get(0).day && l.get(1).day && l.get(2).day && l.get(2).epoch(Z) == day(2027, 1, 10), "Freitag 15 Uhr bis Sonntag 12 Uhr an drei Tagen");
        check(Dates.time(l.get(0).date, l.get(0).start, Z).equals("8.1. 15:00 bis 10.1. 12:00 Uhr"), Dates.time(l.get(0).date, l.get(0).start, Z));
        check(Dates.span(home, null, day(2027, 1, 10), day(2027, 1, 10), Z).size() == 1, "auch wenn der Beginn vor dem Zeitraum liegt");
        check(Dates.home(home, time(2027, 1, 10, 11, 0), Z).size() == 1 && Dates.home(home, time(2027, 1, 10, 12, 1), Z).isEmpty(), "steht bis zum Ende in der Liste");
        check(Dates.past(home, time(2027, 1, 10, 11, 0)).isEmpty() && Dates.past(home, time(2027, 1, 10, 13, 0)).size() == 1, "danach bei den vergangenen");
        check(!Dates.asks(Dates.plain(camp), time(2027, 1, 9, 9, 0)) && Dates.asks(Dates.plain(camp), time(2027, 1, 10, 18, 30)), "Nachfrage erst sechs Stunden nach dem Ende");
        Appointment w = date(time(2027, 2, 1, 8, 0), 4 * 1440, 0);
        w.whole = true;
        Thing trip = thing(w, "Klassenfahrt");
        home.things.add(trip);
        l = Dates.span(home, null, day(2027, 2, 1), day(2027, 2, 28), Z);
        check(l.size() == 5 && l.get(0).day && l.get(4).epoch(Z) == day(2027, 2, 5), "ganztägig über fünf Tage");
        check(Dates.time(w, w.at, Z).equals("Ganzer Tag, 1.2. bis 5.2."), Dates.time(w, w.at, Z));
        check(Dates.home(home, time(2027, 2, 5, 23, 0), Z).size() == 1 && Dates.home(home, time(2027, 2, 6, 0, 1), Z).isEmpty(), "endet um Mitternacht");
        List<Agenda.Line> a = Agenda.lines(l, new ArrayList<>(), day(2027, 2, 1), day(2027, 2, 28), false, Z);
        check(a.size() == 1 && a.get(0).from == day(2027, 2, 1) && a.get(0).to == day(2027, 2, 5) && a.get(0).time.isEmpty(), "im Export ein Eintrag");
        a = Agenda.lines(Dates.span(home, null, day(2027, 1, 1), day(2027, 1, 31), Z), new ArrayList<>(), day(2027, 1, 1), day(2027, 1, 31), false, Z);
        check(Agenda.csv(a).contains("08.01.2027;10.01.2027;15:00–12:00;"), "Tabelle mit Ende");
        camp.secret = true;
        a = Agenda.lines(Dates.span(home, null, day(2027, 1, 1), day(2027, 1, 31), Z), new ArrayList<>(), day(2027, 1, 1), day(2027, 1, 31), true, Z);
        check(a.size() == 1 && a.get(0).title.equals("Privater Termin") && a.get(0).note.isEmpty() && a.get(0).who.isEmpty(), "privat bleibt privat, auch über mehrere Tage");
        // Ende um Mitternacht, Beginn vor der Zeitumstellung.
        w = date(time(2027, 3, 27, 20, 0), 240, 0);
        check(Dates.last(w, w.at, Z) == day(2027, 3, 27), "bis Mitternacht bleibt ein Tag");
        w.span = 840;
        check(Dates.end(w, w.at, Z) == time(2027, 3, 28, 10, 0), "20 bis 10 Uhr, auch in der Nacht der Umstellung");
        w = date(time(2027, 1, 1, 22, 0), 600, 1);
        check(Dates.coming(w, time(2027, 1, 5, 7, 0), Z) == time(2027, 1, 4, 22, 0) && Dates.coming(w, time(2027, 1, 5, 9, 0), Z) == time(2027, 1, 5, 22, 0), "das laufende Mal, dann das nächste");
        w = date(time(2027, 2, 1, 8, 0), 0, 0);
        w.whole = true;
        Alarm.leads(w, Arrays.asList(1440));
        List<Alarm> r = Alarm.upcoming(Arrays.asList(w), new ArrayList<>(), time(2027, 1, 1, 9, 0), Z);
        check(r.get(0).at == time(2027, 1, 31, 8, 0) && r.get(0).text.startsWith("Morgen") && !r.get(0).text.contains("Uhr"), "Erinnerung an einen ganzen Tag: " + r.get(0).text);
    }

    static void files() {
        LocalDate now = LocalDate.of(2027, 1, 1);
        Ics.Found f = one("UID:1\nSUMMARY:Elternabend\\, Gruppe \\;Igel\nLOCATION:Kita\\nRaum 2\nDTSTART;TZID=Europe/Berlin:20270114T193000\nDTEND;TZID=Europe/Berlin:20270114T210000\nBEGIN:VALARM\nDESCRIPTION:falsch\nTRIGGER:-PT30M\nEND:VALARM\nDESCRIPTION:Bitte Stifte mit\n bringen", now);
        check(f != null && f.title.equals("Elternabend, Gruppe ;Igel") && f.note.equals("Kita\nRaum 2\nBitte Stifte mitbringen") && f.dates.get(0).at == time(2027, 1, 14, 19, 30) && f.dates.get(0).span == 90, "einfacher Termin: " + (f == null ? "" : f.note));
        f = one("SUMMARY:UTC\nDTSTART:20270714T120000Z\nDURATION:P1DT2H30M", now);
        check(f.dates.get(0).at == time(2027, 7, 14, 14, 0) && f.dates.get(0).span == 1590, "Weltzeit und Dauer");
        f = one("SUMMARY:Outlook\nDTSTART;TZID=\"W. Europe Standard Time\":20270714T120000", now);
        check(f.dates.get(0).at == time(2027, 7, 14, 12, 0) && f.dates.get(0).span == 0, "Zeitzone von Outlook");
        f = one("SUMMARY:London\nDTSTART;TZID=/citadel.org/Europe/London:20270714T120000", now);
        check(f.dates.get(0).at == time(2027, 7, 14, 13, 0), "fremde Zeitzone");
        f = one("SUMMARY:Ferien\nDTSTART;VALUE=DATE:20270201\nDTEND;VALUE=DATE:20270206", now);
        check(f.dates.get(0).whole && f.dates.get(0).span == 4 * 1440 && f.dates.get(0).at == time(2027, 2, 1, 8, 0), "ganze Tage ohne den Tag danach");
        check(one("SUMMARY:Alt\nDTSTART;VALUE=DATE:20260201", now) == null && one("SUMMARY:Ab\nSTATUS:CANCELLED\nDTSTART;VALUE=DATE:20270201", now) == null, "Vergangenes und Abgesagtes fehlen");
        check(one("SUMMARY:Läuft\nDTSTART;VALUE=DATE:20261228\nDTEND;VALUE=DATE:20270103", now) != null, "was noch läuft, ist dabei");
        check(days(one("SUMMARY:W\nDTSTART:20250106T160000\nRRULE:FREQ=WEEKLY", now)).equals("2025-01-06T16:00r2"), "wöchentlich");
        check(days(one("SUMMARY:W\nDTSTART:20270106T160000\nRRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE", now)).equals("2027-01-18T16:00r4 2027-01-06T16:00r4"), "zwei Wochentage, alle zwei Wochen: " + days(one("SUMMARY:W\nDTSTART:20270106T160000\nRRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE", now)));
        check(days(one("SUMMARY:J\nDTSTART;VALUE=DATE:20200505\nRRULE:FREQ=YEARLY;BYMONTH=5;BYMONTHDAY=5", now)).equals("2020-05-05T08:00r5"), "jährlich");
        check(days(one("SUMMARY:M\nDTSTART:20270115T090000\nRRULE:FREQ=MONTHLY", now)).equals("2027-01-15T09:00r3"), "monatlich");
        f = one("SUMMARY:M\nDTSTART:20270112T090000\nRRULE:FREQ=MONTHLY;BYDAY=2TU", now);
        check(f.partly && f.dates.size() == 12 && days(f).startsWith("2027-01-12T09:00 2027-02-09T09:00 2027-03-09T09:00"), "zweiter Dienstag im Monat, ein Jahr weit: " + days(f));
        check(days(one("SUMMARY:M\nDTSTART:20270129T090000\nRRULE:FREQ=MONTHLY;BYDAY=-1FR;COUNT=3", now)).equals("2027-01-29T09:00 2027-02-26T09:00 2027-03-26T09:00"), "letzter Freitag");
        check(days(one("SUMMARY:M\nDTSTART:20270131T090000\nRRULE:FREQ=MONTHLY;COUNT=3", now)).equals("2027-01-31T09:00 2027-03-31T09:00 2027-05-31T09:00"), "den 31. gibt es nicht immer");
        check(days(one("SUMMARY:B\nDTSTART:20261221T090000\nRRULE:FREQ=WEEKLY;UNTIL=20270118T080000Z\nEXDATE:20270104T090000", now)).equals("2027-01-11T09:00 2027-01-18T09:00"), "mit Ende und Ausnahme: " + days(one("SUMMARY:B\nDTSTART:20261221T090000\nRRULE:FREQ=WEEKLY;UNTIL=20270118T080000Z\nEXDATE:20270104T090000", now)));
        f = one("SUMMARY:S\nDTSTART;TZID=Europe/Berlin:20270104T090000\nRRULE:FREQ=WEEKLY\nEXDATE;TZID=Europe/Berlin:20270111T090000,20270118T090000", now);
        check(f.dates.get(0).repeat == 2 && f.dates.get(0).skips.size() == 2, "Ausnahmen einer Reihe");
        List<Ics.Found> l = Ics.read(file("UID:a\nSUMMARY:Chor\nDTSTART:20270104T170000\nRRULE:FREQ=WEEKLY", "UID:a\nRECURRENCE-ID:20270111T170000\nSUMMARY:Chor verlegt\nDTSTART:20270112T170000"), now, Z);
        check(l.size() == 2 && l.get(0).dates.get(0).skips.contains(day(2027, 1, 11)) && l.get(1).title.equals("Chor verlegt"), "ein Mal verlegt");
        StringBuilder many = new StringBuilder();
        String[] e = new String[700];
        for (int i = 0; i < e.length; i++) e[i] = "SUMMARY:Tonne " + i + "\nDTSTART;VALUE=DATE:2027" + String.format("%02d%02d", i % 12 + 1, i % 28 + 1);
        int n = 0;
        for (Ics.Found x : Ics.read(file(e), now, Z)) n += x.dates.size();
        check(n == Ics.MOST, "höchstens " + n);
        for (String s : new String[] {"", "BEGIN:VEVENT", file("DTSTART:20271399T999999"), file("SUMMARY:x"), file("DTSTART:20270101T100000\nRRULE:FREQ=SECONDLY;INTERVAL=0"), file("DTSTART:20270102T100000\nRRULE:;;=;FREQ"), file("DTSTART:20270102T100000\nDTEND:20250102T100000")}) Ics.read(s, now, Z);
        check(!Ics.is("Hallo") && Ics.is(file("SUMMARY:x")), "Unlesbares stört nicht");
        // Was die App selbst schreibt, liest sie auch.
        String own = Ics.ics("Zahnarzt; Dr. Müller", time(2027, 1, 20, 9, 0), time(2027, 1, 20, 9, 45), false, "Praxis", "Karte\nmitnehmen", "FREQ=WEEKLY;INTERVAL=2", 0);
        f = Ics.read(own, now, Z).get(0);
        check(f.title.equals("Zahnarzt; Dr. Müller") && f.dates.get(0).span == 45 && f.dates.get(0).repeat == Alarm.FORTNIGHT && f.note.equals("Praxis\nKarte\nmitnehmen"), "hin und zurück");
    }

    static void kita() {
        List<String> none = Collections.emptyList(), sleep = Arrays.asList(Track.SLEEP);
        check(Track.areas(0).contains(Track.KITA) && Track.areas(50).contains(Track.KITA) && !Track.areas(100).contains(Track.KITA), "Kita bis zur Schule");
        check(Track.has("Kita", none, 20) && !Track.has("Kita", sleep, 20) && Track.has("Kita", Arrays.asList(Track.KITA), 20) && Track.has("Speiseplan", sleep, 100), "Auswahl");
        List<String> track = new ArrayList<>(sleep), need = new ArrayList<>(), hidden = new ArrayList<>();
        Track.moved(track, need, hidden);
        check(track.contains(Track.KITA) && hidden.isEmpty(), "wer schon gewählt hatte, sieht die Kita weiter");
        track.clear();
        Track.moved(track, need, hidden);
        check(track.isEmpty() && hidden.isEmpty(), "ohne Auswahl bleibt alles");
        need.add("home");
        Track.moved(track, need, hidden);
        check(hidden.equals(Arrays.asList("Kita", "Speiseplan")), "was ausgeblendet war, bleibt es");
    }

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone(Z));
        storage();
        repeats();
        length();
        files();
        kita();
        System.out.println("Fehler: " + bad);
    }
}
