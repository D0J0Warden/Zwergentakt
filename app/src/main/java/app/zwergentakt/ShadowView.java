package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;

/** Zuschauen: Figuren der gewählten Welt ziehen von selbst vorbei, ein Tipp lässt sie hüpfen oder schickt eine neue los. */
final class ShadowView extends Scenery {
    private static final int MOST = 9;

    private static final class Figure {
        int kind;
        /** Lage und Tempo in Bildbreiten, Größe in Anteilen der kürzeren Seite. */
        float x, y, speed, size;
        long hop, trick;
    }

    private final List<Figure> figures = new ArrayList<>();
    private int nextWalk, nextFly;

    ShadowView(Context c) {
        super(c);
        rolling = true;
        scene(World.ALL[0], World.NONE);
    }

    @Override
    void scene(World world, int season) {
        super.scene(world, season);
        figures.clear();
        // Jedes Mal beginnt jemand anderes, sonst kämen bei vielen Figuren manche nie an die Reihe.
        nextWalk = random.nextInt(60);
        nextFly = random.nextInt(60);
        if (world.walk.length > 0) {
            walk().x = 0.2f;
            walk().x = 0.72f;
        }
        for (int i = 0; i < flying(); i++) fly().x = 0.25f + i * 0.3f;
    }

    /** Wo niemand läuft, ist mehr in der Luft oder im Wasser. */
    private int flying() {
        return world.walk.length == 0 ? 4 : world == World.ALL[World.SPACE] ? 2 : 1;
    }

    private Figure walk() {
        int k = world.walk[nextWalk++ % world.walk.length];
        // Jede dritte Figur ist zur Laternenzeit ein Kind mit Laterne.
        if (season == World.LANTERN && world != World.ALL[World.SPACE] && nextWalk % 3 == 0) k = Shade.LANTERNS;
        return add(k);
    }

    private Figure fly() {
        int k = world.fly[nextFly++ % world.fly.length];
        if (season == World.BIRTHDAY && nextFly % 2 == 0) k = Shade.BALLOONS;
        Figure f = add(k);
        float deep = world.walk.length == 0 ? 0.55f : 0.36f;
        f.y = 0.14f + (nextFly * 0.38f + random.nextFloat() * 0.2f) % 1 * deep;
        return f;
    }

    private Figure add(int kind) {
        Figure f = new Figure();
        f.kind = kind;
        f.size = Shade.size(kind);
        f.speed = Shade.speed(kind) * (0.9f + random.nextFloat() * 0.2f);
        // Manche kommen von der anderen Seite.
        if (random.nextInt(3) == 0) f.speed = -f.speed;
        f.x = f.speed > 0 ? -out(f) : 1 + out(f);
        figures.add(f);
        return f;
    }

    private float out(Figure f) {
        return f.size * scale * less() * 0.6f / Math.max(1, getWidth()) + 0.03f;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        long now = SystemClock.elapsedRealtime();
        for (Figure f : figures) {
            float u = f.size * scale * less(), x = f.x * getWidth(), y = height(f, now);
            if (!spot(f.kind, x, y, u, f.speed < 0, e.getX(), e.getY())) continue;
            f.trick = now;
            begin(f.kind, x, y, u, f.speed < 0, -1);
            return true;
        }
        Figure hit = null;
        float best = less() * 0.2f;
        for (Figure f : figures) {
            float d = (float) Math.hypot(f.x * getWidth() - e.getX(), middle(f) - e.getY());
            if (d < best) {
                best = d;
                hit = f;
            }
        }
        if (hit != null) hit.hop = SystemClock.elapsedRealtime();
        else if (figures.size() < MOST) {
            Figure f = fly();
            f.x = e.getX() / Math.max(1, getWidth());
            f.y = Math.max(0.08f, Math.min(0.7f, e.getY() / Math.max(1, getHeight())));
        }
        return true;
    }

    /** Wo eine Figur gerade steht oder schwebt. */
    private float height(Figure f, long now) {
        if (!Shade.air(f.kind)) return hill(f.x * getWidth()) + f.size * scale * less() * 0.02f;
        return f.y * getHeight() + (float) Math.sin(now / 1000.0 * 1.1 + f.speed * 300) * f.size * scale * less() * 0.18f;
    }

    private float middle(Figure f) {
        return Shade.air(f.kind) ? f.y * getHeight() : hill(f.x * getWidth()) - f.size * scale * less() * 0.35f;
    }

    @Override
    void step(float s, long now) {
        int walking = 0, flying = 0;
        for (int i = figures.size() - 1; i >= 0; i--) {
            Figure f = figures.get(i);
            f.x += f.speed * s;
            if (f.speed > 0 ? f.x > 1 + out(f) : f.x < -out(f)) figures.remove(i);
            else if (Shade.air(f.kind)) flying++;
            else walking++;
        }
        if (walking < 2 && world.walk.length > 0) walk();
        if (flying < flying()) fly();
    }

    @Override
    void actors(Canvas c, long now) {
        double t = now / 1000.0;
        for (Figure f : figures) {
            float u = f.size * scale * less(), jump = jump(f.hop, now) * 0.5f, x = f.x * getWidth();
            float y = height(f, now);
            if (f.kind == Shade.HARE) jump = Math.max(jump, (float) Math.abs(Math.sin(t * 3.2)) * 0.18f);
            player(c, f.kind, x, y - jump * u, u, f.speed < 0, t + f.size, f.trick, now);
            trick(c, f.kind, x, y - jump * u, u, f.speed < 0, f.trick, now);
        }
        heaps(c, now);
    }
}
