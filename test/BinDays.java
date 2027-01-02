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

    static void calendars() {
        long today = LocalDate.of(2027, 1, 4).toEpochDay();
        Thing home = bin("Restmüll", today + 1, 0), oma = bin("Restmüll", today + 2, 0), file = bin("Restmüll", today + 3, 0);
        oma.id = "oma";
        home.text = oma.text = file.text = "Restmüll 120 Liter";
        Bins.cal(oma, " Oma\nErna ");
        home.log = "+" + (today + 1);
        oma.log = "+" + (today + 2);
        file.log = "+" + (today + 3);
        List<Thing> all = new ArrayList<>(Arrays.asList(oma, home));
        ok(Bins.cal(oma).equals("Oma Erna") && Bins.source(oma).equals("Restmüll 120 Liter") && Bins.cal(home).isEmpty() && home.text.equals("Restmüll 120 Liter"), "Name des Kalenders in der zweiten Zeile, der erste bleibt wie bisher");
        ok(Bins.cals(all).equals(Arrays.asList("", "Oma Erna")) && Bins.of(all, "oma erna").equals(Collections.singletonList(oma)), "zwei Kalender, Zuhause zuerst");
        ok(!Bins.key(home).equals(Bins.key(oma)) && Bins.name(oma).contains("(Oma Erna)") && !Bins.name(home).contains("("), "gleiche Tonne, zwei Filter: " + Bins.name(oma));
        ok(Bins.same(all, file) == home, "Datei ohne Namen trifft nur den ersten");
        Bins.cal(file, "Oma Erna");
        ok(Bins.same(all, file) == oma, "Datei für Oma trifft nur Oma");
        Bins.renew(oma, file, today);
        ok(Bins.on(oma, today + 3) && !Bins.on(oma, today + 2) && Bins.on(home, today + 1) && Bins.cal(oma).equals("Oma Erna"), "neue Datei lässt den anderen Kalender in Ruhe");
        Bins.cal(file, "Ferienwohnung");
        ok(Bins.same(all, file) == null, "neuer Kalender überschreibt nichts");
        long nov = at(LocalDate.of(2027, 11, 8).toEpochDay(), 9, 0);
        Bins.days(home, new TreeSet<>(Arrays.asList(LocalDate.of(2028, 3, 1).toEpochDay())), new TreeSet<>(), LocalDate.of(2027, 11, 8).toEpochDay());
        List<Alarm> l = Bins.yearly(all, nov, Z);
        ok(l.size() == 1 && l.get(0).title.contains("Oma Erna") && !l.get(0).title.contains("Zuhause"), "Jahreshinweis nennt den Kalender, der fehlt: " + l.get(0).title);
        Bins.rename(all, "Oma Erna", "Opa");
        ok(Bins.cals(all).equals(Arrays.asList("", "Opa")) && Bins.source(oma).equals("Restmüll 120 Liter"), "umbenannt");
        Bins.rename(all, "Opa", "");
        ok(Bins.cals(all).equals(Arrays.asList("")), "zusammengelegt");
    }

    static void bins() throws Exception {
        long mon = LocalDate.of(2027, 1, 4).toEpochDay();
        Thing rest = bin("Restmüll", mon + 1, 2), bio = bin("Biotonne", mon + 1, 1);
        ok(Bins.on(rest, mon + 1) && !Bins.on(rest, mon + 8) && Bins.on(rest, mon + 15) && !Bins.on(rest, mon - 13), "alle zwei Wochen, nicht vor dem ersten Tag");
        ok(Bins.only(Arrays.asList(bio, rest), Bins.key(rest)).equals(Collections.singletonList(rest)) && Bins.only(Arrays.asList(bio, rest), "").size() == 2, "nur die gewählte Tonne, sonst alle");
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
        ok(Bins.last(rest, mon + 5) == mon + 1 && Bins.last(rest, mon + 16) == mon + 15 && Bins.last(rest, mon) == -1, "zuletzt abgeholt");
        Thing missed = bin("Papier", mon, 4);
        missed.count = (int) mon;
        Bins.again(missed, mon + 3, mon + 1);
        ok(Bins.on(missed, mon + 3) && Bins.on(missed, mon + 28) && Bins.alarms(Arrays.asList(missed), Bins.USUAL, at(mon + 1, 9, 0), Z).get(0).at == at(mon + 2, 18, 0), "nicht abgeholt, kommt noch einmal mit Erinnerung");
        ok(Bins.waste("Abfuhr Restmüll") && Bins.waste("Gelber Sack") && Bins.waste("Papiertonne") && !Bins.waste("Möbel abholen") && !Bins.waste("Zahnarzt bei Dr. Müller") && !Bins.waste("Zahnarzt") && !Bins.waste("Papiere beim Amt") && !Bins.waste("Biologie"), "Müllabfuhr am Namen erkannt");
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
        java.util.TreeSet<Long> past = Bins.days(mine, '+');
        past.add(mon - 3);
        Bins.days(mine, past, new java.util.TreeSet<>(), mon);
        Bins.renew(mine, in.get(0), mon);
        ok(Bins.last(mine, mon) == mon - 3, "frühere Abholungen bleiben nach einer neuen Datei");
        List<Agenda.Line> out = new java.util.ArrayList<>();
        Agenda.bins(out, Arrays.asList(bin("Papier", mon, 4)), mon, mon + 30);
        ok(out.size() == 2 && out.get(1).from == mon + 28 && Agenda.ics(out, 0).contains("SUMMARY:Papier") && Agenda.ics(out, 0).contains("DESCRIPTION:Müllabfuhr") && Agenda.csv(out).contains("\"Papier\";\"Müllabfuhr\""), "Müllabfuhr im Export");
        ok(mine.title.equals("Schwarze Tonne") && Bins.next(mine, mon) == mon + 1, "Name bleibt, Tage sind neu");
        String van = "BEGIN:VCALENDAR\r\n";
        String[][] stops = {{"20270105", "Biotonne", "Musterstadt", "Biotonne nicht vergessen!"}, {"20270119", "Restabfall", "Musterstadt", "Restabfall nicht vergessen!"},
                {"20270225", "Schadstoffmobil", "Am Markt 7, Musterstadt, Musterstadt", "Schadstoffmobil (16:00 bis 17:15 Uhr, Am Markt 7, Musterstadt, Musterstadt) nicht vergessen!"},
                {"20270225", "Schadstoffmobil", "Lindenweg / Feldstr., Musterstadt", "Schadstoffmobil (15:15 bis 15:45 Uhr, Lindenweg / Feldstr., Musterstadt) nicht vergessen!"}};
        for (String[] x : stops) van += "BEGIN:VEVENT\r\nDTSTART;VALUE=DATE:" + x[0] + "\r\nLOCATION:" + x[2].replace(",", "\\,") + "\r\nDESCRIPTION:" + x[3].replace(",", "\\,") + "\r\nSUMMARY:" + x[1] + "\r\nEND:VEVENT\r\n";
        List<Thing> got = Bins.read(Ics.read(van + "END:VCALENDAR", LocalDate.ofEpochDay(mon), Z), mon, Z);
        long feb = LocalDate.of(2027, 2, 25).toEpochDay();
        Thing mobil = got.get(2);
        String both = "15:15 bis 15:45 Uhr, Lindenweg / Feldstr., Musterstadt\n16:00 bis 17:15 Uhr, Am Markt 7, Musterstadt";
        ok(Bins.note(mobil, feb).equals(both) && !got.get(0).log.contains("=") && !got.get(1).log.contains("="), "Ort und Uhrzeit: " + Bins.note(mobil, feb));
        ok(Bins.alarms(Arrays.asList(mobil), Bins.USUAL, at(feb - 1, 9, 0), Z).get(0).text.contains("Am Markt 7"), "Ort in der Erinnerung");
        Bins.move(mobil, feb, feb + 1, mon);
        ok(Bins.note(mobil, feb).isEmpty() && Bins.note(mobil, feb + 1).equals(both) && Bins.next(mobil, mon) == feb + 1, "Ort zieht mit um");
        Bins.renew(mobil, Bins.read(Ics.read(van + "END:VCALENDAR", LocalDate.ofEpochDay(mon), Z), mon, Z).get(2), mon);
        ok(Bins.note(mobil, feb).equals(both) && Bins.on(mobil, feb), "neue Datei bringt ihn mit");
        Bins.note(mobil, feb, "");
        ok(Bins.note(mobil, feb).isEmpty() && Bins.on(mobil, feb), "Hinweis gelöscht, Tag bleibt");
        Thing year = bin("Restmüll", LocalDate.of(2027, 1, 5).toEpochDay(), 0), weekly = bin("Papier", mon, 4);
        year.log = "+" + LocalDate.of(2027, 1, 5).toEpochDay() + "\n+" + LocalDate.of(2027, 12, 28).toEpochDay() + "\n+" + LocalDate.of(2028, 1, 4).toEpochDay();
        List<Thing> both2 = Arrays.asList(year, weekly);
        ok(Bins.missing(both2, LocalDate.of(2027, 10, 31)) == 0 && Bins.missing(both2, LocalDate.of(2027, 11, 1)) == 2028 && Bins.missing(both2, LocalDate.of(2028, 2, 1)) == 2028 && Bins.missing(both2, LocalDate.of(2028, 3, 1)) == 0 && Bins.missing(both2, LocalDate.of(2027, 1, 20)) == 0 && Bins.missing(Arrays.asList(weekly), LocalDate.of(2027, 11, 1)) == 0, "Kalender für das neue Jahr fehlt");
        long oct = LocalDate.of(2027, 10, 4).toEpochDay();
        List<Alarm> hint = Bins.yearly(both2, at(oct, 9, 0), Z);
        ok(hint.size() == 1 && hint.get(0).at == at(LocalDate.of(2027, 11, 6).toEpochDay(), 10, 0) && Bins.yearly(both2, hint.get(0).at, Z).get(0).at == at(LocalDate.of(2027, 11, 13).toEpochDay(), 10, 0), "samstags ab November, jede Woche");
        ok(hint.get(0).stands(Bins.yearly(both2, hint.get(0).at - 1, Z), hint.get(0).at, Z) || hint.get(0).first == 0, "steht noch");
        Thing neu = bin("Restmüll", LocalDate.of(2028, 1, 11).toEpochDay(), 0);
        neu.text = "Restmüll";
        neu.log = "+" + neu.at + "\n+" + LocalDate.of(2028, 12, 27).toEpochDay();
        Bins.renew(year, neu, LocalDate.of(2027, 11, 6).toEpochDay());
        ok(Bins.on(year, LocalDate.of(2027, 12, 28).toEpochDay()) && Bins.on(year, neu.at) && Bins.yearly(both2, at(oct + 40, 9, 0), Z).isEmpty() == false && Bins.yearly(both2, at(oct + 40, 9, 0), Z).get(0).at > at(LocalDate.of(2028, 10, 31).toEpochDay(), 0, 0), "neue Datei lässt den Rest des alten Jahres stehen, der Hinweis ruht bis zum nächsten November");
        Thing ticked = Thing.read(Thing.json(Arrays.asList(rest))).get(0);
        ticked.count = (int) mon + 1;
        Rights kid = Rights.standard(Role.CHILD);
        ok(kid.levels[Rights.BINS] == Rights.TICK && Role.may(Role.CHILD, null, "Mia", rest, ticked), "ein Kind darf abhaken");
        ticked.value = 1;
        ok(!Role.may(Role.CHILD, null, "Mia", rest, ticked) && !Role.may(Role.CHILD, null, "Mia", null, ticked), "aber nichts ändern oder eintragen");
        ok(Homes.KINDS.contains(Thing.BIN) && Rights.area(Thing.BIN) == Rights.BINS && Rights.team(MainActivity.BINS) && Rights.team(BinPage.NAME) && !Beta.is(BinPage.NAME), "gehört der Familie, nicht mehr Beta");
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

    static void find() {
        long t = LocalDate.of(2027, 1, 4).toEpochDay();
        List<DateFind.Hit> all = new ArrayList<>();
        for (int i = -7; i <= 28; i += 7) all.add(new DateFind.Hit(t + i, "Restmüll Müllabfuhr Müllkalender", null));
        all.add(new DateFind.Hit(t + 2, "Zahnarzt Papa", null));
        List<DateFind.Hit> l = DateFind.search(all, " müllABFUHR ", t);
        ok(l.size() == 6 && l.get(0).day == t && l.get(4).day == t + 28 && l.get(5).day == t - 7, "jede Abholung, erst kommende, dann vergangene");
        ok(DateFind.search(all, "müll februar", t).size() == 1 && DateFind.search(all, "papa 6.1.2027", t).size() == 1 && DateFind.search(all, "mittwoch", t).size() == 1, "auch nach Tag und Monat");
        ok(DateFind.search(all, "", t).isEmpty() && DateFind.search(all, "müll papa", t).isEmpty(), "alle Wörter müssen passen");
    }

    public static void main(String[] x) throws Exception {
        calendars();
        bins();
        spans();
        find();
        System.out.println("Fehler: " + bad);
    }
}
