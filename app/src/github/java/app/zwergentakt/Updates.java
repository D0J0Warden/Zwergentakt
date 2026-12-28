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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Nur in der Fassung von GitHub: sieht einmal am Tag nach einer neuen Version, lädt sie im WLAN und installiert sie auf einen Tipp.
 * Android nimmt ein Update nur an, wenn es mit demselben Schlüssel signiert ist wie die installierte App.
 */
public class Updates extends JobService {
    private static final String LATEST = "https://api.github.com/repos/D0J0Warden/Zwergentakt/releases/latest";
    static final String FROM = "https://github.com/D0J0Warden/Zwergentakt/releases/download/";
    /** Nummern gelten für die ganze App, siehe SyncJob und Sources. */
    private static final int JOB = 7;
    private static final String ABOUT = "Zwergentakt lädt eine neue Version nur im WLAN und installiert sie erst, wenn du es antippst. GitHub sieht dabei wie bei jedem Aufruf die IP-Adresse, Einträge werden nicht übertragen.";
    private static final int LIMIT = 100_000_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean running;

    /** Ergebnis einer Prüfung. */
    private static final int NONE = 0, READY = 1, FAILED = 2;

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
        new AlertDialog.Builder(a).setTitle(T.t("Updates von GitHub"))
                .setMessage(T.t("Soll Zwergentakt einmal am Tag nach einer neuen Version sehen? {0} Ändern kannst du das jederzeit unter „Einstellungen“, „Handy und Geräte“.", T.t(ABOUT)))
                .setNegativeButton(T.t("Nein"), (d, w) -> answer(a, false)).setPositiveButton(T.t("Ja"), (d, w) -> answer(a, true)).show();
    }

    private static void answer(MainActivity a, boolean on) {
        turn(a, on);
        a.render();
    }

    static void plan(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        Rescue.plan(c);
        if (!on(c)) s.cancel(JOB);
        else if (s.getPendingJob(JOB) == null) {
            s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Updates.class)).setPeriodic(SleepMath.DAY).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
        }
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
    static void urgent(MainActivity a) {
        Rescue.card(a);
    }

    static void card(MainActivity a) {
        if (ready(a)) a.card(T.t("Zwergentakt {0} ist da", prefs(a).getString("version", "")), T.t("Tippe, um das Update zu installieren. Eure Einträge bleiben erhalten."), () -> install(a));
        else if (!prefs(a).getBoolean("asked", false)) a.card(T.t("Updates automatisch laden?"), T.t("Tippe, um zu wählen, ob Zwergentakt neue Versionen selbst von GitHub holt."), () -> offer(a));
    }

    static void settings(MainActivity a, LinearLayout box) {
        Rescue.settings(a, box);
        box.addView(Ui.text(a, T.t("Updates von GitHub"), 16, Ui.TEXT), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Täglich nachsehen"), T.t("Aus")}, on(a) ? 0 : 1, i -> turn(a, i == 0)), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t(ABOUT), 14, Ui.DIM), Ui.full(a, 6));
        if (ready(a)) box.addView(Ui.button(a, T.t("Version {0} installieren", prefs(a).getString("version", "")), true, v -> install(a)), Ui.full(a, 8));
        else box.addView(Ui.button(a, T.t("Jetzt nach Updates sehen"), false, v -> {
            a.toast(T.t("Sieht bei GitHub nach …"));
            check(a, result -> {
                if (a.isFinishing()) return;
                a.toast(result == READY ? T.t("Eine neue Version ist geladen.") : result == NONE ? T.t("Du hast schon die neueste Version.") : T.t("Das hat nicht geklappt. Versuche es später noch einmal."));
                a.render();
            });
        }), Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Laden

    private static void check(Context context, Result end) {
        if (running) return;
        running = true;
        Context c = context.getApplicationContext();
        new Thread(() -> {
            int result;
            try {
                result = ready(c) && !newer(c) ? READY : fetch(c);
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

    private static JSONObject latest() throws IOException, JSONException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        load(LATEST, out, 2_000_000);
        return new JSONObject(out.toString("UTF-8"));
    }

    /** Auf GitHub liegt schon wieder etwas Neueres als das Geladene. */
    private static boolean newer(Context c) throws IOException, JSONException {
        return !Version.of(latest().getString("tag_name")).equals(prefs(c).getString("version", ""));
    }

    private static int fetch(Context c) throws IOException, JSONException {
        JSONObject release = latest();
        String version = Version.of(release.getString("tag_name"));
        if (Version.compare(version, name(c)) <= 0) return NONE;
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject x = assets.getJSONObject(i);
            String url = x.getString("browser_download_url");
            if (!url.startsWith(FROM) || !url.endsWith(".apk")) continue;
            String digest = x.optString("digest");
            int code = fetch(c, url, digest.startsWith("sha256:") ? digest.substring(7) : "", file(c));
            prefs(c).edit().putInt("code", code).putString("version", version).apply();
            return READY;
        }
        // Die Version ist angelegt, aber die App hängt noch nicht daran.
        return NONE;
    }

    /** Lädt eine APK und behält sie nur, wenn Prüfsumme, App, Version und Unterschrift stimmen. Liefert ihren Versionscode. */
    static int fetch(Context c, String url, String sum, File target) throws IOException {
        File part = new File(target.getPath() + ".part");
        try {
            String got;
            try (OutputStream out = new FileOutputStream(part)) {
                got = load(url, out, LIMIT);
            }
            if (!sum.isEmpty() && !sum.equals(got)) throw new IOException("unvollständig");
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

    /** Liefert die SHA-256-Summe. */
    static String load(String url, OutputStream out, int limit) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(15_000);
            h.setReadTimeout(30_000);
            if (h.getResponseCode() != 200) throw new IOException("Status " + h.getResponseCode());
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[32768];
                long sum = 0;
                for (int n; (n = in.read(b)) > 0; ) {
                    if ((sum += n) > limit) throw new IOException("zu groß");
                    d.update(b, 0, n);
                    out.write(b, 0, n);
                }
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
        if (p.getJobId() == Rescue.DAILY || p.getJobId() == Rescue.LOAD) {
            Rescue.check(this, () -> jobFinished(p, false));
            return true;
        }
        if (!on(this) || running) return false;
        check(this, result -> jobFinished(p, false));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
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
        new AlertDialog.Builder(a).setTitle(T.t("Einmal erlauben"))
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
