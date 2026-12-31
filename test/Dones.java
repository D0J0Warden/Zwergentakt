package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Erledigte To-dos im Tagebuch und die Höhe der Knöpfe in Fenstern. */
public class Dones {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Thing habit(String id, String name) {
        Thing t = new Thing();
        t.kind = Thing.HABIT;
        t.id = id;
        t.title = name;
        return t;
    }

    public static void main(String[] a) {
        ZoneId z = ZoneId.of("Europe/Berlin");
        long now = ZonedDateTime.of(2026, 12, 29, 14, 5, 0, 0, z).toInstant().toEpochMilli(), day = 86400000L;
        List<Event> all = new ArrayList<>();
        Event note = new Event();
        note.type = Event.NOTE;
        note.at = now;
        note.text = "Baden";
        all.add(note);
        Thing bath = habit("h1", "Baden"), other = habit("h2", "Baden");
        Done.check(bath, all, true, now, z);
        Done.check(other, all, true, now, z);
        check(all.size() == 3 && Done.is(all.get(1)) && all.get(1).at == now, "abgehakt mit Uhrzeit");
        check(all.get(1).name().equals("Baden") && all.get(1).text.equals("Baden") && !Tile.is(all.get(1)) && !Calm.is(all.get(1)), "Name, auch für ältere Versionen");
        check(!Done.is(note) && Rights.area(all.get(1)) == Rights.HABITS, "Notiz bleibt Notiz");
        Done.check(bath, all, true, now + 60000, z);
        check(all.size() == 2 && all.contains(note) && !Life.done(bath, Event.day(now, z).toEpochDay()), "Häkchen zurück, nur eigener Eintrag weg");
        Done.check(bath, all, true, now, z);
        Done.check(bath, all, true, now + day, z);
        check(all.size() == 4, "nächster Tag kommt dazu");
        Done.check(bath, all, true, now + day, z);
        check(all.size() == 3, "gestern bleibt stehen");
        Thing once = habit("h3", "Müll | raus");
        Life.rhythm(once, Life.ONCE, 0);
        Done.check(once, all, true, now, z);
        check(all.size() == 4 && all.get(3).name().equals("Müll | raus"), "Name mit Strich");
        Done.check(once, all, true, now + 3 * day, z);
        check(all.size() == 3 && once.log.isEmpty(), "einmaliges später wieder offen");
        Done.check(once, all, false, now, z);
        check(all.size() == 3 && !once.log.isEmpty(), "abgeschaltet: nur das Häkchen");
        // Früher Abgehaktes, nur mit Tag
        Thing old = habit("h4", "Zähne putzen"), job = habit("j1", "Spülen");
        job.kind = Thing.JOB;
        long d = Event.day(now, z).toEpochDay();
        old.log = (d - 60) + "," + (d - 2) + "," + (d - 1);
        job.log = "" + (d - 1);
        List<Event> diary = new ArrayList<>();
        List<Event> seen = Done.old(Arrays.asList(old, job, new Thing()), diary, z);
        check(seen.size() == 4 && diary.isEmpty() && Done.untimed(seen.get(0)) && Event.day(seen.get(2).at, z).toEpochDay() == d - 1, "alte Tage ohne Uhrzeit");
        check(Done.job(seen.get(3)) && Rights.area(seen.get(3)) == Rights.JOBS && seen.get(3).detail().contains("ohne Uhrzeit"), "Aufgabe der Familie");
        Done.change(diary, seen.get(2), 0);
        check(Done.shown(diary).isEmpty() && Done.old(old, diary, z).size() == 2, "Gelöschtes kommt nicht wieder");
        Done.change(diary, seen.get(1), now - 2 * day);
        check(Done.shown(diary).size() == 1 && !Done.untimed(diary.get(1)) && Done.old(old, diary, z).size() == 1, "Uhrzeit ergänzt");
        Done.check(old, diary, true, now, z);
        check(!Life.done(old, d - 60) && diary.size() == 4 && diary.get(3).id.equals("done-h4-" + (d - 60)) && Done.untimed(diary.get(3)), "nach 60 Tagen bleibt der Eintrag");
        check(Done.old(old, diary, z).isEmpty(), "nichts doppelt");
        Done.check(old, diary, true, now, z);
        check(diary.size() == 3 && Done.old(old, diary, z).isEmpty(), "Häkchen zurück, der Rest bleibt");
        Event before = new Event();
        before.type = Event.NOTE;
        before.note = "To-do|h1|Baden";
        check(!Done.is(before), "fremdes Format bleibt Notiz");

        check(Popup.height(300, 1400) == 300 && Popup.height(900, 1000) == 500, "Höhe der Knöpfe");
        // Verlauf der eingelösten Sterne: zweimal schon früher ohne Datum, zweimal jetzt.
        Thing ice = habit("r1", "Eis"), movie = habit("r2", "Kino"), task = habit("c1", "Tisch decken");
        ice.kind = movie.kind = Thing.REWARD;
        ice.log = movie.log = "";
        ice.value = 10;
        ice.count = 2;
        movie.value = 5;
        movie.count = 0;
        task.kind = Thing.CHORE;
        task.value = 1;
        task.count = 100;
        List<Thing> star = new ArrayList<>(Arrays.asList(ice, movie, task));
        Life.redeem(ice, now, "Mama");
        Life.redeem(movie, now + 5, "");
        List<Life.Redeemed> past = Life.redeemed(star);
        check(past.size() == 3 && past.get(0).reward == movie && past.get(0).by.isEmpty() && past.get(1).at == now && past.get(1).by.equals("Mama") && past.get(1).stars() == 10 && past.get(2).at == 0 && past.get(2).times == 2 && past.get(2).stars() == 20, "Verlauf");
        check(Life.stars(star) == 65, "Sterne nach dem Einlösen");
        Life.unredeem(past.get(1));
        Life.unredeem(past.get(0));
        check(Life.stars(star) == 80 && Life.redeemed(star).size() == 1 && ice.count == 2 && movie.count == 0 && movie.log.isEmpty(), "zurückgenommen");
        Life.unredeem(past.get(0));
        check(movie.count == 0, "nur einmal");
        Thing fresh = habit("r3", "");
        fresh.kind = Thing.REWARD;
        fresh.log = "";
        fresh.count = 0;
        check(Life.reward(movie, fresh, "Kino", 5, Life.LIMITED) == movie && !Life.over(movie), "einmalig, noch zu haben");
        Life.redeem(movie, now, "Papa");
        check(Life.over(movie) && Life.stars(star) == 75 && Life.redeemed(star).get(0).reward == movie, "einmalig eingelöst: nur noch im Verlauf");
        Life.unredeem(Life.redeemed(star).get(0));
        check(!Life.over(movie) && Life.stars(star) == 80, "zurückgenommen steht sie wieder in der Liste");
        Life.redeem(ice, now, "Mama");
        check(!Life.over(ice), "immer einlösbar bleibt");
        Life.unredeem(Life.redeemed(star).get(0));
        Thing next = Life.reward(ice, fresh, "Eis", 20, Life.LIMITED);
        star.add(next);
        check(next == fresh && Life.over(ice) && !Life.over(next) && next.count == 0 && Life.stars(star) == 80 && Life.redeemed(star).size() == 1, "Ändern lässt schon Eingelöstes unberührt");
        System.out.println("Fehler: " + bad);
    }
}
