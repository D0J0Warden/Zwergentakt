package app.zwergentakt;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Prüft einmal in der Woche, ob sich die amtlichen Quellen geändert haben. Übernommen wird nichts von allein:
 * Falsch gelesene Impf- oder Fieberangaben wären gefährlicher als ein Hinweis auf die geänderte Quelle.
 */
public class Sources extends JobService {
    /** An diesem Tag wurden die Inhalte der App zuletzt mit den Quellen verglichen. */
    static final String CHECKED = "2026-12-25";
    private static final int JOB = 3, LIMIT = 12_000_000;
    private static final long WEEK = 7 * SleepMath.DAY;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean running;

    static final class Source {
        final String key, name, url;
        /** Seite der App, die daraus stammt. */
        final int page;
        /** Nur diese Stellen zählen, null = der ganze Text. */
        final String only;

        Source(String key, String name, String url, int page) {
            this(key, name, url, page, null);
        }

        Source(String key, String name, String url, int page, String only) {
            this.only = only;
            this.key = key;
            this.name = name;
            this.url = url;
            this.page = page;
        }
    }

    static final Source[] ALL = {
            new Source("stiko", "Impfkalender der STIKO", Vaccines.URL, MainActivity.VACCINES),
            new Source("u", "U-Untersuchungen (G-BA)", Guide.CHECKUP_URL, MainActivity.CHECKUPS),
            new Source("rl", "Fassungen der Kinder-Richtlinie (G-BA)", Guide.RULES_URL, MainActivity.CHECKUPS, "Kinder-RL_[0-9A-Za-z_-]+\\.pdf"),
            new Source("safe", "Sicherer Babyschlaf (LGL Bayern)", Guide.SAFE, MainActivity.TIPS),
            new Source("sleep", "Schlaftipps (BIÖG)", Guide.SLEEP, MainActivity.TIPS),
            new Source("fever", "Fieber bei Kindern (BIÖG)", Guide.FEVER, MainActivity.TIPS),
            new Source("teeth", "Erste Zähne (BIÖG)", Teeth.URL, MainActivity.TEETH),
            new Source("milk", "Umgang mit Muttermilch (Stillkommission)", StockPage.SOURCE, MainActivity.STOCK),
            new Source("who", "Wachstumskurven (WHO)", Growth.URL, MainActivity.GROWTH),
            new Source("ill", "Wann zum Arzt (BIÖG)", Where.MUST, MainActivity.WHERE),
            new Source("where", "Anlaufstellen bei Krankheit (gesund.bund.de)", Where.URL, MainActivity.WHERE),
            new Source("weeks", "Hilfe nach der Geburt (gesund.bund.de)", Weeks.MIDWIFE_URL, MainActivity.WEEKS),
            new Source("office", "Checkliste nach der Geburt (familienportal.de)", Weeks.OFFICE_URL, MainActivity.WEEKS),
    };

    private static SharedPreferences prefs(Context c) {
        SharedPreferences p = c.getSharedPreferences("sources", Context.MODE_PRIVATE);
        // Eine neue Version mit frisch verglichenen Inhalten beginnt von vorn.
        if (!CHECKED.equals(p.getString("checked", ""))) p.edit().clear().putString("checked", CHECKED).putBoolean("off", p.getBoolean("off", false)).apply();
        return p;
    }

    static boolean on(Context c) {
        return !prefs(c).getBoolean("off", false);
    }

    static void turn(Context c, boolean on) {
        prefs(c).edit().putBoolean("off", !on).apply();
        plan(c);
    }

    static void plan(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!on(c)) s.cancel(JOB);
        else if (s.getPendingJob(JOB) == null) {
            s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Sources.class)).setPeriodic(WEEK).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).build());
        }
    }

    /** Letzte Prüfung, 0 = noch nie. */
    static long last(Context c) {
        return prefs(c).getLong("last", 0);
    }

    /** Seit wann die Quelle anders ist, 0 = unverändert. */
    static long changed(Context c, Source s) {
        return prefs(c).getLong("changed_" + s.key, 0);
    }

    static boolean reached(Context c, Source s) {
        return !prefs(c).getString("mark_" + s.key, "").isEmpty();
    }

    /** Geänderte Quellen, die noch niemand angesehen hat. */
    static List<Source> news(Context c) {
        List<Source> l = new ArrayList<>();
        for (Source s : ALL) if (changed(c, s) != 0 && !prefs(c).getBoolean("seen_" + s.key, false)) l.add(s);
        return l;
    }

    static void seen(Context c, Source s) {
        prefs(c).edit().putBoolean("seen_" + s.key, true).apply();
    }

    /** Auf dem Hauptthread aufrufen, end läuft danach ebenfalls dort. false, wenn schon eine Prüfung läuft. */
    static boolean check(Context context, Runnable end) {
        if (running) return false;
        running = true;
        Context c = context.getApplicationContext();
        SharedPreferences p = prefs(c);
        new Thread(() -> {
            SharedPreferences.Editor e = p.edit();
            boolean any = false;
            for (Source s : ALL) {
                try {
                    String now = load(s), before = p.getString("mark_" + s.key, "");
                    any = true;
                    if (now.isEmpty()) continue;
                    if (SourceMark.changed(before, now)) e.putLong("changed_" + s.key, System.currentTimeMillis()).putBoolean("seen_" + s.key, false);
                    e.putString("mark_" + s.key, now);
                } catch (IOException | RuntimeException x) {
                    // Nicht erreichbar sagt nichts über den Inhalt, nächste Woche wieder.
                }
            }
            if (any) e.putLong("last", System.currentTimeMillis());
            e.apply();
            MAIN.post(() -> {
                running = false;
                end.run();
            });
        }).start();
        return true;
    }

    private static String load(Source s) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(s.url).openConnection();
        try {
            h.setConnectTimeout(15_000);
            h.setReadTimeout(20_000);
            int status = h.getResponseCode();
            // Entfernt oder umgezogen: Oft gibt es dann eine neue Fassung an anderer Stelle.
            if (status == 404 || status == 410) return "gone";
            if (status != 200) throw new IOException("Status " + status);
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    if (out.size() > LIMIT) throw new IOException("zu groß");
                }
                byte[] body = out.toByteArray();
                return s.only == null ? SourceMark.of(body) : SourceMark.of(body, s.only);
            }
        } finally {
            h.disconnect();
        }
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        return on(this) && check(this, () -> jobFinished(p, false));
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
    }
}
