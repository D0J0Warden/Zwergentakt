package app.zwergentakt;

import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.io.File;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.util.*;
import org.json.*;

/** Post von zu Hause. Mit „cloud“ und Adresse, Konto, Passwort gegen eine echte Nextcloud, mit „tor“ und Programm samt torrc-Zusatz über ein Tor-Netz. */
final class Posts {
    static int bad;

    static void check(String what, boolean ok) {
        if (!ok) {
            bad++;
            System.out.println("Fehler: " + what);
        }
    }

    static Thing admin(String id) {
        Thing t = Place.make(Thing.PERSON, id, id);
        t.state = Role.PARENT;
        t.count = Person.JOINED;
        return t;
    }

    static List<Thing> org() throws Exception {
        List<Thing> l = new ArrayList<>(Arrays.asList(admin("a"), admin("b")));
        l.add(Place.create("Kita Test", 0, 5));
        return l;
    }

    static Thing link(List<Thing> family, List<Thing> org) throws Exception {
        Thing o = Place.org(org);
        return Place.link(family, Pact.org(Pact.connect(Place.keys(o)[1], o.state, o.title, Post.way(o).length() > 0 ? Post.way(o).toString() : "")), 10);
    }

    static JSONObject gift(String child, String name, long at) {
        return Place.gift(child, name, 100, new ArrayList<>(), "", at);
    }

    static Thing sheet(List<Thing> org, String id, String to, long at) {
        Thing t = Place.make(Thing.SHEET, id, "Brief " + id);
        t.text = "Text";
        t.at = at;
        t.count = 1;
        Place.details(t, to, 0, 0);
        org.add(t);
        return t;
    }

    static final String ADDRESS = "a".repeat(56) + ".onion";

    public static void main(String[] args) throws Exception {
        T.load("de", "");
        if (args.length > 0 && args[0].equals("cloud")) cloud(args);
        else if (args.length > 0 && args[0].equals("matrix")) matrix(args);
        else if (args.length > 0) tor(args);
        else logic();
        System.out.println(bad == 0 ? "Fehler: 0" : "Fehler insgesamt: " + bad);
    }

    static void logic() throws Exception {
        long now = 1_800_000_000_000L;
        List<Thing> org = org(), fam = new ArrayList<>(), other = new ArrayList<>();
        Thing o = Place.org(org), link = link(fam, org);
        check("ohne Weg", !Post.on(Post.way(link)) && !Post.usable(link));
        // Fremde kommen ohne den ersten Besuch nicht hinein.
        Post.Served s = Post.serve(org, Post.pack(fam, link, List.of(Post.mail(gift("k", "Mia", now)))), true, now);
        Post.News n = Post.unpack(fam, link, s.reply, now);
        check("unbekannt", n.unknown && n.got.isEmpty() && s.wait && !s.changed() && Place.pupils(org).isEmpty());
        Place.receive(org, Pact.give(Place.other(link), Place.keys(link), gift("k", "Mia", now)), now);
        check("vor Ort", Place.pupils(org).size() == 1);
        // Danach geht alles, auch ein zweites Kind.
        Post.onion(o, ADDRESS, now);
        Thing d = sheet(org, "d1", "", now);
        JSONObject mail = Post.mail(gift("k2", "Tom", now + 1));
        s = Post.serve(org, Post.pack(fam, link, List.of(mail)), true, now + 2);
        n = Post.unpack(fam, link, s.reply, now + 2);
        check("angekommen", n.got.equals(List.of(mail.getString("id"))) && Place.pupils(org).size() == 2 && s.changed());
        check("Dokument", n.letters.size() == 1 && n.letters.get(0).title.equals("Brief d1") && Place.detail(n.letters.get(0), "who").equals("Mia, Tom"));
        check("Weg gelernt", Post.onion(Post.way(link)).equals(ADDRESS) && !Post.usable(link));
        Post.agree(link, true);
        check("zugestimmt", Post.usable(link));
        JSONObject yes = Post.mail(Place.answer("k", "Mia", "d1", Place.YES, "gern", now + 3)), no = Post.mail(Place.answer("k", "Mia", "weg", Place.YES, "", now + 3));
        s = Post.serve(org, Post.pack(fam, link, List.of(yes, no)), true, now + 4);
        n = Post.unpack(fam, link, s.reply, now + 4);
        check("Antwort", n.got.size() == 1 && n.refused.size() == 1 && Place.replies(org, d).size() == 1 && n.letters.isEmpty());
        s = Post.serve(org, Post.pack(fam, link, List.of(yes)), true, now + 5);
        check("doppelt", Post.unpack(fam, link, s.reply, now + 5).got.size() == 1 && Place.replies(org, d).size() == 1 && !s.changed());
        // Gelöscht bleibt gelöscht, bis sich etwas ändert.
        Thing letter = Place.letters(fam).get(0);
        Post.hide(link, letter);
        fam.remove(letter);
        n = Post.unpack(fam, link, Post.serve(org, Post.pack(fam, link, List.of()), true, now + 6).reply, now + 6);
        check("gelöscht", n.letters.isEmpty());
        d.at = now + 7;
        n = Post.unpack(fam, link, Post.serve(org, Post.pack(fam, link, List.of()), true, now + 8).reply, now + 8);
        check("geändert", n.letters.size() == 1);
        // Eine andere Familie sieht nur ihres.
        Thing l2 = link(other, org);
        Place.receive(org, Pact.give(Place.other(l2), Place.keys(l2), gift("x", "Ben", now)), now);
        String ben = "";
        for (Thing p : Place.pupils(org)) if (p.title.equals("Ben")) ben = p.id;
        sheet(org, "nurBen", "p:" + ben, now + 9);
        check("nicht für uns", Post.unpack(fam, link, Post.serve(org, Post.pack(fam, link, List.of()), true, now + 10).reply, now + 10).letters.isEmpty());
        byte[] reply = Post.serve(org, Post.pack(other, l2, List.of()), true, now + 10).reply;
        try {
            Post.unpack(fam, link, reply, now);
            check("fremde Antwort lesbar", false);
        } catch (Pact.Wrong e) {
            // richtig
        }
        check("für Ben", Post.unpack(other, l2, reply, now + 10).letters.size() == 2);
        // Ein gewöhnlicher QR-Code ist keine Post und umgekehrt.
        for (int i = 0; i < 2; i++) try {
            if (i == 0) Post.serve(org, Pact.give(Place.other(link), Place.keys(link), gift("k", "Mia", now)), true, now);
            else Place.receive(org, Post.pack(fam, link, List.of()), now);
            check("verwechselt " + i, false);
        } catch (Pact.Wrong e) {
            // richtig
        }
        // Abschalten kommt an, ein alter Zettel schaltet nicht wieder ein.
        JSONObject old = new JSONObject(Post.way(o).toString());
        Post.onion(o, "", now + 11);
        Post.unpack(fam, link, Post.serve(org, Post.pack(fam, link, List.of()), true, now + 12).reply, now + 12);
        Post.learn(link, old);
        check("abgeschaltet", !Post.on(Post.way(link)) && !Post.usable(link));
        // Viele Dokumente kommen in Stücken.
        for (int i = 0; i < 120; i++) sheet(org, "m" + i, "", now + 20 + i).text = "x".repeat(3900);
        int rounds = 0;
        do {
            n = Post.unpack(fam, link, Post.serve(org, Post.pack(fam, link, List.of()), true, now + 200).reply, now + 200);
        } while (n.more && ++rounds < 10);
        check("alle Stücke " + rounds, !n.more && Place.letters(fam).size() == 121);
        n = Post.unpack(new ArrayList<>(), link, Post.serve(org, Post.pack(new ArrayList<>(), link, List.of()), true, now + 200 + Post.KEEP).reply, now);
        check("alt", n.letters.isEmpty());
        stacks();
        wire();
        check("Adressen", Cloud.tidy(" Cloud.Kita.de/ ").equals("https://cloud.kita.de") && Cloud.tidy("https://kita.de/nextcloud/index.php/apps/files/?dir=/").equals("https://kita.de/nextcloud") && Cloud.tidy("http://kita.de").isEmpty() && Cloud.tidy("Kita").isEmpty() && Cloud.tidy("https://kita.de/index.php/login").equals("https://kita.de") && Cloud.tidy("a.de/x y").isEmpty());
    }

    static void stacks() throws Exception {
        long now = 1_800_000_000_000L;
        List<Thing> org = org();
        List<byte[][]> keys = new ArrayList<>();
        for (int i = 0; i < 900; i++) {
            byte[][] k = Curve.pair();
            keys.add(k);
            Place.receive(org, k[1], gift("k", "Kind " + i, now), now);
        }
        sheet(org, "alle", "", now);
        Map<String, Post.Stack> m = Post.stacks(org, now);
        int sum = 0;
        for (Post.Stack s : m.values()) sum += s.families.size();
        check("Stapel " + m.size() + " " + sum, m.size() == 8 && sum == 900);
        check("gleich", Post.stacks(org, now).keySet().equals(m.keySet()));
        for (int i = 0; i < 900; i += 300) {
            List<Thing> fam = new ArrayList<>();
            Thing link = link(fam, org);
            link.log = new JSONObject(link.log).put("priv", Place.text(keys.get(i)[0])).put("pub", Place.text(keys.get(i)[1])).toString();
            int mine = 0;
            for (String name : m.keySet()) if (Post.mine(name, link)) {
                mine++;
                byte[] b = Post.seal(org, m.get(name));
                check("Größe", b.length < 20_000);
                check("offen", Post.fetched(fam, link, b, now) != null && Post.fetched(fam, link, b, now) == null);
            }
            check("ein Stapel", mine == 1);
        }
        Place.find(org, "alle").at++;
        Set<String> next = Post.stacks(org, now).keySet();
        check("neu nach Änderung", Collections.disjoint(next, m.keySet()));
        check("Namen", !Post.mine("z1-0000000000000000-3-1", Place.org(org)) && !Post.stack("../x") && Post.letter(Post.letter()));
    }

    /** SOCKS und Pakete ohne Netz. */
    static void wire() throws Exception {
        check("Zeilen", Onion.progress("650 STATUS_CLIENT NOTICE BOOTSTRAP PROGRESS=75 TAG=x") == 75 && Onion.progress("250 OK") == -1 && Onion.known("650 HS_DESC UPLOADED abc"));
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        Onion.dial(new java.io.ByteArrayInputStream(new byte[] {5, 0, 5, 0, 0, 1, 0, 0, 0, 0, 0, 0}), out, ADDRESS);
        check("Anfrage", out.size() == 3 + 5 + 62 + 2);
        for (byte[] b : new byte[][] {{5, 0, 5, 4, 0, 1, 0, 0, 0, 0, 0, 0}, {5, 1}, {5}}) try {
            Onion.dial(new java.io.ByteArrayInputStream(b), out, ADDRESS);
            check("SOCKS", false);
        } catch (java.io.IOException e) {
            // richtig
        }
        try {
            Onion.read(new java.io.ByteArrayInputStream(new byte[] {127, 0, 0, 0, 1}));
            check("zu groß", false);
        } catch (java.io.IOException e) {
            // richtig
        }
    }

    static void cloud(String[] a) throws Exception {
        Http.local = true;
        long now = System.currentTimeMillis();
        Cloud own = Cloud.owner(a[1], a[2], a[3]);
        own.drop();
        String[] t = own.prepare();
        List<Thing> org = org(), fam = new ArrayList<>();
        Post.cloud(Place.org(org), a[1], t[0], t[1], now);
        Thing link = link(fam, org);
        check("Weg", Post.cloud(Post.way(link)));
        Place.receive(org, Pact.give(Place.other(link), Place.keys(link), gift("k", "Mia", now)), now);
        sheet(org, "d1", "", now);
        Cloud in = Cloud.shared(a[1], t[0]), out = Cloud.shared(a[1], t[1]);
        in.put("", Post.letter(), Post.pack(fam, link, List.of(Post.mail(Place.answer("k", "Mia", "d1", Place.YES, "", now)))));
        List<Cloud.Entry> l = own.list(Cloud.IN);
        check("Eingang " + l.size(), l.size() == 1 && Post.letter(l.get(0).name) && Math.abs(l.get(0).at - now) < 60_000 && l.get(0).size > 100);
        // Familien sehen im Eingang nichts und ändern im Ausgang nichts.
        for (int i = 0; i < 4; i++) try {
            if (i == 0) in.list("");
            if (i == 1) in.get("", l.get(0).name);
            if (i == 2) in.delete("", l.get(0).name);
            if (i == 3) out.put("", "z1-fremd", new byte[5]);
            check("erlaubt " + i, i == 0 && in.list("").isEmpty());
        } catch (Http.Failed e) {
            System.out.println("abgelehnt " + i + ": " + e.status);
        }
        Post.Served s = Post.serve(org, own.get(Cloud.IN, l.get(0).name), false, now);
        check("gelesen", s.changed() && s.reply == null && Place.replies(org, Place.find(org, "d1")).size() == 1);
        own.delete(Cloud.IN, l.get(0).name);
        check("leer", own.list(Cloud.IN).isEmpty());
        for (Map.Entry<String, Post.Stack> x : Post.stacks(org, now).entrySet()) own.put(Cloud.OUT, x.getKey(), Post.seal(org, x.getValue()));
        int n = 0;
        for (Cloud.Entry e : out.list("")) if (Post.mine(e.name, link) && Post.fetched(fam, link, out.get("", e.name), now) != null) n++;
        check("abgeholt " + n, n == 1);
        // Noch einmal einrichten gibt gültige Links, danach ist alles weg.
        check("nochmal", own.prepare().length == 2);
        own.drop();
        try {
            out.list("");
            check("Link lebt noch", false);
        } catch (Http.Failed e) {
            System.out.println("nach dem Löschen: " + e.status);
        }
        try {
            Cloud.owner(a[1], a[2], "falsch").prepare();
            check("falsches Passwort", false);
        } catch (Http.Failed e) {
            check("401 statt " + e.status, e.status == 401);
        }
    }

    /** args: matrix, Konto der Kita, Passwort, Konto der Familie, Passwort */
    static void matrix(String[] a) throws Exception {
        Http.local = true;
        long now = System.currentTimeMillis();
        Matrix kita = Matrix.login(a[1], a[2]), home = Matrix.login(a[3], a[4]);
        List<Thing> org = org(), fam = new ArrayList<>();
        Post.matrix(Place.org(org), kita.user, now);
        Thing link = link(fam, org);
        check("Weg", Post.matrix(Post.way(link)).equals(a[1]));
        Place.receive(org, Pact.give(Place.other(link), Place.keys(link), gift("k", "Mia", now)), now);
        sheet(org, "d1", "", now);
        String start = kita.sync("", 0).next, room = home.room(Post.matrix(Post.way(link)));
        home.send(room, Post.pack(fam, link, List.of(Post.mail(Place.answer("k", "Mia", "d1", Place.YES, "", now)))));
        // Eine gewöhnliche Einladung geht die App nichts an.
        Http.send("POST", home.url + "/_matrix/client/v3/createRoom", List.of("Authorization: Bearer " + home.token, "Content-Type: application/json"), ("{\"invite\":[\"" + kita.user + "\"]}").getBytes(), 100_000);
        Matrix.News n = kita.sync(start, 0);
        check("eingeladen " + n.invited, n.invited.equals(List.of(room)) && n.letters.isEmpty());
        kita.join(room);
        n = kita.sync(n.next, 0);
        check("Brief " + n.letters.size(), n.letters.size() == 1);
        Post.Served s = Post.serve(org, kita.open(n.letters.get(0)), true, now);
        kita.send(room, s.reply);
        kita.erase(n.letters.get(0));
        check("beantwortet", s.changed() && s.have.length() == 1 && Post.push(org, s.family, s.have, now) == null);
        // Ein neues Dokument kommt ohne neue Frage, auch ein großes.
        for (int i = 0; i < 40; i++) {
            StringBuilder b = new StringBuilder();
            while (b.length() < 3900) b.append(Pact.id(Vault.random(16)));
            sheet(org, "neu" + i, "", now + 1).text = b.toString();
        }
        byte[] push = Post.push(org, s.family, s.have, now + 2);
        check("groß " + push.length, push.length > 45_000);
        kita.send(room, push);
        Matrix.News m = home.sync("", 5000);
        check("Antworten " + m.letters.size(), m.letters.size() == 2);
        int got = 0;
        for (Matrix.Letter l : m.letters) {
            Post.News x = Post.unpack(fam, link, home.open(l), now + 2);
            got += x.got.size() * 100 + x.letters.size();
            home.erase(l);
        }
        check("angekommen " + got, got == 141);
        check("gelöscht", home.sync("", 0).letters.isEmpty() && kita.sync("", 0).letters.isEmpty());
        home.leave(room);
        home.logout();
        kita.logout();
        for (int i = 0; i < 2; i++) try {
            if (i == 0) home.sync("", 0);
            else Matrix.login(a[1], "falsch");
            check("abgemeldet " + i, false);
        } catch (Http.Failed e) {
            System.out.println("abgelehnt: " + e.status);
        }
    }

    /** args: tor, Programm für das Gerät der Kita, Programm für die Familie, Datei mit Einstellungen des Testnetzes, Arbeitsordner */
    static void tor(String[] a) throws Exception {
        long start = System.currentTimeMillis();
        File kita = new File(a[4], "k"), home = new File(a[4], "f");
        Process[] p = new Process[2];
        for (int i = 0; i < 2; i++) {
            File dir = i == 0 ? kita : home;
            for (String s : new String[] {"", "data", Onion.HOME}) {
                File f = new File(dir, s);
                f.mkdirs();
                Files.setPosixFilePermissions(f.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
            }
            Files.copy(new File(a[3]).toPath(), new File(dir, "torrc-defaults").toPath());
            List<String> l = Onion.settings(dir, i == 0);
            l.set(0, a[1 + i]);
            p[i] = new ProcessBuilder(l).redirectErrorStream(true).redirectOutput(new File(dir, "log")).start();
        }
        try {
            File name = new File(new File(kita, Onion.HOME), "hostname");
            while (!name.exists()) Thread.sleep(200);
            String address = Files.readString(name.toPath()).trim();
            check("Adresse", Onion.valid(address));
            long now = System.currentTimeMillis();
            List<Thing> org = org(), fam = new ArrayList<>();
            Post.onion(Place.org(org), address, now);
            Thing link = link(fam, org);
            Place.receive(org, Pact.give(Place.other(link), Place.keys(link), gift("k", "Mia", now)), now);
            sheet(org, "d1", "", now);
            new File(kita, Onion.DOOR).delete();
            ServerSocketChannel door = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
            door.bind(UnixDomainSocketAddress.of(new File(kita, Onion.DOOR).toPath()));
            Thread t = new Thread(() -> {
                while (true) try (SocketChannel c = door.accept()) {
                    Onion.write(Channels.newOutputStream(c), Post.serve(org, Onion.read(Channels.newInputStream(c)), true, System.currentTimeMillis()).reply);
                } catch (Exception e) {
                    System.out.println("Tür: " + e);
                    return;
                }
            });
            t.setDaemon(true);
            t.start();
            byte[] raw = Post.pack(fam, link, List.of(Post.mail(Place.answer("k", "Mia", "d1", Place.YES, "", now)))), reply = null;
            for (int i = 0; reply == null && System.currentTimeMillis() - start < 100_000; i++) try (SocketChannel c = SocketChannel.open(UnixDomainSocketAddress.of(new File(home, Onion.SOCKS).toPath()))) {
                Onion.dial(Channels.newInputStream(c), Channels.newOutputStream(c), address);
                Onion.write(Channels.newOutputStream(c), raw);
                reply = Onion.read(Channels.newInputStream(c));
            } catch (java.io.IOException e) {
                if (i % 10 == 0) System.out.println("noch nicht: " + e.getMessage());
                Thread.sleep(1000);
            }
            check("Antwort nach " + (System.currentTimeMillis() - start) + " ms", reply != null);
            if (reply == null) return;
            System.out.println("verbunden nach ms " + (System.currentTimeMillis() - start));
            Post.News n = Post.unpack(fam, link, reply, now);
            check("über Tor", n.got.size() == 1 && n.letters.size() == 1 && Place.replies(org, Place.find(org, "d1")).size() == 1);
        } finally {
            for (Process x : p) x.destroy();
        }
    }
}
