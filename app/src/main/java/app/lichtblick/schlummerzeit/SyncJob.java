package app.lichtblick.schlummerzeit;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Gleicht das gemeinsame Profil auch ab, wenn die App zu ist. Android erlaubt das höchstens alle 15 Minuten. */
public class SyncJob extends JobService {
    private static final int REGULAR = 1, SOON = 2;
    private static final long DELAY = 10_000;

    /** Regelmäßig, solange es ein gemeinsames Profil gibt. */
    static void plan(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!Sync.any(c)) {
            s.cancel(REGULAR);
            s.cancel(SOON);
        } else if (s.getPendingJob(REGULAR) == null) {
            s.schedule(new JobInfo.Builder(REGULAR, new ComponentName(c, SyncJob.class)).setPeriodic(JobInfo.getMinPeriodMillis()).setPersisted(true).build());
        }
    }

    /** Einmal kurz nach einer Änderung bei geschlossener App. */
    static void soon(Context c) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(SOON, new ComponentName(c, SyncJob.class)).setMinimumLatency(DELAY).setOverrideDeadline(6 * DELAY).build());
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        // Die offene App gleicht selbst ab und kennt den Stand auf dem Bildschirm.
        if (MainActivity.visible) return false;
        return Sync.run(this, null, () -> jobFinished(p, false));
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
    }
}
