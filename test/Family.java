package app.zwergentakt;

import android.content.*;
import java.time.*;
import java.util.*;

/** Familienalltag: allgemeine Einträge, Abgleich, Erinnerungen, Alter und Kinder ohne Schläfchen. */
public class Family {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static Store n() {
        return new Store(new Context(new SharedPreferences()));
    }

    static Thing t(String kind, String title, long at, int count, double value) {
        Thing t = new Thing();
        t.kind = kind;
        t.title = title;
        t.at = at;
        t.count = count;
        t.value = value;
        return t;
    }

    public static void main(String[] x) throws Exception {
        ZoneId z = ZoneId.systemDefault();
        long today = LocalDate.now(z).toEpochDay();
        Store a = n(), b = n();
        a.hasBirthDay = true;
        a.settings.birthDay = today - 2000;
        String[] kinds = {Thing.HABIT, Thing.POTTY, Thing.ROUTINE, Thing.WORD, Thing.QUOTE, Thing.PACK, Thing.CLOSED, Thing.PICKUP, Thing.TASK, Thing.CHORE, Thing.REWARD, Thing.MONEY, Thing.ALLOWANCE, Thing.MEDIA, Thing.LIMIT, Thing.INFO, "neueArt"};
        for (String k : kinds) a.things.add(t(k, "Titel " + k + " äöß\"", today, 1, 2));
        a.things.get(2).text = "🌞 Aufstehen\n🪥 Zähne putzen";
        a.save();
        Store again = n();
        again.restore(a.backup());
        ok(again.things.size() == kinds.length && again.things.get(2).content().equals(a.things.get(2).content()), "Sicherung mit allen Arten");
        b.merge(a.share());
        Thread.sleep(3);
        ok(b.things.size() == kinds.length && b.share().equals(a.share()), "Abgleich mit allen Arten, auch unbekannten");
        Life.toggle(Life.of(b.things, Thing.HABIT).get(0), today);
        b.things.removeIf(t -> t.kind.equals(Thing.POTTY));
        b.save();
        a.merge(b.share());
        ok(a.things.size() == kinds.length - 1 && Life.done(Life.of(a.things, Thing.HABIT).get(0), today), "Haken und Loeschen kommen an");

        // Beide legen denselben Montag an.
        Thing m1 = Life.single(a, Thing.SCHOOL, "1"), m2 = Life.single(b, Thing.SCHOOL, "1");
        m1.state = m2.state = 1;
        m1.text = "Mathe";
        m2.text = "Deutsch";
        Life.put(a, m1);
        a.save();
        Thread.sleep(3);
        Life.put(b, m2);
        b.save();
        a.merge(b.share());
        b.merge(a.share());
        ok(Life.of(a.things, Thing.SCHOOL).size() == 1 && Life.of(a.things, Thing.SCHOOL).get(0).text.equals("Deutsch") && a.share().equals(b.share()), "ein Montag auf zwei Handys");
        // Der Abgleich ersetzt das Objekt, während ein Dialog offen ist.
        Life.single(b, Thing.SCHOOL, "1").text = "Sport";
        b.save();
        a.merge(b.share());
        m1.text = "Kunst";
        Life.put(a, m1);
        a.save();
        b.merge(a.share());
        ok(Life.of(b.things, Thing.SCHOOL).size() == 1 && Life.of(b.things, Thing.SCHOOL).get(0).text.equals("Kunst"), "offener Dialog legt nichts doppelt an");
        String before = a.share();
        for (String bad : new String[] {"\"state\":1", "\"kind\":\"habit\""}) {
            try {
                a.merge(a.share().replace(bad, bad.contains("state") ? "\"state\":9" : "\"state\":77,\"kind\":\"habit\""));
                ok(false, "ungueltige Angabe angenommen: " + bad);
            } catch (org.json.JSONException e) {
                ok(a.share().equals(before), "ungueltige Angabe abgelehnt");
            }
        }

        Thing h = t(Thing.HABIT, "Vitamin D", 0, 0, 0);
        for (int i = 100; i >= 1; i--) Life.toggle(h, today - i);
        ok(Life.streak(h, today) >= 58 && h.log.split(",").length <= 60, "Haken in Folge, Speicher begrenzt");
        Life.toggle(h, today - 3);
        ok(Life.streak(h, today) == 2, "Luecke beendet die Folge");
        ok(Life.money("2") == 200 && Life.money("2,50") == 250 && Life.money("1.5 €") == 150 && Life.money("0,07") == 7 && Life.money("x") == -1 && Life.money("1,2,3") == -1 && Life.money("") == -1, "Betraege");
        List<Thing> l = new ArrayList<>(Arrays.asList(t(Thing.CHORE, "a", 0, 5, 2), t(Thing.CHORE, "b", 0, 1, 3), t(Thing.REWARD, "c", 0, 1, 10)));
        l.get(1).state = 1;
        ok(Life.stars(l) == 3, "Sterne");
        l = Arrays.asList(t(Thing.MEDIA, "", today, 30, 0), t(Thing.MEDIA, "", today, 15, 0), t(Thing.MEDIA, "", today - 6, 60, 0), t(Thing.MEDIA, "", today - 7, 60, 0));
        ok(Life.media(l, today, today) == 45 && Life.media(l, today - 6, today) == 105, "Medienzeit");
        Thing c = t(Thing.CLOSED, "Sommer", today + 3, 2, 0);
        ok(Life.closed(Arrays.asList(c), today + 4) == c && Life.closed(Arrays.asList(c), today + 5) == null && Life.closed(Arrays.asList(c), today + 2) == null, "Schliesstage");

        LocalDate friday = LocalDate.of(2027, 1, 8);
        Thing monday = t(Thing.SCHOOL, "", 0, 0, 0);
        monday.state = 1;
        monday.text = "Mathe";
        ok(Life.nextSchool(Arrays.asList(monday), friday.toEpochDay()) == friday.plusDays(3).toEpochDay() && Life.nextSchool(new ArrayList<>(), 5) == -1, "naechster Schultag nach dem Wochenende");

        long now = friday.atTime(10, 0).atZone(z).toInstant().toEpochMilli();
        Thing test = t(Thing.TASK, "Mathearbeit", friday.toEpochDay() + 5, 0, 0), work = t(Thing.TASK, "S. 12", friday.toEpochDay() + 1, 0, 0), done = t(Thing.TASK, "fertig", friday.toEpochDay() + 1, 1, 0), habit = t(Thing.HABIT, "Vitamin D", 0, 0, 0);
        test.state = 1;
        habit.state = 8;
        List<Alarm> al = Life.alarms(Arrays.asList(test, work, done, habit), now, z);
        al.sort((p, q) -> Long.compare(p.at, q.at));
        ok(al.size() == 3 && al.get(0).at == friday.atTime(17, 0).atZone(z).toInstant().toEpochMilli() && al.get(1).at == friday.plusDays(1).atTime(8, 0).atZone(z).toInstant().toEpochMilli() && al.get(2).at == friday.plusDays(2).atTime(17, 0).atZone(z).toInstant().toEpochMilli(), "Erinnerungen");
        Thing teeth = t(Thing.HABIT, "Zähne putzen", 0, 0, 0);
        Life.times(teeth, Arrays.asList(18 * 60 + 45, 7 * 60 + 30));
        ok(teeth.text.equals("07:30,18:45") && teeth.state == 7 && Life.times(teeth).equals(Arrays.asList(450, 1125)), "Eigene Uhrzeiten");
        long[][] want = {{0, 6, 0, 0, 7, 30}, {0, 12, 0, 0, 18, 45}, {0, 20, 0, 1, 7, 30}};
        for (long[] w : want) ok(Life.alarms(Arrays.asList(teeth), friday.plusDays(w[0]).atTime((int) w[1], (int) w[2]).atZone(z).toInstant().toEpochMilli(), z).get(0).at
                == friday.plusDays(w[3]).atTime((int) w[4], (int) w[5]).atZone(z).toInstant().toEpochMilli(), "Nächste Erinnerung nach " + w[1] + " Uhr");
        Life.toggle(teeth, friday.toEpochDay());
        ok(Life.alarms(Arrays.asList(teeth), friday.atTime(12, 0).atZone(z).toInstant().toEpochMilli(), z).get(0).at == friday.plusDays(1).atTime(7, 30).atZone(z).toInstant().toEpochMilli(), "Abgehakt: erst morgen wieder");
        teeth.state = 12;
        ok(Life.times(teeth).equals(Arrays.asList(720)), "Ältere App hat die Stunde geändert");
        teeth.text = "";
        teeth.state = 8;
        ok(Life.times(teeth).equals(Arrays.asList(480)), "Alte Erinnerung bleibt");
        Life.times(teeth, new ArrayList<>());
        ok(teeth.state == 0 && Life.times(teeth).isEmpty(), "Ohne Erinnerung");
        long mon = friday.with(java.time.DayOfWeek.MONDAY).toEpochDay();
        Thing bath = t(Thing.HABIT, "Baden", 0, 0, 0);
        ok(Life.rhythm(bath) == Life.DAILY && Life.due(bath, mon), "Bisherige Häkchen bleiben täglich");
        Life.rhythm(bath, Life.PER_WEEK, 2);
        ok(Life.due(bath, mon) && Life.due(bath, mon + 4), "2-mal pro Woche: noch nie, also dran");
        Life.check(bath, mon);
        ok(!Life.due(bath, mon) && !Life.due(bath, mon + 1) && !Life.due(bath, mon + 2) && Life.due(bath, mon + 3) && Life.inWeek(bath, mon + 6) == 1, "Dann erst nach drei Tagen wieder");
        Life.times(bath, Arrays.asList(18 * 60));
        ok(Life.alarms(Arrays.asList(bath), SleepMath.at(LocalDate.ofEpochDay(mon), 20 * 60, z), z).get(0).at == SleepMath.at(LocalDate.ofEpochDay(mon + 3), 18 * 60, z), "Erinnerung am Donnerstag");
        Life.check(bath, mon + 3);
        ok(Life.ticked(bath, mon + 6) && !Life.due(bath, mon + 6) && Life.due(bath, mon + 7), "Woche geschafft, ab Montag wieder");
        bath.log = "";
        Life.check(bath, mon + 5);
        ok(Life.due(bath, mon + 6), "Reichen die Tage sonst nicht, gleich am nächsten");
        Life.rhythm(bath, Life.WEEKDAYS, 1 << 1 | 1 << 4);
        ok(!Life.due(bath, mon) && Life.due(bath, mon + 1) && Life.due(bath, mon + 4) && Life.alarms(Arrays.asList(bath), SleepMath.at(LocalDate.ofEpochDay(mon + 4), 20 * 60, z), z).get(0).at == SleepMath.at(LocalDate.ofEpochDay(mon + 8), 18 * 60, z), "Dienstag und Freitag");
        Life.rhythm(bath, Life.WEEKDAYS, 127);
        ok(Life.rhythm(bath) == Life.DAILY, "Alle Tage heißt täglich");
        bath.log = "";
        Life.rhythm(bath, Life.ONCE, mon + 20);
        ok(!Life.due(bath, mon) && Life.due(bath, mon + 21) && Life.alarms(Arrays.asList(bath), SleepMath.at(LocalDate.ofEpochDay(mon), 0, z), z).get(0).at == SleepMath.at(LocalDate.ofEpochDay(mon + 20), 18 * 60, z), "Einmalig ab einem Tag");
        Life.check(bath, mon + 21);
        ok(Life.ticked(bath, mon + 40) && Life.alarms(Arrays.asList(bath), SleepMath.at(LocalDate.ofEpochDay(mon + 22), 0, z), z).isEmpty(), "Danach ist es erledigt");
        Life.check(bath, mon + 40);
        ok(bath.log.isEmpty() && Life.due(bath, mon + 40), "Und geht wieder auf");
        ok(Life.alarms(Arrays.asList(test), friday.plusDays(3).atTime(9, 0).atZone(z).toInstant().toEpochMilli(), z).get(0).at == friday.plusDays(4).atTime(17, 0).atZone(z).toInstant().toEpochMilli(), "Arbeit: danach am Tag davor");
        ok(Life.fits("Windel", 5) && !Life.fits("Windel", 60) && !Life.fits("Stundenplan", 5) && Life.fits("Stundenplan", 80) && Life.fits("Impfkalender", 200), "Anzeige nach Alter");

        // Ein Kind mit vier Jahren, das nur nachts schläft: 20:15 bis 6:45.
        SleepMath.Settings s = new SleepMath.Settings();
        LocalDate d0 = LocalDate.of(2026, 9, 1);
        s.birthDay = d0.minusMonths(52).toEpochDay();
        s.wish = false;
        List<SleepMath.Sleep> sl = new ArrayList<>();
        for (int i = 14; i >= 1; i--) sl.add(new SleepMath.Sleep(SleepMath.at(d0.minusDays(i), 1215, z), SleepMath.at(d0.minusDays(i - 1), 405, z)));
        SleepMath.Forecast p = SleepMath.forecast(sl, s, SleepMath.at(d0, 600, z), z);
        ok(p.napless && p.plan.size() == 1 && p.plan.get(0).night && Math.abs(p.plan.get(0).at - SleepMath.at(d0, 1215, z)) < 10 * SleepMath.MIN && Math.abs(p.plan.get(0).wake - SleepMath.at(d0.plusDays(1), 405, z)) < 25 * SleepMath.MIN, "ohne Schlaefchen nur die Nacht");
        SleepMath.Forecast q = SleepMath.day(sl, s, d0.plusDays(3), SleepMath.at(d0, 600, z), z);
        ok(q.plan.size() == 1 && q.plan.get(0).night, "auch kommende Tage");
        sl.add(new SleepMath.Sleep(SleepMath.at(d0, 780, z), SleepMath.at(d0, 840, z)));
        ok(!SleepMath.forecast(sl, s, SleepMath.at(d0, 860, z), z).napless, "ein Schlaefchen zaehlt wieder mit");
        // Wunschliste: Reihenfolge der Anlässe, Lieblingswunsch zuerst, Abgleich.
        Store w = n(), w2 = n();
        String[] order = {"Geburtstag", "Weihnachten"};
        for (String[] v : new String[][] {{"Buch", "Taufe"}, {"Ball", "Weihnachten"}, {"Puppe", "Weihnachten"}, {"Rad", "Geburtstag"}}) {
            Thing t = t(Thing.WISH, v[0], 0, 0, 0);
            t.text = v[1];
            if (v[0].equals("Puppe")) t.state = 1;
            w.things.add(t);
        }
        w.save();
        w2.merge(w.share());
        Map<String, List<Thing>> m = Life.wishes(w2.things, order);
        ok(new ArrayList<>(m.keySet()).equals(Arrays.asList("Geburtstag", "Weihnachten", "Taufe")) && m.get("Weihnachten").get(0).title.equals("Puppe") && m.get("Weihnachten").size() == 2, "Wunschliste");
        // Erledigtes nimmt seine Benachrichtigung mit
        ZoneId bz = ZoneId.of("Europe/Berlin");
        LocalDate bd = LocalDate.of(2027, 3, 1);
        long eight = SleepMath.at(bd, 480, bz), noon = SleepMath.at(bd, 720, bz), tomorrow = SleepMath.at(bd.plusDays(1), 600, bz);
        Thing todo = t(Thing.HABIT, "Zähne putzen", 0, 0, 0), other = t(Thing.HABIT, "Putzen", 0, 0, 0);
        Life.times(todo, Arrays.asList(480, 1200));
        Life.times(other, Arrays.asList(480));
        List<Thing> two = Arrays.asList(todo, other);
        java.util.function.BiFunction<List<Thing>, Long, List<Alarm>> at = (l2, from) -> Life.alarms(l2, from, bz);
        List<Alarm> rang = at.apply(two, eight - 1);
        for (Alarm r1 : rang) r1.first = r1.at;
        ok(rang.size() == 2 && rang.get(0).stands(at.apply(two, rang.get(0).since()), noon, bz), "offenes To-do bleibt stehen");
        Life.check(todo, bd.toEpochDay());
        ok(!rang.get(0).stands(at.apply(two, rang.get(0).since()), noon, bz) && rang.get(1).stands(at.apply(two, rang.get(1).since()), noon, bz), "abgehaktes To-do verschwindet, das andere bleibt");
        Life.check(todo, bd.toEpochDay());
        ok(rang.get(0).stands(at.apply(two, rang.get(0).since()), noon, bz) && !rang.get(0).stands(at.apply(two, rang.get(0).since()), tomorrow, bz), "am nächsten Tag ist es überholt");
        Thing due = t(Thing.DUE, "Anmeldung", 0, 0, 0);
        due.at = bd.plusDays(1).toEpochDay();
        List<Alarm> late = at.apply(Arrays.asList(due), noon);
        late.get(0).first = late.get(0).at;
        ok(late.get(0).stands(at.apply(Arrays.asList(due), late.get(0).since()), tomorrow, bz), "offene Frist bleibt");
        due.count = 1;
        ok(!late.get(0).stands(at.apply(Arrays.asList(due), late.get(0).since()), tomorrow, bz) && !late.get(0).stands(new ArrayList<>(), noon, bz), "erledigte oder gelöschte Frist verschwindet");
        ok(new Alarm(1, "Wecker", "", true, "").stands(new ArrayList<>(), noon, bz), "eigener Wecker bleibt");
        Thing milk = t(Thing.SHOP, "Milch", 0, 0, 0), bread = t(Thing.SHOP, "Brot", 0, 0, 0);
        ok(Notes.open(Notes.SHOP, "Milch\nBrot", Arrays.asList(milk, bread)), "Einkauf offen");
        milk.state = 1;
        ok(Notes.open(Notes.SHOP, "Milch\nBrot", Arrays.asList(milk, bread)) && !Notes.open(Notes.SHOP, "Milch", Arrays.asList(milk, bread)), "alles gekauft");
        System.out.println("Fehler: " + f);
    }
}
