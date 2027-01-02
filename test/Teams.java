package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Rollen, Pinnwand, Aufgabenverteilung, Abstimmungen, Schulferien und Klassenarbeiten. */
public class Teams {
    static int bad;

    /** Von einer Familie an die andere. */
    static void sent() throws Exception {
        Thing t = Team.invite("📅 Zahnarzt\nMorgen", 1767603600000L, "Zahn\tarzt\n+ U5", day("2026-01-05"));
        t.id = "x";
        t = copy(t);
        check(Team.date(t) == 1767603600000L && Team.dateTitle(t).equals("Zahn arzt + U5") && Team.reporter(t).isEmpty() && !Team.voice(t), "Termin in einer Nachricht");
        Team.reporter(t, "Oma");
        check(Team.reporter(t).equals("Oma") && Team.date(t) > 0, "Melden behält den Termin");
        Thing f = Team.forward(t);
        check(f.id.isEmpty() && f.by.isEmpty() && f.count == 0 && Team.reporter(f).isEmpty() && Team.date(f) == Team.date(t) && f.title.equals(t.title), "Weitergeben ohne Meldung");
        Team.reporter(t, "");
        check(Team.dateTitle(t).equals("Zahn arzt + U5"), "Behalten lässt den Termin stehen");
        Thing n = make(Thing.PIN, "Hallo", "Mama");
        n.text = "abc";
        Team.reporter(n, "@Papa");
        check(Team.date(n) == 0 && Team.reporter(n).equals("@Papa") && Team.voice(Team.forward(n)) && Team.forward(n).log.isEmpty(), "Nachricht ohne Termin");
        n.log = "@abc\tx";
        check(Team.date(n) == 0, "Unlesbare Zeit zählt nicht");
    }

    /** Die Spracherkennung bekommt aus jeder Aufnahme gleich viele Töne je Sekunde. */
    static void slower() {
        for (int[] x : new int[][] {{44100, 1}, {48000, 2}, {16000, 1}, {8000, 1}}) {
            Slower s = new Slower(x[0], x[1]);
            int n = 0, top = 0;
            for (int part = 0; part < 100; part++) {
                short[] in = new short[x[0] / 100 * x[1]];
                for (int i = 0; i < in.length; i++) in[i] = (short) (10000 * Math.sin(2 * Math.PI * 300 * (part * (x[0] / 100) + i / x[1]) / x[0]));
                short[] out = s.next(in);
                n += out.length;
                for (short v : out) top = Math.max(top, v);
            }
            check(Math.abs(n - 16000) <= 1 && top > 9500 && top <= 10000, "Umrechnen von " + x[0] + ": " + n + " Töne, laut " + top);
        }
    }

    static void check(boolean ok, String name) {
        if (!ok) bad++;
        System.out.println((ok ? "ok " : "FEHLER ") + name);
    }

    static long day(String s) {
        return LocalDate.parse(s).toEpochDay();
    }

    static Thing make(String kind, String title, String by) {
        Thing t = new Thing();
        t.id = kind + "-" + title;
        t.kind = kind;
        t.title = title;
        t.by = by;
        return t;
    }

    static Thing copy(Thing t) throws Exception {
        return Thing.read(Thing.json(Collections.singletonList(t))).get(0);
    }

    static Thing find(Store s, String title) {
        for (Thing t : s.things) if (t.title.equals(title)) return t;
        return null;
    }

    public static void main(String[] a) throws Exception {
        holidays();
        exams();
        jobs();
        goods();
        polls();
        roles();
        own();
        limit();
        sleep();
        parents();
        sent();
        slower();
        System.out.println("Fehler: " + bad);
    }

    static void holidays() {
        check(Holidays.CODES.length == 16 && Holidays.NAMES.length == 16, "16 Länder");
        for (String code : Holidays.CODES) {
            List<Holidays.Span> l = Holidays.official(code);
            boolean ok = l.size() >= 8;
            for (int i = 0; i < l.size(); i++) ok &= l.get(i).to >= l.get(i).from && l.get(i).to - l.get(i).from < 50 && (i == 0 || l.get(i).from > l.get(i - 1).to);
            int summers = 0;
            for (Holidays.Span s : l) if (s.title.equals("Sommerferien")) summers++;
            check(ok && summers == 2, "Ferien " + code);
        }
        // Stichproben von Hand aus den Veröffentlichungen der KMK.
        List<Thing> things = new ArrayList<>();
        check(Holidays.from(things, day("2026-12-28")).isEmpty(), "ohne Bundesland keine Ferien");
        Thing land = make(Thing.LAND, "", "");
        land.text = "BY";
        things.add(land);
        check(Holidays.on(things, day("2026-12-28")).title.equals("Weihnachtsferien") && Holidays.on(things, day("2027-08-10")).title.equals("Sommerferien"), "Bayern: Weihnachten und August frei");
        check(Holidays.on(things, day("2027-03-01")) == null, "Bayern: 1. März Schule");
        land.text = "NW";
        check(Holidays.on(things, day("2027-08-10")).title.equals("Sommerferien") && Holidays.on(things, day("2027-09-10")) == null, "NRW: anderer Sommer");
        Thing other = make(Thing.LAND, "", "");
        other.text = "BY";
        List<long[]> free = Holidays.common(Arrays.asList(Holidays.from(things, day("2027-07-01")), Holidays.from(Collections.singletonList(other), day("2027-07-01"))));
        check(free.get(0)[0] == day("2027-08-02") && free.get(0)[1] == day("2027-08-31"), "gemeinsame Sommerferien Bayern und NRW");
        Thing off = make(Thing.OFF, "Beweglicher Ferientag", "");
        off.at = day("2027-03-01");
        off.count = 2;
        things.add(off);
        check(Holidays.on(things, day("2027-03-02")).own == off && Holidays.on(things, day("2027-03-03")) == null, "eigene freie Tage");
        List<Alarm> l = Life.alarms(things, "", Role.PARENT, day("2026-12-28") * 86400_000L, ZoneId.of("Europe/Berlin"));
        int back = 0;
        for (Alarm x : l) if (x.title.equals("Morgen ist wieder Schule")) back++;
        check(back == 1, "eine Erinnerung ans Ferienende");
    }

    static void exams() throws Exception {
        Thing t = make(Thing.TASK, "Mathe", "");
        t.state = 1;
        t.at = 110;
        Exams.topics(t, Arrays.asList("Brüche", "Dezimalzahlen", "Kreise", "Winkel", "Brüche"));
        check(Exams.topics(t).size() == 4, "doppelte Themen fallen weg");
        check(Exams.today(t, 106).equals(Collections.singletonList("Brüche")), "vier Themen, vier Tage: eines je Tag");
        check(Exams.today(t, 108).size() == 2, "zwei Tage: zwei je Tag");
        Exams.toggle(t, "Brüche", 106);
        check(Exams.today(t, 106).isEmpty() && Exams.today(t, 107).equals(Collections.singletonList("Dezimalzahlen")), "gelernt: heute fertig, morgen das nächste");
        check(Exams.today(t, 110).isEmpty(), "am Tag der Arbeit nichts mehr");
        Exams.topics(t, Arrays.asList("Kreise", "Brüche"));
        check(Exams.topics(t).get(1).done == 106 && Exams.topics(copy(t)).get(1).done == 106, "Haken bleibt beim Ändern und Speichern");
        Exams.toggle(t, "Brüche", 107);
        check(Exams.topics(t).get(1).done == 0, "Haken zurück");
        Thing old = make(Thing.TASK, "Aufgabe", "");
        check(!Exams.is(old) && Exams.open(Arrays.asList(old, t)).equals(Collections.singletonList(t)), "Hausaufgaben getrennt");
        check(Exams.grade("2-") == 23 && Exams.grade("2+") == 17 && Exams.grade("2,5") == 25 && Exams.grade("15") == 150 && Exams.grade("") == 0 && Exams.grade("sehr gut") == -1 && Exams.grade("16") == -1, "Noten");
    }

    private static String who(Thing t, long day) {
        return String.join(", ", Team.turn(t, day));
    }

    static void jobs() throws Exception {
        long d = 20000;
        Thing t = make(Thing.JOB, "Müll", "Mama");
        check(who(t, d).isEmpty() && !Team.mine(t, "", d), "ohne Person: wer Zeit hat");
        t.text = "Mama\nPapa\nMia";
        Life.rhythm(t, Life.DAILY, 0);
        check(who(t, d).equals("Mama"), "die erste Person fängt an");
        Life.check(t, d);
        check(who(t, d).equals("Mama") && who(t, d + 1).equals("Papa"), "abgehakt: morgen die nächste");
        Life.check(t, d);
        check(who(t, d).equals("Mama") && who(t, d + 1).equals("Mama"), "Haken zurück");
        Team.skip(t, d);
        check(who(t, d).equals("Papa"), "getauscht");
        Life.check(t, d);
        check(who(t, d + 1).equals("Mama") && Team.mine(copy(t), "mama", d + 1), "danach die getauschte Person");
        Life.check(t, d + 1);
        check(who(t, d + 2).equals("Mia"), "dann geht es normal weiter");
        long noon = d * 86400_000L + 43200_000L;
        Thing u = make(Thing.JOB, "Einkaufen", "");
        u.text = "Papa";
        Life.rhythm(u, Life.DAILY, 0);
        List<Thing> l = Collections.singletonList(u);
        ZoneId z = ZoneId.of("UTC");
        check(Life.alarms(l, "Papa", Role.PARENT, noon, z).size() == 1 && Life.alarms(l, "Mama", Role.PARENT, noon, z).isEmpty() && Life.alarms(l, "", Role.PARENT, noon, z).isEmpty(), "nur die Person, die dran ist, wird erinnert");
        // Ohne Wechsel: irgendjemand aus der Liste.
        t.state = Team.ANYONE;
        int before = t.count;
        check(who(t, d).equals("Papa, Mama, Mia") && Team.mine(t, "mia", d) && Team.mine(t, "Papa", d) && !Team.mine(t, "Oma", d), "irgendjemand: alle aus der Liste sind gemeint");
        Life.check(t, d + 5);
        check(t.count == before + 1 && !Life.due(t, d + 5) && who(t, d + 6).equals("Papa, Mama, Mia") && !Team.swaps(t), "einmal abhaken reicht für alle, niemand rückt nach");
        String text = t.text;
        Team.skip(t, d);
        check(t.text.equals(text), "ohne Wechsel kein Tauschen");
        // Feste Tage je Person: Montag = 1, Mittwoch = 4, Freitag = 16.
        long monday = java.time.LocalDate.of(2026, 12, 28).toEpochDay();
        Thing f = make(Thing.JOB, "Kochen", "Mama");
        java.util.Map<String, Integer> days = new java.util.LinkedHashMap<>();
        days.put("Mama", 1 | 16);
        days.put("Papa", 4 | 16);
        days.put("Mia", 0);
        Team.fix(f, days);
        f = copy(f);
        check(Team.people(f).equals(java.util.Arrays.asList("Mama", "Papa", "Mia")) && Team.days(f).equals(days), "feste Tage überstehen Speichern und Abgleich");
        check(who(f, monday).equals("Mama") && who(f, monday + 2).equals("Papa") && who(f, monday + 4).equals("Mama, Papa") && who(f, monday + 1).isEmpty(), "feste Tage: wer wann dran ist");
        check(Life.due(f, monday) && !Life.due(f, monday + 1) && Life.due(f, monday + 4), "nur an den gewählten Tagen dran");
        check(Team.mine(f, "papa", monday + 2) && !Team.mine(f, "Papa", monday) && !Team.mine(f, "Mia", monday), "Erinnerung nur am eigenen Tag");
        long morning = monday * 86400_000L + 28800_000L;
        List<Thing> one = Collections.singletonList(f);
        check(Life.alarms(one, "Mama", Role.PARENT, morning, z).size() == 1 && !Life.alarms(one, "Papa", Role.PARENT, morning, z).isEmpty() && Life.alarms(one, "Mia", Role.PARENT, morning, z).isEmpty(), "Wecker folgen den festen Tagen");
        for (String k : days.keySet()) days.put(k, 0);
        Team.fix(f, days);
        check(f.state == Team.ANYONE && who(f, monday).equals("Mama, Papa, Mia") && Life.due(f, monday + 1), "ohne Tage gilt irgendjemand");
    }

    static void polls() {
        List<Thing> all = new ArrayList<>();
        Thing p = make(Thing.POLL, "Essen?", "Mama");
        p.text = "Pizza\nNudeln\nSuppe";
        all.add(p);
        check(Team.winners(Team.result(all, p)).isEmpty(), "ohne Stimmen gewinnt niemand");
        String[] who = {"Mama", "Papa", "Mia"};
        int[] what = {0, 1, 1};
        for (int i = 0; i < 3; i++) {
            Thing v = make(Thing.VOTE, p.id, who[i]);
            v.id = Team.voteId(p, who[i]);
            v.text = who[i];
            v.state = what[i];
            all.add(v);
        }
        Map<String, List<String>> r = Team.result(all, p);
        check(Team.winners(r).equals(Collections.singletonList("Nudeln")) && r.get("Pizza").equals(Collections.singletonList("Mama")), "Ergebnis");
        check(Team.vote(all, p, " MIA ") != null && Team.vote(all, p, "Opa") == null, "eine Stimme je Person");
        Team.vote(all, p, "Mia").state = 0;
        Team.vote(all, p, "Papa").state = 2;
        check(Team.winners(Team.result(all, p)).equals(Collections.singletonList("Pizza")), "Stimme geändert");
        Team.vote(all, p, "Mama").state = 1;
        check(Team.winners(Team.result(all, p)).size() == 3, "Gleichstand");
        p.at = 100;
        check(!Team.closed(p, 100) && Team.closed(p, 101), "letzter Tag zählt noch");
        Team.drop(all, p.id);
        check(all.isEmpty(), "löschen nimmt die Stimmen mit");
        Thing x = make(Thing.PIN, "alt", ""), y = make(Thing.PIN, "neu", ""), z = make(Thing.PIN, "oben", ""), o = make(Thing.PIN, "abgelaufen", "");
        x.at = 1;
        y.at = 2;
        z.state = 1;
        o.value = 99;
        List<Thing> pins = Team.pins(Arrays.asList(x, y, z, o), 100);
        check(pins.equals(Arrays.asList(z, y, x)), "Pinnwand: oben, neu, alt, ohne abgelaufene");
    }

    static void roles() throws Exception {
        Thing job = make(Thing.JOB, "Müll", "Mama"), ticked = copy(job), renamed = copy(job);
        ticked.count++;
        ticked.log = "20000";
        renamed.title = "Nichts";
        check(Role.may(Role.CHILD, "Mia", job, ticked) && !Role.may(Role.CHILD, "Mia", job, renamed) && !Role.may(Role.CHILD, "Mia", job, null) && !Role.may(Role.CHILD, "Mia", null, job), "Kind hakt nur ab");
        check(!Role.may(Role.CARER, "Oma", null, job) && !Role.may(Role.VIEWER, "Oma", job, ticked), "Großeltern und Nur ansehen ändern keine Aufgaben");
        Thing pin = make(Thing.PIN, "Hallo", "Mama"), told = copy(pin), gone = copy(pin);
        told.count = 1;
        gone.title = "";
        check(Role.may(Role.CHILD, "Mia", pin, told) && !Role.may(Role.CHILD, "Mia", pin, gone) && !Role.may(Role.CARER, "Oma", pin, null) && !Role.may(Role.CHILD, "Mia", told, pin), "fremde Nachricht: melden ja, ändern und Meldung aufheben nein");
        check(Role.may(Role.CHILD, "Mama", pin, null), "eigene Nachricht löschen");
        Thing vote = make(Thing.VOTE, "x", "");
        vote.text = "Papa";
        check(!Role.may(Role.CHILD, "Mia", null, vote) && Role.may(Role.CHILD, "Papa", null, vote), "Kind stimmt nur für sich ab");
        for (int r = Role.CARER; r <= Role.VIEWER; r++) check(!Role.may(r, "x", null, make(Thing.ROLE, "x", "x")) && !Role.may(r, "x", null, make(Thing.MONEY, "x", "x")), "Rollen und Taschengeld nur Eltern, Rolle " + r);
        check(!Role.rings(Role.CHILD, Thing.MONEY) && Role.rings(Role.CHILD, Thing.JOB) && Role.rings(Role.CARER, Thing.MONEY), "Erinnerungen am Kinderhandy");
    }

    static void goods() throws Exception {
        List<Thing> l = new ArrayList<>();
        String[][] names = {{"Milch", "Supermarkt", "Mama"}, {"Seife", "Drogerie", "Papa"}, {"Brot", "Supermarkt", "Papa"}};
        for (String[] n : names) {
            Thing t = make(Thing.SHOP, n[0], n[2]);
            t.log = n[1];
            l.add(t);
        }
        for (Thing t : l) t.id = "id-" + t.title;
        check(Team.goods(l, 0).size() == 2 && Team.goods(l, 0).get("Supermarkt").size() == 2, "Einkauf: alle Listen auf einmal");
        for (Thing t : l) if (!t.title.equals("Brot")) {
            t.state = 1;
            t.at = t.title.equals("Milch") ? 500 : 50;
        }
        java.util.Map<String, List<Thing>> g = Team.goods(l, 100);
        check(g.size() == 1 && g.get("Supermarkt").get(0).title.equals("Brot") && g.get("Supermarkt").get(1).title.equals("Milch"), "eben Gekauftes steht unten, Altes fehlt");
        Thing late = make(Thing.SHOP, "Dübel", "Papa");
        late.log = "Baumarkt";
        l.add(late);
        l.get(2).state = 1;
        l.get(2).at = 500;
        check(new ArrayList<>(Team.goods(l, 100).keySet()).equals(java.util.Arrays.asList("Supermarkt", "Baumarkt")), "fertige Liste rutscht nicht nach unten");
        l.get(2).state = 0;
        l.remove(late);
        java.util.Set<String> seen = new java.util.HashSet<>();
        check(Team.newGoods(l, seen, "Mama") && !Team.newGoods(l, seen, "Papa"), "nur Neues von anderen öffnet das Fenster");
        seen.add("id-Brot");
        check(!Team.newGoods(l, seen, "Mama"), "Gezeigtes öffnet es nicht noch einmal");
        history();
        spoken();
        needs();
    }

    static Thing good(String title, String list) {
        Thing t = make(Thing.SHOP, title, "Mama");
        t.log = list;
        t.id = "id-" + title;
        return t;
    }

    /** Einkäufe: wer abgehakt hat, wann etwas in den Verlauf kommt und wann es gelöscht wird. */
    static void history() {
        java.time.ZoneId z = java.time.ZoneId.of("Europe/Berlin");
        long today = java.time.LocalDate.of(2026, 12, 28).toEpochDay(), now = java.time.LocalDate.of(2026, 12, 28).atTime(11, 0).atZone(z).toInstant().toEpochMilli(), day = 86_400_000L;
        List<Thing> l = new ArrayList<>(java.util.Arrays.asList(good("Milch", "Supermarkt"), good("Brot", "Supermarkt"), good("Seife", "Drogerie")));
        Team.buy(l, l.get(0), "Mama", now);
        check(l.get(0).text.equals("Mama") && !Team.past(l.get(0), today, z) && Team.trips(l, today, z).isEmpty(), "Verlauf erst nach dem Einkauf");
        Team.buy(l, l.get(0), "Mama", now);
        check(l.get(0).state == 0 && l.get(0).text.isEmpty(), "Haken zurück");
        Team.buy(l, l.get(0), "Mama", now);
        Team.buy(l, l.get(1), "Papa", now + 1000);
        List<List<Thing>> t = Team.trips(l, today, z);
        check(t.size() == 1 && t.get(0).size() == 2 && t.get(0).get(0).text.equals("Papa") && l.get(2).value == 0, "letzter Haken schließt nur diese Liste ab");
        l.add(good("Käse", "Supermarkt"));
        check(Team.past(l.get(0), today, z) && !Team.past(l.get(3), today, z), "Neues öffnet den alten Einkauf nicht wieder");
        Team.buy(l, l.get(3), "Oma", now + 5 * day);
        t = Team.trips(l, today + 5, z);
        check(t.size() == 2 && t.get(0).get(0).title.equals("Käse"), "je Tag ein Einkauf, neuester zuerst");
        l.add(good("Eier", "Supermarkt"));
        l.add(good("Mehl", "Supermarkt"));
        Team.buy(l, l.get(4), "Mama", now + 5 * day);
        check(!Team.past(l.get(4), today + 5, z) && Team.past(l.get(4), today + 6, z), "am nächsten Tag von selbst im Verlauf");
        Team.close(l, "Supermarkt");
        check(Team.past(l.get(4), today + 5, z) && l.get(5).state == 0 && l.get(5).value == 0, "abschließen, obwohl noch etwas offen ist");
        check(Team.stale(l, today + 14, z).isEmpty() && Team.stale(l, today + 15, z).size() == 2 && Team.trips(l, today + 15, z).size() == 1, "nach 14 Tagen gelöscht");
        Thing v = make(Thing.PIN, "Sprachnachricht", "Mama"), p = make(Thing.PIN, "Zettel", "Mama");
        v.text = "AAAA";
        v.value = p.value = today;
        l = new ArrayList<>(java.util.Arrays.asList(v, p));
        check(Team.stale(l, today, z).isEmpty() && Team.stale(l, today + 1, z).equals(java.util.Collections.singletonList(v)), "abgelaufene Sprachnachricht wird gelöscht, Text nur ausgeblendet");
    }

    static void spoken() {
        is("de", Team.spoken("Milch und zwei Brote, Butter und und Sand", "de"), "Milch", "Zwei Brote", "Butter", "Und Sand");
        is("Komma in Zahlen", Team.spoken("1,5 Liter Milch, und Hundefutter", "de"), "1,5 Liter Milch", "Hundefutter");
        is("oder", Team.spoken("Zoo oder Schwimmbad", "de"), "Zoo", "Schwimmbad");
        is("en", Team.spoken("milk and bread and candy", "en"), "Milk", "Bread", "Candy");
        is("uk", Team.spoken("молоко і хліб та масло", "uk"), "Молоко", "Хліб", "Масло");
        is("ar", Team.spoken("حليب، خبز أو زبدة", "ar"), "حليب", "خبز", "زبدة");
        check(Team.spoken("  ", "de").isEmpty(), "nichts gesagt");
    }

    static void is(String what, List<String> got, String... want) {
        check(got.equals(java.util.Arrays.asList(want)), "Gesprochenes " + what + ": " + got);
    }

    /** Bereiche: alles in Orga und Menus bekannt, ohne Auswahl alles sichtbar, Notfallkarte immer. */
    static void needs() {
        for (String[] l : Need.ITEMS) check(java.util.Arrays.asList(Menus.ORGA).containsAll(java.util.Arrays.asList(l)), "Bereich mit unbekanntem Punkt");
        check(Need.KEYS.length == Need.ITEMS.length && Need.NAMES.length == Need.ITEMS.length && Need.TEXTS.length == Need.ITEMS.length && Need.EMOJI.length == Need.ITEMS.length, "Bereiche vollständig");
        for (String n : Menus.ORGA) check(Need.has(n, new ArrayList<>(), 5), "ohne Auswahl alles");
        List<String> home = java.util.Collections.singletonList("home");
        check(Need.has("Einkaufslisten", home, 5) && !Need.has("Betreuung", home, 5) && Need.has("Kita", home, 5) && Need.has("Notfallkarte", home, 5) && Need.has("Flasche", home, 5), "nur Haushalt");
        for (String[] l : Need.ITEMS) for (String n : l) for (String[] t : Track.ITEMS) check(!java.util.Arrays.asList(t).contains(n), "doppelt gefragt: " + n);
    }

    /** Selbst angelegte Rollen. */
    static void own() throws Exception {
        Rights r = Rights.read("plain=1\nsleep=0\ndates=9\nchores=2\nfamily=1\nshop=3\nneu=3");
        check(r.plain && r.levels[Rights.SLEEP] == Rights.HIDE && r.levels[Rights.DATES] == Rights.SEE && r.levels[Rights.SHOP] == Rights.EDIT && r.levels[Rights.MONEY] == Rights.SEE, "Rechte lesen, Unbekanntes bleibt Ansehen");
        // Zusammengefasste Bereiche aus 4.0 und 4.1 gehen auf ihre Kategorien über.
        check(r.levels[Rights.DIAPER] == Rights.HIDE && r.levels[Rights.STOCK] == Rights.HIDE && r.levels[Rights.JOBS] == Rights.TICK && r.levels[Rights.HABITS] == Rights.TICK && r.levels[Rights.CARDS] == Rights.SEE && r.levels[Rights.POLLS] == Rights.SEE, "frühere Bereiche übernommen");
        check(r.levels[Rights.INFO] == Rights.SEE && Rights.read("dates=0").levels[Rights.INFO] == Rights.SEE && Rights.read("dates=0\nsleep=3").levels[Rights.SICK] == Rights.HIDE && Rights.read("dates=1\nsleep=3").levels[Rights.SICK] == Rights.EDIT, "Notfallkarte immer, Krankheit wie bisher");
        // Jede Kategorie für sich.
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < Rights.AREAS.size(); i++) {
            check(keys.add(Rights.AREAS.get(i).key), "Kennung doppelt: " + Rights.AREAS.get(i).key);
            Rights one = new Rights();
            one.set(i, Rights.HIDE);
            Rights again = Rights.read(one.text());
            for (int k = 0; k < one.levels.length; k++) check(again.levels[k] == (k == i && k != Rights.INFO || Rights.secret(k) ? Rights.HIDE : Rights.SEE), "eigenständig: " + Rights.AREAS.get(i).key + " und " + Rights.AREAS.get(k).key);
        }
        Rights apart = new Rights();
        apart.set(Rights.EXAMS, Rights.HIDE);
        apart.set(Rights.POLLS, Rights.HIDE);
        apart.set(Rights.WISHES, Rights.EDIT);
        Thing exam = make(Thing.TASK, "Mathe", "");
        exam.state = 1;
        check(apart.level(exam) == Rights.HIDE && apart.level(make(Thing.TASK, "x", "")) == Rights.SEE && !apart.opens(60) && apart.opens(35), "Prüfungen ohne Hausaufgaben");
        check(!apart.shows("Abstimmungen") && apart.shows("Familienpinnwand") && apart.level(Thing.WISH) == Rights.EDIT && apart.level(Thing.MEMORY) == Rights.SEE, "Abstimmungen ohne Pinnwand, Wünsche ohne Album");
        // Großeltern sehen alles und ändern nur Schlaf und Geschenkliste.
        Rights oma = Rights.standard(Role.CARER);
        for (int i = 0; i < oma.levels.length; i++) check(oma.levels[i] == (i == Rights.SLEEP || i == Rights.GIFTS ? Rights.EDIT : i == Rights.BUDGET ? Rights.HIDE : Rights.SEE), "Großeltern: " + Rights.AREAS.get(i).key);
        check(Rights.read(r.text()).text().equals(r.text()), "Rechte bleiben beim Speichern gleich");
        Thing job = make(Thing.JOB, "Müll", "Mama"), ticked = copy(job), pin = make(Thing.PIN, "Hallo", "Mama"), told = copy(pin);
        ticked.count++;
        told.count = 1;
        check(Role.may(Role.OWN, r, "Tim", job, ticked) && !Role.may(Role.OWN, r, "Tim", job, null) && !Role.may(Role.OWN, r, "Tim", null, job), "Abhaken heißt nur abhaken");
        check(Role.may(Role.OWN, r, "Tim", null, make(Thing.SHOP, "Milch", "")) && !Role.may(Role.OWN, r, "Tim", null, make(Thing.TASK, "x", "")), "Einkauf ändern, Schule nur ansehen");
        check(!Role.may(Role.OWN, r, "Mama", null, pin) && !Role.may(Role.OWN, r, "Mama", pin, null) && Role.may(Role.OWN, r, "Tim", pin, told), "Pinnwand nur ansehen: melden geht trotzdem");
        java.util.Arrays.fill(r.levels, Rights.EDIT);
        for (String kind : new String[] {Thing.ROLE, Thing.RIGHTS, Thing.EVENING, Thing.DUE}) check(!Role.may(Role.OWN, r, "Tim", null, make(kind, "x", "")), "auch mit allen Rechten nur Eltern: " + kind);
        check(!Role.may(Role.OWN, null, "Tim", null, job), "ohne Rechte nur ansehen");
        check(Role.rings(Role.OWN, r, Thing.JOB) && !Role.rings(Role.OWN, Rights.read("chores=1"), Thing.JOB), "Erinnerung nur, wer etwas tun kann");
        for (String name : Menus.ORGA) if (!name.equals("Notfallkarte") && !name.equals("Betreuung") && !name.equals("Musik und Geräusche") && !name.equals("Kaufratgeber") && !name.equals(Place.NAME)) {
            Rights none = new Rights();
            java.util.Arrays.fill(none.levels, Rights.HIDE);
            check(!none.shows(name), "gehört zu einem Bereich: " + name);
        }
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Mia");
        Store s = new Store(c, 0);
        s.sleeps.add(new SleepMath.Sleep(1_000_000, 4_600_000));
        s.save();
        s = new Store(c, 0);
        s.role = Role.OWN;
        s.rights = Rights.read("sleep=1\ndates=3");
        s.sleeps.clear();
        s.name = "Max";
        Appointment x = new Appointment();
        x.at = 5_000_000;
        s.appointments.add(x);
        Store.denied = false;
        s.save();
        Store back = new Store(c, 0);
        check(Store.denied && back.sleeps.size() == 1 && back.name.equals("Mia") && back.appointments.size() == 1, "Eigene Rolle: Termin ja, Schlaf und Name nein");
        s.rights = Rights.read("sleep=0");
        check(!s.tracks(Track.SLEEP) && s.tracks(Track.SCHOOL), "Schlaf nicht zeigen");
        // Großeltern am Handy: Schlaf eintragen ja, Windel und Termin nein.
        s = new Store(c, 0);
        s.role = Role.CARER;
        s.rights = null;
        s.sleeps.add(new SleepMath.Sleep(8_000_000, 9_600_000));
        Event wet = new Event();
        wet.type = Event.DIAPER;
        wet.at = 9_700_000;
        s.events.add(wet);
        s.appointments.clear();
        s.checkups.add(Guide.CHECKUPS[2]);
        Store.denied = false;
        s.save();
        back = new Store(c, 0);
        check(Store.denied && back.sleeps.size() == 2 && back.events.isEmpty() && back.appointments.size() == 1 && back.checkups.isEmpty(), "Großeltern ändern nur den Schlaf");
        check(!s.enters("Windel") && !s.enters("Mehr eintragen") && s.sees(Rights.DIAPER), "keine Knöpfe zum Eintragen");
        // Nur Windeln verbergen.
        s.role = Role.OWN;
        s.rights = Rights.standard(Role.CARER);
        s.rights.set(Rights.DIAPER, Rights.HIDE);
        Event milk = new Event();
        milk.type = Event.BOTTLE;
        s.events.clear();
        s.events.add(wet);
        s.events.add(milk);
        check(s.seenEvents().size() == 1 && s.seenEvents().get(0) == milk && s.seenSleeps().size() == 2, "Windeln ausgeblendet, Trinken nicht");
        s.rights.set(Rights.CHECKUPS, Rights.EDIT);
        s.appointments.clear();
        Appointment u = new Appointment();
        u.at = 6_000_000;
        u.title = Guide.CHECKUPS[4];
        Appointment both = new Appointment();
        both.at = 7_000_000;
        both.title = Guide.CHECKUPS[4] + " + " + Visit.VACCINE + "x";
        s.appointments.add(u);
        s.appointments.add(both);
        s.save();
        check(new Store(c, 0).appointments.stream().anyMatch(a -> a.title.equals(Guide.CHECKUPS[4])) && new Store(c, 0).appointments.size() == 2, "U-Termin ja, zusammen mit Impfung nein");
        Store.denied = false;
    }

    static void parents() {
        ZoneId z = ZoneId.of("UTC");
        long noon = 20000 * SleepMath.DAY + 12 * 60 * SleepMath.MIN;
        Thing e = make(Thing.EVENING, "Elternabend", ""), d = make(Thing.DUE, "Ausflug bezahlen", "");
        e.at = noon + SleepMath.DAY + 7 * 60 * SleepMath.MIN;
        d.at = 20002;
        List<Alarm> l = Life.alarms(Arrays.asList(e, d), "", Role.PARENT, noon, z);
        check(l.size() == 2 && l.get(0).at == noon + 5 * 60 * SleepMath.MIN, "Elternabend: am Abend vorher, Frist: einen Tag vorher");
        check(Life.alarms(Collections.singletonList(e), "", Role.PARENT, noon + 6 * 60 * SleepMath.MIN, z).get(0).at == e.at - 120 * SleepMath.MIN, "danach zwei Stunden vorher");
        check(Life.alarms(Arrays.asList(e, d), "", Role.CARER, noon, z).isEmpty() && !Role.may(Role.CARER, "Oma", null, d) && !Role.may(Role.CHILD, "Mia", null, e), "Elternabende und Fristen nur für Eltern");
        d.count = 1;
        check(Life.alarms(Collections.singletonList(d), "", Role.PARENT, noon, z).isEmpty(), "erledigt: keine Erinnerung");
    }

    static void sleep() {
        long now = 100 * SleepMath.DAY;
        check(Track.sleeps(Track.BY_AGE, 5, 0, now) && Track.sleeps(Track.BY_AGE, -1, 0, now), "Baby und ohne Geburtstag: Schlaf an");
        check(!Track.sleeps(Track.BY_AGE, 100, 0, now) && !Track.sleeps(Track.BY_AGE, 100, now - 15 * SleepMath.DAY, now) && Track.sleeps(Track.BY_AGE, 100, now - 3 * SleepMath.DAY, now), "Schulkind: Schlaf nur mit neueren Einträgen");
        check(!Track.sleeps(Track.SLEEP_OFF, 40, now, now) && Track.sleeps(Track.SLEEP_ON, 100, 0, now), "Auswahl gilt immer");
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Mia");
        Families.child(c, Children.append(c), "Ben");
        Store s = new Store(c, 1);
        s.sleepMode = Track.SLEEP_OFF;
        s.save();
        check(!new Store(c, 1).tracks(Track.SLEEP) && new Store(c, 0).tracks(Track.SLEEP), "Schlaf aus gilt nur für ein Kind");
    }

    /** Store.save nimmt zurück, was die Rolle nicht darf. */
    static void limit() {
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Mia");
        Store s = new Store(c, 0);
        s.things.add(make(Thing.JOB, "Müll", "Mama"));
        s.things.add(make(Thing.MONEY, "Taschengeld", "Mama"));
        s.sleeps.add(new SleepMath.Sleep(1_000_000, 4_600_000));
        s.save();
        c.getSharedPreferences("family", 0);
        s = new Store(c, 0);
        s.role = Role.CHILD;
        s.me = "Mia";
        Store.denied = false;
        find(s, "Müll").count++;
        s.save();
        check(!Store.denied && find(new Store(c, 0), "Müll").count == 1, "Abhaken wird gespeichert");
        s.things.removeIf(t -> t.kind.equals(Thing.MONEY));
        s.sleeps.clear();
        s.name = "Max";
        s.save();
        Store back = new Store(c, 0);
        check(Store.denied && find(back, "Taschengeld") != null && back.sleeps.size() == 1 && back.name.equals("Mia"), "Verbotenes wird zurückgenommen");
        Store.denied = false;
        s.role = Role.CARER;
        s.sleeps.add(new SleepMath.Sleep(10_000_000, 14_600_000));
        s.save();
        check(!Store.denied && new Store(c, 0).sleeps.size() == 2, "Betreuung trägt Schlaf ein");
        s.role = Role.VIEWER;
        s.sleeps.remove(0);
        s.things.add(make(Thing.PIN, "x", "Mia"));
        s.save();
        back = new Store(c, 0);
        check(Store.denied && back.sleeps.size() == 2 && find(back, "x") == null, "Nur ansehen ändert nichts");
        s.role = Role.PARENT;
        s.things.removeIf(t -> t.kind.equals(Thing.MONEY));
        s.save();
        check(find(new Store(c, 0), "Taschengeld") == null, "Eltern dürfen alles");
    }
}
