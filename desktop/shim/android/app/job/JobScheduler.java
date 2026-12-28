package android.app.job;

import java.util.Collections;
import java.util.List;

/** Den Abgleich macht im Browser die offene Seite. */
public class JobScheduler {
    public int schedule(JobInfo i) {
        return 1;
    }

    public void cancel(int id) {}

    public JobInfo getPendingJob(int id) {
        return null;
    }

    public List<JobInfo> getAllPendingJobs() {
        return Collections.emptyList();
    }
}
