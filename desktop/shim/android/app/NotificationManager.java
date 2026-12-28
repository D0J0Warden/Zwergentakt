package android.app;

import web.Js;

public class NotificationManager {
    public static final int IMPORTANCE_LOW = 2, IMPORTANCE_DEFAULT = 3, IMPORTANCE_HIGH = 4;

    public boolean areNotificationsEnabled() {
        return Js.canNotify();
    }

    public boolean canUseFullScreenIntent() {
        return true;
    }

    public void createNotificationChannel(NotificationChannel c) {}

    public void deleteNotificationChannel(String id) {}

    public void cancel(int id) {
        Js.unnotify("n" + id);
    }

    public void notify(int id, Notification n) {
        // Ein Wecker füllt das ganze Fenster, wie auf dem Handy.
        if (n.full != null) n.full.send();
        // Laufende Anzeigen braucht es nicht, die App ist ja offen.
        if (n.silent) return;
        Js.notify(n.title, n.text, "n" + id, () -> {
            if (n.click != null) n.click.send();
        });
    }
}
