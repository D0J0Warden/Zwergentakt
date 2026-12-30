package app.zwergentakt;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/**
 * Schreibt eine Aufnahme mit. Das Umwandeln übernimmt die Spracherkennung des Handys, sie bekommt denselben Ton wie die Aufnahme.
 * Das geht ab Android 13. Von Haus aus ist es aus, siehe Einstellungen.
 */
@TargetApi(33)
final class Scribe {
    /** Aus, nur mit der Erkennung auf dem Handy, oder mit der üblichen, die den Ton ins Internet schicken kann. */
    static final int OFF = 0, PHONE = 1, NET = 2;
    /** Die Erkennung bekommt den Ton der Aufnahme. Im Browser hört sie selbst zu. */
    static final boolean FED = true;
    /** Töne je Sekunde, ein Kanal. Nur das nehmen Spracherkennungen zuverlässig an. */
    static final int RATE = Slower.RATE;
    /** So lange wartet die App nach dem Ende auf die letzten Wörter. */
    private static final int PATIENCE = 6000, LONG = 30_000;
    private static final short[] END = {};

    private final Activity a;
    private final Consumer<String> live;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LinkedBlockingQueue<short[]> sound = new LinkedBlockingQueue<>();
    /** Fertige Abschnitte und der, an dem die Erkennung noch arbeitet. */
    private String sure = "", open = "", problem = "";
    private boolean gone;
    private SpeechRecognizer ear;
    private ParcelFileDescriptor source;
    private Consumer<String> done;
    private volatile boolean over;
    private int patience = PATIENCE;

    private Scribe(Activity a, Consumer<String> live) {
        this.a = a;
        this.live = live;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("speech", Context.MODE_PRIVATE);
    }

    /** Ob es hier überhaupt infrage kommt. */
    static boolean here() {
        return Build.VERSION.SDK_INT >= 33;
    }

    /** Was auf diesem Handy geht, Aus gehört nur dazu, wenn es überhaupt etwas zu wählen gibt. */
    static List<Integer> modes(Context c) {
        List<Integer> l = new ArrayList<>();
        if (!here()) return l;
        if (SpeechRecognizer.isOnDeviceRecognitionAvailable(c)) l.add(PHONE);
        if (SpeechRecognizer.isRecognitionAvailable(c)) l.add(NET);
        if (!l.isEmpty()) l.add(0, OFF);
        return l;
    }

    static int mode(Context c) {
        int m = prefs(c).getInt("scribe", OFF);
        return m != OFF && !Switches.off(c, Switches.MIC) && modes(c).contains(m) ? m : OFF;
    }

    static void mode(Context c, int mode) {
        prefs(c).edit().putInt("scribe", mode).apply();
    }

    /** null, wenn nicht mitgeschrieben wird. live bekommt bei jeder Änderung den ganzen Text. */
    static Scribe start(Activity a, Consumer<String> live) {
        int mode = mode(a);
        if (mode == OFF) return null;
        Scribe s = new Scribe(a, live);
        try {
            s.begin(mode);
        } catch (IOException | RuntimeException e) {
            s.fail(T.t("Mitschreiben geht hier gerade nicht. Die Aufnahme läuft trotzdem."));
        }
        return s;
    }

    /** Schreibt eine fertige Aufnahme auf. done bekommt den Text, leer = nichts verstanden oder es ging nicht, siehe problem. */
    static Scribe read(Activity a, java.io.File file, Consumer<String> live, Consumer<Scribe> done) {
        Scribe[] s = {null};
        s[0] = start(a, t -> {
            if (s[0] == null || s[0].problem.isEmpty()) live.accept(t);
        });
        // Lange Aufnahmen brauchen ihre Zeit. Solange neue Wörter kommen, wartet die App weiter.
        s[0].patience = LONG;
        Thread t = new Thread(() -> {
            try {
                Listen.read(file, () -> !s[0].over, s[0]::hear);
            } catch (IOException e) {
                s[0].handler.post(() -> s[0].fail(e.toString()));
            }
            s[0].handler.post(() -> {
                if (!s[0].gone) s[0].finish(x -> done.accept(s[0]));
            });
        });
        t.setDaemon(true);
        t.start();
        return s[0];
    }

    private void begin(int mode) throws IOException {
        ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
        source = pipe[0];
        Thread t = new Thread(() -> pour(pipe[1]));
        t.setDaemon(true);
        t.start();
        ear = mode == PHONE ? SpeechRecognizer.createOnDeviceSpeechRecognizer(a) : SpeechRecognizer.createSpeechRecognizer(a);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Speech.tag()).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE)
                // Sonst endet die Erkennung bei der ersten Pause.
                .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE);
        ear.setRecognitionListener(new Ear(i));
        ear.startListening(i);
    }

    /** Reicht den Ton weiter. Eine Erkennung, die nicht liest, hält nur diesen Faden auf und nie die Aufnahme. */
    private void pour(ParcelFileDescriptor to) {
        try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(to)) {
            for (short[] s; (s = sound.take()) != END; ) {
                byte[] b = new byte[2 * s.length];
                for (int i = 0; i < s.length; i++) {
                    b[2 * i] = (byte) s[i];
                    b[2 * i + 1] = (byte) (s[i] >> 8);
                }
                out.write(b);
            }
        } catch (IOException | InterruptedException e) {
            // Die Erkennung ist schon fertig.
        }
    }

    /** Aus dem Faden der Aufnahme. */
    void hear(short[] s) {
        if (!over) sound.add(s);
    }

    /** Hier pausiert schon der Ton, siehe Tape. */
    void pause(boolean on) {}

    /** Die Aufnahme ist zu Ende. done bekommt den Text, leer = nichts verstanden. */
    void finish(Consumer<String> done) {
        this.done = done;
        sound.add(END);
        if (over) done.accept(text());
        else wait(patience);
    }

    private void wait(int millis) {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(this::close, millis);
    }

    /** Es kam etwas. Nach dem Ende der Aufnahme beginnt das Warten damit von vorn. */
    private void alive() {
        if (done != null && patience == LONG) wait(patience);
    }

    /** Ohne Ergebnis beenden. */
    void cancel() {
        gone = true;
        done = null;
        sound.add(END);
        close();
    }

    String text() {
        return Team.upper(Say.join(sure, open, T.lang));
    }

    private void close() {
        if (over) return;
        over = true;
        handler.removeCallbacksAndMessages(null);
        sound.clear();
        sound.add(END);
        if (ear != null) ear.destroy();
        shut();
        if (done != null) done.accept(text());
    }

    private void shut() {
        try {
            if (source != null) source.close();
        } catch (IOException e) {
            // Schon zu.
        }
    }

    private void fail(String why) {
        problem = why;
        close();
        live.accept(why);
    }

    /** Warum nicht mitgeschrieben wurde, sonst leer. */
    String problem() {
        return problem;
    }

    private final class Ear implements RecognitionListener {
        private final Intent intent;

        Ear(Intent intent) {
            this.intent = intent;
        }

        private String first(Bundle b) {
            List<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            return l == null || l.isEmpty() || l.get(0) == null ? "" : l.get(0).trim();
        }

        private void add(Bundle b) {
            if (over) return;
            String s = first(b);
            // Manche Erkennungen liefern den Abschnitt am Ende leer nach.
            sure = Say.join(sure, s.isEmpty() ? open : s, T.lang);
            open = "";
            alive();
            live.accept(text());
        }

        @Override
        public void onReadyForSpeech(Bundle b) {
            // Die Erkennung hat jetzt ihren eigenen Zugang zum Ton.
            shut();
        }

        @Override
        public void onPartialResults(Bundle b) {
            String s = first(b);
            if (over || s.isEmpty()) return;
            open = s;
            alive();
            live.accept(text());
        }

        @Override
        public void onSegmentResults(Bundle b) {
            add(b);
        }

        @Override
        public void onEndOfSegmentedSession() {
            close();
        }

        @Override
        public void onResults(Bundle b) {
            add(b);
            close();
        }

        @Override
        public void onError(int error) {
            if (over) return;
            if (error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE && mode(a) == PHONE) {
                ear.triggerModelDownload(intent);
                fail(T.t("Für deine Sprache fehlt noch ein Paket. Android lädt es jetzt, beim nächsten Mal geht das Mitschreiben. Die Aufnahme läuft trotzdem."));
            } else if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED) {
                fail(T.t("Diese Sprache kann das Handy nicht mitschreiben. Die Aufnahme läuft trotzdem."));
            } else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || !text().isEmpty()) {
                close();
            } else {
                fail(T.t("Mitschreiben geht hier gerade nicht. Die Aufnahme läuft trotzdem."));
            }
        }

        @Override
        public void onBeginningOfSpeech() {}

        @Override
        public void onRmsChanged(float v) {}

        @Override
        public void onBufferReceived(byte[] b) {}

        @Override
        public void onEndOfSpeech() {}

        @Override
        public void onEvent(int i, Bundle b) {}
    }
}
