package app.zwergentakt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int32Array;

import java.io.IOException;

import web.Js;

/** Liest Bar- und QR-Codes mit der Kamera des Computers, aus einem Foto oder eingetippt. */
public class ScanActivity extends Activity {
    static final String CODE = "code";
    /** Mit diesem Zusatz sammelt die Seite mehrere Codes von Familie oder Organisation, siehe Frames. */
    static final String PARTS = "parts";
    private static final int GALLERY = 1;
    private final Codes codes = new Codes();
    private JSObject camera;
    private TextView status;
    private boolean found;
    /** null = ein einzelner Code genügt. */
    private Frames frames;

    @JSFunctor
    interface Frame extends JSObject {
        /** pixels null = keine Kamera. */
        void on(Int32Array pixels, int w, int h);
    }

    @JSBody(params = {"box", "frame"}, script = "return host.camera(box, frame);")
    private static native JSObject open(JSObject box, Frame frame);

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getIntent().getBooleanExtra(PARTS, false)) frames = new Frames();
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = Ui.text(this, frames != null ? T.t("Halte die Kamera auf den QR-Code am anderen Gerät. Wechselt er dort, halte einfach weiter drauf.") : T.t("Halte die Kamera auf den Bar- oder QR-Code."), 16, Ui.TEXT);
        status.setGravity(Gravity.CENTER);
        int pad = Ui.dp(this, 16);
        LinearLayout bottom = Ui.column(this);
        bottom.setPadding(pad, pad, pad, pad);
        bottom.addView(status, Ui.full(this, 0));
        LinearLayout row = Ui.row(this);
        row.addView(Ui.button(this, T.t("Aus Foto"), false, v -> gallery()), Ui.share(this, 0));
        if (frames == null) row.addView(Ui.button(this, T.t("Eintippen"), false, v -> type()), Ui.share(this, 8));
        bottom.addView(row, Ui.full(this, 12));
        bottom.addView(Ui.button(this, T.t("Abbrechen"), false, v -> finish()), Ui.full(this, 8));
        root.addView(bottom);
        setContentView(root);
        camera = open(frame.el, (pixels, w, h) -> {
            if (pixels == null) {
                status.setText(T.t("Die Kamera konnte nicht gestartet werden."));
                return;
            }
            int[] p = new int[w * h];
            for (int i = 0; i < p.length; i++) p[i] = pixels.get(i);
            String t = codes.read(p, w, h);
            if (t != null) done(t);
        });
    }

    @Override
    protected void onDestroy() {
        Js.call(camera, "stop");
        super.onDestroy();
    }

    /** Sammelt einen Teil. null = es fehlt noch etwas. */
    private String collect(String code) {
        // Der direkte Weg im WLAN geht im Browser nicht, die anderen Codes folgen.
        if (code.startsWith(Frames.START + Pact.NEAR)) return null;
        if (!Frames.is(code)) {
            status.setText(T.t("Das ist kein Code von Zwergentakt für Kita und Schule."));
            return null;
        }
        if (!frames.add(code)) return null;
        byte[] all = frames.bytes();
        if (all != null) return Frames.pack(frames.type(), all);
        status.setText(T.t("{0} von {1} Codes gelesen. Halte weiter drauf.", frames.have(), frames.total()));
        return null;
    }

    private void done(String code) {
        if (found || isFinishing()) return;
        if (frames != null) {
            code = collect(code);
            if (code == null) return;
        }
        found = true;
        setResult(RESULT_OK, new Intent().putExtra(CODE, code));
        finish();
    }

    private void gallery() {
        startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), GALLERY);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code != GALLERY || result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri u = data.getData();
        // Das Bild lädt im Browser im Hintergrund, darauf darf nur ein eigener Thread warten.
        new Thread(() -> {
            String t = null;
            try {
                Bitmap b = Media.read(this, u, 1600);
                int[] p = new int[b.getWidth() * b.getHeight()];
                b.getPixels(p, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
                t = codes.read(p, b.getWidth(), b.getHeight());
            } catch (IOException | RuntimeException ignored) {
                // Gleiche Meldung wie ohne Code.
            }
            String text = t;
            runOnUiThread(() -> {
                if (text == null) status.setText(T.t("Auf diesem Foto war kein Code zu erkennen."));
                else done(text);
            });
        }).start();
    }

    private void type() {
        EditText e = new EditText(this);
        e.setHint(T.t("Nummer unter dem Strichcode"));
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(e);
        new Popup(this).setTitle(T.t("Code eintippen")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Weiter"), (d, w) -> {
                    String t = e.getText().toString().trim();
                    if (!t.isEmpty() && t.length() <= 300) done(t);
                }).show();
    }
}
