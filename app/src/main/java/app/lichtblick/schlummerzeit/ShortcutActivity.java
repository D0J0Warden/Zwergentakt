package app.lichtblick.schlummerzeit;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.widget.Toast;

import java.util.Arrays;

/** Führt aus, was beim langen Druck auf das App-Symbol gewählt wurde, und schließt sich sofort. */
public class ShortcutActivity extends Activity {
    private static final String WHAT = "what";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String what = getIntent().getStringExtra(WHAT);
        String message = what == null ? null : NfcActivity.act(this, new Store(this), what);
        if (message != null) Toast.makeText(getApplicationContext(), message, Toast.LENGTH_LONG).show();
        finish();
    }

    static void offer(Context c, Store s) {
        ShortcutManager m = c.getSystemService(ShortcutManager.class);
        if (m == null) return;
        Intent night = new Intent(c, NightActivity.class).setAction(Intent.ACTION_VIEW);
        m.setDynamicShortcuts(Arrays.asList(
                shortcut(c, 0, "sleep", T.t("Schlaf ein oder aus"), R.drawable.ic_day, act(c, "sleep")),
                shortcut(c, 1, "diaper", T.t("Windel eintragen"), R.drawable.ic_book, act(c, NightForm.DIAPER)),
                shortcut(c, 2, "music", T.t("Musik an oder aus"), R.drawable.ic_note, act(c, "sound:" + s.lastSound)),
                shortcut(c, 3, "night", T.t("Nachtmodus"), R.drawable.ic_star, night)));
    }

    private static Intent act(Context c, String what) {
        return new Intent(c, ShortcutActivity.class).setAction(Intent.ACTION_VIEW).putExtra(WHAT, what);
    }

    private static ShortcutInfo shortcut(Context c, int rank, String id, String name, int image, Intent i) {
        int size = Ui.dp(c, 108), edge = Ui.dp(c, 38);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        canvas.drawColor(Ui.RAISED);
        Drawable d = c.getDrawable(image).mutate();
        d.setTint(Ui.ACCENT);
        d.setBounds(edge, edge, size - edge, size - edge);
        d.draw(canvas);
        return new ShortcutInfo.Builder(c, id).setShortLabel(name).setRank(rank).setIcon(Icon.createWithAdaptiveBitmap(b)).setIntent(i).build();
    }
}
