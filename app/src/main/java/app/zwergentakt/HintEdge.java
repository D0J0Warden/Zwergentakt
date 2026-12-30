package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.Collections;

/**
 * Die Leiste am rechten Rand. In Ruhe ist nur ein schmaler farbiger Streifen mit einem kleinen Pfeil zu sehen, nach links gezogen kommen die Knöpfe heraus:
 * das Fragezeichen mit dem, was auf dieser Seite zu wissen ist (LimitsPage), und das Zahnrad mit den passenden Einstellungen (Knobs).
 * Der Pfeil darunter führt zu Updates und Neuem (NewsForm). Herausgezogen bleibt sie, bis sie jemand zurückschiebt, auf Wunsch schließt sie sich nach ein paar Sekunden.
 * Links steht dieselbe Leiste in Grün mit bis zu drei Favoriten (SideStars).
 * Festgehalten lässt sie sich nach oben und unten schieben, die Stelle merkt sich dieses Gerät. Links ändert ein langer Tipp ohne Schieben den Favoriten darunter.
 */
final class HintEdge extends View {
    /** Breite des Streifens, der zu greifenden Fläche, der Leiste und Höhe je Knopf, alles in dp. */
    private static final int STRIP = 5, GRIP = 20, WIDE = 58, HIGH = 64, STEP = 54, ENOUGH = 10;
    static final int ASK = 0, GEAR = 1, NEWS = 2;
    private static final int PLUS = 3, PICK = 10;
    private static final long STAY = 6000, HOLD = 400;

    private final MainActivity a;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** hint: Sie zeigt sich gerade nur zum Kennenlernen. timed: Beim letzten Zeichnen schloss sie sich noch von selbst. */
    private boolean hint, timed;
    private final Runnable close = () -> {
        hint = false;
        pull(0);
    };
    /** Wie weit der Knopf gerade herausgezogen ist, in Pixeln. */
    private float out, start, from;
    private boolean moved, aside;
    private int tab = -1;
    /** Die Knöpfe von oben nach unten. */
    private int[] keys = {NEWS};
    private final boolean left;
    /** Bilder und Namen der Favoriten. */
    private java.util.List<String> picks = new java.util.ArrayList<>();

    HintEdge(MainActivity a, FrameLayout over, boolean left) {
        super(a);
        this.left = left;
        this.a = a;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(a, GRIP), Ui.dp(a, HIGH), Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT));
        this.over = over;
        // Die grüne steht ab Werk ganz oben, dort verdeckt sie weder Bogen noch Knöpfe zum Eintragen.
        spot = prefs(a).getFloat(key("spot"), left ? 0 : 0.5f);
        over.addView(this, p);
        over.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot) a.handler.post(this::place);
        });
        // Für Vorlesehilfen, im Browser zählte ein Klick sonst doppelt.
        if (!SyncCorner.here()) setOnClickListener(v -> press(keys[0]));
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> free());
        free();
    }

    private final FrameLayout over;
    /** 0 = ganz oben, 1 = ganz unten. */
    private float spot;
    /** carry: Sie ist festgehalten. went: Sie wurde dabei schon verschoben. */
    private boolean carry, went;
    private float grab, down;
    private final Runnable hold = () -> {
        carry = true;
        went = false;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    };

    private void place() {
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) getLayoutParams();
        int top = Math.round(Math.max(0, over.getHeight() - p.height) * spot);
        if (p.topMargin == top) return;
        p.topMargin = top;
        requestLayout();
    }

    /** Am Rand gehört das Wischen sonst Android und heißt „Zurück“. */
    private void free() {
        if (Build.VERSION.SDK_INT >= 29) setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, getWidth(), getHeight())));
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("edge", Context.MODE_PRIVATE);
    }

    static final int OFF = 0, PULL = 1, STAY_OPEN = 2;

    private String key(String name) {
        return key(name, left);
    }

    private static String key(String name, boolean left) {
        return left ? name + "Left" : name;
    }

    /** Ob sich beide Leisten nach ein paar Sekunden von selbst schließen. */
    static boolean auto(Context c) {
        return prefs(c).getBoolean("auto", false);
    }

    static void auto(Context c, boolean on) {
        prefs(c).edit().putBoolean("auto", on).putBoolean(key("open", false), false).putBoolean(key("open", true), false).apply();
    }

    /** Offen gelassen: Dann steht sie auch auf der nächsten Seite und nach einem Neustart so da. */
    private void left(boolean open) {
        prefs(a).edit().putBoolean(key("open"), open).apply();
    }

    static int mode(Context c, boolean left) {
        return !prefs(c).getBoolean(key("on", left), true) ? OFF : prefs(c).getBoolean(key("stay", left), false) ? STAY_OPEN : PULL;
    }

    static void mode(Context c, boolean left, int mode) {
        prefs(c).edit().putBoolean(key("on", left), mode != OFF).putBoolean(key("stay", left), mode == STAY_OPEN).apply();
    }

    /** Nach jedem Zeichnen einer Seite. */
    void show(boolean here, boolean ask, boolean gear) {
        show(here, ask && gear ? new int[] {ASK, GEAR, NEWS} : ask ? new int[] {ASK, NEWS} : gear ? new int[] {GEAR, NEWS} : new int[] {NEWS}, T.t(ask ? "Gut zu wissen" : gear ? "Einstellungen zu dieser Seite" : "Updates und Neues"));
    }

    /** Dasselbe für die Leiste links. */
    void show(boolean here) {
        picks = here ? SideStars.picks(a) : picks;
        int n = picks.size();
        // Solange noch Platz ist, führt ein Plus zur Auswahl.
        int[] k = new int[Math.min(SideStars.MOST, n + 1)];
        for (int i = 0; i < k.length; i++) k[i] = i < n ? PICK + i : PLUS;
        show(here, k, n == 0 ? T.t("Favoritenleiste") : T.t(picks.get(0)));
    }

    private void show(boolean here, int[] k, String name) {
        keys = k;
        ViewGroup.LayoutParams p = getLayoutParams();
        int high = Ui.dp(a, HIGH + STEP * (keys.length - 1));
        if (p.height != high) {
            p.height = high;
            requestLayout();
        }
        place();
        setContentDescription(name);
        boolean was = getVisibility() == VISIBLE;
        setVisibility(here ? VISIBLE : GONE);
        if (!here) {
            pull(0);
            return;
        }
        if (a.spots.rim()) {
            // Der Guide erklärt sie gerade.
            a.handler.removeCallbacks(close);
            hint = timed = false;
            pull(full());
            return;
        }
        if (mode(a, left) == STAY_OPEN) {
            // Zur Seite geschoben bleibt sie nur auf dieser Seite.
            if (a.tab != tab || !was || !aside) {
                aside = false;
                a.handler.removeCallbacks(close);
                pull(full());
            }
            tab = a.tab;
            return;
        }
        // Beim ersten Mal kommt der Knopf von selbst kurz heraus, sonst fände ihn niemand.
        if (!prefs(a).getBoolean(key("both"), false)) {
            prefs(a).edit().putBoolean(key("both"), true).apply();
            hint = true;
            pull(full());
            a.handler.postDelayed(close, STAY);
        } else if (auto(a)) {
            if (!was || !timed) pull(0);
        } else if (prefs(a).getBoolean(key("open"), false)) {
            a.handler.removeCallbacks(close);
            pull(full());
        } else if (!hint) pull(0);
        timed = auto(a);
    }

    /** Wo ein Knopf in der Leiste steht: Abstand von oben und Höhe. null = gerade nicht dabei. */
    int[] part(int key) {
        for (int i = 0; i < keys.length; i++) if (keys[i] == key) return new int[] {Ui.dp(a, (HIGH - STEP) / 2 + 4 + i * STEP), Ui.dp(a, STEP - 8)};
        return null;
    }

    private void press(int key) {
        if (key == ASK) LimitsPage.show(a);
        else if (key == GEAR) a.settings.choose();
        else if (key == PLUS) SideStars.choose(a);
        else if (key >= PICK) {
            if (key - PICK < picks.size()) SideStars.open(a, picks.get(key - PICK));
        } else NewsForm.show(a);
    }

    private void open() {
        pull(full());
        a.handler.removeCallbacks(close);
        aside = false;
        hint = false;
        if (mode(a, left) == STAY_OPEN) return;
        if (auto(a)) a.handler.postDelayed(close, STAY);
        else left(true);
    }

    private float full() {
        return Ui.dp(a, WIDE - GRIP);
    }

    private void pull(float to) {
        out = Math.max(0, Math.min(full(), to));
        ViewGroup.LayoutParams p = getLayoutParams();
        int w = Ui.dp(a, GRIP) + Math.round(out);
        if (p != null && p.width != w) {
            p.width = w;
            requestLayout();
        }
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // Gemessen wird vom Rand des Bildschirms, der bleibt stehen, während die Fläche breiter wird.
        float x = left ? e.getX() : getWidth() - e.getX();
        int what = e.getActionMasked();
        float y = getTop() + e.getY();
        if (carry) {
            if (what == MotionEvent.ACTION_MOVE && !went && Math.abs(y - down) < Ui.dp(a, 10)) return true;
            if (what == MotionEvent.ACTION_MOVE) {
                went = true;
                spot = Math.max(0, Math.min(1, (y - grab) / Math.max(1, over.getHeight() - getHeight())));
                place();
            } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) {
                carry = false;
                prefs(a).edit().putFloat(key("spot"), spot).apply();
                if (from > 0) open();
                invalidate();
                if (left && !went && what == MotionEvent.ACTION_UP) {
                    int k = from >= full() ? keys[at(e)] : PLUS;
                    Runnable go = () -> SideStars.choose(a, k >= PICK ? k - PICK : -1);
                    if (SyncCorner.here()) a.handler.postDelayed(go, 90);
                    else go.run();
                }
            }
            return true;
        }
        if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) a.handler.removeCallbacks(hold);
        if (what == MotionEvent.ACTION_DOWN) {
            a.handler.removeCallbacks(close);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            start = x;
            from = out;
            moved = false;
            down = y;
            grab = e.getY();
            a.handler.postDelayed(hold, HOLD);
        } else if (what == MotionEvent.ACTION_MOVE) {
            if (Math.abs(x - start) > Ui.dp(a, 4)) moved = true;
            if (moved || Math.abs(y - down) > Ui.dp(a, 12)) a.handler.removeCallbacks(hold);
            if (moved) pull(from + x - start);
        } else if (what == MotionEvent.ACTION_UP && !moved && from >= full()) {
            int key = keys[at(e)];
            Runnable go = () -> {
                if (mode(a, left) != STAY_OPEN && auto(a)) pull(0);
                press(key);
            };
            // Der Browser schickt gleich noch einen Klick hinterher, der träfe sonst die neue Seite.
            if (SyncCorner.here()) a.handler.postDelayed(go, 90);
            else go.run();
        } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) {
            if (!moved || out - from > Ui.dp(a, ENOUGH) || from > 0 && from - out <= Ui.dp(a, ENOUGH)) open();
            else {
                aside = true;
                hint = false;
                left(false);
                pull(0);
            }
        }
        return true;
    }

    /** Der wievielte Knopf unter dem Finger liegt. */
    private int at(MotionEvent e) {
        return Math.max(0, Math.min(keys.length - 1, (int) (e.getY() * keys.length / getHeight())));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Ui.dp(a, 100) / 100f, w = getWidth(), h = getHeight(), part = out / full();
        int color = left ? Ui.SLEEP : Ui.ACCENT;
        paint.setStyle(Paint.Style.FILL);
        // Links ist alles gespiegelt, nur die Bilder nicht.
        c.save();
        if (left) {
            c.translate(w, 0);
            c.scale(-1, 1);
        }
        if (out < 1) {
            paint.setColor(carry ? color : color & 0xFFFFFF | (left ? 0xA0000000 : 0x80000000));
            // Streifen und Lasche in einem Zug, sonst schiene die Überlappung dunkler durch.
            android.graphics.Path shape = new android.graphics.Path();
            shape.addRoundRect(new android.graphics.RectF(w - STRIP * d, 4 * d, w + STRIP * d, h - 4 * d), STRIP * d, STRIP * d, android.graphics.Path.Direction.CW);
            shape.addRoundRect(new android.graphics.RectF(w - 15 * d, h / 2 - 15 * d, w + 15 * d, h / 2 + 15 * d), 12 * d, 12 * d, android.graphics.Path.Direction.CW);
            c.drawPath(shape, paint);
            // Der Pfeil zeigt, wohin man zieht. Gespiegelt zeigt er links nach rechts.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Ui.TEXT);
            c.drawLine(w - 5 * d, h / 2 - 5 * d, w - 10 * d, h / 2, paint);
            c.drawLine(w - 10 * d, h / 2, w - 5 * d, h / 2 + 5 * d, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
            c.restore();
            return;
        }
        float edge = w - (STRIP + (WIDE - 8 - STRIP) * part) * d;
        paint.setColor(color);
        c.drawRoundRect(edge, 6 * d, w + 26 * d, h - 6 * d, 26 * d, 26 * d, paint);
        // Ein dunkler Rand hebt die Leiste von Knöpfen in derselben Farbe ab.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * d);
        paint.setColor(Ui.BG);
        c.drawRoundRect(edge, 6 * d, w + 26 * d, h - 6 * d, 26 * d, 26 * d, paint);
        c.restore();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.ON_ACCENT);
        float x = left ? w - edge - 26 * d : edge + 26 * d;
        for (int i = 0; i < keys.length; i++) draw(c, keys[i], x, (HIGH / 2f + i * STEP) * d, d);
    }

    private void draw(Canvas c, int key, float x, float y, float d) {
        if (key == ASK) {
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(Ui.STRONG);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(28 * d);
            c.drawText("?", x, y + 10 * d, paint);
            return;
        }
        if (key >= PICK) {
            if (key - PICK >= picks.size()) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.BG);
            c.drawCircle(x, y, 19 * d, paint);
            // Die Farbe deckt auch die Bilder.
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(21 * d);
            paint.setColor(Ui.TEXT);
            c.drawText(SideStars.emoji(picks.get(key - PICK)), x, y + 7.5f * d, paint);
            return;
        }
        paint.setStyle(Paint.Style.STROKE);
        if (key == PLUS) {
            paint.setColor(Ui.BG);
            paint.setStrokeWidth(4 * d);
            c.drawLine(x - 10 * d, y, x + 10 * d, y, paint);
            c.drawLine(x, y - 10 * d, x, y + 10 * d, paint);
            return;
        }
        if (key == GEAR) {
            // Ein Ring und acht Zähne.
            paint.setStrokeWidth(4 * d);
            c.drawCircle(x, y, 6.5f * d, paint);
            for (int i = 0; i < 8; i++) {
                float dx = (float) Math.cos(i * Math.PI / 4) * d, dy = (float) Math.sin(i * Math.PI / 4) * d;
                c.drawLine(x + 7 * dx, y + 7 * dy, x + 11 * dx, y + 11 * dy, paint);
            }
            return;
        }
        // Ein Pfeil nach unten in eine Schale.
        paint.setStrokeWidth(3 * d);
        c.drawLine(x, y - 11 * d, x, y + 4 * d, paint);
        c.drawLine(x - 6 * d, y - 2 * d, x + d, y + 5 * d, paint);
        c.drawLine(x + 6 * d, y - 2 * d, x - d, y + 5 * d, paint);
        c.drawLine(x - 10 * d, y + 5 * d, x - 10 * d, y + 11.5f * d, paint);
        c.drawLine(x + 10 * d, y + 5 * d, x + 10 * d, y + 11.5f * d, paint);
        c.drawLine(x - 10 * d, y + 10 * d, x + 10 * d, y + 10 * d, paint);
    }
}
