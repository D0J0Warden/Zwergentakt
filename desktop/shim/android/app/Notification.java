package android.app;

import android.content.Context;
import android.graphics.drawable.Icon;

public class Notification {
    public static final int FLAG_INSISTENT = 4, FLAG_NO_CLEAR = 32, VISIBILITY_PUBLIC = 1, VISIBILITY_PRIVATE = 0, VISIBILITY_SECRET = -1;
    public static final String CATEGORY_ALARM = "alarm", CATEGORY_REMINDER = "reminder", CATEGORY_EVENT = "event", CATEGORY_STATUS = "status", CATEGORY_SERVICE = "service";
    public int flags;
    String title = "", text = "";
    PendingIntent click, full;
    boolean silent;

    public static class Action {
        public static final class Builder {
            public Builder(Icon i, CharSequence s, PendingIntent p) {}

            public Action build() {
                return new Action();
            }
        }
    }

    public abstract static class Style {}

    public static class BigTextStyle extends Style {
        CharSequence text = "";

        public BigTextStyle bigText(CharSequence s) {
            text = s;
            return this;
        }
    }

    public static class Builder {
        private final Notification n = new Notification();

        public Builder(Context c, String channel) {}

        public Builder setContentTitle(CharSequence s) {
            n.title = String.valueOf(s);
            return this;
        }

        public Builder setContentText(CharSequence s) {
            n.text = String.valueOf(s);
            return this;
        }

        public Builder setStyle(Style s) {
            if (s instanceof BigTextStyle) n.text = ((BigTextStyle) s).text.toString();
            return this;
        }

        public Builder setContentIntent(PendingIntent p) {
            n.click = p;
            return this;
        }

        public Builder setFullScreenIntent(PendingIntent p, boolean high) {
            n.full = p;
            return this;
        }

        public Builder setOngoing(boolean on) {
            n.silent = on && n.full == null;
            return this;
        }

        public Builder setSmallIcon(int id) {
            return this;
        }

        public Builder setColor(int c) {
            return this;
        }

        public Builder setAutoCancel(boolean on) {
            return this;
        }

        public Builder setCategory(String c) {
            return this;
        }

        public Builder setOnlyAlertOnce(boolean on) {
            return this;
        }

        public Builder setShowWhen(boolean on) {
            return this;
        }

        public Builder setWhen(long t) {
            return this;
        }

        public Builder setUsesChronometer(boolean on) {
            return this;
        }

        public Builder setChronometerCountDown(boolean on) {
            return this;
        }

        public Builder setTimeoutAfter(long ms) {
            return this;
        }

        public Builder setVisibility(int v) {
            return this;
        }

        public Builder addAction(Action a) {
            return this;
        }

        public Notification build() {
            return n;
        }
    }
}
