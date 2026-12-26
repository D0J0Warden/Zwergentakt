package app.lichtblick.schlummerzeit;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.Toast;

/**
 * Hält die Kamera-LED an, auch wenn der Bildschirm aus ist, und schaltet sie nach Ablauf
 * des Timers ab. Läuft im selben Prozess wie die Oberfläche, daher genügen statische Felder.
 */
public class TorchService extends Service {
    private static final String ACTION_OFF = "off";
    private static final String CHANNEL = "light";

    static boolean on;
    /** Ende des Timers in SystemClock.elapsedRealtime(), 0 = kein Timer. */
    static long endsAt;
    static Runnable listener;

    private static int percent = 100;
    private static long duration;
    private static TorchService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private CameraManager camera;
    private String cameraId;
    private PowerManager.WakeLock wakeLock;
    private boolean seenOn;

    private final Runnable timeout = new Runnable() {
        @Override
        public void run() {
            finish();
        }
    };

    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(String id, boolean enabled) {
            if (!id.equals(cameraId)) return;
            // Direkt nach dem Anmelden kann noch der alte Zustand "aus" gemeldet werden.
            if (enabled) seenOn = true;
            else if (seenOn) finish();
        }

        @Override
        public void onTorchModeUnavailable(String id) {
            if (id.equals(cameraId) && seenOn) finish();
        }
    };

    static void turnOn(Context c, int percent, long duration) {
        TorchService.percent = percent;
        TorchService.duration = duration;
        c.startForegroundService(new Intent(c, TorchService.class));
    }

    static void turnOff(Context c) {
        c.startService(new Intent(c, TorchService.class).setAction(ACTION_OFF));
    }

    static void setPercent(int percent) {
        TorchService.percent = percent;
        if (instance != null && on) instance.applyTorch();
    }

    static void setDuration(long duration) {
        TorchService.duration = duration;
        if (instance != null && on) {
            instance.startTimer();
            instance.showNotification();
        }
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

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        camera = getSystemService(CameraManager.class);
        cameraId = findCamera(this);
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "schlummerzeit:light");
        wakeLock.setReferenceCounted(false);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, T.t("Licht an"), NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        boolean off = intent == null || ACTION_OFF.equals(intent.getAction());
        if (!off) endsAt = duration > 0 ? SystemClock.elapsedRealtime() + duration : 0;
        // Muss nach startForegroundService() immer kommen, sonst beendet Android die App.
        showNotification();
        if (off) {
            finish();
            return START_NOT_STICKY;
        }
        if (cameraId == null || !applyTorch()) {
            Toast.makeText(this, T.t("Die LED ist gerade nicht verfügbar. Schließe die Kamera und versuche es noch einmal."), Toast.LENGTH_LONG).show();
            finish();
            return START_NOT_STICKY;
        }
        if (!on) {
            on = true;
            camera.registerTorchCallback(torchCallback, handler);
        }
        startTimer();
        return START_NOT_STICKY;
    }

    private boolean applyTorch() {
        try {
            int max = maxLevel(this, cameraId);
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

    private void startTimer() {
        handler.removeCallbacks(timeout);
        if (duration > 0) {
            endsAt = SystemClock.elapsedRealtime() + duration;
            // Ohne WakeLock würde der Timer bei ausgeschaltetem Bildschirm stehen bleiben.
            wakeLock.acquire(duration + 10_000);
            handler.postDelayed(timeout, duration);
        } else {
            endsAt = 0;
            if (wakeLock.isHeld()) wakeLock.release();
        }
        notifyListener();
    }

    private void showNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, LightActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent off = PendingIntent.getService(this, 1,
                new Intent(this, TorchService.class).setAction(ACTION_OFF), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_torch)
                .setContentTitle(T.t("LED ist an"))
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, T.t("Ausschalten"), off).build());
        if (endsAt > 0) {
            b.setWhen(System.currentTimeMillis() + endsAt - SystemClock.elapsedRealtime())
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        startForeground(3, b.build());
    }

    private void finish() {
        cleanUp();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void cleanUp() {
        handler.removeCallbacks(timeout);
        camera.unregisterTorchCallback(torchCallback);
        if (on) {
            try {
                camera.setTorchMode(cameraId, false);
            } catch (CameraAccessException | RuntimeException ignored) {
                // Die Kamera gehört gerade einer anderen App, dann ist die LED schon aus.
            }
        }
        if (wakeLock.isHeld()) wakeLock.release();
        on = false;
        seenOn = false;
        endsAt = 0;
        notifyListener();
    }

    private static void notifyListener() {
        if (listener != null) listener.run();
    }

    @Override
    public void onDestroy() {
        cleanUp();
        instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
