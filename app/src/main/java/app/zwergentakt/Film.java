package app.zwergentakt;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Einführungsvideo. Es steckt nicht in der App, sondern wird auf einen Tipp geladen und liegt danach im Zwischenspeicher. */
final class Film {
    static final String TITLE = "Einführungsvideo";
    private static final String ABOUT = "Vier Minuten, ohne Ton: die wichtigsten Stellen der App. Das Video wird einmal von GitHub geladen, etwa 4 MB. GitHub sieht dabei die IP-Adresse, Einträge werden nicht übertragen. Familie und Namen im Video sind erfunden.";
    private static final int MOST = 20_000_000;

    private Film() {}

    static boolean here(MainActivity a) {
        return !Switches.off(a, Switches.VIDEO);
    }

    /** Die Fassung für Google Play hat einen eigenen Film, denn dort fehlen Bereiche. Alle anderen Sprachen sehen den englischen. where = Tag der Version oder main. */
    static String address(String where) {
        return "https://raw.githubusercontent.com/D0J0Warden/Zwergentakt/" + where + "/video/Zwergentakt-Einfuehrung" + (Edition.medical ? "" : "-Play") + (T.lang.equals("de") ? "" : "-EN") + ".mp4";
    }

    private static File file(MainActivity a) {
        return new File(a.getCacheDir(), "einfuehrung-" + a.version() + (T.lang.equals("de") ? "" : "-en") + ".mp4");
    }

    static void ask(MainActivity a) {
        if (!here(a)) {
            a.toast(T.t("Das Video ist gerade abgeschaltet, siehe „Notschalter“."));
            return;
        }
        if (file(a).length() > 0) {
            play(a, file(a));
            return;
        }
        new Popup(a).setTitle(T.t(TITLE)).setMessage(T.t(ABOUT))
                .setPositiveButton(T.t("Laden und ansehen"), (d, w) -> load(a)).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private static void load(MainActivity a) {
        File target = file(a);
        a.toast(T.t("Das Video wird geladen."));
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            File part = new File(target.getPath() + ".part");
            try {
                // Jede Version zeigt ihr eigenes Video, auch wenn es längst eine neuere gibt. Testversionen haben auf GitHub keinen Tag und nehmen das neueste.
                if (!fetch(part, "V" + a.version()) && !fetch(part, "main")) throw new IOException();
                ok = part.renameTo(target);
            } catch (IOException e) {
                part.delete();
            }
            boolean done = ok;
            main.post(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (done) play(a, target);
                else a.toast(T.t("Das Video ließ sich nicht laden. Bitte prüfe das Internet und versuche es später noch einmal."));
            });
        }).start();
    }

    /** false = dort gibt es kein Video. */
    private static boolean fetch(File to, String where) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address(where)).openConnection();
        c.setConnectTimeout(15_000);
        c.setReadTimeout(20_000);
        try {
            if (c.getResponseCode() == 404) return false;
            if (c.getResponseCode() != 200) throw new IOException();
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(to)) {
                byte[] b = new byte[16_384];
                int all = 0;
                for (int n; (n = in.read(b)) > 0; out.write(b, 0, n)) if ((all += n) > MOST) throw new IOException();
                if (all == 0) throw new IOException();
            }
            return true;
        } finally {
            c.disconnect();
        }
    }

    /** Bildschirmfüllend. Ein Tipp hält an und macht weiter. */
    private static void play(MainActivity a, File f) {
        Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout box = Ui.column(a);
        box.setFitsSystemWindows(true);
        VideoView v = new VideoView(a);
        v.setContentDescription(T.t("Tippen hält das Video an und macht weiter"));
        FrameLayout frame = new FrameLayout(a);
        frame.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        box.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        TextView[] hold = {null};
        Runnable turn = () -> {
            if (v.isPlaying()) v.pause();
            else v.start();
            hold[0].setText(v.isPlaying() ? T.t("Pause") : T.t("Weiter"));
        };
        hold[0] = Ui.button(a, T.t("Pause"), false, x -> turn.run());
        row.addView(Ui.button(a, T.t("Zurück"), false, x -> v.seekTo(Math.max(0, v.getCurrentPosition() - 10_000))), Ui.share(a, 0));
        row.addView(hold[0], Ui.share(a, 8));
        row.addView(Ui.button(a, T.t("Schließen"), false, x -> d.dismiss()), Ui.share(a, 8));
        box.addView(row);
        v.setOnClickListener(x -> turn.run());
        v.setOnPreparedListener(m -> v.start());
        v.setOnCompletionListener(m -> hold[0].setText(T.t("Weiter")));
        v.setOnErrorListener((m, x, y) -> {
            f.delete();
            d.dismiss();
            a.toast(T.t("Das Video lässt sich auf diesem Gerät nicht abspielen."));
            return true;
        });
        d.setContentView(box);
        d.setOnDismissListener(x -> v.stopPlayback());
        d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        v.setVideoPath(f.getPath());
        d.show();
    }
}
