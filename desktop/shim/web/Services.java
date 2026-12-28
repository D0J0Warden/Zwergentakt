package web;

import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.app.job.JobScheduler;
import android.content.ClipboardManager;
import android.media.AudioManager;
import android.os.PowerManager;
import android.os.Vibrator;
import android.view.inputmethod.InputMethodManager;

/** Dienste von Android, die es im Browser in einfacher Form gibt. */
public final class Services {
    /** So alt gibt sich das nachgebaute Android aus: Neuere Wege der App braucht es hier nicht. */
    public static final int LEVEL = 26;
    private static final AlarmManager ALARMS = new AlarmManager();

    private Services() {}

    @SuppressWarnings("unchecked")
    public static <T> T get(Class<T> c) {
        Object o = c == AlarmManager.class ? ALARMS : c == NotificationManager.class ? new NotificationManager() : c == JobScheduler.class ? new JobScheduler()
                : c == ClipboardManager.class ? new ClipboardManager() : c == AudioManager.class ? new AudioManager() : c == PowerManager.class ? new PowerManager()
                : c == Vibrator.class ? new Vibrator() : c == KeyguardManager.class ? new KeyguardManager() : c == InputMethodManager.class ? new InputMethodManager() : c == android.hardware.camera2.CameraManager.class ? new android.hardware.camera2.CameraManager() : null;
        return (T) o;
    }
}
