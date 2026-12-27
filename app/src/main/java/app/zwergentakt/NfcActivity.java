package app.zwergentakt;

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
        String action = uri.startsWith(PREFIX) ? s.tags.get(uri.substring(PREFIX.length())) : null;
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
        Sounds.setVolume(s.volume);
        if (action.startsWith("sound:")) {
            int i = Integer.parseInt(action.substring(6));
            // Zweites Auflegen stoppt wieder.
            if (Sounds.playing == i) {
                Sounds.stop();
                return T.t("Musik gestoppt");
            }
            show(a);
            Sounds.start(a, i, time);
            return T.t("{0} spielt", Synth.NAMES[i]);
        }
        for (Store.Video v : s.videos) {
            if (!action.equals("item:" + v.key())) continue;
            if (v.file.isEmpty()) {
                PlayerActivity.play(a, v, s);
                return null;
            }
            if (Sounds.playing == Sounds.FILE && v.file.equals(Sounds.file)) {
                Sounds.stop();
                return T.t("Musik gestoppt");
            }
            show(a);
            Sounds.startFile(a, v, time);
            return T.t("{0} spielt", v.title);
        }
        return T.t("Diese Musik ist nicht mehr in deiner Liste.");
    }

    /** Eigene Musik spielt nur bei offener App. Ist keine ihrer Seiten zu sehen, öffnet sich die Musik. */
    private static void show(Activity a) {
        if (App.shown > 0) return;
        a.startActivity(new Intent(a, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open", MainActivity.MUSIC_PAGE));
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
