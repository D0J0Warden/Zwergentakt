package app.zwergentakt;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Gleicht mit einer Datei ab, die sich mehrere Eltern teilen, etwa in Google Drive. Ohne eigenen Server.
 * Eine Datei gehört zu einer Familie mit ihren Kindern, siehe Homes und Circle. Jedes Handy behält alle Daten. Überschreiben sich zwei Handys, gleicht der nächste Lauf das aus.
 */
final class Sync {
    private static final int FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static final long EVERY = 60_000;
    /** So oft im Hintergrund und bei offener App im Mobilfunk. */
    static final long OFTEN = 5 * EVERY;
    /** Spätestens dann wird im Mobilfunk auch ohne Anzeichen für Neues gelesen. */
    private static final long BACKGROUND = 28 * EVERY;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Die sichtbare Oberfläche, damit sie mit demselben Stand weiterarbeitet. */
    interface Host {
        /** null, solange gerade ein Dialog offen ist. */
        Store store();

        void synced(boolean changed);
    }

    private static final String OFFLINE = "Die gemeinsame Datei ist gerade nicht erreichbar.";
    /** Google Drive reicht ohne Internet eine alte Kopie herein und nimmt auch Geschriebenes an. Das ist kein Abgleich. */
    private static final String NO_NET = "Kein Internet. Deine Einträge bleiben auf diesem Handy und gehen raus, sobald es wieder da ist.";
    /** Ab dieser Version gibt es Familien mit eigenen Codes je Person. */
    private static final int HOMES = 48;
    private static boolean running, again;
    /** wish: Jemand hat selbst abgeglichen und will wissen, ob es ankommt. own: In diesem Lauf geht Eigenes raus. */
    private static boolean wish, own, waits, confirmed;
    /** Ob seit dem letzten Wunsch Einträge von anderen dazukamen. */
    private static boolean fetched;
    /** So lange darf die Speicher-App nach einem Wunsch brauchen, um die neue Fassung der Datei zu holen. */
    private static final long PATIENCE = 4_000;
    private static long patient;
    private static long lastRun, eager, hurried;
    private static int lastRevision = -1;

    private Sync() {}

    /** Ablage einer Familie zu ihrer gemeinsamen Datei. */
    private static SharedPreferences prefs(Context c, int home) {
        return c.getSharedPreferences(Children.file("family", home), Context.MODE_PRIVATE);
    }

    /** id ist eine Familie oder ein Kind. Beim Kind zählen alle Familien, die eine gemeinsame Datei haben. */
    private static List<Integer> homes(Context c, int id) {
        List<Integer> l = new ArrayList<>();
        if (Homes.is(id)) l.add(id);
        else l.addAll(Homes.all(c, id));
        l.removeIf(f -> file(c, f).isEmpty());
        return l;
    }

    /** Eigener Code dieses Handys in der Familie, leer ohne gemeinsame Datei. */
    static String code(Context c, int home) {
        return prefs(c, home).getString("code", "");
    }

    static void code(Context c, int home, String code) {
        Keys.remember(c, code);
        prefs(c, home).edit().putString("code", code).remove("locked").putString("problem", "").apply();
        lastRevision = -1;
    }

    /** Die Datei ist verschlüsselt und der passende Code fehlt. */
    static boolean locked(Context c, int home) {
        return prefs(c, home).getBoolean("locked", false);
    }

    /** Die erste Familie, deren Code fehlt, sonst -1. */
    static int locked(Context c) {
        for (int f : active(c)) if (!Homes.care(c, f) && !Homes.org(c, f) && locked(c, f)) return f;
        return -1;
    }

    static boolean active(Context c, int id) {
        return !homes(c, id).isEmpty();
    }

    /** Alle Familien, Betreuungen und die Organisation mit gemeinsamer Datei. Betreuungen kommen zuerst dran, weil ihr Stand auch in der Familie steht. */
    static List<Integer> active(Context c) {
        List<Integer> l = Homes.cares(c);
        for (int f : Homes.ids(c)) l.add(f);
        if (Homes.org(c) >= 0) l.add(Homes.org(c));
        l.removeIf(f -> file(c, f).isEmpty());
        return l;
    }

    static boolean any(Context c) {
        return !active(c).isEmpty();
    }

    static String file(Context c, int home) {
        return prefs(c, home).getString("file", "");
    }

    /** Name der Datei zum Wiederfinden in Google Drive. */
    static String fileName(Context c, int home) {
        try (android.database.Cursor q = c.getContentResolver().query(Uri.parse(file(c, home)), new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0);
        } catch (RuntimeException e) {
            // Gerade nicht erreichbar.
        }
        return "Zwergentakt " + Homes.name(c, home) + (modern(c, home) ? Zwergenfile.END : ".json");
    }

    /** Die Familie zu einer Datei, sonst -1. */
    static int home(Context c, String file) {
        for (int f : Homes.every(c)) if (file(c, f).equals(file)) return f;
        return -1;
    }

    /** Ob noch ein Handy mit einer Version vor 5.0 dabei ist. */
    static boolean older(Context c, int home) {
        return phones(c, home).older(self(c), HOMES);
    }

    /** Kennung und Name der anderen Handys. */
    static java.util.Map<String, String> names(Context c, int home) {
        return phones(c, home).names(self(c));
    }

    /** Die Familie, deren Rolle bei diesem Kind gilt, -1 = nicht geteilt. */
    private static int strongest(Context c, int id) {
        int best = -1;
        List<Integer> all = homes(c, id);
        for (int f : Homes.is(id) ? java.util.Collections.singletonList(id) : Homes.all(c, id)) if (!all.contains(f) && prefs(c, f).getBoolean("lent", false)) all.add(f);
        // Gehört das Kind hier zur Familie, gilt deren Rolle. Was eine Betreuung zusätzlich erlaubt, steht in both.
        if (all.stream().anyMatch(f -> !Homes.care(c, f))) all.removeIf(f -> Homes.care(c, f));
        for (int f : all) if (best < 0 || Role.rank(prefs(c, f).getInt("role", Role.PARENT)) < Role.rank(prefs(c, best).getInt("role", Role.PARENT))) best = f;
        return best;
    }

    /** Rechte einer Person, die zur Familie gehört und dasselbe Kind gerade auch betreut: je Kategorie die höhere Stufe. null = die Rolle aus der Familie genügt. */
    private static Rights both(Context c, int id) {
        if (Homes.is(id)) return null;
        int f = strongest(c, id);
        if (f < 0 || Homes.care(c, f)) return null;
        Rights family = Role.allowed(prefs(c, f).getInt("role", Role.PARENT), Rights.read(prefs(c, f).getString("rights", "")));
        if (family == null) return null;
        List<Rights> cares = new ArrayList<>();
        for (int h : Homes.all(c, id)) if (Homes.care(c, h) && prefs(c, h).getInt("role", Role.PARENT) == Role.OWN) cares.add(Rights.read(prefs(c, h).getString("rights", "")));
        return family.with(cares);
    }

    // ---------------------------------------------------------------- Betreuung ohne gemeinsame Datei

    /** Hier wird betreut, übergeben per QR-Code. Die Rechte legen die Eltern fest, siehe Baton. */
    static void lent(Context c, int home, java.util.Set<String> areas) {
        prefs(c, home).edit().putBoolean("lent", true).putInt("role", Role.OWN).putString("rights", Hand.rights(areas).text()).putString("roleName", T.t("Betreuung")).apply();
    }

    static boolean lent(Context c, int home) {
        return Homes.is(home) && prefs(c, home).getBoolean("lent", false);
    }

    // ---------------------------------------------------------------- Team ohne gemeinsame Datei

    /** Die Organisation gleicht sich nur über QR-Codes ab, siehe PlacePage. */
    static boolean paired(Context c, int home) {
        return Homes.is(home) && prefs(c, home).getBoolean("paired", false);
    }

    /** Nach jedem Abgleich per QR-Code: Rolle übernehmen und den Zeitpunkt merken. */
    static void paired(Context c, Store s) {
        Thing me = Person.mine(s.things, self(c));
        prefs(c, s.id).edit().putBoolean("paired", true).putInt("role", me == null ? Role.VIEWER : me.state).putLong("last", System.currentTimeMillis()).apply();
        Store.revision++;
    }

    /** Alles, was hier bis jetzt geändert wurde, ist gezeigt oder beim anderen Gerät schon da. */
    static void told(Context c, int home) {
        prefs(c, home).edit().putLong("told", System.currentTimeMillis()).apply();
    }

    static long told(Context c, Store s) {
        return prefs(c, s.id).getLong("told", 0);
    }

    private static String known(int home) {
        return "known" + home;
    }

    /** Was die Geräte im Team schon haben. */
    static Known known(Context c, int home) {
        return Known.read(c.getSharedPreferences(known(home), Context.MODE_PRIVATE).getString("known", ""));
    }

    static void known(Context c, int home, Known k) {
        c.getSharedPreferences(known(home), Context.MODE_PRIVATE).edit().putString("known", k.text()).apply();
    }

    static long last(Context c, int home) {
        return prefs(c, home).getLong("last", 0);
    }

    /** Schlüsselpaar dieses Geräts für das Team. Der geheime Teil verlässt es nie. */
    static byte[][] device(Context c) throws java.security.GeneralSecurityException {
        return device(c, "team");
    }

    /** Eigenes Paar für die Betreuung fremder Kinder, siehe Baton. */
    static byte[][] sitter(Context c) throws java.security.GeneralSecurityException {
        return device(c, "sitter");
    }

    /** Das gezeigte Paar und für einen Tag das davor, falls zwei Familien denselben Code gescannt haben. */
    static java.util.List<byte[][]> sitters(Context c) throws java.security.GeneralSecurityException {
        java.util.List<byte[][]> l = new ArrayList<>();
        l.add(sitter(c));
        SharedPreferences p = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        if (p.contains("sitterOldPriv")) {
            if (System.currentTimeMillis() < p.getLong("sitterOldUntil", 0)) l.add(device(c, "sitterOld"));
            else p.edit().remove("sitterOldPriv").remove("sitterOldPub").remove("sitterOldUntil").apply();
        }
        return l;
    }

    /** Dieses Paar gehört jetzt einer Familie, die nächste bekommt ein neues. */
    static void sitterUsed(Context c, byte[] pub) {
        SharedPreferences p = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        if (!p.getString("sitterPub", "").equals(java.util.Base64.getEncoder().encodeToString(pub))) return;
        p.edit().putString("sitterOldPriv", p.getString("sitterPriv", "")).putString("sitterOldPub", p.getString("sitterPub", "")).putLong("sitterOldUntil", System.currentTimeMillis() + SleepMath.DAY)
                .remove("sitterPriv").remove("sitterPub").apply();
    }

    private static byte[][] device(Context c, String use) throws java.security.GeneralSecurityException {
        SharedPreferences p = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        java.util.Base64.Decoder d = java.util.Base64.getDecoder();
        if (p.contains(use + "Priv")) return new byte[][] {d.decode(p.getString(use + "Priv", "")), d.decode(p.getString(use + "Pub", ""))};
        byte[][] k = Curve.pair();
        java.util.Base64.Encoder e = java.util.Base64.getEncoder();
        p.edit().putString(use + "Priv", e.encodeToString(k[0])).putString(use + "Pub", e.encodeToString(k[1])).apply();
        return k;
    }

    /** Rolle dieses Handys in einer Familie oder bei einem Kind. */
    static int role(Context c, int id) {
        if (paired(c, id)) return prefs(c, id).getInt("role", Role.VIEWER);
        if (both(c, id) != null) return Role.OWN;
        int f = strongest(c, id);
        return f < 0 ? Role.PARENT : prefs(c, f).getInt("role", Role.PARENT);
    }

    /** Rechte dazu, nur bei Role.OWN. */
    static String rights(Context c, int id) {
        Rights both = both(c, id);
        if (both != null) return both.text();
        int f = strongest(c, id);
        return f < 0 ? "" : prefs(c, f).getString("rights", "");
    }

    /** Name der eigenen Rolle, bei selbst angelegten so, wie er eingegeben wurde. */
    static String roleName(Context c, int id) {
        int f = strongest(c, id);
        String name = f < 0 ? "" : prefs(c, f).getString("roleName", "");
        return name.isEmpty() ? T.t(Role.NAMES[Math.min(role(c, id), Role.VIEWER)]) : name;
    }

    /** Ein Kinderhandy zeigt nur die einfache Ansicht, sobald es in einer Familie diese Rolle hat. Selbst angelegte Rollen können das auch. */
    static boolean child(Context c) {
        for (int f : active(c)) if (role(c, f) == Role.CHILD || role(c, f) == Role.OWN && Rights.read(rights(c, f)).plain) return true;
        return false;
    }

    /** Der Stand der Übergabe in allen Familien der Kinder. Der andere Elternteil kann ihn dort umstellen, dann ändert sich auch hand. */
    static boolean mirror(Context c, int home, Thing hand) {
        java.util.Set<Integer> families = new java.util.LinkedHashSet<>();
        for (int x : Homes.kids(c, home)) families.addAll(Homes.of(c, x));
        boolean changed = false;
        for (int f : families) {
            Store s = new Store(c, f);
            if (role(c, f) != Role.PARENT || !Hand.mirror(hand, s.things)) continue;
            s.write();
            changed = true;
        }
        return changed;
    }

    /** Bis zum ersten Abgleich steht fest, dass hier jemand betreut und nicht zu den Eltern gehört. */
    static void carer(Context c, int home) {
        prefs(c, home).edit().putInt("role", Role.VIEWER).apply();
    }

    /** Wie die Person in einer Organisation heißen möchte. Der Name kommt mit dem ersten Abgleich an ihren Platz. */
    static void called(Context c, int home, String name) {
        prefs(c, home).edit().putString("called", name).apply();
    }

    /** Eltern beenden eine Betreuung: Der letzte Abgleich leert die Datei und nimmt der Person das Schloss, dann verschwindet die Betreuung hier. */
    static void end(Context c, int home) {
        if (!active(c, home)) {
            Homes.remove(c, home);
            return;
        }
        Store s = new Store(c, home);
        Thing hand = Hand.of(s.things);
        if (hand != null) Hand.step(hand, Hand.HOME);
        s.things.removeIf(t -> t.kind.equals(Thing.PERSON) && t.state != Role.PARENT);
        s.write();
        prefs(c, home).edit().putBoolean("ending", true).apply();
    }

    static boolean ending(Context c, int home) {
        return prefs(c, home).getBoolean("ending", false);
    }

    /** Dieses Handy ist gerade erst der Einladung gefolgt und übernimmt die dafür vorgesehene Rolle. */
    static void fresh(Context c, int home) {
        prefs(c, home).edit().putBoolean("fresh", true).apply();
    }

    static String state(Context c, int id) {
        List<Integer> l = homes(c, id);
        if (l.isEmpty()) return T.t("Nur auf diesem Handy");
        for (int f : l) if (!prefs(c, f).getString("problem", "").isEmpty()) return prefs(c, f).getString("problem", "");
        return words(last(c, l));
    }

    /** Der älteste Stand zählt, damit niemand glaubt, alles sei frisch. 0 = eine Familie war noch nie dran. */
    private static long last(Context c, List<Integer> homes) {
        long last = Long.MAX_VALUE;
        for (int f : homes) last = Math.min(last, prefs(c, f).getLong("last", 0));
        return last;
    }

    private static String words(long last) {
        return last == 0 ? T.t("Eingeschaltet, noch nicht abgeglichen") : Ui.today(last) ? T.t("Zuletzt abgeglichen um {0} Uhr", Ui.clock(last)) : T.t("Zuletzt abgeglichen am {0} Uhr", Ui.since(last));
    }

    /** Für die Leiste unten: der letzte Abgleich aller Familien. */
    static String last(Context c) {
        return words(last(c, active(c)));
    }

    /** Wann in der Datei einer Familie zuletzt etwas Neues von den anderen lag, 0 = noch nie. */
    static long got(Context c, int home) {
        return prefs(c, home).getLong("got", 0);
    }

    /** Zeitpunkt des letzten Abgleichs, 0 = noch nie. */
    static long lastAt(Context c) {
        return last(c, active(c));
    }

    /** Gleich nach dem Öffnen steht der erste Abgleich noch bevor. */
    static boolean soon() {
        return lastRevision == -1;
    }

    // ---------------------------------------------------------------- Eigener Schlüssel je Familie, siehe Guard

    /** Das Schlüsselpaar dieses Handys in einer Familie. Mit der Verbindung zur Datei verschwindet es. */
    private static byte[][] own(Context c, int home) {
        SharedPreferences p = prefs(c, home);
        if (!p.contains("priv")) {
            try {
                return fresh(p);
            } catch (java.security.GeneralSecurityException e) {
                throw new IllegalStateException(e);
            }
        }
        return new byte[][] {Place.bytes(p.getString("priv", "")), Place.bytes(p.getString("pub", ""))};
    }

    private static byte[][] fresh(SharedPreferences p) throws java.security.GeneralSecurityException {
        byte[][] k = Curve.pair();
        p.edit().putString("priv", Vault.text(k[0])).putString("pub", Vault.text(k[1])).apply();
        return k;
    }

    /** Ob in dieser Familie jede Person ihren eigenen Schlüssel hat. */
    static boolean guarded(Context c, int home) {
        return prefs(c, home).getBoolean("guard", false);
    }

    private static java.util.Map<String, String> map(SharedPreferences p, String name) {
        java.util.Map<String, String> m = new java.util.TreeMap<>();
        try {
            org.json.JSONObject o = new org.json.JSONObject(p.getString(name, "{}"));
            for (java.util.Iterator<String> i = o.keys(); i.hasNext(); ) {
                String k = i.next();
                m.put(k, o.getString(k));
            }
        } catch (JSONException e) {
            // Noch nichts gemerkt.
        }
        return m;
    }

    private static String text(java.util.Map<String, String> m) {
        return new org.json.JSONObject(m).toString();
    }

    /** Der Code einer offenen Einladung, leer = auf diesem Handy nicht bekannt. */
    static String invite(Context c, int home, Thing person) {
        return !Person.code(person).isEmpty() ? Person.code(person) : map(prefs(c, home), "invites").getOrDefault(person.id, "");
    }

    /** Für die Familienseite: ob schon jede Person ihren eigenen Schlüssel hat, sonst, auf wen es wartet. */
    static String guard(Context c, int home) {
        if (guarded(c, home)) return T.t("Jede Person hat ihren eigenen Schlüssel. Rechte gelten auch, wenn jemand eine veränderte App benutzt.");
        List<String> l = Move.keyless(new Store(c, home).things, codes(c, home), phones(c, home).all, self(c), System.currentTimeMillis());
        return l.isEmpty() ? T.t("Eigene Schlüssel für jede Person kommen beim nächsten Abgleich eines Elternteils.") : T.t("Eigene Schlüssel für jede Person kommen, sobald alle mindestens Version 6.0.32 haben. Es fehlt noch: {0}", String.join(", ", l));
    }

    private static String codes(List<Thing> things) {
        StringBuilder b = new StringBuilder();
        for (Thing t : things) if (t.kind.equals(Thing.PERSON) && !Person.code(t).isEmpty()) b.append(Person.code(t)).append('\n');
        return b.toString();
    }

    /** Ob die Datei, so wie dieses Handy sie zuletzt gelesen oder geschrieben hat, diesen Code schon annimmt. */
    static boolean holds(Context c, int home, String code) {
        return ("\n" + prefs(c, home).getString("codes", "")).contains("\n" + code + "\n");
    }

    /** Was gerade irgendeine Familie aufhält, sonst leer. */
    static String problem(Context c) {
        for (int f : active(c)) if (!prefs(c, f).getString("problem", "").isEmpty()) return prefs(c, f).getString("problem", "");
        return "";
    }

    static boolean offline(Context c) {
        return problem(c).equals(OFFLINE) || nonet(c);
    }

    static boolean nonet(Context c) {
        return problem(c).equals(NO_NET);
    }

    /** Jemand gleicht selbst ab: Die anderen Handys sollen bestätigen, was ankommt. */
    static void wish(Context c) {
        wish = true;
        fetched = false;
        patient = SystemClock.elapsedRealtime() + PATIENCE;
        if (!MobileForm.metered(c)) eager = SystemClock.elapsedRealtime() + OFTEN;
    }

    /** Einmal true, wenn alle anderen den Stand eines selbst angestoßenen Abgleichs bestätigt haben. */
    static boolean confirmed() {
        boolean now = confirmed;
        confirmed = false;
        return now;
    }

    /** Bis wann die anderen Handys alles von hier haben, leer = niemand sonst dabei. */
    static String proof(Context c, int home) {
        boolean others = false;
        for (java.util.Map.Entry<String, Phones.Phone> p : phones(c, home).all.entrySet()) others |= !p.getKey().equals(self(c)) && p.getValue().code != 0;
        if (!others || Homes.care(c, home)) return "";
        long proof = prefs(c, home).getLong("proof", 0);
        return proof == 0 ? T.t("Noch nicht von allen anderen bestätigt.") : T.t("Bei allen anderen angekommen, Stand: {0}", Ui.since(proof));
    }

    /** Was nach einem geglückten Abgleich dasteht. Ob er auch ankam, wissen nur die anderen Handys. */
    static String result(Context c) {
        boolean others = false, open = unsent(c);
        for (int f : active(c)) {
            if (proof(c, f).isEmpty()) continue;
            others = true;
            open |= !Echo.settled(new Store(c, f).things, self(c), phones(c, f).all);
        }
        String news = fetched ? T.t("Neues von den anderen ist da.") : moved(c, 60 * SleepMath.MIN) ? T.t("Frisch umgestellt, das Hochladen kann einige Minuten dauern.") : T.t("Nichts Neues von den anderen.");
        return !others ? T.t("Abgeglichen") : news + " " + (open ? T.t("Datei abgeglichen. Die anderen Handys müssen den Empfang noch bestätigen.") : T.t("Abgeglichen und von allen anderen bestätigt"));
    }

    /** Wie andere ihre Seiten eingerichtet haben: Name und Text für Setup. */
    static java.util.Map<String, String> setups(Context c) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        for (int f : active(c)) {
            if (Homes.care(c, f) || Homes.org(c, f)) continue;
            for (java.util.Map.Entry<String, String> e : Setup.others(new Store(c, f).things, phones(c, f).names(self(c))).entrySet()) out.putIfAbsent(e.getKey(), e.getValue());
        }
        return out;
    }

    static boolean running() {
        return running;
    }

    /** Holt eine Datei, die noch zu keiner Familie gehört, möglichst frisch. Nicht auf dem Hauptthread. */
    static String fresh(Context c, Uri file) throws IOException {
        try {
            c.getContentResolver().refresh(file, null, null);
        } catch (RuntimeException e) {
            // Dann gilt der Rhythmus der Speicher-App.
        }
        return read(c, file);
    }

    /** Bittet die Speicher-App, sich die Dateien jetzt neu zu holen. Nicht jede kann das, dann gilt ihr eigener Rhythmus. */
    static void hurry(Context context) {
        Context c = context.getApplicationContext();
        List<Integer> all = active(c);
        new Thread(() -> {
            for (int f : all) {
                try {
                    c.getContentResolver().refresh(Uri.parse(file(c, f)), null, null);
                } catch (RuntimeException e) {
                    // Dann eben ohne.
                }
            }
        }).start();
    }

    /** Was den Abgleich gerade verhindert, sonst leer. */
    static String problem(Context c, int id) {
        for (int f : homes(c, id)) if (!prefs(c, f).getString("problem", "").isEmpty()) return prefs(c, f).getString("problem", "");
        return "";
    }

    /** Dasselbe für die Startseite: Kurz ohne Internet zu sein, ist dort noch keinen Hinweis wert. */
    static String blocked(Context c, int id) {
        for (int f : homes(c, id)) {
            String p = prefs(c, f).getString("problem", "");
            if (!p.isEmpty() && !((p.equals(OFFLINE) || p.equals(NO_NET)) && System.currentTimeMillis() - prefs(c, f).getLong("last", 0) < SleepMath.DAY)) return p;
        }
        return "";
    }

    /** Kennung dieses Handys für die Liste der Versionen, zufällig und ohne Bezug zum Gerät. */
    static String self(Context c) {
        SharedPreferences p = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        String id = p.getString("id", "");
        if (id.isEmpty()) {
            id = Long.toHexString(new java.security.SecureRandom().nextLong());
            p.edit().putString("id", id).apply();
        }
        return id;
    }

    private static Phones phones(Context c, int home) {
        return Phones.load(prefs(c, home).getString("phones", ""));
    }

    private static android.content.pm.PackageInfo app(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Hinweise zu Handys mit anderer Version, leer = keine. */
    static String versions(Context c, int id) {
        java.util.Set<String> l = new java.util.LinkedHashSet<>();
        android.content.pm.PackageInfo me = app(c);
        for (int f : homes(c, id)) l.addAll(phones(c, f).different(self(c), me.versionCode, me.versionName, System.currentTimeMillis()));
        return String.join("\n", l);
    }

    /** Andere Handys, auf deren Version die Bedingung zutrifft. */
    static java.util.List<String> behind(Context c, int home, java.util.function.Predicate<String> version) {
        java.util.List<String> l = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, Phones.Phone> e : phones(c, home).all.entrySet()) {
            Phones.Phone p = e.getValue();
            if (!e.getKey().equals(self(c)) && p.code != 0 && version.test(p.version)) l.add(p.name.isEmpty() ? T.t("Ein anderes Handy") : p.name);
        }
        return l;
    }

    static String list(Context c, int home) {
        return String.join("\n", phones(c, home).list(self(c)));
    }

    /** Kennung und Text der anderen Handys einer Familie. */
    static java.util.Map<String, String> others(Context c, int home) {
        return phones(c, home).others(self(c), System.currentTimeMillis());
    }

    /** Ob andere Handys eine Sicherung haben, leer ohne gemeinsame Datei. */
    static String backups(Context c, int id) {
        List<Integer> l = homes(c, id);
        return l.isEmpty() ? "" : phones(c, l.get(0)).backups(self(c));
    }

    /** Fragt die anderen Handys einer Familie, ob der Abgleich bei ihnen ankommt. */
    static void ask(Context c, int home) {
        Store s = new Store(c, home);
        Echo.ask(s.things, self(c), System.currentTimeMillis());
        s.write();
        eager = SystemClock.elapsedRealtime() + OFTEN;
    }

    /** Gerade wartet jemand vor dem Bildschirm auf eine Antwort. */
    static boolean eager() {
        return SystemClock.elapsedRealtime() < eager;
    }

    /** Ein Satz je anderem Handy, ob der Abgleich dort ankommt. Der Wert sagt, ob es klappt, null = noch offen. */
    static java.util.Map<String, Boolean> reach(Context c, int home) {
        java.util.Map<String, Boolean> out = new java.util.LinkedHashMap<>();
        List<Thing> things = new Store(c, home).things;
        long now = System.currentTimeMillis(), asked = Echo.asked(things, self(c));
        for (java.util.Map.Entry<String, Phones.Phone> e : phones(c, home).all.entrySet()) {
            Phones.Phone p = e.getValue();
            if (e.getKey().equals(self(c)) || p.code == 0) continue;
            String who = p.name.isEmpty() ? T.t("Anderes Handy") : p.name;
            long back = Echo.answered(things, self(c), e.getKey());
            if (p.code < HOMES) out.put(T.t("{0}: Dort läuft noch Version {1}. Diese Version kann die Datei nicht mehr lesen und bekommt nichts Neues.", who, p.version), false);
            else if (p.code < Echo.FIRST) out.put(T.t("{0}: Dort läuft noch Version {1}. Ob alles ankommt, lässt sich erst ab Version 5.4 prüfen.", who, p.version), null);
            else if (back != 0) out.put(T.t("{0}: Hat am {1} Uhr geantwortet. Der Abgleich klappt in beide Richtungen.", who, Ui.since(back)), true);
            else if (asked != 0) out.put(T.t("{0}: Noch keine Antwort auf die Prüfung vom {1} Uhr.", who, Ui.since(asked)), now - asked < 60 * EVERY ? null : (Boolean) false);
        }
        return out;
    }

    /** Namen der Handys, die seit über einem Tag nicht antworten, leer = alles gut. */
    static String silent(Context c, int id) {
        java.util.Set<String> l = new java.util.LinkedHashSet<>();
        for (int f : homes(c, id)) {
            if (Homes.care(c, f)) continue;
            List<Thing> things = new Store(c, f).things;
            long asked = Echo.asked(things, self(c));
            if (asked == 0 || System.currentTimeMillis() - asked < Echo.LATE) continue;
            java.util.Map<String, Phones.Phone> all = phones(c, f).all;
            for (String p : Echo.open(things, self(c), all)) l.add(all.get(p).name.isEmpty() ? T.t("Anderes Handy") : all.get(p).name);
        }
        return String.join(", ", l);
    }

    /** Entfernt Handys in allen Familien. Der nächste Abgleich gibt das weiter. */
    static void forget(Context c, List<String> ids) {
        for (int f : active(c)) {
            Phones p = phones(c, f);
            p.remove(ids);
            prefs(c, f).edit().putString("phones", p.save()).apply();
        }
    }

    /** Entfernt das Handy einer Person aus einer Familie. */
    static void forget(Context c, int home, String phone) {
        Phones p = phones(c, home);
        p.remove(java.util.Collections.singletonList(phone));
        prefs(c, home).edit().putString("phones", p.save()).apply();
    }

    /** Öffnet mit einem Code, den dieses Handy schon kennt, sonst null. first wird zuerst probiert. */
    private static String known(Context c, String text, String first) {
        java.util.Set<String> all = new java.util.LinkedHashSet<>();
        if (!first.isEmpty()) all.add(first);
        for (int f : Homes.every(c)) if (prefs(c, f).contains("priv")) all.add(Vault.pair(own(c, f)));
        all.addAll(Keys.known(c));
        // Der leere Code passt zum offenen Schloss.
        all.add("");
        for (String code : all) {
            try {
                Vault.open(text, java.util.Collections.singleton(code), null);
                return code;
            } catch (JSONException | Vault.Locked e) {
                // Der nächste passt vielleicht.
            }
        }
        return null;
    }

    static String known(Context c, String text) {
        return known(c, text, "");
    }

    // ---------------------------------------------------------------- Verbinden und Trennen

    private static SharedPreferences notes(Context c) {
        return c.getSharedPreferences("circles", Context.MODE_PRIVATE);
    }

    /** Kinder einer Datei, die auf diesem Handy entfernt wurden und deshalb nicht von selbst wiederkommen. */
    private static java.util.Set<String> ignored(Context c) {
        return new java.util.TreeSet<>(notes(c).getStringSet("ignored", new java.util.HashSet<>()));
    }

    private static void ignored(Context c, java.util.Set<String> all) {
        notes(c).edit().putStringSet("ignored", all).apply();
    }

    /** Beim erneuten Annehmen der Einladung kommen auch entfernte Kinder zurück. */
    static void welcome(Context c, String file) {
        java.util.Set<String> all = ignored(c);
        all.removeIf(x -> x.startsWith(file + "\n"));
        ignored(c, all);
        waiting(c, file, "");
    }

    /** Namen geteilter Kinder, bei denen erst zu klären ist, ob es sie hier schon gibt. */
    static String waiting(Context c, String file) {
        return notes(c).getString("wait_" + file, "");
    }

    private static void waiting(Context c, String file, String names) {
        if (names.equals(waiting(c, file))) return;
        SharedPreferences.Editor e = notes(c).edit();
        if (names.isEmpty()) e.remove("wait_" + file);
        else e.putString("wait_" + file, names);
        e.apply();
    }

    /** Ob dieser Platz der Datei hier schon ein Kind hat. */
    static boolean taken(Context c, int home, String slot) {
        for (int x : Homes.kids(c, home)) if (Homes.slot(c, home, x).equals(slot)) return true;
        return false;
    }

    /** Verbindet eine Familie mit ihrer Datei. */
    static void connect(Context c, int home, Uri file, String code) {
        try {
            c.getContentResolver().takePersistableUriPermission(file, FLAGS);
        } catch (SecurityException e) {
            // In Google Drive nur als Betrachter freigegeben: Lesen genügt.
            c.getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        prefs(c, home).edit().clear().putString("file", file.toString()).putString("code", code).apply();
        if (!code.isEmpty()) Keys.remember(c, code);
        lastRevision = -1;
        SyncJob.plan(c);
    }

    /** Legt die Datei einer Familie an. Dieses Handy bekommt gleich seinen eigenen Code. */
    static void create(Context c, int home, Uri file) {
        Store s = new Store(c, home);
        Thing me = Homes.self(c, s);
        Person.join(me, self(c));
        s.write();
        connect(c, home, file, Person.code(me));
    }

    /** Trennt eine Familie von ihrer Datei. Kinder und Einträge bleiben. */
    static void leave(Context c, int home) {
        if (paired(c, home)) {
            prefs(c, home).edit().clear().apply();
            c.getSharedPreferences(known(home), Context.MODE_PRIVATE).edit().clear().apply();
            c.getSharedPreferences("phone", Context.MODE_PRIVATE).edit().remove("teamPriv").remove("teamPub").apply();
        }
        String file = file(c, home);
        if (file.isEmpty()) return;
        java.util.Map<Integer, java.util.Set<String>> hidden = new java.util.HashMap<>();
        hidden.put(home, new Store(c, home).hidden());
        for (int k : Homes.kids(c, home)) hidden.put(k, new Store(c, k).hidden());
        prefs(c, home).edit().clear().apply();
        old(c, home).delete();
        new java.io.File(old(c, home).getParentFile(), home + Zwergenfile.END).delete();
        welcome(c, file);
        SyncJob.plan(c);
        Store s = new Store(c, home);
        // Danach gilt keine Rolle mehr. Was sie verborgen hat, bleibt deshalb nicht zurück.
        for (java.util.Map.Entry<Integer, java.util.Set<String>> e : hidden.entrySet()) {
            java.util.Set<String> kinds = e.getValue();
            if (kinds.isEmpty() || e.getKey() != home && active(c, e.getKey())) continue;
            Trash.drop(c, e.getKey(), o -> kinds.contains(o.optString("kind")));
            Store x = e.getKey() == home ? s : new Store(c, e.getKey());
            x.forget(t -> kinds.contains(t.kind));
            if (x != s) x.write();
        }
        // Die Codes und Handys der anderen gelten nur mit der Datei.
        s.things.removeIf(t -> t.kind.equals(Thing.KEY) || t.kind.equals(Thing.ROLE) || t.own());
        for (Thing t : s.things) if (t.kind.equals(Thing.PERSON)) Person.alone(t);
        s.write();
        try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(file), FLAGS);
        } catch (SecurityException e) {
            // Das Recht war schon entzogen.
        }
    }

    /** Nimmt ein Kind auf diesem Handy aus einer Familie. In der gemeinsamen Datei bleibt es. */
    static void stop(Context c, int home, int child) {
        String file = file(c, home), slot = Homes.slot(c, home, child);
        Homes.part(c, home, child);
        if (file.isEmpty() || slot.isEmpty()) return;
        java.util.Set<String> gone = ignored(c);
        gone.add(file + "\n" + slot);
        ignored(c, gone);
        lastRevision = -1;
    }

    /** Nach eigenen Änderungen gleich, sonst einmal in der Minute. Im Mobilfunk gebündelt und seltener, um Daten zu sparen. */
    static boolean due(Context c) {
        if (!any(c) || Switches.off(c, Switches.SYNC)) return false;
        long since = SystemClock.elapsedRealtime() - lastRun;
        if (eager()) return since > EVERY / 4;
        // Wieder Internet: gleich weiter.
        if (nonet(c)) return MobileForm.online(c) || since > EVERY;
        boolean thrifty = MobileForm.metered(c);
        return lastRevision == -1 || lastRevision != Store.revision && (!thrifty || since > EVERY) || since > (thrifty ? OFTEN : EVERY);
    }

    /** Auf diesem Handy ist etwas eingetragen, das noch in keinem Abgleich war. */
    private static boolean pending() {
        return lastRevision == -1 ? Store.revision > 0 : lastRevision != Store.revision;
    }

    /** Ein Eintrag wartet noch auf den Abgleich. Gilt auch, nachdem Android die App beendet hat. */
    static boolean unsent(Context c) {
        return any(c) && (pending() || phone(c).getBoolean("unsent", false));
    }

    private static SharedPreferences phone(Context c) {
        return c.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /**
     * Bei geschlossener App friert Android sie womöglich ein, bevor der Abgleich fertig ist, oder es läuft gerade noch einer ohne den letzten Eintrag.
     * Der Auftrag holt das nach und tut nichts, wenn inzwischen alles draußen ist.
     */
    static void secure(Context c) {
        if (!any(c) || !running && !pending()) return;
        phone(c).edit().putBoolean("unsent", true).apply();
        SyncJob.soon(c);
    }

    /** Beim Verlassen der App: Eigenes geht auch im Mobilfunk sofort raus. */
    static boolean leaving(Context c) {
        return any(c) && lastRevision != Store.revision || due(c);
    }

    /** Gerade erst abgeglichen, der Lauf im Hintergrund kann ausfallen. */
    static boolean recent(Context c) {
        return !unsent(c) && problem(c).isEmpty() && System.currentTimeMillis() - lastAt(c) < OFTEN - EVERY;
    }

    /** Im Hintergrund lohnt sich das Übertragen im Mobilfunk nur, wenn sich eine Datei geändert hat. Nicht auf dem Hauptthread. */
    static boolean spare(Context c) {
        if (unsent(c) || !problem(c).isEmpty() || System.currentTimeMillis() - lastAt(c) > BACKGROUND) return false;
        for (int f : active(c)) if (stamp(c, Uri.parse(file(c, f))) != prefs(c, f).getLong("stamp", 0)) return false;
        return true;
    }

    /** Wann die Datei laut Speicher-App zuletzt geändert wurde, 0 = unbekannt. Dafür wird sie nicht übertragen. */
    private static long stamp(Context c, Uri file) {
        try (android.database.Cursor q = c.getContentResolver().query(file, new String[] {android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null)) {
            return q != null && q.moveToFirst() && q.getString(0) != null ? Long.parseLong(q.getString(0)) : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /**
     * Google Drive liefert nach einer Bitte um Neues erst einmal die alte Kopie. Wer selbst abgleicht, soll aber den neuen Stand sehen:
     * kurz warten, bis sich die Datei laut Speicher-App ändert. Am Computer liegt sie im eigenen Ordner. Nicht auf dem Hauptthread.
     */
    private static void await(Context c, Uri file) {
        if (SyncCorner.here()) return;
        long before = stamp(c, file);
        while (before != 0 && SystemClock.elapsedRealtime() < patient && stamp(c, file) == before) SystemClock.sleep(400);
    }

    /** Kurz nach einem Wunsch: Hat sich doch noch eine Datei geändert? Dafür wird sie nicht übertragen. then läuft nur dann, auf dem Hauptthread. */
    static void peek(Context context, long delay, Runnable then) {
        if (SyncCorner.here()) return;
        Context c = context.getApplicationContext();
        List<Uri> files = new ArrayList<>();
        for (int f : active(c)) files.add(Uri.parse(file(c, f)));
        new Thread(() -> {
            List<Long> before = new ArrayList<>();
            for (Uri f : files) before.add(stamp(c, f));
            SystemClock.sleep(delay);
            for (int i = 0; i < files.size(); i++) if (stamp(c, files.get(i)) != before.get(i)) {
                MAIN.post(then);
                return;
            }
        }).start();
    }

    /** Auf dem Hauptthread aufrufen. host == null arbeitet mit dem gespeicherten Stand. */
    static void run(Context context, Host host) {
        run(context, host, () -> {});
    }

    /** false, wenn nichts zu tun ist; sonst läuft danach end. */
    static boolean run(Context context, Host host, Runnable end) {
        Context c = context.getApplicationContext();
        if (Switches.off(c, Switches.SYNC)) return false;
        if (host == null) secure(c);
        if (running || !any(c)) {
            again |= running && host == null;
            return false;
        }
        if (host != null && host.store() == null) {
            // Ein Dialog ist offen. Erst danach lohnt es sich, die Datei zu holen.
            lastRevision = -1;
            return false;
        }
        lastRun = SystemClock.elapsedRealtime();
        // Klappt der Lauf nicht, wartet der Eintrag weiter.
        if (pending()) phone(c).edit().putBoolean("unsent", true).apply();
        own = unsent(c);
        lastRevision = Store.revision;
        // Im WLAN darf die Speicher-App gleich nachsehen, ob es Neues gibt. Das hilft spätestens dem nächsten Lauf.
        if (!MobileForm.metered(c) && (hurried == 0 || lastRun - hurried > OFTEN - EVERY)) {
            hurried = lastRun;
            hurry(c);
        }
        next(c, active(c), host, end);
        return true;
    }

    /** Eine Datei nach der anderen. */
    private static void next(Context c, List<Integer> homes, Host host, Runnable end) {
        running = !homes.isEmpty();
        if (!running) {
            if (lastRevision == Store.revision && problem(c).isEmpty()) phone(c).edit().remove("unsent").apply();
            wish = false;
            boolean more = again;
            again = false;
            // Während des Laufs kam noch ein Eintrag dazu. Das Ende gehört dann zum zweiten Lauf, damit Android so lange wartet.
            if (more && pending() && run(c, null, end)) return;
            end.run();
            return;
        }
        new Run(c, homes.remove(0), host, () -> next(c, homes, host, end)).start();
    }

    /** Abgleich einer Familie mit allen ihren Kindern. */
    private static final class Run {
        final Context c;
        final Host host;
        final int home;
        final String name;
        final Uri file;
        final Runnable after;
        /** Stand der Datei vor dem Lesen. */
        private volatile long stamp;
        /** Alles zu Guard: das eigene Schlüsselpaar, die Schlüssel der Fächer und die Codes offener Einladungen. */
        private final byte[][] pair;
        private final java.util.Map<String, String> keys = new java.util.TreeMap<>(), invites;
        private final List<Store> found = new ArrayList<>();
        private List<Guard.Over> overs = new ArrayList<>();
        private Guard guard;
        private Thing person;
        /** Dieses Handy unterschreibt den Grundstand. */
        private boolean signer;

        Run(Context c, int home, Host host, Runnable after) {
            this.c = c;
            this.host = host;
            this.after = after;
            this.home = home;
            name = file(c, home);
            file = Uri.parse(name);
            pair = own(c, home);
            invites = map(prefs(c, home), "invites");
        }

        void start() {
            if (name.isEmpty()) {
                after.run();
                return;
            }
            if (!MobileForm.online(c)) {
                done(NO_NET, false);
                return;
            }
            boolean asked = wish;
            new Thread(() -> {
                try {
                    if (asked) await(c, file);
                    stamp = Sync.stamp(c, file);
                    String text = read(c, file);
                    MAIN.post(() -> merge(text));
                } catch (IOException | RuntimeException e) {
                    MAIN.post(() -> done(OFFLINE, false));
                }
            }).start();
        }

        private void note(java.util.function.Consumer<SharedPreferences.Editor> change) {
            SharedPreferences.Editor e = prefs(c, home).edit();
            change.accept(e);
            e.apply();
        }

        private void merge(String text) {
            // Inzwischen getrennt.
            if (!file(c, home).equals(name)) {
                after.run();
                return;
            }
            boolean repaired = Homes.repair(c, home);
            List<Integer> ids = Homes.kids(c, home);
            int chosen = Children.active(c);
            // Die Oberfläche zeigt nur das gewählte Kind.
            Store shown = host != null && ids.contains(chosen) ? host.store() : null;
            // Dialog offen oder inzwischen ein anderes Kind gewählt: beim nächsten Durchgang gleich noch einmal versuchen.
            if (host != null && ids.contains(chosen) && (shown == null || shown.id != chosen)) {
                lastRevision = -1;
                after.run();
                return;
            }
            long now = System.currentTimeMillis();
            int revision = Store.revision;
            Phones phones = phones(c, home);
            boolean sealed = Vault.sealed(text), changed = false, got = false;
            String plain;
            Store family = new Store(c, home);
            Circle circle;
            StringBuilder wait = new StringBuilder();
            boolean care = Homes.care(c, home), giver = false;
            Runnable leave = null;
            String step = "";
            Thing hand = null;
            java.util.Set<String> known = new java.util.HashSet<>();
            for (Thing t : family.things) known.add(t.id);
            try {
                String used = sealed ? known(c, text, code(c, home)) : "";
                if (used == null) {
                    // Wirft, was fehlt: der Code oder eine neuere App.
                    Vault.open(text, java.util.Collections.emptyList(), null);
                    throw new JSONException("Beschädigt");
                }
                plain = sealed ? Vault.open(text, java.util.Collections.singleton(used), null) : text;
                phones.read(plain, now);
                guard = care || Homes.org(c, home) ? null : Guard.read(plain);
                if (guard != null || guarded(c, home)) {
                    Thing was = Guard.mine(family.things, pair[1]);
                    Guard.Ticket ticket = guard == null || was != null ? null : guard.ticket(used, now);
                    if (guard == null || !guard.trusted(family, ticket == null ? null : ticket.root) && (was == null || guarded(c, home) || !guard.first(family))) {
                        // Ein fremder oder alter Stand zählt nicht. Eltern stellen den eigenen wieder her, alle anderen warten darauf.
                        if (was == null || was.state != Role.PARENT || !guarded(c, home)) {
                            note(x -> x.putString("phones", phones.save()));
                            done(T.t("Die gemeinsame Datei kommt nicht von Eltern eurer Familie. Sobald ein Elternteil abgleicht, geht es weiter."), false);
                            return;
                        }
                        guard = null;
                        circle = new Circle();
                    } else {
                        if (was != null && !guarded(c, home)) guard.adopt(family);
                        if (ticket != null) {
                            org.json.JSONObject join = ticket.join(self(c), pair[1], family.me);
                            note(x -> x.putString("join", join.toString()));
                            keys.putAll(guard.keys(ticket.person, ticket.priv, Person.pub(Place.find(guard.people(), ticket.person))));
                        } else if (was != null) keys.putAll(guard.keys(was.id, pair[0], pair[1]));
                        circle = guard.circle(keys);
                    }
                } else circle = Circle.read(plain);
                boolean legacy = circle.home.isEmpty() && !circle.kids.isEmpty();
                String had = entries(family);
                if (!circle.home.isEmpty()) changed = family.merge(circle.home);
                if (guard != null) {
                    changed |= arrive(guard, family, now);
                    Thing self = Guard.mine(family.things, pair[1]);
                    overs = guard.overs(family, self == null ? "" : self.id, keys);
                    for (Guard.Over o : overs) changed |= take(family, o.admitted(family, Guard.HOME, family, now));
                }
                got = !entries(family).equals(had);
                String before = sum(family);
                if (care) {
                    // Eine Betreuung gleicht nur den Auszug ab, den die Eltern festgelegt haben.
                    hand = Hand.of(family.things);
                    Thing own = Person.mine(family.things, self(c));
                    giver = own != null && own.state == Role.PARENT;
                    if (hand != null && giver && !ending(c, home)) changed |= Sync.mirror(c, home, hand);
                    if (hand != null) step = note(hand, giver, ids);
                }
                boolean open = !care || !giver && Hand.there(hand);
                java.util.Set<String> areas = hand == null ? java.util.Collections.emptySet() : Hand.areas(hand);
                List<Integer> added = new ArrayList<>();
                if (open) for (java.util.Map.Entry<String, String> k : circle.kids.entrySet()) {
                    if (taken(c, home, k.getKey()) || ignored(c).contains(name + "\n" + k.getKey())) continue;
                    if (!care && Circle.match(c, home, k.getValue()) >= 0) {
                        // Zusammenführen lässt sich nicht zurücknehmen, das entscheidet ein Mensch.
                        String who = Circle.name(k.getValue());
                        wait.append(wait.length() == 0 ? "" : ", ").append(who.isEmpty() ? T.t("Kind") : who);
                        continue;
                    }
                    // Wer das Kind schon aus der Familie kennt, bekommt es zur Betreuung nicht doppelt.
                    int same = care ? Circle.same(c, home, k.getValue()) : -1, fresh = same < 0 ? Children.append(c) : same;
                    Homes.join(c, home, fresh, k.getKey());
                    if (same < 0) new Store(c, fresh).yieldProfile();
                    ids.add(fresh);
                    added.add(fresh);
                    changed = true;
                }
                List<Store> stores = new ArrayList<>();
                for (int x : ids) {
                    Store store = shown != null && x == chosen ? shown : new Store(c, x);
                    String theirs = circle.kids.get(Homes.slot(c, home, x));
                    if (theirs != null && giver) theirs = Store.returned(theirs, areas);
                    boolean fresh = theirs != null && store.merge(theirs);
                    for (Guard.Over o : overs) fresh |= take(store, o.admitted(store, Homes.slot(c, home, x), family, now));
                    if (fresh) {
                        changed = got = true;
                        ReminderReceiver.schedule(c, store);
                    }
                    // Bis Version 4.1 lagen Pinnwand und Co. beim ersten Kind.
                    if (!care && Homes.collect(store, family)) {
                        store.write();
                        changed = true;
                    }
                    stores.add(store);
                }
                boolean keyed = guard != null || guarded(c, home);
                Thing me = keyed ? Guard.mine(family.things, pair[1]) : seat(family, used, legacy, phones);
                if (keyed && me != null) settled(family, me);
                // Bevor die Datei umgestellt wird, müssen sich alle mit ihrem Schlüssel gezeigt haben.
                if (!keyed && me != null && !care && !Homes.org(c, home) && !java.util.Arrays.equals(Person.pub(me), pair[1])) Person.tag(me, pair[1]);
                if (me == null) {
                    note(x -> x.putBoolean("locked", true));
                    done(T.t("Dieser Einladungscode gilt nicht mehr. Bitte lass dir eine neue Einladung geben."), changed);
                    return;
                }
                changed |= role(family, me);
                if (!care) {
                    Echo.answer(family.things, self(c), now);
                    if (Echo.settled(family.things, self(c), phones.all)) {
                        long proof = Echo.asked(family.things, self(c));
                        if (waits && proof != prefs(c, home).getLong("proof", 0)) {
                            confirmed = true;
                            waits = false;
                        }
                        note(x -> x.putLong("proof", proof));
                    }
                    Echo.daily(family.things, self(c), phones.all, now);
                    if (wish || own) Echo.renew(family.things, self(c), phones.all, now, wish ? EVERY : MobileForm.metered(c) ? 120 * EVERY : 30 * EVERY);
                    if (!stores.isEmpty() && Sync.role(c, stores.get(0).id) != Role.CHILD) {
                        java.util.Map<String, Integer> sleep = new java.util.TreeMap<>();
                        for (Store s : stores) sleep.put(Homes.slot(c, home, s.id), s.sleepMode);
                        Setup.publish(family.things, self(c), Setup.pack(shown != null ? shown : stores.get(0), sleep));
                    }
                    waits |= wish && !Echo.open(family.things, self(c), phones.all).isEmpty();
                }
                java.util.Map<String, String> sent = new java.util.TreeMap<>();
                for (Store s : stores) {
                    changed |= role(s);
                    // Was die Rolle nicht sehen darf, gehört auch nicht auf dieses Handy. Ist das Kind noch in einer anderen Familie, gilt deren Rolle mit.
                    if (keyed && me.state != Role.PARENT && Homes.all(c, s.id).size() == 1 && s.shed(Role.effective(family.things, me), Guard.rights(family.things, me))) {
                        s.write();
                        changed = true;
                    }
                    sent.put(Homes.slot(c, home, s.id), care ? s.share(areas) : s.share());
                }
                if (!care) circle.kids.putAll(sent);
                else if (giver) {
                    // Bei den Eltern steht von den Kindern nichts in der Datei.
                    circle.kids.clear();
                    if (ending(c, home)) leave = () -> Homes.remove(c, home);
                    if (hand != null && hand.state != Hand.HOME) circle.kids.putAll(sent);
                } else {
                    boolean there = Hand.there(hand);
                    for (java.util.Map.Entry<String, String> k : sent.entrySet()) {
                        String at = "sent_" + k.getKey(), sum = k.getValue().hashCode() + "";
                        boolean here = there && circle.kids.containsKey(k.getKey());
                        // Zurückgenommen: Was noch nicht abgeglichen war, geht einmal mit, dann verschwindet das Kind hier.
                        if (here || !prefs(c, home).getString(at, "").equals(sum)) circle.kids.put(k.getKey(), k.getValue());
                        if (here) note(x -> x.putString(at, sum));
                        else {
                            int gone = child(k.getKey());
                            Runnable last = leave;
                            leave = () -> {
                                if (last != null) last.run();
                                note(x -> x.remove(at));
                                Children.leave(c, gone);
                                SleepNote.cancel(c, gone);
                            };
                        }
                    }
                    if (!added.isEmpty()) {
                        // Der leere Platz eines neuen Handys wird nicht mehr gebraucht.
                        int blank = Children.blank(c);
                        if (blank >= 0) Children.remove(c, blank);
                        Children.select(c, added.get(0));
                    }
                }
                if (!care && !added.isEmpty()) Homes.repaired(c, home, added.get(0));
                changed |= repaired;
                if (keyed && me.state != Role.PARENT) family.shed(Role.effective(family.things, me), Guard.rights(family.things, me));
                found.addAll(stores);
                person = me;
                if (!care && !Homes.org(c, home) && me.state == Role.PARENT && (guard == null || guard.signs(me, pair[1])) && (keyed || Zwergenfile.is(text) && !legacy && Move.keyless(family.things, Sync.codes(c, home), phones.all, self(c), now).isEmpty())) {
                    Guard.settle(family.things, pair, invites, now);
                    signer = true;
                }
                if (!sum(family).equals(before)) {
                    family.write();
                    changed = true;
                }
                circle.home = family.share();
            } catch (Vault.Locked e) {
                // Die Eltern haben die Betreuung beendet, dann bleibt auch kein Kind hier.
                if (care && prefs(c, home).getBoolean("seated", false) && Person.mine(family.things, self(c)) != null && Person.mine(family.things, self(c)).state != Role.PARENT) {
                    for (int x : ids) {
                        Children.leave(c, x);
                        SleepNote.cancel(c, x);
                    }
                    changed = !ids.isEmpty();
                }
                // Wer nicht mehr zum Team gehört, behält keine Angaben über Kinder. Bei nur einem Admin wäre das vielleicht der letzte Stand, dann bleibt er.
                if (Homes.org(c, home) && prefs(c, home).getBoolean("seated", false) && (prefs(c, home).getInt("role", Role.PARENT) != Role.PARENT || Place.ready(family.things))) {
                    family.forget(t -> Place.staff(t.kind) || t.kind.equals(Thing.ORG));
                    family.write();
                    changed = true;
                }
                note(x -> x.putBoolean("locked", true));
                done(prefs(c, home).getBoolean("seated", false) ? T.t("Dieses Handy hat keinen Zugang mehr zu dieser Familie. Mit einer neuen Einladung geht es weiter.")
                        : T.t("Die gemeinsame Datei ist verschlüsselt. Bitte gib den Einladungscode ein."), changed);
                return;
            } catch (java.security.GeneralSecurityException e) {
                throw new IllegalStateException(e);
            } catch (JSONException e) {
                note(x -> x.putString("phones", phones.save()));
                // Nicht überschreiben: Es könnte eine fremde Datei oder der Stand einer neueren App sein.
                done("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.")
                        : T.t("Die gewählte Datei gehört zu keiner Familie."), false);
                return;
            }
            waiting(c, name, wait.toString());
            if (changed) {
                SleepWidget.update(c);
                // Diese Änderung kam aus der Datei oder geht gleich hinein und muss nicht noch einmal hin. Was seit dem Beginn des Laufs eingetragen wurde, schon.
                if (lastRevision == revision) lastRevision = Store.revision;
            }
            android.content.pm.PackageInfo app = app(c);
            phones.me(self(c), family.me, app.versionCode, app.versionName, now / SleepMath.DAY * SleepMath.DAY, AutoBackup.saved(c));
            String share = circle.write(), sent = phones.attach(share);
            boolean keyed = signer || guard != null;
            if (keyed) {
                java.util.Map<String, Store> all = new java.util.TreeMap<>();
                all.put(Guard.HOME, family);
                for (Store s : found) all.put(Homes.slot(c, home, s.id), s);
                try {
                    java.util.Set<String> keep = new java.util.TreeSet<>();
                    for (Guard.Over o : overs) if (o.refused[0] > 0) keep.add(o.person);
                    if (keys.isEmpty()) keys.putAll(map(prefs(c, home), "keys"));
                    if (signer) sent = Guard.parents(guard, sent, family, all, person.id, pair, keys, keep, now);
                    else {
                        boolean there = guard.seated(person, pair[1]);
                        String join = prefs(c, home).getString("join", "");
                        if (there) note(x -> x.remove("join"));
                        sent = phones.attach(guard.add(family, all, person, pair, keys, there || join.isEmpty() ? null : new org.json.JSONObject(join), now));
                    }
                } catch (JSONException | java.security.GeneralSecurityException e) {
                    throw new IllegalStateException(e);
                }
                note(x -> {
                    x.putBoolean("guard", true).putString("keys", text(keys)).putString("code", "");
                    if (signer) x.putString("invites", text(invites));
                });
            }
            String out = sent;
            note(x -> x.putString("versions", remember(Sync.codes(c, home), phones)));
            // Einmal umgestellt, bleibt es dabei. Sonst schrieben zwei Handys abwechselnd alt und neu.
            boolean already = Zwergenfile.is(text) || prefs(c, home).getBoolean("modern", false), neu = already || !Switches.off(c, Switches.FILE) && now - prefs(c, home).getLong(FAILED, 0) > SleepMath.DAY
                    && (prefs(c, home).getBoolean("force", false) || Move.behind(family.things, Sync.codes(c, home), phones.all, self(c), now).isEmpty());
            if (Zwergenfile.is(text)) {
                // Hat ein anderes Handy umgestellt, steht der Hinweis auch hier. Wer gerade erst dazukommt, braucht ihn nicht.
                boolean fresh = !prefs(c, home).getBoolean("modern", false) && prefs(c, home).getLong("last", 0) != 0;
                note(x -> {
                    x.putBoolean("modern", true);
                    if (fresh) x.putLong(MOVED, now);
                });
            }
            boolean same = !neu && phones.same(self(c), share, plain) && sealed, news = changed;
            if (!step.isEmpty()) Notes.show(c, Notes.CARE, home, java.util.Collections.singletonList(step));
            if (!care) Notes.tidy(c, home, family.things);
            Reminders.tidy(c);
            if (!care) {
                java.util.Map<String, List<String>> fresh = Team.fresh(family.things, known, family.me, family.rights, now);
                // Anfragen beantworten nur die Eltern.
                if (person == null || person.state != Role.PARENT) fresh.remove(Notes.ASK);
                Notes.show(c, home, fresh);
            }
            if (!same) phones.wrote = now;
            note(x -> x.putString("phones", phones.save()).remove("locked"));
            fetched |= got;
            if (got) note(x -> x.putLong("got", now));
            Runnable end = leave;
            String codes = codes(family.things) + String.join("\n", invites.values()) + "\n";
            if (same) {
                note(x -> x.putString("codes", codes));
                if (end != null) end.run();
                done("", news);
                return;
            }
            List<Vault.Lock> locks = keyed ? Guard.locks(family.things, now) : Person.locks(family.things);
            boolean started = keyed && !guarded(c, home);
            new Thread(() -> {
                boolean[] written = {false};
                String problem = "", code = keyed ? Vault.pair(pair) : code(c, home);
                try {
                    // Hier zählt nur der Inhalt, die Reihenfolge ist im neuen Format eine andere.
                    boolean done = Zwergenfile.is(text) && Zwergenfile.same(out, plain);
                    if (!done && !(neu && modern(c, home, file, text, out, locks, code, keyed))) write(c, file, Vault.seal(Store.APP + Store.FAMILY, out, locks, 2));
                    written[0] = true;
                } catch (JSONException e) {
                    throw new IllegalStateException(e);
                } catch (IOException | RuntimeException e) {
                    // Wer nur ansehen darf, muss nicht schreiben können.
                    if (Role.rank(prefs(c, home).getInt("role", Role.PARENT)) < Role.rank(Role.OWN)) problem = T.t("In die gemeinsame Datei lässt sich nicht schreiben. Braucht dein Konto das Recht zum Bearbeiten?");
                }
                String result = problem;
                MAIN.post(() -> {
                    if (written[0]) note(x -> x.putString("codes", codes));
                    if (end != null && result.isEmpty()) end.run();
                    done(result, news || end != null);
                });
            }).start();
        }

        /** Nimmt erlaubte Änderungen einer anderen Person. */
        private boolean take(Store s, String text) throws JSONException {
            return !text.isEmpty() && s.merge(text);
        }

        /** Wer der Einladung gefolgt ist, auch dieses Handy selbst. */
        private boolean arrive(Guard guard, Store family, long now) throws JSONException {
            boolean news = guard.arrivals(family, now);
            String join = prefs(c, home).getString("join", "");
            if (!join.isEmpty() && Guard.mine(family.things, pair[1]) == null) {
                Thing seat = Place.find(family.things, new org.json.JSONObject(join).getString("person"));
                if (seat != null && seat.count == Person.INVITED) {
                    // Den Platz, den dieses Handy vorher für sich allein angelegt hat, braucht es nicht mehr.
                    family.things.removeIf(x -> x != seat && x.kind.equals(Thing.PERSON) && Person.phone(x).equals(self(c)) && !Pact.valid(Person.pub(x)));
                    Guard.seat(family.things, seat, self(c), pair[1], family.me);
                    news = true;
                }
            }
            return news;
        }

        /** Name und Merker, wie sie seat ohne eigene Schlüssel setzt. */
        private void settled(Store family, Thing mine) {
            if (!Person.phone(mine).equals(self(c))) Guard.seat(family.things, mine, self(c), pair[1], family.me);
            if (!mine.title.isEmpty()) family.me = mine.title;
            SharedPreferences device = c.getSharedPreferences(Children.file("zwergentakt", 0), Context.MODE_PRIVATE);
            if (device.getString("me", "").isEmpty() && !mine.title.isEmpty()) {
                device.edit().putString("me", mine.title).apply();
                Store.revision++;
            }
            note(e -> e.putBoolean("seated", true).remove("fresh"));
        }

        private int child(String slot) {
            for (int x : Homes.kids(c, home)) if (Homes.slot(c, home, x).equals(slot)) return x;
            return -1;
        }

        /** Was sich seit dem letzten Abgleich an der Übergabe geändert hat, leer = nichts Neues von der anderen Seite. */
        private String note(Thing hand, boolean giver, List<Integer> here) {
            String now = hand.state + "/" + hand.at, before = prefs(c, home).getString("step", "");
            if (now.equals(before)) return "";
            note(x -> x.putString("step", now));
            if (Hand.moved(c, hand)) return "";
            String kids = Hand.kids(hand);
            if (giver) {
                return hand.state == Hand.WITH ? T.t("{0} hat übernommen: {1}", hand.title, kids) : hand.state == Hand.RETURNING ? T.t("{0} möchte zurückgeben: {1}", hand.title, kids)
                        : hand.state == Hand.HOME && !before.isEmpty() ? T.t("{0} hat abgelehnt: {1}", hand.title, kids) : "";
            }
            return hand.state == Hand.OFFERED ? T.t("Du sollst übernehmen: {0}. Bitte bestätigen.", kids) : hand.state == Hand.HOME && !here.isEmpty() ? T.t("Wieder bei den Eltern: {0}", kids) : "";
        }

        /** Einträge der Familie ohne das, was die Handys von selbst über sich schreiben. */
        private String entries(Store s) {
            StringBuilder b = new StringBuilder();
            for (Thing t : s.things) if (!t.own()) b.append(t.id).append(t.content()).append('\n');
            return b.toString();
        }

        private String sum(Store s) {
            StringBuilder b = new StringBuilder();
            for (Thing t : s.things) b.append(t.id).append(t.content()).append('\n');
            return b.toString();
        }

        /** Der Platz dieses Handys in der Familie. null, wenn die Einladung schon benutzt oder zurückgenommen ist. */
        private Thing seat(Store family, String used, boolean legacy, Phones phones) {
            String phone = self(c);
            Thing mine = Person.mine(family.things, phone), key = Person.key(family.things);
            if (legacy && key == null) family.things.add(key = Person.key(used, Math.max(phones.names(phone).size() + 1, 1)));
            if (mine == null) {
                Thing asked = Person.byCode(family.things, used);
                boolean shared = key != null && key.title.equals(used), empty = family.things.isEmpty();
                if (asked != null && asked.count == Person.INVITED) mine = asked;
                else if ((shared || empty) && !prefs(c, home).getBoolean("seated", false)) mine = former(family, phone);
                if (mine == null) return null;
                Person.join(mine, phone);
            } else if (Person.code(mine).isEmpty() || Person.renews(mine)) Person.join(mine, phone);
            String called = prefs(c, home).getString("called", "");
            if (!called.isEmpty()) {
                mine.title = called;
                note(e -> e.remove("called"));
            }
            if (mine.title.isEmpty() && !Homes.org(c, home)) mine.title = family.me;
            else family.me = mine.title;
            // Den Namen hat vielleicht schon die einladende Person eingetragen.
            SharedPreferences device = c.getSharedPreferences(Children.file("zwergentakt", 0), Context.MODE_PRIVATE);
            if (!Homes.org(c, home) && device.getString("me", "").isEmpty() && !mine.title.isEmpty()) {
                device.edit().putString("me", mine.title).apply();
                Store.revision++;
            }
            Person.retire(family.things, System.currentTimeMillis());
            String code = Person.code(mine);
            Keys.remember(c, code);
            note(e -> e.putString("code", code).putBoolean("seated", true).remove("fresh"));
            return mine;
        }

        /** Dieses Handy war schon mit dem gemeinsamen Code dabei und behält seine Rolle. */
        private Thing former(Store family, String phone) {
            Thing old = Role.of(family.things, phone), next = Role.of(family.things, Role.NEXT);
            if (old == null && next != null && prefs(c, home).getBoolean("fresh", false)) old = next;
            Thing mine = Person.make(family.me, old == null ? Role.PARENT : old.state, old == null ? "" : old.text);
            if (old != null && old != next) family.things.remove(old);
            family.things.add(mine);
            return mine;
        }

        /** Übernimmt die Rolle dieses Handys. true, wenn sich etwas geändert hat. */
        private boolean role(Store family, Thing me) {
            Thing own = Role.rights(family.things, me);
            int role = Role.effective(family.things, me);
            String rights = own == null ? "" : Rights.read(own.log).text(), name = Role.name(family.things, me);
            note(e -> e.putInt("role", role).putString("rights", rights).putString("roleName", name));
            return role(family);
        }

        private boolean role(Store s) {
            int role = Sync.role(c, s.id);
            String rights = role == Role.OWN ? Rights.read(rights(c, s.id)).text() : "";
            boolean news = s.role != role || !rights.equals(s.rights == null ? "" : s.rights.text());
            s.role = role;
            s.rights = role == Role.OWN ? Rights.read(rights) : null;
            return news;
        }

        /** Geht es länger nicht weiter, sagt das Handy einmal Bescheid, bis es wieder klappt. */
        private void warn() {
            String stuck = blocked(c, home);
            boolean told = prefs(c, home).getBoolean("told", false);
            if (stuck.isEmpty() && told) note(e -> e.remove("told"));
            else if (!stuck.isEmpty() && !told && Notes.show(c, Notes.SYNC, home, java.util.Collections.singletonList(T.t(stuck) + " " + words(prefs(c, home).getLong("last", 0))))) note(e -> e.putBoolean("told", true));
        }

        private void done(String result, boolean changed) {
            // Ging das Internet währenddessen weg, ist offen, was ankam.
            String problem = result.isEmpty() && !MobileForm.online(c) ? NO_NET : result;
            // Auch wenn die App gleich geschlossen wird: weiter, sobald das Handy wieder Internet hat.
            if (host != null && (problem.equals(NO_NET) || problem.equals(OFFLINE))) SyncJob.retry(c);
            note(e -> {
                e.putString("problem", problem);
                if (problem.isEmpty()) e.putLong("last", System.currentTimeMillis()).putLong("stamp", stamp);
            });
            warn();
            after.run();
            if (host != null) host.synced(changed);
        }
    }

    static String read(Context c, Uri file) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(file)) {
            if (in == null) throw new IOException("leer");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return Zwergenfile.text(out.toByteArray());
        }
    }

    // ---------------------------------------------------------------- Umstellung auf .zwergenfile

    private static final String FAILED = "formatFailed", MOVED = "movedNote";
    /** Der Speicherort lädt die umgestellte Datei erst hoch, bei Google Drive waren es in einer Familie 5 bis 10 Minuten. */
    static final String SLOW = "Direkt nach der Umstellung kann es am Speicherort, zum Beispiel in Google Drive, einige Minuten dauern, bis die Datei hochgeladen ist. So lange kommt von den anderen nichts Neues an. Deine Einträge bleiben auf diesem Gerät und gehen danach von selbst mit. Installiere in dieser Zeit weder Zwergentakt noch die App des Speicherorts neu.";
    static final String NAME = "Am Speicherort behält die Datei ihren alten Namen, auch wenn er auf .json endet. Das ist richtig so, nur der Inhalt ist neu.";

    /** Ob die Datei einer Familie vor weniger als dieser Zeit umgestellt wurde und der Hinweis noch nicht gelesen ist. */
    static boolean moved(Context c, long within) {
        long now = System.currentTimeMillis();
        for (int f : active(c)) if (now - prefs(c, f).getLong(MOVED, 0) < within) return true;
        return false;
    }

    /** Hinweis auf „Heute“ nach der Umstellung, bis er gelesen ist, höchstens drei Tage. */
    static void movedCard(MainActivity a) {
        a.moved = moved(a, 3 * SleepMath.DAY);
        if (!a.moved) return;
        a.card(T.t("Die gemeinsame Datei ist umgestellt"), T.t("Das Hochladen kann einige Minuten dauern. Tippe, um mehr zu lesen."), () -> new Popup(a)
                .setTitle(T.t("Die gemeinsame Datei ist umgestellt"))
                .setMessage(T.t(SLOW) + "\n\n" + T.t(NAME))
                .setPositiveButton(T.t("Verstanden"), (d, w) -> {
                    for (int f : active(a)) prefs(a, f).edit().remove(MOVED).apply();
                    a.render();
                })
                .show());
    }

    /** Wer in der Familie noch aktualisieren muss, bevor die gemeinsame Datei umgestellt wird, leer = niemand. */
    static List<String> behind(Context c, int home) {
        return Move.behind(new Store(c, home).things, codes(c, home), phones(c, home).all, self(c), System.currentTimeMillis());
    }

    /** Zuletzt bekannte Version je Handy. Die Liste in der Datei vergisst Handys nach drei Tagen, für die Umstellung zählen sie weiter. */
    private static java.util.Map<String, Integer> codes(Context c, int home) {
        java.util.Map<String, Integer> m = new java.util.TreeMap<>();
        for (String s : prefs(c, home).getString("versions", "").split(",")) if (s.contains(":")) m.put(s.substring(0, s.indexOf(':')), Integer.parseInt(s.substring(s.indexOf(':') + 1)));
        return m;
    }

    private static String remember(java.util.Map<String, Integer> known, Phones phones) {
        for (java.util.Map.Entry<String, Phones.Phone> e : phones.all.entrySet()) if (e.getValue().code != 0) known.put(e.getKey(), e.getValue().code);
        List<String> l = new ArrayList<>();
        for (java.util.Map.Entry<String, Integer> e : known.entrySet()) l.add(e.getKey() + ":" + e.getValue());
        return String.join(",", l);
    }

    /** Ob die gemeinsame Datei schon das neue Format hat. */
    static boolean modern(Context c, int home) {
        return prefs(c, home).getBoolean("modern", false);
    }

    /** Stellt um, obwohl ein Handy noch nicht so weit ist, etwa weil es niemand mehr benutzt. */
    static void force(Context c, int home) {
        prefs(c, home).edit().putBoolean("force", true).remove(FAILED).apply();
        lastRevision = -1;
    }

    /** Ein Satz zum Stand der Datei für die Familienseite. */
    static String format(Context c, int home) {
        SharedPreferences p = prefs(c, home);
        if (modern(c, home)) {
            long before = p.getLong("sizeBefore", 0), after = p.getLong("sizeAfter", 0);
            return before == 0 || after == 0 ? T.t("Neues Format, spart Daten.") : T.t("Umgestellt am {0}. Vorher {1} KB, jetzt {2} KB.", LifePage.date(p.getLong("movedAt", 0)), (before + 1023) / 1024, (after + 1023) / 1024)
                    + (System.currentTimeMillis() - p.getLong(MOVED, 0) < 60 * SleepMath.MIN ? " " + T.t("Das Hochladen am Speicherort kann noch einige Minuten dauern.") : "");
        }
        if (p.getLong(FAILED, 0) != 0) return T.t("Die Umstellung hat nicht geklappt, alles bleibt wie bisher. Morgen versucht es die App noch einmal.");
        List<String> l = behind(c, home);
        return l.isEmpty() ? T.t("Wird beim nächsten Abgleich von selbst umgestellt.") : T.t("Die Umstellung wartet noch auf: {0}", String.join(", ", l));
    }

    /** Die Datei, wie sie vor der Umstellung war. Bleibt auf diesem Handy, bis die Familie getrennt wird. */
    private static java.io.File old(Context c, int home) {
        return new java.io.File(new java.io.File(c.getFilesDir(), "umstellung"), home + ".json");
    }

    private static void write(Context c, Uri file, String text) throws IOException {
        try (OutputStream o = c.getContentResolver().openOutputStream(file, "wt")) {
            if (o == null) throw new IOException("leer");
            o.write(Zwergenfile.bytes(text));
        }
    }

    /**
     * Schreibt den Stand in eine Datei mit dem neuen Format. Kommt sie noch aus der alten Zeit, gilt: erst eine Kopie, dann schreiben, dann vergleichen.
     * Stimmt etwas nicht, steht danach wieder die alte Datei da. false = bitte wie bisher schreiben.
     */
    private static boolean modern(Context c, int home, Uri file, String before, String json, List<Vault.Lock> locks, String code, boolean keyed) throws IOException {
        boolean first = !Zwergenfile.is(before);
        String safe;
        try {
            boolean turn = keyed && !first && Zwergenfile.head(before).optInt("vault") != 4;
            safe = Zwergenfile.seal(Store.APP + Store.FAMILY, json, locks, keyed ? 4 : 3);
            if ((first || turn) && !Zwergenfile.same(Vault.open(safe, java.util.Collections.singleton(code), null), json)) throw new JSONException("Vergleich");
            if (turn) {
                // Der Stand, bevor jede Person ihren eigenen Schlüssel bekam.
                java.io.File copy = new java.io.File(old(c, home).getParentFile(), home + Zwergenfile.END);
                copy.getParentFile().mkdirs();
                try (OutputStream o = new java.io.FileOutputStream(copy)) {
                    o.write(Zwergenfile.bytes(before));
                }
            }
        } catch (Exception e) {
            if (!first) throw new IOException(e);
            prefs(c, home).edit().putLong(FAILED, System.currentTimeMillis()).apply();
            return false;
        }
        if (first && !before.trim().isEmpty()) {
            java.io.File copy = old(c, home);
            copy.getParentFile().mkdirs();
            try (OutputStream o = new java.io.FileOutputStream(copy)) {
                o.write(Zwergenfile.bytes(before));
            }
        }
        try {
            write(c, file, safe);
            if (first && !read(c, file).equals(safe)) throw new IOException("Vergleich");
        } catch (IOException | RuntimeException e) {
            if (!first || before.trim().isEmpty()) throw e;
            prefs(c, home).edit().putLong(FAILED, System.currentTimeMillis()).apply();
            write(c, file, before);
            return false;
        }
        SharedPreferences.Editor e = prefs(c, home).edit().putBoolean("modern", true).remove(FAILED).remove("force").putLong("sizeAfter", safe.length());
        if (first && !before.trim().isEmpty()) e.putLong("sizeBefore", Zwergenfile.bytes(before).length).putLong("movedAt", java.time.LocalDate.now().toEpochDay()).putLong(MOVED, System.currentTimeMillis());
        e.apply();
        return true;
    }
}
