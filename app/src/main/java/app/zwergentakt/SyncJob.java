package app.zwergentakt;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/**
 * Gleicht das gemeinsame Profil auch ab, wenn die App zu ist, etwa alle fünf Minuten. Regelmäßige Aufträge erlaubt Android höchstens alle 15 Minuten,
 * deshalb stellt jeder Lauf den nächsten. Reißt die Kette, knüpft der regelmäßige Auftrag sie neu. Ruht das Handy, streckt Android die Abstände.
 */
public class SyncJob extends JobService {
    /** Nummern gelten für die ganze App, 3 gehört Sources. */
    private static final int REGULAR = 1, SOON = 2, RETRY = 4;
    /** Zwei Nummern im Wechsel, weil Android einen Auftrag abbricht, der sich selbst neu stellt. */
    private static final int[] CHAIN = {5, 6};
    private static final long DELAY = 10_000;

    private static JobInfo.Builder job(Context c, int id) {
        return new JobInfo.Builder(id, new ComponentName(c, SyncJob.class));
    }

    /** Regelmäßig, solange es ein gemeinsames Profil gibt. */
    static void plan(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (!Sync.any(c)) {
            for (int id : new int[] {REGULAR, SOON, RETRY, CHAIN[0], CHAIN[1]}) s.cancel(id);
            return;
        }
        if (s.getPendingJob(REGULAR) == null) s.schedule(job(c, REGULAR).setPeriodic(JobInfo.getMinPeriodMillis()).setPersisted(true).build());
        if (s.getPendingJob(CHAIN[0]) == null && s.getPendingJob(CHAIN[1]) == null) next(c, CHAIN[0]);
    }

    private static void next(Context c, int id) {
        c.getSystemService(JobScheduler.class).schedule(job(c, id).setMinimumLatency(Sync.OFTEN).setOverrideDeadline(Sync.OFTEN + 6 * DELAY).setPersisted(true).build());
    }

    /** Einmal kurz nach einer Änderung bei geschlossener App. */
    static void soon(Context c) {
        c.getSystemService(JobScheduler.class).schedule(job(c, SOON).setMinimumLatency(DELAY).setOverrideDeadline(6 * DELAY).build());
    }

    /** Nach einem Funkloch gleich weiter, sobald es wieder Internet gibt, egal ob WLAN oder Mobilfunk. */
    private static void retry(Context c) {
        c.getSystemService(JobScheduler.class).schedule(job(c, RETRY).setMinimumLatency(DELAY).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        int id = p.getJobId();
        boolean timer = id == REGULAR || id == CHAIN[0] || id == CHAIN[1];
        if (id == REGULAR) plan(this);
        else if (timer && Sync.any(this)) next(this, id == CHAIN[0] ? CHAIN[1] : CHAIN[0]);
        // Der Auftrag nach dem Schließen: Inzwischen ist alles draußen.
        if (id == SOON && !Sync.unsent(this)) return false;
        // Die offene App gleicht selbst ab und kennt den Stand auf dem Bildschirm.
        if (MainActivity.visible || timer && Sync.recent(this)) return false;
        if (!timer || !MobileForm.metered(this)) return run(p);
        // Im Mobilfunk erst nachsehen, ob sich das Übertragen lohnt.
        new Thread(() -> {
            boolean spare = Sync.spare(this);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (spare || !run(p)) jobFinished(p, false);
            });
        }).start();
        return true;
    }

    private boolean run(JobParameters p) {
        return Sync.run(this, null, () -> {
            // Klappt auch das nicht, ist der regelmäßige Lauf wieder dran.
            if (p.getJobId() != RETRY && Sync.offline(this)) retry(this);
            jobFinished(p, false);
        });
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
    }
}
