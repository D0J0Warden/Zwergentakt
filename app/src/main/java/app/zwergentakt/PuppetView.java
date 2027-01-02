package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;

/** Selbst spielen: eine Bühne mit Vorhang. Die Figuren liegen unten in der Kiste und werden mit dem Finger geführt, an einem Stab wie beim echten Schattentheater. */
final class PuppetView extends Scenery {
    private static final int MOST = 8;
    /** Höhe der Kiste unten in Anteilen des Bildes. */
    private static final float BOX = 0.17f;

    private static final class Puppet {
        int kind;
        /** Mitte der Figur in Punkten. */
        float x, y;
        boolean left;
        long hop, trick;
    }

    private final List<Puppet> puppets = new ArrayList<>();
    private int[] cast = new int[0];
    private Puppet held;
    private float grabX, grabY, startX, startY;
    private boolean moved, spot;
    /** 0 = zu, 1 = offen. */
    private float curtain;
    private boolean open = true;
    private int wide, high;

    PuppetView(Context c) {
        super(c);
        setSystemGestureExclusionRects(java.util.Collections.emptyList());
    }

    @Override
    void scene(World world, int season) {
        super.scene(world, season);
        int[] all = world.cast();
        int n = Math.min(7, all.length);
        cast = java.util.Arrays.copyOf(all, n);
        puppets.clear();
        held = null;
        curtain = 0;
        open = true;
    }

    private float unit(Puppet p) {
        return Shade.size(p.kind) * scale * less();
    }

    @Override
    float floor() {
        return getHeight() * (1 - BOX);
    }

    /** Schnee und Blätter fallen auf der Bühne, nicht vor dem Vorhang. */
    @Override
    boolean screened() {
        return true;
    }

    /** So breit liegen die Figuren in der Kiste. Rechts daneben ist das Zahnrad. */
    private float shelf() {
        return getWidth() - Ui.dp(getContext(), 68);
    }

    private float slot(int i) {
        return shelf() * (i + 0.5f) / cast.length;
    }

    @Override
    protected void onSizeChanged(int w, int h, int a, int b) {
        // Nach dem Drehen stehen alle wieder an der gleichen Stelle der Bühne.
        if (wide > 0 && w > 0) for (Puppet p : puppets) {
            p.x = p.x / wide * w;
            p.y = p.y / high * h;
        }
        wide = w;
        high = h;
        if (android.os.Build.VERSION.SDK_INT >= 29) setSystemGestureExclusionRects(java.util.Collections.singletonList(new android.graphics.Rect(0, Math.max(0, h - Ui.dp(getContext(), 190)), w, h)));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                moved = false;
                startX = x;
                startY = y;
                held = null;
                spot = false;
                if (y > floor()) {
                    if (puppets.size() >= MOST || cast.length == 0) return true;
                    held = new Puppet();
                    held.kind = cast[Math.max(0, Math.min(cast.length - 1, (int) (x / shelf() * cast.length)))];
                    held.x = x;
                    held.y = y;
                    grabX = 0;
                    grabY = -unit(held) * 0.25f;
                    puppets.add(held);
                    return true;
                }
                float best = less() * 0.24f;
                for (Puppet p : puppets) {
                    float d = (float) Math.hypot(p.x - x, p.y - y);
                    if (d < best) {
                        best = d;
                        held = p;
                    }
                }
                for (Puppet p : puppets) if (spot(p.kind, p.x, foot(p), unit(p), p.left, x, y)) {
                    held = p;
                    spot = true;
                }
                if (held != null) {
                    grabX = held.x - x;
                    grabY = held.y - y;
                    // Wer angefasst wird, steht vorn.
                    puppets.remove(held);
                    puppets.add(held);
                } else if (y < getHeight() * 0.13f || x < getWidth() * 0.07f || x > getWidth() * 0.93f || !open) open = !open;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (held == null) return true;
                if (Math.hypot(x - startX, y - startY) > Ui.dp(getContext(), 8)) moved = true;
                if (!moved) return true;
                float to = x + grabX;
                if (Math.abs(to - held.x) > 1.5f) held.left = to < held.x;
                held.x = Math.max(0, Math.min(getWidth(), to));
                held.y = Math.max(getHeight() * 0.09f + unit(held) * 0.5f, y + grabY);
                return true;
            default:
                if (held == null) return true;
                // Zurück in die Kiste oder nur kurz angetippt.
                if (y > floor() && (moved || startY > floor())) {
                    puppets.remove(held);
                    if (!moved) enter(held.kind);
                } else if (!moved && spot) {
                    held.trick = SystemClock.elapsedRealtime();
                    begin(held.kind, held.x, foot(held), unit(held), held.left, -1);
                } else if (!moved) held.hop = SystemClock.elapsedRealtime();
                held = null;
                return true;
        }
    }

    /** Ein Tipp in die Kiste stellt die Figur von selbst auf die Bühne, für ganz kleine Finger. */
    private void enter(int kind) {
        Puppet p = new Puppet();
        p.kind = kind;
        p.x = getWidth() * (0.2f + random.nextFloat() * 0.6f);
        p.y = getHeight() * (Shade.air(kind) ? 0.3f + random.nextFloat() * 0.2f : 0.5f);
        p.hop = SystemClock.elapsedRealtime();
        puppets.add(p);
    }

    /** Mitte der Figur, wenn sie auf dem Boden steht. */
    private float stand(Puppet p) {
        return Math.min(floor(), ground(p.x)) - unit(p) * 0.38f;
    }

    private float foot(Puppet p) {
        return Shade.air(p.kind) ? p.y : p.y + unit(p) * 0.4f;
    }

    @Override
    float soil(float x) {
        return Math.min(floor(), ground(x)) + less() * 0.01f;
    }

    private float ground(float x) {
        return hill(x) - getHeight() * 0.07f;
    }

    @Override
    void step(float s, long now) {
        curtain = Math.max(0, Math.min(1, curtain + (open ? s : -s) / 2.2f));
        // Losgelassen sinken alle, die nicht fliegen, langsam auf den Boden.
        for (Puppet p : puppets) if (p != held && !Shade.air(p.kind)) {
            float to = stand(p);
            p.y = p.y < to ? Math.min(to, p.y + getHeight() * 0.35f * s) : to;
        }
    }

    @Override
    void actors(Canvas c, long now) {
        double t = now / 1000.0;
        float w = getWidth(), h = getHeight(), top = floor();
        // Bühnenboden.
        fill.setColor(INK);
        path.reset();
        path.moveTo(0, h);
        for (int i = 0; i <= 24; i++) path.lineTo(w * i / 24f, ground(w * i / 24f));
        path.lineTo(w, h);
        path.close();
        c.drawPath(path, fill);
        for (Puppet p : puppets) {
            float u = unit(p), y = p.y - jump(p.hop, now) * u * 0.5f;
            boolean air = Shade.air(p.kind);
            if (p == held) {
                fill.setColor(tone(0.7f));
                c.drawRect(p.x - less() * 0.006f, y, p.x + less() * 0.006f, top, fill);
            } else if (air) y += (float) Math.sin(t * 1.1 + p.x) * u * 0.06f;
            // Nur wer geführt wird, bewegt Beine und Räder schnell, die anderen atmen nur.
            if (!air) y += u * 0.4f;
            player(c, p.kind, p.x, y, u, p.left, air || p == held ? t : t * 0.25, p.trick, now);
            trick(c, p.kind, p.x, y, u, p.left, p.trick, now);
        }
        heaps(c, now);
        air(c, t);
        curtain(c, t);
        box(c, t);
    }

    private void curtain(Canvas c, double t) {
        float w = getWidth(), h = floor() + getHeight() * 0.02f;
        float ease = curtain * curtain * (3 - 2 * curtain), cover = w * (0.52f - 0.45f * ease);
        int folds = 6;
        // Breite Falten zuerst, schmalere darüber: So bleibt keine Lücke.
        for (int side = 0; side < 2; side++) for (int i = folds - 1; i >= 0; i--) {
            float to = cover * (i + 1) / folds, sway = (float) Math.sin(t * 0.9 + i * 0.8 + side) * w * 0.006f;
            fill.setColor(tone(i % 2 == 0 ? 0.74f : 0.86f));
            path.reset();
            path.moveTo(at(side, 0, w), 0);
            path.lineTo(at(side, to + sway * 0.3f, w), 0);
            // Offen ist der Vorhang in der Mitte gerafft.
            for (int k = 1; k <= 8; k++) {
                float y = k / 8f, pinch = 1 - 0.35f * ease * (float) Math.exp(-Math.pow((y - 0.62) * 5, 2));
                path.lineTo(at(side, (to + sway * y) * pinch, w), h * y);
            }
            path.lineTo(at(side, 0, w), h);
            path.close();
            c.drawPath(path, fill);
        }
        // Oben hängt ein Bogenrand.
        int arcs = Math.max(5, Math.round(w / less() * 6));
        float r = w / arcs / 2, drop = getHeight() * 0.045f;
        fill.setColor(tone(0.8f));
        c.drawRect(0, 0, w, drop, fill);
        for (int i = 0; i < arcs; i++) {
            fill.setColor(tone(i % 2 == 0 ? 0.8f : 0.72f));
            c.save();
            c.translate((i * 2 + 1) * r, drop);
            c.scale(r, getHeight() * (0.035f + 0.003f * (float) Math.sin(t * 0.8 + i)));
            c.drawCircle(0, 0, 1, fill);
            c.restore();
        }
    }

    private static float at(int side, float x, float w) {
        return side == 0 ? x : w - x;
    }

    private void box(Canvas c, double t) {
        float w = getWidth(), h = getHeight(), top = floor(), room = h - top;
        fill.setColor(Ui.mix(INK, light, 0.16f));
        c.drawRect(0, top, w, h, fill);
        fill.setColor(Ui.mix(INK, light, 0.3f));
        c.drawRect(0, top, w, top + Math.max(2, room * 0.03f), fill);
        float u = Math.min(shelf() / Math.max(1, cast.length) * 0.82f, room * 0.62f);
        for (int i = 0; i < cast.length; i++) {
            shade.colors(Ui.mix(INK, light, 0.72f), INK);
            float y = Shade.air(cast[i]) ? top + room * 0.48f : top + room * 0.5f + u * 0.42f, bob = (float) Math.sin(t * 0.7 + i) * room * 0.02f;
            figure(c, cast[i], slot(i) + (float) Math.sin(t / 9 + i) * 2, y + bob, u, false, t * 0.3);
        }
    }
}
