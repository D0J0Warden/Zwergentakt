package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

import java.util.*;

/** Organisation und Familie: übergeben, antworten, löschen, Rechte und Sicherung. */
public class Places {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    /** Wie die Kamera: alle Teile einlesen, durcheinander. */
    static byte[] scan(List<String> codes) throws Exception {
        List<String> l = new ArrayList<>(codes);
        Collections.reverse(l);
        Frames f = new Frames();
        for (String c : l) f.add(c);
        return f.bytes();
    }

    static Place.Result receive(List<Thing> org, List<String> codes, long now) throws Exception {
        return Place.receive(org, scan(codes), now);
    }

    /** Das Team prüft, von wem ein Stand kommt. Ein entferntes Gerät kennt den Schlüssel der Organisation, kann sich damit aber nicht als jemand anderes ausgeben. */
    static void sealed(Pact.Seat ignored) throws Exception {
        long now = 1_800_000_000_000L;
        byte[][] a = Curve.pair(), b = Curve.pair(), out = Curve.pair();
        Context c = new Context(new SharedPreferences());
        Sync.names.put(c, "siegel");
        Store s = new Store(c, Homes.addOrg(c, "Kita"));
        s.things.add(Place.create("Kita", 0, now));
        Thing pa = Person.make("A", Role.PARENT, ""), pb = Person.make("B", Role.CARER, ""), px = Person.make("X", Role.PARENT, "");
        Person.pair(pa, "pa", a[1]);
        Person.pair(pb, "pb", b[1]);
        Person.pair(px, "px", out[1]);
        s.things.addAll(Arrays.asList(pa, pb));
        s.write();
        byte[] org = Place.keys(Place.org(s.things))[1];
        JSONObject o = Pact.hear(b, Place.stand(s, new Known(), pa.id, "", a, now));
        check(Place.proven(s.things, o, org, b, pb.id, now) && Place.proven(s.things, new JSONObject(o.toString()), org, b, pb.id, now + Place.VALID), "Stand vom Admin");
        check(!Place.proven(s.things, o, org, b, pb.id, now + Place.VALID + Baton.SKEW + 1), "alter Stand");
        JSONObject x = new JSONObject(o.toString());
        x.getJSONObject("all").put("neu", 1);
        check(!Place.proven(s.things, x, org, b, pb.id, now), "veränderter Stand");
        JSONObject f = Pact.hear(b, Place.stand(s, new Known(), pa.id, "", out, now));
        check(!Place.proven(s.things, f, org, b, pb.id, now), "entferntes Gerät gibt sich als Admin aus");
        f = Pact.hear(b, Place.stand(s, new Known(), px.id, "", out, now));
        check(!Place.proven(s.things, f, org, b, pb.id, now), "entferntes Gerät unter eigenem Namen");
        // Neuer Schlüssel: nur von einem Admin, Familien erkennen die Organisation wieder.
        List<Thing> fam = new ArrayList<>();
        Thing link = Place.link(fam, Pact.org(scan(Place.code(Place.org(s.things)))), now);
        byte[] mine = Place.keys(link)[1];
        List<String> alt = Place.seal(link, Place.gift("k1", "Mia", 20_000, Collections.emptyList(), "", now));
        byte[][] before = Place.keys(Place.org(s.things));
        // So steht es noch auf den anderen Geräten.
        List<Thing> left = new Store(c, s.id).things;
        Place.renew(s.things);
        byte[] neu = Place.keys(Place.org(s.things))[1];
        check(!Arrays.equals(org, neu), "neuer Schlüssel");
        o = Pact.hear(b, Place.stand(s, new Known(), pa.id, "", a, now));
        check(Place.proven(left, o, neu, b, pb.id, now), "neuer Schlüssel vom Admin");
        o = Pact.hear(a, Place.stand(s, new Known(), pb.id, "", b, now));
        check(!Place.proven(left, o, neu, a, pa.id, now), "neuer Schlüssel nicht vom Team");
        try {
            receive(s.things, alt, now);
            check(false, "alter Code mit neuem Schlüssel");
        } catch (Pact.Wrong e) {
            check(true, "");
        }
        Pact.Org again = Pact.org(scan(Place.code(Place.org(s.things))));
        check(Place.former(fam, again) == link, "Familie erkennt die Organisation");
        Place.relink(link, again);
        check(Place.former(fam, again) == null && fam.size() == 1 && Arrays.equals(Place.keys(link)[1], mine), "Verbindung erneuert");
        byte[] gift = scan(Place.seal(link, Place.gift("k1", "Mia", 20_000, Collections.emptyList(), "", now)));
        try {
            Pact.take(before, gift);
            check(false, "alter Schlüssel liest Neues");
        } catch (Pact.Wrong e) {
            check(true, "");
        }
    }

    public static void main(String[] a) throws Exception {
        long now = 1_800_000_000_000L;
        List<Thing> kita = new ArrayList<>(), other = new ArrayList<>(), sommer = new ArrayList<>(), winter = new ArrayList<>();
        kita.add(Place.create("Kita Sonnenschein", 0, now));
        other.add(Place.create("Sportverein", 4, now));
        Pact.Org o = Pact.org(scan(Place.code(Place.org(kita))));
        check(o.name.equals("Kita Sonnenschein") && o.kind == 0, "Verbindungscode");
        check(!String.join("", Place.code(Place.org(kita))).contains("priv") && scan(Place.code(Place.org(kita))).length < 200, "Verbindungscode ohne geheimen Schlüssel");
        Thing link = Place.link(sommer, o, now), wlink = Place.link(winter, o, now);
        check(Place.link(sommer, o, now) == link && sommer.size() == 1, "zweimal verbinden bleibt eine Verbindung");
        check(!Arrays.equals(Place.keys(link)[1], Place.keys(wlink)[1]), "jede Familie mit eigenem Schlüssel");

        // Zwei Admins, bevor das erste Kind kommt.
        Thing chef = Person.make("Leitung", Role.PARENT, ""), vize = Person.make("Vertretung", Role.PARENT, "");
        Person.join(chef, "h1");
        Person.invite(vize);
        kita.addAll(Arrays.asList(chef, vize));
        check(receive(kita, Place.seal(link, Place.gift("k1", "Mia", 20_000, Collections.emptyList(), "", now - 9)), now).what == Place.Result.LOCKED && Place.pupils(kita).isEmpty(), "mit einem Admin kein Kind, eine offene Einladung zählt nicht");
        Person.join(vize, "h2");
        check(Place.admins(kita) == 2 && Place.ready(kita), "zwei Admins");

        List<Place.Fact> facts = Arrays.asList(new Place.Fact("pickup", "Wer abholen darf", "Oma, 0151", false), new Place.Fact("info0", "Allergien", "Nüsse", true));
        List<String> gift = Place.seal(link, Place.gift("k1", "Mia", 20_000, facts, "Kommt später", now));
        Place.Result r = receive(kita, gift, now);
        check(r.what == Place.Result.NEW && r.pupil.title.equals("Mia") && Place.facts(r.pupil).size() == 2 && Place.facts(r.pupil).get(1).health && Place.born(r.pupil) == 20_000 && Place.note(r.pupil).equals("Kommt später"), "Kind übernommen");
        check(receive(kita, gift, now).what == Place.Result.OLD, "derselbe Code noch einmal");
        try {
            receive(other, gift, now);
            check(false, "andere Organisation liest den Code");
        } catch (Pact.Wrong e) {
            check(true, "");
        }
        r.pupil.text = "Marienkäfer";
        Place.tidy(kita);
        Thing käfer = Place.groups(kita).get(0);
        check(käfer.title.equals("Marienkäfer") && !käfer.text.isEmpty() && r.pupil.text.equals(käfer.id), "Name aus der Testfassung wird eine Gruppe");
        Thing mia = receive(kita, Place.seal(link, Place.gift("k1", "Mia", SleepMath.NO_DAY, facts.subList(0, 1), "", now + 5)), now + 10).pupil;
        check(Place.pupils(kita).size() == 1 && Place.group(kita, mia) == käfer && Place.facts(mia).size() == 1 && Place.born(mia) == SleepMath.NO_DAY && Place.note(mia).isEmpty(), "neue Übergabe ersetzt die alte, die Gruppe bleibt");
        Thing emil = receive(kita, Place.seal(wlink, Place.gift("k1", "Emil", 20_100, Collections.emptyList(), "", now)), now).pupil;
        check(emil != mia && Place.pupils(kita).size() == 2 && Place.groups(kita).size() == 1 && Place.members(kita, null).equals(Collections.singletonList(emil)), "gleicher Platz in einer anderen Familie ist ein anderes Kind");
        check(receive(kita, Place.seal(wlink, Place.gift("k9", "Zeitreise", SleepMath.NO_DAY, Collections.emptyList(), "", now + 9_000_000)), now).pupil.at == now, "falsche Uhr der Familie sperrt nichts");
        kita.removeIf(t -> t.title.equals("Zeitreise"));

        // Fällt ein Admin weg, bleiben vorhandene Kinder aktuell, neue kommen nicht dazu.
        vize.state = Role.CARER;
        check(receive(kita, Place.seal(wlink, Place.gift("k2", "Neu", 20_100, Collections.emptyList(), "", now)), now).what == Place.Result.LOCKED && receive(kita, Place.seal(wlink, Place.gift("k1", "Emil", 20_100, Collections.emptyList(), "", now + 1)), now + 1).what == Place.Result.UPDATED, "nur noch ein Admin");
        vize.state = Role.PARENT;

        // Gruppen: umbenennen, doppelter Name, löschen.
        check(Place.group(kita, "", "marienkäfer", "🐝", Collections.emptyList()) == null && Place.groups(kita).size() == 1, "derselbe Name nur einmal");
        Thing bienen = Place.group(kita, "", "Bienen", "🐝", Arrays.asList(mia.id, emil.id));
        check(Place.members(kita, bienen).size() == 2 && Place.members(kita, käfer).isEmpty() && Place.groups(kita).get(0) == bienen, "Kinder wechseln in die neue Gruppe");
        Thing post = new Thing();
        post.kind = Thing.SHEET;
        post.id = "sheet-g";
        kita.add(post);
        Place.details(post, "g:" + bienen.id, 0, 0);
        Place.group(kita, bienen.id, "Hummeln", "🐝", Collections.singletonList(mia.id));
        check(bienen.title.equals("Hummeln") && Place.addressees(kita, post).equals(Collections.singletonList(mia)) && Place.group(kita, emil) == null, "Umbenennen behält Kinder und Dokumente");
        Place.ungroup(kita, bienen);
        check(Place.find(kita, bienen.id) == null && Place.group(kita, mia) == null && Place.addressees(kita, post).equals(Collections.singletonList(mia)), "gelöschte Gruppe, Kinder und Dokumente bleiben");
        kita.remove(post);
        mia.text = käfer.id;
        Place.tidy(kita);
        check(Place.groups(kita).size() == 1, "nichts Doppeltes");

        // Dokument für eine Gruppe, mit Antwort.
        Thing doc = new Thing();
        doc.kind = Thing.SHEET;
        doc.id = "sheet-1";
        doc.title = "Ausflug";
        doc.text = "Bitte Rucksack mitgeben";
        doc.state = Place.CONSENT;
        doc.count = 1;
        doc.at = now;
        kita.add(doc);
        Place.details(doc, "g:" + käfer.id, 20_500, 0);
        List<String> sheet = Place.publish(kita, doc);
        Thing letter = Place.letter(sommer, scan(sheet), now);
        check(letter.title.equals("Ausflug") && letter.text.contains("Rucksack") && Place.day(letter) == 20_500 && Place.asks(letter) && Place.open(sommer) == 1 && Place.detail(letter, "who").equals("Mia"), "Dokument gelesen");
        try {
            Place.letter(winter, scan(sheet), now);
            check(false, "andere Familie liest das Dokument");
        } catch (Pact.Wrong e) {
            check(true, "");
        }
        List<String> yes = Place.seal(link, Place.answer("k1", "Mia", Place.detail(letter, "doc"), Place.YES, "Gern", now + 1));
        letter.state = Place.YES;
        r = receive(kita, yes, now + 1);
        check(r.what == Place.Result.ANSWER && r.extra.state == Place.YES && r.extra.text.equals("Gern") && Place.replies(kita, doc).size() == 1 && Place.open(sommer) == 0, "Antwort");
        r = receive(kita, Place.seal(link, Place.answer("k1", "Mia", "sheet-1", Place.NO, "", now + 2)), now + 2);
        check(r.extra.state == Place.NO && Place.replies(kita, doc).size() == 1, "geänderte Antwort ersetzt die alte");
        check(receive(kita, yes, now + 3).what == Place.Result.OLD && Place.replies(kita, doc).get(0).state == Place.NO, "alte Antwort gilt nicht wieder");
        doc.title = "Ausflug verschoben";
        doc.at = now + 5;
        letter = Place.letter(sommer, scan(Place.publish(kita, doc)), now + 5);
        check(Place.letters(sommer).size() == 1 && letter.title.equals("Ausflug verschoben") && letter.state == Place.YES, "neue Fassung ersetzt die alte und behält die Antwort");
        Place.details(doc, "", 0, 0);
        check(Place.addressees(kita, doc).size() == 2 && Place.detail(Place.letter(winter, scan(Place.publish(kita, doc)), now + 6), "who").isEmpty(), "an alle, ohne Namen der anderen");
        check(receive(kita, Place.seal(link, Place.answer("k1", "Mia", "fremd", Place.YES, "", now)), now).what == Place.Result.UNKNOWN, "Antwort auf Unbekanntes");

        // Ein Code gilt eine Stunde, eine frühere Bitte um Löschung gilt nach einer neuen Übergabe nicht mehr.
        check(receive(kita, Place.seal(link, Place.gift("k1", "Mia", 20_000, facts, "", now + 6)), now + 6 + Place.VALID + Baton.SKEW + 1).what == Place.Result.LATE, "abgelaufener Code");
        List<String> früher = Place.seal(link, Place.bye("k1", "Mia", now + 7));
        receive(kita, Place.seal(link, Place.gift("k1", "Mia", 20_000, facts, "", now + 8)), now + 8);
        check(receive(kita, früher, now + 8).what == Place.Result.OLD && mia.count != 1, "alte Bitte um Löschung");
        // Bitte um Löschung.
        check(receive(kita, Place.seal(link, Place.bye("k1", "Mia", now + 9)), now + 9).what == Place.Result.BYE && mia.count == 1 && Place.addressees(kita, doc).size() == 1, "Löschung erbeten, bekommt nichts mehr");
        Place.remove(kita, mia);
        check(Place.pupils(kita).size() == 1 && Place.replies(kita, doc).isEmpty(), "Kind samt Antworten weg");

        // Organisation auf dem Gerät, in Sicherung und lesbarer Kopie.
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Lea");
        int f = Homes.addOrg(c, "Kita Sonnenschein"), before = Homes.ids(c).length;
        Store s = new Store(c, f);
        s.things.addAll(kita);
        s.write();
        check(Homes.org(c) == f && Homes.org(c, f) && before == 1, "Organisation zählt nicht als Familie");
        Store home = new Store(c, Homes.ids(c)[0]);
        home.things.addAll(sommer);
        home.write();
        String all = Children.backup(c), plain = Place.plain(all), secret = new JSONObject(Place.org(kita).log).getString("priv"), mine = new JSONObject(link.log).getString("priv");
        check(new JSONObject(all).toString().contains(new JSONObject().put("x", new JSONObject().put("priv", secret).toString()).toString().substring(20, 40)) || all.length() > plain.length(), "Sicherung mit Schlüssel");
        for (String k : new String[] {secret, mine}) check(!plain.contains(k) && !plain.contains(k.replace("/", "\\/")) && !plain.contains(k.replace("/", "\\\\/")), "lesbare Kopie ohne geheime Schlüssel");
        check(plain.contains("Lea") && all.contains("Emil") && !plain.contains("Emil") && !plain.contains("Ausflug mit"), "lesbare Kopie ohne die Kinder der Organisation");
        String open = Vault.open(Keys.seal(c, all), java.util.Collections.<String>emptyList(), null);
        check(open.contains("Lea") && !open.contains("Emil") && !open.contains(secret.substring(0, 20)), "Sicherung ohne Passwort ohne Organisation");
        check(Place.old(kita, System.currentTimeMillis() + 3 * Place.YEAR).size() > 1 && Place.old(kita, now).isEmpty(), "nach einem Jahr nachfragen");
        Context n = new Context(new SharedPreferences());
        Children.restore(n, all);
        check(Homes.org(n) >= 0 && Place.keys(Place.org(new Store(n, Homes.org(n)).things))[0].length == 32 && Arrays.equals(Place.keys(Place.org(new Store(n, Homes.org(n)).things))[0], Place.keys(Place.org(kita))[0]) && Place.pupils(new Store(n, Homes.org(n)).things).size() == 1, "Organisation aus der Sicherung");
        Context p = new Context(new SharedPreferences());
        Children.restore(p, plain);
        check(Homes.org(p) < 0, "keine Organisation aus der lesbaren Kopie");

        // Team ohne Datei: beitreten, Stand übernehmen, zurückgeben, ausschließen.
        Context g1 = new Context(new SharedPreferences()), g2 = new Context(new SharedPreferences()), g3 = new Context(new SharedPreferences());
        Sync.names.put(g1, "a1");
        Sync.names.put(g2, "a2");
        Sync.names.put(g3, "a3");
        int f1 = Homes.addOrg(g1, "Kita Sonnenschein"), f2 = Homes.addOrg(g2, "");
        Store s1 = new Store(g1, f1);
        Thing ich1 = Homes.self(g1, s1);
        s1.things.add(Place.org(kita));
        Pact.Seat seat = Pact.seat(scan(Frames.split(Pact.JOIN, Pact.ask(Sync.device(g2)[1], Sync.self(g2), "Frau Berger"))));
        check(seat.name.equals("Frau Berger") && seat.phone.equals(Sync.self(g2)) && Arrays.equals(seat.pub, Sync.device(g2)[1]), "Beitrittscode");
        Thing zwei = Person.make(seat.name, Role.PARENT, "");
        Person.pair(zwei, seat.phone, seat.pub);
        Person.pair(ich1, Sync.self(g1), Sync.device(g1)[1]);
        s1.things.add(zwei);
        s1.write();
        Sync.paired(g1, s1);
        check(Place.ready(s1.things) && Sync.role(g1, f1) == Role.PARENT && Homes.self(g1, s1) == ich1, "zwei Admins ohne Datei");
        Known k1 = new Known(), k2 = new Known();
        List<String> stand = Place.team(s1, k1, ich1.id, "");
        JSONObject got = Pact.hear(Sync.device(g2), scan(stand));
        Store s2 = new Store(g2, f2);
        Place.hear(s2, k2, got);
        check(!k2.lacks(ich1.id) && k2.owes(ich1.id) == 0 && s1.sum().equals(s2.sum()), "nach dem Beitritt gleich");
        // Bestätigen: danach weiß auch das erste Gerät, was das zweite hat.
        check(Place.hear(s1, k1, Pact.hear(Sync.device(g1), scan(Place.team(s2, k2, Homes.self(g2, s2).id, "")))) == 0 && k1.owes(zwei.id) == 0, "Bestätigung ohne Einträge");
        Sync.paired(g2, s2);
        check(got.getString("from").equals(ich1.id) && Arrays.equals(Place.keys(Place.org(s2.things))[0], Place.keys(Place.org(kita))[0]) && Sync.role(g2, f2) == Role.PARENT && Homes.self(g2, s2).title.equals("Frau Berger"), "Stand übernommen");
        try {
            Pact.hear(Sync.device(g3), scan(stand));
            check(false, "fremdes Gerät liest den Stand");
        } catch (Pact.Wrong e) {
            check(true, "");
        }
        check(!String.join("", stand).contains("Berger"), "Stand verschlüsselt");
        receive(s2.things, Place.seal(link, Place.gift("k1", "Mia", 20_000, facts, "", now + 20)), now + 20);
        s2.write();
        List<String> kurz = Place.team(s2, k2, Homes.self(g2, s2).id, "");
        check(kurz.size() <= 2 && Place.hear(s1, k1, Pact.hear(Sync.device(g1), scan(kurz))) == 1, "nur das neue Kind");
        check(Place.pupils(s1.things).size() == 1, "Kind kommt zurück");
        s1.things.removeIf(x -> x.id.equals(zwei.id));
        s1.write();
        sealed(seat);
        check(s1.gone(zwei.id) && Place.team(s1, k1, ich1.id, "").isEmpty() && !Place.ready(s1.things), "Ausgeschlossen: kein Empfänger mehr");
        // Eigener Name des Kindes bei der Organisation.
        check(Place.alias(link, "k1").isEmpty(), "ohne eigenen Namen");
        Set<String> gab = Place.given(link, "k1");
        Place.alias(link, "k1", "Mia S.");
        check(Place.alias(link, "k1").equals("Mia S.") && Place.alias(link, "k2").isEmpty() && Objects.equals(gab, Place.given(link, "k1")) && Place.keys(link)[0].length == 32, "Name des Kindes je Organisation");

        // Einzelne Rechte.
        Thing kraft = Person.make("Kraft", Role.CARER, "");
        check(Place.rights(kraft) == Place.TEAM && Place.rights(chef) == Place.ALL && Place.rights(null) == 0, "Vorgabe der Rechte");
        kraft.text = "" + (Place.DETAILS | Place.SORT);
        check(Place.rights(kraft) == 5, "Rechte je Person");
        kraft.text = "Unsinn";
        check(Place.rights(kraft) == 0, "Unlesbares gibt keine Rechte");
        Thing kid = Place.pupils(kita).get(0), moved = Thing.read(Thing.json(Collections.singletonList(kid))).get(0), told = Thing.read(Thing.json(Collections.singletonList(kid))).get(0), sheet2 = Thing.read(Thing.json(Collections.singletonList(doc))).get(0);
        moved.text = "group-x";
        told.title = "Anders";
        sheet2.title = "Anders";
        check(Place.may(Place.SORT, kid, moved) && !Place.may(Place.SCAN, kid, moved) && Place.may(Place.SCAN, kid, told) && !Place.may(Place.SORT, kid, told), "zuordnen und scannen getrennt");
        check(!Place.may(Place.SORT, null, kid) && Place.may(Place.SCAN, null, kid) && Place.may(Place.ERASE, kid, null) && !Place.may(Place.ALL & ~Place.ERASE, kid, null), "aufnehmen und löschen getrennt");
        check(Place.may(Place.WRITE, doc, sheet2) && !Place.may(Place.ALL & ~Place.WRITE, doc, sheet2) && !Place.may(Place.TEAM, null, käfer) && Place.may(Place.GROUPS, null, käfer), "Dokumente und Gruppen getrennt");

        // Das Gerät hält sich beim Speichern daran.
        Context t1 = new Context(new SharedPreferences());
        Families.child(t1, 0, "Lea");
        int tf = Homes.addOrg(t1, "Kita Sonnenschein");
        Store ts = new Store(t1, tf);
        ts.things.addAll(kita);
        Thing ich = Person.make("Ich", Role.CARER, "" + (Place.DETAILS | Place.WRITE));
        Person.join(ich, Sync.self(t1));
        ts.things.add(ich);
        ts.write();
        ts = new Store(t1, tf);
        ts.role = Role.CARER;
        Thing mein = Person.mine(ts.things, Sync.self(t1));
        Thing neu = Thing.read(Thing.json(Collections.singletonList(mein))).get(0);
        neu.title = "Frau Sommer";
        check(Place.renames(mein, neu, Sync.self(t1)) && !Place.renames(chef, neu, Sync.self(t1)), "eigener Name im Team");
        neu.state = Role.PARENT;
        check(!Place.renames(mein, neu, Sync.self(t1)), "der Name ja, die Rolle nein");
        mein.text = "63";
        ts.things.removeIf(x -> x.kind.equals(Thing.PUPIL));
        Place.find(ts.things, doc.id).title = "Geändert";
        ts.save();
        ts = new Store(t1, tf);
        check(!Place.pupils(ts.things).isEmpty() && Place.find(ts.things, doc.id).title.equals("Geändert") && Person.mine(ts.things, Sync.self(t1)).text.equals(ich.text), "Speichern beachtet die Rechte, niemand gibt sich selbst welche");

        // Team: ansehen und eintragen ja, löschen nein.
        check(Role.may(Role.CARER, null, "", null, doc) && !Role.may(Role.CARER, null, "", doc, null) && !Role.may(Role.CARER, null, "", null, Place.org(kita)), "Rechte des Teams");
        System.out.println("Fehler: " + bad);
    }
}
