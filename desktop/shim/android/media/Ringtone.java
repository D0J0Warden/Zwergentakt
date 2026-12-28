package android.media;

import org.teavm.jso.JSBody;

/** Weckton aus zwei Tönen, weil der Browser die Klingeltöne des Geräts nicht kennt. */
public class Ringtone {
    @JSBody(script = "var c = window.sound || (window.sound = new AudioContext()); c.resume(); clearInterval(window.ringing); var f = function() { [0, 0.25, 0.5].forEach(function(d, i) { var o = c.createOscillator(), g = c.createGain(), t = c.currentTime + d;"
            + "o.frequency.value = i % 2 ? 880 : 660; g.gain.setValueAtTime(0.0001, t); g.gain.linearRampToValueAtTime(0.25, t + 0.03); g.gain.exponentialRampToValueAtTime(0.0001, t + 0.22); o.connect(g); g.connect(c.destination); o.start(t); o.stop(t + 0.24); }); }; f(); window.ringing = setInterval(f, 1500);")
    private static native void ring();

    @JSBody(script = "clearInterval(window.ringing);")
    private static native void quiet();

    public void setAudioAttributes(AudioAttributes a) {}

    public void setLooping(boolean on) {}

    public void play() {
        ring();
    }

    public void stop() {
        quiet();
    }

    public boolean isPlaying() {
        return false;
    }
}
