package android.media;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

import java.io.FileOutputStream;
import java.io.IOException;

import web.Js;

/** Aufnahme mit dem Mikrofon. Der Browser liefert sie stückweise, beim Stoppen sind alle Stücke da. */
public class MediaRecorder {
    public static final int MEDIA_RECORDER_INFO_MAX_DURATION_REACHED = 800;

    public static final class AudioSource {
        public static final int MIC = 1;
    }

    public static final class OutputFormat {
        public static final int MPEG_4 = 2;
    }

    public static final class AudioEncoder {
        public static final int AAC = 3;
    }

    public interface OnInfoListener {
        void onInfo(MediaRecorder r, int what, int extra);
    }

    private JSObject own;
    private String path;
    private int most, timer, bits = 64000;
    private OnInfoListener info;

    public void setAudioSource(int i) {}

    public void setOutputFormat(int i) {}

    public void setAudioEncoder(int i) {}

    public void setAudioSamplingRate(int i) {}

    public void setAudioEncodingBitRate(int i) {
        bits = i;
    }

    public void setMaxDuration(int ms) {
        most = ms;
    }

    public void setOnInfoListener(OnInfoListener l) {
        info = l;
    }

    public void setOutputFile(String path) {
        this.path = path;
    }

    public void prepare() throws IOException {}

    @JSBody(params = "bits", script = "return host.record(bits);")
    private static native JSObject begin(int bits);

    @JSBody(params = "r", script = "return r.end();")
    private static native Int8Array end(JSObject r);

    public void start() {
        own = begin(bits);
        timer = Js.later(() -> info.onInfo(this, MEDIA_RECORDER_INFO_MAX_DURATION_REACHED, 0), most);
    }

    public void stop() {
        Int8Array a = own == null ? null : end(own);
        own = null;
        if (a == null || a.getLength() == 0) throw new IllegalStateException();
        try (FileOutputStream out = new FileOutputStream(path)) {
            out.write(Js.bytes(a));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public void release() {
        Js.cancel(timer);
        if (own != null) end(own);
        own = null;
    }
}
