package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Schattentheater vor dem Nachtlicht: dunkle Figuren ziehen langsam durchs Bild, ein Tipp lässt sie hüpfen oder schickt einen Vogel los.
 * Nichts steht still, auch Hügel und Bäume nicht. Ein Standbild über viele Stunden könnte sich auf OLED-Bildschirmen einbrennen.
 */
final class ShadowView extends View {
    private static final int HARE = 0, CAT = 1, HEDGEHOG = 2, SNAIL = 3, ELEPHANT = 4, BIRD = 5, BUTTERFLY = 6, TREE = 7;
    /** Wer nacheinander über den Hügel läuft. */
    private static final int[] WALK = {HARE, HEDGEHOG, CAT, ELEPHANT, SNAIL};
    private static final long FRAME = 33;
    /** Dunkles Braun statt Schwarz: weicher und auf jedem Licht gut zu sehen. */
    private static final int INK = 0xFF1C120D;

    private static final class Figure {
        int kind;
        /** Lage und Tempo in Bildbreiten, Größe in Anteilen der kürzeren Seite. */
        float x, y, speed, size;
        long hop;
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final List<Figure> figures = new ArrayList<>();
    private final Random random = new Random();
    private long last;
    private float ground;
    private int next;
    private boolean running;

    ShadowView(Context c) {
        super(c);
        fill.setColor(INK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i = 0; i < 3; i++) add(TREE, 0.15f + i * 0.45f);
        add(HARE, 0.2f);
        add(CAT, 0.7f);
        add(BUTTERFLY, 0.5f);
        next = 1;
    }

    /** Die Bäume stehen weiter hinten, deshalb sind sie heller als die Tiere. */
    void light(int color) {
        back = Ui.mix(color, INK, 0.42f);
        invalidate();
    }

    private int back = INK;

    void run(boolean on) {
        setVisibility(on ? VISIBLE : GONE);
        if (on == running) return;
        running = on;
        last = 0;
        if (on) invalidate();
    }

    private Figure add(int kind, float x) {
        Figure f = new Figure();
        f.kind = kind;
        f.x = x;
        f.y = kind == BIRD || kind == BUTTERFLY ? 0.12f + random.nextFloat() * 0.35f : 0;
        f.speed = kind == TREE ? 0.012f : kind == SNAIL ? 0.03f : kind == BIRD ? 0.11f : kind == BUTTERFLY ? 0.05f : kind == HARE ? 0.06f : 0.035f;
        f.size = kind == TREE ? 0.42f + random.nextFloat() * 0.16f : kind == ELEPHANT ? 0.4f : kind == BIRD ? 0.2f : kind == BUTTERFLY ? 0.16f : kind == SNAIL ? 0.17f : 0.25f;
        figures.add(f);
        return f;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        Figure hit = null;
        float best = Math.min(getWidth(), getHeight()) * 0.2f;
        for (Figure f : figures) {
            if (f.kind == TREE) continue;
            float d = (float) Math.hypot(f.x * getWidth() - e.getX(), top(f) - e.getY());
            if (d < best) {
                best = d;
                hit = f;
            }
        }
        if (hit != null) hit.hop = SystemClock.elapsedRealtime();
        else if (figures.size() < 12) {
            Figure f = add(random.nextInt(3) == 0 ? BUTTERFLY : BIRD, e.getX() / Math.max(1, getWidth()));
            f.y = Math.max(0.05f, Math.min(0.6f, e.getY() / Math.max(1, getHeight())));
        }
        return true;
    }

    private float unit(Figure f) {
        return f.size * Math.min(getWidth(), getHeight());
    }

    private float hill(float x) {
        return getHeight() * (0.8f + 0.035f * (float) Math.sin((x / Math.max(1, getWidth()) + ground) * 5.2) + 0.015f * (float) Math.sin((x / Math.max(1, getWidth()) + ground) * 11));
    }

    /** Mitte der Figur. */
    private float top(Figure f) {
        return f.kind == BIRD || f.kind == BUTTERFLY ? f.y * getHeight() : hill(f.x * getWidth()) - unit(f) * 0.3f;
    }

    private void step(long now) {
        float s = last == 0 ? 0 : Math.min(200, now - last) / 1000f;
        last = now;
        // Der Boden zieht mit den Bäumen nach links.
        ground += 0.012f * s;
        if (ground > 1e4) ground = 0;
        boolean walked = false;
        for (int i = figures.size() - 1; i >= 0; i--) {
            Figure f = figures.get(i);
            f.x += (f.kind == TREE ? -1 : 1) * f.speed * s;
            float out = unit(f) / Math.max(1, getWidth()) + 0.05f;
            if (f.kind == TREE && f.x < -out) f.x = 1 + out + random.nextFloat() * 0.2f;
            else if (f.kind != TREE && f.x > 1 + out) {
                figures.remove(i);
                walked |= f.kind != BIRD && f.kind != BUTTERFLY;
            }
        }
        int walking = 0;
        for (Figure f : figures) if (f.kind != TREE && f.kind != BIRD && f.kind != BUTTERFLY) walking++;
        // Ist eins hinaus, kommt das nächste. Eins ist damit immer zu sehen.
        if (walked && walking < 2) {
            next = (next + 1) % WALK.length;
            Figure f = add(WALK[next], 0);
            f.x = -unit(f) / Math.max(1, getWidth()) - 0.05f;
        }
        int flying = 0;
        for (Figure f : figures) if (f.kind == BIRD || f.kind == BUTTERFLY) flying++;
        if (flying == 0) {
            Figure f = add(random.nextBoolean() ? BIRD : BUTTERFLY, 0);
            f.x = -unit(f) / Math.max(1, getWidth()) - 0.05f;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!running || getWidth() == 0) return;
        long now = SystemClock.elapsedRealtime();
        step(now);
        fill.setColor(back);
        for (Figure f : figures) if (f.kind == TREE) draw(c, f, now);
        fill.setColor(INK);
        path.reset();
        path.moveTo(0, getHeight());
        int parts = 24;
        for (int i = 0; i <= parts; i++) path.lineTo(getWidth() * i / (float) parts, hill(getWidth() * i / (float) parts));
        path.lineTo(getWidth(), getHeight());
        path.close();
        c.drawPath(path, fill);
        for (Figure f : figures) if (f.kind != TREE) draw(c, f, now);
        postInvalidateDelayed(FRAME);
    }

    /** Jede Figur ist 1 breit und steht auf y = 0, der Kopf zeigt nach rechts. */
    private void draw(Canvas c, Figure f, long now) {
        float u = unit(f), jump = now - f.hop < 700 ? (float) Math.sin((now - f.hop) / 700.0 * Math.PI) * 0.5f : 0;
        boolean air = f.kind == BIRD || f.kind == BUTTERFLY;
        double t = now / 1000.0;
        float y = air ? f.y * getHeight() + (float) Math.sin(t * 1.3 + f.speed * 100) * u * 0.25f : hill(f.x * getWidth()) + u * 0.03f;
        if (f.kind == HARE) jump = Math.max(jump, (float) Math.abs(Math.sin(t * 3.2)) * 0.18f);
        c.save();
        c.translate(f.x * getWidth(), y - jump * u);
        c.scale(u, u);
        float w = (float) Math.sin(t * 5);
        if (f.kind == HARE) hare(c);
        else if (f.kind == CAT) cat(c, w);
        else if (f.kind == HEDGEHOG) hedgehog(c, w);
        else if (f.kind == SNAIL) snail(c);
        else if (f.kind == ELEPHANT) elephant(c, w);
        else if (f.kind == TREE) tree(c);
        else if (f.kind == BIRD) bird(c, (float) Math.sin(t * 9));
        else butterfly(c, (float) Math.abs(Math.sin(t * 6)));
        c.restore();
    }

    private void oval(Canvas c, float x, float y, float w, float h, float turn) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(w, h);
        c.drawCircle(0, 0, 0.5f, fill);
        c.restore();
    }

    private void limb(Canvas c, float a, float b, float x, float y, float thick) {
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

    private void corner(Canvas c, float... p) {
        path.reset();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        c.drawPath(path, fill);
    }

    private void hare(Canvas c) {
        oval(c, -0.08f, -0.26f, 0.62f, 0.4f, -8);
        oval(c, -0.22f, -0.2f, 0.34f, 0.34f, 0);
        oval(c, 0.26f, -0.46f, 0.28f, 0.23f, 12);
        oval(c, 0.14f, -0.72f, 0.1f, 0.42f, -18);
        oval(c, 0.24f, -0.74f, 0.1f, 0.42f, -4);
        oval(c, -0.42f, -0.28f, 0.14f, 0.14f, 0);
        limb(c, 0.14f, -0.18f, 0.24f, -0.02f, 0.08f);
        limb(c, -0.3f, -0.05f, -0.12f, -0.03f, 0.08f);
    }

    private void cat(Canvas c, float w) {
        oval(c, -0.04f, -0.36f, 0.62f, 0.26f, 0);
        oval(c, 0.32f, -0.54f, 0.27f, 0.23f, 0);
        corner(c, 0.21f, -0.58f, 0.22f, -0.76f, 0.33f, -0.64f);
        corner(c, 0.31f, -0.64f, 0.42f, -0.76f, 0.43f, -0.58f);
        limb(c, 0.16f, -0.32f, 0.16f + w * 0.06f, -0.03f, 0.07f);
        limb(c, 0.08f, -0.32f, 0.08f - w * 0.06f, -0.03f, 0.07f);
        limb(c, -0.22f, -0.32f, -0.22f - w * 0.06f, -0.03f, 0.07f);
        limb(c, -0.3f, -0.32f, -0.3f + w * 0.06f, -0.03f, 0.07f);
        limb(c, -0.32f, -0.4f, -0.46f, -0.56f, 0.06f);
        limb(c, -0.46f, -0.56f, -0.42f + w * 0.03f, -0.78f, 0.06f);
    }

    private void hedgehog(Canvas c, float w) {
        for (int i = 0; i <= 10; i++) {
            double a = Math.PI * (1 - i / 10.0 * 0.86);
            float dx = (float) Math.cos(a), dy = -(float) Math.sin(a);
            limb(c, -0.06f + dx * 0.26f, -0.12f + dy * 0.26f, -0.06f + dx * 0.43f, -0.12f + dy * 0.43f, 0.035f);
        }
        oval(c, -0.06f, -0.2f, 0.68f, 0.56f, 0);
        corner(c, 0.14f, -0.32f, 0.5f, -0.12f, 0.14f, -0.04f);
        oval(c, 0.49f, -0.12f, 0.07f, 0.07f, 0);
        limb(c, 0.12f, -0.06f, 0.12f + w * 0.03f, 0, 0.06f);
        limb(c, -0.2f, -0.06f, -0.2f - w * 0.03f, 0, 0.06f);
    }

    private void snail(Canvas c) {
        limb(c, -0.4f, -0.05f, 0.34f, -0.05f, 0.1f);
        limb(c, 0.34f, -0.07f, 0.4f, -0.3f, 0.1f);
        oval(c, -0.05f, -0.32f, 0.5f, 0.5f, 0);
        limb(c, 0.4f, -0.34f, 0.36f, -0.52f, 0.025f);
        limb(c, 0.41f, -0.34f, 0.49f, -0.5f, 0.025f);
        oval(c, 0.36f, -0.53f, 0.05f, 0.05f, 0);
        oval(c, 0.49f, -0.51f, 0.05f, 0.05f, 0);
    }

    private void elephant(Canvas c, float w) {
        oval(c, -0.1f, -0.48f, 0.66f, 0.48f, 0);
        oval(c, 0.26f, -0.56f, 0.34f, 0.34f, 0);
        limb(c, 0.38f, -0.5f, 0.46f, -0.24f, 0.1f);
        limb(c, 0.46f, -0.24f, 0.52f + w * 0.03f, -0.16f, 0.08f);
        limb(c, 0.1f, -0.3f, 0.1f + w * 0.04f, -0.06f, 0.13f);
        limb(c, -0.04f, -0.3f, -0.04f - w * 0.04f, -0.06f, 0.13f);
        limb(c, -0.2f, -0.3f, -0.2f + w * 0.04f, -0.06f, 0.13f);
        limb(c, -0.32f, -0.34f, -0.32f - w * 0.04f, -0.06f, 0.13f);
        limb(c, -0.42f, -0.54f, -0.5f, -0.34f + w * 0.02f, 0.03f);
    }

    private void bird(Canvas c, float w) {
        oval(c, 0, 0, 0.5f, 0.2f, -6);
        oval(c, 0.25f, -0.06f, 0.18f, 0.17f, 0);
        corner(c, 0.32f, -0.09f, 0.45f, -0.04f, 0.32f, -0.01f);
        corner(c, -0.18f, 0, -0.48f, -0.08f, -0.44f, 0.09f);
        corner(c, -0.12f, -0.02f, 0.12f, -0.02f, -0.12f, -0.46f * w);
    }

    private void butterfly(Canvas c, float open) {
        float w = 0.25f + open * 0.75f;
        c.save();
        c.rotate(18);
        oval(c, 0.21f * w, -0.14f, 0.36f * w, 0.32f, 24);
        oval(c, -0.21f * w, -0.14f, 0.36f * w, 0.32f, -24);
        oval(c, 0.16f * w, 0.15f, 0.28f * w, 0.28f, -20);
        oval(c, -0.16f * w, 0.15f, 0.28f * w, 0.28f, 20);
        oval(c, 0, 0, 0.07f, 0.44f, 0);
        limb(c, 0, -0.2f, 0.09f, -0.36f, 0.018f);
        limb(c, 0, -0.2f, -0.09f, -0.36f, 0.018f);
        c.restore();
    }

    private void tree(Canvas c) {
        limb(c, 0, 0.1f, 0, -0.5f, 0.09f);
        limb(c, 0, -0.35f, 0.16f, -0.55f, 0.04f);
        oval(c, 0, -0.78f, 0.52f, 0.5f, 0);
        oval(c, -0.2f, -0.62f, 0.38f, 0.34f, 0);
        oval(c, 0.21f, -0.64f, 0.38f, 0.36f, 0);
    }
}
