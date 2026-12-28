package app.zwergentakt;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Weckerbildschirm, erscheint auch über der Bildschirmsperre. */
public class AlarmActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        draw(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        draw(i);
    }

    private void draw(Intent i) {
        LinearLayout box = Ui.column(this);
        box.setBackgroundColor(Ui.BG);
        box.setGravity(Gravity.CENTER);
        int pad = Ui.dp(this, 28);
        box.setPadding(pad, pad, pad, pad);
        TextView time = Ui.head(this, Ui.clock(System.currentTimeMillis()), 72), title = Ui.head(this, i.getStringExtra("title"), 30),
                text = Ui.text(this, i.getStringExtra("text"), 18, Ui.DIM);
        for (TextView t : new TextView[] {time, title, text}) {
            t.setGravity(Gravity.CENTER);
            box.addView(t, Ui.full(this, 8));
        }
        boolean medicine = !i.getStringExtra("medicine").isEmpty();
        if (medicine) box.addView(Ui.button(this, T.t("Gegeben und eintragen"), true, v -> answer(i, Reminders.GIVEN)), Ui.full(this, 48));
        box.addView(Ui.button(this, T.t("Aus"), !medicine, v -> answer(i, Reminders.DONE)), Ui.full(this, medicine ? 12 : 48));
        box.addView(Ui.button(this, T.t("In 10 Minuten noch einmal"), false, v -> answer(i, Reminders.LATER)), Ui.full(this, 12));
        Ui.edges(this);
        box.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(pad + in.getSystemWindowInsetLeft(), pad + in.getSystemWindowInsetTop(), pad + in.getSystemWindowInsetRight(), pad + in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(box);
    }

    private void answer(Intent i, String what) {
        Reminders.answer(this, i, what);
        finish();
    }
}
