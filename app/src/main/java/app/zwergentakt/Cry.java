package app.zwergentakt;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.SystemClock;

import java.util.Random;

/** Was eine Figur auf der Bühne von sich gibt, solange sie geführt wird. Alles ist gerechnet, ohne Aufnahmen und ohne fremde Dateien. */
final class Cry extends Thread {
    static final int RATE = 22050;
    private static final float GAIN = 0.5f;
    /** So weit läuft das Schreiben dem Hören voraus, in Millisekunden. Kurz, damit es beim Loslassen gleich still wird. */
    private static final int AHEAD = 160;

    private final int kind;
    private volatile boolean held = true;

    Cry(int kind) {
        super("Stimme");
        this.kind = kind;
    }

    /** Losgelassen: Ein Motor geht aus, ein Tier ruft noch zu Ende. */
    void drop() {
        held = false;
    }

    /** Motoren und Wind laufen durch, alle anderen machen Pausen. */
    static boolean steady(int kind) {
        switch (kind) {
            case Shade.PLANE: case Shade.CAR: case Shade.BUS: case Shade.TRACTOR: case Shade.ROVER: case Shade.ROCKET: case Shade.UFO: case Shade.COMET:
            case Shade.FIRE: case Shade.BIKE: case Shade.HOTAIR: case Shade.PLANET: case Shade.COACH:
                return true;
            default:
                return false;
        }
    }

    @Override
    public void run() {
        float[] clip = new Maker(kind).clip();
        boolean steady = steady(kind);
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(Sounds.attributes())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(Math.max(min, RATE / 4))
                .build();
        short[] block = new short[1024];
        // Ein Motor beginnt von vorn, ein Tier ruft erst nach einer Pause wieder.
        int round = steady ? clip.length : clip.length + RATE * 5 / 2, blend = RATE / 10, at = 0;
        long sent = 0, start = SystemClock.elapsedRealtime();
        float gain = steady ? 0 : 1;
        track.play();
        while (held || (steady ? gain > 0.001f : at > 0 && at < clip.length)) {
            for (int i = 0; i < block.length; i++) {
                if (steady) gain += ((held ? 1 : 0) - gain) * 0.0012f;
                float v = at < clip.length ? clip[at] : 0;
                block[i] = (short) (v * gain * GAIN * 32767);
                if (++at < round) continue;
                at = steady ? blend : 0;
            }
            if (track.write(block, 0, block.length) < 0) break;
            sent += block.length;
            long early = sent * 1000 / RATE - (SystemClock.elapsedRealtime() - start) - AHEAD;
            if (early > 0) rest(early);
        }
        rest(AHEAD + 120);
        track.stop();
        track.release();
    }

    private static void rest(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            // Dann geht es eben gleich weiter.
        }
    }

    /** Rechnet den Ruf einer Figur. */
    static final class Maker {
        private final int kind;
        private final Random random = new Random(7);
        private float[] out = new float[0];

        Maker(int kind) {
            this.kind = kind;
        }

        float[] clip() {
            make();
            float top = 0.001f;
            for (float v : out) top = Math.max(top, Math.abs(v));
            // Alle ungefähr gleich laut: Ein reiner Ton klingt sonst viel lauter als ein Bellen.
            double sum = 0;
            for (float v : out) sum += v * v / top / top;
            top *= (float) Math.max(1, Math.sqrt(sum / out.length) / 0.24);
            for (int i = 0; i < out.length; i++) out[i] /= top;
            // Ein Motor endet so, wie er nach der Überblendung weitergeht. Sonst knackt es bei jeder Runde.
            if (steady(kind)) {
                int blend = RATE / 10;
                for (int i = 0; i < blend; i++) {
                    float k = i / (float) blend;
                    int j = out.length - blend + i;
                    out[j] = out[j] * (float) Math.sqrt(1 - k) + out[i] * (float) Math.sqrt(k);
                }
            }
            return out;
        }

        private void room(double end) {
            int n = (int) (end * RATE);
            if (n > out.length) out = java.util.Arrays.copyOf(out, n);
        }

        /** Wert einer Linie aus gleich weit entfernten Punkten, k von 0 bis 1. */
        private static double line(double[] p, double k) {
            if (p.length == 1) return p[0];
            double x = Math.max(0, Math.min(0.99999, k)) * (p.length - 1);
            int i = (int) x;
            return p[i] + (p[i + 1] - p[i]) * (x - i);
        }

        private static double[] l(double... p) {
            return p;
        }

        private double noise() {
            return random.nextFloat() * 2 - 1;
        }

        /** Hüllkurve: schnell hinein, weich hinaus. */
        private static double swell(double t, double length, double in, double off) {
            return Math.min(1, Math.min(t / in, (length - t) / off));
        }

        /** Stimme mit Stimmbändern und zwei Hohlräumen, so wie Maul und Rachen. shake = Zittern je Sekunde, depth = wie stark, breath = Anteil Luft. */
        private void cry(double at, double length, double[] pitch, double[] first, double[] second, double breath, double shake, double depth, double loud) {
            room(at + length);
            int from = (int) (at * RATE), n = Math.min((int) (length * RATE), out.length - from);
            double phase = 0, a1 = 0, a2 = 0, b1 = 0, b2 = 0, soft = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE, k = t / length, wave = Math.sin(2 * Math.PI * shake * t);
                phase += line(pitch, k) * (1 + depth * 0.12 * wave) / RATE;
                phase -= Math.floor(phase);
                double source = (phase < 0.6 ? phase / 0.6 : (1 - phase) / 0.4) * 2 - 1;
                source = source * (1 - breath) + noise() * breath;
                // Zwei Schwingkreise, der zweite leiser.
                double f = 2 * Math.cos(2 * Math.PI * line(first, k) / RATE), g = 2 * Math.cos(2 * Math.PI * line(second, k) / RATE), r = 0.985, q = 0.978;
                double x = source + r * f * a1 - r * r * a2, y = source + q * g * b1 - q * q * b2;
                a2 = a1;
                a1 = x;
                b2 = b1;
                b1 = y;
                soft += 0.55 * (x * 0.05 + y * 0.045 - soft);
                out[from + i] += soft * loud * swell(t, length, 0.02, Math.min(0.12, length * 0.4)) * (1 - depth * 0.35 * (0.5 + 0.5 * wave));
            }
        }

        /** Reiner Ton, der gleitet. */
        private void pipe(double at, double length, double[] pitch, double rich, double shake, double depth, double loud) {
            room(at + length);
            int from = (int) (at * RATE), n = Math.min((int) (length * RATE), out.length - from);
            double phase = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE, k = t / length;
                phase += 2 * Math.PI * line(pitch, k) * (1 + depth * Math.sin(2 * Math.PI * shake * t)) / RATE;
                out[from + i] += (Math.sin(phase) + rich * Math.sin(2 * phase) + rich * 0.5 * Math.sin(3 * phase)) * loud * swell(t, length, Math.min(0.03, length * 0.3), length * 0.45);
            }
        }

        /** Rauschen um eine Tonhöhe herum. */
        private void air(double at, double length, double[] pitch, double narrow, double in, double off, double loud) {
            room(at + length);
            int from = (int) (at * RATE), n = Math.min((int) (length * RATE), out.length - from);
            double low = 0, band = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE, f = 2 * Math.sin(Math.PI * Math.min(5000, line(pitch, t / length)) / RATE);
                low += f * band;
                band += f * (noise() - low - narrow * band);
                out[from + i] += band * loud * swell(t, length, in, off);
            }
        }

        /** Angeschlagen: Glocke, Holz oder Metall, je nach Nachhall. */
        private void ding(double at, double pitch, double fade, double over, double loud) {
            double length = Math.min(1.6, 5 / fade);
            room(at + length);
            int from = (int) (at * RATE), n = Math.min((int) (length * RATE), out.length - from);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE, p = 2 * Math.PI * pitch * t;
                out[from + i] += (Math.sin(p) + 0.35 * Math.sin(p * over) * Math.exp(-t * fade)) * Math.exp(-t * fade) * Math.min(1, t / 0.002) * Math.min(1, (length - t) / 0.02) * loud;
            }
        }

        /** Motor: Zündungen je Sekunde mit Brummen dahinter. */
        private void motor(double length, double[] beat, double body, double rough, double loud) {
            room(length);
            double phase = 0, low = 0, band = 0, f = 2 * Math.sin(Math.PI * body / RATE);
            for (int i = 0; i < (int) (length * RATE) && i < out.length; i++) {
                phase += line(beat, i / (length * RATE)) / RATE;
                phase -= Math.floor(phase);
                double source = Math.exp(-phase * 7) * (1 + rough * noise()) - 0.14;
                low += f * band;
                band += f * (source - low - 0.5 * band);
                out[i] += (low * 0.7 + band * 0.5) * loud;
            }
        }

        private void steps(double at, double gap, int count, double pitch, double loud) {
            for (int i = 0; i < count; i++) ding(at + i * gap, pitch * (i % 2 == 0 ? 1 : 0.86), 38, 2.7, loud * (i % 4 == 0 ? 1 : 0.75));
        }

        private void sparkle(double at, int count, double loud) {
            double[] tones = {1568, 1976, 2349, 2637, 3136, 3520};
            for (int i = 0; i < count; i++) ding(at + i * 0.085, tones[(i * 2 + i / 3) % tones.length], 7, 2.01, loud);
        }

        private void make() {
            switch (kind) {
                case Shade.CAT:
                    cry(0, 0.85, l(430, 620, 640, 520, 400), l(420, 800, 950, 700, 420), l(2300, 1900, 1500, 1200, 950), 0.06, 5, 0.1, 1);
                    break;
                case Shade.DOG:
                    for (double at : l(0, 0.34)) cry(at, 0.17, l(300, 420, 210), l(500, 900, 550), l(1300, 1500, 1000), 0.3, 0, 0, 1);
                    break;
                case Shade.COW:
                    cry(0, 1.5, l(125, 150, 155, 150, 120), l(280, 420, 560, 560, 380), l(700, 850, 1050, 1000, 800), 0.05, 4, 0.1, 1);
                    break;
                case Shade.SHEEP:
                    cry(0, 0.95, l(330, 350, 340, 310), l(600, 750, 720, 600), l(1600, 1800, 1750, 1500), 0.1, 8.5, 1, 1);
                    break;
                case Shade.PIG:
                    for (double at : l(0, 0.24, 0.5)) cry(at, 0.17, l(105, 88, 70), l(420, 520, 380), l(1150, 1300, 1000), 0.45, 32, 1.2, 1);
                    break;
                case Shade.HORSE: case Shade.UNICORN:
                    cry(0, 1.25, l(700, 1000, 950, 780, 560, 380), l(800, 1000, 950, 800, 600), l(2100, 2300, 2100, 1800, 1500), 0.18, 13, 1.1, 1);
                    if (kind == Shade.UNICORN) sparkle(0.7, 7, 0.16);
                    break;
                case Shade.HEN:
                    for (double at : l(0, 0.2, 0.4)) cry(at, 0.1, l(420, 480, 330), l(700, 950, 650), l(1700, 1900, 1500), 0.12, 0, 0, 0.8);
                    cry(0.62, 0.38, l(430, 640, 700, 480), l(800, 1100, 1100, 700), l(1800, 2200, 2100, 1600), 0.12, 0, 0, 1);
                    break;
                case Shade.GOOSE:
                    for (double at : l(0, 0.38)) cry(at, 0.28, l(330, 410, 390, 290), l(900, 1100, 1000, 800), l(1500, 1700, 1600, 1400), 0.16, 30, 0.5, 1);
                    sparkle(0.75, 5, 0.1);
                    break;
                case Shade.ELEPHANT:
                    cry(0, 1.2, l(300, 480, 540, 520, 430, 300), l(700, 1000, 1150, 1100, 900, 700), l(1500, 1900, 2100, 2000, 1700, 1400), 0.16, 26, 0.5, 1);
                    break;
                case Shade.BEAR: case Shade.POLAR:
                    cry(0, 1.1, l(78, 92, 88, 68), l(330, 480, 450, 300), l(800, 950, 900, 750), 0.35, 24, 1.1, 1);
                    break;
                case Shade.TIGER:
                    cry(0, 1.25, l(95, 140, 125, 80), l(400, 700, 600, 380), l(1000, 1350, 1200, 850), 0.38, 28, 1.2, 1);
                    break;
                case Shade.DRAGON:
                    cry(0, 1.2, l(70, 105, 95, 60), l(300, 560, 500, 300), l(800, 1150, 1000, 700), 0.4, 21, 1.3, 1);
                    air(0.55, 1, l(500, 1300, 700), 1, 0.2, 0.5, 0.5);
                    break;
                case Shade.WOLF:
                    cry(0, 1.9, l(260, 420, 470, 475, 460, 340), l(380, 480, 520, 520, 500, 400), l(850, 950, 1000, 1000, 950, 850), 0.03, 5, 0.12, 1);
                    break;
                case Shade.FOX:
                    for (double at : l(0, 0.28, 0.56)) cry(at, 0.14, l(620, 800, 520), l(900, 1200, 800), l(1900, 2200, 1700), 0.25, 0, 0, 1);
                    break;
                case Shade.DEER:
                    cry(0, 0.3, l(240, 290, 190), l(600, 800, 500), l(1400, 1500, 1100), 0.35, 20, 0.6, 1);
                    break;
                case Shade.MONKEY:
                    for (int i = 0; i < 5; i++) cry(i * 0.19, 0.14, i % 2 == 0 ? l(330, 420 + i * 40, 380) : l(520 + i * 40, 700, 620), i % 2 == 0 ? l(380, 450) : l(700, 950), i % 2 == 0 ? l(850, 950) : l(1500, 1700), 0.1, 0, 0, 1);
                    break;
                case Shade.SEAL:
                    for (double at : l(0, 0.36, 0.72)) cry(at, 0.22, l(210, 290, 230), l(600, 850, 600), l(1300, 1500, 1200), 0.22, 34, 0.8, 1);
                    break;
                case Shade.PENGUIN:
                    for (double at : l(0, 0.3)) cry(at, 0.22, l(250, 320, 260), l(700, 900, 700), l(1600, 1800, 1500), 0.15, 42, 1, 1);
                    cry(0.62, 0.55, l(290, 360, 330, 240), l(750, 950, 900, 700), l(1700, 1900, 1800, 1500), 0.15, 42, 1, 1);
                    break;
                case Shade.PARROT:
                    cry(0, 0.24, l(900, 1250, 800), l(1300, 1600, 1200), l(2600, 3000, 2400), 0.3, 50, 1, 1);
                    cry(0.34, 0.34, l(800, 1400, 1000, 700), l(1200, 1700, 1400, 1100), l(2500, 3100, 2700, 2300), 0.3, 50, 1, 1);
                    break;
                case Shade.BIRD:
                    for (int i = 0; i < 4; i++) pipe(i * 0.17, 0.12, i % 2 == 0 ? l(2700, 3500, 3000) : l(3600, 2800, 3300), 0.05, 0, 0, 0.6);
                    pipe(0.72, 0.4, l(3100, 3400, 3000), 0.05, 24, 0.06, 0.6);
                    break;
                case Shade.OWL:
                    pipe(0, 0.3, l(350, 400, 380), 0.12, 0, 0, 0.7);
                    pipe(0.42, 0.75, l(390, 410, 395, 340), 0.12, 9, 0.02, 0.8);
                    break;
                case Shade.SQUIRREL:
                    for (int i = 0; i < 6; i++) pipe(i * 0.1, 0.06, l(1900, 2500, 1700), 0.3, 0, 0, 0.6);
                    break;
                case Shade.HARE:
                    steps(0, 0.16, 2, 190, 1);
                    steps(0.55, 0.16, 2, 190, 1);
                    pipe(1, 0.12, l(1300, 1700, 1400), 0.1, 0, 0, 0.2);
                    break;
                case Shade.HEDGEHOG:
                    for (int i = 0; i < 6; i++) air(i * 0.15, 0.1, l(1500, 2600, 1800), 0.7, 0.02, 0.06, i % 3 == 2 ? 0.4 : 0.8);
                    break;
                case Shade.SNAIL: case Shade.TURTLE:
                    pipe(0, 0.5, l(210, 300, 240), 0.2, 6, 0.05, 0.6);
                    pipe(0.6, 0.6, l(240, 330, 200), 0.2, 6, 0.05, 0.6);
                    break;
                case Shade.BUTTERFLY:
                    for (int i = 0; i < 8; i++) air(i * 0.1, 0.08, l(700, 1500, 900), 1.2, 0.03, 0.04, 0.5);
                    sparkle(0.2, 4, 0.12);
                    break;
                case Shade.SNAKE:
                    air(0, 1.1, l(4200, 4700, 4400), 0.6, 0.15, 0.5, 0.8);
                    break;
                case Shade.CROC:
                    cry(0, 0.5, l(62, 70, 55), l(260, 340, 250), l(700, 800, 650), 0.35, 22, 1.2, 1);
                    for (double at : l(0.62, 0.85)) {
                        ding(at, 520, 55, 2.4, 0.9);
                        air(at, 0.05, l(1800, 900), 1, 0.002, 0.04, 0.9);
                    }
                    break;
                case Shade.FROG:
                    for (double at : l(0, 0.42)) cry(at, 0.3, l(135, 175, 190), l(420, 700, 800), l(1100, 1500, 1700), 0.15, 38, 1.2, 1);
                    break;
                case Shade.FISH: case Shade.SEAHORSE: case Shade.JELLY: case Shade.OCTOPUS:
                    for (int i = 0; i < 6; i++) pipe(i * 0.15 + (i % 3) * 0.03, 0.11, l(330 + (i * 97 + kind * 41) % 260, 900 + (i * 131) % 300), 0.05, 0, 0, 0.6);
                    break;
                case Shade.WHALE:
                    pipe(0, 1.3, l(150, 230, 420, 380, 260), 0.25, 5, 0.02, 0.8);
                    pipe(1.35, 0.9, l(300, 210, 130), 0.25, 5, 0.02, 0.8);
                    break;
                case Shade.PLANE:
                    motor(2, l(86, 89, 86), 420, 0.25, 1);
                    air(0, 2, l(900, 1050, 900), 1.4, 0.01, 0.01, 0.25);
                    break;
                case Shade.CAR:
                    motor(1.6, l(52, 60, 52), 330, 0.35, 1);
                    break;
                case Shade.BUS:
                    motor(1.8, l(30, 34, 30), 210, 0.4, 1);
                    break;
                case Shade.TRACTOR:
                    motor(1.6, l(9.4, 9.4), 150, 0.5, 1);
                    break;
                case Shade.ROVER:
                    pipe(0, 1.6, l(300, 300), 0.4, 11, 0.05, 0);
                    motor(1.6, l(118, 128, 118), 650, 0.1, 1);
                    break;
                case Shade.FIRE: {
                    // Zwei Töne im Wechsel, die Quarte wie in Deutschland.
                    motor(2, l(40, 40), 240, 0.35, 0.35);
                    for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) {
                        double f = k == 0 ? 435 : 580, at = i + k * 0.5;
                        cry(at, 0.5, l(f, f), l(f * 2, f * 2), l(1900, 1900), 0.02, 0, 0, 0.9);
                    }
                    break;
                }
                case Shade.BIKE:
                    room(2);
                    for (int i = 0; i < 24; i++) ding(i / 12.0, 2500, 220, 1.7, 0.18);
                    for (int i = 0; i < 7; i++) ding(0.25 + i * 0.055, 2093, 9, 1.5, 0.5);
                    for (int i = 0; i < 7; i++) ding(0.75 + i * 0.055, 2093, 9, 1.5, 0.5);
                    out = java.util.Arrays.copyOf(out, 2 * RATE);
                    break;
                case Shade.HOTAIR:
                    air(0, 2.4, l(380, 500, 420, 380), 1.2, 0.01, 0.01, 0.5);
                    air(0.5, 1.1, l(700, 1100, 800), 1, 0.15, 0.4, 1);
                    break;
                case Shade.ROCKET:
                    air(0, 2, l(260, 340, 260), 1.1, 0.01, 0.01, 1);
                    motor(2, l(44, 47, 44), 160, 0.6, 0.6);
                    break;
                case Shade.COMET:
                    air(0, 2, l(900, 2200, 900), 0.5, 0.01, 0.01, 1);
                    break;
                case Shade.PLANET:
                    for (double f : l(130.5, 196, 261.5)) hum(2, f, 0.5, 0.35);
                    break;
                case Shade.UFO:
                    warble(2, 520, 5, 0.22);
                    break;
                case Shade.COACH:
                    steps(0, 0.25, 8, 620, 0.8);
                    for (int i = 0; i < 4; i++) ding(i * 0.5 + 0.06, 2794, 12, 1.5, 0.15);
                    out = java.util.Arrays.copyOf(out, 2 * RATE);
                    break;
                case Shade.ASTRONAUT:
                    pipe(0, 0.09, l(1400), 0.1, 0, 0, 0.5);
                    air(0.2, 0.7, l(900, 1500), 0.9, 0.2, 0.2, 0.6);
                    air(1.05, 0.8, l(1100, 600), 0.9, 0.2, 0.3, 0.6);
                    break;
                case Shade.PRINCESS:
                    tune(l(0, 4, 7, 12), 0.2, 659.25);
                    break;
                case Shade.KING:
                    for (int i = 0; i < 4; i++) {
                        double f = l(392, 392, 523.25, 659.25)[i];
                        cry(l(0, 0.16, 0.32, 0.62)[i], l(0.13, 0.13, 0.27, 0.6)[i], l(f, f), l(f * 2, f * 2.1), l(1700, 1900), 0.03, 5, 0.05, 1);
                    }
                    break;
                case Shade.KNIGHT:
                    for (double at : l(0, 0.28, 0.5)) {
                        ding(at, 1730, 13, 1.47, 0.6);
                        ding(at, 2620, 17, 1.83, 0.4);
                    }
                    break;
                case Shade.DWARF:
                    for (double at : l(0, 0.45, 0.9)) ding(at, 1120, 16, 2.6, 0.8);
                    break;
                case Shade.WIZARD:
                    pipe(0, 0.7, l(400, 800, 1600), 0.15, 12, 0.03, 0.35);
                    sparkle(0.45, 9, 0.3);
                    break;
                case Shade.FAIRY:
                    sparkle(0, 10, 0.5);
                    break;
                case Shade.WITCH:
                    for (int i = 0; i < 6; i++) cry(i * 0.15, 0.12, l(560 - i * 30, 640 - i * 35, 480 - i * 30), l(800, 950, 700), l(1900, 2100, 1700), 0.12, 0, 0, 1);
                    break;
                case Shade.GHOST:
                    pipe(0, 1.5, l(260, 420, 480, 400, 240), 0.1, 6, 0.03, 0.8);
                    break;
                default:
                    sparkle(0, 4, 0.5);
            }
        }

        /** Dauerton ohne Anfang und Ende. */
        private void hum(double length, double pitch, double swell, double loud) {
            room(length);
            for (int i = 0; i < out.length; i++) {
                double t = i / (double) RATE;
                out[i] += Math.sin(2 * Math.PI * pitch * t) * (1 - swell * (0.5 + 0.5 * Math.cos(2 * Math.PI * t / length))) * loud;
            }
        }

        private void warble(double length, double pitch, double beat, double depth) {
            room(length);
            double phase = 0;
            for (int i = 0; i < out.length; i++) {
                phase += 2 * Math.PI * pitch * (1 + depth * Math.sin(2 * Math.PI * beat * i / RATE)) / RATE;
                out[i] += Math.sin(phase) + 0.2 * Math.sin(2 * phase);
            }
        }

        private void tune(double[] tones, double step, double base) {
            for (int i = 0; i < tones.length; i++) ding(i * step, base * Math.pow(2, tones[i] / 12), 5, 2, 0.6);
        }
    }
}
