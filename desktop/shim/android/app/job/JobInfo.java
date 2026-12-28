package android.app.job;

import android.content.ComponentName;

public class JobInfo {
    public static final int NETWORK_TYPE_ANY = 1, NETWORK_TYPE_UNMETERED = 2;

    public static long getMinPeriodMillis() {
        return 900_000;
    }

    public long getIntervalMillis() {
        return 0;
    }

    public static final class Builder {
        public Builder(int id, ComponentName c) {}

        public Builder setPeriodic(long ms) {
            return this;
        }

        public Builder setPersisted(boolean on) {
            return this;
        }

        public Builder setRequiredNetworkType(int t) {
            return this;
        }

        public Builder setMinimumLatency(long ms) {
            return this;
        }

        public Builder setOverrideDeadline(long ms) {
            return this;
        }

        public JobInfo build() {
            return new JobInfo();
        }
    }
}
