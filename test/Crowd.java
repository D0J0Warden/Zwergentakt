package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

import java.util.*;

/** Organisation mit sehr vielen Kindern: Aufteilen, verpasste Codes, nur Änderungen, Lücken, Zeiten. */
public class Crowd {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static long time = System.nanoTime();

    static void lap(String what) {
        long t = System.nanoTime();
        System.out.println(String.format(Locale.ROOT, "%6d ms  %s", (t - time) / 1_000_000, what));
        time = System.nanoTime();
    }

    /** Wie ein Handy vor dem Bildschirm, dem ein Teil der Codes entgeht. Wie viele gezeigt werden mussten. */
    static int film(Frames.Strip s, Frames f, double lost, int from, Random r) {
        for (int i = from; i < from + s.size() * 5 + 50; i++) {
            if (r.nextDouble() < lost) continue;
            f.add(s.at(i));
            if (f.have() == f.total()) return i - from + 1;
        }
        return -1;
    }

    static class Phone {
        final Context c = new Context(new SharedPreferences());
        final Store s;
        final byte[][] keys;
        final String id;
        Known k = new Known();

        Phone(String name, Store from) throws Exception {
            Sync.names.put(c, name);
            s = new Store(c, Homes.addOrg(c, ""));
            keys = Sync.device(c);
            Thing p = Person.make(name, Role.PARENT, "");
            Person.pair(p, name, keys[1]);
            id = p.id = "person-" + name;
            if (from != null) from.things.add(p);
            else s.things.add(p);
        }

        Frames.Strip tell(Phone only) throws Exception {
            Frames.Strip t = Place.team(s, k, id, only == null ? "" : only.id);
            k = Known.read(k.text());
            return t;
        }

        int hear(Frames.Strip t) throws Exception {
            Frames f = new Frames();
            for (int i = t.size() - 1; i >= 0; i--) f.add(t.get(i));
            int n = Place.hear(s, k, Pact.hear(keys, f.bytes()));
            k = Known.read(k.text());
            return n;
        }

        boolean even(Phone o) {
            return s.sum().equals(o.s.sum());
        }
    }

    /** Ein Gerät am Draht, wie PlacePage.Talk. */
    static class Line implements Direct.Talk {
        final Phone me, other;
        boolean done;

        Line(Phone me, Phone other) {
            this.me = me;
            this.other = other;
        }

        @Override
        public byte[] tell() throws Exception {
            return done && other.id.startsWith("person-d") ? new byte[0] : Place.stand(me.s, me.k, me.id, other.id);
        }

        @Override
        public void hear(byte[] raw) throws Exception {
            Place.hear(me.s, me.k, Pact.hear(me.keys, raw));
            done = me.k.owes(other.id) == 0 && !me.k.lacks(other.id);
        }
    }

    static Thing kid(Random r, int i, List<Thing> groups) {
        byte[] pub = new byte[64];
        r.nextBytes(pub);
        String[] names = {"Mia", "Emil", "Lina", "Ben", "Ella", "Noah", "Ida", "Paul"};
        Thing p = Place.make(Thing.PUPIL, "pupil-" + String.format("%016x", r.nextLong()), names[r.nextInt(8)] + " " + (char) ('A' + r.nextInt(26)) + Integer.toString(r.nextInt(40000), 36));
        org.json.JSONArray facts = new org.json.JSONArray();
        String[][] f = {{"Wer abholen darf", "Oma " + names[r.nextInt(8)] + ", 0151 " + (1000000 + r.nextInt(8999999))}, {"Notfallkontakt", "Papa, 0170 " + (1000000 + r.nextInt(8999999))}, {"Allergien", r.nextInt(5) == 0 ? "Nüsse, Milch" : "keine"}, {"Darf fotografiert werden", r.nextBoolean() ? "Ja" : "Nein"}};
        try {
            for (String[] x : f) facts.put(new JSONObject().put("n", x[0]).put("t", x[1]).put("h", 0));
            p.log = new JSONObject().put("pub", Place.text(pub)).put("facts", facts).put("born", 18000 + r.nextInt(3000)).toString();
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
        p.at = 1_790_000_000_000L + r.nextInt(1_000_000_000);
        p.text = groups.get(i % groups.size()).id;
        return p;
    }

    public static void main(String[] a) throws Exception {
        Random r = new Random(5);
        // Aufteilen: jede Länge, jeder Verlust, Einstieg mittendrin.
        for (int n : new int[] {0, 1, 3, 4, 411, 412, 413, 1000, 9984, 9985, 60_000}) {
            byte[] b = new byte[n];
            r.nextBytes(b);
            Frames.Strip s = Frames.split('T', b);
            for (double lost : new double[] {0, .1, .5}) for (int from : new int[] {0, s.size() / 2, s.size() * 3 + 7}) {
                Frames f = new Frames();
                int shown = film(s, f, lost, from, r);
                check(shown > 0 && Arrays.equals(f.bytes(), b), "Aufteilen " + n + " " + lost + " " + from);
            }
            if (s.big()) {
                Frames f = new Frames();
                film(s, f, 0.9, 0, r);
                Frames.Strip c = s.coarse();
                check(!c.big() && film(c, f, 0, 0, r) > 0 && Arrays.equals(f.bytes(), b), "gröbere Codes nach den feinen");
            }
        }
        byte[] b = new byte[5000];
        Frames f = new Frames();
        film(Frames.split('T', b), f, 0, 0, r);
        String one = Frames.split('T', b).get(0);
        check(!f.add(one) && !f.add("ZT1T:ABCDEF:1:0:00.") && !f.add("ZT1T:ABCDEF:1:99999:00.") && !f.add("ZT1T:ABCDEF:x:5:00."), "Doppeltes und Unsinn");
        check(Codes.screen(Frames.split('T', new byte[2_000_000]).at(999_999)).getWidth() <= 109, "große Codes bleiben lesbar");

        // Ein großer Code, wie ihn die Kamera bei 1280 x 720 sieht: gut fünf Bildpunkte je Feld, leicht unscharf und mit Rauschen.
        Codes eye = new Codes(true);
        int seen = 0;
        byte[] big = new byte[200_000];
        r.nextBytes(big);
        Frames.Strip film = Frames.split('T', big);
        for (int i = 0; i < 12; i++) {
            com.google.zxing.common.BitMatrix q = Codes.screen(film.at(i * 9));
            float[] f1 = new float[1280 * 720], k1 = new float[9];
            for (int y = 0; y < 720; y++) for (int x = 0; x < 1280; x++) {
                int u = (int) Math.floor((x - 350 + y * .02) / 5.4), v = (int) Math.floor((y - 70 - x * .02) / 5.4);
                f1[y * 1280 + x] = u >= 0 && v >= 0 && u < q.getWidth() && v < q.getHeight() && q.get(u, v) ? 30 : 220;
            }
            float all = 0;
            for (int j = 0; j < 9; j++) all += k1[j] = (float) Math.exp(-(j - 4) * (j - 4) / 2.0);
            for (int step : new int[] {1, 1280}) {
                float[] to = new float[f1.length];
                for (int at = 4 * step; at < f1.length - 4 * step; at++) {
                    for (int j = 0; j < 9; j++) to[at] += k1[j] * f1[at + (j - 4) * step];
                    to[at] /= all;
                }
                f1 = to;
            }
            int[] px = new int[f1.length];
            for (int at = 0; at < px.length; at++) px[at] = Math.max(0, Math.min(255, (int) f1[at] + r.nextInt(11) - 5)) * 0x10101;
            if (film.at(i * 9).equals(eye.read(px, 1280, 720))) seen++;
        }
        check(seen >= 11, "große Codes gelesen: " + seen + " von 12");
        lap("große Codes im simulierten Kamerabild gelesen: " + seen + " von 12, zusammen mit Zeichnen");

        int many = 9999;
        Phone k = new Phone("a1", null);
        k.s.things.add(Place.create("Große Schule", 1, 1));
        Phone m = new Phone("b2", k.s), t = new Phone("c3", k.s);
        List<Thing> groups = new ArrayList<>();
        for (int i = 0; i < 400; i++) groups.add(Place.group(k.s.things, "", "Klasse " + i, "🐝", Collections.emptyList()));
        for (int i = 0; i < many; i++) k.s.things.add(kid(r, i, groups));
        for (Thing x : k.s.things) x.by = "Frau Sommer";
        time = System.nanoTime();
        k.s.write();
        lap(many + " Kinder speichern, " + k.s.share().length() / 1000 + " kB");
        new Store(k.c, k.s.id);
        lap("laden");
        Map<String, List<Thing>> by = Place.sorted(k.s.things);
        lap("in " + by.size() + " Gruppen sortieren");
        Frames.Strip all = k.tell(m);
        lap("ganzer Stand in Codes: " + all.size());
        System.out.println("           bei 4 Codes je Sekunde etwa " + Math.round(all.size() / 4f / 60 * 10) / 10f + " Minuten");
        f = new Frames();
        int shown = film(all, f, 0.2, 0, r);
        lap("gelesen mit 20 % Verlust nach " + shown + " gezeigten Codes");
        byte[] raw = f.bytes();
        lap("zusammengesetzt, " + raw.length / 1000 + " kB");
        check(shown < all.size() * 1.4, "verpasste Codes kosten wenig");
        check(Place.hear(m.s, m.k, Pact.hear(m.keys, raw)) == k.s.things.size() && m.even(k), "neues Gerät hat alles");
        lap("eingefügt");
        Frames.Strip back = m.tell(null);
        check(back.size() == 1 && k.hear(back) == 0 && k.k.owes(m.id) == 0, "Bestätigung in einem Code, waren " + back.size());
        time = System.nanoTime();

        // Ein Tag: 20 Kinder geändert, 1 gelöscht, 1 Ausflug an alle, 300 Zustimmungen.
        List<Thing> kids = Place.pupils(k.s.things);
        for (int i = 0; i < 20; i++) kids.get(i * 37).log = kids.get(i * 37).log.replace("Papa", "Mama, neu");
        Place.remove(k.s.things, kids.get(5000));
        Thing trip = Place.make(Thing.SHEET, "sheet-1", "Ausflug in den Zoo");
        trip.count = 1;
        trip.log = "{}";
        trip.text = "Wir fahren am Freitag mit dem Bus. Bitte gebt eine Brotdose und eine Regenjacke mit.";
        k.s.things.add(trip);
        for (int i = 0; i < 300; i++) {
            Thing x = Place.make(Thing.REPLY, "reply-" + String.format("%016x", r.nextLong()), kids.get(i).id);
            x.log = trip.id;
            x.state = Place.YES;
            x.at = 1_800_000_000_000L + i;
            k.s.things.add(x);
        }
        k.s.write();
        Frames.Strip day = k.tell(null);
        lap("Änderungen eines Tages in Codes: " + day.size());
        check(day.size() < 40 && m.hear(day) > 300 && m.even(k) && m.k.owes(k.id) == 0, "nur die Änderungen");

        // Beide ändern gleichzeitig, das dritte Gerät kommt über das zweite dazu.
        Place.find(k.s.things, trip.id).title = "Ausflug verschoben";
        k.s.write();
        Thread.sleep(5);
        Place.find(m.s.things, kids.get(7).id).title = "Umbenannt";
        m.s.write();
        k.hear(m.tell(null));
        check(k.k.owes(m.id) == 1, "der eigene Rest bleibt offen, " + k.k.owes(m.id));
        m.hear(k.tell(null));
        check(m.even(k) && m.k.owes(k.id) == 0 && !m.k.lacks(k.id), "beide gleich");
        t.hear(m.tell(t));
        check(t.even(k) && t.k.owes(m.id) == 0, "drittes Gerät über das zweite");
        check(k.hear(t.tell(null)) == 0 && k.k.owes(t.id) == 0, "das erste erfährt, dass das dritte alles hat");

        // Lücke: Das dritte Gerät verpasst einen Stand und bekommt den nächsten.
        Place.find(k.s.things, kids.get(1).id).title = "Eins";
        k.s.write();
        m.hear(k.tell(m));
        k.hear(m.tell(k));
        Place.find(k.s.things, kids.get(2).id).title = "Zwei";
        k.s.write();
        k.k.forget(t.id);
        t.hear(k.tell(null));
        check(t.k.lacks(k.id) && !t.even(k), "Lücke erkannt");
        k.hear(t.tell(k));
        check(k.k.owes(t.id) == 2, "der Rest ist bekannt, " + k.k.owes(t.id));
        t.hear(k.tell(t));
        check(t.even(k) && !t.k.lacks(k.id), "Lücke geschlossen");

        // Gelöschtes bleibt gelöscht, auch auf Umwegen.
        t.s.things.removeIf(x -> x.id.equals(kids.get(2).id));
        t.s.write();
        k.hear(t.tell(null));
        m.hear(k.tell(null));
        check(m.even(t) && Place.find(m.s.things, kids.get(2).id) == null, "Löschen wandert weiter");

        // Ein Gerät spielt einen alten Stand ein: Es zählt neu und bekommt trotzdem alles.
        String old = m.s.share();
        Place.find(k.s.things, kids.get(3).id).title = "Drei";
        k.s.write();
        m.hear(k.tell(null));
        Phone n = new Phone("b2", null);
        n.s.things.clear();
        n.s.merge(old);
        n.k = m.k;
        Known.read(n.k.text());
        Frames.Strip x = Place.team(n.s, n.k, m.id, "");
        k.hear(x);
        Frames.Strip y = Place.team(k.s, k.k, k.id, m.id);
        Frames g = new Frames();
        for (String c : y) g.add(c);
        Place.hear(n.s, n.k, Pact.hear(m.keys, g.bytes()));
        check(n.even(k) && Place.find(n.s.things, kids.get(3).id).title.equals("Drei"), "alter Stand holt auf");
        time = System.nanoTime();
        int[] size = {Place.among(kids, trip).size()};
        lap("Empfänger eines Dokuments: " + size[0]);

        // Direkt im selben WLAN: ein neues Gerät mit allem, falscher Schlüssel vorher, danach beide gleich.
        List<byte[]> own = Collections.singletonList(new byte[] {127, 0, 0, 1});
        Phone w = new Phone("d4", k.s);
        k.s.write();
        time = System.nanoTime();
        try (Direct.Host host = new Direct.Host(own)) {
            Exception[] bad = new Exception[1];
            Thread th = new Thread(() -> {
                try {
                    host.run(new Line(k, w));
                } catch (Exception e) {
                    bad[0] = e;
                }
            });
            th.start();
            byte[] wrong = host.code().clone();
            wrong[0]++;
            try {
                Direct.join(wrong, javax.net.SocketFactory.getDefault(), new Line(w, k));
                check(false, "falscher Schlüssel bekommt nichts");
            } catch (java.io.IOException e) {
                check(w.s.things.size() < 5, "nichts übertragen");
            }
            check(Direct.reach(host.code(), javax.net.SocketFactory.getDefault()) && !Direct.reach(Pact.join(new byte[33], new byte[] {1, 127, 0, 0, 1}), javax.net.SocketFactory.getDefault()), "vorher nachsehen, ob es geht");
            Direct.join(host.code(), javax.net.SocketFactory.getDefault(), new Line(w, k));
            th.join();
            check(bad[0] == null && w.even(k) && k.k.owes(w.id) == 0 && !w.k.lacks(k.id), "direkt: beide gleich, " + bad[0]);
        }
        lap("neues Gerät direkt im Netz");
        try {
            Direct.join(Pact.join(new byte[34], new byte[] {(byte) 192, 0, 2, 1}), javax.net.SocketFactory.getDefault(), new Line(w, k));
            check(false, "nie ins Internet");
        } catch (Pact.Wrong e) {
            // Richtig so.
        }
        System.out.println("Fehler: " + bad);
        if (bad > 0) System.exit(1);
    }
}
