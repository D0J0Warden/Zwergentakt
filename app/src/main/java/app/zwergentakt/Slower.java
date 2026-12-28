package app.zwergentakt;

/** Rechnet auf einen Kanal und RATE um. Jeder neue Ton ist der Schnitt aus denen, die er ersetzt. */
final class Slower {
    /** Töne je Sekunde, ein Kanal. Nur das nehmen Spracherkennungen zuverlässig an. */
    static final int RATE = 16000;

    private final int rate, channels;
    /** Bis hierher gezählt, in Schritten von 1 / (rate * RATE) Sekunden. */
    private long phase;
    private long sum;
    private int count;

    Slower(int rate, int channels) {
        this.rate = rate;
        this.channels = channels;
    }

    short[] next(short[] in) {
        int frames = in.length / channels, n = 0;
        short[] out = new short[(int) ((long) frames * RATE / rate) + 2];
        for (int f = 0; f < frames; f++) {
            int mix = 0;
            for (int c = 0; c < channels; c++) mix += in[f * channels + c];
            sum += mix / channels;
            count++;
            phase += RATE;
            while (phase >= rate) {
                phase -= rate;
                if (n == out.length) out = java.util.Arrays.copyOf(out, 2 * n);
                out[n++] = count > 0 ? (short) (sum / count) : n > 0 ? out[n - 1] : 0;
                sum = 0;
                count = 0;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }
}
