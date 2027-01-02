package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Kalender, Geburtstage und Geschenkliste. */
public class Calendars {
    static int bad;
    static final ZoneId Z = ZoneId.of("Europe/Berlin");

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) bad++;
    }

    static long day(int y, int m, int d) {
        return LocalDate.of(y, m, d).toEpochDay();
    }

    static long time(int y, int m, int d, int h) {
        return ZonedDateTime.of(y, m, d, h, 0, 0, 0, Z).toInstant().toEpochMilli();
    }

    static Store store(int id) {
        Store s = new Store(new android.content.Context(new android.content.SharedPreferences()), id);
        s.role = Role.PARENT;
        return s;
    }

    static Thing thing(String kind, String title, long at) {
        Thing t = new Thing();
        t.kind = kind;
        t.id = title;
        t.title = title;
        t.at = at;
        return t;
    }

    /** Ein Eintrag je Schließzeit und Ferien, Notizen nur auf Wunsch. */
    static void feasts() {
        int[][] easter = {{2024, 3, 31}, {2025, 4, 20}, {2026, 4, 5}, {2027, 3, 28}, {2028, 4, 16}, {2029, 4, 1}, {2035, 3, 25}, {2038, 4, 25}, {2049, 4, 18}, {2076, 4, 19}};
        for (int[] x : easter) check(Feast.easter(x[0]).equals(LocalDate.of(x[0], x[1], x[2])), "Ostern " + x[0] + ": " + Feast.easter(x[0]));
        // Anzahl 2027 je Land samt Oster- und Pfingstsonntag, nach der Übersicht des DGB.
        String[] n = {"BW 14", "BY 16", "BE 12", "BB 12", "HB 12", "HH 12", "HE 12", "MV 13", "NI 12", "NW 13", "RP 13", "SL 14", "SN 14", "ST 13", "SH 12", "TH 14"};
        for (String x : n) check(Feast.year(x.substring(0, 2), 2027).size() == Integer.parseInt(x.substring(3)), x + ": " + Feast.year(x.substring(0, 2), 2027).size());
        check(Feast.year("", 2027).size() == 11, "bundesweit neun und zwei Sonntage");
        check(Feast.on("SN", day(2027, 11, 17)) != null && Feast.on("SN", day(2028, 11, 22)) != null && Feast.on("SN", day(2029, 11, 21)) != null, "Buß- und Bettag");
        check(Feast.on("NW", day(2027, 5, 27)).name.equals("Fronleichnam") && Feast.on("NW", day(2028, 6, 15)) != null && Feast.on("TH", day(2027, 5, 27)) == null && Feast.on("", day(2027, 1, 1)) == null, "Fronleichnam, teilweise zählt nicht als frei");
        check(Feast.on("BE", day(2028, 6, 17)) != null && Feast.on("BE", day(2027, 6, 17)) == null && Feast.on("BE", day(2025, 5, 8)) != null, "Berlin einmalig");
        java.util.Map<Long, Feast.Day> m = Feast.between(Arrays.asList("BY", "HE"), day(2026, 12, 20), day(2027, 8, 31));
        check(m.get(day(2026, 12, 25)).name.equals("1. Weihnachtstag") && m.get(day(2027, 1, 6)).name.equals("Heilige Drei Könige (Bayern)") && m.get(day(2027, 5, 27)).name.equals("Fronleichnam") && m.get(day(2027, 8, 15)).name.equals("Mariä Himmelfahrt (Bayern), nicht überall"), "zwei Länder: " + m.get(day(2027, 8, 15)).name);
        List<Agenda.Line> l = new ArrayList<>();
        Agenda.feasts(l, m);
        check(l.size() == m.size() && Agenda.ics(l, 0).contains("DTSTART;VALUE=DATE:20270106") && Agenda.csv(l).contains("\"Ostermontag\";\"Feiertag\""), "Feiertage im Export");
        Thing land = thing(Thing.LAND, "", 0), lesson = thing(Thing.SCHOOL, "", 0);
        land.text = "NW";
        lesson.text = "Mathe";
        lesson.state = 4;
        // Donnerstag, 27.5.2027 ist Fronleichnam.
        check(Life.nextSchool(Arrays.asList(land, lesson), day(2027, 5, 26)) == -1, "kein Packen vor dem Feiertag");
        check(Life.nextSchool(Arrays.asList(lesson), day(2027, 5, 26)) == day(2027, 5, 27), "ohne Bundesland wie bisher");
    }

    static void exports() {
        Store kid = store(0), home = store(Homes.BASE);
        Thing shut = thing(Thing.CLOSED, "Brückentage", day(2027, 1, 4)), oma = thing(Thing.BIRTH, "Oma", day(1950, 1, 3)), date = thing(Thing.DATE, "=Möbel; holen", time(2027, 1, 12, 15));
        shut.count = 2;
        oma.log = "0\nRote Handschuhe";
        date.log = "120\nAnhänger";
        kid.things.add(shut);
        home.things.add(oma);
        home.things.add(date);
        long from = day(2027, 1, 1), to = day(2027, 1, 31);
        List<Dates.Row> rows = new ArrayList<>(Dates.span(kid, "Mia", from, to, Z));
        rows.addAll(Dates.span(home, null, from, to, Z));
        Dates.sort(rows, Z);
        Holidays.Span ferien = new Holidays.Span("Weihnachtsferien", day(2026, 12, 23), day(2027, 1, 6), null);
        List<Object[]> free = Arrays.asList(new Object[] {ferien, "Mia"}, new Object[] {ferien, "Ben"});
        List<Agenda.Line> l = Agenda.lines(rows, free, from, to, false, Z);
        check(l.size() == 4 && l.get(0).who.equals("Mia, Ben") && l.get(0).from == from && l.get(0).to == day(2027, 1, 6), "Ferien einmal für beide Kinder, gekürzt auf den Zeitraum");
        check(l.get(1).title.equals("Oma") && l.get(1).note.equals("wird 77 Jahre alt"), "Geburtstag ohne Notiz: " + l.get(1).note);
        check(l.get(2).to == l.get(2).from + 1, "zwei Schließtage, ein Eintrag");
        String csv = Agenda.csv(l), all = Agenda.csv(Agenda.lines(rows, free, from, to, true, Z));
        check(csv.startsWith("\uFEFFVon;Bis;Uhrzeit;") && csv.split("\r\n").length == 5 && csv.contains("12.01.2027;12.01.2027;15:00;\"'=Möbel; holen\";\"Termin\";\"Alle\";"), "Tabelle: " + csv);
        check(!csv.contains("Handschuhe") && !csv.contains("Anhänger") && all.contains("Rote Handschuhe") && all.contains("Anhänger"), "Notizen nur auf Wunsch");
    }

    /** Lautstärken wie von einem Mikrofon, zehn je Sekunde. */
    static void silence() {
        Quiet q = new Quiet(0);
        int t = 0;
        for (; q.left(t) > 0 && t < 20_000; t += 100) q.level(150, t);
        check(t == 5000 && !q.any(), "nie etwas gesagt, still nach " + t);
        q = new Quiet(0);
        for (t = 0; q.left(t) > 0 && t < 20_000; t += 100) q.level(t < 300 ? 9000 : 150, t);
        check(t == 5000 && !q.any(), "das Klicken am Anfang ist keine Stimme");
        // Zehn Sekunden sprechen, mit kurzen Pausen zwischen den Wörtern, danach Rauschen.
        q = new Quiet(0);
        for (t = 0; t < 10_000; t += 100) q.level(t % 700 < 400 ? 6000 : 300, t);
        check(q.left(t) >= 4 && q.any(), "Sprechen hält die Aufnahme an");
        int end = t;
        for (; q.left(t) > 0 && t < 40_000; t += 100) q.level(300, t);
        check(t - end >= 4500 && t - end <= 5100, "endet fünf Sekunden nach dem letzten Wort: " + (t - end));
        // Ein Lüfter ist laut, aber gleichmäßig.
        q = new Quiet(0);
        for (t = 0; q.left(t) > 0 && t < 40_000; t += 100) q.level(2000 + t / 100 % 5 * 60, t);
        check(t < 15_000, "gleichmäßiges Rauschen zählt nicht als Stimme: " + t);
        for (int i = 0; i < 20; i++, t += 100) q.level(9000, t);
        check(q.left(t) == 5, "Stimme über dem Rauschen");
        q = new Quiet(0);
        for (t = 0; t < 30_000; t += 100) q.level(t % 4000 < 300 ? 1500 : 100, t);
        check(q.left(t) > 0, "leise Stimme alle vier Sekunden");
    }

    public static void main(String[] args) {
        feasts();
        LocalDate now = LocalDate.of(2026, 12, 29);
        check(Dates.first(now).equals(LocalDate.of(2023, 1, 1)) && Dates.last(now).equals(LocalDate.of(2036, 12, 31)), "drei Jahre zurück, zehn voraus");
        for (int mode = 1; mode <= 4; mode++) {
            LocalDate d = now;
            int n = 0;
            for (LocalDate x; (x = Almanac.step(mode, d, 1, now)) != null && n < 2000; n++) d = x;
            LocalDate end = Almanac.range(mode, d)[1];
            check(!end.isBefore(Dates.last(now)) && n > 5, "vorwärts bis zum Ende, Ansicht " + mode + ": " + end);
            d = now;
            n = 0;
            for (LocalDate x; (x = Almanac.step(mode, d, -1, now)) != null && n < 2000; n++) d = x;
            LocalDate from = Almanac.range(mode, d)[0];
            check(!from.isAfter(Dates.first(now)) && n > 2, "zurück bis zum Anfang, Ansicht " + mode + ": " + from);
        }

        Appointment a = new Appointment();
        a.at = time(2026, 1, 31, 9);
        a.repeat = 3;
        List<Long> l = Dates.times(a, day(2026, 1, 1), day(2026, 12, 31), Z);
        check(l.size() == 12 && l.get(1) == time(2026, 2, 28, 9) && l.get(2) == time(2026, 3, 31, 9), "monatlich am 31.");
        a.at = time(2025, 10, 20, 9);
        a.repeat = 2;
        l = Dates.times(a, day(2026, 3, 23), day(2026, 4, 5), Z);
        check(l.equals(Arrays.asList(time(2026, 3, 23, 9), time(2026, 3, 30, 9))), "wöchentlich über die Zeitumstellung");
        check(Dates.times(a, day(2023, 1, 1), day(2025, 10, 19), Z).isEmpty(), "nichts vor dem ersten Mal");
        a.repeat = 1;
        check(Dates.times(a, day(2036, 1, 1), day(2036, 12, 31), Z).size() == 366, "täglich in zehn Jahren");
        a.repeat = 0;
        check(Dates.times(a, day(2025, 10, 20), day(2025, 10, 20), Z).size() == 1 && Dates.times(a, day(2025, 10, 21), day(2025, 10, 22), Z).isEmpty(), "einmalig");

        check(Birthdays.in(day(2020, 2, 29), 2027) == day(2027, 2, 28) && Birthdays.in(day(2020, 2, 29), 2028) == day(2028, 2, 29), "29. Februar");
        check(Birthdays.next(day(1950, 1, 3), day(2026, 12, 29)) == day(2027, 1, 3) && Birthdays.next(day(1950, 12, 29), day(2026, 12, 29)) == day(2026, 12, 29), "nächster Geburtstag");
        Store home = store(Homes.BASE), kid = store(1);
        Thing oma = thing(Thing.BIRTH, "Oma", day(1950, 1, 3)), opa = thing(Thing.BIRTH, "Opa", day(2000, 7, 1));
        opa.state = 1;
        Birthdays.details(oma, Arrays.asList(1, 0), "Rote Handschuhe");
        Birthdays.details(opa, Collections.emptyList(), "");
        check(Birthdays.leads(oma).equals(Arrays.asList(0, 1)) && Birthdays.note(oma).equals("Rote Handschuhe") && Birthdays.leads(opa).isEmpty(), "Angaben");
        home.things.add(oma);
        home.things.add(opa);
        List<Dates.Row> r = Dates.span(home, null, day(2027, 1, 1), day(2027, 12, 31), Z);
        check(r.size() == 2 && r.get(0).title.equals("Oma") && r.get(0).below.contains("77") && r.get(0).below.contains("Handschuhe") && r.get(1).below.isEmpty(), "Alter nur mit Jahr");
        check(Dates.span(home, null, day(2023, 1, 1), day(2036, 12, 31), Z).size() == 28, "in jedem Jahr");
        home.role = Role.CHILD;
        check(!Dates.span(home, null, day(2027, 1, 1), day(2027, 12, 31), Z).get(0).below.contains("Handschuhe"), "Kind sieht die Notiz nicht");
        boolean leak = false;
        for (Find.Hit h : Find.all(home, Z)) leak |= h.below.contains("Handschuhe");
        check(!leak && Find.all(home, Z).size() == 2, "Suche verrät die Notiz dem Kind nicht");
        home.role = Role.PARENT;
        kid.hasBirthDay = true;
        kid.settings.birthDay = day(2025, 5, 5);
        r = Dates.span(kid, "Mila", day(2023, 1, 1), day(2027, 12, 31), Z);
        check(r.size() == 3 && r.get(0).below.equals("Tag der Geburt") && r.get(1).below.equals("wird 1 Jahr alt") && r.get(2).below.equals("wird 2 Jahre alt"), "Kind ab der Geburt");
        List<Alarm> x = Birthdays.alarms(oma, time(2026, 12, 29, 12), Z);
        check(x.size() == 2 && x.get(0).at == time(2027, 1, 3, 9) && x.get(1).at == time(2027, 1, 2, Life.EVENING), "Erinnerungen");
        x = Birthdays.alarms(oma, time(2027, 1, 3, 10), Z);
        check(x.size() == 2 && x.get(0).at == time(2028, 1, 3, 9) && x.get(1).at == time(2028, 1, 2, Life.EVENING), "danach erst im nächsten Jahr");
        check(Birthdays.heard("am Freitag hat Oma Geburtstag") && !Birthdays.heard("Geburtstagsfeier bei Tim"), "Geburtstag gehört");
        for (String s : new String[] {"hat Oma Geburtstag", "Oma hat Geburtstag", "Geburtstag von Oma", "Geburtstag Oma", "Oma Geburtstag."}) check(Birthdays.name(s).equals("Oma"), "Name aus „" + s + "“: " + Birthdays.name(s));

        Thing shut = thing(Thing.CLOSED, "Brückentag", day(2026, 12, 30));
        shut.count = 5;
        kid.things.add(shut);
        Thing done = thing(Thing.TASK, "Mathe", day(2024, 3, 4));
        done.state = 1;
        done.count = 1;
        kid.things.add(done);
        r = Dates.span(kid, "Mila", day(2027, 1, 1), day(2027, 1, 31), Z);
        check(r.size() == 3 && r.get(0).kind.equals("Schließtage"), "Schließtage über den Jahreswechsel");
        r = Dates.span(kid, "Mila", day(2024, 1, 1), day(2024, 12, 31), Z);
        check(r.size() == 1 && r.get(0).title.equals("✓ Mathe"), "Vergangenes bleibt sichtbar");
        Rights hide = new Rights();
        hide.set(Rights.DAYCARE, Rights.HIDE);
        hide.set(Rights.EXAMS, Rights.HIDE);
        hide.set(Rights.FAMILY_DATES, Rights.HIDE);
        kid.role = home.role = Role.OWN;
        kid.rights = home.rights = hide;
        check(Dates.span(kid, "Mila", day(2024, 1, 1), day(2024, 12, 31), Z).isEmpty() && Dates.span(home, null, day(2027, 1, 1), day(2027, 12, 31), Z).isEmpty(), "Rechte gelten auch im Kalender");

        // Geschenke
        Store s = store(1);
        Thing g = thing(Thing.GIFT, "Laufrad", 0);
        g.text = "Weihnachten";
        g.log = "Oma\nrot";
        s.things.add(g);
        s.things.add(thing(Thing.WISH, "Puppe", 0));
        check(GiftPage.who(g).equals("Oma") && GiftPage.note(g).equals("rot") && GiftPage.by(s.things, false).size() == 1 && GiftPage.by(s.things, true).isEmpty(), "Geschenk lesen");
        for (int role : new int[] {Role.PARENT, Role.CARER, Role.CHILD, Role.VIEWER}) {
            s.role = role;
            boolean sees = role == Role.PARENT || role == Role.CARER;
            boolean found = false;
            for (Find.Hit h : Find.all(s, Z)) found |= h.title.equals("Laufrad");
            check(s.sees(Rights.GIFTS) == sees && s.opens(MainActivity.GIFTS) == sees && s.shows("Geschenkliste") == sees && s.can(Rights.GIFTS) == sees && found == sees && s.backup().contains("Laufrad") == sees && s.hidden().contains(Thing.GIFT) != sees, "Geschenkliste für Rolle " + role);
            check(s.backup().contains("Puppe"), "Wunschliste bleibt in der Sicherung");
        }
        for (String old : new String[] {"", "free=3", "wishes=3"}) check(Rights.read(old).levels[Rights.GIFTS] == Rights.HIDE, "ältere Rollen geben die Geschenke nicht frei");
        check(!Role.may(Role.CHILD, null, "Mila", null, g) && Role.may(Role.CARER, null, "Oma", null, g), "nur Eltern und Großeltern tragen ein");
        check(!Hand.gives(new HashSet<>(Arrays.asList("diary", "dates", "school", "chores", "")), g), "Betreuung bekommt keine Geschenke");
        check(ParentLock.GIFTS.equals(ParentLock.area(MainActivity.GIFTS)), "eigene Sperre");
        about();
        exports();
        silence();
        System.out.println("Fehler: " + bad);
    }

    /** Vorlieben und Notizen: beim Kind, bei Personen der Familie, mit eigenem Recht. */
    private static void about() {
        Thing oma = Person.make("Oma", Role.CARER, ""), tim = Person.make("Tim", Role.CHILD, "");
        List<Thing> home = new ArrayList<>(java.util.Arrays.asList(oma, tim, note(Thing.TRAIT, "Garten", oma.id), note(Thing.TRAIT, "Kaffee oder Tee", oma.id), note(Thing.TRAIT, "Lieblingsfarbe", tim.id)));
        List<Thing> l = AboutPage.of(home, oma);
        check(l.size() == 2 && l.get(0).title.equals("Kaffee oder Tee") && AboutPage.of(home, tim).size() == 1 && AboutPage.ideas(tim) == AboutPage.KIDS, "Notizen je Person, Vorschläge zuerst");
        check(AboutPage.emoji("Garten").equals("📝") && AboutPage.emoji("Lieblingsblumen").equals("💐"), "Bild zur Notiz");
        Thing kid = note(Thing.LIKES, "Das tröstet", ""), food = note(Thing.LIKES, "Lieblingsfarbe", "");
        Store s = store(1);
        s.things.addAll(java.util.Arrays.asList(food, kid));
        check(AboutPage.sitter(s).isEmpty() && !Hand.gives(java.util.Collections.singleton(Hand.DIARY), kid), "ohne Freigabe sieht die Betreuung nichts");
        kid.state = AboutPage.SHARED;
        check(AboutPage.sitter(s).size() == 1 && AboutPage.sitter(s).get(0).startsWith("Das tröstet: "), "Babysitter-Ansicht");
        java.util.Set<String> diary = java.util.Collections.singleton(Hand.DIARY), school = java.util.Collections.singleton(Hand.SCHOOL);
        check(Hand.gives(diary, kid) && !Hand.gives(school, kid) && !Hand.gives(diary, home.get(2)), "Übergabe nur mit dem Tagebuch, nie Notizen zu Erwachsenen");
        check(Hand.rights(diary).levels[Rights.ABOUT] == Rights.SEE && Hand.rights(diary).levels[Rights.NOTE] == Rights.EDIT && !Hand.takes(diary, Thing.LIKES), "Betreuung liest nur");
        check(Rights.standard(Role.CHILD).levels[Rights.ABOUT] == Rights.HIDE && !Role.may(Role.CARER, "Oma", null, kid) && Role.may(Role.PARENT, "Mama", null, kid), "Wer notieren darf");
        check(Rights.read("sleep=0").levels[Rights.ABOUT] == Rights.HIDE && Rights.read("about=3").levels[Rights.ABOUT] == Rights.EDIT, "Recht lesen");
    }

    private static Thing note(String kind, String title, String who) {
        Thing t = new Thing();
        t.kind = kind;
        t.id = title + who;
        t.title = title;
        t.text = "x";
        t.log = who;
        return t;
    }
}
