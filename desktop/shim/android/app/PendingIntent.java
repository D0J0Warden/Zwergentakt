package android.app;

import android.content.Context;
import android.content.Intent;

import web.Stage;

public final class PendingIntent {
    public static final int FLAG_IMMUTABLE = 1 << 26, FLAG_UPDATE_CURRENT = 1 << 27, FLAG_CANCEL_CURRENT = 1 << 28, FLAG_NO_CREATE = 1 << 29;
    private final Intent i;
    private final boolean page;
    public final String key;

    private PendingIntent(Intent i, int code, boolean page) {
        this.i = i;
        this.page = page;
        key = code + "|" + page + "|" + i.key();
    }

    public static PendingIntent getActivity(Context c, int code, Intent i, int flags) {
        return new PendingIntent(i, code, true);
    }

    public static PendingIntent getBroadcast(Context c, int code, Intent i, int flags) {
        return new PendingIntent(i, code, false);
    }

    public void send() {
        if (page) Stage.start(i, -1);
        else Stage.send(i);
    }
}
