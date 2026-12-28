package android.media;

public final class AudioFormat {
    public static final int CHANNEL_OUT_MONO = 4, ENCODING_PCM_16BIT = 2;
    int rate = 44100;

    public static class Builder {
        private final AudioFormat f = new AudioFormat();

        public Builder setSampleRate(int r) {
            f.rate = r;
            return this;
        }

        public Builder setEncoding(int e) {
            return this;
        }

        public Builder setChannelMask(int m) {
            return this;
        }

        public AudioFormat build() {
            return f;
        }
    }
}
