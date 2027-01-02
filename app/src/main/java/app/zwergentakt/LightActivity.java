package app.zwergentakt;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Nachtlicht: der Bildschirm leuchtet in ruhiger Farbe, dazu auf Wunsch die LED und ein Schattentheater. Zu sehen ist nur das Licht, die Bedienung klappt das Zahnrad unten rechts auf. */
public class LightActivity extends Activity {
    private static final int[] COLORS = {0xFFFF3B1F, 0xFFFF8A3C, 0xFFFFC98A, 0xFFFFFFFF, 0xFF6FCF7C, 0xFF6C8CFF};
    private static final String[] NAMES = {"Rot", "Orange", "Warmweiß", "Weiß", "Grün", "Blau"};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private FrameLayout root;
    private View panel;
    /** Liegt bei offener Bedienung über dem Schattentheater, damit ein Tipp daneben sie nur schließt. */
    private View cover;
    private FrameLayout timerBox;
    private LinearLayout colors;
    private TextView status, led;
    private int color, bright, power, minutes;
    private long endsAt;
    private ImageView gear;
    private Theater theater;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            if (endsAt > 0) {
                long left = endsAt - SystemClock.elapsedRealtime();
                if (left <= 0) {
                    finish();
                    return;
                }
                status.setText(T.t("Geht in {0} aus", Ui.countdown(left)));
            }
            drift();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("light", MODE_PRIVATE);
        color = Math.max(0, Math.min(COLORS.length - 1, prefs.getInt("color", 0)));
        bright = prefs.getInt("bright", 15);
        power = prefs.getInt("power", 10);
        minutes = prefs.getInt("minutes", 15);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new FrameLayout(this);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        FrameLayout stage = new FrameLayout(this);
        root.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cover = new View(this);
        cover.setOnClickListener(v -> open(false));
        root.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Neben das Zahnrad getippt, geht nur etwas zu, nie etwas auf: Kleine Finger sollen nichts verstellen.
        root.setOnClickListener(v -> open(false));

        LinearLayout box = Ui.column(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad, pad, pad);
        GradientDrawable back = new GradientDrawable();
        back.setColor(Ui.BG);
        back.setCornerRadius(Ui.dp(this, 28));
        box.setBackground(back);
        box.setClickable(true);
        status = Ui.text(this, "", 16, Ui.ACCENT);
        status.setGravity(Gravity.CENTER);
        box.addView(status, Ui.full(this, 0));
        colors = Ui.row(this);
        box.addView(colors, Ui.full(this, 14));
        box.addView(Ui.text(this, T.t("Helligkeit"), 15, Ui.TEXT), Ui.full(this, 14));
        box.addView(slider(bright, T.t("Helligkeit"), p -> {
            bright = p;
            apply();
        }), Ui.full(this, 0));
        LinearLayout options = Ui.column(this);
        box.addView(options, Ui.full(this, 8));
        box.addView(Ui.text(this, T.t("Timer in Minuten"), 15, Ui.TEXT), Ui.full(this, 8));
        timerBox = new FrameLayout(this);
        box.addView(timerBox, Ui.full(this, 8));
        String camera = Torch.findCamera(this);
        if (camera != null) {
            led = Ui.button(this, "", false, v -> {
                if (Torch.on) Torch.turnOff();
                else Torch.turnOn(this, power, minutes * SleepMath.MIN);
            });
            box.addView(led, Ui.full(this, 14));
            if (Torch.maxLevel(this, camera) > 1) {
                box.addView(slider(power, T.t("Helligkeit der LED"), p -> {
                    power = Math.max(1, p);
                    Torch.setPercent(power);
                }), Ui.full(this, 4));
            }
            box.addView(Ui.text(this, T.t("Leuchte mit der LED nie in die Augen deines Babys."), 13, Ui.DIM), Ui.full(this, 4));
            box.addView(Ui.text(this, T.t("Ist das Handy gesperrt oder die App geschlossen, kann Android die LED vorzeitig ausschalten."), 13, Ui.DIM), Ui.full(this, 4));
        }
        box.addView(Ui.button(this, T.t("Licht aus"), true, v -> {
            Torch.turnOff();
            finish();
        }), Ui.full(this, 14));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        panel = scroll;
        int m = Ui.dp(this, 12);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        // Unter der Bedienung bleibt das Zahnrad frei.
        p.setMargins(m, m, m, m + Ui.dp(this, SIZE + 12));
        root.addView(scroll, p);
        gear = Ui.icon(this, R.drawable.ic_cog, "Einstellungen", () -> open(panel.getVisibility() != View.VISIBLE));
        FrameLayout.LayoutParams g = new FrameLayout.LayoutParams(Ui.dp(this, SIZE), Ui.dp(this, SIZE), Gravity.BOTTOM | Gravity.RIGHT);
        g.setMargins(m, m, m, m);
        root.addView(gear, g);
        setContentView(root);
        theater = new Theater(this, stage, options, COLORS[color], () -> open(false));
        apply();
        open(false);
        setTimer(minutes);
    }

    private static final int SIZE = 52;

    private void open(boolean on) {
        panel.setVisibility(on ? View.VISIBLE : View.GONE);
        cover.setVisibility(on ? View.VISIBLE : View.GONE);
        gear.setImageResource(on ? R.drawable.ic_check : R.drawable.ic_cog);
        gear.setContentDescription(T.t(on ? "Schließen" : "Einstellungen"));
        gear.setImageTintList(android.content.res.ColorStateList.valueOf(on ? Ui.TEXT : 0xFFFFFFFF));
        gear.setBackground(Ui.box(this, on ? Ui.RAISED : 0x55000000, SIZE / 2));
        gear.setAlpha(on ? 1 : 0.6f);
    }

    /** Das Zahnrad wandert jede Minute ein wenig, damit auch nach Stunden nichts auf dem Bildschirm zurückbleibt. */
    private void drift() {
        int step = (int) (SystemClock.elapsedRealtime() / SleepMath.MIN % 6);
        gear.setTranslationX(panel.getVisibility() == View.VISIBLE ? 0 : -Ui.dp(this, 4 * (step < 4 ? step : 6 - step)));
    }

    private SeekBar slider(int value, String name, Ui.IntCallback set) {
        SeekBar b = new SeekBar(this);
        b.setMax(100);
        b.setProgress(value);
        b.setContentDescription(T.t(name));
        b.setMinimumHeight(Ui.dp(this, 48));
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (user) set.set(p);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                save();
            }
        });
        return b;
    }

    private void apply() {
        root.setBackgroundColor(COLORS[color]);
        theater.light(COLORS[color]);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = Math.max(0.01f, bright / 100f);
        getWindow().setAttributes(p);
        getWindow().setStatusBarColor(COLORS[color]);
        getWindow().setNavigationBarColor(COLORS[color]);
        colors.removeAllViews();
        for (int i = 0; i < COLORS.length; i++) {
            int index = i;
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(COLORS[i]);
            g.setStroke(Ui.dp(this, 4), i == color ? Ui.TEXT : Ui.BG);
            dot.setBackground(g);
            dot.setContentDescription(T.t(NAMES[i]));
            dot.setSelected(i == color);
            dot.setOnClickListener(v -> {
                color = index;
                apply();
                save();
            });
            FrameLayout cell = new FrameLayout(this);
            cell.addView(dot, new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48), Gravity.CENTER));
            colors.addView(cell, Ui.share(this, 0));
        }
    }

    private void setTimer(int m) {
        minutes = m;
        endsAt = m > 0 ? SystemClock.elapsedRealtime() + m * SleepMath.MIN : 0;
        if (m == 0) status.setText(T.t("Das Licht bleibt an, bis du es ausschaltest"));
        if (Torch.on) Torch.setDuration(m * SleepMath.MIN);
        theater.timer(left());
        timerBox.removeAllViews();
        timerBox.addView(Ui.timerRow(this, m, x -> {
            setTimer(x);
            save();
        }));
        tick.run();
    }

    /** So lange bleibt das Licht noch an, 0 = ohne Ende. */
    long left() {
        return endsAt > 0 ? Math.max(1, endsAt - SystemClock.elapsedRealtime()) : 0;
    }

    private void save() {
        prefs.edit().putInt("color", color).putInt("bright", bright).putInt("power", power).putInt("minutes", minutes).apply();
    }

    private void showLed() {
        if (led == null) return;
        led.setText(Torch.on ? T.t("LED ausschalten") : T.t("LED einschalten"));
        Ui.select(led, Torch.on);
    }

    @Override
    protected void onStart() {
        super.onStart();
        theater.run(true);
        Torch.listener = this::showLed;
        showLed();
    }

    @Override
    protected void onStop() {
        theater.run(false);
        Torch.listener = null;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        theater.end();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
