package app.lichtblick.schlummerzeit;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.IOException;
import java.nio.ByteBuffer;

/** Speichert ein Geräusch als M4A im Ordner Musik/Schlummerzeit, etwa für einen Kreativ-Tonie. */
final class AudioExport {
    interface Progress {
        /** false bricht ab. */
        boolean at(int percent);
    }

    private AudioExport() {}

    /** Blockiert. Ab Android 10. Liefert den Dateinamen, oder null nach Abbruch. */
    static String save(Context c, int sound, int minutes, Progress progress) throws IOException {
        String name = Synth.NAMES[sound].replace(":", "") + " " + minutes + " Min.m4a";
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.Audio.Media.DISPLAY_NAME, name);
        v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4");
        v.put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Schlummerzeit");
        v.put(MediaStore.Audio.Media.IS_PENDING, 1);
        Uri uri = r.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        if (uri == null) throw new IOException("Kein Speicherplatz");
        boolean done = false;
        try (ParcelFileDescriptor f = r.openFileDescriptor(uri, "rw")) {
            done = encode(f, new Synth(sound), minutes * 60L * Synth.RATE, progress);
        } finally {
            if (!done) r.delete(uri, null, null);
        }
        if (!done) return null;
        v.clear();
        v.put(MediaStore.Audio.Media.IS_PENDING, 0);
        r.update(uri, v, null, null);
        return name;
    }

    private static boolean encode(ParcelFileDescriptor file, Synth synth, long total, Progress progress) throws IOException {
        MediaFormat format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Synth.RATE, 1);
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        format.setInteger(MediaFormat.KEY_BIT_RATE, 96_000);
        MediaCodec codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        MediaMuxer muxer = new MediaMuxer(file.getFileDescriptor(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        boolean started = false;
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long n = 0, fade = 5L * Synth.RATE;
            int track = -1, last = -1;
            boolean ended = false;
            while (true) {
                int in = ended ? -1 : codec.dequeueInputBuffer(10_000);
                if (in >= 0) {
                    ByteBuffer b = codec.getInputBuffer(in);
                    int count = (int) Math.min(b.remaining() / 2, total - n);
                    long time = n * 1_000_000 / Synth.RATE;
                    for (int i = 0; i < count; i++, n++) {
                        double gain = 0.8 * Math.min(1, Math.min(n, total - n) / (double) fade);
                        short s = (short) (Math.max(-1, Math.min(1, synth.next() * gain)) * 32767);
                        b.put((byte) s).put((byte) (s >> 8));
                    }
                    ended = n >= total;
                    codec.queueInputBuffer(in, 0, count * 2, time, ended ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                }
                int out;
                while ((out = codec.dequeueOutputBuffer(info, ended ? 10_000 : 0)) != MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        track = muxer.addTrack(codec.getOutputFormat());
                        muxer.start();
                        started = true;
                    } else if (out >= 0) {
                        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                            muxer.writeSampleData(track, codec.getOutputBuffer(out), info);
                        }
                        codec.releaseOutputBuffer(out, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return true;
                    }
                }
                int percent = (int) (n * 100 / total);
                if (percent != last) {
                    last = percent;
                    if (!progress.at(percent)) return false;
                }
            }
        } finally {
            codec.release();
            if (started) muxer.stop();
            muxer.release();
        }
    }
}
