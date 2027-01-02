package app.zwergentakt;

import java.util.*;

/** Betreuung nur mit QR-Codes: Übergabe, Rückgabe, fremde und alte Codes. */
public class Batons {
    static int bad;
    static final long NOW = 1_800_000_000_000L;

    static void is(String what, boolean ok) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static byte[] camera(char type, byte[] b) {
        Frames f = new Frames();
        for (String c : Frames.split(type, b)) f.add(c);
        is("Art " + type, f.type() == type);
        return Frames.unpack(Frames.pack(type, f.bytes()));
    }

    static boolean wrong(byte[][] mine, byte[] b) {
        try {
            Baton.read(mine, b);
            return false;
        } catch (Pact.Wrong e) {
            return true;
        }
    }

    static boolean same(Object a, Object b) throws Exception {
        if (a instanceof org.json.JSONObject && b instanceof org.json.JSONObject) {
            org.json.JSONObject x = (org.json.JSONObject) a, y = (org.json.JSONObject) b;
            if (x.length() != y.length()) return false;
            for (Iterator<String> i = x.keys(); i.hasNext(); ) {
                String k = i.next();
                if (!y.has(k) || !same(x.get(k), y.get(k))) return false;
            }
            return true;
        }
        if (a instanceof org.json.JSONArray && b instanceof org.json.JSONArray) {
            org.json.JSONArray x = (org.json.JSONArray) a, y = (org.json.JSONArray) b;
            if (x.length() != y.length()) return false;
            for (int i = 0; i < x.length(); i++) if (!same(x.get(i), y.get(i))) return false;
            return true;
        }
        if (a instanceof Number && b instanceof Number) return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        return a.getClass() == b.getClass() && a.equals(b);
    }

    /** Jeder Inhalt kommt genauso wieder heraus. */
    static void packed() throws Exception {
        String[] all = {"{}", "{\"a\":null,\"b\":[],\"c\":[[]],\"d\":[1],\"e\":\"\",\"f\":[{},{}],\"g\":[[],[]]}",
                "{\"l\":[{\"at\":1798575588376,\"id\":\"8053ee1c1ac6a2bb\",\"x\":true},{\"at\":-5,\"id\":\"053ee1c1ac6a2bb0\",\"y\":1.25,\"x\":false},{\"at\":9223372036854775807,\"id\":\"00000000000000ff\",\"x\":true}]}",
                "{\"l\":[{\"id\":\"8053ee1c1ac6a2b\"},{\"id\":\"0000000000000ff\"}],\"m\":[{\"id\":\"~0053ee\"},{\"id\":\"~abcdef\"}],\"n\":[{\"id\":\"~0053ee\"},{\"id\":\"abcdef\"}]}",
                "{\"s\":\"20758,20759,20761\",\"t\":\"0,1\",\"u\":\"01,2\",\"v\":\"1,\",\"w\":\",\",\"x\":\"-1,2\",\"y\":\"9999999999999999,1\",\"z\":\"3,2,1\"}",
                "{\"z\":[[60000,\"ä😀\\n\",1.5,null],[120000,\"ä😀\\n\",\"q\",false],[1,\"\",2,true]],\"n\":-9223372036854775808,\"deep\":{\"a\":[[[1,2],[3,4]],[[5,6],[7,8]]]}}"};
        for (String s : all) {
            org.json.JSONObject o = new org.json.JSONObject(s);
            is("gepackt " + s, same(o, Pack.read(Pack.write(o), 100_000)));
        }
        // Zufällige Tabellen mit Lücken.
        Random r = new Random(7);
        for (int n = 0; n < 300; n++) {
            org.json.JSONArray a = new org.json.JSONArray();
            for (int i = r.nextInt(30); i >= 0; i--) {
                org.json.JSONObject x = new org.json.JSONObject();
                if (r.nextInt(9) > 0) x.put("id", String.format("%016x", r.nextLong()));
                if (r.nextInt(3) > 0) x.put("at", r.nextLong() >> r.nextInt(60));
                if (r.nextInt(3) > 0) x.put("text", "w" + r.nextInt(5));
                if (r.nextInt(3) > 0) x.put("ok", r.nextBoolean());
                if (r.nextInt(3) > 0) x.put("value", r.nextBoolean() ? (Object) r.nextInt(9) : (Object) (r.nextInt(99) / 4.0));
                a.put(x);
            }
            org.json.JSONObject o = new org.json.JSONObject().put("t", a);
            byte[] b = Pack.write(o);
            is("Tabelle " + n, same(o, Pack.read(b, 1_000_000)));
            // Beschädigtes endet immer mit einer Meldung, nie mit einem Absturz.
            for (int k = 0; k < 20; k++) {
                byte[] c = b.clone();
                c[r.nextInt(c.length)] ^= 1 << r.nextInt(8);
                try {
                    Pack.read(r.nextBoolean() ? c : Arrays.copyOf(b, r.nextInt(b.length)), 1_000_000);
                } catch (org.json.JSONException e) {
                    // So soll es sein.
                }
            }
        }
        // Wenig, das riesig werden will.
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 200_000; i++) big.append("aaaaaaaaaa");
        boolean stopped = false;
        try {
            Pack.read(Pack.write(new org.json.JSONObject().put("a", big.toString())), 1_000_000);
        } catch (org.json.JSONException e) {
            stopped = true;
        }
        is("zu groß", stopped);
    }

    /** Kurze Kennungen, abgerundete Zeiten, nichts Altes, und zurück finden sie wieder zum Original. */
    static void small() throws Exception {
        long now = 1_798_575_588_376L, from = now - 7 * SleepMath.DAY;
        long day = now / SleepMath.DAY;
        String s = "{\"app\":\"Zwergentakt-Familie\",\"version\":1,\"sleeps\":[[" + now + ",0,0,\"8053ee1c1ac6a2bb\"," + now + ",\"Mama\",\"\"]],\"events\":[{\"id\":\"105d90465597f412\",\"type\":7,\"at\":" + (now - 5) + ",\"mod\":" + now + "},{\"id\":\"done-abc-20815\",\"type\":1,\"at\":" + (now - 9) + ",\"mod\":0},{\"id\":\"105d90ffffffffff\",\"type\":7,\"at\":" + (from + 1) + ",\"mod\":1}],"
                + "\"things\":[{\"kind\":\"potty\",\"id\":\"aaaaaa0000000001\",\"at\":" + (from - 1) + ",\"mod\":" + now + "},{\"kind\":\"potty\",\"id\":\"bbbbbb0000000001\",\"at\":" + from + ",\"mod\":" + now + "},{\"kind\":\"habit\",\"id\":\"cccccc0000000001\",\"at\":0,\"mod\":" + now + "},"
                + "{\"kind\":\"task\",\"id\":\"dddddd0000000001\",\"at\":" + (day - 30) + ",\"mod\":1},{\"kind\":\"task\",\"id\":\"dddddd0000000002\",\"at\":" + (day - 30) + ",\"count\":1,\"mod\":" + now + "},{\"kind\":\"meal\",\"id\":\"eeeeee0000000002\",\"at\":" + (day - 30) + ",\"mod\":1}],"
                + "\"appointments\":[],\"checkups\":[],\"stock\":[],\"gone\":{\"ffffff0000000001\":5,\"abcdef0000000001\":" + now + "}}";
        Set<String> ids = new HashSet<>(Arrays.asList("8053ee1c1ac6a2bb", "105d90465597f412", "105d90ffffffffff", "done-abc-20815", "aaaaaa0000000001", "bbbbbb0000000001", "cccccc0000000001", "dddddd0000000001", "dddddd0000000002", "eeeeee0000000002", "ffffff0000000001", "abcdef0000000001"));
        org.json.JSONObject o = new org.json.JSONObject(Baton.slim(s, ids, from));
        is("kurzer Schlaf", o.getJSONArray("sleeps").getJSONArray(0).getString(3).equals("~8053ee") && o.getJSONArray("sleeps").getJSONArray(0).getLong(4) == now / 60000 * 60000);
        String events = o.getJSONArray("events").toString(), things = o.getJSONArray("things").toString();
        is("mehrdeutig bleibt ganz", events.contains("105d90465597f412") && events.contains("105d90ffffffffff") && events.contains("done-abc-20815"));
        is("Neues und Offenes bleibt", o.getJSONArray("things").length() == 3 && things.contains("~bbbbbb") && things.contains("cccccc0000000001") && things.contains("dddddd0000000001"));
        is("nur Offenes bleibt", !things.contains("aaaaaa") && !things.contains("dddddd0000000002") && !things.contains("eeeeee"));
        is("Gelöschtes", o.getJSONObject("gone").length() == 1 && o.getJSONObject("gone").has("~abcdef"));
        org.json.JSONObject less = new org.json.JSONObject(Baton.slim(s, ids, from, now - 2 * SleepMath.DAY, true));
        is("gekürzt", less.getJSONArray("events").length() == 2 && less.getJSONArray("things").length() == 1 && less.getJSONArray("sleeps").length() == 1 && !less.toString().contains("habit"));
        String ill = s.replace("\"id\":\"105d90ffffffffff\",\"type\":7", "\"id\":\"105d90ffffffffff\",\"type\":" + Event.MEDICINE);
        is("Medikamente bleiben ganz", new org.json.JSONObject(Baton.slim(ill, ids, from, now - 2 * SleepMath.DAY, true)).getJSONArray("events").length() == 3);
        is("zu groß für einen", Frames.split('B', new byte[2044]).size() == 1 && Frames.split('B', new byte[2045]).size() > 1);
        String back = Baton.widen(o.toString(), ids);
        is("wieder ganz", !back.contains("~") && back.contains("8053ee1c1ac6a2bb") && back.contains("bbbbbb0000000001") && back.contains("abcdef0000000001"));
        is("Unbekanntes bleibt", Baton.widen(o.toString(), new HashSet<>()).contains("~8053ee"));
    }

    static byte[][] pair(Thing t) {
        List<byte[][]> l = Baton.pairs(t);
        return l.get(l.size() - 1);
    }

    /** Ein Code gilt eine Stunde und einmal, nach der Rückgabe ist der Schlüssel der Betreuung ein anderer. */
    static void once() throws Exception {
        byte[][] first = Curve.pair();
        Map<String, String> kids = new TreeMap<>(Collections.singletonMap("a1", "{\"a\":1}"));
        Thing t = Hand.make("Tanja", "Papa");
        Baton.start(t);
        Baton.connect(t, first[1]);
        Baton.begin(t);
        byte[] give = Baton.give(t, kids, NOW);
        Baton.Load l = Baton.read(first, give);
        is("gilt", l.fresh(NOW) && l.fresh(NOW + Baton.VALID) && l.fresh(NOW - Baton.SKEW));
        is("abgelaufen", !l.fresh(NOW + Baton.VALID + Baton.SKEW + 1) && !l.fresh(NOW - Baton.SKEW - 1));
        Thing lent = Hand.make(l.who, l.parents);
        lent.id = l.id;
        Baton.start(lent);
        Baton.connect(lent, l.from);
        Baton.turn(lent, l.turn);
        Baton.own(lent, first, true);
        byte[] back = Baton.back(lent, Baton.keys(lent), kids, NOW + 5);
        is("zweimal zeigen, derselbe nächste Schlüssel", Arrays.equals(Baton.read(t, back).next, Baton.read(t, Baton.back(lent, Baton.keys(lent), kids, NOW + 6)).next));
        Baton.Load r = Baton.read(t, back);
        is("erwartet", Baton.awaited(t, r) && Pact.valid(r.next));
        Baton.redeem(t, r);
        is("nur einmal", !Baton.awaited(t, Baton.read(t, back)));
        is("neuer Schlüssel", Arrays.equals(Baton.to(t), r.next) && !Arrays.equals(Baton.to(t), first[1]));
        Baton.forget(lent);
        is("alter Schlüssel weg", Baton.pairs(lent).size() == 1 && Arrays.equals(Baton.keys(lent)[1], r.next) && wrong(Baton.keys(lent), give));
        Baton.begin(t);
        byte[] two = Baton.give(t, kids, NOW + 9);
        is("nächste Übergabe", Baton.read(pair(lent), two).kids.equals(kids) && wrong(first, two));
        // Ohne Rückgabe neu übergeben: Die alte Rückgabe darf noch einmal kommen, danach nicht mehr.
        Baton.turn(lent, Baton.turn(t));
        byte[] late = Baton.back(lent, Baton.keys(lent), kids, NOW + 10);
        Baton.begin(t);
        Baton.Load x = Baton.read(t, late);
        is("verpasste Rückgabe", x != null && Baton.awaited(t, x) && !x.turn.equals(Baton.turn(t)));
        Baton.redeem(t, x);
        is("verpasste Rückgabe nur einmal", !Baton.awaited(t, Baton.read(t, late)));
        String open = Baton.open(lent.log);
        is("nächster Schlüssel nicht lesbar", !open.contains("npriv=") && !open.contains("npub="));
        // Was die Betreuung zurückgibt: nur ihre Bereiche, keine Zeit in der Zukunft.
        android.content.Context c = new android.content.Context(new android.content.SharedPreferences());
        Families.child(c, 0, "Mia");
        Store s = new Store(c, Homes.ids(c)[0]);
        Thing money = new Thing();
        money.kind = Thing.BUDGET;
        money.id = "geld";
        s.things.add(money);
        s.write();
        String in = "{\"sleeps\":[],\"events\":[{\"id\":\"e1\",\"type\":7,\"mod\":" + (NOW * 2) + "}],\"things\":[{\"id\":\"geld\",\"kind\":\"potty\",\"mod\":5},{\"id\":\"neu\",\"kind\":\"" + Thing.BUDGET + "\",\"mod\":5}],\"gone\":{\"geld\":" + NOW + ",\"e9\":" + NOW + "}}";
        org.json.JSONObject out = new org.json.JSONObject(s.guarded(in, Collections.singleton(Hand.DIARY), NOW));
        is("fremde Bereiche unberührt", out.getJSONArray("things").length() == 0 && !out.getJSONObject("gone").has("geld") && out.getJSONObject("gone").has("e9"));
        is("Zeit aus der Zukunft", out.getJSONArray("events").getJSONObject(0).getLong("mod") == NOW);
        is("nichts im Tagebuch", new org.json.JSONObject(s.guarded(in, Collections.singleton(Hand.DATES), NOW)).getJSONArray("events").length() == 0);
        is("Zukunft", Store.near(NOW + 10 * 86_400_000L, NOW) < NOW + 2 * 86_400_000L && Store.near(NOW - 5, NOW) == NOW - 5);
    }

    public static void main(String[] args) throws Exception {
        once();
        byte[][] tanja = Curve.pair(), other = Curve.pair();
        Pact.Seat seat = Pact.seat(camera(Baton.KEY, Pact.ask(tanja[1], "ab12", "")));
        is("Schlüssel ohne Namen", Arrays.equals(seat.pub, tanja[1]) && seat.name.isEmpty());
        Thing t = Hand.make("Tanja", "Papa");
        Hand.set(t, Arrays.asList("Mia", "Ben"), Hand.USUAL);
        is("mit Datei", !Baton.is(t) && Baton.read(t, new byte[300]) == null);
        Baton.start(t);
        is("noch nicht verbunden", Baton.is(t) && !Baton.ready(t));
        Baton.connect(t, seat.pub);
        Map<String, String> slots = new TreeMap<>();
        slots.put("a1", "f1|g1");
        slots.put("b2", "f2");
        Baton.slots(t, slots);
        Baton.turn(t, Baton.fresh());
        is("Plätze", Baton.slots(t).equals(slots) && Baton.ready(t));
        Map<String, String> kids = new TreeMap<>();
        kids.put("a1", "{\"Mia\":\"ä\"}");
        kids.put("b2", "{}");
        byte[] raw = camera(Baton.GIVE, Baton.give(t, kids, NOW));
        // Beim Ändern bleibt die Verbindung.
        Hand.set(t, Arrays.asList("Mia", "Ben"), Arrays.asList(Hand.DIARY));
        is("Zeilen bleiben", Baton.ready(t) && Baton.own(t) && Baton.slots(t).size() == 2 && Hand.areas(t).equals(Collections.singleton(Hand.DIARY)));
        Baton.Load l = Baton.read(tanja, raw);
        is("Übergabe", l.id.equals(t.id) && l.kids.equals(kids) && l.who.equals("Tanja") && l.parents.equals("Papa") && l.names.equals("Mia, Ben") && l.turn.equals(Baton.turn(t)) && Arrays.equals(l.from, Baton.keys(t)[1]));
        is("anderes Handy", wrong(other, raw));
        byte[] off = raw.clone();
        off[off.length - 3] ^= 1;
        is("verändert", wrong(tanja, off));

        Thing lent = Hand.make(l.who, l.parents);
        lent.id = l.id;
        Baton.start(lent);
        Baton.connect(lent, l.from);
        Baton.turn(lent, l.turn);
        is("Beginn fehlt", Baton.since(lent) == 0);
        Baton.since(lent, 1234567890123L);
        is("Beginn", Baton.since(lent) == 1234567890123L);
        byte[] back = camera(Baton.BACK, Baton.back(lent, tanja, kids, NOW));
        Baton.Load r = Baton.read(t, back);
        is("Rückgabe", r != null && r.kids.equals(kids) && r.turn.equals(Baton.turn(t)));
        is("Rückgabe von Fremden", Baton.read(t, Baton.back(lent, other, kids, NOW)) == null);
        is("Übergabe ist keine Rückgabe", Baton.read(t, raw) == null);
        Thing second = Hand.make("Oma", "Papa");
        is("andere Betreuung", Baton.read(second, back) == null);

        small();
        packed();

        // Der andere Elternteil liest die Rückgabe mit seiner Kopie aus der Familie.
        List<Thing> family = new ArrayList<>();
        Hand.mirror(t, family);
        is("anderer Elternteil", Baton.read(family.get(0), back) != null);
        Baton.turn(family.get(0), "ff");
        Hand.step(family.get(0), Hand.OFFERED);
        family.get(0).at = t.at + 5;
        Hand.mirror(t, family);
        is("Übergabe vom anderen Elternteil", t.state == Hand.OFFERED && Baton.turn(t).equals("ff") && !Baton.read(t, back).turn.equals(Baton.turn(t)));

        // Lesbare Kopie ohne Schlüssel, danach geht eine neue Übergabe wieder.
        String open = Baton.open(t.log);
        is("lesbare Kopie", !open.contains("priv=") && !open.contains("pub=") && open.contains("kids=Mia, Ben"));
        t.log = open;
        is("ohne Schlüssel", Baton.read(t, back) == null && !Baton.own(t));
        is("neues Paar", Baton.read(tanja, Baton.give(t, kids, NOW)).kids.size() == 2 && Baton.own(t));
        for (int i = 0; i < 25; i++) kids.put("x" + i, "{}");
        is("zu viele Kinder", wrong(tanja, Baton.give(t, kids, NOW)));

        // Drei Wochen mit vielen Einträgen passen noch.
        StringBuilder b = new StringBuilder("{");
        Random z = new Random(1);
        for (int i = 0; i < 900; i++) b.append(i == 0 ? "" : ",").append("\"").append(Long.toHexString(z.nextLong())).append("\":{\"at\":").append(1767000000000L + i * 60000L).append(",\"note\":\"Flasche\",\"mod\":").append(1767000000000L + z.nextInt(99999999)).append("}");
        kids = new TreeMap<>(Collections.singletonMap("a1", b.append("}").toString()));
        Frames.Strip many = Frames.split(Baton.BACK, Baton.back(lent, tanja, kids, NOW));
        System.out.println("900 Einträge: " + many.size() + " Codes");
        is("viele Einträge", many != null);
        // Ein einziger Code verbindet die Geräte, der Inhalt geht direkt hinüber.
        byte[] big = Baton.back(lent, tanja, kids, NOW);
        is("viel steckt nicht in einem Code", many.size() > 1 && Frames.split(Baton.BACK, new byte[1196]).size() == 1);
        try (Direct.Host host = new Direct.Host(Collections.singletonList(new byte[] {127, 0, 0, 1}))) {
            Near.Drop out = new Near.Drop(Baton.BACK, big);
            new Thread(() -> {
                try {
                    host.run(out);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
            List<String> code = Frames.split(Pact.NEAR, new Near(false, "AndroidShare_1234", "geheim12ü", true, host.code()).write());
            Frames f = new Frames();
            f.add(code.get(0));
            Near n = Near.read(f.bytes());
            is("ein Code", code.size() == 1 && n.sae && !n.talk && n.ssid.equals("AndroidShare_1234") && n.pass.equals("geheim12ü"));
            Near.Drop in = new Near.Drop();
            Direct.join(n.at, javax.net.SocketFactory.getDefault(), in);
            is("abgeholt", in.code().charAt(0) == Baton.BACK && Arrays.equals(Frames.unpack(in.code()), big));
        }
        is("ohne WLAN", Near.read(new Near(true, "", "", false, new byte[38]).write()).talk);
        for (byte[] x : new byte[][] {{}, {9, 0, 0}, {0, 40, 1}, {0, 1, 65, 2, 65, 66}, {0, 0, 70}}) try {
            Near.read(x);
            is("beschädigter Zugang", false);
        } catch (Pact.Wrong e) {
            // So soll es sein.
        }
        System.out.println("Fehler: " + bad);
    }
}
