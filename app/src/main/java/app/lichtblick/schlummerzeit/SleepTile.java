package app.lichtblick.schlummerzeit;

import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** Kachel in den Schnelleinstellungen: Einschlafen und Aufwachen ohne die App zu öffnen. */
public class SleepTile extends TileService {
    static void refresh(Context c) {
        requestListeningState(c, new ComponentName(c, SleepTile.class));
    }

    @Override
    public void onStartListening() {
        show();
    }

    @Override
    public void onClick() {
        Toast.makeText(getApplicationContext(), SleepWidget.toggle(this), Toast.LENGTH_SHORT).show();
        show();
    }

    private void show() {
        Tile t = getQsTile();
        if (t == null) return;
        Store s = new Store(this);
        SleepMath.Sleep last = s.last();
        String state = last == null ? T.t("Tippen, wenn es schläft") : last.end == 0 ? T.t("Schläft seit {0}", Ui.clock(last.start)) : T.t("Wach seit {0}", Ui.clock(last.end));
        t.setState(s.asleep() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(Build.VERSION.SDK_INT >= 29 ? T.t("Babyschlaf") : state);
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(state);
        t.updateTile();
    }
}
