package app.zwergentakt;

import java.time.*;
import java.time.LocalDate;
import java.util.*;

import org.json.JSONArray;

/** Suche, Papierkorb, Reise-Packliste, Kalenderdatei, Notschalter und Kaufratgeber. */
public class Finds {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static int count(List<Trip.Need> l, String title) {
        for (Trip.Need n : l) if (n.title.equals(title)) return n.count;
        return 0;
    }

    public static void main(String[] x) throws Exception {
        ZoneId z = ZoneId.of("Europe/Berlin");
        android.content.Context c = new android.content.Context(new android.content.SharedPreferences());
        Store s = new Store(c, 3);
        long now = System.currentTimeMillis(), day = LocalDate.of(2026, 3, 12).atTime(10, 0).atZone(z).toInstant().toEpochMilli();
        Appointment a = new Appointment();
        a.title = "Zahnarzt";
        a.note = "Praxis am Markt";
        a.at = day;
        s.appointments.add(a);
        Event e = new Event();
        e.type = Event.BOTTLE;
        e.value = 120;
        e.at = now;
        s.events.add(e);
        Thing t = new Thing();
        t.kind = Thing.TASK;
        t.title = "Mathe";
        t.text = "Seite 12";
        t.at = LocalDate.of(2026, 3, 13).toEpochDay();
        s.things.add(t);
        SleepMath.Sleep n = new SleepMath.Sleep(now - 5 * 60 * SleepMath.MIN, now - 4 * 60 * SleepMath.MIN);
        s.sleeps.add(n);
        s.save();
        List<Find.Hit> all = Find.all(s, z);
        ok(all.size() == 4, "Alles gefunden: " + all.size());
        ok(Find.search(all, "zahn märz", z).size() == 1 && Find.search(all, "ZAHNARZT 12.3.2026", z).size() == 1 && Find.search(all, "markt", z).get(0).item == a, "Wort, Tag und Notiz");
        ok(Find.search(all, "seite mathe", z).size() == 1 && Find.search(all, "rakete", z).isEmpty() && Find.search(all, "  ", z).isEmpty(), "Hausaufgabe, nichts, leer");

        String id = a.id;
        s.appointments.clear();
        s.sleeps.clear();
        s.events.clear();
        s.save();
        JSONArray bin = Trash.read(c, 3);
        ok(bin.length() == 3, "Gelöschtes im Papierkorb: " + bin.length());
        s = new Store(c, 3);
        for (int i = 0; i < bin.length(); i++) {
            ok(Store.item(bin.getJSONObject(i)) != null, "lesbar: " + bin.getJSONObject(i).getString("s"));
            ok(s.revive(bin.getJSONObject(i)).isEmpty(), "zurückgeholt");
            Trash.drop(c, 3, bin.getJSONObject(i).getString("id"));
        }
        ok(!s.revive(bin.getJSONObject(0)).isEmpty(), "nicht doppelt");
        s.save();
        s = new Store(c, 3);
        ok(s.appointments.size() == 1 && s.appointments.get(0).id.equals(id) && s.appointments.get(0).note.equals("Praxis am Markt") && s.events.size() == 1 && s.events.get(0).value == 120 && s.sleeps.size() == 1, "Alles wieder da, auch für die anderen Handys");
        ok(Trash.read(c, 3).length() == 0, "Papierkorb leer");
        java.util.List<org.json.JSONObject> two = new java.util.ArrayList<>();
        two.add(Trash.entry(Trash.THINGS, new org.json.JSONObject().put("id", "geld").put("kind", Thing.COST)));
        two.add(Trash.entry(Trash.THINGS, new org.json.JSONObject().put("id", "notiz").put("kind", Thing.PIN)));
        two.add(Trash.entry(Trash.SLEEPS, new JSONArray().put(1).put(2).put(0).put("schlaf")));
        Trash.add(c, 3, two);
        Trash.drop(c, 3, Budget::is);
        ok(Trash.ids(c, 3).equals(new java.util.HashSet<>(java.util.Arrays.asList("notiz", "schlaf"))), "Budget aus dem Papierkorb");
        Trash.drop(c, 3, (String) null);

        List<Trip.Need> baby = Trip.child("Mila", 5, 10, Trip.WARM, Arrays.asList(Trip.SWIM), 6), big = Trip.child("Lea", 100, 3, Trip.COLD, Arrays.asList(Trip.CAR), 0);
        ok(count(baby, "Bodys") == 9 && count(baby, "Schwimmwindeln") == 7 && count(big, "Bodys") == 0 && count(big, "Unterhosen") == 3 && count(big, "Kindersitz") == 1, "Packliste nach Alter und Dauer");
        Set<String> once = new HashSet<>();
        for (Trip.Need k : baby) ok(once.add(k.title), "einmal: " + k.title);
        Edition.medical = false;
        ok(count(Trip.all(5, Trip.WARM, new ArrayList<>(), true), "Impfausweise") == 0, "Google Play ohne Medizinisches");
        Edition.medical = true;
        ok(count(Trip.all(5, Trip.WARM, new ArrayList<>(), true), "Impfausweise") == 1, "GitHub vollständig");

        Thing d = new Thing();
        d.kind = Thing.DATE;
        d.title = "Elterngespräch";
        d.at = day;
        d.count = 2;
        Dates.people(d, Arrays.asList("Papa", "Lea"));
        Dates.details(d, Arrays.asList(1440, 30), true, "Raum 12\nerster Stock");
        ok(d.log.equals("!30,1440\nRaum 12\nerster Stock") && Dates.leads(d).equals(Arrays.asList(30, 1440)) && Dates.loud(d) && Dates.note(d).equals("Raum 12\nerster Stock") && Dates.people(d).equals(Arrays.asList("Papa", "Lea")), "Familientermin gespeichert und gelesen");
        Thing mama = Person.make("Mama", Role.PARENT, ""), papa = Person.make("Papa", Role.PARENT, "");
        List<Thing> fam = new ArrayList<>(Arrays.asList(d, mama, papa));
        ok(Dates.rings(d, fam, "Mama", Role.PARENT) && Dates.rings(d, fam, "Papa", Role.PARENT), "Ohne eigenes Handy von Papa erinnert auch Mamas");
        Person.join(papa, "abc");
        ok(!Dates.rings(d, fam, "Mama", Role.PARENT) && Dates.rings(d, fam, "Papa", Role.PARENT) && Dates.rings(d, fam, "Lea", Role.CHILD) && !Dates.rings(d, fam, "Jonas", Role.CHILD), "Sonst nur, wen es betrifft");
        ok(Dates.sees(d, "Lea", Role.CHILD) && !Dates.sees(d, "Jonas", Role.CHILD) && Dates.sees(d, "Oma", Role.CARER), "Kinderhandy zeigt nur Eigenes");
        List<Alarm> ring = Life.alarms(fam, "Papa", Role.PARENT, day - 60 * SleepMath.MIN, z);
        ok(ring.size() == 2 && ring.get(0).at == day - 30 * SleepMath.MIN && ring.get(0).loud && ring.get(0).open == 71 && ring.get(0).text.contains("Papa, Lea"), "Erinnerung zum Familientermin: " + ring.size());
        ok(Life.alarms(fam, "Mama", Role.PARENT, day - 60 * SleepMath.MIN, z).isEmpty(), "Mamas Handy bleibt still");
        d.state = 1;
        ok(Life.alarms(fam, "Papa", Role.PARENT, day - 60 * SleepMath.MIN, z).isEmpty(), "Abgesagt erinnert nicht");
        d.state = 0;
        Store h = new Store(c, Homes.BASE + 7);
        h.things.addAll(fam);
        h.save();
        List<Dates.Row> rows = Dates.home(new Store(c, Homes.BASE + 7), day + 8 * SleepMath.DAY, z);
        ok(rows.size() == 1 && rows.get(0).at == day + 14 * SleepMath.DAY && rows.get(0).of("Lea") && !rows.get(0).of("Mama") && rows.get(0).of(""), "Wöchentlich, nächstes Mal in der Übersicht");
        List<Dates.Row> kid = Dates.kid(s, "Lea", day - SleepMath.DAY, z);
        ok(kid.size() == 1 && kid.get(0).title.equals("Zahnarzt") && kid.get(0).who.get(0).equals("Lea"), "Termin des Kindes in der Übersicht: " + kid.size());

        Thing due = new Thing();
        due.id = "frist";
        due.kind = Thing.DUE;
        due.title = "Klassenfahrt bezahlen";
        due.text = "Papa";
        due.at = LocalDate.of(2026, 3, 9).toEpochDay();
        s.things.add(due);
        kid = Dates.kid(s, "Lea", day - SleepMath.DAY, z);
        ok(kid.size() == 2 && kid.stream().anyMatch(r -> r.kind.equals("Frist") && r.of("Papa") && r.of("Lea") && r.at >= day - 2 * SleepMath.DAY), "Offene Frist steht bei allen Terminen, auch überfällig unter heute");
        due.count = 1;
        ok(Dates.kid(s, "Lea", day - SleepMath.DAY, z).size() == 1, "Erledigte Frist verschwindet");
        ok(Dates.span(s, "Lea", LocalDate.of(2026, 1, 1).toEpochDay(), LocalDate.of(2026, 12, 31).toEpochDay(), z).stream().anyMatch(r -> r.title.equals("✓ Klassenfahrt bezahlen")), "Im Kalender bleibt sie mit Haken");

        String ics = Ics.ics("Kinderturnen, Halle; Süd", day, day + 60 * SleepMath.MIN, false, "Halle", "Schuhe\nTrinken und noch viel mehr, damit die Zeile lang genug zum Umbrechen wird", "FREQ=WEEKLY", now);
        ok(ics.contains("DTSTART:20260312T090000Z\r\n") && ics.contains("SUMMARY:Kinderturnen\\, Halle\\; Süd") && ics.contains("RRULE:FREQ=WEEKLY") && ics.contains("Schuhe\\nTrinken"), "Kalenderdatei");
        for (String line : ics.split("\r\n")) ok(line.getBytes("UTF-8").length <= 75, "Zeile höchstens 75 Byte");
        ok(Ics.ics("Ferien", 0, SleepMath.DAY, true, "", "", "", now).contains("DTSTART;VALUE=DATE:19700101\r\nDTEND;VALUE=DATE:19700102"), "Ganzer Tag");

        String halt = "{\"mic\":{\"since\":\"6.0\",\"until\":\"6.0.1\",\"reason\":{\"de\":\"Stürzt ab.\",\"en\":\"Crashes.\"}}}";
        Halt.check(halt);
        ok(Halt.reason(halt, "mic", "6.0", "de").equals("Stürzt ab.") && Halt.reason(halt, "mic", "6.0", "fr").equals("Crashes.") && Halt.reason(halt, "mic", "6.0.1", "de").isEmpty() && Halt.reason(halt, "scan", "6.0", "de").isEmpty() && Halt.reason("kaputt", "mic", "6.0", "de").isEmpty() && Halt.reason("{}", "mic", "6.0", "de").isEmpty(), "Notschalter von außen");
        ok(BuyPage.sizes(7).equals("2/3") && BuyPage.sizes(3).equals("1") && BuyPage.clothes(80) == 80 && BuyPage.clothes(81) == 86 && BuyPage.clothes(40) == 50, "Größen");
        System.out.println("Fehler: " + f);
    }
}
