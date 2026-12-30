package app.zwergentakt;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Hört zu und liefert laufend den Text, für Felder zum Schreiben. Umwandeln übernimmt die Spracherkennung des Handys, die App bekommt keinen Ton. */
final class Hear {
    /** So oft fängt das Zuhören nach Stille von vorn an, danach macht es Pause. */
    private static final int SILENT = 3;
    /** Ab hier ist es wohl eine Stimme. Die Dienste melden etwa -2 bis 10. */
    private static final float LOUD = 6;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SpeechRecognizer ear;
    private final Intent intent;
    private final Consumer<String> live;
    private final BiConsumer<String, Boolean> done;
    private String sure = "", open = "";
    private boolean stopped, over;
    private int silent;
    /** Wann zuletzt etwas zu hören war. */
    long heard = android.os.SystemClock.elapsedRealtime();

    /** Ob es hier geht. Das Fenster der Spracheingabe ist davon unabhängig, siehe Speech. */
    static boolean here(Context c) {
        return SpeechRecognizer.isRecognitionAvailable(c);
    }

    /**
     * Beginnt sofort. Das Mikrofon ist schon erlaubt.
     * @param live bekommt bei jeder Änderung alles, was seit dem Start gesagt wurde, nach jeder Sprechpause in einer neuen Zeile
     * @param done läuft einmal am Ende, mit false, wenn es hier nicht geht
     */
    Hear(Activity a, Consumer<String> live, BiConsumer<String, Boolean> done) {
        this.live = live;
        this.done = done;
        intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Speech.tag()).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, a.getPackageName());
        ear = SpeechRecognizer.createSpeechRecognizer(a);
        ear.setRecognitionListener(new Ear());
        ear.startListening(intent);
    }

    /** Hört auf. Das zuletzt Gesagte kommt noch an. */
    void stop() {
        if (stopped || over) return;
        stopped = true;
        ear.stopListening();
        // Manche Dienste melden sich nach dem Anhalten nicht mehr.
        handler.postDelayed(() -> end(true), 2500);
    }

    /** Hört auf, ohne noch etwas zu melden. */
    void drop() {
        if (over) return;
        over = true;
        handler.removeCallbacksAndMessages(null);
        ear.destroy();
    }

    private void end(boolean good) {
        if (over) return;
        drop();
        done.accept(text(), good);
    }

    private void sound() {
        heard = android.os.SystemClock.elapsedRealtime();
    }

    private String text() {
        return Say.join(sure, open, T.lang);
    }

    private void again() {
        if (over) return;
        if (stopped) end(true);
        else handler.postDelayed(() -> {
            if (over) return;
            if (stopped) end(true);
            else ear.startListening(intent);
        }, 150);
    }

    private final class Ear implements RecognitionListener {
        private String first(Bundle b) {
            List<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            return l == null || l.isEmpty() || l.get(0) == null ? "" : l.get(0).trim();
        }

        @Override
        public void onPartialResults(Bundle b) {
            String s = first(b);
            if (over || s.isEmpty()) return;
            open = s;
            sound();
            silent = 0;
            live.accept(text());
        }

        @Override
        public void onResults(Bundle b) {
            if (over) return;
            String s = first(b);
            sure = Say.join(sure, s.isEmpty() ? open : s, T.lang);
            open = "";
            silent = 0;
            live.accept(text());
            again();
        }

        @Override
        public void onError(int error) {
            if (over) return;
            // Was schon als Zwischenstand da war, geht nicht verloren.
            sure = text();
            open = "";
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                if (++silent >= SILENT) end(true);
                else again();
            } else end(stopped || !sure.isEmpty());
        }

        @Override
        public void onReadyForSpeech(Bundle b) {}

        @Override
        public void onBeginningOfSpeech() {
            sound();
        }

        @Override
        public void onRmsChanged(float v) {
            // Manche Dienste liefern keinen Zwischenstand, die Lautstärke aber schon.
            if (v > LOUD) sound();
        }

        @Override
        public void onBufferReceived(byte[] b) {}

        @Override
        public void onEndOfSpeech() {}

        @Override
        public void onEvent(int i, Bundle b) {}
    }
}
