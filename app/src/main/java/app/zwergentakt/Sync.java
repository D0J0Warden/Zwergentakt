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

/**
 * Gleicht mit einer Datei ab, die sich mehrere Eltern teilen, etwa in Google Drive. Ohne eigenen Server.
 * Jedes Kind hat seine eigene Datei. Jedes Handy behält alle Daten. Überschreiben sich zwei Handys, gleicht der nächste Lauf das aus.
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
        prefs(c, id).edit().putString("code", code).remove("locked").putString("problem", "").apply();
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
        if (!active(c)) return "";
        android.content.pm.PackageInfo me = app(c);
        return String.join("\n", phones(c, Children.active(c)).different(self(c), me.versionCode, me.versionName, System.currentTimeMillis()));
    }

    static String list(Context c) {
        return list(c, Children.active(c));
    }

    static String list(Context c, int id) {
        return String.join("\n", phones(c, id).list(self(c)));
    }

    /** Kennung und Text der anderen Handys beim gewählten Kind. */
    static java.util.Map<String, String> others(Context c) {
        return phones(c, Children.active(c)).others(self(c), System.currentTimeMillis());
    }

    /** Ob andere Handys eine Sicherung haben, leer ohne gemeinsames Profil. */
    static String backups(Context c) {
        return active(c) ? phones(c, Children.active(c)).backups(self(c)) : "";
    }

    /** Entfernt Handys bei allen Kindern. Der nächste Abgleich gibt das weiter. */
    static void forget(Context c, java.util.List<String> ids) {
        for (int id : Children.ids(c)) {
            if (!active(c, id)) continue;
            Phones p = phones(c, id);
            p.remove(ids);
            prefs(c, id).edit().putString("phones", p.save()).apply();
        }
    }

    /** Das Kind, zu dem diese Datei schon gehört, sonst -1. Zwei Kinder in einer Datei würden vermischt. */
    static int holder(Context c, Uri file) {
        for (int id : Children.ids(c)) if (file.toString().equals(prefs(c, id).getString("file", ""))) return id;
        return -1;
    }

    /** Code für ein neues gemeinsames Profil: derselbe wie bei Kindern mit demselben Profilnamen, dort sind es dieselben Personen. */
    static String newCode(Context c, int child) {
        String group = Children.group(c, child);
        if (!group.isEmpty()) for (int id : Children.ids(c)) {
            if (id != child && group.equals(Children.group(c, id)) && !locked(c, id) && !code(c, id).isEmpty()) return code(c, id);
        }
        return Vault.newCode();
    }

    /** Öffnet mit einem Code, den dieses Handy schon von einem anderen Kind kennt, sonst null. */
    private static String known(Context c, String text) {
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

    static void start(Context c, Uri file) {
        c.getContentResolver().takePersistableUriPermission(file, FLAGS);
        prefs(c).edit().clear().putString("file", file.toString()).apply();
        SyncJob.plan(c);
    }

    static void stop(Context c, int id) {
        String file = prefs(c, id).getString("file", "");
        if (file.isEmpty()) return;
        prefs(c, id).edit().clear().apply();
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
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (int id : Children.ids(c)) if (active(c, id)) ids.add(id);
        next(c, ids, host, end);
        return true;
    }

    /** Ein Kind nach dem anderen. */
    private static void next(Context c, java.util.List<Integer> ids, Host host, Runnable end) {
        running = !ids.isEmpty();
        if (!running) {
            end.run();
            return;
        }
        int id = ids.remove(0);
        // Die Oberfläche zeigt nur das gewählte Kind.
        Run r = new Run(c, id, id == Children.active(c) ? host : null, () -> next(c, ids, host, end));
        r.start();
    }

    /** Abgleich eines Kindes. */
    private static final class Run {
        final Context c;
        final int id;
        final Host host;
        final Uri file;
        final Runnable after;

        Run(Context c, int id, Host host, Runnable after) {
            this.c = c;
            this.id = id;
            this.host = host;
            this.after = after;
            file = Uri.parse(prefs(c, id).getString("file", ""));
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

        private boolean current() {
            return file.toString().equals(prefs(c, id).getString("file", ""));
        }

        private void merge(String text) {
            // Inzwischen getrennt oder andere Datei gewählt.
            if (!current()) {
                after.run();
                return;
            }
            Store store = host == null ? new Store(c, id) : host.store();
            // Dialog offen oder inzwischen ein anderes Kind gewählt: beim nächsten Durchgang gleich noch einmal versuchen.
            if (store == null || store.id != id) {
                lastRevision = -1;
                after.run();
                return;
            }
            long now = System.currentTimeMillis();
            Phones phones = phones(c, id);
            String code = code(c, id);
            if (code.isEmpty() && Vault.sealed(text)) {
                String other = known(c, text);
                if (other != null) {
                    code(c, id, other);
                    code = other;
                }
            }
            String key = code;
            boolean changed, sealed = Vault.sealed(text);
            String plain;
            try {
                plain = sealed ? Vault.open(text, java.util.Collections.singleton(code), null) : text;
                phones.read(plain, now);
                // Eine leere Datei wurde gerade erst angelegt.
                changed = !plain.trim().isEmpty() && store.merge(plain);
            } catch (Vault.Locked e) {
                prefs(c, id).edit().putBoolean("locked", true).apply();
                done(T.t("Das gemeinsame Profil ist verschlüsselt. Bitte gib den Einladungscode ein."), false);
                return;
            } catch (JSONException e) {
                prefs(c, id).edit().putString("phones", phones.save()).apply();
                // Nicht überschreiben: Es könnte eine fremde Datei oder der Stand einer neueren App sein.
                done("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.")
                        : T.t("Die gewählte Datei ist kein gemeinsames Profil."), false);
                return;
            }
            if (changed) {
                ReminderReceiver.schedule(c, store);
                SleepWidget.update(c);
                // Diese Änderung kam aus der Datei und muss nicht gleich wieder hin.
                lastRevision = Store.revision;
            }
            android.content.pm.PackageInfo me = app(c);
            phones.me(self(c), store.me, me.versionCode, me.versionName, now / SleepMath.DAY * SleepMath.DAY, AutoBackup.saved(c));
            String share = store.share(), out = phones.attach(share);
            boolean same = phones.same(self(c), share, plain) && sealed == !code.isEmpty();
            if (!same) phones.wrote = now;
            prefs(c, id).edit().putString("phones", phones.save()).remove("locked").apply();
            if (same) {
                done("", changed);
                return;
            }
            new Thread(() -> {
                String problem = "", safe = key.isEmpty() ? out : Vault.seal(Store.APP + Store.FAMILY, out, java.util.Collections.singletonList(Vault.code(key)));
                try (OutputStream o = c.getContentResolver().openOutputStream(file, "wt")) {
                    o.write(safe.getBytes("UTF-8"));
                } catch (IOException | RuntimeException e) {
                    problem = T.t("In die gemeinsame Datei lässt sich nicht schreiben. Braucht dein Konto das Recht zum Bearbeiten?");
                }
                String result = problem;
                MAIN.post(() -> done(result, changed));
            }).start();
        }

        private void done(String problem, boolean changed) {
            if (current()) {
                SharedPreferences.Editor e = prefs(c, id).edit().putString("problem", problem);
                if (problem.isEmpty()) e.putLong("last", System.currentTimeMillis());
                e.apply();
            }
            after.run();
            if (host != null) host.synced(changed);
        }
    }

    private static String read(Context c, Uri file) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(file)) {
            if (in == null) throw new IOException("leer");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }
}
