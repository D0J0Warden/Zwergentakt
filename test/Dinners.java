package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Ab 6.0.32: Essensplan für zu Hause und der Kalender als .ics. */
public class Dinners {
    static int bad;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) bad++;
    }

    static Thing meal(long day, int slot, String title, String goods) {
        Thing t = new Thing();
        t.kind = Thing.DINNER;
        t.id = "dinner-" + day + "-" + slot;
        t.at = day;
        t.state = slot;
        t.title = title;
        t.log = goods;
        return t;
    }

    static Thing date(String title, long at, int span, boolean whole) {
        Appointment a = new Appointment();
        a.at = at;
        a.span = span;
        a.whole = whole;
        Thing t = new Thing();
        t.kind = Thing.DATE;
        t.title = title;
        t.id = Integer.toHexString(title.hashCode());
        t.at = at;
        Dates.details(t, new ArrayList<>(), false, "Akte 7");
        Dates.timing(t, a);
        return t;
    }

    public static void main(String[] x) throws Exception {
        List<Thing> all = new ArrayList<>(Arrays.asList(meal(100, 2, "Nudeln", "Nudeln\nTomaten"), meal(100, 0, "Brei", "Milch"), meal(101, 2, "Pizza", "Mehl\ntomaten\nKäse"), meal(90, 2, "pizza", "Hefe"), meal(102, 9, "Kaputt", "")));
        Thing milk = new Thing();
        milk.kind = Thing.SHOP;
        milk.title = "milch ";
        all.add(milk);
        ok(DinnerPage.on(all, 100).get(0).title.equals("Brei") && DinnerPage.on(all, 100).size() == 2, "nach Mahlzeit geordnet");
        ok(DinnerPage.needed(all, 100, 101).equals(Arrays.asList("Nudeln", "Tomaten", "Mehl", "Käse")), "jede Zutat einmal, ohne was schon auf der Liste steht: " + DinnerPage.needed(all, 100, 101));
        milk.state = 1;
        ok(DinnerPage.needed(all, 100, 101).contains("Milch"), "Gekauftes fehlt wieder");
        ok(DinnerPage.known(all).size() == 4 && DinnerPage.known(all).get(1).log.startsWith("Mehl"), "frühere Gerichte einmal, das neueste zuerst");
        ok(Homes.KINDS.contains(Thing.DINNER) && Rights.area(Thing.DINNER) == Rights.DINNER && Rights.team(MainActivity.DINNER) && Rights.team(DinnerPage.NAME), "gehört der Familie");
        ok(Rights.read("shop=0").levels[Rights.DINNER] == Rights.HIDE && Rights.read("").levels[Rights.DINNER] == Rights.SEE, "alte Rollen behalten ihre Grenze");
        ok(Rights.standard(Role.CHILD).levels[Rights.DINNER] == Rights.SEE && Rights.standard(Role.CARER).levels[Rights.DINNER] == Rights.SEE, "andere sehen, Eltern ändern");
        ok(Beta.is(DinnerPage.NAME) && Need.has(DinnerPage.NAME, Arrays.asList("home"), 40) && !Need.has(DinnerPage.NAME, Arrays.asList("play"), 40), "Beta und in der Auswahl");

        ZoneId z = ZoneId.of("Europe/Berlin");
        long day = LocalDate.of(2027, 7, 1).toEpochDay(), at = ZonedDateTime.of(2027, 7, 2, 15, 0, 0, 0, z).toInstant().toEpochMilli(), now = ZonedDateTime.of(2027, 6, 30, 8, 0, 0, 0, z).toInstant().toEpochMilli();
        Store s = new Store(new android.content.Context(new android.content.SharedPreferences()), Homes.BASE);
        s.things.clear();
        Thing hid = date("Anwalt", at, 60, false);
        hid.secret = true;
        s.things.addAll(Arrays.asList(date("Turnen; Halle, Süd", at, 90, false), date("Freizeit", at, 45 * 60, false), date("Klassenfahrt", at, 2 * 1440, true), hid));
        Thing birth = new Thing();
        birth.kind = Thing.BIRTH;
        birth.title = "Oma";
        birth.id = "b";
        birth.at = LocalDate.of(1960, 7, 9).toEpochDay();
        s.things.add(birth);
        for (boolean notes : new boolean[] {false, true}) {
            String ics = Agenda.ics(Agenda.lines(Dates.span(s, null, day, day + 30, z), new ArrayList<>(), day, day + 30, notes, z), now);
            ok(Ics.is(ics) && !ics.contains("Anwalt") && !ics.contains("Privat"), "private Termine fehlen ganz");
            ok(ics.contains("Akte") == notes, "Notizen nur auf Wunsch");
            Map<String, Appointment> back = new HashMap<>();
            for (Ics.Found f : Ics.read(ics, LocalDate.of(2027, 7, 1), z)) back.put(f.title, f.dates.get(0));
            ok(back.size() == (4), "alle kommen wieder an " + back.keySet());
            Appointment t = back.get("Turnen; Halle, Süd"), c = back.get("Freizeit"), k = back.get("Klassenfahrt");
            ok(t != null && t.at == at && t.span == 90, "Uhrzeit und Ende");
            ok(c != null && c.at == at && c.span == 45 * 60, "über mehrere Tage");
            ok(k != null && k.whole && k.span == 2 * 1440, "ganze Tage");
            ok(ics.equals(Agenda.ics(Agenda.lines(Dates.span(s, null, day, day + 30, z), new ArrayList<>(), day, day + 30, notes, z), now)), "gleiche Kennung beim nächsten Export");
            if (!notes) System.out.println(ics);
        }
        // Rezepte und Mengen
        ok(Recipe.needed(new ArrayList<>(), Arrays.asList("200 g Nudeln", "Salz", "300g nudeln", "salz", "1,5 l Milch", "½ Zitrone", "1/2 Zitrone", "2-3 Eier")).equals(Arrays.asList("500 g Nudeln", "Salz", "1,5 l Milch", "1 Zitrone", "2-3 Eier")), "Mengen zusammengezählt " + Recipe.needed(new ArrayList<>(), Arrays.asList("200 g Nudeln", "300g nudeln", "½ Zitrone", "1/2 Zitrone")));
        Thing open = new Thing();
        open.kind = Thing.SHOP;
        open.title = "200 g Nudeln";
        ok(Recipe.needed(Arrays.asList(open), Arrays.asList("500 g Nudeln")).equals(Arrays.asList("300 g Nudeln")) && Recipe.needed(Arrays.asList(open), Arrays.asList("200 g Nudeln", "g Nudeln")).isEmpty(), "nur was noch fehlt");
        ok(Recipe.scale(Arrays.asList("400 g Mehl", "3 Eier", "Salz", "1 1/2 TL Zucker", "2 x 400 g Tomaten"), 4, 6).equals(Arrays.asList("600 g Mehl", "4,5 Eier", "Salz", "2,25 TL Zucker", "2 x 400 g Tomaten")), "umgerechnet " + Recipe.scale(Arrays.asList("400 g Mehl", "3 Eier", "1 1/2 TL Zucker", "2 x 400 g Tomaten"), 4, 6));
        Thing rec = new Thing();
        rec.kind = Thing.RECIPE;
        rec.title = "Pfannkuchen";
        ok(Recipe.of(Arrays.asList(rec), "Suppe, pfannkuchen") == rec && Recipe.of(Arrays.asList(rec), "Suppe") == null, "Rezept zum Gericht");
        ok(Homes.KINDS.contains(Thing.RECIPE) && Rights.area(Thing.RECIPE) == Rights.DINNER, "Rezepte gehören der Familie, mit dem Recht am Essensplan");
        List<Agenda.Line> food = new ArrayList<>();
        Agenda.meals(food, Arrays.asList(meal(20500, 2, "Reis", "")));
        ok(Agenda.ics(food, 0).contains("SUMMARY:Abendessen: Reis") && Agenda.ics(food, 0).contains("UID:dinner-20500-2"), "Essensplan im .ics");
        // Ruhiger Anfang: je Alter wenige Bereiche, jeder davon wird in dem Alter auch angeboten.
        for (double m : new double[] {-1, 0, 4, 8, 24, 50, 100, 190}) {
            List<String> track = Track.start(m), need = Need.start(m);
            ok((m < 0) == track.isEmpty() && track.size() <= 5 && (m < 0 || Track.areas(m).containsAll(track)), "Festhalten ab " + m + " Monaten " + track);
            ok(!need.isEmpty() && need.size() <= 3 && Need.areas(m).containsAll(need), "Bereiche ab " + m + " Monaten " + need);
        }
        System.out.println("Fehler: " + bad);
    }
}
