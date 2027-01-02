package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Suchspiel: „Wo ist der Igel?“ Falsch antippen schadet nicht, dann hüpft nur, wer gefunden wurde. Keine Punkte, keine Zeit. */
final class SeekView extends Scenery {
    private static final class Spot {
        int kind;
        float x, y;
        long hop, trick;
    }

    /** Leicht: drei Figuren, alle ganz zu sehen. Schwer: sechs, halb hinter Büschen. */
    private boolean hard;
    private final List<Spot> spots = new ArrayList<>();
    private Spot wanted;
    private int before = -1;
    private long found;
    private final Ui.IntCallback ask;

    /** ask bekommt die gesuchte Figur, oder ihre Nummer als -1 - kind, wenn sie gefunden ist. */
    SeekView(Context c, Ui.IntCallback ask) {
        super(c);
        this.ask = ask;
    }

    void start(boolean hard) {
        this.hard = hard;
        before = -1;
        round();
    }

    private void round() {
        List<Integer> all = new ArrayList<>();
        for (int k : world.cast()) all.add(k);
        Collections.shuffle(all, random);
        spots.clear();
        int n = Math.min(hard ? 6 : 3, all.size());
        for (int i = 0; i < n; i++) {
            Spot s = new Spot();
            s.kind = all.get(i);
            s.x = hard ? (i % 3 * 2 + 1) / 6f + (i < 3 ? 0.03f : -0.03f) : (i * 2 + 1) / 6f;
            s.y = hard && i < 3 ? 0.56f : 0.82f;
            if (!hard && Shade.air(s.kind)) s.y = 0.5f;
            spots.add(s);
        }
        // Zweimal hintereinander nach derselben Figur zu fragen wäre langweilig.
        do wanted = spots.get(random.nextInt(n)); while (wanted.kind == before);
        before = wanted.kind;
        found = 0;
        ask.set(wanted.kind);
    }

    private float unit(Spot s) {
        float most = getWidth() / 3f * (hard ? 0.72f : 0.86f);
        return Math.min(most, getHeight() * (hard ? 0.22f : 0.34f)) * (hard && s.y < 0.7f ? 0.86f : 1) * (scale > 1 ? 1.15f : scale);
    }

    private float drift(Spot s, double t) {
        return s.x * getWidth() + (float) Math.sin(t / 7 + s.y * 9) * getWidth() * 0.012f;
    }

    /** Schwer: schaut langsam mal mehr, mal weniger hervor, aber immer so weit, dass man sie erkennt. */
    private float foot(Spot s, double t, long now) {
        float u = unit(s), y = hard ? edge(s.y < 0.7f ? 0.58f : 0.84f, drift(s, t)) : s.y * getHeight();
        if (hard) {
            float out = 0.06f + 0.1f * (float) Math.sin(t * 0.7 + s.x * 20);
            if (s == wanted && found > 0) out = Math.min(0.6f, out + (now - found) / 1400f);
            y -= u * out;
            if (Shade.air(s.kind)) y -= u * 0.4f;
            // Wer so flach ist, wäre hinter dem Busch gar nicht zu sehen.
            if (s.kind == Shade.CROC || s.kind == Shade.SNAKE) y -= u * 0.24f;
        } else if (!Shade.air(s.kind)) y = hill(drift(s, t));
        else y += (float) Math.sin(t + s.x * 9) * u * 0.05f;
        return y - jump(s.hop, now) * u * 0.3f;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN || wanted == null) return true;
        long now = SystemClock.elapsedRealtime();
        Spot hit = null;
        for (Spot s : spots) if (spot(s.kind, drift(s, now / 1000.0), foot(s, now / 1000.0, now), unit(s), s.x > 0.6f, e.getX(), e.getY())) {
            s.trick = now;
            float x = drift(s, now / 1000.0);
            // Im Versteck landet es gut sichtbar vor dem Busch.
            begin(s.kind, x, foot(s, now / 1000.0, now), unit(s), s.x > 0.6f, hard ? edge(s.y < 0.7f ? 0.58f : 0.84f, x) + unit(s) * 0.1f : -1);
            hit = s;
        }
        if (found > 0) return true;
        float best = Float.MAX_VALUE;
        if (hit == null) for (Spot s : spots) {
            float u = unit(s), y = foot(s, now / 1000.0, now) - (Shade.air(s.kind) ? 0 : u * 0.35f) + (hard ? u * 0.15f : 0);
            float d = (float) Math.hypot(drift(s, now / 1000.0) - e.getX(), y - e.getY());
            if (d < u * 0.75f && d < best) {
                best = d;
                hit = s;
            }
        }
        if (hit == null) return true;
        if (hit.trick != now) hit.hop = now;
        if (hit == wanted) {
            found = now;
            ask.set(-1 - wanted.kind);
        }
        return true;
    }

    @Override
    void step(float s, long now) {
        if (found > 0 && now - found > 3200) round();
        else if (found > 0 && now - wanted.hop > 850) wanted.hop = now;
    }

    @Override
    void actors(Canvas c, long now) {
        double t = now / 1000.0;
        int cover = world == World.ALL[World.SPACE] ? Shade.CRATER : world == World.ALL[World.ICE] ? Shade.IGLOO : Shade.BUSH;
        for (int i = 0; i < spots.size(); i++) {
            Spot s = spots.get(i);
            if (hard && i == 0) terrace(c, 0.58f);
            if (hard && i == 3) terrace(c, 0.84f);
            float u = unit(s), x = drift(s, t);
            player(c, s.kind, x, foot(s, t, now), u, s.x > 0.6f, t * 0.5, s.trick, now);
            if (hard) {
                shade.colors(tone(s.y < 0.7f ? 0.66f : 0.8f), light);
                figure(c, cover, x, edge(s.y < 0.7f ? 0.58f : 0.84f, x) + u * 0.07f, u * (cover != Shade.CRATER ? 1.15f : 1.35f), i % 2 == 0, t + i);
            }
            trick(c, s.kind, x, foot(s, t, now), u, s.x > 0.6f, s.trick, now);
            if (s == wanted && found > 0) shine(c, x, foot(s, t, now) - (Shade.air(s.kind) ? 0 : u * 0.4f), u, now);
        }
        heaps(c, now);
    }

    private float edge(float at, float x) {
        return getHeight() * at + (hill(x) - getHeight() * 0.82f) * 0.5f;
    }

    private void terrace(Canvas c, float at) {
        fill.setColor(tone(at < 0.7f ? 0.4f : 0.9f));
        float w = getWidth(), h = getHeight();
        path.reset();
        path.moveTo(0, h);
        for (int i = 0; i <= 24; i++) path.lineTo(w * i / 24f, edge(at, w * i / 24f));
        path.lineTo(w, h);
        path.close();
        c.drawPath(path, fill);
    }

    /** Ein Kranz kleiner Sterne zieht langsam nach außen, ohne zu blinken. */
    private void shine(Canvas c, float x, float y, float u, long now) {
        float q = Math.min(1, (now - found) / 2600f), far = u * (0.5f + 0.35f * q);
        shade.colors(Ui.mix(light, 0xFFFFFFFF, 0.75f * (1 - q * 0.5f)), light);
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9 + q * 0.5;
            figure(c, Shade.STAR, x + (float) Math.cos(a) * far, y + (float) Math.sin(a) * far, u * 0.13f * (1 - q * 0.5f), false, 0);
        }
    }
}
