package app.zwergentakt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

/**
 * Die Kamera-LED als Nachtlicht. Ausgeschaltet wird sie nach Ablauf des Timers von einem Wecker.
 * Android lässt sie an, solange der Prozess der App lebt. Beendet Android ihn, geht sie aus.
 * Bewusst ohne Dienst im Vordergrund, denn dafür verlangt Google Play eine eigene Erklärung mit Video.
 */
final class Torch {
    private static final String CHANNEL = "light";
    private static final int NOTE = 3;

    static boolean on;
    /** Ende des Timers in SystemClock.elapsedRealtime(), 0 = kein Timer. */
    static long endsAt;
    static Runnable listener;

    private static int percent = 100;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Context app;
    private static CameraManager camera;
    private static String cameraId;
    private static boolean seenOn;

    private static final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(String id, boolean enabled) {
            if (!id.equals(cameraId)) return;
            // Direkt nach dem Anmelden kann noch der alte Zustand "aus" gemeldet werden.
            if (enabled) seenOn = true;
            else if (seenOn) turnOff();
        }

        @Override
        public void onTorchModeUnavailable(String id) {
            if (id.equals(cameraId) && seenOn) turnOff();
        }
    };

    private Torch() {}

    /** Einmal beim Start des Prozesses. Die LED ist dann sicher aus, eine alte Benachrichtigung muss weg. */
    static void prepare(Context c) {
        app = c.getApplicationContext();
        app.getSystemService(NotificationManager.class).cancel(NOTE);
    }

    static void turnOn(Context c, int percent, long duration) {
        Torch.percent = percent;
        camera = app.getSystemService(CameraManager.class);
        cameraId = findCamera(app);
        if (cameraId == null || !applyTorch()) {
            Toast.makeText(c, T.t("Die LED ist gerade nicht verfügbar. Schließe die Kamera und versuche es noch einmal."), Toast.LENGTH_LONG).show();
            return;
        }
        if (!on) {
            on = true;
            camera.registerTorchCallback(torchCallback, handler);
        }
        setDuration(duration);
    }

    static void turnOff() {
        if (!on) return;
        camera.unregisterTorchCallback(torchCallback);
        try {
            camera.setTorchMode(cameraId, false);
        } catch (CameraAccessException | RuntimeException ignored) {
            // Die Kamera gehört gerade einer anderen App, dann ist die LED schon aus.
        }
        on = false;
        seenOn = false;
        endsAt = 0;
        OffReceiver.cancel(app, OffReceiver.TORCH);
        app.getSystemService(NotificationManager.class).cancel(NOTE);
        notifyListener();
    }

    static void setPercent(int percent) {
        Torch.percent = percent;
        if (on) applyTorch();
    }

    static void setDuration(long duration) {
        if (!on) return;
        endsAt = duration > 0 ? SystemClock.elapsedRealtime() + duration : 0;
        if (duration > 0) OffReceiver.at(app, OffReceiver.TORCH, endsAt);
        else OffReceiver.cancel(app, OffReceiver.TORCH);
        showNotification();
        notifyListener();
    }

    /** Kamera mit LED, bevorzugt die Rückseite; null, wenn es keine gibt. */
    static String findCamera(Context c) {
        CameraManager m = c.getSystemService(CameraManager.class);
        String fallback = null;
        try {
            for (String id : m.getCameraIdList()) {
                CameraCharacteristics info = m.getCameraCharacteristics(id);
                if (!Boolean.TRUE.equals(info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) continue;
                Integer facing = info.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) return id;
                if (fallback == null) fallback = id;
            }
        } catch (CameraAccessException | RuntimeException e) {
            return fallback;
        }
        return fallback;
    }

    /** Anzahl der LED-Helligkeitsstufen; 1 bedeutet nicht dimmbar. */
    static int maxLevel(Context c, String id) {
        if (Build.VERSION.SDK_INT < 33 || id == null) return 1;
        try {
            Integer max = c.getSystemService(CameraManager.class).getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
            return max == null ? 1 : Math.max(1, max);
        } catch (CameraAccessException | RuntimeException e) {
            return 1;
        }
    }

    static int levelFor(int percent, int max) {
        return Math.max(1, Math.min(max, Math.round(percent * max / 100f)));
    }

    private static boolean applyTorch() {
        try {
            int max = maxLevel(app, cameraId);
            if (Build.VERSION.SDK_INT >= 33 && max > 1) {
                camera.turnOnTorchWithStrengthLevel(cameraId, levelFor(percent, max));
            } else {
                camera.setTorchMode(cameraId, true);
            }
            return true;
        } catch (CameraAccessException | RuntimeException e) {
            return false;
        }
    }

    private static void showNotification() {
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, T.t("Licht an"), NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = new Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_torch)
                .setContentTitle(T.t("LED ist an"))
                .setContentIntent(PendingIntent.getActivity(app, 0, new Intent(app, LightActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, T.t("Ausschalten"), OffReceiver.now(app, OffReceiver.TORCH)).build());
        if (endsAt > 0) {
            long left = endsAt - SystemClock.elapsedRealtime();
            b.setWhen(System.currentTimeMillis() + left)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setTimeoutAfter(left + 5000);
        }
        nm.notify(NOTE, b.build());
    }

    private static void notifyListener() {
        if (listener != null) listener.run();
    }
}
