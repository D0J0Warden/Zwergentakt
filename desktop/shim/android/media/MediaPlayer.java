package android.media;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import org.teavm.jso.JSObject;

import java.io.IOException;

import web.Js;

public class MediaPlayer {
    public interface OnPreparedListener {
        void onPrepared(MediaPlayer m);
    }

    public interface OnCompletionListener {
        void onCompletion(MediaPlayer m);
    }

    public interface OnErrorListener {
        boolean onError(MediaPlayer m, int what, int extra);
    }

    private final JSObject audio = Js.make("audio");
    private OnPreparedListener prepared;
    private OnErrorListener failed;
    private boolean released;

    public void setAudioAttributes(AudioAttributes a) {}

    public void setDataSource(String path) throws IOException {
        java.io.File f = new java.io.File(path);
        byte[] b = new byte[(int) f.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            for (int at = 0, n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n;
        }
        Js.set(audio, "src", Js.url(b, "audio/webm"));
    }

    public void setDataSource(Context c, Uri u) throws IOException {
        new Thread(() -> {
            byte[] b;
            try {
                b = ContentResolver.all(u);
            } catch (IOException e) {
                b = null;
            }
            byte[] all = b;
            Js.later(() -> {
                if (released) return;
                if (all == null) {
                    if (failed != null) failed.onError(this, 1, 0);
                    return;
                }
                Js.set(audio, "src", Js.url(all, "audio/mpeg"));
            }, 0);
        }).start();
    }

    public void setLooping(boolean on) {
        Js.set(audio, "loop", on);
    }

    public void setVolume(float l, float r) {
        Js.set(audio, "volume", Math.max(0, Math.min(1, l)));
    }

    public void setOnPreparedListener(OnPreparedListener l) {
        prepared = l;
    }

    public void setOnCompletionListener(OnCompletionListener l) {
        Js.on(audio, "ended", e -> {
            if (!released) l.onCompletion(this);
        });
    }

    public void setOnErrorListener(OnErrorListener l) {
        failed = l;
        Js.on(audio, "error", e -> {
            if (!released) l.onError(this, 1, 0);
        });
    }

    public void prepare() {}

    public void prepareAsync() {
        Js.on(audio, "canplaythrough", e -> {
            OnPreparedListener l = prepared;
            prepared = null;
            if (l != null && !released) l.onPrepared(this);
        });
    }

    @org.teavm.jso.JSBody(params = "a", script = "a.play().catch(function() {});")
    private static native void play(JSObject a);

    public void start() {
        play(audio);
    }

    public void stop() {
        Js.call(audio, "pause");
    }

    public void release() {
        released = true;
        Js.call(audio, "pause");
    }
}
