package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Schatten mit der Hand: oben, wie die Hände liegen, darunter der Schatten an der Wand. Beides ist dieselbe Zeichnung und bewegt sich gleich. */
final class HandView extends View {
    static final String[] NAMES = {"Hund", "Hase", "Vogel", "Krokodil", "Schnecke"};
    static final String[] HOW = {
            "Halte die Hand flach wie zum Händeschütteln, die Finger zeigen zur Seite. Der Daumen steht nach oben, das ist das Ohr. Klappt der kleine Finger nach unten und wieder hoch, bellt der Hund.",
            "Mach eine lockere Faust und streck Zeigefinger und Mittelfinger nach oben, das sind die Ohren. Der Daumen hält die anderen Finger fest. Knick die Ohren abwechselnd ein.",
            "Dreh beide Handflächen zu dir und hak die Daumen ineinander, sie sind der Kopf. Die Finger sind die Flügel. Bewegst du sie langsam vor und zurück, fliegt der Vogel.",
            "Die Finger liegen gestreckt aneinander, der Daumen gestreckt darunter. Geht der Daumen auf und zu, schnappt das Krokodil. Ein gekrümmter Zeigefinger wird zum Auge.",
            "Leg eine Hand flach hin, sie ist der Körper. Zwei Finger davon stehen leicht nach oben, das sind die Fühler. Die andere Hand sitzt als Faust darauf, das ist das Haus."};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int pose, skin, edge, light = 0xFFFFC98A;
    private boolean running;
    private Canvas c;
    /** Im ersten Durchgang der Rand, im zweiten die Fläche. Der Schatten hat nur eine Fläche. */
    private float more;

    HandView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void pose(int i) {
        pose = i;
        invalidate();
    }

    void light(int color) {
        light = color;
        invalidate();
    }

    void run(boolean on) {
        if (on && !running) invalidate();
        running = on;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        float w = getWidth(), h = getHeight();
        if (w == 0) return;
        double t = SystemClock.elapsedRealtime() / 1000.0;
        boolean side = w > h;
        float pw = side ? w / 2 : w, ph = side ? h : h / 2, u = Math.min(pw, ph) * 0.92f;
        fill.setColor(light);
        float gap = Ui.dp(getContext(), 4);
        if (side) c.drawRoundRect(pw + gap, 0, w, h, gap * 4, gap * 4, fill);
        else c.drawRoundRect(0, ph + gap, w, h, gap * 4, gap * 4, fill);
        for (int k = 0; k < 2; k++) {
            skin = k == 0 ? 0xFFE8B48C : Scenery.INK;
            edge = k == 0 ? 0xFF7A4B34 : Scenery.INK;
            c.save();
            // Die Arme enden am Rand ihres Feldes.
            if (side) c.clipRect(k * pw, 0, (k + 1) * pw, h);
            else c.clipRect(0, k * (ph + gap), w, k == 0 ? ph - gap : h);
            c.translate(k == 1 && side ? pw * 1.5f : pw / 2, k == 1 && !side ? ph * 1.5f : ph / 2);
            c.scale(u, u);
            hands(t);
            c.restore();
        }
        if (running) postInvalidateDelayed(33);
    }

    private void hands(double t) {
        float w = 0.5f - 0.5f * (float) Math.cos(t * 2);
        switch (pose) {
            case 0: {
                arm(-0.75f, 0.14f, -0.2f, 0.06f, 0.2f);
                finger(0.085f, -0.05f, 0.13f, 0.12f, 0.15f + w * 0.05f, 0.3f, 0.16f + w * 0.14f);
                palm(-0.1f, 0.04f, 0.4f, 0.34f, 0);
                finger(0.1f, 0, 0.06f, 0.22f, 0.05f, 0.42f, 0.04f);
                finger(0.1f, 0, -0.03f, 0.24f, -0.04f, 0.46f, -0.04f);
                finger(0.1f, 0, -0.1f, 0.22f, -0.12f, 0.4f, -0.1f);
                finger(0.11f, -0.18f, -0.04f, -0.12f, -0.2f, -0.02f, -0.36f);
                break;
            }
            case 1: {
                arm(-0.06f, 0.75f, -0.02f, 0.26f, 0.2f);
                float a = 0.05f * (float) Math.sin(t * 2), b = Math.max(0, (float) Math.sin(t)) * 0.14f;
                finger(0.1f, -0.06f, 0.02f, -0.12f + a, -0.2f, -0.17f + a, -0.42f);
                finger(0.1f, 0.05f, 0.02f, 0.08f - a, -0.2f, 0.14f + b, -0.42f + b * 1.2f);
                palm(-0.01f, 0.15f, 0.34f, 0.36f, 0);
                finger(0.1f, 0.12f, 0.03f, 0.19f, 0.1f, 0.13f, 0.17f);
                finger(0.09f, 0.12f, 0.14f, 0.18f, 0.2f, 0.11f, 0.25f);
                finger(0.1f, -0.13f, 0.18f, 0, 0.11f, 0.11f, 0.09f);
                break;
            }
            case 2: {
                // Die Flügel klappen: Aus der Sicht der Lampe werden sie schmaler und breiter.
                float f = 0.72f + 0.28f * w;
                for (int s = -1; s <= 1; s += 2) {
                    arm(s * 0.2f, 0.72f, s * 0.13f, 0.24f, 0.17f);
                    for (int i = 0; i < 4; i++) {
                        double a = Math.toRadians(8 + i * 21);
                        float dx = (float) Math.cos(a) * s * f, dy = -(float) Math.sin(a), far = i == 0 ? 0.36f : i == 3 ? 0.4f : 0.43f;
                        finger(0.09f, s * 0.14f + dx * 0.05f, 0.12f + dy * 0.05f, s * 0.15f + dx * far * 0.6f, 0.12f + dy * far * 0.6f, s * 0.15f + dx * far, 0.12f + dy * far + 0.02f);
                    }
                    palm(s * 0.14f, 0.15f, 0.24f, 0.3f, s * 12);
                }
                finger(0.09f, -0.11f, 0.12f, -0.03f, 0, 0.05f, -0.1f);
                finger(0.09f, 0.11f, 0.12f, 0.03f, 0, -0.05f, -0.1f);
                break;
            }
            case 3: {
                arm(-0.75f, 0.1f, -0.22f, 0.02f, 0.2f);
                finger(0.11f, -0.16f, 0.1f, 0.06f, 0.12f + w * 0.08f, 0.3f, 0.06f + w * 0.2f);
                palm(-0.14f, 0, 0.36f, 0.32f, 0);
                finger(0.1f, -0.04f, 0.04f, 0.2f, 0 - w * 0.03f, 0.44f, 0.01f - w * 0.06f);
                finger(0.1f, -0.04f, -0.03f, 0.2f, -0.06f - w * 0.03f, 0.46f, -0.05f - w * 0.06f);
                finger(0.1f, -0.06f, -0.08f, 0.03f, -0.22f, 0.13f, -0.1f - w * 0.02f);
                break;
            }
            default: {
                arm(-0.78f, 0.26f, -0.3f, 0.22f, 0.17f);
                finger(0.085f, 0.18f, 0.2f, 0.3f, 0.1f, 0.36f + w * 0.03f, -0.1f);
                finger(0.085f, 0.2f, 0.2f, 0.37f, 0.12f, 0.48f + w * 0.03f, -0.04f);
                palm(-0.02f, 0.22f, 0.62f, 0.18f, 0);
                finger(0.09f, 0.1f, 0.25f, 0.26f, 0.25f, 0.4f, 0.24f);
                arm(-0.6f, -0.35f, -0.2f, -0.06f, 0.17f);
                palm(-0.08f, 0, 0.36f, 0.34f, 0);
                for (int i = 0; i < 4; i++) finger(0.09f, 0.0f, -0.1f + i * 0.065f, 0.1f, -0.11f + i * 0.07f, 0.06f, -0.09f + i * 0.072f);
                break;
            }
        }
    }

    private void arm(float a, float b, float x, float y, float thick) {
        for (int k = 0; k < 2; k++) {
            more = k == 0 ? 0.014f : 0;
            fill.setColor(k == 0 ? edge : skin);
            limb(a, b, x, y, thick + more);
        }
    }

    private void palm(float x, float y, float w, float h, float turn) {
        for (int k = 0; k < 2; k++) {
            more = k == 0 ? 0.014f : 0;
            fill.setColor(k == 0 ? edge : skin);
            c.save();
            c.translate(x, y);
            c.rotate(turn);
            float r = Math.min(w, h) * 0.42f;
            c.drawRoundRect(-w / 2 - more / 2, -h / 2 - more / 2, w / 2 + more / 2, h / 2 + more / 2, r, r, fill);
            c.restore();
        }
    }

    /** Zwei Glieder, zur Spitze hin etwas schmaler. */
    private void finger(float thick, float a, float b, float m, float n, float x, float y) {
        for (int k = 0; k < 2; k++) {
            more = k == 0 ? 0.014f : 0;
            fill.setColor(k == 0 ? edge : skin);
            limb(a, b, m, n, thick + more);
            limb(m, n, x, y, thick * 0.92f + more);
        }
    }

    private void limb(float a, float b, float x, float y, float thick) {
        float r = thick / 2, far = (float) Math.hypot(x - a, y - b);
        c.save();
        c.translate(a, b);
        c.rotate((float) Math.toDegrees(Math.atan2(y - b, x - a)));
        c.drawRect(0, -r, far, r, fill);
        c.drawCircle(0, 0, r, fill);
        c.drawCircle(far, 0, r, fill);
        c.restore();
    }
}
