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
 * Eine Datei fasst alle Kinder, die sich dieselben Personen teilen, siehe Circle. Jedes Handy behält alle Daten. Überschreiben sich zwei Handys, gleicht der nächste Lauf das aus.
 */
final class Sync {
    private static final int FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static final long EVERY = 60_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Die sichtbare Oberfläche, damit sie mit demselben Stand weiterarbeitet. */
    interface Host {
        /** null, solange gerade ein Dialog offen ist. */
        Store store();

        void synced(boolean changed);
    }

    private static final String OFFLINE = "Die gemeinsame Datei ist gerade nicht erreichbar.";
    /** Ab dieser Version verstehen Handys mehrere Kinder in einer Datei. */
    private static final int SEVERAL = 45;
    /** Ab dieser Version halten sich Handys an ihre Rolle. */
    private static final int ROLES = 46;
    private static boolean running;
    private static long lastRun;
    private static int lastRevision = -1;

    private Sync() {}

    private static SharedPreferences prefs(Context c, int id) {
        return c.getSharedPreferences(Children.file("family", id), Context.MODE_PRIVATE);
    }

    /** Das gewählte Kind. */
    private static SharedPreferences prefs(Context c) {
        return prefs(c, Children.active(c));
    }

    /** Einladungscode des gemeinsamen Profils, leer = Datei aus der Zeit vor der Verschlüsselung. */
    static String code(Context c, int id) {
        return prefs(c, id).getString("code", "");
    }

    static void code(Context c, int id, String code) {
        Keys.remember(c, code);
        for (int x : circle(c, id)) prefs(c, x).edit().putString("code", code).remove("locked").putString("problem", "").apply();
        lastRevision = -1;
    }

    /** Die Datei ist verschlüsselt und der passende Code fehlt. */
    static boolean locked(Context c, int id) {
        return prefs(c, id).getBoolean("locked", false);
    }

    static boolean active(Context c, int id) {
        return !prefs(c, id).getString("file", "").isEmpty();
    }

    static boolean active(Context c) {
        return active(c, Children.active(c));
    }

    static boolean any(Context c) {
        for (int id : Children.ids(c)) if (active(c, id)) return true;
        return false;
    }

    static String file(Context c, int id) {
        return prefs(c, id).getString("file", "");
    }

    /** Name der Datei zum Wiederfinden in Google Drive. */
    static String fileName(Context c, int id) {
        try (android.database.Cursor q = c.getContentResolver().query(Uri.parse(file(c, id)), new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0);
        } catch (RuntimeException e) {
            // Gerade nicht erreichbar.
        }
        return "Zwergentakt " + Children.name(c, id) + ".json";
    }

    /** Alle Kinder in derselben gemeinsamen Datei, ohne gemeinsames Profil nur dieses. */
    static List<Integer> circle(Context c, int id) {
        String file = file(c, id);
        if (file.isEmpty()) return new ArrayList<>(java.util.Collections.singletonList(id));
        return members(c, file);
    }

    static List<Integer> members(Context c, String file) {
        List<Integer> l = new ArrayList<>();
        for (int x : Children.ids(c)) if (file.equals(file(c, x))) l.add(x);
        return l;
    }

    /** Je gemeinsamer Datei das erste Kind. */
    static List<Integer> circles(Context c) {
        List<Integer> l = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int x : Children.ids(c)) if (active(c, x) && seen.add(file(c, x))) l.add(x);
        return l;
    }

    /** Namen der anderen Personen, leer = noch niemand dabei. */
    static String people(Context c, int id) {
        return String.join(", ", phones(c, id).people(self(c)));
    }

    /** Ob ein anderes Handy mit mehreren Kindern in einer Datei noch nichts anfangen kann. */
    static boolean older(Context c, int id) {
        return phones(c, id).older(self(c), SEVERAL);
    }

    /** Handys, die ihre Rolle noch nicht beachten. */
    static boolean unruly(Context c, int id) {
        return phones(c, id).older(self(c), ROLES);
    }

    /** Kennung und Name der anderen Handys. */
    static java.util.Map<String, String> names(Context c, int id) {
        return phones(c, id).names(self(c));
    }

    /** Rolle dieses Handys bei diesem Kind. */
    static int role(Context c, int id) {
        return prefs(c, id).getInt("role", Role.PARENT);
    }

    /** Name der eigenen Rolle, bei selbst angelegten so, wie er eingegeben wurde. */
    static String roleName(Context c, int id) {
        int role = role(c, id);
        return role == Role.OWN ? prefs(c, id).getString("roleName", "") : T.t(Role.NAMES[role]);
    }

    /** Ein Kinderhandy zeigt nur die einfache Ansicht, sobald es bei einem Kind diese Rolle hat. Selbst angelegte Rollen können das auch. */
    static boolean child(Context c) {
        for (int id : Children.ids(c)) if (role(c, id) == Role.CHILD || role(c, id) == Role.OWN && Rights.read(prefs(c, id).getString("rights", "")).plain) return true;
        return false;
    }

    /** Dieses Handy ist gerade erst der Einladung gefolgt und übernimmt die dafür vorgesehene Rolle. */
    static void fresh(Context c, int id) {
        prefs(c, id).edit().putBoolean("fresh", true).apply();
    }

    static String state(Context c) {
        return state(c, Children.active(c));
    }

    static String state(Context c, int id) {
        if (!active(c, id)) return T.t("Mehrere Eltern tragen in dasselbe Profil ein");
        String problem = prefs(c, id).getString("problem", "");
        if (!problem.isEmpty()) return problem;
        long last = prefs(c, id).getLong("last", 0);
        return last == 0 ? T.t("Eingeschaltet, noch nicht abgeglichen") : T.t("Zuletzt abgeglichen um {0} Uhr", Ui.clock(last));
    }

    /** Was den Abgleich gerade verhindert, sonst leer. */
    static String problem(Context c) {
        return active(c) ? prefs(c).getString("problem", "") : "";
    }

    /** Dasselbe für die Startseite: Kurz ohne Internet zu sein, ist dort noch keinen Hinweis wert. */
    static String blocked(Context c) {
        return blocked(c, Children.active(c));
    }

    static String blocked(Context c, int id) {
        String p = active(c, id) ? prefs(c, id).getString("problem", "") : "";
        return p.equals(OFFLINE) && System.currentTimeMillis() - prefs(c, id).getLong("last", 0) < SleepMath.DAY ? "" : p;
    }

    /** Kennung dieses Handys für die Liste der Versionen, zufällig und ohne Bezug zum Gerät. */
    private static String self(Context c) {
        SharedPreferences p = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        String id = p.getString("id", "");
        if (id.isEmpty()) {
            id = Long.toHexString(new java.security.SecureRandom().nextLong());
            p.edit().putString("id", id).apply();
        }
        return id;
    }

    private static Phones phones(Context c, int id) {
        return Phones.load(prefs(c, id).getString("phones", ""));
    }

    private static android.content.pm.PackageInfo app(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Hinweise zu Handys mit anderer Version, leer = keine. */
    static String versions(Context c) {
        return versions(c, Children.active(c));
    }

    static String versions(Context c, int id) {
        if (!active(c, id)) return "";
        android.content.pm.PackageInfo me = app(c);
        return String.join("\n", phones(c, id).different(self(c), me.versionCode, me.versionName, System.currentTimeMillis()));
    }

    static String list(Context c, int id) {
        return String.join("\n", phones(c, id).list(self(c)));
    }

    /** Kennung und Text der anderen Handys bei diesem Kind. */
    static java.util.Map<String, String> others(Context c, int id) {
        return phones(c, id).others(self(c), System.currentTimeMillis());
    }

    /** Ob andere Handys eine Sicherung haben, leer ohne gemeinsames Profil. */
    static String backups(Context c) {
        return active(c) ? phones(c, Children.active(c)).backups(self(c)) : "";
    }

    /** Entfernt Handys bei allen Kindern. Der nächste Abgleich gibt das weiter. */
    static void forget(Context c, List<String> ids) {
        for (int id : Children.ids(c)) {
            if (!active(c, id)) continue;
            Phones p = phones(c, id);
            p.remove(ids);
            prefs(c, id).edit().putString("phones", p.save()).apply();
        }
    }

    /** Öffnet mit einem Code, den dieses Handy schon kennt, sonst null. */
    static String known(Context c, String text) {
        for (String code : Keys.known(c)) {
            try {
                Vault.open(text, java.util.Collections.singleton(code), null);
                return code;
            } catch (JSONException | Vault.Locked e) {
                // Der nächste passt vielleicht.
            }
        }
        return null;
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
    static boolean taken(Context c, String file, String slot) {
        for (int x : members(c, file)) if (slot(c, x).equals(slot)) return true;
        return false;
    }

    /** Bis Version 3.14 gab es nur ein Kind je Datei und deshalb keinen Platz. */
    static String slot(Context c, int id) {
        return prefs(c, id).getString("slot", Circle.FIRST);
    }

    /** Verbindet ein Kind mit einem Platz in der Datei. */
    static void connect(Context c, int id, Uri file, String slot, String code) {
        List<Integer> others = members(c, file.toString());
        if (others.isEmpty()) {
            try {
                c.getContentResolver().takePersistableUriPermission(file, FLAGS);
            } catch (SecurityException e) {
                // In Google Drive nur als Betrachter freigegeben: Lesen genügt.
                c.getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        }
        SharedPreferences.Editor e = prefs(c, id).edit().clear().putString("file", file.toString()).putString("slot", slot).putString("code", code);
        if (!others.isEmpty()) e.putString("phones", prefs(c, others.get(0)).getString("phones", "")).putLong("last", prefs(c, others.get(0)).getLong("last", 0)).putInt("role", role(c, others.get(0))).putString("rights", prefs(c, others.get(0)).getString("rights", "")).putString("roleName", prefs(c, others.get(0)).getString("roleName", ""));
        e.apply();
        if (!code.isEmpty()) Keys.remember(c, code);
        if (!others.isEmpty()) Children.group(c, id, Children.group(c, others.get(0)));
        lastRevision = -1;
        SyncJob.plan(c);
    }

    /** Teilt ein weiteres Kind mit denselben Personen wie with. */
    static void add(Context c, int id, int with) {
        connect(c, id, Uri.parse(file(c, with)), Circle.newSlot(), code(c, with));
    }

    /** Trennt alle Kinder dieser Datei. Die Einträge bleiben. */
    static void leave(Context c, int id) {
        for (int x : circle(c, id)) stop(c, x);
    }

    /** Trennt ein Kind auf diesem Handy, die anderen in der Datei bleiben verbunden. */
    static void stop(Context c, int id) {
        String file = file(c, id);
        if (file.isEmpty()) return;
        java.util.Set<String> gone = ignored(c);
        gone.add(file + "\n" + slot(c, id));
        prefs(c, id).edit().clear().apply();
        Children.group(c, id, "");
        if (!members(c, file).isEmpty()) {
            ignored(c, gone);
            return;
        }
        welcome(c, file);
        SyncJob.plan(c);
        try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(file), FLAGS);
        } catch (SecurityException ignored) {
            // Das Recht war schon entzogen.
        }
    }

    /** Nach eigenen Änderungen gleich, sonst einmal in der Minute. */
    static boolean due(Context c) {
        return any(c) && (lastRevision != Store.revision || SystemClock.elapsedRealtime() - lastRun > EVERY);
    }

    /** Auf dem Hauptthread aufrufen. host == null arbeitet mit dem gespeicherten Stand. */
    static void run(Context context, Host host) {
        run(context, host, () -> {});
    }

    /** false, wenn nichts zu tun ist; sonst läuft danach end. */
    static boolean run(Context context, Host host, Runnable end) {
        Context c = context.getApplicationContext();
        if (running || !any(c)) return false;
        lastRun = SystemClock.elapsedRealtime();
        lastRevision = Store.revision;
        next(c, circles(c), host, end);
        return true;
    }

    /** Eine Datei nach der anderen. */
    private static void next(Context c, List<Integer> ids, Host host, Runnable end) {
        running = !ids.isEmpty();
        if (!running) {
            end.run();
            return;
        }
        new Run(c, file(c, ids.remove(0)), host, () -> next(c, ids, host, end)).start();
    }

    /** Abgleich einer Datei mit allen ihren Kindern. */
    private static final class Run {
        final Context c;
        final Host host;
        final String name;
        final Uri file;
        final Runnable after;

        Run(Context c, String name, Host host, Runnable after) {
            this.c = c;
            this.host = host;
            this.after = after;
            this.name = name;
            file = Uri.parse(name);
        }

        void start() {
            new Thread(() -> {
                try {
                    String text = read(c, file);
                    MAIN.post(() -> merge(text));
                } catch (IOException | RuntimeException e) {
                    MAIN.post(() -> done(OFFLINE, false));
                }
            }).start();
        }

        private void note(java.util.function.Consumer<SharedPreferences.Editor> change) {
            for (int x : members(c, name)) {
                SharedPreferences.Editor e = prefs(c, x).edit();
                change.accept(e);
                e.apply();
            }
        }

        private void merge(String text) {
            List<Integer> ids = members(c, name);
            // Inzwischen getrennt.
            if (ids.isEmpty()) {
                after.run();
                return;
            }
            int chosen = Children.active(c), id = ids.get(0);
            // Die Oberfläche zeigt nur das gewählte Kind.
            Store shown = host != null && ids.contains(chosen) ? host.store() : null;
            // Dialog offen oder inzwischen ein anderes Kind gewählt: beim nächsten Durchgang gleich noch einmal versuchen.
            if (host != null && ids.contains(chosen) && (shown == null || shown.id != chosen)) {
                lastRevision = -1;
                after.run();
                return;
            }
            long now = System.currentTimeMillis();
            Phones phones = phones(c, id);
            boolean sealed = Vault.sealed(text), changed = false;
            if (code(c, id).isEmpty() && sealed) {
                String other = known(c, text);
                if (other != null) code(c, id, other);
            }
            String key = code(c, id), plain, me = "";
            java.util.TreeMap<String, String> kids;
            StringBuilder wait = new StringBuilder();
            try {
                plain = sealed ? Vault.open(text, java.util.Collections.singleton(key), null) : text;
                phones.read(plain, now);
                kids = Circle.read(plain);
                for (java.util.Map.Entry<String, String> k : kids.entrySet()) {
                    if (taken(c, name, k.getKey()) || ignored(c).contains(name + "\n" + k.getKey())) continue;
                    if (Circle.match(c, k.getValue()) >= 0) {
                        // Zusammenführen lässt sich nicht zurücknehmen, das entscheidet ein Mensch.
                        String who = Circle.name(k.getValue());
                        wait.append(wait.length() == 0 ? "" : ", ").append(who.isEmpty() ? T.t("Kind") : who);
                        continue;
                    }
                    int fresh = Children.append(c);
                    connect(c, fresh, file, k.getKey(), key);
                    new Store(c, fresh).yieldProfile();
                    ids.add(fresh);
                    changed = true;
                }
                List<Store> stores = new ArrayList<>();
                for (int x : ids) {
                    Store store = shown != null && x == chosen ? shown : new Store(c, x);
                    String theirs = kids.get(slot(c, x));
                    if (theirs != null && store.merge(theirs)) {
                        changed = true;
                        ReminderReceiver.schedule(c, store);
                    }
                    stores.add(store);
                    me = store.me;
                }
                changed |= roles(stores);
                for (Store s : stores) kids.put(slot(c, s.id), s.share());
            } catch (Vault.Locked e) {
                note(x -> x.putBoolean("locked", true));
                done(T.t("Das gemeinsame Profil ist verschlüsselt. Bitte gib den Einladungscode ein."), false);
                return;
            } catch (JSONException e) {
                note(x -> x.putString("phones", phones.save()));
                // Nicht überschreiben: Es könnte eine fremde Datei oder der Stand einer neueren App sein.
                done("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.")
                        : T.t("Die gewählte Datei ist kein gemeinsames Profil."), false);
                return;
            }
            waiting(c, name, wait.toString());
            if (changed) {
                SleepWidget.update(c);
                // Diese Änderung kam aus der Datei und muss nicht gleich wieder hin.
                lastRevision = Store.revision;
            }
            android.content.pm.PackageInfo app = app(c);
            phones.me(self(c), me, app.versionCode, app.versionName, now / SleepMath.DAY * SleepMath.DAY, AutoBackup.saved(c));
            String share = Circle.write(kids), out = phones.attach(share);
            boolean same = phones.same(self(c), share, plain) && sealed == !key.isEmpty(), news = changed;
            if (!same) phones.wrote = now;
            note(x -> x.putString("phones", phones.save()).remove("locked"));
            if (same) {
                done("", news);
                return;
            }
            new Thread(() -> {
                String problem = "", safe = key.isEmpty() ? out : Vault.seal(Store.APP + Store.FAMILY, out, java.util.Collections.singletonList(Vault.code(key)));
                try (OutputStream o = c.getContentResolver().openOutputStream(file, "wt")) {
                    o.write(safe.getBytes("UTF-8"));
                } catch (IOException | RuntimeException e) {
                    // Wer nur ansehen darf, muss nicht schreiben können.
                    if (role(c, id) == Role.PARENT || role(c, id) == Role.CARER) problem = T.t("In die gemeinsame Datei lässt sich nicht schreiben. Braucht dein Konto das Recht zum Bearbeiten?");
                }
                String result = problem;
                MAIN.post(() -> done(result, news));
            }).start();
        }

        /** Übernimmt die Rolle dieses Handys. true, wenn sich etwas geändert hat. */
        private boolean roles(List<Store> stores) {
            String phone = self(c);
            Thing mine = null, next = null;
            for (Store s : stores) {
                Thing m = Role.of(s.things, phone), n = Role.of(s.things, Role.NEXT);
                if (m != null && (mine == null || m.mod > mine.mod)) mine = m;
                if (n != null && (next == null || n.mod > next.mod)) next = n;
            }
            Store first = stores.get(0);
            if (prefs(c, first.id).getBoolean("fresh", false) && mine == null && next != null && next.state != Role.PARENT) {
                mine = new Thing();
                mine.kind = Thing.ROLE;
                mine.id = Role.id(phone);
                mine.title = first.me;
                mine.state = next.state;
                mine.text = next.text;
                first.things.add(mine);
                first.write();
            }
            Thing own = null;
            if (mine != null && mine.state == Role.OWN) for (Store s : stores) if (own == null) own = Rights.of(s.things, mine.text);
            // Wurde die selbst angelegte Rolle gelöscht, bleibt das Ansehen.
            int role = mine == null ? Role.PARENT : mine.state == Role.OWN && own == null ? Role.VIEWER : mine.state;
            String name = own == null ? "" : own.title, rights = own == null ? "" : Rights.read(own.log).text();
            boolean news = false;
            for (Store s : stores) {
                news |= s.role != role || own != null && (s.rights == null || !s.rights.text().equals(rights));
                s.role = role;
                s.rights = own == null ? null : Rights.read(rights);
            }
            note(e -> e.putInt("role", role).putString("rights", rights).putString("roleName", name).remove("fresh"));
            return news;
        }

        private void done(String problem, boolean changed) {
            note(e -> {
                e.putString("problem", problem);
                if (problem.isEmpty()) e.putLong("last", System.currentTimeMillis());
            });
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
            return out.toString("UTF-8");
        }
    }
}
