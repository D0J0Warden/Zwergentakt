package app.zwergentakt;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Liest eine fertige Aufnahme und gibt ihren Ton so weiter, wie ihn die Spracherkennung braucht. */
final class Listen {
    private Listen() {}

    /** Läuft nicht im Hauptfaden. on = false bricht ab. */
    static void read(File file, BooleanSupplier on, Consumer<short[]> heard) throws IOException {
        MediaExtractor in = new MediaExtractor();
        MediaCodec codec = null;
        try {
            in.setDataSource(file.getPath());
            MediaFormat format = null;
            for (int i = 0; i < in.getTrackCount() && format == null; i++) {
                MediaFormat f = in.getTrackFormat(i);
                if (!f.getString(MediaFormat.KEY_MIME).startsWith("audio/")) continue;
                in.selectTrack(i);
                format = f;
            }
            if (format == null) throw new IOException("Ton");
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            decode(in, codec, format, on, heard);
        } catch (RuntimeException e) {
            throw new IOException(e);
        } finally {
            if (codec != null) codec.release();
            in.release();
        }
    }

    private static void decode(MediaExtractor in, MediaCodec codec, MediaFormat format, BooleanSupplier on, Consumer<short[]> heard) {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        Slower slower = new Slower(format.getInteger(MediaFormat.KEY_SAMPLE_RATE), format.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
        boolean end = false;
        while (on.getAsBoolean()) {
            int i = end ? -1 : codec.dequeueInputBuffer(10_000);
            if (i >= 0) {
                int n = in.readSampleData(codec.getInputBuffer(i), 0);
                end = n < 0;
                codec.queueInputBuffer(i, 0, Math.max(0, n), end ? 0 : in.getSampleTime(), end ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                in.advance();
            }
            int o = codec.dequeueOutputBuffer(info, 10_000);
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat f = codec.getOutputFormat();
                slower = new Slower(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), f.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
            }
            if (o < 0) continue;
            ByteBuffer b = codec.getOutputBuffer(o);
            b.position(info.offset).limit(info.offset + info.size);
            ShortBuffer s = b.order(ByteOrder.nativeOrder()).asShortBuffer();
            short[] all = new short[s.remaining()];
            s.get(all);
            codec.releaseOutputBuffer(o, false);
            short[] part = slower.next(all);
            if (part.length > 0) heard.accept(part);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
        }
    }
}
