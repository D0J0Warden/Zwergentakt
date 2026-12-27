package app.zwergentakt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;

/**
 * Spielt Einschlafgeräusche und eigene Musik, solange die App zu sehen ist, oder zählt den Timer für eine
 * andere App herunter. Der Timer läuft über einen Wecker von Android und braucht die App dafür nicht.
 * Bewusst ohne Dienst im Vordergrund, denn dafür verlangt Google Play eine eigene Erklärung mit Video.
 */
final class Sounds {
    static final int NONE = -1, OTHER_APP = -2, FILE = -3;
    private static final String CHANNEL = "sound";
    /** Benachrichtigung und Einstellungsdatei des Timers für andere Apps. */
    private static final int NOTE = 1;
    private static final String PREFS = "timer", END = "end";
    private static final long FADE = 30_000;

    /** Laufendes Geräusch, OTHER_APP oder NONE. */
    static int playing = NONE;
    /** Ende in SystemClock.elapsedRealtime(), 0 = ohne Timer. */
    static volatile long endsAt;
    static volatile float volume = 0.16f;
    static Runnable listener;
    /** Die sichtbare Seite. Ihr Bildschirm bleibt an, solange etwas aus der App spielt. */
    static android.view.Window window;

    /** Adresse und Titel der laufenden eigenen Musikdatei. */
    static String file = "", title = "";

    /** Selbst gestartet, kurz vor dem erwarteten Aufwachen. */
    private static boolean gentle;
    /** Beginn des langsamen Einblendens, 0 = gleich in voller Lautstärke. */
    private static volatile long rising;
    private static final long RISE = 120_000;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Runnable timeout = Sounds::stop;
    private static Context app;
    private static AudioFocusRequest focus;
    private static Player player;
    private static android.media.MediaPlayer media;

    private static final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            // Lautsprecher oder Kopfhörer getrennt: nicht plötzlich am Handy weiterspielen.
            if (own()) stop();
        }
    };

    private Sounds() {}

    /** Lautstärke und Ausblenden der eigenen Musikdatei. */
    private static final Runnable level = new Runnable() {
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

    /** Einmal beim Start des Prozesses. Ein laufender Timer für eine andere App zählt weiter. */
    static void prepare(Context c) {
        app = c.getApplicationContext();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes())
                .setOnAudioFocusChangeListener(change -> {
                    if (change == AudioManager.AUDIOFOCUS_LOSS && own()) stop();
                }, handler)
                .build();
        app.registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        long end = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(END, 0);
        if (end <= SystemClock.elapsedRealtime()) return;
        playing = OTHER_APP;
        endsAt = end;
        // Nach „Beenden erzwingen“ hat Android den Wecker vergessen.
        OffReceiver.at(app, OffReceiver.PAUSE, end);
        handler.postDelayed(timeout, end - SystemClock.elapsedRealtime() + 5000);
    }

    /** Läuft etwas aus dieser App? Das hört auf, sobald sie nicht mehr zu sehen ist. */
    static boolean own() {
        return playing >= 0 || playing == FILE;
    }

    static void start(Context c, int what, long duration) {
        rising = 0;
        gentle = false;
        begin(what, duration);
    }

    static void startFile(Context c, Store.Video v, long duration) {
        file = v.file;
        title = v.title;
        start(c, FILE, duration);
    }

    /** Zwei Minuten lang immer etwas lauter. */
    static void startGently(int sound, long duration) {
        rising = SystemClock.elapsedRealtime();
        gentle = true;
        begin(sound, duration);
    }

    private static void begin(int what, long duration) {
        end();
        playing = what;
        if (what == FILE && !openFile()) {
            stop();
            android.widget.Toast.makeText(app, T.t("Diese Datei lässt sich nicht abspielen."), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        if (what != OTHER_APP) audio().requestAudioFocus(focus);
        if (what >= 0) {
            player = new Player(new Synth(what));
            player.start();
        }
        startTimer(duration);
    }

    private static AudioManager audio() {
        return app.getSystemService(AudioManager.class);
    }

    /** Das Baby ist wach: Was die App selbst gestartet hat, hört auf. */
    static void woke() {
        if (gentle && playing >= 0) stop();
    }

    static String name() {
        return playing >= 0 ? Synth.NAMES[playing] : playing == FILE ? title : "Timer für andere App";
    }

    static void stop() {
        end();
        notifyListener();
    }

    /** Timer während der Wiedergabe neu stellen. */
    static void setDuration(long d) {
        if (playing == NONE) return;
        if (playing == OTHER_APP && d == 0) stop();
        else startTimer(d);
    }

    static void setVolume(int percent) {
        // Quadratisch, weil das Ohr Lautstärke nicht linear wahrnimmt.
        volume = percent * percent / 10_000f;
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    }

    private static boolean openFile() {
        media = new android.media.MediaPlayer();
        try {
            media.setAudioAttributes(attributes());
            media.setDataSource(app, android.net.Uri.parse(file));
            media.setLooping(true);
            media.setVolume(0, 0);
            media.setOnPreparedListener(m -> {
                m.start();
                level.run();
            });
            media.setOnErrorListener((m, what, extra) -> {
                android.widget.Toast.makeText(app, T.t("Diese Datei lässt sich nicht abspielen."), android.widget.Toast.LENGTH_LONG).show();
                stop();
                return true;
            });
            media.prepareAsync();
            return true;
        } catch (java.io.IOException | RuntimeException e) {
            return false;
        }
    }

    private static void silence() {
        if (player != null) player.quit();
        player = null;
        if (media != null) media.release();
        media = null;
    }

    private static void startTimer(long duration) {
        handler.removeCallbacks(timeout);
        endsAt = duration > 0 ? SystemClock.elapsedRealtime() + duration : 0;
        if (playing == OTHER_APP) {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(END, endsAt).apply();
            OffReceiver.at(app, OffReceiver.PAUSE, endsAt);
            showNotification();
        } else if (duration > 0) {
            handler.postDelayed(timeout, duration);
        }
        notifyListener();
    }

    /** Der Timer für die andere App ist abgelaufen. done folgt, wenn sie das Pausieren mitbekommen hat. */
    static void pauseOther(Runnable done) {
        // Pausetaste und Tonvorrang zusammen: Manche Apps achten nur auf eines davon.
        for (int action : new int[] {KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
            audio().dispatchMediaKeyEvent(new KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PAUSE));
        }
        audio().requestAudioFocus(focus);
        // Eigener Handler, denn end() räumt den anderen leer. Inzwischen kann ein Geräusch gestartet sein.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!own()) stop();
            done.run();
        }, 1500);
    }

    /** Nach einem Neustart des Handys läuft kein Timer mehr. */
    static void forget() {
        if (playing == OTHER_APP) stop();
    }

    private static void showNotification() {
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, T.t("Musik und Timer"), NotificationManager.IMPORTANCE_LOW));
        long left = endsAt - SystemClock.elapsedRealtime();
        nm.notify(NOTE, new Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_day)
                .setContentTitle(T.t(name()))
                .setContentText(T.t("Pausiert danach die Wiedergabe"))
                .setContentIntent(PendingIntent.getActivity(app, 0, new Intent(app, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .setWhen(System.currentTimeMillis() + left)
                .setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .setTimeoutAfter(left + 5000)
                .addAction(new Notification.Action.Builder(null, T.t("Stopp"), OffReceiver.now(app, OffReceiver.STOP)).build())
                .build());
    }

    private static void end() {
        handler.removeCallbacksAndMessages(null);
        silence();
        audio().abandonAudioFocusRequest(focus);
        if (playing == OTHER_APP) {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(END).apply();
            OffReceiver.cancel(app, OffReceiver.PAUSE);
            app.getSystemService(NotificationManager.class).cancel(NOTE);
        }
        playing = NONE;
        endsAt = 0;
    }

    static void awake() {
        if (window != null) window.getDecorView().setKeepScreenOn(own());
    }

    private static void notifyListener() {
        awake();
        if (listener != null) listener.run();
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
