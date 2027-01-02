package app.zwergentakt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;

/** Startseite der Testdatei: öffnet das Nachtlicht und ist zu sehen, wenn es aus ist. */
public class TheaterTest extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.column(this);
        int p = Ui.dp(this, 24);
        page.setPadding(p, p * 3, p, p);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setBackgroundColor(Ui.BG);
        page.addView(Ui.head(this, "Zwergentakt", 26), Ui.full(this, 0));
        page.addView(Ui.text(this, "Test 6: Schattentheater im Nachtlicht. Das Licht ist aus.", 15, Ui.DIM), Ui.full(this, 8));
        page.addView(Ui.button(this, "Nachtlicht einschalten", true, v -> light()), Ui.full(this, 24));
        setContentView(page);
        web.Js.later(this::light, 0);
    }

    private void light() {
        startActivity(new Intent(this, LightActivity.class));
    }
}
