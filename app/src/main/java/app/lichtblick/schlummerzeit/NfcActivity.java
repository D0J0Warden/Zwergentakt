package app.lichtblick.schlummerzeit;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.nfc.FormatException;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.nfc.tech.NdefFormatable;
import android.os.Bundle;
import android.widget.Toast;

import java.io.IOException;

/**
 * Wird geöffnet, wenn das Handy einen beschriebenen Sticker berührt. Auf dem Sticker steht nur eine
 * zufällige Kennung; was sie auslöst, weiß allein dieses Handy.
 */
public class NfcActivity extends Activity {
    private static final String PREFIX = "zwergentakt://tag/";
    /** Steht auf Stickern, die bis Version 1.19 beschrieben wurden. Muss lesbar bleiben. */
    private static final String OLD_PREFIX = "schlummerzeit://tag/";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Uri u = getIntent().getData();
        String message = u == null ? null : run(this, u.toString());
        if (message != null) Toast.makeText(getApplicationContext(), message, Toast.LENGTH_LONG).show();
        finish();
    }

    private static String run(Activity a, String uri) {
        Store s = new Store(a);
        String prefix = uri.startsWith(OLD_PREFIX) ? OLD_PREFIX : PREFIX;
        String action = uri.startsWith(prefix) ? s.tags.get(uri.substring(prefix.length())) : null;
        return action == null ? T.t("Dieser Sticker ist auf diesem Handy nicht eingerichtet.") : act(a, s, action);
    }

    /** Führt eine Aktion von Sticker oder App-Symbol aus. Liefert eine kurze Meldung oder null. */
    static String act(Activity a, Store s, String action) {
        if (action.equals("sleep")) return SleepWidget.toggle(a);
        if (action.equals("bottle") || action.equals("wet") || action.equals("full") || action.equals(NightForm.DIAPER)) return SleepWidget.log(a, action);
        if (action.equals("light")) {
            a.startActivity(new Intent(a, LightActivity.class));
            return null;
        }
        long time = s.timerMinutes * SleepMath.MIN;
        SoundService.setVolume(s.volume);
        if (action.startsWith("sound:")) {
            int i = Integer.parseInt(action.substring(6));
            // Zweites Auflegen stoppt wieder.
            if (SoundService.playing == i) {
                SoundService.stop();
                return T.t("Musik gestoppt");
            }
            SoundService.start(a, i, time);
            return T.t("{0} spielt", Synth.NAMES[i]);
        }
        for (Store.Video v : s.videos) {
            if (!action.equals("item:" + v.key())) continue;
            if (v.file.isEmpty()) {
                PlayerActivity.play(a, v, s);
                return null;
            }
            if (SoundService.playing == SoundService.FILE && v.file.equals(SoundService.file)) {
                SoundService.stop();
                return T.t("Musik gestoppt");
            }
            SoundService.startFile(a, v, time);
            return T.t("{0} spielt", v.title);
        }
        return T.t("Diese Musik ist nicht mehr in deiner Liste.");
    }

    /** Beschreibt einen Sticker. Blockiert, der Sticker muss so lange anliegen. */
    static void write(Tag tag, String id, String pack) throws IOException, FormatException {
        NdefMessage m = new NdefMessage(NdefRecord.createUri(PREFIX + id), NdefRecord.createApplicationRecord(pack));
        Ndef n = Ndef.get(tag);
        if (n != null) {
            try {
                n.connect();
                if (!n.isWritable() || n.getMaxSize() < m.toByteArray().length) throw new FormatException();
                n.writeNdefMessage(m);
            } finally {
                n.close();
            }
            return;
        }
        NdefFormatable f = NdefFormatable.get(tag);
        if (f == null) throw new FormatException();
        try {
            f.connect();
            f.format(m);
        } finally {
            f.close();
        }
    }
}
