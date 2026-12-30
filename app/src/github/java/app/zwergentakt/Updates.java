package app.zwergentakt;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.util.Arrays;

/**
 * Nur in der Fassung von GitHub: sieht zu den Zeiten aus Checks nach einer neuen Version, auch im Mobilfunk. Von selbst lädt sie nur im WLAN, installiert wird auf einen Tipp.
 * Android nimmt ein Update nur an, wenn es mit demselben Schlüssel signiert ist wie die installierte App.
 */
public class Updates extends JobService {
    /** Hängt an jedem Release, siehe release.sh. Anders als die Schnittstelle von GitHub hat sie keine Grenze je Internetadresse, und im Mobilfunk teilen sich viele Handys eine. */
    private static final String STAND = "https://github.com/D0J0Warden/Zwergentakt/releases/latest/download/stand.json";
    /** Nur für Releases, an denen stand.json noch fehlt. */
    private static final String LATEST = "https://api.github.com/repos/D0J0Warden/Zwergentakt/releases/latest";
    static final String FROM = "https://github.com/D0J0Warden/Zwergentakt/releases/download/";
    /** Nummern gelten für die ganze App, siehe SyncJob und Sources. */
    private static final int JOB = 7, NEXT = 8, LOAD = 10;
    /** Bis zu zehn Minuten später, damit nicht alle Handys im selben Moment bei GitHub anfragen. */
    private static final int SPREAD = 600_000;
    private static final String HINT = "Höchstens zweimal am Tag, für Updates und Notfall-Patch. Es kann einige Minuten später werden. Hatte das Handy da kein Internet oder schlief die App, holt sie es nach.";
    private static final String ABOUT = "Unterwegs braucht das Nachsehen nur wenige Kilobyte. Eine neue Version lädt die App von selbst nur im WLAN, und zwar langsam, damit das Internet für alle frei bleibt. Installiert wird erst, wenn du es antippst. GitHub sieht dabei wie bei jedem Aufruf die IP-Adresse, Einträge werden nicht übertragen.";
    private static final int LIMIT = 100_000_000;
    /** Höchstens so viele Bytes in der Sekunde. Eine Version ist damit in etwa 12 Sekunden da. */
    private static final int SPEED = 500_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean running;

    /** Ergebnis einer Prüfung. */
    private static final int NONE = 0, READY = 1, FAILED = 2, WAITS = 3;

    interface Result {
        void done(int result);
    }

    static boolean here() {
        return true;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    private static boolean on(Context c) {
        return prefs(c).getBoolean("on", false);
    }

    private static void turn(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).putBoolean("asked", true).apply();
        plan(c);
    }

    /** Von selbst sucht die App erst, wenn jemand Ja gesagt hat. Gefragt wird einmal. */
    private static void offer(MainActivity a) {
        new Popup(a).setTitle(T.t("Updates von GitHub"))
                .setMessage(T.t("Soll Zwergentakt einmal am Tag nach einer neuen Version sehen? {0} Ändern kannst du das jederzeit unter „Einstellungen“, „Handy und Geräte“.", T.t(ABOUT)))
                .setNegativeButton(T.t("Nein"), (d, w) -> answer(a, false)).setPositiveButton(T.t("Ja"), (d, w) -> answer(a, true)).show();
    }

    private static void answer(MainActivity a, boolean on) {
        turn(a, on);
        a.render();
    }

    static void plan(Context c) {
        Rescue.plan(c);
        schedule(c, false);
        // Manche Handys halten Aufgaben im Hintergrund an, dann holt das Öffnen der App es nach. Ist GitHub gestört, höchstens einmal in der Stunde.
        long now = System.currentTimeMillis();
        if (!due(c) || Math.abs(now - prefs(c).getLong("tried", 0)) < SleepMath.DAY / 24) return;
        prefs(c).edit().putLong("tried", now).apply();
        check(c, false, result -> {
            if ((result == READY || result == WAITS) && c instanceof MainActivity && MainActivity.visible) ((MainActivity) c).render();
        });
    }

    private static boolean due(Context c) {
        return on(c) && ChecksForm.due(c, prefs(c).getLong("looked", 0));
    }

    /** Eine Aufgabe für die nächste Uhrzeit, gemeinsam für Updates und Notfall-Patch. */
    private static void schedule(Context c, boolean changed) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!on(c)) s.cancel(LOAD);
        boolean waits = false;
        for (int id : new int[] {JOB, NEXT}) {
            JobInfo old = s.getPendingJob(id);
            // Bis 5.7 lief die Prüfung alle 24 Stunden ohne feste Uhrzeit.
            if (old != null && (changed || old.isPeriodic() || !on(c) && !Rescue.on(c))) s.cancel(id);
            else waits |= old != null;
        }
        if (!on(c) && !Rescue.on(c)) return;
        long now = System.currentTimeMillis(), slot = Checks.next(now, ChecksForm.times(c), ZoneId.systemDefault()), planned = prefs(c).getLong("slot", 0);
        // Eine verstrichene Aufgabe wartet noch auf Internet. Eine andere Zeit heißt, dass sich die Zeitzone geändert hat.
        if (!waits || planned > now && planned != slot) {
            s.cancel(NEXT);
            schedule(c, JOB);
        }
    }

    private static void schedule(Context c, int id) {
        long now = System.currentTimeMillis(), slot = Checks.next(now, ChecksForm.times(c), ZoneId.systemDefault());
        prefs(c).edit().putLong("slot", slot).apply();
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(id, new ComponentName(c, Updates.class)).setMinimumLatency(slot - now + (long) (Math.random() * SPREAD))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    /** Eine neuere Version, die noch nicht geladen ist, sonst leer. */
    private static String waiting(Context c) {
        String v = prefs(c).getString("news", "");
        return !v.isEmpty() && !ready(c) && Version.compare(v, name(c)) > 0 ? v : "";
    }

    private static String megabytes(Context c) {
        return String.valueOf(Math.max(1, Math.round(prefs(c).getLong("size", 0) / 1e6)));
    }

    private static File file(Context c) {
        return new File(c.getCacheDir(), "update.apk");
    }

    /** Eine neuere Version ist geladen und geprüft. */
    private static boolean ready(Context c) {
        int code = prefs(c).getInt("code", 0);
        if (code == 0) return false;
        if (code > installed(c) && file(c).exists()) return true;
        // Inzwischen installiert, oder Android hat den Zwischenspeicher geleert.
        file(c).delete();
        prefs(c).edit().remove("code").remove("version").apply();
        return false;
    }

    private static int installed(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static String name(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static void family(MainActivity a, LinearLayout page, int home) {
        Rescue.family(a, page, home);
    }

    /** Ganz oben auf „Heute“. */
    /** Grund, wenn eine Funktion von außen angehalten ist, siehe Switches. */
    static String paused(Context c, String key) {
        return Rescue.paused(c, key);
    }

    static void urgent(MainActivity a) {
        Rescue.card(a);
    }

    static void card(MainActivity a) {
        if (ready(a)) a.card(T.t("Zwergentakt {0} ist da", prefs(a).getString("version", "")), T.t("Tippe, um das Update zu installieren. Eure Einträge bleiben erhalten."), () -> install(a));
        else if (!waiting(a).isEmpty()) a.card(T.t("Zwergentakt {0} ist da", waiting(a)), T.t("Die App lädt sie von selbst im WLAN. Tippe, um sie jetzt zu laden ({0} MB).", megabytes(a)), () -> fetch(a));
        else if (!prefs(a).getBoolean("asked", false)) a.card(T.t("Updates automatisch laden?"), T.t("Tippe, um zu wählen, ob Zwergentakt neue Versionen selbst von GitHub holt."), () -> offer(a));
    }

    static void settings(MainActivity a, LinearLayout box) {
        Rescue.settings(a, box);
        box.addView(Look.heading(a, "🆕", T.t("Updates von GitHub")), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Täglich nachsehen"), T.t("Aus")}, on(a) ? 0 : 1, i -> answer(a, i == 0)), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t(ABOUT), 14, Ui.DIM), Ui.full(a, 6));
        if (ready(a)) box.addView(Ui.button(a, T.t("Version {0} installieren", prefs(a).getString("version", "")), true, v -> install(a)), Ui.full(a, 8));
        else if (!waiting(a).isEmpty()) box.addView(Ui.button(a, T.t("Version {0} jetzt laden ({1} MB)", waiting(a), megabytes(a)), true, v -> fetch(a)), Ui.full(a, 8));
        else box.addView(Ui.button(a, "🔄  " + T.t("Jetzt nach Updates sehen"), false, v -> {
            a.toast(T.t("Sieht bei GitHub nach …"));
            check(a, false, result -> {
                if (a.isFinishing()) return;
                a.toast(result == READY ? T.t("Eine neue Version ist geladen.") : result == WAITS ? T.t("Zwergentakt {0} ist da", waiting(a)) : result == NONE ? T.t("Du hast schon die neueste Version.") : T.t("Das hat nicht geklappt. Versuche es später noch einmal."));
                a.render();
            });
        }), Ui.full(a, 8));
        if (on(a) || Rescue.on(a)) ChecksForm.show(a, box, HINT, () -> schedule(a, true));
    }

    // ---------------------------------------------------------------- Laden

    /** Auf einen Tipp, auch im Mobilfunk. */
    private static void fetch(MainActivity a) {
        a.toast(T.t("Das Update wird geladen …"));
        check(a, true, result -> {
            if (a.isFinishing()) return;
            if (result == READY) install(a);
            else if (result == FAILED) a.toast(T.t("Das hat nicht geklappt. Versuche es später noch einmal."));
            a.render();
        });
    }

    /** Ohne always lädt sie im Mobilfunk nichts, sondern wartet auf das nächste WLAN. */
    private static void check(Context context, boolean always, Result end) {
        if (running) return;
        running = true;
        Context c = context.getApplicationContext();
        new Thread(() -> {
            int result;
            try {
                result = look(c, always);
            } catch (IOException | JSONException | RuntimeException e) {
                result = ready(c) ? READY : FAILED;
            }
            int r = result;
            MAIN.post(() -> {
                running = false;
                end.done(r);
            });
        }).start();
    }

    private static JSONObject read(String url) throws IOException, JSONException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        load(url, out, 2_000_000);
        return new JSONObject(out.toString("UTF-8"));
    }

    /** Neueste Version mit Größe und Prüfsumme ihrer APK, null solange keine APK daran hängt. */
    private static JSONObject latest() throws IOException, JSONException {
        try {
            return read(STAND);
        } catch (FileNotFoundException e) {
            JSONObject release = read(LATEST);
            String version = Version.of(release.getString("tag_name"));
            JSONArray assets = release.getJSONArray("assets");
            for (int i = 0; i < assets.length(); i++) {
                JSONObject x = assets.getJSONObject(i);
                String digest = x.optString("digest");
                if (x.getString("name").equals("Zwergentakt-" + version + ".apk") && digest.startsWith("sha256:")) {
                    return new JSONObject().put("version", version).put("size", x.getLong("size")).put("sha256", digest.substring(7));
                }
            }
            return null;
        }
    }

    private static int look(Context c, boolean always) throws IOException, JSONException {
        JSONObject o = latest();
        prefs(c).edit().putLong("looked", System.currentTimeMillis()).apply();
        if (o == null) return NONE;
        String version = Version.of(o.getString("version")), sum = o.getString("sha256");
        if (!sum.matches("[0-9a-f]{64}")) throw new IOException("Prüfsumme fehlt");
        if (Version.compare(version, name(c)) <= 0) return NONE;
        if (ready(c) && version.equals(prefs(c).getString("version", ""))) return READY;
        prefs(c).edit().putString("news", version).putLong("size", o.getLong("size")).apply();
        if (!always && MobileForm.metered(c)) {
            if (on(c)) c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(LOAD, new ComponentName(c, Updates.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
            return WAITS;
        }
        int code = fetch(c, address(version), sum, file(c));
        prefs(c).edit().putInt("code", code).putString("version", version).apply();
        return READY;
    }

    static String address(String version) {
        return FROM + "V" + version + "/Zwergentakt-" + version + ".apk";
    }

    /** Lädt eine APK und behält sie nur, wenn Prüfsumme, App, Version und Unterschrift stimmen. Liefert ihren Versionscode. */
    static int fetch(Context c, String url, String sum, File target) throws IOException {
        File part = new File(target.getPath() + ".part");
        try {
            String got;
            try (OutputStream out = new FileOutputStream(part)) {
                got = load(url, out, LIMIT);
            }
            if (!sum.equals(got)) throw new IOException("unvollständig");
            PackageInfo p = c.getPackageManager().getPackageArchiveInfo(part.getPath(), signed());
            if (p == null || !p.packageName.equals(c.getPackageName()) || p.versionCode <= installed(c)) throw new IOException("passt nicht");
            PackageInfo mine;
            try {
                mine = c.getPackageManager().getPackageInfo(c.getPackageName(), signed());
            } catch (PackageManager.NameNotFoundException e) {
                throw new IOException(e);
            }
            Signature[] a = signers(mine), b = signers(p);
            if (a == null || a.length == 0 || !Arrays.equals(a, b)) throw new IOException("fremde Unterschrift");
            if (!part.renameTo(target)) throw new IOException("voll");
            return p.versionCode;
        } finally {
            part.delete();
        }
    }

    @SuppressWarnings("deprecation")
    private static int signed() {
        return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signers(PackageInfo p) {
        return Build.VERSION.SDK_INT < 28 ? p.signatures : p.signingInfo == null ? null : p.signingInfo.getApkContentsSigners();
    }

    /** Lädt höchstens mit SPEED und liefert die SHA-256-Summe. */
    static String load(String url, OutputStream out, int limit) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(15_000);
            h.setReadTimeout(30_000);
            if (h.getResponseCode() == 404) throw new FileNotFoundException(url);
            if (h.getResponseCode() != 200) throw new IOException("Status " + h.getResponseCode());
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[32768];
                long sum = 0, start = System.nanoTime();
                for (int n; (n = in.read(b)) > 0; ) {
                    if ((sum += n) > limit) throw new IOException("zu groß");
                    d.update(b, 0, n);
                    out.write(b, 0, n);
                    long early = sum * 1000 / SPEED - (System.nanoTime() - start) / 1_000_000;
                    if (early > 0) Thread.sleep(early);
                }
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(String.format("%02x", x));
            return s.toString();
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        } finally {
            h.disconnect();
        }
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        int id = p.getJobId();
        if (id == JOB || id == NEXT) {
            // Eine laufende Aufgabe kann sich nicht selbst neu ansetzen, deshalb wechseln sich zwei Nummern ab.
            schedule(this, id == JOB ? NEXT : JOB);
            Runnable updates = () -> {
                if (due(this) && !running) check(this, false, result -> jobFinished(p, false));
                else jobFinished(p, false);
            };
            if (Rescue.due(this)) Rescue.check(this, updates);
            else updates.run();
            return true;
        }
        if (id == Rescue.LOAD) {
            Rescue.check(this, () -> jobFinished(p, false));
            return true;
        }
        if (!on(this) || running) return false;
        check(this, false, result -> jobFinished(p, false));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        // Reißt das WLAN beim Laden ab, versucht Android es im nächsten wieder.
        return p.getJobId() == LOAD;
    }

    // ---------------------------------------------------------------- Installieren

    private static void install(MainActivity a) {
        if (!ready(a)) {
            a.render();
            return;
        }
        if (!allowed(a)) return;
        a.toast(T.t("Das Update wird installiert. Öffne Zwergentakt danach wieder."));
        Context c = a.getApplicationContext();
        new Thread(() -> {
            try {
                Rescue.save(c);
                commit(c, file(c));
            } catch (IOException | RuntimeException e) {
                MAIN.post(() -> failed(c));
            }
        }).start();
    }

    /** Darf die App Updates installieren? Sonst erklärt sie, wo man das erlaubt. */
    static boolean allowed(MainActivity a) {
        if (a.getPackageManager().canRequestPackageInstalls()) return true;
        new Popup(a).setTitle(T.t("Einmal erlauben"))
                    .setMessage(T.t("Android fragt, ob Zwergentakt Apps installieren darf. Das braucht die App nur für ihre eigenen Updates von GitHub. Schalte es auf der nächsten Seite ein, geh zurück und tippe noch einmal auf das Update."))
                    .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                        } catch (ActivityNotFoundException e) {
                            a.toast(T.t("Das lässt sich hier nicht öffnen."));
                        }
                    }).show();
        return false;
    }

    static void commit(Context c, File file) throws IOException {
        PackageInstaller all = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        // Ab Android 12 darf eine App sich selbst ohne weitere Rückfrage aktualisieren.
        if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = all.createSession(p);
        try (PackageInstaller.Session s = all.openSession(id)) {
            try (InputStream in = new FileInputStream(file); OutputStream out = s.openWrite("app", 0, file.length())) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            // Android trägt das Ergebnis ein, deshalb muss sich der Auftrag ändern lassen. Er zeigt fest auf diese App.
            PendingIntent answer = PendingIntent.getBroadcast(c, id, new Intent(c, Answer.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
            s.commit(answer.getIntentSender());
        }
    }

    static void failed(Context c) {
        android.widget.Toast.makeText(c, T.t("Das Update ließ sich nicht installieren. Du kannst die Datei auch auf GitHub laden."), android.widget.Toast.LENGTH_LONG).show();
    }

    /** Was Android zur Installation meldet. */
    public static class Answer extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (!MainActivity.visible) {
                    // Aus dem Hintergrund darf und soll kein Fenster aufgehen.
                    c.getPackageManager().getPackageInstaller().abandonSession(i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0));
                    Rescue.asks(c);
                } else if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                if (MainActivity.visible) failed(c);
                else Rescue.asks(c);
            }
        }
    }
}
