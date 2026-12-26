package app.lichtblick.schlummerzeit;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Spielt Einschlafgeräusche auch bei ausgeschaltetem Bildschirm, oder zählt nur den Timer für
 * eine andere App herunter. Am Ende holt sich der Dienst den Audiofokus, darauf pausiert die
 * andere App von selbst.
 */
public class SoundService extends Service {
    static final int NONE = -1, OTHER_APP = -2, FILE = -3;
    private static final String CHANNEL = "sound";
    private static final String ACTION_STOP = "stop";
    private static final long FADE = 30_000;

    /** Laufendes Geräusch, OTHER_APP oder NONE. */
    static int playing = NONE;
    /** Ende in SystemClock.elapsedRealtime(), 0 = ohne Timer. */
    static volatile long endsAt;
    static volatile float volume = 0.16f;
    static Runnable listener;

    /** Adresse und Titel der laufenden eigenen Musikdatei. */
    static String file = "", title = "";

    /** Selbst gestartet, kurz vor dem erwarteten Aufwachen. */
    private static boolean gentle;
    /** Beginn des langsamen Einblendens, 0 = gleich in voller Lautstärke. */
    private static volatile long rising;
    private static final long RISE = 120_000;

    private static int wanted;
    private static long duration;
    private static SoundService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::onTimeout;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private PowerManager.WakeLock wakeLock;
    private Player player;
    private android.media.MediaPlayer media;

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            // Lautsprecher oder Kopfhörer getrennt: nicht plötzlich am Handy weiterspielen.
            if (playing >= 0 || playing == FILE) finish();
        }
    };

    /** Lautstärke und Ausblenden der eigenen Musikdatei. */
    private final Runnable level = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            if (media == null) return;
            float v = volume;
            if (endsAt > 0) v *= Math.max(0, Math.min(1, (endsAt - SystemClock.elapsedRealtime()) / (float) FADE));
            media.setVolume(v, v);
            handler.postDelayed(this, 250);
        }
    };

    static void start(Context c, int what, long duration) {
        wanted = what;
        gentle = false;
        rising = 0;
        SoundService.duration = duration;
        c.startForegroundService(new Intent(c, SoundService.class));
    }

    static void startFile(Context c, Store.Video v, long duration) {
        file = v.file;
        title = v.title;
        start(c, FILE, duration);
    }

    /** Zwei Minuten lang immer etwas lauter. */
    static void startGently(Context c, int sound, long duration) {
        wanted = sound;
        gentle = true;
        rising = SystemClock.elapsedRealtime();
        SoundService.duration = duration;
        c.startForegroundService(new Intent(c, SoundService.class));
    }

    /** Das Baby ist wach: Was die App selbst gestartet hat, hört auf. */
    static void woke() {
        if (gentle && playing >= 0) stop();
    }

    static String name() {
        return playing >= 0 ? Synth.NAMES[playing] : playing == FILE ? title : "Timer für andere App";
    }

    static void stop() {
        if (instance != null) instance.finish();
    }

    /** Timer während der Wiedergabe neu stellen. */
    static void setDuration(long d) {
        if (instance == null || playing == NONE) return;
        if (playing == OTHER_APP && d == 0) {
            instance.finish();
            return;
        }
        duration = d;
        instance.startTimer();
        instance.showNotification();
    }

    static void setVolume(int percent) {
        // Quadratisch, weil das Ohr Lautstärke nicht linear wahrnimmt.
        volume = percent * percent / 10_000f;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        audio = getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes())
                .setOnAudioFocusChangeListener(change -> {
                    if (change == AudioManager.AUDIOFOCUS_LOSS && playing != OTHER_APP) finish();
                }, handler)
                .build();
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "schlummerzeit:sound");
        wakeLock.setReferenceCounted(false);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, T.t("Musik und Timer"), NotificationManager.IMPORTANCE_LOW));
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        boolean stop = intent == null || ACTION_STOP.equals(intent.getAction());
        if (!stop) {
            playing = wanted;
            endsAt = duration > 0 ? SystemClock.elapsedRealtime() + duration : 0;
        }
        // Muss nach startForegroundService() immer kommen, sonst beendet Android die App.
        showNotification();
        if (stop) {
            finish();
            return START_NOT_STICKY;
        }
        silence();
        if (playing == FILE) {
            audio.requestAudioFocus(focus);
            if (!openFile()) {
                android.widget.Toast.makeText(this, T.t("Diese Datei lässt sich nicht abspielen."), android.widget.Toast.LENGTH_LONG).show();
                finish();
                return START_NOT_STICKY;
            }
        }
        if (playing >= 0) {
            audio.requestAudioFocus(focus);
            player = new Player(new Synth(playing));
            player.start();
        }
        startTimer();
        return START_NOT_STICKY;
    }

    private boolean openFile() {
        media = new android.media.MediaPlayer();
        try {
            media.setAudioAttributes(attributes());
            media.setDataSource(this, android.net.Uri.parse(file));
            media.setLooping(true);
            media.setVolume(0, 0);
            media.setOnPreparedListener(m -> {
                m.start();
                level.run();
            });
            media.setOnErrorListener((m, what, extra) -> {
                android.widget.Toast.makeText(this, T.t("Diese Datei lässt sich nicht abspielen."), android.widget.Toast.LENGTH_LONG).show();
                finish();
                return true;
            });
            media.prepareAsync();
            return true;
        } catch (java.io.IOException | RuntimeException e) {
            return false;
        }
    }

    private void silence() {
        if (player != null) player.quit();
        player = null;
        if (media != null) media.release();
        media = null;
    }

    private void startTimer() {
        handler.removeCallbacks(timeout);
        endsAt = duration > 0 ? SystemClock.elapsedRealtime() + duration : 0;
        // Ohne WakeLock würden Ton und Timer bei ausgeschaltetem Bildschirm stehen bleiben.
        wakeLock.acquire(duration > 0 ? duration + 20_000 : 14 * 3_600_000L);
        if (duration > 0) handler.postDelayed(timeout, duration);
        notifyListener();
    }

    private void onTimeout() {
        if (playing == OTHER_APP) {
            // Pausetaste und Tonvorrang zusammen: Manche Apps achten nur auf eines davon.
            for (int action : new int[] {android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP}) {
                audio.dispatchMediaKeyEvent(new android.view.KeyEvent(action, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
            }
            audio.requestAudioFocus(focus);
            // Kurz halten, damit die andere App das Pausieren mitbekommt.
            handler.postDelayed(this::finish, 1500);
        } else {
            finish();
        }
    }

    private void showNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent off = PendingIntent.getService(this, 1,
                new Intent(this, SoundService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_day)
                .setContentTitle(T.t(name()))
                .setContentText(playing != OTHER_APP ? T.t("Schlummerzeit spielt") : T.t("Pausiert danach die Wiedergabe"))
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, T.t("Stopp"), off).build());
        if (endsAt > 0) {
            b.setWhen(System.currentTimeMillis() + endsAt - SystemClock.elapsedRealtime())
                    .setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
        }
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(1, b.build());
        }
    }

    private void finish() {
        cleanUp();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void cleanUp() {
        handler.removeCallbacksAndMessages(null);
        silence();
        audio.abandonAudioFocusRequest(focus);
        if (wakeLock.isHeld()) wakeLock.release();
        playing = NONE;
        endsAt = 0;
        notifyListener();
    }

    private static void notifyListener() {
        if (listener != null) listener.run();
    }

    @Override
    public void onDestroy() {
        cleanUp();
        unregisterReceiver(noisy);
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** Rechnet und spielt in einem eigenen Thread. */
    private static final class Player extends Thread {
        private final Synth synth;
        private volatile boolean quit;

        Player(Synth synth) {
            super("Klang");
            this.synth = synth;
        }

        void quit() {
            quit = true;
        }

        @Override
        public void run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            int min = AudioTrack.getMinBufferSize(Synth.RATE,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(attributes())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Synth.RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, Synth.RATE / 2))
                    .build();
            short[] block = new short[2048];
            float gain = 0;
            track.play();
            // Beim Stoppen kurz ausblenden, damit es nicht knackt.
            while (!quit || gain > 0.0005f) {
                float target = quit ? 0 : volume;
                if (rising > 0) {
                    float up = Math.min(1, (SystemClock.elapsedRealtime() - rising) / (float) RISE);
                    target *= up * up;
                }
                long end = endsAt;
                if (end > 0 && !quit) {
                    long left = end - SystemClock.elapsedRealtime();
                    if (left < FADE) target *= Math.max(0, left) / (float) FADE;
                }
                for (int i = 0; i < block.length; i++) {
                    gain += (target - gain) * 0.0004f;
                    block[i] = (short) (Math.max(-1, Math.min(1, synth.next() * gain)) * 32767);
                }
                if (track.write(block, 0, block.length) < 0) break;
            }
            track.stop();
            track.release();
        }
    }
}
