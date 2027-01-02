package app.zwergentakt;

import java.util.Random;

/** Erzeugt alle Einschlafgeräusche selbst, ohne Tondateien und ohne Internet. */
final class Synth {
    static final int RATE = 44100;
    static final String[] NAMES = {
            "Weißes Rauschen", "Rosa Rauschen", "Braunes Rauschen", "Regen", "Meer",
            "Herzschlag", "Schhh", "Spieluhr: Brahms", "Spieluhr: Funkelstern", "Traummelodie"};
    /** Nur für das Schattentheater: je Welt ein leises Geräusch. */
    static final int CRICKETS = 10, FOREST = 11, DEEP = 12, SPACE = 13, MORNING = 14, CITY = 15, JUNGLE = 16, ICE = 17, FAIRYLAND = 18;
    private static final String[] WORLDS = {"Grillen auf der Wiese", "Wind im Wald", "Unter Wasser", "Stille im Weltall", "Morgen auf dem Bauernhof", "Stadt in der Ferne", "Abend im Dschungel", "Wind über dem Eis", "Glöckchen im Märchenland"};

    static String name(int type) {
        return type < NAMES.length ? NAMES[type] : WORLDS[type - NAMES.length];
    }

    private static final int WHITE = 0, PINK = 1, BROWN = 2, RAIN = 3, SEA = 4, HEART = 5, SHUSH = 6,
            BRAHMS = 7, STAR = 8;

    /** Notenpaare: Halbtöne über C, Länge in Achteln. */
    private static final int[] BRAHMS_NOTES = {
            4,1, 4,1, 7,3, 4,1, 4,2, 7,4, 4,1, 7,1, 12,2, 11,3, 9,1, 9,2, 7,2, 2,1, 4,1, 5,2, 2,2, 2,1, 4,1, 5,4,
            2,1, 5,1, 11,1, 9,1, 7,2, 11,2, 12,4, 0,1, 0,1, 12,4, 9,1, 5,1, 7,4, 4,1, 0,1, 5,2, 7,2, 9,2, 7,4,
            0,1, 0,1, 12,4, 9,1, 5,1, 7,4, 4,1, 0,1, 5,2, 4,2, 2,2, 0,6};
    private static final int[] STAR_NOTES = {
            0,2, 0,2, 7,2, 7,2, 9,2, 9,2, 7,4, 5,2, 5,2, 4,2, 4,2, 2,2, 2,2, 0,4,
            7,2, 7,2, 5,2, 5,2, 4,2, 4,2, 2,4, 7,2, 7,2, 5,2, 5,2, 4,2, 4,2, 2,4,
            0,2, 0,2, 7,2, 7,2, 9,2, 9,2, 7,4, 5,2, 5,2, 4,2, 4,2, 2,2, 2,2, 0,6};
    private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16};

    private final int type;
    private final Random random = new Random();
    private final double[] pink = new double[7];
    private double brown, low, band, high, drop, dropFreq, dropPhase;
    private long n;

    private final double[] voicePhase = new double[8], voiceStep = new double[8], voiceAge = new double[8];
    /** Ausklang der drei Teiltöne je Stimme, schrittweise statt mit exp() je Abtastwert. */
    private static final double D1 = Math.exp(-1.7 / RATE), D2 = Math.exp(-3.0 / RATE), D3 = Math.exp(-11.0 / RATE);
    private final double[] e1 = new double[8], e2 = new double[8], e3 = new double[8];
    private int voice, note, scalePos = 3;
    private long nextNote = RATE / 4;

    Synth(int type) {
        this.type = type;
        java.util.Arrays.fill(voiceAge, 1e9);
    }

    private double white() {
        return random.nextFloat() * 2 - 1;
    }

    private double pink() {
        double w = white();
        pink[0] = 0.99886 * pink[0] + w * 0.0555179;
        pink[1] = 0.99332 * pink[1] + w * 0.0750759;
        pink[2] = 0.96900 * pink[2] + w * 0.1538520;
        pink[3] = 0.86650 * pink[3] + w * 0.3104856;
        pink[4] = 0.55000 * pink[4] + w * 0.5329522;
        pink[5] = -0.7616 * pink[5] - w * 0.0168980;
        double out = pink[0] + pink[1] + pink[2] + pink[3] + pink[4] + pink[5] + pink[6] + w * 0.5362;
        pink[6] = w * 0.115926;
        return out * 0.11;
    }

    private double brown() {
        brown = brown * 0.996 + white() * 0.04;
        return brown;
    }

    /** Nächster Wert, ungefähr -1 bis 1. */
    double next() {
        double t = n++ / (double) RATE;
        switch (type) {
            case WHITE:
                return white() * 0.28;
            case PINK:
                return pink() * 0.9;
            case BROWN:
                return brown() * 0.7;
            case RAIN: {
                double p = pink();
                low += 0.06 * (p - low);
                if (random.nextInt(RATE / 14) == 0) {
                    drop = 0.10 + 0.15 * random.nextDouble();
                    dropFreq = 900 + random.nextInt(2200);
                }
                drop *= 0.9975;
                dropPhase += 2 * Math.PI * dropFreq / RATE;
                return (p - low) * 0.85 + Math.sin(dropPhase) * drop * 0.5;
            }
            case SEA: {
                double wave = 0.5 + 0.5 * Math.sin(2 * Math.PI * t / 9.5) * Math.cos(2 * Math.PI * t / 31);
                double p = pink();
                low += (0.03 + 0.25 * wave) * (p - low);
                return low * (0.3 + 0.8 * wave * wave);
            }
            case HEART: {
                double b = t % 1.0; // 60 Schläge pro Minute
                return thump(b, 52) * 0.75 + thump(b - 0.32, 64) * 0.5 + brown() * 0.18;
            }
            case SHUSH: {
                double b = t % 2.2;
                double e = b < 0.25 ? b / 0.25 : b < 1.2 ? 1 : b < 1.7 ? (1.7 - b) / 0.5 : 0;
                high += 0.55 * (white() - high);
                band += 0.12 * (high - band);
                return (high - band) * e * 0.6;
            }
            case CRICKETS: {
                // Zwei Grillen mit eigenem Takt, darunter ein Hauch Wind.
                double a = t % 1.35, b = (t + 0.5) % 1.9;
                return chirp(a, 4150, t) * 0.07 + chirp(b, 3720, t) * 0.05 + wind(t) * 0.35;
            }
            case FOREST: {
                double b = t % 17;
                return wind(t) * 0.95 + (hoot(b - 6, 0.5) + hoot(b - 6.9, 0.9)) * 0.1;
            }
            case DEEP: {
                if (n >= nextNote) {
                    nextNote = n + RATE / 2 + random.nextInt(RATE * 3);
                    drop = 0.13;
                    dropFreq = 260 + random.nextInt(260);
                }
                drop *= 0.99984;
                dropFreq *= 1.000045;
                dropPhase += 2 * Math.PI * dropFreq / RATE;
                low += 0.012 * (brown() - low);
                return low * (0.45 + 0.12 * Math.sin(2 * Math.PI * t / 11)) + Math.sin(dropPhase) * drop * (1 - drop * 5) * 0.6;
            }
            case SPACE: {
                // Ein weicher Klang aus vier Tönen, die langsam auf- und abschwellen.
                double out = 0;
                for (int i = 0; i < 4; i++) out += Math.sin(2 * Math.PI * PAD[i] * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * t / (13 + i * 5) + i * 1.7));
                return out * 0.13 + brown() * 0.05;
            }
            case MORNING: {
                if (n >= nextNote) {
                    nextNote = n + RATE + random.nextInt(RATE * 4);
                    dropFreq = 2300 + random.nextInt(1100);
                    drop = t;
                    high = 2 + random.nextInt(4);
                }
                double since = t - drop, k = Math.floor(since / 0.16), b = since - k * 0.16;
                double e = k < high && b < 0.11 ? Math.sin(Math.PI * b / 0.11) : 0;
                dropPhase += 2 * Math.PI * (dropFreq + 600 * b / 0.11) / RATE;
                return Math.sin(dropPhase) * e * 0.06 + wind(t) * 0.4;
            }
            case CITY: {
                // Weit weg rollt ab und zu etwas vorbei.
                double pass = Math.max(0, Math.sin(2 * Math.PI * t / 14));
                low += (0.02 + 0.05 * pass) * (pink() - low);
                return low * (0.4 + 0.6 * pass) + brown() * 0.1;
            }
            case JUNGLE: {
                // Viele leise Insekten, ab und zu ruft weit weg ein Vogel in zwei Tönen.
                double a = t % 0.8, b = (t + 0.3) % 1.15, k = t % 13;
                return chirp(a, 3300, t) * 0.035 + chirp(b, 2850, t) * 0.03 + (call(k - 4, 620) + call(k - 4.7, 540) + call(k - 9, 830) * 0.6) * 0.07 + wind(t) * 0.4;
            }
            case ICE:
                // Langer Wind, darin ein ganz leises Pfeifen.
                return wind(t) * 0.85 + Math.sin(2 * Math.PI * 392 * t + 3 * Math.sin(2 * Math.PI * t / 6)) * 0.012 * Math.max(0, Math.sin(2 * Math.PI * t / 15));
            case FAIRYLAND:
                return musicBox() * 0.3 + wind(t) * 0.25;
            default:
                return musicBox();
        }
    }

    private static final double[] PAD = {130.81, 196.0, 261.63, 329.63};

    private double wind(double t) {
        double gust = 0.5 + 0.3 * Math.sin(2 * Math.PI * t / 8.3) + 0.2 * Math.sin(2 * Math.PI * t / 19);
        band += (0.015 + 0.05 * gust) * (pink() - band);
        return band * (0.5 + gust);
    }

    /** Drei kurze Zirper. */
    private static double chirp(double b, double freq, double t) {
        if (b > 0.27) return 0;
        double k = b % 0.09;
        return k > 0.055 ? 0 : Math.sin(Math.PI * k / 0.055) * Math.sin(2 * Math.PI * freq * t);
    }

    private static double hoot(double b, double length) {
        if (b < 0 || b > length) return 0;
        return Math.sin(Math.PI * b / length) * Math.sin(2 * Math.PI * (350 * b - 12 * b * b));
    }

    private static double call(double b, double freq) {
        if (b < 0 || b > 0.45) return 0;
        return Math.sin(Math.PI * b / 0.45) * Math.sin(2 * Math.PI * (freq * b + 60 * b * b));
    }

    private static double thump(double b, double freq) {
        if (b < 0 || b > 0.3) return 0;
        return Math.sin(2 * Math.PI * freq * b) * Math.exp(-b * 16) * Math.min(1, b / 0.012);
    }

    private double musicBox() {
        if (n >= nextNote) {
            int semitone;
            double seconds;
            if (type == BRAHMS || type == STAR) {
                int[] song = type == BRAHMS ? BRAHMS_NOTES : STAR_NOTES;
                semitone = song[note];
                seconds = song[note + 1] * (type == BRAHMS ? 0.42 : 0.34);
                note += 2;
                if (note >= song.length) {
                    note = 0;
                    seconds += 2;
                }
            } else {
                scalePos = Math.max(0, Math.min(SCALE.length - 1, scalePos + random.nextInt(5) - 2));
                semitone = SCALE[scalePos];
                seconds = random.nextInt(3) == 0 ? 1.8 : 0.9;
            }
            voice = (voice + 1) % voiceAge.length;
            voiceStep[voice] = 2 * Math.PI * 523.25 * Math.pow(2, semitone / 12.0) / RATE;
            voicePhase[voice] = 0;
            voiceAge[voice] = 0;
            e1[voice] = e2[voice] = e3[voice] = 1;
            nextNote = n + (long) (seconds * RATE);
        }
        double out = 0;
        for (int i = 0; i < voiceAge.length; i++) {
            double a = voiceAge[i] / RATE;
            if (a > 5) continue;
            double p = voicePhase[i];
            double v = Math.sin(p) * e1[i];
            if (e2[i] > 0.001) v += 0.22 * Math.sin(p * 2) * e2[i];
            if (e3[i] > 0.001) v += 0.12 * Math.sin(p * 5.4) * e3[i];
            out += Math.min(1, a / 0.004) * v;
            e1[i] *= D1;
            e2[i] *= D2;
            e3[i] *= D3;
            voicePhase[i] = p + voiceStep[i];
            voiceAge[i]++;
        }
        return out * 0.26;
    }
}
