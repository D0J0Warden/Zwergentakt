package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Hintergrund des Schattentheaters: Licht, Hügel, was vorbeizieht, und die Jahreszeit.
 * Nichts steht still, auch Hügel und Bäume nicht. Ein Standbild über viele Stunden könnte sich auf OLED-Bildschirmen einbrennen.
 */
abstract class Scenery extends View {
    private static final long FRAME = 33;
    /** Dunkles Braun statt Schwarz: weicher und auf jedem Licht gut zu sehen. */
    static final int INK = 0xFF1C120D;
    private static final float DRIFT = 0.012f;

    /** Was im Hintergrund steht und mit dem Boden nach links zieht. */
    private static final class Prop {
        int kind;
        float x, size;
    }

    /** Flocke, Blatt, Blüte, Luftblase oder Stern. */
    private static final class Flake {
        float x, y, speed, phase, size;
    }

    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final Shade shade = new Shade();
    final Random random = new Random();
    World world = World.ALL[0];
    /** Größe der Figuren: 1 = mittel. */
    float scale = 1;
    /** Ob Schneemann, Torte und die anderen Gäste der Jahreszeit im Hintergrund vorbeikommen. */
    boolean guests = true;
    int season = World.NONE, light = 0xFFFF8A3C;
    private final List<Prop> props = new ArrayList<>();
    private final List<Flake> flakes = new ArrayList<>();
    private int nextProp;
    private long last;
    private float ground;
    private boolean running;

    Scenery(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** season ist schon aufgelöst, nie AUTO. */
    void scene(World world, int season) {
        this.world = world;
        this.season = weather(world, season);
        props.clear();
        flakes.clear();
        heaps.clear();
        nextProp = 0;
        for (int i = 0; i < 3; i++) prop(0.12f + i * 0.45f);
        for (int i = 0; i < 16; i++) {
            Flake f = new Flake();
            f.x = random.nextFloat();
            f.y = random.nextFloat();
            f.speed = 0.6f + random.nextFloat() * 0.8f;
            f.phase = random.nextFloat() * 6.3f;
            f.size = 0.7f + random.nextFloat() * 0.6f;
            flakes.add(f);
        }
        invalidate();
    }

    void light(int color) {
        light = color;
        invalidate();
    }

    void scale(float s) {
        scale = s;
    }

    void run(boolean on) {
        setVisibility(on ? VISIBLE : GONE);
        if (on == running) return;
        running = on;
        last = 0;
        if (on) invalidate();
    }

    /** Unter Wasser, im Weltall und im Dschungel gibt es nur Geburtstage, im Eis ist immer Winter. */
    private static int weather(World world, int season) {
        if (season == World.BIRTHDAY || season == World.NONE) return season;
        if (world == World.ALL[World.ICE]) return World.WINTER;
        return world == World.ALL[World.SEA] || world == World.ALL[World.SPACE] || world == World.ALL[World.JUNGLE] ? World.NONE : season;
    }

    /** Gast der Jahreszeit für den Hintergrund, sonst -1. */
    private int guest() {
        if (!guests) return -1;
        return season == World.WINTER ? Shade.SNOWMAN : season == World.EASTER ? Shade.BASKET : season == World.LANTERN ? Shade.LANTERNS : season == World.BIRTHDAY ? Shade.CAKE : -1;
    }

    private void prop(float x) {
        Prop p = new Prop();
        int guest = guest();
        p.kind = nextProp % 3 == 1 && guest >= 0 ? guest : world.props[nextProp % world.props.length];
        nextProp++;
        p.x = x;
        p.size = Shade.size(p.kind) * (0.85f + random.nextFloat() * 0.3f) * (guest == p.kind ? 1.15f : 1);
        props.add(p);
    }

    final float less() {
        return Math.min(getWidth(), getHeight());
    }

    final float hill(float x) {
        float at = x / Math.max(1, getWidth()) + ground;
        return getHeight() * (0.82f + 0.03f * (float) Math.sin(at * 5.2) + 0.012f * (float) Math.sin(at * 11));
    }

    /** Farbe hinter den Figuren: 0 = Licht, 1 = ganz dunkel. */
    final int tone(float dark) {
        return Ui.mix(light, INK, dark);
    }

    /** Alles, was sich bewegt. s ist die Zeit seit dem letzten Bild in Sekunden. */
    abstract void step(float s, long now);

    /** Die Figuren vor dem Boden. */
    abstract void actors(Canvas c, long now);

    /** Wo das Bild endet, darunter ist nur noch Boden. */
    float floor() {
        return getHeight();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!running || getWidth() == 0) return;
        long now = SystemClock.elapsedRealtime();
        float s = last == 0 ? 0 : Math.min(200, now - last) / 1000f;
        last = now;
        ground += DRIFT * s;
        if (ground > 1e4) ground = 0;
        double t = now / 1000.0;
        float w = getWidth(), h = getHeight();
        move(s);
        step(s, now);
        lamp(c, t);
        far(c, t);
        for (Prop p : props) {
            shade.colors(tone(0.45f), tone(0.12f));
            figure(c, p.kind, p.x * w, hill(p.x * w) + p.size * less() * 0.04f, p.size * less(), false, t + p.x);
        }
        fill.setColor(INK);
        path.reset();
        path.moveTo(0, h);
        for (int i = 0; i <= 24; i++) path.lineTo(w * i / 24f, hill(w * i / 24f));
        path.lineTo(w, h);
        path.close();
        c.drawPath(path, fill);
        shade.colors(INK, light);
        actors(c, now);
        if (!screened()) air(c, t);
        postInvalidateDelayed(FRAME);
    }

    private void move(float s) {
        if (rolling) for (Heap h : heaps) h.x -= DRIFT * s * getWidth();
        for (int i = props.size() - 1; i >= 0; i--) {
            Prop p = props.get(i);
            p.x -= DRIFT * s;
            if (p.x < -p.size * less() / Math.max(1, getWidth()) - 0.05f) {
                props.remove(i);
                prop(1.05f + Shade.size(Shade.TREE) * less() / Math.max(1, getWidth()) + random.nextFloat() * 0.1f);
            }
        }
    }

    /** Die Lampe hinter dem Tuch: in der Mitte etwas heller, und sie schwankt ganz langsam. */
    private void lamp(Canvas c, double t) {
        float x = getWidth() * (0.5f + 0.08f * (float) Math.sin(t / 17)), y = getHeight() * (0.4f + 0.05f * (float) Math.sin(t / 23));
        float r = Math.max(getWidth(), getHeight()) * 0.62f;
        for (int i = 0; i < 20; i++) {
            fill.setColor(0x05FFFFFF);
            c.drawCircle(x, y, r * (1 - i * 0.045f), fill);
        }
    }

    private void far(Canvas c, double t) {
        float w = getWidth(), h = getHeight(), slow = ground * 0.35f;
        if (world == World.ALL[World.SPACE]) {
            shade.colors(tone(0.3f), light);
            for (Flake f : flakes) {
                float x = wrap(f.x - ground * 0.25f * f.speed), y = f.y * 0.75f;
                figure(c, Shade.STAR, x * w, y * h, less() * 0.035f * f.size, false, t);
            }
        } else if (world == World.ALL[World.CITY]) {
            shade.colors(tone(0.2f), tone(0.06f));
            for (int i = 0; i < 9; i++) {
                float x = wrap(i / 9f - slow) * w;
                figure(c, i % 3 == 1 ? Shade.HOUSE : Shade.TOWER, x, h * 0.84f, less() * (0.42f + (i * 5 % 4) * 0.06f), false, t);
            }
            return;
        } else if (world == World.ALL[World.JUNGLE]) row(c, Shade.PALM, 5, 0.72f, 0.4f, slow, t);
        else if (world == World.ALL[World.ICE]) row(c, Shade.ICEBERG, 4, 0.68f, 0.5f, slow, t);
        else if (world == World.ALL[World.FAIRYLAND]) row(c, Shade.CASTLE, 2, 0.64f, 0.4f, slow, t);
        boolean sea = world == World.ALL[World.SEA];
        for (int k = 0; k < 2; k++) {
            fill.setColor(tone(0.13f + k * 0.12f));
            path.reset();
            path.moveTo(0, h);
            for (int i = 0; i <= 24; i++) {
                float at = i / 24f + slow * (1 + k * 0.5f) + k * 1.3f;
                path.lineTo(w * i / 24f, h * (0.62f + k * 0.08f + (sea ? 0.03f : 0.05f) * (float) Math.sin(at * 6.1) + 0.02f * (float) Math.sin(at * 13)));
            }
            path.lineTo(w, h);
            path.close();
            c.drawPath(path, fill);
        }
    }

    /** Was weit hinten hinter den Hügeln hervorschaut. */
    private void row(Canvas c, int kind, int n, float y, float size, float slow, double t) {
        shade.colors(tone(0.13f), tone(0.03f));
        for (int i = 0; i < n; i++) figure(c, kind, (wrap((i + 0.35f) / n * 1.2f - slow) * 1.2f - 0.1f) * getWidth(), getHeight() * y, less() * size * (0.85f + i * 3 % 4 * 0.1f), i % 2 == 1 && kind != Shade.CASTLE, t + i);
    }

    /** -0.1 bis 1.1 im Kreis. */
    private static float wrap(float x) {
        x = (x + 0.1f) % 1.2f;
        return (x < 0 ? x + 1.2f : x) - 0.1f;
    }

    /** Ob die Figuren selbst bestimmen, wann Flocken und Blasen gezeichnet werden. */
    boolean screened() {
        return false;
    }

    final void air(Canvas c, double t) {
        float w = getWidth(), h = floor(), u = less();
        if (world == World.ALL[World.SEA]) {
            fill.setColor(tone(0.35f));
            fill.setStyle(Paint.Style.STROKE);
            fill.setStrokeWidth(Math.max(1, u * 0.005f));
            for (Flake f : flakes) {
                float y = 1 - (float) ((f.y + t * 0.025 * f.speed) % 1);
                c.drawCircle((f.x + 0.015f * (float) Math.sin(t + f.phase)) * w, y * h, u * 0.012f * f.size, fill);
            }
            fill.setStyle(Paint.Style.FILL);
        }
        if (season == World.NONE) return;
        boolean up = season == World.SUMMER;
        for (int i = 0; i < flakes.size(); i++) {
            Flake f = flakes.get(i);
            float fall = season == World.WINTER ? 0.045f : season == World.SUMMER ? 0.02f : 0.035f;
            float y = (float) ((f.y + t * fall * f.speed) % 1) * 1.1f - 0.05f, x = wrap(f.x + 0.05f * (float) Math.sin(t * 0.6 * f.speed + f.phase));
            c.save();
            c.translate(x * w, (up ? 1 - y : y) * h);
            c.rotate((float) (t * 25 * f.speed + f.phase * 57) % 360);
            float size = u * (season == World.WINTER ? 0.035f : 0.055f) * f.size;
            c.scale(size, size);
            flake(c, i);
            c.restore();
        }
    }

    private void flake(Canvas c, int i) {
        if (season == World.WINTER) {
            fill.setColor(Ui.mix(light, 0xFFFFFFFF, 0.75f));
            for (int k = 0; k < 3; k++) {
                c.rotate(60);
                c.drawRect(-0.5f, -0.05f, 0.5f, 0.05f, fill);
                c.drawCircle(0.42f, 0, 0.09f, fill);
                c.drawCircle(-0.42f, 0, 0.09f, fill);
            }
        } else if (season == World.SUMMER) {
            // Schirmchen vom Löwenzahn.
            fill.setColor(tone(0.55f));
            c.drawRect(-0.025f, -0.1f, 0.025f, 0.5f, fill);
            c.drawCircle(0, 0.5f, 0.07f, fill);
            for (int k = -2; k <= 2; k++) {
                c.save();
                c.translate(0, -0.1f);
                c.rotate(k * 28);
                c.drawRect(-0.018f, -0.45f, 0.018f, 0, fill);
                c.drawCircle(0, -0.45f, 0.05f, fill);
                c.restore();
            }
        } else if (season == World.BIRTHDAY) {
            fill.setColor(tone(0.35f + i % 3 * 0.2f));
            if (i % 2 == 0) c.drawRect(-0.3f, -0.12f, 0.3f, 0.12f, fill);
            else c.drawCircle(0, 0, 0.2f, fill);
        } else if (season == World.AUTUMN || season == World.LANTERN) {
            fill.setColor(tone(0.6f));
            leaf(c, 0.55f, 0.28f);
            c.drawRect(-0.75f, -0.03f, -0.4f, 0.03f, fill);
        } else {
            fill.setColor(Ui.mix(light, 0xFFFFFFFF, 0.6f));
            leaf(c, 0.4f, 0.24f);
        }
    }

    private void leaf(Canvas c, float far, float wide) {
        path.reset();
        path.moveTo(-far, 0);
        for (int i = 1; i < 16; i++) {
            double a = Math.PI - i * Math.PI / 8;
            float x = (float) Math.cos(a), y = (float) Math.sin(a);
            path.lineTo(x * far, y * Math.abs(y) * wide);
        }
        path.close();
        c.drawPath(path, fill);
    }

    /** Eine Figur an ihre Stelle, u ist ihre Größe in Punkten. */
    final void figure(Canvas c, int kind, float x, float y, float u, boolean left, double t) {
        c.save();
        c.translate(x, y);
        c.scale(left ? -u : u, u);
        shade.draw(c, kind, t);
        c.restore();
    }

    // ---------------------------------------------------------------- Kunststücke

    /** So lange dauert ein Kunststück, in Millisekunden. */
    private static final long TRICK = 2200, TONGUE = 1000, LIES = 9000;

    /** Was das Einhorn fallen lässt. Liegt fest auf dem Boden, auch wenn das Einhorn weiterläuft. */
    private static final class Heap {
        float x, from, to, size;
        long at;
        boolean egg;
    }

    private final List<Heap> heaps = new ArrayList<>();
    /** Ob der Boden unter den Figuren nach links zieht und die Haufen mitnimmt. */
    boolean rolling;

    /** Ob ein Tipp die Stelle trifft, an der diese Figur etwas kann. Der Bereich ist großzügig, für kleine Finger. */
    final boolean spot(int kind, float x, float y, float u, boolean left, float tx, float ty) {
        float a, b;
        switch (kind) {
            case Shade.DRAGON: a = 0.5f; b = -0.24f; break;
            case Shade.FAIRY: a = 0.436f; b = -0.3f; break;
            case Shade.FROG: a = 0.28f; b = -0.34f; break;
            case Shade.UNICORN: a = -0.4f; b = -0.46f; break;
            case Shade.OWL: a = 0; b = -0.2f; break;
            case Shade.KNIGHT: a = -0.2f; b = -0.43f; break;
            case Shade.WITCH: a = -0.44f; b = 0.2f; break;
            case Shade.WIZARD: a = -0.03f; b = -0.88f; break;
            case Shade.DWARF: a = 0.2f; b = -0.4f; break;
            case Shade.KING: a = 0.01f; b = -0.9f; break;
            case Shade.WOLF: a = 0.46f; b = -0.54f; break;
            case Shade.GHOST: a = 0; b = -0.2f; break;
            case Shade.GOOSE: a = -0.34f; b = -0.42f; break;
            case Shade.COACH: a = 0; b = -0.45f; break;
            case Shade.PRINCESS: a = 0.01f; b = -0.8f; break;
            default: return false;
        }
        return Math.hypot(x + (left ? -a : a) * u - tx, y + b * u - ty) < Math.max(u * 0.2f, less() * 0.05f);
    }

    private static long lasts(int kind) {
        switch (kind) {
            case Shade.PRINCESS: case Shade.COACH: return 4200;
            case Shade.KNIGHT: case Shade.WIZARD: case Shade.DWARF: case Shade.GHOST: return 3200;
            case Shade.WOLF: return 2800;
            case Shade.KING: return 1500;
            default: return TRICK;
        }
    }

    /** Beginnt ein Kunststück. ground ist die Höhe des Bodens unter der Figur, unter 0 gilt der Hügel. */
    final void begin(int kind, float x, float y, float u, boolean left, float ground) {
        if (kind != Shade.UNICORN && kind != Shade.GOOSE) return;
        Heap h = new Heap();
        h.x = x + (left ? 0.5f : -0.5f) * u;
        h.from = y - 0.36f * u;
        h.to = ground;
        h.egg = kind == Shade.GOOSE;
        h.size = u * (h.egg ? 0.42f : 0.24f);
        h.x = Math.max(inset() + h.size * 0.5f, Math.min(getWidth() - inset() - h.size * 0.5f, h.x));
        h.at = SystemClock.elapsedRealtime();
        heaps.add(h);
        if (heaps.size() > 8) heaps.remove(0);
    }

    /** Wächst schnell, bleibt kurz, zieht sich zurück. */
    static float swell(long since, long length) {
        float q = since / (float) length;
        if (q < 0 || q >= 1) return 0;
        float s = Math.min(1, Math.min(q / 0.22f, (1 - q) / 0.35f));
        return s * s * (3 - 2 * s);
    }

    /** Zeichnet eine Figur und dazu ihr Kunststück, wenn es läuft. Farben wie das Licht, damit es im Zimmer ruhig bleibt. */
    final void player(Canvas c, int kind, float x, float y, float u, boolean left, double t, long trick, long now) {
        shade.bright = Ui.mix(light, 0xFFFFFFFF, 0.8f);
        float q = trick == 0 ? 0 : (now - trick) / (float) lasts(kind);
        shade.phase = q < 1 ? q : 0;
        shade.act = trick == 0 ? 0 : swell(now - trick, lasts(kind));
        shade.colors(INK, light);
        figure(c, kind, x, y, u, left, t);
        shade.act = shade.phase = 0;
    }

    /** Das Kunststück selbst, getrennt, damit es im Suchspiel vor dem Busch liegt. */
    final void trick(Canvas c, int kind, float x, float y, float u, boolean left, long trick, long now) {
        if (trick == 0 || now - trick >= lasts(kind)) return;
        long since = now - trick;
        double t = now / 1000.0;
        int bright = Ui.mix(light, 0xFFFFFFFF, 0.8f);
        if (kind == Shade.OWL) {
            bubble(c, "huh", x + 0.1f * u, y - 0.36f * u, u, swell(since, TRICK), bright);
            return;
        } else if (kind == Shade.WOLF) {
            bubble(c, "auuu", x + (left ? -0.4f : 0.4f) * u, y - 0.98f * u, u * 0.7f, swell(since - 300, 2300), bright);
            return;
        } else if (kind == Shade.GHOST) {
            bubble(c, "buh", x + 0.16f * u, y - 0.42f * u, u, swell(since, 1500), bright);
            return;
        }
        c.save();
        c.translate(x, y);
        c.scale(left ? -u : u, u);
        if (kind == Shade.DRAGON) shade.flame(c, t, swell(since, TRICK), tone(0.42f), bright);
        else if (kind == Shade.PRINCESS) shade.hearts(c, since / (float) lasts(kind), t, bright, tone(0.4f));
        else if (kind == Shade.COACH) {
            // Zauberstaub beim Hin- und beim Zurückverwandeln.
            c.translate(-0.436f, -0.15f);
            shade.glitter(c, since / 1500f, bright, tone(0.3f));
            shade.glitter(c, (since - 2700) / 1500f, bright, tone(0.3f));
        } else if (kind == Shade.KNIGHT) shade.glint(c, (since - 800) / 900f, bright);
        else if (kind == Shade.FAIRY) shade.glitter(c, since / (float) TRICK, bright, tone(0.3f));
        else if (kind == Shade.FROG && since < TONGUE) shade.tongue(c, (float) Math.sin(Math.PI * since / TONGUE), since < TONGUE / 2, t, tone(0.55f));
        c.restore();
    }

    /** Kleine Sprechblase. Die Schrift steht immer richtig herum, auch wenn die Figur nach links schaut. */
    private void bubble(Canvas c, String s, float x, float y, float u, float grow, int paper) {
        if (grow <= 0) return;
        float size = Math.max(u * 0.2f, less() * 0.045f), wide = size * (1.3f + s.length() * 0.6f), high = size * 1.7f;
        // Am Rand rückt sie herein, damit man sie ganz lesen kann.
        float mx = Math.max(inset() + wide * 0.55f, Math.min(getWidth() - inset() - wide * 0.55f, x + wide * 0.55f)), my = Math.max(high * 0.6f, y - high * 0.75f);
        c.save();
        c.translate(x, y);
        c.scale(grow, grow);
        c.translate(mx - x, my - y);
        fill.setColor(paper);
        c.drawRoundRect(-wide / 2, -high / 2, wide / 2, high / 2, high / 2, high / 2, fill);
        path.reset();
        path.moveTo(-wide * 0.3f, high * 0.3f);
        path.lineTo(x - mx, Math.max(high * 0.6f, y - my));
        path.lineTo(-wide * 0.08f, high * 0.42f);
        path.close();
        c.drawPath(path, fill);
        fill.setColor(INK);
        fill.setTypeface(Ui.STRONG);
        fill.setTextAlign(Paint.Align.CENTER);
        fill.setTextSize(size);
        c.drawText(s, 0, size * 0.33f, fill);
        c.restore();
    }

    /** Die Haufen fallen, liegen eine Weile und werden dann kleiner, bis sie weg sind. */
    final void heaps(Canvas c, long now) {
        for (int i = heaps.size() - 1; i >= 0; i--) {
            Heap h = heaps.get(i);
            long since = now - h.at;
            if (since > LIES || h.x < -h.size) {
                heaps.remove(i);
                continue;
            }
            float ground = h.to >= 0 ? h.to : soil(h.x), q = since / 450f;
            float y = Math.min(ground, h.from + (ground - h.from) * q * q), left = Math.min(1, (LIES - since) / 900f);
            // Beim Aufkommen wird er kurz breit.
            float flat = since > 450 && since < 800 ? (float) Math.sin((since - 450) / 350.0 * Math.PI) * 0.22f : 0;
            c.save();
            c.translate(h.x, y + h.size * 0.06f);
            c.scale(h.size * left * (1 + flat), h.size * left * (1 - flat));
            shade.colors(h.egg ? INK : tone(0.9f), Ui.mix(light, 0xFFFFFFFF, 0.8f));
            if (h.egg) shade.egg(c, since / 1000f, Ui.mix(light, 0xFFFFFFFF, 0.72f));
            else shade.heap(c, now / 1000.0);
            c.restore();
        }
        shade.colors(INK, light);
    }

    /** So viel ist links und rechts verdeckt. */
    float inset() {
        return 0;
    }

    /** Wo der Boden für Figuren ist. */
    float soil(float x) {
        return hill(x);
    }

    /** Höhe eines Hüpfers, 0 bis 1. */
    static float jump(long hop, long now) {
        return hop > 0 && now - hop < 700 ? (float) Math.sin((now - hop) / 700.0 * Math.PI) : 0;
    }
}
