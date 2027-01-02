package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Ab 6.0.35: Müllkalender und der Kalender für Anfang und Ende. */
public class BinDays {
    static int bad;
    static final ZoneId Z = ZoneId.of("Europe/Berlin");

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) bad++;
    }

    static Thing bin(String title, long at, int weeks) {
        Thing t = new Thing();
        t.kind = Thing.BIN;
        t.title = t.id = title;
        t.at = at;
        t.value = weeks;
        t.state = Bins.guess(title);
        return t;
    }

    static long at(long day, int h, int m) {
        return LocalDate.ofEpochDay(day).atTime(h, m).atZone(Z).toInstant().toEpochMilli();
    }

    static void bins() throws Exception {
        long mon = LocalDate.of(2027, 1, 4).toEpochDay();
        Thing rest = bin("Restmüll", mon + 1, 2), bio = bin("Biotonne", mon + 1, 1);
        ok(Bins.on(rest, mon + 1) && !Bins.on(rest, mon + 8) && Bins.on(rest, mon + 15) && !Bins.on(rest, mon - 13), "alle zwei Wochen, nicht vor dem ersten Tag");
        ok(Bins.next(rest, mon + 2) == mon + 15 && Bins.next(rest, mon + 1) == mon + 1, "nächste Abholung");
        List<Thing> all = new ArrayList<>(Arrays.asList(bio, rest));
        List<Alarm> l = Bins.alarms(all, Bins.USUAL, at(mon, 9, 0), Z);
        ok(l.size() == 1 && l.get(0).at == at(mon, 18, 0) && l.get(0).text.contains("Restmüll") && l.get(0).text.contains("Biotonne"), "erinnert am Abend vorher an beide: " + l.get(0).text);
        Alarm shown = l.get(0);
        shown.first = shown.at;
        ok(Bins.alarms(all, Bins.OFF, at(mon, 9, 0), Z).isEmpty(), "aus ist aus");
        rest.count = (int) mon + 1;
        ok(shown.stands(Bins.alarms(all, Bins.USUAL, shown.since(), Z), at(mon, 19, 0), Z), "eine Tonne fehlt noch, bleibt stehen");
        bio.count = (int) mon + 1;
        ok(!shown.stands(Bins.alarms(all, Bins.USUAL, shown.since(), Z), at(mon, 19, 0), Z), "alles draußen, Benachrichtigung verschwindet");
        ok(Bins.alarms(all, Bins.USUAL, at(mon, 9, 0), Z).get(0).at == at(mon + 7, 18, 0), "danach die nächste Woche");
        rest.count = bio.count = 0;
        ok(!shown.stands(Bins.alarms(all, Bins.USUAL, shown.since(), Z), at(mon + 2, 7, 0), Z), "nach der Abholung ist es zu spät");
        ok(Bins.alarms(all, Bins.USUAL, at(mon, 18, 0), Z).get(0).at == at(mon + 7, 18, 0), "nicht zweimal");
        Bins.move(rest, mon + 1, mon + 2, mon);
        ok(!Bins.on(rest, mon + 1) && Bins.on(rest, mon + 2) && Bins.on(rest, mon + 15), "Feiertag verschiebt nur dieses Mal: " + rest.log.replace("\n", " "));
        Bins.move(rest, mon + 2, mon + 1, mon);
        ok(Bins.on(rest, mon + 1) && !Bins.on(rest, mon + 2) && rest.log.isEmpty(), "zurück verschoben, nichts bleibt übrig: " + rest.log);
        Bins.move(rest, mon + 15, -1, mon);
        ok(Bins.next(rest, mon + 2) == mon + 29, "fällt aus");
        Thing odd = bin("x", mon, 0);
        odd.log = "+9999999999999\nquatsch\n+" + (mon + 3) + "\n-";
        ok(Bins.next(odd, mon) == mon + 3 && Bins.next(odd, mon + 4) == -1, "Unlesbares stört nicht");
        // Wechsel auf Sommerzeit am 28.03.2027.
        long sun = LocalDate.of(2027, 3, 28).toEpochDay();
        ok(Bins.alarms(Arrays.asList(bin("Papier", sun, 4)), Bins.USUAL, at(sun - 1, 8, 0), Z).get(0).at == at(sun - 1, 18, 0), "Sommerzeit");
        ok(Bins.guess("Gelbe Tonne 240l") == 3 && Bins.guess("Abfuhr: BIOTONNE") == 1 && Bins.guess("Altpapier") == 2 && Bins.guess("Hausmüll") == 0 && Bins.guess("Schadstoffmobil") == 7 && Bins.guess("Weihnachtsbaumabfuhr") == 6, "Art aus dem Namen");
        String ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nSUMMARY:Restmüll\r\nDTSTART;VALUE=DATE:20270105\r\nEND:VEVENT\r\nBEGIN:VEVENT\r\nSUMMARY:Restmüll\r\nDTSTART;VALUE=DATE:20270119\r\nEND:VEVENT\r\nBEGIN:VEVENT\r\nSUMMARY:Gelber Sack\r\nDTSTART:20270107T060000\r\nRRULE:FREQ=WEEKLY;INTERVAL=2\r\nEND:VEVENT\r\nBEGIN:VEVENT\r\nSUMMARY:Restmüll\r\nDTSTART;VALUE=DATE:20261220\r\nEND:VEVENT\r\nEND:VCALENDAR";
        List<Thing> in = Bins.read(Ics.read(ics, LocalDate.ofEpochDay(mon), Z), mon, Z);
        ok(in.size() == 2 && in.get(0).title.equals("Restmüll") && Bins.days(in.get(0), '+').size() == 2 && in.get(1).state == 3 && Bins.days(in.get(1), '+').size() > 20, "Kalenderdatei: " + in.size());
        Thing mine = bin("Schwarze Tonne", mon, 0);
        mine.text = "Restmüll";
        ok(Bins.same(Arrays.asList(bio, mine), in.get(0)) == mine && Bins.same(Arrays.asList(bio), in.get(1)) == null, "neue Datei trifft die umbenannte Tonne");
        Bins.renew(mine, in.get(0));
        ok(mine.title.equals("Schwarze Tonne") && Bins.next(mine, mon) == mon + 1, "Name bleibt, Tage sind neu");
        Thing ticked = Thing.read(Thing.json(Arrays.asList(rest))).get(0);
        ticked.count = (int) mon + 1;
        Rights kid = Rights.standard(Role.CHILD);
        ok(kid.levels[Rights.BINS] == Rights.TICK && Role.may(Role.CHILD, null, "Mia", rest, ticked), "ein Kind darf abhaken");
        ticked.value = 1;
        ok(!Role.may(Role.CHILD, null, "Mia", rest, ticked) && !Role.may(Role.CHILD, null, "Mia", null, ticked), "aber nichts ändern oder eintragen");
        ok(Homes.KINDS.contains(Thing.BIN) && Rights.area(Thing.BIN) == Rights.BINS && Rights.team(MainActivity.BINS) && Rights.team(BinPage.NAME) && Beta.is(BinPage.NAME), "gehört der Familie, Beta");
    }

    static SpanForm.When when(int day, String from, String to) {
        LocalDate d = LocalDate.of(2027, 1, day);
        return new SpanForm.When(d, d, LocalTime.parse(from), to == null ? null : LocalTime.parse(to), false);
    }

    static LocalDate d(int day) {
        return LocalDate.of(2027, 1, day);
    }

    static void spans() {
        SpanForm.When w = when(4, "10:00", null);
        w.tap(d(8));
        ok(w.from.equals(d(8)) && w.to.equals(d(8)) && w.span() == 0 && w.open, "ein Tipp ist ein Tag ohne Ende");
        w.tap(d(10));
        ok(w.from.equals(d(8)) && w.to.equals(d(10)) && w.span() == 2880 && !w.open, "zweiter Tipp ist der letzte Tag");
        w.start(LocalTime.of(9, 0));
        ok(w.span() == 2880, "geliehenes Ende folgt dem Anfang");
        w.tap(d(12));
        ok(w.from.equals(d(12)) && w.to.equals(d(12)) && w.end == null && w.span() == 0, "dritter Tipp beginnt neu, ohne Ende");
        w.tap(d(6));
        ok(w.from.equals(d(6)) && w.to.equals(d(6)) && w.open, "früherer Tag wird der Anfang");
        w.tap(d(6));
        ok(w.from.equals(d(6)) && !w.open, "zweimal derselbe Tag bleibt ein Tag");
        w = when(4, "18:00", "20:00");
        w.start(LocalTime.of(19, 0));
        ok(w.end.equals(LocalTime.of(21, 0)) && w.span() == 120, "Dauer bleibt");
        w.start(LocalTime.of(23, 0));
        ok(w.end.equals(LocalTime.of(23, 59)) && w.to.equals(d(4)), "nicht von selbst über Mitternacht");
        w = when(4, "20:00", null);
        w.end(LocalTime.of(1, 0));
        ok(w.to.equals(d(5)) && w.span() == 300, "bis nach Mitternacht");
        w = when(4, "10:00", null);
        w.tap(d(5));
        w.tap(d(7));
        w.end(LocalTime.of(16, 0));
        ok(w.span() == 2880 + 360, "mehrere Tage mit Uhrzeit am Ende");
        w.whole = true;
        ok(w.span() == 2880, "ganze Tage");
        w.tap(d(9));
        ok(w.span() == 0, "ein ganzer Tag");
        w.tap(d(9).plusDays(400));
        ok(w.from.equals(d(9).plusDays(400)) && w.to.equals(w.from) && w.span() <= Appointment.LONGEST, "länger als ein Jahr geht nicht");
    }

    public static void main(String[] x) throws Exception {
        bins();
        spans();
        System.out.println("Fehler: " + bad);
    }
}
