package app.zwergentakt;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.Consumer;

/** Aufnahme, die den Ton zugleich als M4A speichert und zum Mitschreiben weitergibt. MediaRecorder kann nur speichern. */
final class Tape {
    /** Jedes Handy kann diese Zahl an Tönen je Sekunde, und sie lässt sich glatt durch 3 auf die der Erkennung teilen. */
    private static final int RATE = 3 * Scribe.RATE, PART = RATE / 10;

    private final AudioRecord mic;
    private final MediaCodec codec;
    private final MediaMuxer muxer;
    private final Thread thread;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private final int rate;
    private volatile boolean stop, paused;
    /** Der lauteste Ton seit der letzten Frage. */
    private volatile int peak;
    private boolean good;
    private int track = -1;
    private long samples;

    /**
     * Beginnt sofort. Das Mikrofon ist schon erlaubt.
     * @param small klein für eine Nachricht an alle, sonst in voller Güte
     * @param heard bekommt den Ton mit Scribe.RATE
     * @param full läuft, wenn die längste Dauer erreicht ist, nicht im Hauptfaden
     */
    @SuppressLint("MissingPermission")
    Tape(File file, boolean small, int millis, Consumer<short[]> heard, Runnable full) throws IOException {
        rate = small ? Scribe.RATE : RATE;
        mic = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(4 * RATE, AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)));
        if (mic.getState() != AudioRecord.STATE_INITIALIZED) {
            mic.release();
            throw new IOException("Mikrofon");
        }
        MediaFormat format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1);
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        format.setInteger(MediaFormat.KEY_BIT_RATE, small ? 24_000 : 64_000);
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        muxer = new MediaMuxer(file.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        thread = new Thread(() -> run(small, (long) millis * RATE / 1000, heard, full));
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IOException("Mikrofon");
        } catch (IOException | RuntimeException e) {
            release();
            throw e;
        }
        thread.start();
    }

    private void run(boolean small, long most, Consumer<short[]> heard, Runnable full) {
        try {
            long n = 0;
            while (!stop && n < most) {
                if (paused) {
                    // In der Pause ist das Mikrofon wirklich aus. Etwas Stille schließt den letzten Satz ab.
                    mic.stop();
                    heard.accept(new short[Scribe.RATE / 2]);
                    while (paused && !stop) SystemClock.sleep(50);
                    if (!stop) mic.startRecording();
                    continue;
                }
                short[] s = new short[PART];
                int k = mic.read(s, 0, PART);
                if (k <= 0) break;
                n += k;
                int top = peak;
                for (int i = 0; i < k; i++) top = Math.max(top, Math.abs(s[i]));
                peak = top;
                short[] third = new short[k / 3];
                for (int i = 0; i < third.length; i++) third[i] = (short) ((s[3 * i] + s[3 * i + 1] + s[3 * i + 2]) / 3);
                heard.accept(third);
                if (small) encode(third, third.length, false);
                else encode(s, k, false);
            }
            encode(new short[0], 0, true);
            good = track >= 0;
            if (n >= most) full.run();
        } catch (RuntimeException e) {
            good = false;
        }
    }

    private void encode(short[] s, int count, boolean last) {
        int at = 0;
        boolean sent = false;
        while (true) {
            if (!sent) {
                int in = codec.dequeueInputBuffer(10_000);
                if (in >= 0) {
                    ByteBuffer b = codec.getInputBuffer(in);
                    int k = Math.min(b.remaining() / 2, count - at);
                    for (int i = 0; i < k; i++, at++) b.put((byte) s[at]).put((byte) (s[at] >> 8));
                    sent = at >= count;
                    codec.queueInputBuffer(in, 0, 2 * k, samples * 1_000_000 / rate, last && sent ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    samples += k;
                }
            }
            int out;
            while ((out = codec.dequeueOutputBuffer(info, last && sent ? 10_000 : 0)) != MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(codec.getOutputFormat());
                    muxer.start();
                } else if (out >= 0) {
                    if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) muxer.writeSampleData(track, codec.getOutputBuffer(out), info);
                    codec.releaseOutputBuffer(out, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
                }
            }
            if (sent && !last) return;
        }
    }

    int peak() {
        int p = peak;
        peak = 0;
        return Math.min(p, Short.MAX_VALUE);
    }

    void pause(boolean on) {
        paused = on;
    }

    /** Beendet die Aufnahme, danach ist die Datei fertig. false = es gibt keinen brauchbaren Ton. */
    boolean end() {
        stop = true;
        try {
            thread.join(3000);
        } catch (InterruptedException e) {
            good = false;
        }
        return release() && good && !thread.isAlive();
    }

    private boolean release() {
        mic.release();
        codec.release();
        boolean ok = true;
        try {
            if (track >= 0) muxer.stop();
        } catch (RuntimeException e) {
            ok = false;
        }
        muxer.release();
        return ok;
    }
}
