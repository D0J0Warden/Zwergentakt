package app.zwergentakt;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Zeichnet die Figuren des Schattentheaters, alle selbst entworfen. Jede ist ungefähr 1 breit, steht auf y = 0 und schaut nach rechts.
 * Was fliegt oder schwimmt, liegt um den Nullpunkt herum.
 */
final class Shade {
    static final int HARE = 0, CAT = 1, HEDGEHOG = 2, SNAIL = 3, ELEPHANT = 4, BIRD = 5, BUTTERFLY = 6, TREE = 7,
            FOX = 8, DEER = 9, BEAR = 10, SQUIRREL = 11, OWL = 12, FIR = 13, BUSH = 14, MUSHROOM = 15,
            FISH = 16, WHALE = 17, JELLY = 18, TURTLE = 19, OCTOPUS = 20, SEAHORSE = 21, WEED = 22,
            ROCKET = 23, ASTRONAUT = 24, PLANET = 25, UFO = 26, COMET = 27, ROVER = 28, CRATER = 29,
            COW = 30, SHEEP = 31, PIG = 32, HEN = 33, HORSE = 34, TRACTOR = 35, BARN = 36,
            CAR = 37, BUS = 38, BIKE = 39, FIRE = 40, DOG = 41, PLANE = 42, HOTAIR = 43, HOUSE = 44, TOWER = 45,
            SNOWMAN = 46, LANTERNS = 47, BASKET = 48, CAKE = 49, BALLOONS = 50, MOON = 51, BED = 52, STAR = 53, CHILD = 54,
            TIGER = 55, MONKEY = 56, CROC = 57, SNAKE = 58, PARROT = 59, PALM = 60, FERN = 61,
            PENGUIN = 62, POLAR = 63, SEAL = 64, ICEBERG = 65, IGLOO = 66,
            UNICORN = 67, KNIGHT = 68, PRINCESS = 69, FROG = 70, DRAGON = 71, FAIRY = 72, CASTLE = 73,
            WITCH = 74, WIZARD = 75, DWARF = 76, KING = 77, WOLF = 78, GHOST = 79, GOOSE = 80, COACH = 81;
    /** Mit Artikel, für das Suchspiel. */
    static final String[] NAMES = {"der Hase", "die Katze", "der Igel", "die Schnecke", "der Elefant", "der Vogel", "der Schmetterling", "der Baum",
            "der Fuchs", "das Reh", "der Bär", "das Eichhörnchen", "die Eule", "die Tanne", "der Busch", "der Pilz",
            "der Fisch", "der Wal", "die Qualle", "die Schildkröte", "der Krake", "das Seepferdchen", "die Wasserpflanze",
            "die Rakete", "der Mensch im Raumanzug", "der Planet", "die fliegende Untertasse", "der Komet", "das Mondauto", "der Krater",
            "die Kuh", "das Schaf", "das Schwein", "das Huhn", "das Pferd", "der Traktor", "die Scheune",
            "das Auto", "der Bus", "das Fahrrad", "das Feuerwehrauto", "der Hund", "das Flugzeug", "der Heißluftballon", "das Haus", "das Hochhaus",
            "der Schneemann", "das Laternenkind", "das Osterkörbchen", "die Geburtstagstorte", "die Luftballons", "der Mond", "das Bett", "der Stern", "das Kind",
            "der Tiger", "der Affe", "das Krokodil", "die Schlange", "der Papagei", "die Palme", "der Farn",
            "der Pinguin", "der Eisbär", "die Robbe", "der Eisberg", "das Iglu",
            "das Einhorn", "der Ritter", "die Prinzessin", "der Froschkönig", "der Drache", "die Fee", "das Schloss",
            "die Hexe", "der Zauberer", "der Zwerg", "der König", "der Wolf", "das Schlossgespenst", "die goldene Gans", "die Kürbiskutsche"};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int ink, light;
    /** Wie weit ein Kunststück gerade ist, 0 bis 1: Maul des Drachen, Schwert des Ritters, Tanz der Prinzessin. */
    float act;
    /** Wie weit es in der Zeit ist, 0 bis 1. */
    float phase;
    /** Hell für alles, was glitzert. */
    int bright;
    private Canvas c;

    /** Farbe der Figur und des Lichts dahinter, das durch Augen und Fenster scheint. */
    void colors(int ink, int light) {
        this.ink = ink;
        this.light = light;
    }

    Paint paint() {
        return fill;
    }

    static boolean air(int kind) {
        switch (kind) {
            case BIRD: case BUTTERFLY: case OWL: case FISH: case WHALE: case JELLY: case TURTLE: case OCTOPUS: case SEAHORSE:
            case ROCKET: case PLANET: case UFO: case COMET: case PLANE: case HOTAIR: case BALLOONS: case MOON: case STAR:
            case PARROT: case DRAGON: case FAIRY: case WITCH: case GHOST:
                return true;
            default:
                return false;
        }
    }

    /** Größe in Anteilen der kürzeren Bildseite. */
    static float size(int kind) {
        switch (kind) {
            case SNAIL: case MUSHROOM: case HEN: case BUTTERFLY: case STAR: return 0.16f;
            case BIRD: case OWL: case FISH: case SEAHORSE: case SQUIRREL: case BASKET: return 0.2f;
            case ELEPHANT: case COW: case HORSE: case DEER: case BEAR: case TRACTOR: case BUS: case FIRE: case POLAR: case UNICORN: case DRAGON: return 0.38f;
            case WHALE: return 0.5f;
            case TREE: case FIR: case PALM: case CASTLE: return 0.5f;
            case ICEBERG: return 0.44f;
            case TIGER: case CROC: case IGLOO: case FERN: case WITCH: case WOLF: case COACH: return 0.34f;
            case KNIGHT: case PRINCESS: case MONKEY: case SEAL: case WIZARD: case KING: return 0.28f;
            case FROG: case FAIRY: case PARROT: case PENGUIN: case DWARF: case GOOSE: case GHOST: return 0.22f;
            case BARN: case HOUSE: case TOWER: return 0.48f;
            case BUSH: return 0.3f;
            case CAR: case BIKE: case ROVER: case PLANE: case ROCKET: case HOTAIR: return 0.3f;
            case OCTOPUS: case JELLY: case UFO: case TURTLE: return 0.26f;
            case WEED: return 0.3f;
            case CRATER: return 0.36f;
            case CAKE: case SNOWMAN: case BALLOONS: case LANTERNS: return 0.28f;
            default: return 0.26f;
        }
    }

    /** Tempo in Bildbreiten je Sekunde. */
    static float speed(int kind) {
        switch (kind) {
            case SNAIL: case SNAKE: case CROC: case SEAL: case PENGUIN: return 0.03f;
            case BIRD: return 0.1f;
            case HARE: case PLANE: case COMET: return 0.065f;
            case CAR: case BUS: case FIRE: case BIKE: case TRACTOR: case FISH: case ROCKET: case DOG: return 0.055f;
            case WHALE: case PLANET: case HOTAIR: case JELLY: case OCTOPUS: case BALLOONS: return 0.025f;
            default: return 0.037f;
        }
    }

    /** t ist die Zeit in Sekunden und bewegt Beine, Flügel und Flossen. */
    void draw(Canvas canvas, int kind, double t) {
        c = canvas;
        fill.setColor(ink);
        float w = (float) Math.sin(t * 5), slow = (float) Math.sin(t * 1.6);
        switch (kind) {
            case HARE: hare(); break;
            case CAT: cat(w); break;
            case HEDGEHOG: hedgehog(w); break;
            case SNAIL: snail(slow); break;
            case ELEPHANT: elephant((float) Math.sin(t * 3)); break;
            case BIRD: bird((float) Math.sin(t * 8)); break;
            case BUTTERFLY: butterfly((float) Math.abs(Math.sin(t * 5))); break;
            case TREE: tree(slow); break;
            case FOX: fox(w); break;
            case DEER: deer(w); break;
            case BEAR: bear((float) Math.sin(t * 3)); break;
            case SQUIRREL: squirrel(slow); break;
            case OWL: owl((float) Math.sin(t * 6)); break;
            case FIR: fir(slow); break;
            case BUSH: bush(slow); break;
            case MUSHROOM: mushroom(); break;
            case FISH: fish(w); break;
            case WHALE: whale(slow, t); break;
            case JELLY: jelly(t); break;
            case TURTLE: turtle((float) Math.sin(t * 2.4)); break;
            case OCTOPUS: octopus(t); break;
            case SEAHORSE: seahorse(w); break;
            case WEED: weed(t); break;
            case ROCKET: rocket(t); break;
            case ASTRONAUT: astronaut((float) Math.sin(t * 2.5)); break;
            case PLANET: planet(); break;
            case UFO: ufo(slow); break;
            case COMET: comet(t); break;
            case ROVER: rover(t); break;
            case CRATER: crater(); break;
            case COW: cow((float) Math.sin(t * 3)); break;
            case SHEEP: sheep((float) Math.sin(t * 3.4)); break;
            case PIG: pig(w); break;
            case HEN: hen(w); break;
            case HORSE: horse(w); break;
            case TRACTOR: tractor(t); break;
            case BARN: barn(); break;
            case CAR: car(t); break;
            case BUS: bus(t); break;
            case BIKE: bike(t); break;
            case FIRE: fire(t); break;
            case DOG: dog(w); break;
            case PLANE: plane(t); break;
            case HOTAIR: hotair(); break;
            case HOUSE: house(); break;
            case TOWER: tower(); break;
            case SNOWMAN: snowman(slow); break;
            case LANTERNS: lantern((float) Math.sin(t * 3.4)); break;
            case BASKET: basket(); break;
            case CAKE: cake(t); break;
            case BALLOONS: balloons(slow); break;
            case MOON: moon(); break;
            case BED: bed(slow); break;
            case STAR: star(0, 0, 0.5f, 0.22f); break;
            case CHILD: child((float) Math.sin(t * 3.4), 0); break;
            case TIGER: tiger(w); break;
            case MONKEY: monkey(w, slow); break;
            case CROC: croc(slow, (float) Math.sin(t * 3)); break;
            case SNAKE: snake(t); break;
            case PARROT: parrot((float) Math.sin(t * 7)); break;
            case PALM: palm(slow); break;
            case FERN: fern(slow); break;
            case PENGUIN: penguin((float) Math.sin(t * 3.4)); break;
            case POLAR: polar((float) Math.sin(t * 3)); break;
            case SEAL: seal(slow); break;
            case ICEBERG: iceberg(); break;
            case IGLOO: igloo(); break;
            case UNICORN: unicorn(w); break;
            case KNIGHT: knight((float) Math.sin(t * 3)); break;
            case PRINCESS: princess((float) Math.sin(t * 2.6), t); break;
            case FROG: frog(slow); break;
            case DRAGON: dragon(0.45f + 0.55f * (float) Math.sin(t * 3.4), slow); break;
            case FAIRY: fairy((float) Math.abs(Math.sin(t * 5)), slow); break;
            case CASTLE: castle(slow); break;
            case WITCH: witch(w, slow); break;
            case WIZARD: wizard((float) Math.sin(t * 2.6)); break;
            case DWARF: dwarf((float) Math.sin(t * 3.4)); break;
            case KING: king((float) Math.sin(t * 2.4)); break;
            case WOLF: wolf(w); break;
            case GHOST: ghost(t); break;
            case GOOSE: goose((float) Math.sin(t * 3.4)); break;
            case COACH: coach(t); break;
            default: break;
        }
    }

    // ---------------------------------------------------------------- Bausteine

    private void oval(float x, float y, float w, float h, float turn) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(w, h);
        c.drawCircle(0, 0, 0.5f, fill);
        c.restore();
    }

    private void dot(float x, float y, float r) {
        c.drawCircle(x, y, r, fill);
    }

    private void limb(float a, float b, float x, float y, float thick) {
        float r = thick / 2;
        c.save();
        c.translate(a, b);
        c.rotate((float) Math.toDegrees(Math.atan2(y - b, x - a)));
        float far = (float) Math.hypot(x - a, y - b);
        c.drawRect(0, -r, far, r, fill);
        c.drawCircle(0, 0, r, fill);
        c.drawCircle(far, 0, r, fill);
        c.restore();
    }

    /** Mehrere Glieder hintereinander. */
    private void chain(float thick, float... p) {
        for (int i = 0; i + 3 < p.length; i += 2) limb(p[i], p[i + 1], p[i + 2], p[i + 3], thick);
    }

    private void corner(float... p) {
        path.reset();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        c.drawPath(path, fill);
    }

    /** Runder Umriss durch alle Punkte. */
    private void blob(float... p) {
        int n = p.length / 2;
        path.reset();
        path.moveTo(p[0], p[1]);
        for (int i = 0; i < n; i++) {
            int a = (i + n - 1) % n * 2, b = i * 2, d = (i + 1) % n * 2, e = (i + 2) % n * 2;
            for (int k = 1; k <= 6; k++) {
                float s = k / 6f;
                path.lineTo(bend(p[a], p[b], p[d], p[e], s), bend(p[a + 1], p[b + 1], p[d + 1], p[e + 1], s));
            }
        }
        path.close();
        c.drawPath(path, fill);
    }

    private static float bend(float a, float b, float d, float e, float s) {
        return 0.5f * (2 * b + (d - a) * s + (2 * a - 5 * b + 4 * d - e) * s * s + (3 * b - a - 3 * d + e) * s * s * s);
    }

    /** Was danach kommt, ist ausgeschnitten: Dort scheint das Licht durch. */
    private void cut() {
        fill.setColor(light);
    }

    private void solid() {
        fill.setColor(ink);
    }

    private void eye(float x, float y) {
        cut();
        dot(x, y, 0.022f);
        solid();
    }

    /** Vier Beine, die hinteren zuerst. */
    private void legs(float back, float front, float top, float thick, float step) {
        limb(back, top, back + step, -thick / 2, thick);
        limb(back + thick * 1.5f, top, back + thick * 1.5f - step, -thick / 2, thick);
        limb(front, top, front - step, -thick / 2, thick);
        limb(front + thick * 1.5f, top, front + thick * 1.5f + step, -thick / 2, thick);
    }

    private void wheel(float x, float r, double t) {
        solid();
        dot(x, -r, r);
        cut();
        dot(x, -r, r * 0.55f);
        solid();
        dot(x, -r, r * 0.2f);
        for (int i = 0; i < 3; i++) {
            double a = t * 2.4 + i * Math.PI / 3;
            float dx = (float) Math.cos(a) * r * 0.6f, dy = (float) Math.sin(a) * r * 0.6f;
            limb(x - dx, -r - dy, x + dx, -r + dy, r * 0.14f);
        }
    }

    // ---------------------------------------------------------------- Wiese

    private void hare() {
        blob(-0.36f, -0.06f, -0.4f, -0.26f, -0.24f, -0.44f, -0.02f, -0.44f, 0.16f, -0.36f, 0.24f, -0.2f, 0.14f, -0.04f, -0.16f, -0.02f);
        blob(0.1f, -0.44f, 0.2f, -0.58f, 0.34f, -0.56f, 0.43f, -0.44f, 0.38f, -0.35f, 0.2f, -0.32f);
        oval(0.13f, -0.74f, 0.1f, 0.42f, -18);
        oval(0.25f, -0.75f, 0.1f, 0.42f, -3);
        oval(-0.42f, -0.26f, 0.15f, 0.15f, 0);
        limb(0.14f, -0.18f, 0.24f, -0.03f, 0.08f);
        limb(-0.3f, -0.04f, -0.08f, -0.04f, 0.08f);
        eye(0.3f, -0.48f);
    }

    private void cat(float w) {
        blob(-0.34f, -0.42f, -0.12f, -0.47f, 0.14f, -0.48f, 0.24f, -0.38f, 0.16f, -0.24f, -0.1f, -0.25f, -0.32f, -0.22f);
        oval(0.32f, -0.55f, 0.27f, 0.24f, 0);
        corner(0.2f, -0.57f, 0.21f, -0.77f, 0.33f, -0.65f);
        corner(0.31f, -0.65f, 0.42f, -0.77f, 0.44f, -0.57f);
        legs(-0.3f, 0.07f, -0.3f, 0.07f, w * 0.06f);
        chain(0.06f, -0.32f, -0.4f, -0.45f, -0.5f, -0.48f, -0.64f, -0.42f + w * 0.03f, -0.78f);
        eye(0.37f, -0.57f);
    }

    private void hedgehog(float w) {
        for (int i = 0; i <= 11; i++) {
            double a = Math.PI * (1.03 - i / 11.0 * 0.86);
            float dx = (float) Math.cos(a), dy = -(float) Math.sin(a), sx = -dy, sy = dx;
            corner(-0.06f + dx * 0.28f + sx * 0.05f, -0.12f + dy * 0.28f + sy * 0.05f, -0.06f + dx * 0.45f, -0.12f + dy * 0.45f, -0.06f + dx * 0.28f - sx * 0.05f, -0.12f + dy * 0.28f - sy * 0.05f);
        }
        blob(-0.4f, -0.05f, -0.38f, -0.3f, -0.1f, -0.46f, 0.18f, -0.34f, 0.34f, -0.2f, 0.48f, -0.13f, 0.44f, -0.07f, 0.2f, -0.03f, -0.2f, -0.02f);
        dot(0.49f, -0.13f, 0.035f);
        limb(0.12f, -0.06f, 0.12f + w * 0.03f, -0.02f, 0.07f);
        limb(-0.2f, -0.06f, -0.2f - w * 0.03f, -0.02f, 0.07f);
        eye(0.31f, -0.16f);
    }

    private void snail(float s) {
        blob(-0.48f, -0.02f, -0.3f, -0.1f, 0.2f, -0.1f, 0.3f, -0.2f, 0.34f, -0.36f, 0.45f, -0.36f, 0.46f, -0.2f, 0.38f, -0.04f, 0.1f, 0);
        oval(-0.06f, -0.32f, 0.52f, 0.5f, 0);
        limb(0.39f, -0.34f, 0.35f + s * 0.02f, -0.54f, 0.025f);
        limb(0.42f, -0.34f, 0.5f + s * 0.02f, -0.52f, 0.025f);
        dot(0.35f + s * 0.02f, -0.55f, 0.03f);
        dot(0.5f + s * 0.02f, -0.53f, 0.03f);
        // Das Schneckenhaus hat eine helle Windung.
        cut();
        for (int i = 0; i < 22; i++) {
            double a = i * 0.42;
            float r = 0.2f - i * 0.0082f;
            dot(-0.06f + (float) Math.cos(a) * r, -0.32f + (float) Math.sin(a) * r, 0.014f);
        }
        solid();
    }

    private void elephant(float w) {
        blob(-0.42f, -0.36f, -0.42f, -0.6f, -0.24f, -0.74f, 0.04f, -0.73f, 0.2f, -0.6f, 0.2f, -0.34f, 0, -0.26f, -0.26f, -0.26f);
        blob(0.06f, -0.58f, 0.16f, -0.76f, 0.34f, -0.76f, 0.43f, -0.6f, 0.44f, -0.42f, 0.3f, -0.36f, 0.12f, -0.4f);
        chain(0.1f, 0.4f, -0.5f, 0.45f, -0.34f, 0.44f + w * 0.01f, -0.2f);
        chain(0.075f, 0.44f + w * 0.01f, -0.2f, 0.49f + w * 0.02f, -0.1f, 0.57f + w * 0.03f, -0.1f);
        corner(0.36f, -0.46f, 0.57f, -0.4f, 0.36f, -0.36f);
        legs(-0.34f, 0.0f, -0.34f, 0.13f, w * 0.035f);
        limb(-0.41f, -0.56f, -0.49f, -0.34f + w * 0.02f, 0.03f);
        // Das Ohr zeichnet sich als heller Bogen ab.
        cut();
        for (int i = 0; i <= 12; i++) {
            double a = 1.3 + i * 0.28;
            dot(0.19f + (float) Math.cos(a) * 0.12f, -0.57f + (float) Math.sin(a) * 0.15f, 0.009f);
        }
        solid();
        eye(0.34f, -0.6f);
    }

    private void bird(float w) {
        blob(-0.3f, 0, -0.1f, -0.1f, 0.14f, -0.13f, 0.28f, -0.14f, 0.34f, -0.05f, 0.2f, 0.07f, -0.06f, 0.09f);
        corner(0.3f, -0.1f, 0.46f, -0.04f, 0.3f, -0.01f);
        corner(-0.18f, -0.02f, -0.5f, -0.1f, -0.44f, 0, -0.5f, 0.09f, -0.18f, 0.05f);
        blob(-0.14f, -0.02f, 0.14f, -0.04f, 0.04f, -0.22f * w, -0.16f, -0.48f * w, -0.16f, -0.2f * w);
        eye(0.25f, -0.07f);
    }

    private void butterfly(float open) {
        float w = 0.25f + open * 0.75f;
        c.save();
        c.rotate(18);
        oval(0.21f * w, -0.14f, 0.36f * w, 0.34f, 24);
        oval(-0.21f * w, -0.14f, 0.36f * w, 0.34f, -24);
        oval(0.16f * w, 0.15f, 0.28f * w, 0.28f, -20);
        oval(-0.16f * w, 0.15f, 0.28f * w, 0.28f, 20);
        cut();
        oval(0.22f * w, -0.16f, 0.12f * w, 0.12f, 24);
        oval(-0.22f * w, -0.16f, 0.12f * w, 0.12f, -24);
        solid();
        oval(0, 0, 0.07f, 0.44f, 0);
        limb(0, -0.2f, 0.09f, -0.36f, 0.018f);
        limb(0, -0.2f, -0.09f, -0.36f, 0.018f);
        c.restore();
    }

    private void tree(float s) {
        s *= 0.012f;
        corner(-0.08f, 0.08f, -0.035f, -0.5f, 0.035f, -0.5f, 0.08f, 0.08f);
        limb(0, -0.35f, 0.16f, -0.55f, 0.04f);
        float[] p = {0, -0.76f, 0.5f, -0.24f, -0.6f, 0.34f, 0.25f, -0.6f, 0.34f, -0.26f, -0.82f, 0.32f, 0.27f, -0.82f, 0.32f, 0, -0.98f, 0.36f, 0, -0.56f, 0.3f};
        for (int i = 0; i < p.length; i += 3) dot(p[i] + s, p[i + 1], p[i + 2] / 2);
    }

    // ---------------------------------------------------------------- Wald

    private void fox(float w) {
        blob(-0.24f, -0.38f, -0.02f, -0.42f, 0.14f, -0.42f, 0.18f, -0.28f, 0, -0.22f, -0.22f, -0.22f);
        legs(-0.2f, 0.06f, -0.28f, 0.055f, w * 0.06f);
        blob(0.1f, -0.44f, 0.16f, -0.58f, 0.28f, -0.58f, 0.38f, -0.46f, 0.5f, -0.4f, 0.38f, -0.35f, 0.2f, -0.34f);
        corner(0.13f, -0.52f, 0.13f, -0.72f, 0.24f, -0.58f);
        corner(0.21f, -0.57f, 0.27f, -0.73f, 0.33f, -0.54f);
        float s = w * 0.02f;
        blob(-0.2f, -0.32f, -0.34f, -0.3f + s, -0.5f, -0.38f + s, -0.56f, -0.52f + s, -0.42f, -0.54f + s, -0.28f, -0.46f);
        cut();
        blob(-0.56f, -0.52f + s, -0.5f, -0.44f + s, -0.47f, -0.48f + s, -0.48f, -0.53f + s);
        solid();
        eye(0.3f, -0.47f);
    }

    private void deer(float w) {
        blob(-0.32f, -0.5f, -0.1f, -0.56f, 0.12f, -0.56f, 0.18f, -0.44f, 0.04f, -0.36f, -0.28f, -0.34f);
        corner(0.02f, -0.5f, 0.2f, -0.84f, 0.3f, -0.8f, 0.18f, -0.42f);
        blob(0.16f, -0.82f, 0.24f, -0.92f, 0.34f, -0.88f, 0.47f, -0.8f, 0.44f, -0.74f, 0.28f, -0.74f);
        oval(0.14f, -0.93f, 0.16f, 0.07f, 28);
        chain(0.028f, 0.24f, -0.9f, 0.2f, -1.04f, 0.24f, -1.18f);
        chain(0.028f, 0.27f, -0.9f, 0.32f, -1.03f, 0.4f, -1.14f);
        limb(0.205f, -1.04f, 0.12f, -1.1f, 0.024f);
        limb(0.32f, -1.03f, 0.42f, -1.03f, 0.024f);
        legs(-0.28f, 0.06f, -0.4f, 0.048f, w * 0.06f);
        oval(-0.34f, -0.51f, 0.1f, 0.07f, 30);
        eye(0.31f, -0.83f);
        cut();
        dot(-0.2f, -0.49f, 0.016f);
        dot(-0.1f, -0.5f, 0.016f);
        dot(-0.15f, -0.44f, 0.016f);
        dot(-0.02f, -0.49f, 0.016f);
        solid();
    }

    private void bear(float w) {
        blob(-0.42f, -0.3f, -0.4f, -0.52f, -0.2f, -0.62f, 0.02f, -0.64f, 0.18f, -0.56f, 0.2f, -0.3f, 0, -0.2f, -0.28f, -0.2f);
        legs(-0.34f, -0.0f, -0.3f, 0.13f, w * 0.04f);
        blob(0.1f, -0.54f, 0.18f, -0.68f, 0.32f, -0.68f, 0.38f, -0.56f, 0.5f, -0.52f, 0.5f, -0.44f, 0.34f, -0.4f, 0.16f, -0.38f);
        oval(0.16f, -0.69f, 0.12f, 0.12f, 0);
        oval(0.3f, -0.71f, 0.11f, 0.11f, 0);
        oval(-0.42f, -0.46f, 0.1f, 0.1f, 0);
        eye(0.34f, -0.57f);
    }

    private void squirrel(float s) {
        blob(-0.12f, -0.02f, -0.18f, -0.22f, -0.04f, -0.44f, 0.12f, -0.46f, 0.18f, -0.26f, 0.16f, -0.03f);
        oval(0.17f, -0.55f, 0.28f, 0.24f, 10);
        corner(0.06f, -0.6f, 0.07f, -0.78f, 0.16f, -0.64f);
        corner(0.14f, -0.64f, 0.2f, -0.79f, 0.24f, -0.62f);
        float k = s * 0.02f;
        blob(-0.1f, -0.03f, -0.34f, -0.08f, -0.46f + k, -0.3f, -0.42f + k, -0.58f, -0.22f + k, -0.74f, -0.06f + k, -0.66f, -0.08f + k, -0.54f, -0.2f, -0.5f, -0.22f, -0.3f, -0.12f, -0.16f);
        chain(0.06f, 0.1f, -0.32f, 0.22f, -0.3f, 0.27f, -0.37f);
        dot(0.3f, -0.4f, 0.055f);
        limb(0.02f, -0.03f, 0.24f, -0.03f, 0.07f);
        eye(0.22f, -0.58f);
    }

    private void owl(float w) {
        blob(-0.26f * 1f, -0.3f * w, -0.5f, -0.34f * w, -0.44f, -0.12f * w + 0.05f, -0.16f, 0.1f, -0.1f, -0.06f);
        blob(0.26f * 1f, -0.3f * w, 0.5f, -0.34f * w, 0.44f, -0.12f * w + 0.05f, 0.16f, 0.1f, 0.1f, -0.06f);
        blob(-0.17f, -0.2f, -0.16f, 0.1f, -0.06f, 0.26f, 0.06f, 0.26f, 0.16f, 0.1f, 0.17f, -0.2f, 0.06f, -0.28f, -0.06f, -0.28f);
        corner(-0.17f, -0.18f, -0.17f, -0.37f, -0.04f, -0.26f);
        corner(0.17f, -0.18f, 0.17f, -0.37f, 0.04f, -0.26f);
        cut();
        dot(-0.075f, -0.16f, 0.06f);
        dot(0.075f, -0.16f, 0.06f);
        solid();
        dot(-0.07f, -0.155f, 0.026f);
        dot(0.07f, -0.155f, 0.026f);
        corner(-0.025f, -0.12f, 0.025f, -0.12f, 0, -0.06f);
    }

    private void fir(float s) {
        s *= 0.012f;
        corner(-0.05f, 0.08f, -0.05f, -0.2f, 0.05f, -0.2f, 0.05f, 0.08f);
        corner(-0.34f, -0.14f, s, -0.58f, 0.34f, -0.14f);
        corner(-0.28f + s, -0.4f, 1.5f * s, -0.84f, 0.28f + s, -0.4f);
        corner(-0.2f + 1.5f * s, -0.68f, 2 * s, -1.1f, 0.2f + 1.5f * s, -0.68f);
    }

    private void bush(float s) {
        s *= 0.012f;
        blob(-0.5f, 0.06f, -0.52f, -0.16f, -0.38f + s, -0.32f, -0.24f + s, -0.34f, -0.12f + s, -0.48f, 0.08f + s, -0.5f, 0.2f + s, -0.38f, 0.36f + s, -0.36f, 0.5f, -0.18f, 0.5f, 0.06f);
    }

    private void mushroom() {
        blob(-0.1f, 0.02f, -0.09f, -0.26f, 0.09f, -0.26f, 0.12f, 0.02f);
        blob(-0.38f, -0.26f, -0.26f, -0.48f, 0, -0.58f, 0.26f, -0.48f, 0.38f, -0.26f, 0, -0.22f);
        cut();
        oval(-0.16f, -0.38f, 0.1f, 0.08f, 0);
        oval(0.05f, -0.46f, 0.1f, 0.08f, 0);
        oval(0.2f, -0.34f, 0.08f, 0.06f, 0);
        solid();
    }

    // ---------------------------------------------------------------- Meer

    private void fish(float w) {
        blob(-0.24f, 0, -0.06f, -0.18f, 0.18f, -0.19f, 0.4f, -0.04f, 0.4f, 0.03f, 0.18f, 0.17f, -0.06f, 0.16f);
        corner(-0.18f, 0, -0.44f, -0.2f + w * 0.03f, -0.37f, 0, -0.44f, 0.2f - w * 0.03f);
        blob(-0.04f, -0.14f, 0.02f, -0.3f, 0.2f, -0.15f);
        cut();
        dot(0.25f, -0.05f, 0.032f);
        corner(0.0f, 0.02f, -0.12f, -0.05f + w * 0.02f, -0.1f, 0.1f - w * 0.02f);
        solid();
    }

    private void whale(float s, double t) {
        blob(-0.34f, 0, -0.16f, -0.16f, 0.12f, -0.22f, 0.36f, -0.16f, 0.48f, 0, 0.42f, 0.13f, 0.2f, 0.19f, -0.06f, 0.15f);
        float k = s * 0.03f;
        blob(-0.3f, 0.02f, -0.42f, -0.08f + k, -0.58f, -0.2f + k, -0.5f, -0.05f + k, -0.56f, 0.06f + k, -0.38f, 0.04f);
        blob(0.1f, 0.12f, 0.02f, 0.28f + k, -0.08f, 0.28f + k, 0.0f, 0.12f);
        cut();
        dot(0.34f, -0.02f, 0.02f);
        for (int i = 0; i < 9; i++) dot(0.43f - i * 0.035f, 0.055f + (float) Math.sin(i * 0.35) * 0.02f, 0.008f);
        solid();
        // Die Fontäne steigt auf und fällt wieder zusammen.
        float up = 0.5f + 0.5f * (float) Math.sin(t * 1.1);
        for (int i = 1; i <= 5; i++) {
            float q = i / 5f * up;
            dot(0.2f - q * q * 0.1f, -0.22f - q * 0.17f, 0.014f);
            dot(0.2f + q * q * 0.1f, -0.22f - q * 0.17f, 0.014f);
        }
    }

    private void jelly(double t) {
        float p = 1 + 0.07f * (float) Math.sin(t * 1.8);
        blob(-0.32f * p, 0, -0.27f * p, -0.24f, 0, -0.38f, 0.27f * p, -0.24f, 0.32f * p, 0, 0.16f, -0.04f, 0, 0.01f, -0.16f, -0.04f);
        for (int i = -2; i <= 2; i++) for (int k = 0; k < 6; k++) {
            float y = k * 0.075f, x = i * 0.12f;
            limb(x + sway(t, k, i), y - 0.03f, x + sway(t, k + 1, i), y + 0.045f, 0.035f - k * 0.004f);
        }
        cut();
        dot(-0.08f, -0.18f, 0.028f);
        dot(0.1f, -0.18f, 0.028f);
        solid();
    }

    private static float sway(double t, int k, int i) {
        return (float) Math.sin(t * 2 - k * 0.8 + i) * 0.012f * k;
    }

    private void turtle(float w) {
        blob(-0.32f, 0.04f, -0.24f, -0.16f, 0, -0.25f, 0.22f, -0.16f, 0.3f, 0.02f, 0.1f, 0.08f, -0.16f, 0.08f);
        blob(0.26f, -0.02f, 0.36f, -0.14f, 0.5f, -0.1f, 0.5f, 0, 0.34f, 0.05f);
        blob(0.1f, 0.04f, 0.24f, 0.04f, 0.16f, 0.16f + w * 0.1f, -0.02f, 0.26f + w * 0.14f, 0, 0.12f);
        blob(-0.3f, 0.02f, -0.2f, 0.07f, -0.34f, 0.18f - w * 0.06f, -0.44f, 0.18f - w * 0.06f);
        cut();
        dot(0.42f, -0.07f, 0.018f);
        oval(-0.13f, -0.07f, 0.1f, 0.09f, 0);
        oval(0.01f, -0.13f, 0.11f, 0.09f, 0);
        oval(0.14f, -0.06f, 0.1f, 0.09f, 0);
        solid();
    }

    private void octopus(double t) {
        blob(-0.2f, 0.02f, -0.25f, -0.22f, -0.12f, -0.42f, 0.12f, -0.42f, 0.25f, -0.22f, 0.2f, 0.02f, 0, 0.06f);
        for (int i = 0; i < 6; i++) {
            float side = i - 2.5f, x = side * 0.075f, y = 0;
            for (int k = 1; k <= 7; k++) {
                float nx = side * (0.075f + k * 0.016f) + (float) Math.sin(t * 2.2 - k * 0.7 + i * 1.3) * 0.011f * k, ny = k * 0.055f;
                limb(x, y, nx, ny, 0.075f - k * 0.007f);
                x = nx;
                y = ny;
            }
        }
        cut();
        dot(-0.08f, -0.14f, 0.042f);
        dot(0.09f, -0.14f, 0.042f);
        solid();
        dot(-0.07f, -0.135f, 0.019f);
        dot(0.1f, -0.135f, 0.019f);
    }

    private void seahorse(float w) {
        blob(-0.02f, -0.34f, 0.1f, -0.46f, 0.2f, -0.38f, 0.2f, -0.31f, 0.42f, -0.28f, 0.42f, -0.23f, 0.2f, -0.24f, 0.08f, -0.18f, 0.15f, -0.02f, 0.1f, 0.14f, 0, 0.24f, -0.08f, 0.22f, 0, 0.08f, -0.08f, -0.06f, -0.07f, -0.22f);
        float x = -0.02f, y = 0.2f;
        for (int i = 0; i < 12; i++) {
            double a = 1.5 - i * 0.48;
            float l = 0.055f - i * 0.0026f, nx = x + (float) Math.cos(a) * l, ny = y + (float) Math.sin(a) * l;
            limb(x, y, nx, ny, 0.085f - i * 0.0045f);
            x = nx;
            y = ny;
        }
        corner(0, -0.38f, 0.02f, -0.53f, 0.08f, -0.44f, 0.14f, -0.53f, 0.15f, -0.4f);
        corner(-0.05f, -0.16f, -0.2f, -0.17f + w * 0.03f, -0.18f, 0.0f - w * 0.02f, -0.05f, 0);
        eye(0.12f, -0.35f);
    }

    private void weed(double t) {
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 0.17f, y = 0.05f, h = 0.085f + (i * 7 % 4) * 0.018f;
            for (int k = 1; k <= 9; k++) {
                float nx = (i - 1.5f) * 0.17f + (float) Math.sin(t * 1.2 - k * 0.55 + i) * 0.014f * k, ny = 0.05f - k * h;
                limb(x, y, nx, ny, 0.07f - k * 0.005f);
                if (k % 2 == i % 2) oval(nx + 0.05f, ny, 0.12f, 0.05f, -25);
                else oval(nx - 0.05f, ny, 0.12f, 0.05f, 25);
                x = nx;
                y = ny;
            }
        }
    }

    // ---------------------------------------------------------------- Weltall

    private void rocket(double t) {
        c.save();
        c.rotate(-18);
        blob(-0.26f, -0.13f, 0.1f, -0.16f, 0.34f, -0.09f, 0.5f, 0, 0.34f, 0.09f, 0.1f, 0.16f, -0.26f, 0.13f);
        corner(-0.26f, -0.1f, -0.12f, -0.13f, -0.2f, -0.3f, -0.4f, -0.32f);
        corner(-0.26f, 0.1f, -0.12f, 0.13f, -0.2f, 0.3f, -0.4f, 0.32f);
        float f = 0.14f + 0.03f * (float) Math.sin(t * 4);
        blob(-0.3f, -0.08f, -0.3f, 0.08f, -0.3f - f, 0.05f, -0.34f - f * 1.5f, 0, -0.3f - f, -0.05f);
        cut();
        dot(0.16f, 0, 0.07f);
        dot(-0.06f, 0, 0.05f);
        solid();
        dot(0.16f, 0.02f, 0.034f);
        c.restore();
    }

    private void astronaut(float w) {
        blob(-0.17f, -0.3f, -0.18f, -0.56f, 0, -0.62f, 0.18f, -0.56f, 0.17f, -0.3f, 0, -0.26f);
        blob(-0.28f, -0.34f, -0.29f, -0.6f, -0.16f, -0.62f, -0.15f, -0.34f);
        dot(0.01f, -0.76f, 0.2f);
        chain(0.12f, 0.12f, -0.52f, 0.26f, -0.46f, 0.36f, -0.6f - w * 0.06f);
        chain(0.12f, -0.1f, -0.52f, -0.2f, -0.38f, -0.1f, -0.3f);
        limb(-0.08f, -0.32f, -0.1f - w * 0.05f, -0.07f, 0.14f);
        limb(0.09f, -0.32f, 0.12f + w * 0.05f, -0.07f, 0.14f);
        cut();
        oval(0.06f, -0.77f, 0.24f, 0.21f, 0);
        solid();
        dot(0.05f, -0.78f, 0.016f);
        dot(0.12f, -0.78f, 0.016f);
    }

    private void planet() {
        dot(0, 0, 0.27f);
        c.save();
        c.rotate(-16);
        // Ring als Kette kleiner Punkte, hinten vom Planeten verdeckt.
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            float x = (float) Math.cos(a) * 0.47f, y = (float) Math.sin(a) * 0.12f;
            boolean front = y > 0;
            if (!front && Math.abs(x) < 0.27f) continue;
            if (front && Math.abs(x) < 0.27f) {
                cut();
                oval(x, y, 0.08f, 0.05f, 0);
                solid();
            } else oval(x, y, 0.08f, 0.04f, 0);
        }
        c.restore();
    }

    private void ufo(float s) {
        blob(-0.5f, -0.02f, -0.2f, -0.14f, 0.2f, -0.14f, 0.5f, -0.02f, 0.2f, 0.09f, -0.2f, 0.09f);
        blob(-0.2f, -0.12f, -0.15f, -0.3f, 0, -0.35f, 0.15f, -0.3f, 0.2f, -0.12f);
        cut();
        blob(-0.13f, -0.15f, -0.1f, -0.26f, 0, -0.29f, 0.1f, -0.26f, 0.13f, -0.15f);
        for (int i = -2; i <= 2; i++) oval(i * 0.16f, -0.02f, 0.06f, 0.05f, 0);
        solid();
        dot(s * 0.02f, -0.19f, 0.05f);
        limb(s * 0.02f, -0.22f, 0.04f + s * 0.03f, -0.265f, 0.014f);
    }

    private void comet(double t) {
        star(0.26f, 0, 0.2f, 0.1f);
        for (int i = 0; i < 9; i++) for (int k = -1; k <= 1; k++) {
            float x = 0.1f - i * 0.068f, y = k * (0.05f + i * 0.012f) + (float) Math.sin(t * 2 + i * 0.6 + k) * 0.012f;
            dot(x, y, 0.03f - i * 0.0027f);
        }
    }

    private void star(float x, float y, float far, float near) {
        float[] p = new float[20];
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float r = i % 2 == 0 ? far : near;
            p[i * 2] = x + (float) Math.cos(a) * r;
            p[i * 2 + 1] = y + (float) Math.sin(a) * r;
        }
        corner(p);
    }

    private void rover(double t) {
        c.drawRoundRect(-0.36f, -0.36f, 0.32f, -0.2f, 0.05f, 0.05f, fill);
        chain(0.045f, 0.16f, -0.34f, 0.16f, -0.6f, 0.26f, -0.6f);
        oval(0.27f, -0.6f, 0.16f, 0.12f, 0);
        chain(0.03f, -0.22f, -0.36f, -0.24f, -0.56f);
        oval(-0.26f, -0.6f, 0.24f, 0.08f, -28);
        wheel(-0.3f, 0.11f, t);
        wheel(0, 0.11f, t);
        wheel(0.3f, 0.11f, t);
        eye(0.3f, -0.6f);
    }

    private void crater() {
        blob(-0.5f, 0.08f, -0.36f, -0.08f, -0.24f, -0.13f, 0.24f, -0.13f, 0.36f, -0.08f, 0.5f, 0.08f);
        cut();
        oval(0, -0.12f, 0.4f, 0.05f, 0);
        solid();
    }

    // ---------------------------------------------------------------- Bauernhof

    private void cow(float w) {
        blob(-0.4f, -0.34f, -0.41f, -0.54f, -0.2f, -0.58f, 0.1f, -0.58f, 0.22f, -0.5f, 0.2f, -0.32f, 0, -0.26f, -0.24f, -0.26f);
        legs(-0.35f, 0.04f, -0.34f, 0.08f, w * 0.04f);
        blob(0.14f, -0.52f, 0.22f, -0.68f, 0.34f, -0.68f, 0.48f, -0.52f, 0.48f, -0.44f, 0.36f, -0.42f, 0.22f, -0.4f);
        oval(0.17f, -0.66f, 0.17f, 0.07f, 20);
        chain(0.03f, 0.25f, -0.67f, 0.24f, -0.76f, 0.29f, -0.8f);
        chain(0.03f, 0.32f, -0.67f, 0.36f, -0.75f, 0.42f, -0.76f);
        chain(0.03f, -0.4f, -0.5f, -0.48f, -0.4f, -0.47f + w * 0.02f, -0.24f);
        oval(-0.47f + w * 0.02f, -0.22f, 0.07f, 0.1f, 0);
        oval(-0.1f, -0.25f, 0.16f, 0.1f, 0);
        cut();
        blob(-0.28f, -0.48f, -0.16f, -0.53f, -0.08f, -0.46f, -0.14f, -0.38f, -0.26f, -0.38f);
        blob(0.02f, -0.5f, 0.1f, -0.5f, 0.1f, -0.42f, 0.02f, -0.41f);
        dot(0.34f, -0.58f, 0.02f);
        solid();
    }

    private void sheep(float w) {
        legs(-0.24f, 0.02f, -0.24f, 0.06f, w * 0.04f);
        oval(-0.09f, -0.38f, 0.54f, 0.34f, 0);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            dot(-0.09f + (float) Math.cos(a) * 0.25f, -0.38f + (float) Math.sin(a) * 0.15f, 0.075f);
        }
        oval(0.3f, -0.5f, 0.28f, 0.2f, 22);
        oval(0.19f, -0.54f, 0.15f, 0.07f, 35);
        oval(0.22f, -0.61f, 0.16f, 0.11f, 0);
        cut();
        dot(0.32f, -0.52f, 0.02f);
        // Zwei Locken im Fell.
        for (int i = 0; i <= 8; i++) {
            double a = i * 0.45;
            dot(-0.2f - (float) Math.cos(a) * 0.055f, -0.41f - (float) Math.sin(a) * 0.05f, 0.009f);
            dot(-0.02f - (float) Math.cos(a) * 0.055f, -0.36f - (float) Math.sin(a) * 0.05f, 0.009f);
        }
        solid();
    }

    private void pig(float w) {
        blob(-0.38f, -0.24f, -0.36f, -0.44f, -0.16f, -0.53f, 0.08f, -0.52f, 0.2f, -0.42f, 0.2f, -0.24f, 0, -0.14f, -0.22f, -0.14f);
        legs(-0.28f, 0.04f, -0.22f, 0.08f, w * 0.035f);
        blob(0.1f, -0.44f, 0.2f, -0.56f, 0.32f, -0.52f, 0.38f, -0.42f, 0.38f, -0.3f, 0.26f, -0.24f, 0.14f, -0.26f);
        c.drawRoundRect(0.36f, -0.43f, 0.47f, -0.3f, 0.03f, 0.03f, fill);
        corner(0.14f, -0.5f, 0.18f, -0.66f, 0.3f, -0.52f);
        for (int i = 0; i < 10; i++) {
            double a = i * 0.75;
            dot(-0.41f - i * 0.011f + (float) Math.cos(a) * 0.03f, -0.4f + (float) Math.sin(a) * 0.04f, 0.014f);
        }
        cut();
        dot(0.28f, -0.45f, 0.02f);
        dot(0.43f, -0.39f, 0.012f);
        dot(0.43f, -0.34f, 0.012f);
        solid();
    }

    private void hen(float w) {
        blob(-0.3f, -0.34f, -0.42f, -0.62f, -0.24f, -0.52f, -0.02f, -0.48f, 0.12f, -0.66f, 0.22f, -0.78f, 0.34f, -0.72f, 0.34f, -0.6f, 0.28f, -0.34f, 0.1f, -0.16f, -0.14f, -0.16f);
        corner(0.32f, -0.72f, 0.46f, -0.66f, 0.32f, -0.62f);
        dot(0.2f, -0.8f, 0.045f);
        dot(0.27f, -0.83f, 0.05f);
        dot(0.33f, -0.79f, 0.04f);
        oval(0.34f, -0.57f, 0.06f, 0.1f, 0);
        chain(0.035f, -0.02f, -0.2f, 0 + w * 0.05f, -0.02f, 0.1f + w * 0.05f, -0.02f);
        chain(0.035f, 0.08f, -0.2f, 0.1f - w * 0.05f, -0.02f, 0.2f - w * 0.05f, -0.02f);
        cut();
        dot(0.28f, -0.7f, 0.022f);
        blob(-0.16f, -0.38f, 0.04f, -0.4f, 0.1f, -0.34f, 0.02f, -0.3f, 0.06f, -0.34f, -0.02f, -0.36f);
        solid();
    }

    private void horse(float w) {
        blob(-0.36f, -0.42f, -0.34f, -0.6f, -0.12f, -0.6f, 0.08f, -0.62f, 0.2f, -0.54f, 0.14f, -0.38f, -0.06f, -0.34f, -0.28f, -0.34f);
        corner(0, -0.58f, 0.16f, -0.9f, 0.31f, -0.86f, 0.2f, -0.44f);
        blob(0.14f, -0.88f, 0.22f, -0.97f, 0.34f, -0.9f, 0.48f, -0.72f, 0.43f, -0.65f, 0.3f, -0.72f, 0.2f, -0.74f);
        corner(0.16f, -0.92f, 0.18f, -1.05f, 0.26f, -0.94f);
        // Mähne und Schweif wehen ein wenig.
        for (int i = 0; i < 5; i++) blob(0.14f - i * 0.035f, -0.94f + i * 0.075f, 0.2f - i * 0.035f, -0.86f + i * 0.075f, 0.08f - i * 0.035f, -0.8f + i * 0.075f + w * 0.012f, 0.04f - i * 0.035f, -0.84f + i * 0.075f + w * 0.012f);
        blob(-0.33f, -0.58f, -0.44f, -0.52f, -0.5f, -0.36f + w * 0.02f, -0.48f, -0.2f, -0.41f, -0.26f, -0.4f, -0.42f);
        legs(-0.32f, 0.03f, -0.42f, 0.066f, w * 0.07f);
        eye(0.3f, -0.83f);
    }

    private void tractor(double t) {
        corner(-0.02f, -0.5f, 0.38f, -0.48f, 0.42f, -0.42f, 0.42f, -0.2f, -0.06f, -0.2f);
        corner(-0.36f, -0.22f, -0.34f, -0.48f, -0.3f, -0.82f, 0.04f, -0.82f, 0.06f, -0.22f);
        c.drawRoundRect(-0.36f, -0.87f, 0.1f, -0.81f, 0.02f, 0.02f, fill);
        limb(0.26f, -0.48f, 0.26f, -0.68f, 0.035f);
        for (int i = 0; i < 3; i++) {
            float q = (float) ((t * 0.35 + i / 3.0) % 1);
            dot(0.25f - q * 0.16f, -0.72f - q * 0.2f, 0.03f * (1 - Math.abs(q - 0.4f)));
        }
        cut();
        corner(-0.26f, -0.76f, -0.01f, -0.76f, 0.01f, -0.52f, -0.29f, -0.52f);
        solid();
        dot(-0.14f, -0.63f, 0.065f);
        limb(-0.14f, -0.56f, -0.14f, -0.5f, 0.13f);
        wheel(-0.24f, 0.24f, t);
        wheel(0.32f, 0.14f, t * 1.7);
    }

    private void barn() {
        corner(-0.46f, 0.08f, -0.46f, -0.46f, -0.34f, -0.68f, 0, -0.84f, 0.34f, -0.68f, 0.46f, -0.46f, 0.46f, 0.08f);
        chain(0.05f, -0.52f, -0.42f, -0.37f, -0.7f, 0, -0.87f, 0.37f, -0.7f, 0.52f, -0.42f);
        cut();
        corner(-0.1f, -0.5f, 0.1f, -0.5f, 0.1f, -0.64f, -0.1f, -0.64f);
        corner(-0.2f, 0.08f, -0.2f, -0.36f, 0.2f, -0.36f, 0.2f, 0.08f);
        solid();
        chain(0.03f, -0.2f, 0.06f, 0.2f, -0.34f);
        chain(0.03f, 0.2f, 0.06f, -0.2f, -0.34f);
        limb(0, -0.64f, 0, -0.5f, 0.02f);
    }

    // ---------------------------------------------------------------- Stadt

    private void car(double t) {
        blob(-0.48f, -0.12f, -0.48f, -0.27f, -0.32f, -0.32f, -0.2f, -0.47f, 0.08f, -0.48f, 0.22f, -0.33f, 0.44f, -0.28f, 0.5f, -0.12f, 0, -0.08f);
        cut();
        corner(-0.24f, -0.32f, -0.17f, -0.43f, -0.06f, -0.43f, -0.06f, -0.32f);
        corner(-0.01f, -0.32f, -0.01f, -0.43f, 0.06f, -0.43f, 0.15f, -0.32f);
        solid();
        dot(0.05f, -0.35f, 0.04f);
        wheel(-0.27f, 0.1f, t);
        wheel(0.29f, 0.1f, t);
    }

    private void bus(double t) {
        c.drawRoundRect(-0.5f, -0.5f, 0.5f, -0.08f, 0.06f, 0.06f, fill);
        cut();
        for (int i = 0; i < 4; i++) c.drawRoundRect(-0.44f + i * 0.18f, -0.44f, -0.3f + i * 0.18f, -0.28f, 0.02f, 0.02f, fill);
        c.drawRoundRect(0.3f, -0.44f, 0.45f, -0.2f, 0.02f, 0.02f, fill);
        solid();
        for (int i = 0; i < 3; i++) {
            dot(-0.37f + i * 0.18f, -0.34f, 0.034f);
            limb(-0.37f + i * 0.18f, -0.3f, -0.37f + i * 0.18f, -0.28f, 0.07f);
        }
        dot(0.38f, -0.33f, 0.036f);
        wheel(-0.27f, 0.095f, t);
        wheel(0.27f, 0.095f, t);
    }

    private void bike(double t) {
        ring(-0.26f, -0.18f, 0.17f, t);
        ring(0.28f, -0.18f, 0.17f, t);
        chain(0.03f, -0.26f, -0.18f, -0.02f, -0.18f, 0.2f, -0.42f, -0.1f, -0.42f, -0.26f, -0.18f);
        chain(0.03f, -0.02f, -0.18f, -0.12f, -0.48f);
        chain(0.03f, 0.28f, -0.18f, 0.19f, -0.5f, 0.28f, -0.53f);
        oval(-0.12f, -0.5f, 0.16f, 0.05f, 0);
        // Der Mensch auf dem Rad tritt mit.
        double a = t * 2.4;
        for (int i = 0; i < 2; i++) {
            float x = -0.02f + (float) Math.cos(a + i * Math.PI) * 0.07f, y = -0.18f + (float) Math.sin(a + i * Math.PI) * 0.07f;
            chain(0.06f, -0.1f, -0.52f, 0.08f + (x + 0.02f) * 0.4f, -0.36f + (y + 0.18f) * 0.4f, x, y);
        }
        limb(-0.1f, -0.54f, 0.02f, -0.76f, 0.13f);
        chain(0.05f, 0.03f, -0.76f, 0.14f, -0.62f, 0.27f, -0.55f);
        dot(0.08f, -0.91f, 0.095f);
        blob(-0.03f, -0.93f, 0.02f, -1.03f, 0.12f, -1.03f, 0.21f, -0.93f);
    }

    private void ring(float x, float y, float r, double t) {
        ring(x, y, r, t, 0.03f);
    }

    private void ring(float x, float y, float r, double t, float thick) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = a + Math.PI / 12;
            limb(x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, x + (float) Math.cos(b) * r, y + (float) Math.sin(b) * r, thick);
        }
        for (int i = 0; i < 3; i++) {
            double a = t * 2.4 + i * Math.PI / 3;
            float dx = (float) Math.cos(a) * r, dy = (float) Math.sin(a) * r;
            limb(x - dx, y - dy, x + dx, y + dy, thick / 3);
        }
    }

    private void fire(double t) {
        c.drawRoundRect(-0.5f, -0.36f, 0.18f, -0.08f, 0.03f, 0.03f, fill);
        corner(0.16f, -0.08f, 0.16f, -0.46f, 0.38f, -0.46f, 0.5f, -0.26f, 0.5f, -0.08f);
        // Leiter auf dem Dach.
        limb(-0.46f, -0.46f, 0.12f, -0.56f, 0.025f);
        limb(-0.46f, -0.4f, 0.12f, -0.5f, 0.025f);
        for (int i = 0; i < 7; i++) limb(-0.42f + i * 0.08f, -0.405f - i * 0.0138f, -0.42f + i * 0.08f, -0.465f - i * 0.0138f, 0.018f);
        c.drawRoundRect(0.22f, -0.52f, 0.32f, -0.45f, 0.03f, 0.03f, fill);
        cut();
        corner(0.27f, -0.27f, 0.27f, -0.41f, 0.36f, -0.41f, 0.44f, -0.27f);
        c.drawRoundRect(-0.42f, -0.3f, -0.26f, -0.18f, 0.02f, 0.02f, fill);
        c.drawRoundRect(-0.2f, -0.3f, -0.04f, -0.18f, 0.02f, 0.02f, fill);
        solid();
        dot(0.33f, -0.31f, 0.034f);
        wheel(-0.3f, 0.1f, t);
        wheel(0.32f, 0.1f, t);
    }

    private void dog(float w) {
        blob(-0.3f, -0.42f, -0.08f, -0.46f, 0.14f, -0.48f, 0.2f, -0.34f, 0.08f, -0.26f, -0.12f, -0.28f, -0.3f, -0.25f);
        legs(-0.28f, 0.05f, -0.3f, 0.07f, w * 0.06f);
        blob(0.1f, -0.5f, 0.14f, -0.68f, 0.3f, -0.7f, 0.36f, -0.6f, 0.5f, -0.56f, 0.49f, -0.47f, 0.32f, -0.44f, 0.18f, -0.4f);
        blob(0.15f, -0.69f, 0.06f, -0.62f, 0.06f, -0.44f, 0.14f, -0.44f, 0.2f, -0.58f);
        chain(0.055f, -0.28f, -0.38f, -0.4f, -0.5f, -0.42f + w * 0.05f, -0.64f);
        cut();
        dot(0.31f, -0.6f, 0.022f);
        solid();
    }

    private void plane(double t) {
        blob(-0.42f, -0.06f, -0.1f, -0.1f, 0.3f, -0.1f, 0.48f, 0, 0.32f, 0.08f, -0.1f, 0.08f, -0.36f, 0.02f);
        corner(-0.42f, -0.04f, -0.48f, -0.27f, -0.36f, -0.27f, -0.24f, -0.07f);
        corner(-0.06f, 0, 0.14f, 0, -0.08f, 0.26f, -0.18f, 0.26f);
        corner(-0.02f, -0.07f, 0.12f, -0.07f, -0.02f, -0.22f, -0.1f, -0.22f);
        cut();
        for (int i = 0; i < 6; i++) dot(-0.18f + i * 0.085f, -0.035f, 0.02f);
        corner(0.34f, -0.06f, 0.4f, -0.045f, 0.43f, -0.015f, 0.34f, -0.015f);
        solid();
    }

    private void hotair() {
        blob(-0.08f, 0.16f, -0.3f, -0.08f, -0.34f, -0.32f, -0.2f, -0.54f, 0, -0.6f, 0.2f, -0.54f, 0.34f, -0.32f, 0.3f, -0.08f, 0.08f, 0.16f);
        limb(-0.08f, 0.15f, -0.07f, 0.32f, 0.014f);
        limb(0.08f, 0.15f, 0.07f, 0.32f, 0.014f);
        c.drawRoundRect(-0.1f, 0.3f, 0.1f, 0.44f, 0.03f, 0.03f, fill);
        dot(-0.03f, 0.25f, 0.035f);
        dot(0.04f, 0.27f, 0.03f);
        cut();
        blob(-0.14f, -0.48f, -0.04f, -0.54f, -0.09f, -0.3f, -0.06f, 0.06f, -0.1f, 0.06f, -0.2f, -0.24f);
        blob(0.14f, -0.48f, 0.04f, -0.54f, 0.09f, -0.3f, 0.06f, 0.06f, 0.1f, 0.06f, 0.2f, -0.24f);
        solid();
    }

    private void house() {
        corner(-0.36f, 0.08f, -0.36f, -0.5f, 0.36f, -0.5f, 0.36f, 0.08f);
        corner(-0.46f, -0.47f, 0, -0.84f, 0.46f, -0.47f);
        corner(0.18f, -0.58f, 0.18f, -0.84f, 0.3f, -0.84f, 0.3f, -0.55f);
        cut();
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -0.26f : 0.08f;
            c.drawRoundRect(x, -0.4f, x + 0.18f, -0.22f, 0.02f, 0.02f, fill);
        }
        solid();
        limb(-0.17f, -0.4f, -0.17f, -0.22f, 0.018f);
        limb(-0.26f, -0.31f, -0.08f, -0.31f, 0.018f);
        limb(0.17f, -0.4f, 0.17f, -0.22f, 0.018f);
        limb(0.08f, -0.31f, 0.26f, -0.31f, 0.018f);
    }

    private void tower() {
        corner(-0.24f, 0.08f, -0.24f, -0.98f, 0.24f, -0.98f, 0.24f, 0.08f);
        limb(0.1f, -0.98f, 0.1f, -1.12f, 0.02f);
        cut();
        for (int i = 0; i < 5; i++) for (int k = 0; k < 3; k++) if ((i * 3 + k * 5) % 4 != 1) c.drawRect(-0.17f + k * 0.13f, -0.9f + i * 0.17f, -0.09f + k * 0.13f, -0.8f + i * 0.17f, fill);
        solid();
    }

    // ---------------------------------------------------------------- Jahreszeiten und Geschichten

    private void snowman(float s) {
        dot(0, -0.2f, 0.24f);
        dot(s * 0.01f, -0.52f, 0.17f);
        dot(s * 0.02f, -0.77f, 0.125f);
        c.drawRect(-0.16f + s * 0.02f, -0.89f, 0.16f + s * 0.02f, -0.86f, fill);
        c.drawRect(-0.1f + s * 0.02f, -1.05f, 0.1f + s * 0.02f, -0.87f, fill);
        chain(0.025f, -0.14f, -0.56f, -0.34f, -0.68f, -0.42f, -0.66f);
        limb(-0.34f, -0.68f, -0.38f, -0.77f, 0.02f);
        chain(0.025f, 0.14f, -0.56f, 0.34f, -0.7f, 0.42f, -0.68f);
        corner(0.08f, -0.8f, 0.27f, -0.75f, 0.08f, -0.73f);
        cut();
        dot(0.05f, -0.8f, 0.016f);
        dot(0, -0.58f, 0.016f);
        dot(0, -0.5f, 0.016f);
        dot(0, -0.42f, 0.016f);
        solid();
    }

    private void child(float w, float arm) {
        corner(-0.14f, -0.22f, -0.07f, -0.56f, 0.07f, -0.56f, 0.15f, -0.22f);
        dot(0.01f, -0.68f, 0.135f);
        blob(-0.14f, -0.69f, -0.1f, -0.84f, 0.02f, -0.87f, 0.13f, -0.8f, 0.14f, -0.72f);
        dot(0.01f, -0.89f, 0.04f);
        limb(-0.06f, -0.24f, -0.06f + w * 0.05f, -0.05f, 0.08f);
        limb(0.07f, -0.24f, 0.07f - w * 0.05f, -0.05f, 0.08f);
        if (arm == 0) chain(0.065f, 0.02f, -0.5f, 0.12f, -0.38f, 0.18f + w * 0.03f, -0.3f);
        chain(0.065f, -0.04f, -0.5f, -0.13f, -0.38f, -0.15f - w * 0.03f, -0.28f);
        eye(0.08f, -0.68f);
    }

    private void lantern(float w) {
        child(w, 1);
        chain(0.065f, 0.02f, -0.5f, 0.14f, -0.46f, 0.22f, -0.5f);
        chain(0.02f, 0.2f, -0.46f, 0.38f, -0.82f);
        float s = w * 0.02f;
        limb(0.38f, -0.82f, 0.38f + s, -0.7f, 0.012f);
        c.drawRoundRect(0.28f + s, -0.7f, 0.48f + s, -0.46f, 0.05f, 0.05f, fill);
        cut();
        c.drawRoundRect(0.31f + s, -0.66f, 0.45f + s, -0.5f, 0.03f, 0.03f, fill);
        solid();
        star(0.38f + s, -0.58f, 0.06f, 0.028f);
    }

    private void basket() {
        for (int i = 0; i < 16; i++) {
            double a = Math.PI + i * Math.PI / 15;
            dot((float) Math.cos(a) * 0.32f, -0.3f + (float) Math.sin(a) * 0.44f, 0.022f);
        }
        oval(-0.18f, -0.38f, 0.2f, 0.26f, -14);
        oval(0.02f, -0.43f, 0.2f, 0.27f, 4);
        oval(0.2f, -0.38f, 0.2f, 0.26f, 16);
        cut();
        for (int i = 0; i < 5; i++) {
            dot(-0.24f + i * 0.03f, -0.42f + i % 2 * 0.02f, 0.009f);
            dot(-0.04f + i * 0.03f, -0.48f + i % 2 * 0.02f, 0.009f);
            dot(0.14f + i * 0.03f, -0.42f + i % 2 * 0.02f, 0.009f);
        }
        solid();
        corner(-0.4f, -0.32f, 0.4f, -0.32f, 0.28f, 0, -0.28f, 0);
        cut();
        for (int i = 0; i < 3; i++) limb(-0.3f + i * 0.02f, -0.24f + i * 0.08f, 0.3f - i * 0.02f, -0.24f + i * 0.08f, 0.01f);
        solid();
    }

    private void cake(double t) {
        c.drawRoundRect(-0.44f, -0.26f, 0.44f, 0, 0.04f, 0.04f, fill);
        c.drawRoundRect(-0.3f, -0.5f, 0.3f, -0.24f, 0.04f, 0.04f, fill);
        for (int i = 0; i < 4; i++) {
            float x = -0.21f + i * 0.14f, s = (float) Math.sin(t * 2.2 + i) * 0.01f;
            limb(x, -0.5f, x, -0.64f, 0.035f);
            blob(x - 0.025f, -0.7f, x + s, -0.79f, x + 0.025f, -0.7f, x, -0.67f);
        }
        cut();
        for (int i = 0; i < 7; i++) oval(-0.36f + i * 0.12f, -0.2f, 0.09f, 0.05f, 0);
        for (int i = 0; i < 5; i++) oval(-0.24f + i * 0.12f, -0.44f, 0.09f, 0.05f, 0);
        solid();
    }

    private void balloons(float s) {
        float[] p = {-0.24f, -0.2f, 0.02f, -0.36f, 0.26f, -0.16f};
        for (int i = 0; i < 3; i++) {
            float x = p[i * 2] + s * 0.02f, y = p[i * 2 + 1];
            oval(x, y, 0.28f, 0.34f, 0);
            corner(x - 0.03f, y + 0.2f, x, y + 0.15f, x + 0.03f, y + 0.2f);
            limb(x, y + 0.18f, 0.02f, 0.5f, 0.01f);
            cut();
            oval(x + 0.06f, y - 0.08f, 0.05f, 0.09f, 20);
            solid();
        }
    }

    private void moon() {
        blob(0.1f, -0.44f, -0.2f, -0.38f, -0.38f, -0.14f, -0.38f, 0.14f, -0.2f, 0.38f, 0.1f, 0.44f, 0.2f, 0.4f, -0.02f, 0.24f, -0.1f, 0, -0.02f, -0.24f, 0.2f, -0.4f);
    }

    private void bed(float s) {
        limb(-0.48f, -0.02f, -0.48f, -0.5f, 0.06f);
        limb(0.48f, -0.02f, 0.48f, -0.36f, 0.06f);
        c.drawRect(-0.48f, -0.24f, 0.48f, -0.14f, fill);
        oval(-0.3f, -0.32f, 0.28f, 0.16f, -6);
        float b = s * 0.012f;
        blob(-0.2f, -0.22f, -0.12f, -0.36f - b, 0.1f, -0.42f - b, 0.34f, -0.34f - b, 0.46f, -0.22f);
        dot(-0.24f, -0.42f, 0.1f);
    }

    // ---------------------------------------------------------------- Dschungel

    private void tiger(float w) {
        blob(-0.38f, -0.34f, -0.38f, -0.5f, -0.16f, -0.53f, 0.1f, -0.55f, 0.2f, -0.44f, 0.14f, -0.28f, -0.1f, -0.25f, -0.32f, -0.25f);
        legs(-0.34f, 0.04f, -0.32f, 0.085f, w * 0.05f);
        blob(0.12f, -0.52f, 0.18f, -0.67f, 0.34f, -0.68f, 0.44f, -0.58f, 0.5f, -0.5f, 0.45f, -0.42f, 0.3f, -0.38f, 0.16f, -0.38f);
        oval(0.18f, -0.68f, 0.11f, 0.11f, 0);
        oval(0.33f, -0.7f, 0.1f, 0.1f, 0);
        chain(0.055f, -0.36f, -0.44f, -0.48f, -0.4f, -0.56f, -0.5f, -0.55f + w * 0.03f, -0.66f);
        cut();
        for (int i = 0; i < 5; i++) {
            float x = -0.27f + i * 0.085f, y = -0.5f - i * 0.006f;
            corner(x - 0.014f, y, x + 0.018f, y, x + 0.012f, y + 0.14f);
        }
        corner(0.22f, -0.66f, 0.25f, -0.665f, 0.245f, -0.58f);
        dot(0.36f, -0.57f, 0.022f);
        solid();
    }

    private void monkey(float w, float s) {
        blob(-0.16f, -0.18f, -0.16f, -0.4f, -0.04f, -0.52f, 0.12f, -0.5f, 0.17f, -0.32f, 0.1f, -0.16f);
        oval(0.1f, -0.66f, 0.3f, 0.29f, 0);
        oval(0.18f, -0.6f, 0.2f, 0.15f, 0);
        dot(-0.05f, -0.68f, 0.065f);
        limb(-0.08f, -0.22f, -0.12f - w * 0.05f, -0.035f, 0.08f);
        limb(0.06f, -0.22f, 0.1f + w * 0.05f, -0.035f, 0.08f);
        chain(0.065f, 0.1f, -0.45f, 0.24f, -0.36f, 0.34f, -0.48f + w * 0.03f);
        chain(0.065f, -0.08f, -0.45f, -0.2f, -0.32f, -0.14f, -0.2f);
        // Der Schwanz rollt sich oben ein.
        float x = -0.12f, y = -0.22f, far = 0.085f;
        double a = Math.PI;
        for (int i = 0; i < 15; i++) {
            a += i < 5 ? 0.28 + s * 0.03 : 0.5;
            far *= i < 5 ? 1 : 0.9f;
            float nx = x + (float) Math.cos(a) * far, ny = y + (float) Math.sin(a) * far;
            limb(x, y, nx, ny, 0.045f);
            x = nx;
            y = ny;
        }
        cut();
        dot(0.12f, -0.7f, 0.022f);
        dot(0.2f, -0.7f, 0.022f);
        dot(-0.05f, -0.68f, 0.028f);
        for (int i = 0; i <= 6; i++) dot(0.14f + i * 0.018f, -0.585f + (float) Math.sin(i * Math.PI / 6) * 0.022f, 0.008f);
        solid();
    }

    private void croc(float s, float w) {
        float open = 0.03f + s * 0.025f;
        blob(-0.56f, -0.07f, -0.34f, -0.17f, -0.12f, -0.24f, 0.08f, -0.24f, 0.2f, -0.16f, 0.12f, -0.07f, -0.14f, -0.06f, -0.36f, -0.05f);
        blob(0.1f, -0.22f, 0.2f, -0.28f, 0.3f, -0.22f - open * 0.5f, 0.54f, -0.19f - open, 0.56f, -0.155f - open, 0.3f, -0.15f, 0.14f, -0.13f);
        blob(0.1f, -0.16f, 0.3f, -0.14f, 0.53f, -0.12f, 0.52f, -0.085f, 0.3f, -0.08f, 0.12f, -0.07f);
        dot(0.2f, -0.27f, 0.045f);
        for (int i = 0; i < 8; i++) {
            float x = -0.42f + i * 0.07f, y = i < 4 ? -0.14f - i * 0.025f : -0.23f;
            corner(x - 0.035f, y + 0.03f, x, y - 0.06f, x + 0.035f, y + 0.02f);
        }
        for (int i = 0; i < 4; i++) {
            float x = 0.34f + i * 0.05f;
            corner(x - 0.015f, -0.165f - open * (0.4f + i * 0.15f), x + 0.015f, -0.165f - open * (0.4f + i * 0.15f), x, -0.13f - open * (0.4f + i * 0.15f));
        }
        chain(0.07f, 0.08f, -0.12f, 0.12f + w * 0.03f, -0.035f, 0.18f + w * 0.03f, -0.035f);
        chain(0.07f, -0.22f, -0.12f, -0.2f - w * 0.03f, -0.035f, -0.14f - w * 0.03f, -0.035f);
        eye(0.21f, -0.28f);
    }

    private void snake(double t) {
        float x = -0.5f, y = -0.05f;
        for (int i = 1; i <= 22; i++) {
            float q = i / 22f, nx = -0.5f + q * 0.72f, ny = -0.06f - (0.5f + 0.5f * (float) Math.sin(q * 13 - t * 2.4)) * 0.13f * (1 - q * 0.5f);
            limb(x, y, nx, ny, 0.035f + 0.06f * Math.min(1, q * 2));
            x = nx;
            y = ny;
        }
        float up = (float) Math.sin(t * 1.3) * 0.015f;
        chain(0.09f, x, y, 0.3f, -0.12f, 0.33f + up, -0.26f, 0.3f + up, -0.38f);
        blob(0.24f + up, -0.4f, 0.28f + up, -0.48f, 0.38f + up, -0.48f, 0.48f + up, -0.42f, 0.47f + up, -0.37f, 0.34f + up, -0.34f);
        limb(0.46f + up, -0.4f, 0.54f + up, -0.39f, 0.014f);
        limb(0.54f + up, -0.39f, 0.58f + up, -0.42f, 0.012f);
        limb(0.54f + up, -0.39f, 0.58f + up, -0.365f, 0.012f);
        eye(0.35f + up, -0.43f);
    }

    private void parrot(float w) {
        blob(-0.2f, 0.04f, -0.08f, -0.1f, 0.1f, -0.2f, 0.22f, -0.28f, 0.34f, -0.22f, 0.34f, -0.1f, 0.2f, 0.06f, 0, 0.13f);
        // Krummer Schnabel und lange Schwanzfedern.
        blob(0.32f, -0.22f, 0.43f, -0.18f, 0.43f, -0.06f, 0.37f, -0.1f, 0.31f, -0.1f);
        corner(-0.12f, 0, -0.56f, 0.16f, -0.5f, 0.2f, -0.06f, 0.1f);
        corner(-0.1f, 0.03f, -0.46f, 0.26f, -0.4f, 0.28f, 0, 0.12f);
        blob(-0.1f, -0.02f, 0.14f, -0.08f, 0.06f, -0.26f * w - 0.02f, -0.12f, -0.46f * w, -0.3f, -0.5f * w, -0.24f, -0.24f * w);
        blob(0.1f, -0.2f, 0.08f, -0.3f, 0.14f, -0.37f, 0.18f, -0.31f, 0.26f, -0.27f, 0.2f, -0.2f);
        cut();
        dot(0.26f, -0.2f, 0.024f);
        solid();
    }

    private void palm(float s) {
        s *= 0.014f;
        float x = -0.1f, y = 0.08f;
        for (int i = 1; i <= 8; i++) {
            float q = i / 8f, nx = -0.1f + q * q * 0.18f + s * q, ny = 0.08f - q * 0.9f;
            limb(x, y, nx, ny, 0.085f - q * 0.035f);
            x = nx;
            y = ny;
        }
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * (1.12 - i * 0.248);
            float dx = (float) Math.cos(a), dy = -(float) Math.sin(a);
            float mx = x + dx * 0.26f, my = y + dy * 0.2f - 0.06f, ex = x + dx * 0.5f + s, ey = y + dy * 0.2f + 0.16f * Math.abs(dx) + 0.02f;
            blob(x, y, mx, my - 0.055f, ex, ey, mx, my + 0.045f);
        }
        dot(x - 0.05f, y + 0.05f, 0.045f);
        dot(x + 0.05f, y + 0.06f, 0.045f);
    }

    private void fern(float s) {
        for (int i = 0; i < 5; i++) {
            float side = (i - 2) / 2f, x = side * 0.06f, y = 0.05f;
            for (int k = 1; k <= 8; k++) {
                float q = k / 8f, nx = side * (0.06f + 0.42f * q) + s * 0.012f * q, ny = 0.05f - (0.62f - Math.abs(side) * 0.2f) * (float) Math.sin(q * (1.5 + Math.abs(side) * 0.75));
                limb(x, y, nx, ny, 0.022f);
                float leaf = 0.17f * (1.05f - q);
                float turn = (float) Math.toDegrees(Math.atan2(ny - y, nx - x));
                c.save();
                c.translate(nx, ny);
                c.rotate(turn);
                oval(-leaf * 0.2f, -leaf * 0.5f, leaf, 0.045f, 60);
                oval(-leaf * 0.2f, leaf * 0.5f, leaf, 0.045f, -60);
                c.restore();
                x = nx;
                y = ny;
            }
        }
    }

    // ---------------------------------------------------------------- Eis und Schnee

    private void penguin(float w) {
        c.save();
        c.rotate(w * 4);
        blob(-0.2f, -0.06f, -0.27f, -0.34f, -0.18f, -0.62f, 0, -0.7f, 0.17f, -0.6f, 0.25f, -0.32f, 0.2f, -0.06f, 0, -0.02f);
        oval(0.02f, -0.76f, 0.31f, 0.3f, 0);
        corner(0.14f, -0.82f, 0.29f, -0.75f, 0.14f, -0.7f);
        blob(-0.18f, -0.58f, -0.32f, -0.4f, -0.4f - w * 0.03f, -0.22f, -0.32f - w * 0.03f, -0.22f, -0.2f, -0.36f);
        corner(-0.2f, -0.1f, -0.33f, -0.01f, -0.12f, -0.03f);
        cut();
        blob(0.04f, -0.12f, -0.02f, -0.32f, 0.05f, -0.54f, 0.14f, -0.5f, 0.19f, -0.3f, 0.15f, -0.12f);
        dot(0.07f, -0.79f, 0.026f);
        solid();
        c.restore();
        oval(-0.07f + w * 0.02f, -0.025f, 0.2f, 0.06f, 0);
        oval(0.13f - w * 0.02f, -0.025f, 0.2f, 0.06f, 0);
    }

    private void polar(float w) {
        blob(-0.46f, -0.3f, -0.44f, -0.5f, -0.24f, -0.6f, 0, -0.57f, 0.16f, -0.52f, 0.2f, -0.34f, 0.02f, -0.22f, -0.28f, -0.2f);
        legs(-0.38f, 0.0f, -0.28f, 0.13f, w * 0.045f);
        // Langer Hals, schmaler Kopf und kleine Ohren unterscheiden ihn vom Braunbären.
        blob(0.04f, -0.54f, 0.2f, -0.57f, 0.31f, -0.64f, 0.42f, -0.61f, 0.58f, -0.51f, 0.57f, -0.44f, 0.4f, -0.42f, 0.24f, -0.36f, 0.1f, -0.3f);
        dot(0.28f, -0.64f, 0.04f);
        dot(0.36f, -0.65f, 0.038f);
        oval(-0.46f, -0.44f, 0.09f, 0.09f, 0);
        eye(0.42f, -0.54f);
        cut();
        dot(0.555f, -0.485f, 0.014f);
        solid();
    }

    private void seal(float s) {
        float k = s * 0.02f;
        blob(-0.36f, -0.05f, -0.16f, -0.17f, 0.04f, -0.3f, 0.16f, -0.5f + k, 0.24f, -0.64f + k, 0.38f, -0.66f + k, 0.5f, -0.56f + k, 0.44f, -0.48f + k, 0.38f, -0.4f, 0.37f, -0.2f, 0.28f, -0.03f, -0.1f, -0.01f);
        blob(-0.3f, -0.06f, -0.46f, -0.16f - k, -0.58f, -0.26f - k, -0.54f, -0.12f - k, -0.6f, -0.02f, -0.42f, -0.02f);
        blob(0.16f, -0.14f, 0.3f, -0.1f, 0.42f, -0.005f, 0.22f, 0, 0.12f, -0.06f);
        cut();
        dot(0.36f, -0.58f + k, 0.024f);
        dot(0.475f, -0.56f + k, 0.014f);
        for (int i = 0; i < 3; i++) dot(0.4f + i * 0.022f, -0.505f + k + i % 2 * 0.016f, 0.007f);
        solid();
    }

    private void iceberg() {
        corner(-0.52f, 0.08f, -0.42f, -0.24f, -0.28f, -0.32f, -0.16f, -0.66f, -0.02f, -0.8f, 0.1f, -0.52f, 0.2f, -0.56f, 0.34f, -0.26f, 0.44f, -0.2f, 0.52f, 0.08f);
        cut();
        corner(-0.02f, -0.8f, -0.06f, -0.5f, 0.02f, -0.3f, -0.04f, -0.3f, -0.11f, -0.5f);
        corner(0.2f, -0.56f, 0.19f, -0.34f, 0.24f, -0.2f, 0.19f, -0.2f, 0.15f, -0.35f);
        corner(-0.28f, -0.32f, -0.27f, -0.16f, -0.31f, -0.06f, -0.33f, -0.16f);
        solid();
    }

    private void igloo() {
        blob(-0.46f, 0.06f, -0.44f, -0.18f, -0.3f, -0.4f, -0.06f, -0.5f, 0.18f, -0.44f, 0.34f, -0.26f, 0.4f, 0.06f);
        blob(0.16f, 0.06f, 0.16f, -0.16f, 0.28f, -0.3f, 0.42f, -0.28f, 0.52f, -0.14f, 0.52f, 0.06f);
        cut();
        blob(0.27f, 0.06f, 0.27f, -0.1f, 0.35f, -0.2f, 0.43f, -0.1f, 0.43f, 0.06f);
        for (int r = 0; r < 3; r++) {
            float y = -0.1f - r * 0.13f, far = 0.43f - r * r * 0.055f - r * 0.03f;
            float to = Math.min(far - 0.08f, r == 0 ? 0.14f : 0.16f);
            c.drawRect(-far, y - 0.006f, to, y + 0.006f, fill);
            for (int k = 0; k < 4; k++) {
                float x = -far + 0.12f + k * 0.15f + r % 2 * 0.06f;
                if (x < to) c.drawRect(x - 0.006f, y, x + 0.006f, Math.min(0.02f, y + 0.13f), fill);
            }
        }
        solid();
    }

    // ---------------------------------------------------------------- Märchenland

    private void unicorn(float w) {
        horse(w);
        corner(0.23f, -0.93f, 0.46f, -1.2f, 0.32f, -0.9f);
        cut();
        limb(0.29f, -0.98f, 0.33f, -0.955f, 0.012f);
        limb(0.34f, -1.04f, 0.37f, -1.02f, 0.011f);
        star(-0.18f, -0.48f, 0.055f, 0.024f);
        solid();
    }

    private void knight(float w) {
        corner(-0.15f, -0.24f, -0.12f, -0.58f, 0.12f, -0.58f, 0.15f, -0.24f);
        limb(-0.07f, -0.26f, -0.08f + w * 0.05f, -0.05f, 0.11f);
        limb(0.07f, -0.26f, 0.08f - w * 0.05f, -0.05f, 0.11f);
        limb(-0.05f + w * 0.05f, -0.035f, 0.01f + w * 0.05f, -0.035f, 0.07f);
        limb(0.11f - w * 0.05f, -0.035f, 0.17f - w * 0.05f, -0.035f, 0.07f);
        // Helm mit Feder und Sehschlitz.
        blob(-0.14f, -0.58f, -0.15f, -0.76f, 0, -0.87f, 0.15f, -0.76f, 0.17f, -0.66f, 0.12f, -0.58f);
        blob(-0.01f, -0.84f, -0.08f, -1.02f, -0.24f, -1.0f + w * 0.01f, -0.3f, -0.86f + w * 0.01f, -0.2f, -0.92f, -0.1f, -0.9f);
        // Erst geht die Fahne in den Boden, dann kommt das Schwert hoch. Er hält es nur in die Luft.
        float s = w * 0.012f, down = Math.min(1, act * 2), draw = Math.max(0, act * 2 - 1);
        if (down < 1) {
            float top = -1.04f + 1.06f * down;
            limb(0.29f, 0, 0.29f, Math.min(0, top), 0.025f);
            if (top + 0.2f < 0.06f) corner(0.29f, top, 0.56f, top + 0.09f + s, 0.29f, top + 0.2f);
        }
        float hx = 0.28f - 0.02f * draw, hy = -0.46f - 0.2f * draw;
        chain(0.07f, 0.08f, -0.52f, 0.2f, -0.42f - 0.08f * draw, hx, hy);
        if (draw > 0) {
            c.save();
            c.translate(hx, hy);
            // Von der Hüfte nach oben geschwungen.
            c.rotate(150 - 128 * draw);
            limb(0, 0.09f, 0, -0.06f, 0.035f);
            dot(0, 0.11f, 0.032f);
            limb(-0.085f, -0.06f, 0.085f, -0.06f, 0.035f);
            corner(-0.036f, -0.06f, -0.036f, -0.5f, 0, -0.6f, 0.036f, -0.5f, 0.036f, -0.06f);
            cut();
            c.drawRect(-0.006f, -0.46f, 0.006f, -0.1f, fill);
            solid();
            c.restore();
        }
        blob(-0.34f, -0.56f, -0.2f, -0.6f, -0.06f, -0.56f, -0.07f, -0.38f, -0.2f, -0.24f, -0.33f, -0.38f);
        cut();
        c.drawRect(0.02f, -0.74f, 0.16f, -0.715f, fill);
        for (int i = 0; i < 3; i++) dot(0.06f + i * 0.035f, -0.655f, 0.009f);
        star(-0.2f, -0.44f, 0.075f, 0.033f);
        solid();
    }

    private void princess(float w, double t) {
        // Verliebt tanzt sie: wiegen, hüpfen, Arme hoch.
        float in = act, beat = (float) Math.sin(t * 6), s = w * 0.012f + beat * 0.05f * in;
        c.save();
        c.translate(0, -Math.abs(beat) * 0.07f * in);
        c.rotate(beat * 6 * in);
        blob(-0.3f + s, -0.01f, -0.22f + s, -0.22f, -0.08f, -0.44f, 0.08f, -0.44f, 0.23f + s, -0.22f, 0.31f + s, -0.01f, 0, 0);
        corner(-0.09f, -0.4f, -0.1f, -0.6f, 0.1f, -0.6f, 0.09f, -0.4f);
        blob(-0.02f, -0.84f, -0.14f, -0.8f, -0.2f - s, -0.62f, -0.24f - s, -0.42f, -0.14f - s, -0.42f, -0.08f, -0.6f);
        float wave = beat * 0.05f;
        chain(0.055f, 0.08f, -0.56f, 0.2f + 0.02f * in, -0.46f - 0.12f * in, 0.3f + (0.02f + wave) * in, -0.56f - w * 0.03f * (1 - in) - 0.24f * in);
        chain(0.055f, -0.07f, -0.56f, -0.14f - 0.1f * in, -0.44f - 0.14f * in, -0.08f - (0.26f - wave) * in, -0.36f - 0.42f * in);
        c.save();
        c.translate(0.01f, -0.61f);
        c.scale(1 + 0.25f * in, 1 + 0.25f * in);
        c.translate(-0.01f, 0.61f);
        dot(0.01f, -0.72f, 0.125f);
        corner(-0.1f, -0.81f, -0.12f, -0.97f, -0.05f, -0.89f, 0.01f, -1.0f, 0.07f, -0.89f, 0.14f, -0.97f, 0.12f, -0.81f);
        if (in < 0.3f) eye(0.07f, -0.72f);
        else {
            cut();
            heart(-0.035f, -0.745f, 0.085f * in);
            heart(0.075f, -0.745f, 0.085f * in);
            for (int i = 0; i <= 10; i++) dot(-0.035f + i * 0.011f, -0.675f + (float) Math.sin(i * Math.PI / 10) * 0.032f, 0.0095f);
            solid();
        }
        c.restore();
        cut();
        for (int i = 0; i < 6; i++) dot(-0.2f + i * 0.085f + s, -0.07f - i % 2 * 0.03f, 0.013f);
        solid();
        c.restore();
    }

    /** Herz um seine Mitte, size ist die Breite. */
    private void heart(float x, float y, float size) {
        path.reset();
        for (int i = 0; i <= 24; i++) {
            double a = i * Math.PI / 12, n = Math.sin(a);
            float hx = x + (float) (n * n * n) * size * 0.5f, hy = y - (float) (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) * size / 32;
            if (i == 0) path.moveTo(hx, hy);
            else path.lineTo(hx, hy);
        }
        path.close();
        c.drawPath(path, fill);
    }

    /** Herzchen steigen neben der Krone auf. q läuft von 0 bis 1. */
    void hearts(Canvas canvas, float q, double t, int bright, int dim) {
        c = canvas;
        for (int i = 0; i < 10; i++) {
            float own = (q - i * 0.055f) / 0.48f;
            if (own <= 0 || own >= 1) continue;
            float side = i % 2 == 0 ? 1 : -1, x = side * (0.28f + i * 3 % 5 * 0.045f) + (float) Math.sin(t * 2 + i) * 0.03f, y = -0.72f - own * 0.62f;
            fill.setColor(i % 3 == 2 ? dim : bright);
            heart(x, y, (0.09f + i % 3 * 0.025f) * (float) Math.sin(Math.PI * Math.min(1, own * 0.75f + 0.25f)));
        }
    }

    private void frog(float s) {
        float b = 1 + s * 0.03f;
        blob(-0.3f, -0.04f, -0.32f, -0.24f, -0.12f, -0.42f * b, 0.12f, -0.5f * b, 0.32f, -0.44f, 0.38f, -0.32f, 0.26f, -0.18f, 0.16f, -0.04f);
        dot(0.12f, -0.5f, 0.085f);
        dot(0.28f, -0.48f, 0.075f);
        blob(-0.4f, -0.02f, -0.42f, -0.18f, -0.26f, -0.27f, -0.08f, -0.18f, -0.1f, -0.03f);
        limb(-0.3f, -0.03f, 0.02f, -0.03f, 0.055f);
        chain(0.065f, 0.18f, -0.24f, 0.24f, -0.04f, 0.36f, -0.03f);
        corner(0.08f, -0.56f, 0.04f, -0.75f, 0.13f, -0.66f, 0.2f, -0.79f, 0.26f, -0.66f, 0.36f, -0.73f, 0.31f, -0.54f);
        cut();
        dot(0.14f, -0.5f, 0.034f);
        dot(0.3f, -0.48f, 0.03f);
        for (int i = 0; i <= 9; i++) dot(0.13f + i * 0.023f, -0.34f + (float) Math.sin(i * Math.PI / 9) * 0.03f, 0.009f);
        solid();
        dot(0.15f, -0.5f, 0.016f);
        dot(0.31f, -0.48f, 0.014f);
    }

    private void dragon(float w, float s) {
        float k = s * 0.015f;
        // Hinterer Flügel, Körper, Schwanz mit Spitze, Hals und Kopf.
        blob(-0.02f, -0.06f, 0.08f, -0.24f * w - 0.08f, 0.02f, -0.48f * w, 0.16f, -0.36f * w, 0.2f, -0.18f * w - 0.02f, 0.14f, 0);
        blob(-0.26f, 0.02f, -0.1f, -0.11f, 0.1f, -0.12f, 0.24f, -0.06f, 0.18f, 0.1f, 0, 0.17f, -0.18f, 0.13f);
        chain(0.09f, -0.2f, 0.06f, -0.34f, 0.1f + k);
        chain(0.065f, -0.34f, 0.1f + k, -0.45f, 0.06f + k * 2);
        chain(0.045f, -0.45f, 0.06f + k * 2, -0.53f, -0.03f + k * 3);
        corner(-0.56f, 0.02f + k * 3, -0.58f, -0.16f + k * 3, -0.46f, -0.05f + k * 3);
        chain(0.11f, 0.18f, -0.02f, 0.28f, -0.12f, 0.31f, -0.22f);
        blob(0.24f, -0.24f, 0.28f, -0.35f, 0.38f, -0.35f, 0.48f, -0.28f, 0.58f, -0.26f, 0.57f, -0.18f, 0.44f, -0.17f, 0.3f, -0.16f);
        if (act > 0) blob(0.36f, -0.22f, 0.47f, -0.2f + act * 0.03f, 0.56f, -0.18f + act * 0.08f, 0.54f, -0.14f + act * 0.08f, 0.42f, -0.14f + act * 0.03f, 0.34f, -0.14f);
        corner(0.27f, -0.32f, 0.2f, -0.46f, 0.34f, -0.34f);
        corner(0.33f, -0.33f, 0.3f, -0.46f, 0.39f, -0.34f);
        for (int i = 0; i < 4; i++) corner(-0.19f + i * 0.08f, -0.06f - i * 0.012f, -0.17f + i * 0.08f, -0.15f - i * 0.012f, -0.1f + i * 0.08f, -0.08f - i * 0.012f);
        chain(0.06f, 0.08f, 0.1f, 0.12f, 0.22f, 0.18f, 0.22f);
        chain(0.06f, -0.12f, 0.1f, -0.1f, 0.22f, -0.04f, 0.22f);
        blob(-0.06f, 0, -0.1f, -0.28f * w, -0.24f, -0.54f * w, -0.22f, -0.3f * w, -0.34f, -0.3f * w, -0.24f, -0.1f * w, -0.16f, 0.02f);
        cut();
        dot(0.37f, -0.28f, 0.022f);
        dot(0.53f, -0.235f, 0.011f);
        for (int i = 0; i < 5; i++) dot(-0.06f + i * 0.05f, 0.1f - Math.abs(i - 2) * 0.006f, 0.011f);
        solid();
    }

    /** Feuer vor dem Maul des Drachen, im gleichen Maß wie er. power von 0 bis 1 macht es länger. Es wogt weich und flackert nicht. */
    void flame(Canvas canvas, double t, float power, int outer, int inner) {
        c = canvas;
        for (int k = 0; k < 2; k++) {
            float far = power * (k == 0 ? 0.66f : 0.42f), wide = power * (k == 0 ? 0.15f : 0.075f);
            fill.setColor(k == 0 ? outer : inner);
            float a = (float) Math.sin(t * 7 + k) * 0.025f * power, b = (float) Math.sin(t * 5.3 + 2 + k) * 0.03f * power;
// Bauchig, mit drei Zungen an der Spitze.
            blob(0.55f, -0.2f, 0.55f + far * 0.3f, -0.2f - wide * 0.55f, 0.55f + far * 0.6f, -0.2f - wide + a, 0.55f + far * 0.9f, -0.2f - wide * 1.15f + b,
                    0.55f + far * 0.76f, -0.2f - wide * 0.45f + a, 0.55f + far * 1.08f, -0.2f + a, 0.55f + far * 0.76f, -0.2f + wide * 0.5f + b,
                    0.55f + far * 0.86f, -0.2f + wide * 1.1f + a, 0.55f + far * 0.56f, -0.2f + wide + b, 0.55f + far * 0.28f, -0.2f + wide * 0.5f);
        }
        fill.setColor(outer);
        for (int i = 0; i < 4; i++) {
            float q = (float) ((t * 0.7 + i * 0.25) % 1);
            dot(0.55f + power * (0.45f + q * 0.4f), -0.2f + (i - 1.5f) * 0.07f * power - q * 0.12f, 0.016f * power * (1 - q));
        }
    }

    /** Glitzer aus dem Zauberstab: Sternchen ziehen nach außen und sinken. q läuft von 0 bis 1. */
    void glitter(Canvas canvas, float q, int bright, int dim) {
        c = canvas;
        for (int i = 0; i < 22; i++) {
            float own = (q - i % 5 * 0.07f) / 0.7f;
            if (own <= 0 || own >= 1) continue;
            double a = i * 2.4;
            float far = (0.14f + i * 7 % 10 * 0.055f) * (float) Math.sqrt(own);
            float x = 0.436f + (float) Math.cos(a) * far, y = -0.3f + (float) Math.sin(a) * far + own * own * 0.3f;
            float size = (0.042f + i % 3 * 0.02f) * (float) Math.sin(Math.PI * Math.min(1, own * 0.8f + 0.2f));
            fill.setColor(i % 4 == 0 ? dim : bright);
            if (i % 3 == 0) dot(x, y, size * 0.5f);
            else star(x, y, size, size * 0.4f);
        }
    }

    /** Ein Glanz wandert über die Schwertspitze. q läuft von 0 bis 1. */
    void glint(Canvas canvas, float q, int bright) {
        if (q <= 0 || q >= 1) return;
        c = canvas;
        fill.setColor(bright);
        float s = 0.09f * (float) Math.sin(Math.PI * q);
        star(0.48f, -1.2f, s, s * 0.35f);
    }

    /** Die Zunge schnellt zu einer Fliege und bringt sie mit zurück. */
    void tongue(Canvas canvas, float out, boolean going, double t, int color) {
        c = canvas;
        float far = out * 0.75f, x = 0.33f, y = -0.3f, bow = 0.1f * out;
        float ex = 0.33f + 0.75f, ey = -0.42f;
        fill.setColor(color);
        for (int i = 1; i <= 10; i++) {
            float q = i / 10f, nx = 0.33f + far * q, ny = -0.3f - 0.12f * out * q + bow * (float) Math.sin(q * Math.PI);
            limb(x, y, nx, ny, 0.045f);
            x = nx;
            y = ny;
        }
        dot(x, y, 0.05f);
        if (!going) {
            ex = x;
            ey = y;
        }
        fill.setColor(ink);
        float w = (float) Math.sin(t * 20) * 8;
        oval(ex - 0.02f, ey - 0.045f, 0.075f, 0.035f, 55 + w);
        oval(ex + 0.025f, ey - 0.045f, 0.075f, 0.035f, 125 - w);
        oval(ex, ey, 0.075f, 0.05f, 0);
    }

    /** Ein freundlicher Haufen, 1 breit. */
    void heap(Canvas canvas, double t) {
        c = canvas;
        fill.setColor(ink);
        oval(0, -0.14f, 1, 0.34f, 0);
        oval(0.01f, -0.36f, 0.74f, 0.32f, -3);
        oval(0.02f, -0.56f, 0.48f, 0.28f, -5);
        blob(-0.17f, -0.58f, -0.1f, -0.76f, 0.08f, -0.92f, 0.1f, -0.8f, 0.2f, -0.7f, 0.2f, -0.56f);
        cut();
        dot(-0.11f, -0.36f, 0.055f);
        dot(0.15f, -0.36f, 0.055f);
        for (int i = 0; i <= 8; i++) dot(-0.1f + i * 0.03f, -0.2f + (float) Math.sin(i * Math.PI / 8) * 0.06f, 0.018f);
        // Vom Einhorn, also glitzert er ein wenig.
        for (int i = 0; i < 3; i++) {
            float s = 0.5f + 0.5f * (float) Math.sin(t * 1.7 + i * 2.1);
            star(-0.55f + i * 0.55f, -0.75f - i % 2 * 0.35f, 0.1f * s, 0.04f * s);
        }
        solid();
    }

    private void fairy(float open, float s) {
        float w = 0.5f + open * 0.5f;
        c.save();
        c.rotate(12);
        oval(-0.15f * w - 0.03f, -0.13f, 0.38f * w, 0.24f, 32);
        oval(-0.13f * w - 0.03f, 0.08f, 0.3f * w, 0.18f, -24);
        cut();
        oval(-0.18f * w - 0.03f, -0.15f, 0.18f * w, 0.09f, 32);
        oval(-0.15f * w - 0.03f, 0.09f, 0.13f * w, 0.07f, -24);
        solid();
        corner(-0.02f, -0.18f, 0.1f, -0.18f, 0.2f, 0.14f, 0.1f, 0.11f, 0.03f, 0.16f, -0.03f, 0.11f, -0.12f, 0.14f);
        dot(0.05f, -0.29f, 0.11f);
        dot(0, -0.41f, 0.055f);
        limb(0, 0.1f, -0.06f, 0.34f + s * 0.01f, 0.045f);
        limb(0.07f, 0.1f, 0.05f, 0.35f - s * 0.01f, 0.045f);
        chain(0.042f, 0.08f, -0.14f, 0.19f, -0.1f, 0.28f, -0.19f);
        limb(0.27f, -0.14f, 0.35f, -0.33f, 0.018f);
        star(0.365f, -0.38f, 0.085f, 0.038f);
        eye(0.1f, -0.3f);
        c.restore();
    }

    private void witch(float w, float s) {
        c.save();
        // Ein Looping: einmal im Kreis um einen Punkt über ihr.
        if (phase > 0) {
            float q = phase * phase * (3 - 2 * phase);
            c.translate(0, -0.42f);
            c.rotate(-360 * q);
            c.translate(0, 0.42f);
            fill.setColor(bright);
            for (int i = 0; i < 6; i++) star(-0.66f - i * 0.1f, 0.14f - i * i * 0.022f, (0.07f - i * 0.007f) * act, (0.028f - i * 0.003f) * act);
            solid();
        }
        c.rotate(-7);
        limb(-0.36f, 0.14f, 0.54f, 0.14f, 0.035f);
        corner(-0.3f, 0.12f, -0.58f, 0.02f + w * 0.01f, -0.64f, 0.14f, -0.58f, 0.27f - w * 0.01f, -0.3f, 0.17f);
        blob(-0.2f, 0.14f, -0.16f, -0.02f, -0.07f, -0.2f, 0.07f, -0.21f, 0.12f, -0.06f, 0.2f, 0.1f, 0.1f, 0.17f, -0.1f, 0.18f);
        chain(0.055f, 0.06f, 0.12f, 0.17f, 0.26f, 0.13f + s * 0.015f, 0.38f);
        corner(0.1f + s * 0.015f, 0.36f, 0.27f + s * 0.015f, 0.41f, 0.1f + s * 0.015f, 0.415f);
        chain(0.045f, 0.06f, -0.14f, 0.17f, -0.02f, 0.28f, 0.11f);
        dot(0.05f, -0.29f, 0.1f);
        corner(0.12f, -0.33f, 0.24f, -0.25f, 0.11f, -0.25f);
        // Haar und Umhang wehen nach hinten.
        blob(0, -0.34f, -0.14f, -0.3f, -0.26f, -0.2f + w * 0.015f, -0.12f, -0.2f, -0.02f, -0.2f);
        blob(-0.04f, -0.17f, -0.2f, -0.1f, -0.36f, 0.02f + w * 0.02f, -0.16f, 0.05f);
        c.save();
        c.translate(0.04f, -0.36f);
        c.rotate(-10);
        oval(0, 0, 0.36f, 0.055f, 0);
        corner(-0.11f, 0, -0.07f, -0.17f, -0.17f, -0.3f, 0.02f, -0.2f, 0.11f, 0);
        c.restore();
        eye(0.09f, -0.3f);
        c.restore();
    }

    private void wizard(float w) {
        float s = w * 0.01f, lift = act * 0.4f;
        blob(-0.24f + s, -0.01f, -0.18f, -0.3f, -0.1f, -0.58f, 0.08f, -0.58f, 0.15f, -0.3f, 0.22f + s, -0.01f, 0, 0);
        dot(0.01f, -0.66f, 0.11f);
        // Der lange Bart steht vorn ab.
        blob(0.05f, -0.66f, 0.13f, -0.64f, 0.19f, -0.5f, 0.2f + s, -0.3f, 0.12f, -0.38f, 0.02f, -0.52f);
        corner(0.1f, -0.7f, 0.17f, -0.65f, 0.1f, -0.63f);
        // Weiter Ärmel, Stab mit Stern.
        corner(0.02f, -0.54f, 0.3f, -0.5f, 0.26f, -0.34f, 0.02f, -0.42f);
        dot(0.31f, -0.45f, 0.035f);
        limb(0.32f, -0.01f, 0.32f, -0.9f, 0.03f);
        star(0.32f, -0.97f, 0.1f, 0.042f);
        if (act > 0) {
            // Ein Hase schaut unter dem Hut hervor.
            float up = 0.1f * act, y = -0.74f - up;
            oval(-0.045f, y - 0.12f, 0.045f, 0.2f * act, -12);
            oval(0.045f, y - 0.12f, 0.045f, 0.2f * act, 10);
            dot(0, y, 0.075f);
            cut();
            dot(-0.028f, y - 0.01f, 0.014f);
            dot(0.032f, y - 0.01f, 0.014f);
            dot(0.004f, y + 0.022f, 0.01f);
            solid();
        }
        c.save();
        c.translate(-0.01f - act * 0.1f, -0.72f - lift);
        c.rotate(-8 - act * 20);
        oval(0, 0, 0.36f, 0.06f, 0);
        corner(-0.12f, 0, -0.06f, -0.24f, -0.1f, -0.44f, 0.05f, -0.24f, 0.12f, 0);
        cut();
        star(-0.005f, -0.13f, 0.045f, 0.019f);
        solid();
        c.restore();
        eye(0.055f, -0.67f);
    }

    private void dwarf(float w) {
        blob(-0.24f, -0.12f, -0.26f, -0.36f, -0.12f, -0.52f, 0.1f, -0.52f, 0.22f, -0.36f, 0.2f, -0.12f);
        limb(-0.1f, -0.14f, -0.12f + w * 0.04f, -0.05f, 0.12f);
        limb(0.09f, -0.14f, 0.1f - w * 0.04f, -0.05f, 0.12f);
        oval(-0.08f + w * 0.04f, -0.04f, 0.2f, 0.08f, 0);
        oval(0.14f - w * 0.04f, -0.04f, 0.2f, 0.08f, 0);
        dot(0.02f, -0.6f, 0.15f);
        dot(0.17f, -0.58f, 0.05f);
        blob(-0.18f, -0.63f, -0.16f, -0.74f, 0.02f, -0.78f, 0.17f, -0.72f, 0.19f, -0.64f);
        blob(-0.14f, -0.7f, -0.1f, -0.94f, -0.18f, -1.14f, -0.28f + w * 0.01f, -1.16f, -0.02f, -1.06f, 0.14f, -0.72f);
        dot(-0.29f + w * 0.01f, -1.15f, 0.045f);
        // Der Bart wächst, läuft vor ihm her und rollt sich am Ende ein.
        blob(0.02f, -0.56f, 0.18f, -0.54f, 0.26f, -0.42f, 0.27f, -0.26f, 0.16f, -0.32f, 0.02f, -0.42f);
        float[] p = {0.22f, -0.36f, 0.27f, -0.24f, 0.32f, -0.17f, 0.39f, -0.14f, 0.47f, -0.14f, 0.55f, -0.16f, 0.63f, -0.19f, 0.71f, -0.24f, 0.76f, -0.32f, 0.74f, -0.4f, 0.67f, -0.43f, 0.61f, -0.39f, 0.62f, -0.33f};
        float grown = act * (p.length / 2 - 1);
        for (int i = 0; i < p.length / 2 - 1 && i < grown; i++) {
            float q = Math.min(1, grown - i), a = p[i * 2], b = p[i * 2 + 1];
            limb(a, b, a + (p[i * 2 + 2] - a) * q, b + (p[i * 2 + 3] - b) * q, 0.115f - i * 0.0065f);
        }
        chain(0.075f, -0.08f, -0.44f, -0.22f, -0.3f, -0.18f, -0.2f);
        eye(0.09f, -0.63f);
    }

    private void king(float w) {
        float s = w * 0.01f;
        blob(-0.36f + s, -0.01f, -0.28f, -0.34f, -0.14f, -0.6f, 0.12f, -0.6f, 0.24f, -0.34f, 0.3f + s, -0.01f, 0, 0);
        dot(0.02f, -0.71f, 0.13f);
        blob(0.02f, -0.7f, 0.15f, -0.69f, 0.19f, -0.6f, 0.13f, -0.5f, 0.03f, -0.54f);
        chain(0.075f, 0.1f, -0.5f, 0.26f, -0.4f, 0.34f, -0.46f);
        limb(0.35f, -0.24f, 0.35f, -0.66f, 0.03f);
        dot(0.35f, -0.71f, 0.055f);
        limb(0.35f, -0.76f, 0.35f, -0.83f, 0.022f);
        limb(0.32f, -0.8f, 0.38f, -0.8f, 0.022f);
        cut();
        // Hermelinkragen und Saum.
        for (int i = 0; i < 6; i++) dot(-0.13f + i * 0.045f, -0.54f + (float) Math.sin(i * Math.PI / 5) * 0.05f, 0.011f);
        for (int i = 0; i < 7; i++) dot(-0.27f + i * 0.085f + s, -0.06f, 0.014f);
        dot(0.07f, -0.72f, 0.02f);
        solid();
        // Die Krone hüpft hoch, dreht sich zweimal und landet wieder.
        float hop = phase > 0 ? (float) Math.sin(Math.PI * phase) : 0;
        c.save();
        c.translate(0.01f, -0.8f - hop * 0.42f);
        c.scale(phase > 0 ? (float) Math.cos(phase * Math.PI * 4) : 1, 1);
        corner(-0.15f, 0.02f, -0.19f, -0.2f, -0.09f, -0.1f, 0, -0.25f, 0.09f, -0.1f, 0.19f, -0.2f, 0.15f, 0.02f);
        dot(-0.19f, -0.21f, 0.025f);
        dot(0, -0.26f, 0.028f);
        dot(0.19f, -0.21f, 0.025f);
        cut();
        dot(-0.07f, -0.03f, 0.014f);
        dot(0, -0.035f, 0.018f);
        dot(0.07f, -0.03f, 0.014f);
        solid();
        c.restore();
    }

    private void wolf(float w) {
        blob(-0.32f, -0.44f, -0.1f, -0.52f, 0.12f, -0.58f, 0.22f, -0.44f, 0.12f, -0.3f, -0.08f, -0.28f, -0.3f, -0.28f);
        legs(-0.28f, 0.06f, -0.36f, 0.065f, w * 0.06f);
        float k = w * 0.015f;
        blob(-0.28f, -0.42f, -0.42f, -0.4f + k, -0.56f, -0.26f + k, -0.6f, -0.12f + k, -0.46f, -0.18f + k, -0.32f, -0.3f);
        // Zum Heulen legt er den Kopf in den Nacken.
        c.save();
        c.translate(0.14f, -0.5f);
        c.rotate(-58 * act);
        c.translate(-0.14f, 0.5f);
        blob(0.02f, -0.52f, 0.1f, -0.68f, 0.24f, -0.74f, 0.36f, -0.64f, 0.58f, -0.56f, 0.57f, -0.5f, 0.38f, -0.48f, 0.26f, -0.42f, 0.1f, -0.38f);
        if (act > 0) blob(0.3f, -0.5f, 0.44f, -0.49f + act * 0.04f, 0.54f, -0.46f + act * 0.06f, 0.5f, -0.42f + act * 0.06f, 0.36f, -0.43f, 0.26f, -0.42f);
        corner(0.1f, -0.64f, 0.09f, -0.84f, 0.22f, -0.71f);
        corner(0.18f, -0.7f, 0.22f, -0.87f, 0.3f, -0.68f);
        eye(0.32f, -0.62f);
        c.restore();
    }

    private void ghost(double t) {
        // Nach dem „buh“ wird es durchsichtig und kommt wieder. Alles aus einem Stück, sonst sähe man die Teile durch.
        float gone = phase > 0.42f ? (float) Math.sin(Math.PI * (phase - 0.42f) / 0.58f) : 0;
        int alpha = Math.round(255 * (1 - 0.92f * gone)) << 24;
        fill.setColor(ink & 0xFFFFFF | alpha);
        float up = act * (1 - gone) * 0.12f, scare = act * (1 - gone);
        float[] p = new float[44];
        float[] top = {-0.24f, 0.1f, -0.25f, -0.08f, -0.34f, -0.02f - up, -0.46f, -0.08f - up * 2, -0.42f, -0.18f - up * 2, -0.24f, -0.24f, -0.17f, -0.4f, 0, -0.48f, 0.17f, -0.4f, 0.24f, -0.24f, 0.42f, -0.18f - up * 2, 0.46f, -0.08f - up * 2, 0.34f, -0.02f - up, 0.25f, -0.08f, 0.24f, 0.1f};
        System.arraycopy(top, 0, p, 0, 30);
        for (int i = 0; i < 7; i++) {
            p[30 + i * 2] = 0.24f - i * 0.08f;
            p[31 + i * 2] = (i % 2 == 0 ? 0.4f : 0.3f) + (float) Math.sin(t * 2.4 + i) * 0.025f;
        }
        blob(p);
        fill.setColor(light & 0xFFFFFF | alpha);
        oval(-0.075f, -0.25f, 0.07f, 0.1f + scare * 0.03f, 0);
        oval(0.075f, -0.25f, 0.07f, 0.1f + scare * 0.03f, 0);
        oval(0, -0.12f, 0.06f + scare * 0.05f, 0.035f + scare * 0.11f, 0);
        solid();
    }

    private void goose(float w) {
        blob(-0.42f, -0.5f, -0.3f, -0.46f, -0.06f, -0.52f, 0.16f, -0.44f, 0.24f, -0.3f, 0.1f, -0.16f, -0.14f, -0.15f, -0.32f, -0.28f);
        chain(0.12f, 0.14f, -0.36f, 0.22f, -0.5f, 0.2f, -0.64f);
        chain(0.1f, 0.2f, -0.64f, 0.18f, -0.74f, 0.22f, -0.82f);
        oval(0.25f, -0.85f, 0.2f, 0.16f, 0);
        corner(0.31f, -0.91f, 0.48f, -0.83f, 0.31f, -0.79f);
        chain(0.035f, -0.04f, -0.18f, -0.04f + w * 0.05f, -0.02f, 0.08f + w * 0.05f, -0.02f);
        chain(0.035f, 0.06f, -0.18f, 0.06f - w * 0.05f, -0.02f, 0.18f - w * 0.05f, -0.02f);
        float flap = act * 0.16f;
        if (act > 0) blob(-0.02f, -0.42f, -0.2f, -0.52f - flap, -0.4f, -0.58f - flap * 1.5f, -0.26f, -0.4f - flap * 0.4f, -0.1f, -0.34f);
        cut();
        for (int i = 0; i <= 10; i++) dot(-0.2f + i * 0.026f, -0.33f + (float) Math.sin(i * Math.PI / 10) * 0.08f, 0.01f);
        dot(0.28f, -0.87f, 0.022f);
        solid();
    }

    private void coach(double t) {
        float in = act, out = 1 - in, y = -0.47f + 0.17f * in;
        // Räder, Bock und Laterne verschwinden, übrig bleibt ein Kürbis.
        if (out > 0.05f) {
            for (int i = 0; i < 2; i++) {
                float x = i == 0 ? -0.28f : 0.3f, r = (i == 0 ? 0.2f : 0.15f) * out;
                ring(x, -r - 0.015f, r, t * 0.8, 0.032f * out);
            }
            limb(-0.28f * out, -0.2f * out, 0.3f * out, -0.2f * out, 0.04f * out);
            chain(0.035f * out, 0.3f * out, -0.24f, 0.46f * out, -0.34f, 0.5f * out, -0.5f);
            dot(0.5f * out, -0.55f, 0.05f * out);
            blob(-0.1f * out, y - 0.24f, -0.12f * out, y - 0.3f * out - 0.02f, 0, y - 0.38f * out, 0.12f * out, y - 0.3f * out - 0.02f, 0.1f * out, y - 0.24f);
        }
        oval(-0.2f, y, 0.34f, 0.46f, 0);
        oval(0.2f, y, 0.34f, 0.46f, 0);
        oval(0, y, 0.44f, 0.54f, 0);
        if (in > 0) {
            chain(0.06f * in, 0, y - 0.22f, 0.02f, y - 0.22f - 0.12f * in, 0.09f * in, y - 0.24f - 0.14f * in);
            oval(-0.12f * in, y - 0.3f, 0.2f * in, 0.09f * in, 18);
        }
        cut();
        for (int k = -1; k <= 1; k += 2) for (int i = 0; i <= 10; i++) {
            double a = (i / 10.0 - 0.5) * 2.4;
            dot(k * (0.13f + 0.06f * (float) Math.cos(a)), y + (float) Math.sin(a) * 0.23f, 0.008f);
        }
        if (in < 0.5f) {
            float o = 1 - in * 2;
            c.drawRoundRect(-0.085f * o, y - 0.13f * o, 0.085f * o, y + 0.05f * o, 0.05f * o, 0.05f * o, fill);
            solid();
            dot(0.005f, y - 0.03f * o, 0.045f * o);
            limb(0.005f, y + 0.02f * o, 0.005f, y + 0.04f * o, 0.08f * o);
        }
        // Der Kürbis lächelt.
        if (in > 0.5f) {
            float g = in * 2 - 1;
            cut();
            dot(-0.06f, y - 0.05f, 0.024f * g);
            dot(0.08f, y - 0.05f, 0.024f * g);
            for (int i = 0; i <= 8; i++) dot(-0.05f + i * 0.015f, y + 0.05f + (float) Math.sin(i * Math.PI / 8) * 0.04f, 0.012f * g);
        }
        solid();
    }

    /** Das goldene Ei, 1 hoch gerechnet wie der Haufen. Nach einer Weile schlüpft ein Küken. s sind Sekunden seit dem Legen. */
    void egg(Canvas canvas, float s, int gold) {
        c = canvas;
        float open = Math.max(0, Math.min(1, (s - 2.2f) / 0.7f));
        if (open > 0) {
            fill.setColor(ink);
            dot(0, -0.42f - open * 0.3f, 0.25f);
            corner(0.2f, -0.5f - open * 0.3f, 0.4f, -0.42f - open * 0.3f, 0.2f, -0.36f - open * 0.3f);
            limb(0, -0.64f - open * 0.3f, -0.05f, -0.74f - open * 0.3f, 0.04f);
            limb(0.02f, -0.64f - open * 0.3f, 0.06f, -0.74f - open * 0.3f, 0.04f);
            cut();
            dot(0.09f, -0.48f - open * 0.3f, 0.045f);
        }
        fill.setColor(gold);
        // Untere Schale mit Zacken, obere klappt zur Seite.
        blob(-0.32f, -0.36f, -0.25f, -0.1f, 0, 0, 0.25f, -0.1f, 0.32f, -0.36f, 0, -0.3f);
        corner(-0.33f, -0.34f, -0.22f, -0.5f, -0.11f, -0.36f, 0, -0.5f, 0.11f, -0.36f, 0.22f, -0.5f, 0.33f, -0.34f, 0.2f, -0.2f, -0.2f, -0.2f);
        c.save();
        c.translate(-0.3f, -0.4f);
        c.rotate(-105 * open);
        c.translate(0.3f, 0.4f);
        blob(-0.32f, -0.38f, -0.22f, -0.7f, 0, -0.86f, 0.22f, -0.7f, 0.32f, -0.38f, 0, -0.34f);
        c.restore();
    }

    private void castle(float s) {
        corner(-0.3f, 0.08f, -0.3f, -0.42f, 0.3f, -0.42f, 0.3f, 0.08f);
        for (int i = 0; i < 5; i++) c.drawRect(-0.28f + i * 0.125f, -0.48f, -0.21f + i * 0.125f, -0.4f, fill);
        float[] p = {-0.36f, 0.11f, -0.6f, 0.36f, 0.11f, -0.6f, 0, 0.13f, -0.8f};
        for (int i = 0; i < 9; i += 3) {
            float x = p[i], r = p[i + 1], top = p[i + 2];
            corner(x - r, 0.08f, x - r, top, x + r, top, x + r, 0.08f);
            corner(x - r - 0.045f, top + 0.01f, x, top - 0.3f, x + r + 0.045f, top + 0.01f);
            limb(x, top - 0.28f, x, top - 0.4f, 0.014f);
            corner(x, top - 0.4f, x + 0.12f, top - 0.365f + s * 0.01f, x, top - 0.33f);
        }
        cut();
        blob(-0.08f, 0.08f, -0.08f, -0.12f, 0, -0.2f, 0.08f, -0.12f, 0.08f, 0.08f);
        oval(-0.36f, -0.46f, 0.07f, 0.12f, 0);
        oval(0.36f, -0.46f, 0.07f, 0.12f, 0);
        oval(0, -0.66f, 0.08f, 0.14f, 0);
        oval(-0.16f, -0.28f, 0.06f, 0.1f, 0);
        oval(0.16f, -0.28f, 0.06f, 0.1f, 0);
        solid();
    }
}
