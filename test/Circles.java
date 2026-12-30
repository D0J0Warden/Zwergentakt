package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;

import java.util.List;

/** Mehrere Kinder in einer gemeinsamen Datei und Sicherungen mit mehreren Kindern. */
public class Circles {
    static int bad;

    static void check(boolean ok, String name) {
        if (!ok) bad++;
        System.out.println((ok ? "ok " : "FEHLER ") + name);
    }

    static String share(Context c, int id) {
        return new Store(c, id).share();
    }

    static boolean fails(String file, String message) {
        try {
            Circle.read(file);
            return false;
        } catch (JSONException e) {
            return message == null || message.equals(e.getMessage());
        }
    }

    static void sleep(Context c, int id, long start) {
        Store s = new Store(c, id);
        s.sleeps.add(new SleepMath.Sleep(start, start + 3600_000));
        s.save();
    }

    /** Updates der Fassung von GitHub. */
    static void versions() {
        {
            java.time.ZoneId z = java.time.ZoneId.of("Europe/Berlin");
            java.util.function.ToLongFunction<String> at = x -> java.time.LocalDateTime.parse(x).atZone(z).toInstant().toEpochMilli();
            int[] one = Checks.of(""), two = Checks.of("1200,480");
            check(one.length == 1 && one[0] == 1200 && Checks.text(two).equals("480,1200") && Checks.of("1200,1200,x,5000").length == 1 && Checks.of("1,2,3").length == 2, "Uhrzeiten: ohne Angabe 20 Uhr, höchstens zwei");
            check(Checks.with(one, 1, 480).equals("480,1200") && Checks.with(two, 0, -1).equals("1200") && Checks.with(two, 1, 480).equals("480") && Checks.with(two, 1, 600).equals("480,600"), "Uhrzeiten: hinzufügen, ändern, entfernen");
            check(Checks.next(at.applyAsLong("2026-12-28T19:59"), one, z) == at.applyAsLong("2026-12-28T20:00") && Checks.next(at.applyAsLong("2026-12-28T20:00"), one, z) == at.applyAsLong("2026-12-29T20:00")
                    && Checks.next(at.applyAsLong("2026-12-28T20:00"), two, z) == at.applyAsLong("2026-12-29T08:00"), "Uhrzeiten: die nächste");
            check(Checks.next(at.applyAsLong("2026-10-24T21:00"), one, z) - at.applyAsLong("2026-10-24T20:00") == 25 * 3_600_000L, "Uhrzeiten: auch nach der Zeitumstellung 20 Uhr");
            long eight = at.applyAsLong("2026-12-28T20:03");
            check(!Checks.due(eight, at.applyAsLong("2026-12-29T19:59"), one, z) && Checks.due(eight, at.applyAsLong("2026-12-29T20:01"), one, z) && Checks.due(eight, at.applyAsLong("2026-12-29T08:00"), two, z) && Checks.due(0, eight, one, z), "Uhrzeiten: je Zeit nur einmal, Versäumtes nachholen");
        }
        check(Version.compare("V5.10", "5.9") > 0 && Version.compare("5.5", "V5.5.0") == 0 && Version.compare("5.5", "5.5.1") < 0 && Version.compare("6.0", "5.99") > 0, "Update: Versionen vergleichen");
        boolean odd = false;
        try {
            Version.of("neu/../5");
        } catch (IllegalArgumentException e) {
            odd = true;
        }
        check(odd, "Update: fremder Name wird abgelehnt");
        try {
            String sum = String.join("", java.util.Collections.nCopies(64, "a"));
            check(Notice.of("{}\n") == null, "Notfall: leere Datei heißt kein Notfall");
            Notice n = Notice.of("{\"version\":\"5.7.1\",\"since\":\"5.7\",\"sha256\":\"" + sum + "\",\"reason\":{\"de\":\"Grund\",\"en\":\"Reason\"}}");
            check(n.hits("5.7") && !n.hits("5.7.1") && !n.hits("5.6") && !n.hits("5.8") && !n.hits("?"), "Notfall: nur betroffene Versionen");
            check(n.reason("de").equals("Grund") && n.reason("tr").equals("Reason"), "Notfall: Grund in der eigenen Sprache oder auf Englisch");
            boolean bad = false;
            try {
                Notice.of("{\"version\":\"5.7.1\",\"since\":\"5.7\",\"sha256\":\"\",\"reason\":{\"de\":\"x\"}}");
            } catch (IllegalArgumentException e) {
                bad = true;
            }
            check(bad, "Notfall: ohne Prüfsumme gilt der Hinweis nicht");
        } catch (org.json.JSONException e) {
            check(false, "Notfall: " + e);
        }
    }

    /** Frage und Antwort über die gemeinsame Datei. */
    static void echo() {
        java.util.List<Thing> l = new java.util.ArrayList<>();
        Phones p = new Phones();
        long day = SleepMath.DAY, t = 20_000 * day + 5000;
        p.me("a", "Papa", 52, "5.4", 0);
        Echo.daily(l, "a", p.all, t);
        check(l.isEmpty(), "Prüfung: allein wird nichts gefragt");
        p.me("b", "Mama", 52, "5.4", 0);
        p.me("c", "Oma", 51, "5.3", 0);
        Echo.daily(l, "a", p.all, t);
        check(Echo.asked(l, "a") == t && Echo.open(l, "a", p.all).toString().equals("[b]"), "Prüfung: gefragt wird nur, wer antworten kann");
        Echo.daily(l, "a", p.all, t + 3 * day);
        check(Echo.asked(l, "a") == t, "Prüfung: ohne Antwort bleibt sichtbar, seit wann");
        Echo.answer(l, "b", t + 60_000);
        String once = l.get(1).content();
        Echo.answer(l, "b", t + 120_000);
        check(Echo.answered(l, "a", "b") == t + 60_000 && l.size() == 2 && once.equals(l.get(1).content()), "Prüfung: eine Antwort, kein Hin und Her");
        Echo.daily(l, "a", p.all, t + 60_000);
        check(Echo.asked(l, "a") == t, "Prüfung: am selben Tag keine neue Frage");
        Echo.ask(l, "a", t + 200_000);
        check(Echo.answered(l, "a", "b") == 0 && Echo.open(l, "a", p.all).size() == 1, "Prüfung: neue Frage braucht neue Antwort");
        Echo.answer(l, "b", t + 210_000);
        Echo.daily(l, "a", p.all, t + day);
        check(Echo.asked(l, "a") == t + day, "Prüfung: am nächsten Tag wieder");
        check(Role.may(Role.VIEWER, null, "", null, l.get(1)) && Role.may(Role.CHILD, null, "", l.get(1), l.get(1)), "Prüfung: antworten darf jede Rolle");
        l.get(1).log = "a\tkaputt";
        check(Echo.answered(l, "a", "b") == 0, "Prüfung: kaputte Antwort zählt nicht");
        settled();
    }

    /** Wann feststeht, dass die anderen alles haben, und wann neu gefragt wird. */
    static void settled() {
        java.util.List<Thing> l = new java.util.ArrayList<>();
        Phones p = new Phones();
        long t = 20_000 * SleepMath.DAY, min = 60_000;
        p.me("a", "Papa", 55, "5.7", 0);
        Echo.ask(l, "a", t);
        check(!Echo.settled(l, "a", p.all), "Bestätigung: allein kann niemand bestätigen");
        p.me("b", "Mama", 55, "5.7", 0);
        check(!Echo.settled(l, "a", p.all), "Bestätigung: ohne Antwort offen");
        Echo.renew(l, "a", p.all, t + 90 * min, 30 * min);
        check(Echo.asked(l, "a") == t, "Bestätigung: offene Frage bleibt stehen");
        Echo.answer(l, "b", t + 91 * min);
        check(Echo.settled(l, "a", p.all), "Bestätigung: beantwortet");
        Echo.renew(l, "a", p.all, t + 20 * min, 30 * min);
        check(Echo.asked(l, "a") == t, "Bestätigung: nicht zu oft fragen");
        Echo.renew(l, "a", p.all, t + 92 * min, 30 * min);
        check(Echo.asked(l, "a") == t + 92 * min && !Echo.settled(l, "a", p.all), "Bestätigung: neuer Stand, neue Frage");
        Echo.answer(l, "b", t + 93 * min);
        p.me("c", "Oma", 51, "5.3", 0);
        check(!Echo.settled(l, "a", p.all), "Bestätigung: eine alte Version kann nicht bestätigen");
    }

    public static void main(String[] a) throws Exception {
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Mia");
        Families.child(c, Children.append(c), "Ben");
        Families.child(c, Children.append(c), "Lea");
        check(Children.active(c) == 0 && Children.ids(c).length == 3, "neue Kinder wechseln nicht die Anzeige");
        sleep(c, 0, 1_000_000);
        sleep(c, 1, 2_000_000);

        // Eine Datei aus der Zeit mit einem Kind.
        Phones phones = new Phones();
        phones.me("x", "Mama", 45, "3.15", 0);
        Circle old = Circle.read(phones.attach(share(c, 0)));
        check(old.kids.size() == 1 && !old.kids.get(Circle.FIRST).contains("phones") && old.home.isEmpty(), "alte Datei lesbar, Handys gehören zur Datei");
        check(Circle.read("  ").kids.isEmpty(), "leere Datei");

        // Zwei Kinder und die Familie.
        int f = Homes.add(c, "Sommer");
        Circle two = new Circle();
        two.home = new Store(c, f).share();
        two.kids.put(Circle.FIRST, share(c, 0));
        two.kids.put("ab", share(c, 1));
        String file = phones.attach(two.write());
        Circle back = Circle.read(file);
        check(back.kids.size() == 2 && Circle.name(back.kids.get(Circle.FIRST)).equals("Mia") && Circle.name(back.kids.get("ab")).equals("Ben") && back.home.contains("Sommer"), "zwei Kinder und die Familie");
        check(!file.contains("Lea"), "nicht geteilte Kinder stehen nicht in der Datei");
        check(Circle.read(file.replace("\"version\":7,\"home\"", "\"version\":6,\"egal\"")).home.isEmpty(), "Datei aus Version 4.1");
        Phones read = new Phones();
        read.read(file, 0);
        check(read.people("y").equals(java.util.Collections.singletonList("Mama")) && read.people("x").isEmpty() && !read.older("y", 45) && read.older("y", 46), "Personen und ältere Versionen");
        check(fails(file.replace("\"version\":7", "\"version\":8"), "Neuere Version") && fails(file.replace("Zwergentakt-Familie\",\"version\":7", "Fremd\",\"version\":7"), "Fremde Datei") && fails("kaputt", null), "neuere, fremde und kaputte Datei");
        seats();

        // Zweites Handy übernimmt beide und ändert eines.
        Context d = new Context(new SharedPreferences());
        int mia = 0, ben = Children.append(d);
        new Store(d, mia).yieldProfile();
        new Store(d, ben).yieldProfile();
        Store m = new Store(d, mia), b = new Store(d, ben);
        check(m.merge(back.kids.get(Circle.FIRST)) && b.merge(back.kids.get("ab")), "übernommen");
        check(new Store(d, mia).name.equals("Mia") && new Store(d, ben).name.equals("Ben") && new Store(d, mia).sleeps.size() == 1 && new Store(d, mia).sleeps.get(0).start == 1_000_000 && new Store(d, ben).sleeps.get(0).start == 2_000_000, "nichts vermischt");
        sleep(d, ben, 9_000_000);
        Circle theirs = new Circle();
        theirs.home = two.home;
        theirs.kids.put(Circle.FIRST, share(d, mia));
        theirs.kids.put("ab", share(d, ben));
        back = Circle.read(theirs.write());
        check(!new Store(c, 0).merge(back.kids.get(Circle.FIRST)) && new Store(c, 1).merge(back.kids.get("ab")) && new Store(c, 1).sleeps.size() == 2 && new Store(c, 0).sleeps.size() == 1, "Änderung kommt nur beim richtigen Kind an");
        two.kids.put(Circle.FIRST, share(c, 0));
        two.kids.put("ab", share(c, 1));
        check(two.write().equals(theirs.write()), "danach haben beide dieselbe Datei");
        Circle kept = Circle.read(two.write());
        check(Circle.read(kept.write()).write().equals(kept.write()), "Durchreichen ändert nichts");

        // Dasselbe Kind erkennen.
        Context e = new Context(new SharedPreferences());
        check(Circle.match(e, Homes.ids(e)[0], share(c, 0)) == -1, "leeres Handy");
        Homes.part(e, Homes.ids(e)[0], 0);
        Families.child(e, 0, "Emil");
        check(Circle.match(e, Homes.ids(e)[0], share(c, 0)) == 0, "gleicher Geburtstag");
        Families.child(e, Children.append(e), "mia ");
        check(Circle.match(e, Homes.ids(e)[0], share(c, 0)) == 1, "gleicher Name zählt mehr");
        Homes.join(e, Homes.ids(e)[0], 1, "x");
        check(Circle.match(e, Homes.ids(e)[0], share(c, 0)) == 0, "Kinder dieser Familie zählen nicht");
        check(Circle.match(e, Homes.ids(e)[0], share(c, 2)) == -1, "anderes Kind");

        follow();
        backups(c);
        echo();
        versions();
        System.out.println("Fehler: " + bad);
    }

    static boolean opens(String file, String code) throws JSONException {
        try {
            Vault.open(file, java.util.Collections.singleton(code), null);
            return true;
        } catch (Vault.Locked e) {
            return false;
        }
    }

    /** Je Person ein eigener Code. */
    private static void seats() throws Exception {
        List<Thing> l = new java.util.ArrayList<>();
        Thing mama = Person.make("Mama", Role.PARENT, ""), oma = Person.make("Oma", Role.CARER, ""), kind = Person.make("Mia", Role.CHILD, "");
        Person.join(mama, "h1");
        Person.invite(oma);
        l.add(mama);
        l.add(oma);
        l.add(kind);
        String invited = Person.code(oma), file = Vault.seal("x", "Inhalt", Person.locks(l), 2);
        check(opens(file, Person.code(mama)) && opens(file, invited) && !opens(file, Vault.newCode()) && Person.locks(l).size() == 2, "jeder Code öffnet, ohne Handy kein Schloss");
        check(Person.byCode(l, invited) == oma && Person.mine(l, "h1") == mama && Person.mine(l, "h2") == null, "Platz gefunden");
        Person.join(oma, "h2");
        file = Vault.seal("x", "Inhalt", Person.locks(l), 2);
        check(!opens(file, invited) && opens(file, Person.code(oma)) && Person.byCode(l, invited) == null && Person.mine(l, "h2") == oma, "Einladung gilt nur einmal");
        String gone = Person.code(oma);
        l.remove(oma);
        check(!opens(Vault.seal("x", "Inhalt", Person.locks(l), 2), gone) && opens(Vault.seal("x", "Inhalt", Person.locks(l), 2), Person.code(mama)), "entfernt: nur dieser Code gilt nicht mehr");
        // Wer dabei war, kennt aus der Datei auch die Codes der anderen. Sie gelten nach dem Entfernen nur noch, bis jedes Handy einen neuen hat.
        Thing papa = Person.make("Papa", Role.PARENT, ""), tante = Person.make("Tante", Role.CARER, "");
        Person.join(papa, "h3");
        Person.invite(tante);
        l.add(papa);
        l.add(tante);
        String[] seen = {Person.code(mama), Person.code(papa), Person.code(tante)};
        Person.renew(l);
        check(!Person.code(tante).equals(seen[2]) && Person.renews(mama) && Person.renews(papa) && !Person.renews(tante) && Person.mine(l, "h3") == papa && Person.code(papa).equals(seen[1]), "erneuern: vorgemerkt, Einladung sofort neu");
        for (Thing t : new Thing[] {mama, papa}) if (Person.renews(t)) Person.join(t, Person.phone(t));
        file = Vault.seal("x", "Inhalt", Person.locks(l), 2);
        check(!opens(file, seen[0]) && !opens(file, seen[1]) && !opens(file, seen[2]) && opens(file, Person.code(mama)) && opens(file, Person.code(papa)) && !Person.renews(mama), "erneuern: gemerkte Codes öffnen nichts Neues");
        l.remove(papa);
        l.remove(tante);
        // Der frühere gemeinsame Code bleibt, bis alle Handys von damals einen eigenen haben.
        long now = System.currentTimeMillis();
        String common = Vault.newCode();
        l.add(Person.key(common, 2));
        check(!Person.retire(l, now) && opens(Vault.seal("x", "Inhalt", Person.locks(l), 2), common), "früherer Code gilt noch");
        check(!Person.retire(l, now + 50 * SleepMath.DAY) && Person.retire(new java.util.ArrayList<>(l), now + 61 * SleepMath.DAY), "höchstens 60 Tage");
        l.add(oma);
        check(Person.retire(l, now) && !opens(Vault.seal("x", "Inhalt", Person.locks(l), 2), common), "früherer Code fällt weg");
        // Angepasste feste Rolle.
        check(Role.effective(l, oma) == Role.CARER && Role.rights(l, oma) == null, "Großeltern wie vorgesehen");
        Thing r = Teams.make(Thing.RIGHTS, "Großeltern", "");
        Rights x = Rights.standard(Role.CARER);
        for (String kinds : new String[] {Thing.SHOP, Thing.PIN, Thing.TASK, Thing.MONEY, Thing.CHORE, Thing.WISH, Thing.INFO}) check(x.level(kinds) == Role.level(Role.CARER, null, kinds), "Anpassen beginnt beim bisherigen Stand: " + kinds);
        x.levels[Rights.SHOP] = Rights.HIDE;
        r.id = Role.standard(Role.CARER);
        r.log = x.text();
        l.add(r);
        check(Role.effective(l, oma) == Role.OWN && Rights.read(Role.rights(l, oma).log).level(Thing.SHOP) == Rights.HIDE && Role.effective(l, mama) == Role.PARENT, "Großeltern ohne Einkaufsliste");
    }

    /** Die Familie wechselt mit dem Kind, außer das Kind ist auch in der gewählten. */
    private static void follow() {
        Context c = new Context(new SharedPreferences());
        int mama = Homes.ids(c)[0], ben = Children.append(c), mia = Children.ids(c)[0], papa = Homes.add(c, "Bei Papa"), ohne = Homes.add(c, "Verein");
        Homes.join(c, papa, ben, "p");
        Homes.join(c, papa, mia, "q");
        Homes.part(c, mama, ben);
        Homes.select(c, mama);
        Children.select(c, ben);
        Homes.follow(c);
        check(Homes.current(c) == papa, "Familie folgt dem Kind");
        Children.select(c, mia);
        Homes.follow(c);
        check(Homes.current(c) == papa, "Kind in beiden Familien: Auswahl bleibt");
        Homes.select(c, ohne);
        Homes.follow(c);
        check(Homes.current(c) == mama, "Familie ohne dieses Kind");
    }

    private static void backups(Context c) throws Exception {
        Homes.join(c, Homes.add(c, "Bei Papa"), 1, "p");
        c.getSharedPreferences("ritual", 0).edit().putString("steps", "Baden").apply();
        String all = Children.backup(c), ben = Children.single(c, 1);
        check(ben.contains("Ben") && !ben.contains("Mia") && !ben.contains("Lea") && !ben.contains("Bei Papa") && !ben.contains("Baden"), "ein Kind ohne Geschwister und Einstellungen");

        // Neues Handy: der leere Platz wird benutzt.
        Context n = new Context(new SharedPreferences());
        Children.restore(n, all);
        check(Children.ids(n).length == 3 && Children.name(n, 0).equals("Mia") && Children.active(n) == 0 && Homes.label(n, 1).contains("Bei Papa"), "alle auf ein neues Handy");

        // Zweimal einlesen verdoppelt nichts.
        Children.restore(n, all);
        check(Children.ids(n).length == 3 && new Store(n, 1).sleeps.size() == 2, "zweimal eingelesen");

        // Ein Kind, das nicht in der Sicherung steht, bleibt.
        Context p = new Context(new SharedPreferences());
        Families.child(p, 0, "Tom");
        Families.child(p, Children.append(p), "Ben");
        sleep(p, 0, 5_000_000);
        List<Children.Saved> kids = Children.read(p, all);
        check(kids.size() == 3 && kids.get(0).id == -1 && kids.get(1).id == 1 && kids.get(2).id == -1, "Mia und Lea neu, Ben ersetzt");
        Children.restore(p, all, kids.subList(1, 2), false);
        check(Children.ids(p).length == 2 && new Store(p, 1).sleeps.size() == 2 && new Store(p, 0).sleeps.size() == 1 && Children.active(p) == 1, "nur Ben eingelesen");
        check(p.getSharedPreferences("ritual", 0).getString("steps", "").isEmpty(), "Einstellungen nur bei allen");
        Children.restore(p, ben);
        check(Children.ids(p).length == 2 && Children.name(p, 0).equals("Tom"), "Sicherung mit einem Kind ersetzt nur dieses");
        Children.restore(p, all);
        check(Children.ids(p).length == 4 && Children.name(p, 0).equals("Tom") && new Store(p, 0).sleeps.size() == 1, "Tom bleibt");

        // Zwillinge haben denselben Geburtstag.
        Context z = new Context(new SharedPreferences());
        Families.child(z, 0, "Ada");
        Families.child(z, Children.append(z), "Ida");
        Store ida = new Store(z, 1);
        ida.settings.birthDay = 20000;
        ida.save();
        String twins = Children.backup(z);
        List<Children.Saved> t = Children.read(z, twins);
        check(t.get(0).id == 0 && t.get(1).id == 1, "Zwillinge am Namen erkannt");
        ida.name = "Ina";
        ida.save();
        t = Children.read(z, twins);
        check(t.get(0).id == 0 && t.get(1).id == -1, "umbenannter Zwilling ersetzt nie den anderen");
        String before = Children.backup(z);
        try {
            Children.restore(z, twins.replace("\"birthDay\": 20000", "\"birthDay\": \"x\""));
            check(false, "kaputt");
        } catch (JSONException x) {
            check(before.equals(Children.backup(z)), "kaputte Sicherung ändert nichts");
        }
    }
}
