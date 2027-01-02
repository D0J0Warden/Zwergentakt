package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;

/** Die Bühne zu einer Geschichte. Wer neu ist, kommt herein, wer nicht mehr gebraucht wird, geht hinaus. */
final class TaleView extends Scenery {
    private static final class Actor {
        Tales.Cast to;
        float x, y, size;
        boolean left, leaving;
        long hop;
    }

    private final List<Actor> actors = new ArrayList<>();

    TaleView(Context c) {
        super(c);
        guests = false;
    }

    @Override
    void scene(World world, int season) {
        super.scene(world, season);
        actors.clear();
    }

    void page(Tales.Page p) {
        List<Actor> free = new ArrayList<>(actors);
        for (Tales.Cast t : p.cast) {
            Actor a = null;
            for (Actor b : free) if (!b.leaving && b.to.kind == t.kind) {
                a = b;
                break;
            }
            if (a == null) {
                a = new Actor();
                a.x = t.x < 0.5f ? -0.35f : 1.35f;
                a.y = t.y;
                a.size = t.size;
                // Busch, Mond und Bett kommen nicht gelaufen.
                if (fixed(t.kind)) {
                    a.x = t.x;
                    a.size = 0;
                }
                actors.add(a);
            } else free.remove(a);
            a.to = t;
        }
        for (Actor a : free) a.leaving = true;
        invalidate();
    }

    private static boolean fixed(int kind) {
        return kind == Shade.MOON || kind == Shade.BED || kind == Shade.BUSH || kind == Shade.STAR || kind == Shade.SNOWMAN;
    }

    @Override
    void step(float s, long now) {
        float soft = 1 - (float) Math.exp(-s * 1.5);
        for (int i = actors.size() - 1; i >= 0; i--) {
            Actor a = actors.get(i);
            boolean fixed = fixed(a.to.kind);
            float x = a.leaving && !fixed ? a.to.x < 0.5f ? -0.5f : 1.5f : a.to.x, size = a.leaving && fixed ? 0 : a.to.size;
            a.left = Math.abs(x - a.x) > 0.05f && !fixed ? x < a.x : a.to.left;
            a.x += (x - a.x) * soft;
            a.y += (a.to.y - a.y) * soft;
            a.size += (size - a.size) * soft;
            if (a.leaving && (a.size < 0.02f || a.x < -0.4f || a.x > 1.4f)) actors.remove(i);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        for (Actor a : actors) if (Math.hypot(a.x * getWidth() - e.getX(), (Shade.air(a.to.kind) ? a.y * getHeight() : hill(a.x * getWidth()) - unit(a) * 0.35f) - e.getY()) < unit(a) * 0.6f) a.hop = SystemClock.elapsedRealtime();
        return true;
    }

    private float unit(Actor a) {
        return Shade.size(a.to.kind) * a.size * (scale > 1 ? 1.25f : scale) * Math.min(less(), getHeight() * 0.95f) * 1.1f;
    }

    @Override
    void actors(Canvas c, long now) {
        double t = now / 1000.0;
        for (Actor a : actors) {
            float u = unit(a), x = a.x * getWidth() + (float) Math.sin(t / 5 + a.to.x * 9) * getWidth() * 0.008f;
            if (u < 1) continue;
            float y = Shade.air(a.to.kind) ? a.y * getHeight() + (float) Math.sin(t * 0.9 + a.to.x * 7) * u * 0.05f : hill(x) + u * 0.02f;
            boolean soft = a.to.kind == Shade.MOON || a.to.kind == Shade.STAR;
            if (soft) shade.colors(Ui.mix(light, 0xFFFFFFFF, 0.6f), light);
            else if (a.to.kind == Shade.BUSH) shade.colors(tone(0.78f), light);
            else shade.colors(INK, light);
            figure(c, a.to.kind, x, y - jump(a.hop, now) * u * 0.3f, u, a.left, t * 0.6 + a.to.x);
        }
    }
}
