package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;

/**
 * Eine Person in einer Familie, mit oder ohne eigenes Handy. Steht als Thing.PERSON in der Familie:
 * title = Name, state = Rolle, text = Kennung einer selbst angelegten Rolle, count = Stand, log = Einladungscode und in der zweiten Zeile das Handy.
 * Jede Person hat einen eigenen Code und damit ein eigenes Schloss an der gemeinsamen Datei.
 */
final class Person {
    /** Ohne Handy, eingeladen, dabei. */
    static final int ALONE = 0, INVITED = 1, JOINED = 2;
    /** So lange öffnet der frühere gemeinsame Code noch die Datei, falls ein Handy erst später aktualisiert wird. */
    private static final long KEEP = 60 * SleepMath.DAY;

    private Person() {}

    static List<Thing> all(List<Thing> things) {
        List<Thing> l = Life.of(things, Thing.PERSON);
        l.sort((x, y) -> x.state != y.state ? Integer.compare(x.state, y.state) : x.title.compareToIgnoreCase(y.title));
        return l;
    }

    static Thing make(String name, int role, String own) {
        Thing t = new Thing();
        t.kind = Thing.PERSON;
        t.id = "person-" + Circle.newSlot();
        t.title = name;
        t.state = role;
        t.text = own;
        t.at = System.currentTimeMillis();
        return t;
    }

    static String code(Thing t) {
        return part(t, 0);
    }

    static String phone(Thing t) {
        return part(t, 1);
    }

    private static String part(Thing t, int i) {
        String[] p = t.log.split("\n", -1);
        return i < p.length ? p[i] : "";
    }

    /** Neuer Code, der erste Tipp darauf gilt. */
    static void invite(Thing t) {
        t.log = Vault.newCode();
        t.count = INVITED;
    }

    /** Das Handy übernimmt den Platz und bekommt einen frischen Code. Mit dem aus der Einladung kommt danach niemand mehr herein. */
    static void join(Thing t, String phone) {
        t.log = Vault.newCode() + "\n" + phone;
        t.count = JOINED;
    }

    /** Gerät im Team einer Organisation ohne gemeinsame Datei: statt eines Codes hat es ein Schlüsselpaar, hier steht der öffentliche Teil. */
    static void pair(Thing t, String phone, byte[] pub) {
        t.log = "\n" + phone + "\n\n" + java.util.Base64.getEncoder().encodeToString(pub);
        t.count = JOINED;
    }

    /** Nur der öffentliche Schlüssel kommt dazu, Code und Handy bleiben. So wissen alle voneinander, bevor die Datei umgestellt wird. */
    static void tag(Thing t, byte[] pub) {
        t.log = code(t) + "\n" + phone(t) + "\n" + part(t, 2) + "\n" + java.util.Base64.getEncoder().encodeToString(pub);
    }

    /** Einladung mit eigenem Schlüsselpaar: Der geheime Teil liegt in box, und die öffnet nur der Code. Der Code selbst steht nicht hier. */
    static void ticket(Thing t, byte[] pub, byte[] box, long until) {
        t.log = "\n\n\n" + Vault.text(pub) + "\n" + Vault.text(box) + "\n" + until;
        t.count = INVITED;
    }

    static byte[] box(Thing t) {
        return Place.bytes(part(t, 4));
    }

    /** Bis wann die Einladung gilt, 0 = ohne Ende. */
    static long until(Thing t) {
        String s = part(t, 5);
        return s.matches("\\d{1,15}") ? Long.parseLong(s) : 0;
    }

    static byte[] pub(Thing t) {
        try {
            return java.util.Base64.getDecoder().decode(part(t, 3));
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    private static final String RENEW = "neu";

    /**
     * In der Datei stehen die Codes aller Personen. Wer entfernt wurde, könnte sie sich gemerkt haben. Deshalb holt sich danach jedes Handy
     * beim nächsten Abgleich einen neuen, siehe Sync.seat. Offene Einladungen gelten nicht mehr.
     */
    static void renew(List<Thing> things) {
        for (Thing t : things) {
            if (!t.kind.equals(Thing.PERSON)) continue;
            if (t.count == JOINED && code(t).isEmpty() && Pact.valid(pub(t))) continue;
            if (t.count == JOINED && !renews(t)) t.log = code(t) + "\n" + phone(t) + "\n" + RENEW;
            else if (t.count == INVITED && (!code(t).isEmpty() || !part(t, 4).isEmpty())) invite(t);
        }
    }

    static boolean renews(Thing t) {
        return part(t, 2).equals(RENEW);
    }

    static void alone(Thing t) {
        t.log = "";
        t.count = ALONE;
    }

    /** Ohne Code und Handy, für die Sicherung. */
    static Thing bare(Thing t) {
        Thing x = make(t.title, t.state, t.text);
        x.id = t.id;
        x.mod = t.mod;
        x.by = t.by;
        x.at = t.at;
        return x;
    }

    /** Der Platz dieses Handys, null = noch keiner. */
    static Thing mine(List<Thing> things, String phone) {
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && !phone.isEmpty() && phone(t).equals(phone)) return t;
        return null;
    }

    static Thing byCode(List<Thing> things, String code) {
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && !code.isEmpty() && (code(t).equals(code) || t.count == INVITED && !part(t, 4).isEmpty() && Vault.unbox(code, box(t)) != null)) return t;
        return null;
    }

    // ---------------------------------------------------------------- Früherer gemeinsamer Code

    /** Bis Version 4.1 hatten alle denselben Code, leer = Datei war lesbar. count = so viele Handys gab es damals. */
    static Thing key(String code, int phones) {
        Thing t = new Thing();
        t.kind = Thing.KEY;
        t.id = Thing.KEY;
        t.title = code;
        t.count = phones;
        t.at = System.currentTimeMillis();
        return t;
    }

    static Thing key(List<Thing> things) {
        for (Thing t : things) if (t.kind.equals(Thing.KEY)) return t;
        return null;
    }

    /** Der gemeinsame Code fällt weg, sobald alle einen eigenen haben. true, wenn sich etwas geändert hat. */
    static boolean retire(List<Thing> things, long now) {
        Thing k = key(things);
        if (k == null) return false;
        int joined = 0;
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && t.count == JOINED) joined++;
        if (joined < k.count && now - k.at < KEEP) return false;
        things.remove(k);
        return true;
    }

    /** Ein Schloss je Person mit Code, dazu das gemeinsame von früher. */
    static List<Vault.Lock> locks(List<Thing> things) {
        List<Vault.Lock> l = new ArrayList<>();
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && !code(t).isEmpty()) l.add(Vault.code(code(t)));
        Thing k = key(things);
        if (k != null) l.add(k.title.isEmpty() ? Vault.open() : Vault.code(k.title));
        return l;
    }
}
