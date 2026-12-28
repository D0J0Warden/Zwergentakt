package android.media;

import android.view.KeyEvent;

public class AudioManager {
    public static final int AUDIOFOCUS_GAIN = 1, AUDIOFOCUS_LOSS = -1, STREAM_MUSIC = 3;
    public static final String ACTION_AUDIO_BECOMING_NOISY = "android.media.AUDIO_BECOMING_NOISY";

    public interface OnAudioFocusChangeListener {
        void onAudioFocusChange(int change);
    }

    public int requestAudioFocus(AudioFocusRequest r) {
        return 1;
    }

    public int abandonAudioFocusRequest(AudioFocusRequest r) {
        return 1;
    }

    /** Einen anderen Tab kann der Browser nicht anhalten. */
    public void dispatchMediaKeyEvent(KeyEvent e) {}
}
