package android.media;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int16Array;

/** Reiht gerechnete Töne lückenlos aneinander. write wartet, bis wieder Platz ist. */
public class AudioTrack {
    private static final double AHEAD = 2.5;
    private final int rate;
    private final JSObject out = open();

    private AudioTrack(int rate) {
        this.rate = rate;
    }

    @JSBody(script = "var c = window.sound || (window.sound = new AudioContext()); c.resume(); return {c: c, at: 0, all: []};")
    private static native JSObject open();

    @JSBody(params = {"o", "a", "rate"}, script = "var c = o.c, b = c.createBuffer(1, a.length, rate), d = b.getChannelData(0); for (var i = 0; i < d.length; i++) d[i] = a[i] / 32768;"
            + "var s = c.createBufferSource(); s.buffer = b; s.connect(c.destination); o.at = Math.max(o.at, c.currentTime + 0.05); s.start(o.at); o.at += b.duration; o.all.push(s); s.onended = function() { o.all.shift(); };"
            + "return o.at - c.currentTime;")
    private static native double push(JSObject o, Int16Array a, int rate);

    @JSBody(params = "o", script = "o.all.forEach(function(s) { try { s.stop(o.c.currentTime + 0.05); } catch (e) {} });")
    private static native void quiet(JSObject o);

    public static int getMinBufferSize(int rate, int channels, int encoding) {
        return 4096;
    }

    public void play() {}

    public int write(short[] block, int from, int n) {
        Int16Array a = new Int16Array(n);
        for (int i = 0; i < n; i++) a.set(i, block[from + i]);
        double ahead = push(out, a, rate);
        try {
            Thread.sleep(ahead > AHEAD ? 400 : 1);
        } catch (InterruptedException e) {
            return -1;
        }
        return n;
    }

    public void stop() {
        quiet(out);
    }

    public void release() {}

    public static class Builder {
        private int rate = 44100;

        public Builder setAudioAttributes(AudioAttributes a) {
            return this;
        }

        public Builder setAudioFormat(AudioFormat f) {
            rate = f.rate;
            return this;
        }

        public Builder setBufferSizeInBytes(int n) {
            return this;
        }

        public AudioTrack build() {
            return new AudioTrack(rate);
        }
    }
}
