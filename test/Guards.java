package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

import java.util.*;

/** Familiendatei mit eigenem Schlüssel je Person: Rechte, Einladung, Entfernen, veränderte Apps. Der Ablauf folgt Sync.Run. */
public class Guards {
    static int bad;
    static long now = 1_800_000_000_000L;
    static String file = "";

    static void is(String what, boolean ok) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static class Phone {
        final Context c = new Context(new SharedPreferences());
        final String name;
        final byte[][] pair;
        Store family, kid;
        final Map<String, String> keys = new TreeMap<>(), invites = new TreeMap<>();
        String code = "", last = "";
        JSONObject join;
        boolean guarded;
        int refused;

        Phone(String name) throws Exception {
            this.name = name;
            Sync.names.put(c, name);
            pair = Curve.pair();
            Families.child(c, 0, name.equals("papa") ? "Mia" : "");
            family = new Store(c, Homes.ids(c)[0]);
            family.things.clear();
            family.me = name;
            kid = new Store(c, 0);
            kid.sleeps.clear();
            kid.events.clear();
        }

        Thing me() {
            return Guard.mine(family.things, pair[1]);
        }

        /** Ein Abgleich. Liefert, ob die Datei geschrieben wurde. */
        boolean sync() throws Exception {
            String plain = file.isEmpty() ? "" : Vault.open(file, Arrays.asList(Vault.pair(pair), code), null);
            Guard g = Guard.read(plain);
            Circle circle = new Circle();
            List<Guard.Over> overs = new ArrayList<>();
            refused = 0;
            if (g != null) {
                Thing was = me();
                Guard.Ticket t = was != null ? null : g.ticket(code, now);
                if (!g.trusted(family, t == null ? null : t.root) && (was == null || guarded || !g.first(family))) {
                    if (was == null || was.state != Role.PARENT || !guarded) throw new SecurityException("nicht von Eltern");
                    g = null;
                } else {
                    if (was != null && !guarded) g.adopt(family);
                    if (t != null) {
                        join = t.join(name, pair[1], name);
                        keys.putAll(g.keys(t.person, t.priv, Person.pub(Place.find(g.people(), t.person))));
                    } else {
                        keys.clear();
                        keys.putAll(g.keys(was.id, pair[0], pair[1]));
                    }
                    circle = g.circle(keys);
                }
            }
            if (!circle.home.isEmpty()) family.merge(circle.home);
            if (g != null) {
                g.arrivals(family, now);
                if (join != null && me() == null) Guard.seat(family.things, Place.find(family.things, join.getString("person")), name, pair[1], name);
                overs = g.overs(family, me() == null ? "" : me().id, keys);
                for (Guard.Over o : overs) {
                    String s = o.admitted(family, Guard.HOME, family, now);
                    if (!s.isEmpty()) family.merge(s);
                }
            }
            if (circle.kids.get("k") != null) kid.merge(circle.kids.get("k"));
            for (Guard.Over o : overs) {
                String s = o.admitted(kid, "k", family, now);
                if (!s.isEmpty()) kid.merge(s);
            }
            Thing me = me();
            if (me == null) throw new SecurityException("kein Platz");
            if (me.state != Role.PARENT) {
                kid.shed(Role.effective(family.things, me), Guard.rights(family.things, me));
                kid.write();
                family.shed(Role.effective(family.things, me), Guard.rights(family.things, me));
            }
            boolean signer = me.state == Role.PARENT && (g == null || g.signs(me, pair[1]));
            if (signer) Guard.settle(family.things, pair, invites, now);
            family.write();
            circle.home = family.share();
            circle.kids.put("k", kid.share());
            Map<String, Store> all = new TreeMap<>();
            all.put(Guard.HOME, family);
            all.put("k", kid);
            Set<String> keep = new TreeSet<>();
            for (Guard.Over o : overs) {
                refused += o.refused[0];
                if (o.refused[0] > 0) keep.add(o.person);
            }
            String out = signer ? Guard.parents(g, circle.write(), family, all, me.id, pair, keys, keep, now) : g.add(family, all, me, pair, keys, g.seated(me, pair[1]) ? null : join, now);
            guarded = true;
            last = out;
            if (!plain.isEmpty() && Zwergenfile.same(out, plain)) return false;
            file = Zwergenfile.seal("Zwergentakt-Familie", out, Guard.locks(family.things, now), 4);
            return true;
        }

        boolean blocked() throws Exception {
            try {
                sync();
                return false;
            } catch (Vault.Locked | SecurityException e) {
                return true;
            }
        }

        Event note(String text) {
            Event e = event(Event.NOTE, System.currentTimeMillis());
            e.text = text;
            kid.events.add(e);
            kid.write();
            return e;
        }

        boolean knows(String text) {
            for (Event e : kid.events) if (e.text.equals(text)) return true;
            return false;
        }

        Thing find(String kind) {
            for (Thing t : family.things) if (t.kind.equals(kind)) return t;
            return null;
        }
    }

    static Thing invite(Phone from, String name, int role) {
        Thing t = Person.make(name, role, "");
        Person.invite(t);
        from.family.things.add(t);
        from.family.write();
        return t;
    }

    static Phone join(Phone from, String name, int role) throws Exception {
        Thing t = invite(from, name, role);
        from.sync();
        Phone p = new Phone(name);
        p.code = from.invites.get(t.id);
        p.sync();
        return p;
    }

    static void quiet(Phone... all) throws Exception {
        for (int i = 0; i < 3; i++) for (Phone p : all) p.sync();
        for (Phone p : all) is("Ruhe bei " + p.name, !p.sync());
    }

    /** Umstellung durch ein Handy, dessen Schlüssel das andere noch nicht kennt. known: 0 = eingeladen, 1 = dabei ohne Schlüssel, 2 = nur Betreuung, 3 = unbekannt. */
    static void late(int known) throws Exception {
        file = "";
        Phone papa = new Phone("papa"), mama = new Phone("mama");
        Thing p = Person.make("papa", Role.PARENT, ""), m = Person.make("mama", known == 2 ? Role.CARER : Role.PARENT, "");
        Person.pair(p, "papa", papa.pair[1]);
        if (known == 0) Person.invite(m);
        else {
            m.count = Person.JOINED;
            m.log = "\nmama";
        }
        for (Phone x : new Phone[] {papa, mama}) for (Thing t : new Thing[] {p, m}) if (x == mama || t == p || known < 3) x.family.things.add(Thing.read(Thing.json(Collections.singletonList(t))).get(0));
        Thing own = Place.find(mama.family.things, m.id);
        own.state = Role.PARENT;
        Person.pair(own, "mama", mama.pair[1]);
        own.mod = now;
        papa.family.write();
        mama.family.write();
        mama.note("von Mama");
        mama.sync();
        if (known > 1) {
            is("Umstellung von Fremden zählt nicht " + known, papa.blocked());
            return;
        }
        is("schon umgestellt: kein Vertrauen auf den ersten Blick", !Guard.read(mama.last).trusted(papa.family, null));
        is("Papa nimmt die Umstellung von Mama an " + known, !papa.blocked() && papa.knows("von Mama") && Guard.mine(papa.family.things, mama.pair[1]) != null);
        quiet(papa, mama);
        papa.note("von Papa");
        papa.sync();
        mama.sync();
        is("danach geht alles hin und her", mama.knows("von Papa"));
    }

    static Event event(int type, long at) {
        Event e = new Event();
        e.type = type;
        e.at = at;
        return e;
    }

    static Thing thing(String kind, String title) {
        Thing t = new Thing();
        t.kind = kind;
        t.title = title;
        return t;
    }

    public static void main(String[] args) throws Exception {
        now = System.currentTimeMillis();
        byte[][] k = Curve.pair();
        byte[] text = "Hallo".getBytes(), sign = Curve.sign(k[0], text);
        for (int i = 0; i < 50; i++) is("Unterschrift", Curve.signed(k[1], text, Curve.sign(k[0], text)));
        sign[9] ^= 1;
        is("falsche Unterschrift", !Curve.signed(k[1], text, sign) && !Curve.signed(Curve.pair()[1], text, Curve.sign(k[0], text)));

        for (int i = 0; i < 4; i++) late(i);
        file = "";
        Phone papa = new Phone("papa");
        Thing first = Person.make("papa", Role.PARENT, "");
        Person.pair(first, "papa", papa.pair[1]);
        papa.family.things.add(first);
        Thing money = thing(Thing.BUDGET, "Haushalt");
        papa.family.things.add(money);
        papa.family.write();
        papa.note("erste Notiz");
        papa.sync();
        is("nichts Neues, nichts geschrieben", !papa.sync());

        // Mama als Eltern, Oma als Betreuung, Kind.
        Phone mama = join(papa, "mama", Role.PARENT);
        is("Mama liest sofort alles", mama.knows("erste Notiz") && mama.find(Thing.BUDGET) != null && mama.me().state == Role.PARENT);
        String before = mama.code;
        mama.code = "";
        quiet(papa, mama);
        is("Papa kennt Mama", Guard.mine(papa.family.things, mama.pair[1]) != null && papa.invites.isEmpty());
        Phone dieb = new Phone("dieb");
        dieb.code = before;
        is("Code gilt nur einmal", dieb.blocked());

        Phone oma = join(mama, "oma", Role.CARER);
        is("Oma sieht das Budget nicht", oma.knows("erste Notiz") && oma.find(Thing.BUDGET) == null && !oma.last.contains("Haushalt") && oma.keys.isEmpty());
        SleepMath.Sleep s = new SleepMath.Sleep(now - 5_000_000, now - 1_000_000);
        oma.kid.sleeps.add(s);
        oma.kid.write();
        oma.note("von Oma");
        oma.sync();
        papa.sync();
        is("Oma trägt Schlaf ein, aber keine Notiz", papa.kid.sleeps.size() == 1 && !papa.knows("von Oma") && papa.refused == 0);
        quiet(papa, mama, oma);
        is("bei Mama", mama.kid.sleeps.size() == 1);

        // Oma darf ein eigenes Recht bekommen.
        Thing own = new Thing();
        own.kind = Thing.RIGHTS;
        own.id = Role.standard(Role.CARER);
        Rights r = Rights.standard(Role.CARER);
        r.levels[Rights.NOTE] = Rights.EDIT;
        r.levels[Rights.GROWTH] = Rights.HIDE;
        own.log = r.text();
        papa.family.things.add(own);
        papa.family.write();
        papa.kid.events.add(event(Event.WEIGHT, now - 1000));
        papa.kid.events.get(papa.kid.events.size() - 1).value = 4.25;
        papa.kid.write();
        quiet(papa, oma, mama);
        is("mehr Recht wirkt", papa.knows("von Oma") && mama.knows("von Oma"));
        is("Gewicht verborgen", oma.kid.events.stream().noneMatch(e -> e.type == Event.WEIGHT) && mama.kid.events.stream().anyMatch(e -> e.type == Event.WEIGHT && e.value == 4.25) && !oma.last.contains("4.25"));
        // Löschen durch Oma kommt an.
        oma.kid.events.removeIf(e -> e.text.equals("von Oma"));
        oma.kid.write();
        quiet(oma, papa, mama);
        is("gelöscht", !papa.knows("von Oma") && !mama.knows("von Oma"));

        // Eine veränderte App: Oma macht sich zu Eltern, ändert Fremdes, schreibt in die Zukunft.
        String good = file;
        Thing me = oma.me();
        me.state = Role.PARENT;
        oma.family.write();
        JSONObject evil = new JSONObject(oma.last);
        evil.getJSONObject("home").getJSONArray("things").put(new JSONObject(Thing.json(Collections.singletonList(me)).get(0).toString()).put("mod", now * 2));
        file = Zwergenfile.seal("Zwergentakt-Familie", evil.toString(), Guard.locks(papa.family.things, now), 4);
        int role = papa.family.things.stream().filter(t -> t.title.equals("oma")).findFirst().get().state;
        papa.sync();
        is("gefälschter Grundstand zählt nicht", role == Role.CARER && papa.family.things.stream().filter(t -> t.title.equals("oma")).findFirst().get().state == Role.CARER);
        is("Papa stellt ihn wieder her", !mama.blocked() && mama.family.things.stream().filter(t -> t.title.equals("oma")).findFirst().get().state == Role.CARER);
        // Selbst unterschrieben, aber ohne Eltern-Recht.
        Map<String, Store> all = new TreeMap<>();
        all.put(Guard.HOME, oma.family);
        all.put("k", oma.kid);
        Circle full = new Circle();
        full.home = oma.family.share();
        full.kids.put("k", oma.kid.share());
        String mine = Guard.parents(Guard.read(oma.last), full.write(), oma.family, all, me.id, oma.pair, new TreeMap<>(), new TreeSet<>(), now);
        is("Grundstand von Oma", !Guard.read(mine).trusted(papa.family, null) && !Guard.read(mine).trusted(mama.family, null));
        // Ein Beitrag mit mehr, als erlaubt ist.
        file = good;
        Store more = Store.of(oma.kid.share());
        Event x = event(Event.MEDICINE, now);
        x.id = "eeee";
        x.mod = now;
        more.events.add(x);
        Event far = event(Event.NOTE, now);
        far.id = "ffff";
        far.mod = now * 2;
        more.events.add(far);
        int[] no = new int[1];
        String left = papa.kid.admit(more.share(), Role.OWN, r, "oma", now, no);
        is("nur Erlaubtes", no[0] == 2 && !left.contains("eeee") && !left.contains("ffff"));
        is("als Eltern alles außer der Zukunft", papa.kid.admit(more.share(), Role.PARENT, null, "oma", now, null).contains("eeee"));

        // Oma fragt, ob der Kalender hinaus darf. Nur Eltern können antworten.
        quiet(papa, oma, mama);
        long today = now / SleepMath.DAY;
        Thing ask = Asks.make(today, today + 30, "oma", now);
        oma.family.things.add(ask);
        oma.family.write();
        is("ohne Antwort nichts", !Asks.allows(oma.family.things, "oma", today, now));
        quiet(oma, papa, mama);
        Thing seen = Asks.last(papa.family.things, "oma");
        is("Anfrage kommt an", seen != null && Asks.current(seen, now) && Asks.last(mama.family.things, "oma") != null);
        Thing forged = Thing.read(Thing.json(Collections.singletonList(Asks.last(oma.family.things, "oma")))).get(0);
        Thing plain = Thing.read(Thing.json(Collections.singletonList(forged))).get(0);
        forged.state = Asks.YES;
        forged.value = now;
        for (int x1 : new int[] {Role.CARER, Role.VIEWER, Role.CHILD, Role.OWN}) is("selbst erlauben " + x1, !Role.may(x1, null, "oma", plain, forged) && !Role.may(x1, null, "oma", null, forged) && Role.may(x1, null, "oma", null, plain));
        is("Fremdes zurückziehen", !Role.may(Role.CARER, null, "opa", plain, null) && Role.may(Role.CARER, null, "oma", plain, null) && Role.may(Role.PARENT, null, "mama", plain, forged));
        // Eine veränderte App schickt das Ja gleich selbst.
        Thing own2 = Asks.last(oma.family.things, "oma");
        own2.state = Asks.YES;
        own2.value = now;
        oma.family.write();
        oma.sync();
        papa.sync();
        is("gefälschtes Ja zählt bei den Eltern nicht", Asks.last(papa.family.things, "oma").state == Asks.OPEN);
        seen = Asks.last(papa.family.things, "oma");
        seen.state = Asks.YES;
        seen.value = now;
        papa.family.write();
        quiet(papa, oma, mama);
        List<Thing> there = oma.family.things;
        is("erlaubt", Asks.allows(there, "oma", today, now) && Asks.allows(there, "oma", today + 30, now));
        is("nur der Zeitraum", !Asks.allows(there, "oma", today - 1, now) && !Asks.allows(there, "oma", today + 31, now));
        is("nur diese Person, nur einen Tag", !Asks.allows(there, "opa", today, now) && !Asks.allows(there, "", today, now) && !Asks.allows(there, "oma", today, now + Asks.VALID));

        // Eigene Sicherung: nur Privates, Einlesen ergänzt.
        Appointment mein = new Appointment(), unser = new Appointment();
        mein.id = "priv1";
        mein.title = "Nur meins";
        mein.at = now;
        mein.secret = true;
        unser.id = "fam1";
        unser.title = "Von allen";
        unser.at = now;
        oma.kid.appointments.add(mein);
        oma.kid.appointments.add(unser);
        oma.kid.write();
        Thing priv = new Thing();
        priv.kind = Thing.DATE;
        priv.id = "priv2";
        priv.title = "Auch meins";
        priv.at = now;
        priv.secret = true;
        oma.family.things.add(priv);
        oma.family.write();
        String save = Own.backup(oma.c);
        is("nur Eigenes gesichert", Own.is(save) && save.contains("Nur meins") && save.contains("Auch meins") && !save.contains("Von allen") && !save.contains("papa") && !Own.is(Children.full(papa.c)));
        oma.kid.appointments.clear();
        oma.kid.write();
        oma.family.things.remove(priv);
        oma.family.write();
        int was3 = oma.family.things.size();
        is("vorher zählen", Arrays.equals(Own.restore(oma.c, new JSONObject(save), true), new int[] {2, 0, 0}) && new Store(oma.c, 0).appointments.isEmpty());
        is("einlesen", Arrays.equals(Own.restore(oma.c, new JSONObject(save), false), new int[] {2, 0, 0}));
        oma.kid = new Store(oma.c, 0);
        oma.family = new Store(oma.c, oma.family.id);
        oma.family.me = "oma";
        is("ergänzt", oma.kid.appointments.size() == 1 && oma.kid.appointments.get(0).secret && oma.family.things.size() == was3 + 1);
        is("zweimal schadet nicht", Arrays.equals(Own.restore(oma.c, new JSONObject(save), false), new int[] {0, 2, 0}));
        String fake = save.replace("\"secret\": true", "\"secret\": false").replace("priv", "neu");
        is("Gemeinsames kommt so nicht herein", Own.restore(oma.c, new JSONObject(fake), false)[0] == 0);
        oma.kid.appointments.clear();
        oma.kid.write();

        // Ein drittes Elternteil kennt nur Mama. Papa traut ihm über ihr Zeugnis.
        oma = null;
        Phone opa = join(mama, "opa", Role.PARENT);
        opa.code = "";
        mama.sync();
        opa.sync();
        opa.note("von Opa");
        opa.sync();
        is("Opa unterschreibt selbst", new JSONObject(opa.last).getJSONObject("guard").getString("by").equals(opa.me().id));
        papa.sync();
        is("Papa traut Opa", papa.knows("von Opa"));
        quiet(papa, mama, opa);

        // Entfernen: Die Datei geht nicht mehr auf, und Fächer bekommen neue Schlüssel.
        Map<String, String> old = new TreeMap<>(papa.keys);
        String id = opa.me().id;
        papa.family.things.removeIf(t -> t.id.equals(id));
        papa.family.write();
        String stale = opa.last;
        papa.sync();
        is("Opa kommt nicht mehr hinein", opa.blocked());
        is("neue Schlüssel", !papa.keys.isEmpty() && papa.keys.values().stream().noneMatch(old::containsValue));
        file = Zwergenfile.seal("Zwergentakt-Familie", stale, Guard.locks(papa.family.things, now), 4);
        is("alter Stand von Opa zählt nicht", !Guard.read(stale).trusted(papa.family, null));
        papa.sync();
        quiet(papa, mama);
        is("Mama hat neue Schlüssel", mama.keys.equals(papa.keys));

        // Einladung läuft ab.
        Thing late = invite(papa, "tante", Role.VIEWER);
        papa.sync();
        Phone tante = new Phone("tante");
        tante.code = papa.invites.get(late.id);
        long at = now;
        now += Guard.INVITE + 1;
        papa.sync();
        is("abgelaufene Einladung", tante.blocked());
        now = at;
        papa.sync();
        is("vorher gilt sie", !tante.blocked());
        // Nur ansehen: nichts kommt durch.
        tante.note("von Tante");
        tante.sync();
        papa.sync();
        is("nur ansehen", !papa.knows("von Tante") && tante.knows("erste Notiz"));
        tante.code = "";
        quiet(papa, tante, mama);

        // Kleiner machen darf der Schutz die Datei nicht viel größer.
        for (int i = 0; i < 3000; i++) papa.kid.events.add(event(Event.DIAPER, now - i * 7_200_000L));
        papa.kid.write();
        long t = System.nanoTime();
        papa.sync();
        System.out.println("3000 Einträge: " + (System.nanoTime() - t) / 1_000_000 + " ms, " + file.length() / 1000 + " KB");
        quiet(papa, mama, tante);
        System.out.println("Fehler: " + bad);
    }
}
