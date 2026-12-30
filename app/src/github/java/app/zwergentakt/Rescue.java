package app.zwergentakt;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Notfall-Patch, nur in der Fassung von GitHub: Für schwere Fehler steht in release/notfall.json, welche Version hilft.
 * Die App liest diese kleine Datei zu den Zeiten aus Checks, lädt die Version im WLAN und installiert sie, sobald niemand die App benutzt
 * und Android das ohne Rückfrage erlaubt. Sonst genügt ein Tipp. Gewöhnliche Updates bleiben davon unberührt und freiwillig.
 */
final class Rescue {
    private static final String NOTICE = "https://raw.githubusercontent.com/D0J0Warden/Zwergentakt/main/release/notfall.json",
            HALT = "https://raw.githubusercontent.com/D0J0Warden/Zwergentakt/main/release/schalter.json", CHANNEL = "rescue";
    /** Nummern gelten für die ganze App, siehe SyncJob und Sources. */
    static final int LOAD = 9;
    private static final int NOTE = 90_000, RED = 0xFF7A1F2B;
    private static final String ABOUT = "Nur für schwere Fehler: Zwergentakt liest jeden Tag bei GitHub zwei winzige Dateien, auch im Mobilfunk. In der einen kann stehen, dass eine fehlerhafte Funktion bis zur Lösung angehalten wird. Steht in der anderen ein Notfall-Patch, lädt die App ihn im WLAN, sichert vorher alle Einträge und installiert ihn von selbst, wenn Android das erlaubt. GitHub sieht dabei die IP-Adresse, Einträge werden nicht übertragen.";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean running;

    private Rescue() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("rescue", Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return prefs(c).getBoolean("on", true);
    }

    static File file(Context c) {
        return new File(c.getCacheDir(), "notfall.apk");
    }

    private static File backup(Context c) {
        return new File(c.getFilesDir(), "vor-update.json");
    }

    /** Der Hinweis, wenn er diese Version betrifft, sonst null. */
    private static Notice open(Context c) {
        Notice n = notice(c);
        return n != null && n.hits(Updates.name(c)) ? n : null;
    }

    private static Notice notice(Context c) {
        try {
            return on(c) ? Notice.of(prefs(c).getString("notice", "{}")) : null;
        } catch (JSONException | RuntimeException e) {
            return null;
        }
    }

    /** Grund, wenn die Funktion in dieser Version angehalten ist, sonst leer. */
    static String paused(Context c, String key) {
        String s = prefs(c).getString("halt", "{}");
        return s.length() < 5 || !on(c) ? "" : Halt.reason(s, key, Updates.name(c), T.lang);
    }

    private static boolean loaded(Context c, Notice n) {
        return n.version.equals(prefs(c).getString("loaded", "")) && file(c).exists();
    }

    static boolean due(Context c) {
        return on(c) && ChecksForm.due(c, prefs(c).getLong("checked", 0));
    }

    static void plan(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!on(c)) {
            s.cancel(LOAD);
            c.getSystemService(NotificationManager.class).cancel(NOTE);
            return;
        }
        if (open(c) == null) c.getSystemService(NotificationManager.class).cancel(NOTE);
        // Manche Handys halten Aufgaben im Hintergrund an, dann holt das Öffnen der App es nach.
        if (due(c) && Math.abs(System.currentTimeMillis() - prefs(c).getLong("tried", 0)) > SleepMath.DAY / 24) {
            // Ist GitHub gestört, soll nicht jedes Öffnen eine neue Anfrage schicken.
            prefs(c).edit().putLong("tried", System.currentTimeMillis()).apply();
            Notice before = open(c);
            check(c, () -> {
                Notice now = open(c);
                if (now != null && before == null && c instanceof MainActivity && MainActivity.visible) ((MainActivity) c).render();
            });
        }
    }

    private static JobInfo.Builder job(Context c, int id) {
        return new JobInfo.Builder(id, new ComponentName(c, Updates.class)).setPersisted(true);
    }

    // ---------------------------------------------------------------- Anzeige

    static void card(MainActivity a) {
        String done = prefs(a).getString("done", "");
        if (!done.isEmpty() && Version.compare(Updates.name(a), done) >= 0) {
            a.card(T.t("Notfall-Patch {0} ist installiert", done), T.t("{0} Eure Einträge sind unverändert. Tippe, um diesen Hinweis zu schließen.", prefs(a).getString("why", "")), () -> {
                prefs(a).edit().remove("done").remove("why").apply();
                a.render();
            });
        }
        Notice n = open(a);
        if (n == null) return;
        a.card(T.t("Wichtig: Notfall-Patch {0}", n.version), n.reason(T.lang) + " " + T.t("Tippe, um ihn zu installieren. Vorher sichert die App alle Einträge."), () -> install(a), RED);
    }

    /** Handys der Familie, denen der Notfall-Patch noch fehlt. */
    static void family(MainActivity a, LinearLayout page, int home) {
        Notice n = notice(a);
        if (n == null) return;
        for (String who : Sync.behind(a, home, n::hits)) page.addView(Ui.text(a, T.t("{0}: Der Notfall-Patch {1} fehlt noch. Bitte dort aktualisieren.", who, n.version), 15, Ui.ACCENT), Ui.full(a, 4));
    }

    static void settings(MainActivity a, LinearLayout box) {
        box.addView(Look.heading(a, "🛟", T.t("Notfall-Patch")), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, on(a) ? 0 : 1, i -> {
            prefs(a).edit().putBoolean("on", i == 0).apply();
            Updates.plan(a);
            a.render();
        }), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t(ABOUT), 14, Ui.DIM), Ui.full(a, 6));
        File old = backup(a);
        if (!old.exists()) return;
        String day = Instant.ofEpochMilli(old.lastModified()).atZone(ZoneId.systemDefault()).format(T.date("d.M.yyyy"));
        box.addView(Ui.button(a, T.t("Einträge von vor dem Update öffnen ({0})", day), false, v -> {
            try {
                VaultForm.unlock(a, read(old), text -> BackupForm.open(a, text));
            } catch (IOException e) {
                a.toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
            }
        }), Ui.full(a, 8));
    }

    private static void notify(Context c, Notice n) {
        if (MainActivity.visible) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, T.t("Notfall-Patch"), NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String text = n.reason(T.lang) + " " + T.t("Öffne Zwergentakt und tippe auf „Heute“ auf den roten Hinweis.");
        nm.notify(NOTE, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_day).setContentTitle(T.t("Wichtig: Notfall-Patch {0}", n.version)).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, NOTE, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
    }

    // ---------------------------------------------------------------- Ablauf

    /** Lesen, im WLAN laden und wenn möglich gleich installieren. */
    static void check(Context context, Runnable end) {
        Context c = context.getApplicationContext();
        if (running || !on(c)) {
            end.run();
            return;
        }
        running = true;
        new Thread(() -> {
            try {
                // Beide Dateien sind unabhängig, ein Fehler in der einen hält die andere nicht auf.
                ByteArrayOutputStream halt = new ByteArrayOutputStream();
                Updates.load(HALT, halt, 20_000);
                Halt.check(halt.toString("UTF-8"));
                prefs(c).edit().putString("halt", halt.toString("UTF-8")).apply();
            } catch (IOException | JSONException | RuntimeException e) {
                // Bis zum nächsten Lauf bleibt es, wie es war.
            }
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                Updates.load(NOTICE, out, 20_000);
                String text = out.toString("UTF-8");
                Notice.of(text);
                prefs(c).edit().putString("notice", text).putLong("checked", System.currentTimeMillis()).apply();
                Notice n = open(c);
                if (n == null) file(c).delete();
                else if (!loaded(c, n) && MobileForm.metered(c)) c.getSystemService(JobScheduler.class).schedule(job(c, LOAD).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).build());
                else if (!loaded(c, n)) fetch(c, n);
            } catch (IOException | JSONException | RuntimeException e) {
                // Beim nächsten Lauf oder beim nächsten Öffnen der App wieder.
            }
            MAIN.post(() -> {
                running = false;
                Notice n = open(c);
                if (n != null && !silently(c, n)) notify(c, n);
                end.run();
            });
        }).start();
    }

    private static void fetch(Context c, Notice n) throws IOException {
        Updates.fetch(c, Updates.address(n.version), n.sum, file(c));
        prefs(c).edit().putString("loaded", n.version).apply();
    }

    /** Ohne Tipp nur, wenn Android es erlaubt und gerade niemand die App benutzt. */
    private static boolean silently(Context c, Notice n) {
        if (Build.VERSION.SDK_INT < 31 || !loaded(c, n) || n.version.equals(prefs(c).getString("asks", "")) || !c.getPackageManager().canRequestPackageInstalls() || busy()) return false;
        start(c, n);
        return true;
    }

    /** Ein Update beendet die App. Klänge, Nachtlicht, Videos und ein laufender Abgleich gehen vor. */
    private static boolean busy() {
        ActivityManager.RunningAppProcessInfo i = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(i);
        return MainActivity.visible || i.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND || Sounds.playing != Sounds.NONE || Torch.on || Sync.running();
    }

    /** Auf einen Tipp, auch im Mobilfunk. */
    private static void install(MainActivity a) {
        Notice n = open(a);
        if (n == null) {
            a.render();
            return;
        }
        if (!Updates.allowed(a)) return;
        if (loaded(a, n)) {
            a.toast(T.t("Das Update wird installiert. Öffne Zwergentakt danach wieder."));
            start(a.getApplicationContext(), n);
            return;
        }
        if (running) return;
        running = true;
        a.toast(T.t("Der Notfall-Patch wird geladen …"));
        Context c = a.getApplicationContext();
        new Thread(() -> {
            boolean ok = true;
            try {
                fetch(c, n);
            } catch (IOException | RuntimeException e) {
                ok = false;
            }
            boolean done = ok;
            MAIN.post(() -> {
                running = false;
                if (done) start(c, n);
                else android.widget.Toast.makeText(c, T.t("Das hat nicht geklappt. Versuche es später noch einmal."), android.widget.Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private static void start(Context c, Notice n) {
        new Thread(() -> {
            try {
                save(c);
                prefs(c).edit().putString("done", n.version).putString("why", n.reason(T.lang)).commit();
                Updates.commit(c, file(c));
            } catch (IOException | RuntimeException e) {
                MAIN.post(() -> Updates.failed(c));
            }
        }).start();
    }

    /** Android will gefragt werden, die App ist aber nicht offen. Künftig wartet dieser Patch auf einen Tipp. */
    static void asks(Context c) {
        Notice n = open(c);
        if (n == null) return;
        prefs(c).edit().putString("asks", n.version).apply();
        notify(c, n);
    }

    /** Kopie aller Einträge, verschlossen wie jede Sicherung. Bleibt im geschützten Bereich der App bis zum nächsten Update. */
    static void save(Context c) throws IOException {
        File part = new File(c.getFilesDir(), "vor-update.part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(Zwergenfile.bytes(Keys.seal(c, Children.backup(c))));
            out.getFD().sync();
        }
        if (!part.renameTo(backup(c))) throw new IOException("voll");
    }

    private static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return Zwergenfile.text(out.toByteArray());
        }
    }
}
