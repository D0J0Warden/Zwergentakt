package app.zwergentakt;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;

import java.io.File;
import java.io.IOException;
import java.util.function.Supplier;

/** Nimmt eine Sprachnotiz auf und speichert sie sofort, ohne andere Angabe im Tagebuch. */
final class Voice {
    static final String NAME = "Sprachnotiz";
    private static final int LIMIT = 5 * 60_000;
    /** Eine Sprachnachricht geht an alle Handys der Familie und bleibt deshalb kurz und klein. */
    static final int MESSAGE = 20_000;
    /** Läuft gerade; wird beendet und gespeichert, wenn die App in den Hintergrund geht. */
    private static Voice active;
    private static MediaPlayer player;
    private static File current;
    /** Meldet dem Knopf der laufenden Aufnahme, dass sie endet. */
    private static Runnable stopped;

    private final Activity a;
    private final Runnable done;
    /** Legt den Eintrag an und nennt den Platz für die Aufnahme, null = Tagebuch. */
    private final Supplier<File> place;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaRecorder recorder;
    private File file;
    private long start;
    private AlertDialog dialog;

    private final boolean message;

    private Voice(Activity a, Supplier<File> place, boolean message, Runnable done) {
        this.a = a;
        this.message = message;
        this.place = place;
        this.done = done;
    }

    /** done läuft nach dem Speichern. Beim ersten Mal fragt Android nach dem Mikrofon, dann noch einmal tippen. */
    static void record(Activity a, Runnable done) {
        record(a, null, done);
    }

    static void record(Activity a, Supplier<File> place, Runnable done) {
        record(a, place, false, done);
    }

    /** Kurze Nachricht in eine Datei. */
    static void message(Activity a, File to, Runnable done) {
        record(a, () -> to, true, done);
    }

    private static void record(Activity a, Supplier<File> place, boolean message, Runnable done) {
        if (active != null) return;
        if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        stopPlaying();
        new Voice(a, place, message, done).begin();
    }

    static void leave() {
        if (active != null) active.end(true);
        stopPlaying();
    }

    @SuppressWarnings("deprecation")
    private void begin() {
        recorder = new MediaRecorder();
        try {
            file = Media.temp(a, ".m4a");
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(message ? 16000 : 44100);
            recorder.setAudioEncodingBitRate(message ? 24000 : 64000);
            recorder.setMaxDuration(message ? MESSAGE : LIMIT);
            recorder.setOnInfoListener((r, what, extra) -> {
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) end(true);
            });
            recorder.setOutputFile(file.getPath());
            recorder.prepare();
            recorder.start();
        } catch (IOException | RuntimeException e) {
            recorder.release();
            android.widget.Toast.makeText(a, T.t("Das Mikrofon ist gerade nicht frei."), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        active = this;
        start = SystemClock.elapsedRealtime();
        dialog = new AlertDialog.Builder(a).setTitle(T.t("Aufnahme läuft")).setMessage("0:00").setCancelable(false)
                .setPositiveButton(T.t("Fertig"), (d, w) -> end(true)).setNegativeButton(T.t("Verwerfen"), (d, w) -> end(false)).show();
        WindowManager.LayoutParams p = dialog.getWindow().getAttributes();
        p.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        // Im Nachtmodus bleibt auch der Dialog dunkel.
        p.screenBrightness = a.getWindow().getAttributes().screenBrightness;
        dialog.getWindow().setAttributes(p);
        tick();
    }

    private void tick() {
        if (active != this) return;
        long s = (SystemClock.elapsedRealtime() - start) / 1000;
        dialog.setMessage(String.format(java.util.Locale.GERMANY, "%d:%02d", s / 60, s % 60) + (message ? " / 0:" + MESSAGE / 1000 : ""));
        handler.postDelayed(this::tick, 500);
    }

    private void end(boolean save) {
        if (active != this) return;
        active = null;
        boolean good = save;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            // Zu kurz, es gibt noch keinen Ton.
            good = false;
        }
        recorder.release();
        if (dialog.isShowing()) dialog.dismiss();
        if (!good) {
            file.delete();
            return;
        }
        boolean kept = Media.keep(file, place == null ? diary() : place.get());
        if (!message || !kept) android.widget.Toast.makeText(a, kept ? T.t("Sprachnotiz gespeichert") : T.t("Die Aufnahme konnte nicht gespeichert werden."), android.widget.Toast.LENGTH_SHORT).show();
        done.run();
    }

    private File diary() {
        Store s = new Store(a);
        Event e = new Event();
        e.type = Event.NOTE;
        e.at = System.currentTimeMillis();
        e.text = NAME;
        s.events.add(e);
        s.save();
        return Media.voice(a, s.id, e);
    }

    static boolean playing(File f) {
        return player != null && f.equals(current);
    }

    /** Spielt ab oder stoppt. changed läuft bei jedem Wechsel, auch am Ende. */
    static void play(File f, Runnable changed) {
        boolean same = playing(f);
        // Es läuft immer nur eine Aufnahme.
        if (player != null) {
            Runnable before = stopped;
            stopPlaying();
            before.run();
        }
        if (same) return;
        player = new MediaPlayer();
        current = f;
        stopped = changed;
        try {
            player.setDataSource(f.getPath());
            player.setOnCompletionListener(m -> {
                stopPlaying();
                changed.run();
            });
            player.prepare();
            player.start();
        } catch (IOException | RuntimeException e) {
            stopPlaying();
        }
        changed.run();
    }

    static void stopPlaying() {
        if (player != null) player.release();
        player = null;
    }
}
