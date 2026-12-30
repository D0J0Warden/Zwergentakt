package app.zwergentakt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Nachtansicht: schwarz mit dunklem Rot, Bildschirm auf kleinster Stufe und bis zu fünf große Felder. */
public class NightActivity extends Activity {
    private static final int RED = 0xFFB4553C, FAINT = 0xFF7A3A2A, EDGE = 0xFF4A2219;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private String message = "";
    private final Runnable tick = this::draw;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = 0.01f;
        getWindow().setAttributes(p);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        root = Ui.column(this);
        root.setBackgroundColor(Color.BLACK);
        int side = Ui.dp(this, 20);
        root.setPadding(side, side, side, side);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            int pad = Ui.dp(this, 20);
            v.setPadding(pad + in.getSystemWindowInsetLeft(), pad + in.getSystemWindowInsetTop(), pad + in.getSystemWindowInsetRight(), pad + in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(root);
    }

    @Override
    protected void onStart() {
        super.onStart();
        draw();
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(tick);
        Voice.leave();
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        Voice.answered(this, code, results);
    }

    private TextView label(String s, float size, int color) {
        TextView t = Ui.text(this, s, size, color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void big(String name, Runnable action) {
        TextView b = label(name, 30, RED);
        b.setTypeface(Ui.STRONG);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.BLACK);
        d.setCornerRadius(Ui.dp(this, 16));
        d.setStroke(Ui.dp(this, 2), EDGE);
        b.setBackground(d);
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
            draw();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        p.topMargin = Ui.dp(this, 14);
        root.addView(b, p);
    }

    private TextView small(String name, View.OnClickListener l) {
        TextView t = label(name, 16, FAINT);
        t.setMinHeight(Ui.dp(this, 52));
        t.setOnClickListener(l);
        return t;
    }

    private void draw() {
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 20_000);
        root.removeAllViews();
        Store s = new Store(this);
        long now = System.currentTimeMillis();
        TextView clock = label(Ui.clock(now), 56, RED);
        clock.setTypeface(Ui.HEAD);
        root.addView(clock, Ui.full(this, 0));
        SleepMath.Sleep last = s.last();
        String state = last == null ? "" : last.end == 0 ? T.t("Schläft seit {0}", Ui.since(last.start)) : T.t("Wach seit {0}, {1}", Ui.clock(last.end), Ui.span(now - last.end));
        String duty = DutyPage.tonight(s, java.time.ZoneId.systemDefault());
        if (!duty.isEmpty()) state += (state.isEmpty() ? "" : "\n") + duty;
        root.addView(label(message.isEmpty() ? state : message, 17, FAINT), Ui.full(this, 4));
        message = "";

        for (String field : s.night) field(s, field);

        LinearLayout row = Ui.row(this);
        row.addView(small(T.t("Felder anpassen"), v -> NightForm.show(this, this::draw)), Ui.share(this, 0));
        row.addView(small(T.t("Beenden"), v -> finish()), Ui.share(this, 0));
        root.addView(row, Ui.full(this, 10));
    }

    private void field(Store s, String field) {
        switch (field) {
            case NightForm.SLEEP:
                big(s.asleep() ? T.t("Aufgewacht") : T.t("Eingeschlafen"), () -> message = SleepWidget.toggle(this));
                break;
            case NightForm.MILK:
                Event bottle = Quick.last(s, Event.BOTTLE), nursed = Quick.last(s, Event.NURSING);
                field(s, s.nurseStart == 0 && bottle != null && (nursed == null || bottle.at > nursed.at) ? NightForm.BOTTLE : NightForm.NURSING);
                break;
            case NightForm.BOTTLE:
                Event before = Quick.lastBottle(s);
                log(s.simple ? T.t("Trinken") : before == null ? T.t("Flasche") : T.t("Flasche {0} ml", Event.number(before.value)), field);
                break;
            case NightForm.NURSING:
                nursing(s);
                break;
            case NightForm.FOOD:
                log(T.t("Essen"), field);
                break;
            case NightForm.WET:
                log(T.t("Windel nass"), field);
                break;
            case NightForm.FULL:
                log(T.t("Windel voll"), field);
                break;
            case NightForm.DIAPER:
                log(T.t("Windel"), field);
                break;
            case NightForm.VOICE:
                big(T.t("Sprachnotiz"), () -> Voice.record(this, this::draw));
                break;
            case NightForm.MUSIC:
                boolean plays = Sounds.playing != Sounds.NONE;
                big(plays ? T.t("Musik aus") : T.t("Musik"), () -> {
                    if (plays) Sounds.stop();
                    else Sounds.start(this, s.lastSound, s.timerMinutes * SleepMath.MIN);
                    // Der Dienst meldet sich erst kurz danach.
                    handler.postDelayed(this::draw, 600);
                });
                break;
            case NightForm.LIGHT:
                big(T.t("Nachtlicht"), () -> startActivity(new Intent(this, LightActivity.class)));
                break;
            default:
                break;
        }
    }

    private void log(String name, String what) {
        big(name, () -> message = SleepWidget.log(this, what));
    }

    private void nursing(Store s) {
        if (s.nurseStart != 0) {
            big(T.t("Fertig gestillt"), () -> {
                Store x = new Store(this);
                Event e = Quick.finish(x, System.currentTimeMillis());
                save(x);
                message = e == null ? T.t("Unter einer Minute, nicht eingetragen") : T.t("Stillen {0}", e.detail());
            });
        } else if (s.simple) {
            log(T.t("Stillen"), NightForm.NURSING);
        } else {
            boolean right = Quick.nextIsRight(s);
            big(right ? T.t("Stillen rechts") : T.t("Stillen links"), () -> {
                Store x = new Store(this);
                Quick.nurse(x, right, System.currentTimeMillis());
                save(x);
                message = T.t("Stilluhr läuft");
            });
        }
    }

    private void save(Store s) {
        s.save();
        ReminderReceiver.schedule(this, s);
        Sync.run(this, null);
    }
}
