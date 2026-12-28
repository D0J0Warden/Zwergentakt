package app.zwergentakt;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Vollbild für das Kind: eine Sanduhr oder die Bildkarten, eine nach der anderen. */
public class KidActivity extends Activity {
    static final String MINUTES = "minutes", CARDS = "cards", STEPS = "steps";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private Glass glass;
    private TextView status;
    private long endsAt, total;
    private boolean rang;
    private Ringtone tone;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            long left = Math.max(0, endsAt - SystemClock.elapsedRealtime());
            glass.set(left / (float) total);
            status.setText(left == 0 ? T.t("Fertig!") : Ui.countdown(left));
            if (left > 0) handler.postDelayed(this, 200);
            else if (!rang) ring();
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = Ui.column(this);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 24);
        root.setPadding(pad, pad, pad, pad);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft() + pad, in.getSystemWindowInsetTop() + pad, in.getSystemWindowInsetRight() + pad, in.getSystemWindowInsetBottom() + pad);
            return in;
        });
        setContentView(root);
        if (getIntent().hasExtra(CARDS)) {
            card();
            return;
        }
        total = Math.max(1, getIntent().getIntExtra(MINUTES, 5)) * SleepMath.MIN;
        endsAt = state == null ? SystemClock.elapsedRealtime() + total : state.getLong("end");
        rang = state != null && state.getBoolean("rang");
        glass = new Glass(this);
        root.addView(glass, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = Ui.head(this, "", 52);
        status.setGravity(Gravity.CENTER);
        root.addView(status, Ui.full(this, 12));
        root.addView(Ui.button(this, T.t("Schließen"), false, v -> finish()), Ui.full(this, 24));
        tick.run();
    }

    /** Kurzer Benachrichtigungston, wie laut entscheidet das Handy. */
    private void ring() {
        rang = true;
        tone = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
        if (tone != null) tone.play();
        android.os.Vibrator v = getSystemService(android.os.Vibrator.class);
        if (v != null) v.vibrate(android.os.VibrationEffect.createWaveform(new long[] {0, 200, 150, 200, 150, 400}, -1));
    }

    /** Der erste offene Schritt groß, darunter der Fortschritt. */
    private void card() {
        String id = getIntent().getStringExtra(CARDS);
        String[] steps = getIntent().getStringArrayExtra(STEPS);
        List<String> done = LifePage.cardsDone(this, id);
        String next = null;
        StringBuilder dots = new StringBuilder();
        for (String s : steps) {
            if (next == null && !done.contains(s)) next = s;
            dots.append(done.contains(s) ? "⭐" : "·").append(' ');
        }
        root.removeAllViews();
        String step = next;
        String[] show = step == null ? new String[] {"🎉", T.t("Alles geschafft!")} : LifePage.split(step);
        TextView picture = Ui.text(this, show[0], 140, Ui.TEXT), name = Ui.head(this, show[1], 40), row = Ui.text(this, dots.toString().trim(), 26, Ui.DIM);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (TextView v : new TextView[] {picture, name, row}) v.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        root.addView(picture, p);
        root.addView(name);
        root.addView(row, Ui.full(this, 20));
        if (step != null) {
            TextView b = Ui.button(this, "✓  " + T.t("Geschafft"), true, v -> {
                done.add(step);
                LifePage.cardsDone(this, id, done);
                card();
            });
            b.setMinHeight(Ui.dp(this, 96));
            b.setTextSize(26);
            root.addView(b, Ui.full(this, 28));
        }
        root.addView(Ui.button(this, T.t("Schließen"), false, v -> finish()), Ui.full(this, 12));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("end", endsAt);
        out.putBoolean("rang", rang);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        if (tone != null) tone.stop();
        super.onDestroy();
    }

    /** Eine Sanduhr: Oben wird es weniger, unten mehr. */
    private static final class Glass extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float left = 1;

        Glass(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(float left) {
            this.left = left;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, h = Math.min(getHeight() * 0.92f, getWidth() * 1.5f), w = h * 0.29f, cx = getWidth() / 2f, cy = getHeight() / 2f, half = h / 2 - 14 * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.SURFACE);
            cone(c, cx, cy, w, half, -1);
            cone(c, cx, cy, w, half, 1);
            paint.setColor(Ui.ACCENT);
            // Der Kegel oben füllt sich nach der Fläche: halbe Menge steht bei 71 Prozent der Höhe.
            float top = (float) Math.sqrt(left);
            cone(c, cx, cy, w * top, half * top, -1);
            float gone = (float) Math.sqrt(left);
            path.reset();
            path.moveTo(cx - w, cy + half);
            path.lineTo(cx - w * gone, cy + half * gone);
            path.lineTo(cx + w * gone, cy + half * gone);
            path.lineTo(cx + w, cy + half);
            path.close();
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            if (left > 0) {
                paint.setStrokeWidth(4 * d);
                c.drawLine(cx, cy, cx, cy + half * Math.max(0.05f, gone), paint);
            }
            paint.setStrokeWidth(14 * d);
            paint.setColor(Ui.SLEEP);
            c.drawLine(cx - w, cy - half, cx + w, cy - half, paint);
            c.drawLine(cx - w, cy + half, cx + w, cy + half, paint);
        }

        private void cone(Canvas c, float cx, float cy, float w, float h, int way) {
            path.reset();
            path.moveTo(cx, cy);
            path.lineTo(cx - w, cy + way * h);
            path.lineTo(cx + w, cy + way * h);
            path.close();
            c.drawPath(path, paint);
        }
    }
}
