package app.zwergentakt;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Liest einen Bar- oder QR-Code mit der Kamera. Kein Bild verlässt das Handy oder wird gespeichert. */
public class ScanActivity extends Activity implements TextureView.SurfaceTextureListener {
    static final String CODE = "code";
    /** Mit diesem Zusatz sammelt die Seite mehrere Codes von Familie oder Organisation, siehe Frames. */
    static final String PARTS = "parts";
    private static final int GALLERY = 1;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Codes codes = new Codes();
    private TextureView preview;
    private TextView status, lamp;
    private HandlerThread thread;
    private Handler work;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private CaptureRequest.Builder request;
    private ImageReader reader;
    private Size size;
    private boolean started, opening, light, found;
    /** null = ein einzelner Code genügt. */
    private Frames frames;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (getIntent().getBooleanExtra(PARTS, false)) {
            frames = new Frames();
            codes = new Codes(true);
        }
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        FrameLayout frame = new FrameLayout(this) {
            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                // Füllt die Fläche, ohne das Bild zu verzerren.
                int w = r - l, h = b - t;
                float ratio = size == null ? 16 / 9f : size.getWidth() / (float) size.getHeight();
                int pw = Math.max(w, Math.round(h / ratio)), ph = Math.round(pw * ratio);
                preview.layout((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2);
            }
        };
        preview = new TextureView(this);
        preview.setSurfaceTextureListener(this);
        frame.addView(preview);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = Ui.text(this, frames != null ? T.t("Halte die Kamera auf den QR-Code am anderen Gerät. Wechselt er dort, halte einfach weiter drauf.") : T.t("Halte die Kamera auf den Bar- oder QR-Code."), 16, Ui.TEXT);
        status.setGravity(Gravity.CENTER);
        int pad = Ui.dp(this, 16);
        LinearLayout bottom = Ui.column(this);
        bottom.setPadding(pad, pad, pad, pad);
        bottom.addView(status, Ui.full(this, 0));
        LinearLayout row = Ui.row(this);
        lamp = Ui.button(this, T.t("Licht"), false, v -> {
            light = !light;
            Ui.select(lamp, light);
            repeat();
        });
        row.addView(lamp, Ui.share(this, 0));
        row.addView(Ui.button(this, T.t("Aus Foto"), false, v -> gallery()), Ui.share(this, 8));
        if (frames == null) row.addView(Ui.button(this, T.t("Eintippen"), false, v -> type()), Ui.share(this, 8));
        bottom.addView(row, Ui.full(this, 12));
        bottom.addView(Ui.button(this, T.t("Abbrechen"), false, v -> finish()), Ui.full(this, 8));
        root.addView(bottom);
        setContentView(root);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) open();
        else status.setText(T.t("Ohne Kamera geht es über „Aus Foto“ oder „Eintippen“."));
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        thread = new HandlerThread("Scanner");
        thread.start();
        work = new Handler(thread.getLooper());
        open();
    }

    @Override
    protected void onStop() {
        started = false;
        close();
        thread.quitSafely();
        super.onStop();
    }

    private void close() {
        if (session != null) session.close();
        if (camera != null) camera.close();
        if (reader != null) reader.close();
        session = null;
        camera = null;
        reader = null;
        opening = false;
    }

    // ---------------------------------------------------------------- Kamera

    @SuppressLint("MissingPermission")
    private void open() {
        if (!started || opening || camera != null || !preview.isAvailable()
                || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        CameraManager m = getSystemService(CameraManager.class);
        try {
            String best = null;
            for (String id : m.getCameraIdList()) {
                Integer facing = m.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
                if (best == null || facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) best = id;
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) break;
            }
            if (best == null) {
                status.setText(T.t("Keine Kamera gefunden."));
                return;
            }
            StreamConfigurationMap map = m.getCameraCharacteristics(best).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            size = size(map.getOutputSizes(ImageFormat.YUV_420_888), frames != null ? 1920 * 1080 : 1280 * 720);
            preview.requestLayout();
            opening = true;
            m.openCamera(best, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice c) {
                    opening = false;
                    if (!started || camera != null) {
                        c.close();
                        return;
                    }
                    camera = c;
                    session();
                }

                @Override
                public void onDisconnected(CameraDevice c) {
                    lost(c);
                }

                @Override
                public void onError(CameraDevice c, int error) {
                    lost(c);
                }
            }, main);
        } catch (CameraAccessException | RuntimeException e) {
            opening = false;
            status.setText(T.t("Die Kamera ist gerade nicht frei."));
        }
    }

    private void lost(CameraDevice c) {
        opening = false;
        c.close();
        if (camera == c) camera = null;
        status.setText(T.t("Die Kamera ist gerade nicht frei."));
    }

    /** Groß genug für Strichcodes, klein genug für schnelles Lesen. Volle QR-Codes bei Übergaben haben feinere Felder. */
    private static Size size(Size[] all, int want) {
        Size best = all[0];
        for (Size s : all) if (Math.abs(s.getWidth() * s.getHeight() - want) < Math.abs(best.getWidth() * best.getHeight() - want)) best = s;
        return best;
    }

    @SuppressWarnings("deprecation")
    private void session() {
        SurfaceTexture t = preview.getSurfaceTexture();
        if (t == null) return;
        t.setDefaultBufferSize(size.getWidth(), size.getHeight());
        Surface screen = new Surface(t);
        reader = ImageReader.newInstance(size.getWidth(), size.getHeight(), ImageFormat.YUV_420_888, 2);
        reader.setOnImageAvailableListener(this::look, work);
        try {
            request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            request.addTarget(screen);
            request.addTarget(reader.getSurface());
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            camera.createCaptureSession(Arrays.asList(screen, reader.getSurface()), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    if (camera == null) return;
                    session = s;
                    repeat();
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    status.setText(T.t("Die Kamera konnte nicht gestartet werden."));
                }
            }, main);
        } catch (CameraAccessException | RuntimeException e) {
            status.setText(T.t("Die Kamera konnte nicht gestartet werden."));
        }
    }

    private void repeat() {
        if (session == null) return;
        request.set(CaptureRequest.FLASH_MODE, light ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
        try {
            session.setRepeatingRequest(request.build(), null, main);
        } catch (CameraAccessException | RuntimeException e) {
            status.setText(T.t("Die Kamera ist gerade nicht frei."));
        }
    }

    /** Läuft im eigenen Thread. */
    private void look(ImageReader r) {
        byte[] y;
        int stride, w, h;
        try (Image i = r.acquireLatestImage()) {
            if (i == null) return;
            Image.Plane p = i.getPlanes()[0];
            ByteBuffer b = p.getBuffer();
            w = i.getWidth();
            h = i.getHeight();
            stride = p.getRowStride();
            // Die letzte Zeile ist manchmal kürzer als der Rest.
            y = new byte[stride * h];
            b.get(y, 0, Math.min(y.length, b.remaining()));
        } catch (IllegalStateException e) {
            // Beim Schließen verschwindet der Puffer mitten im Lesen.
            return;
        }
        String code = codes.read(y, stride, w, h);
        if (code != null) main.post(() -> done(code));
    }

    /** Sammelt einen Teil. null = es fehlt noch etwas. */
    private String collect(String code) {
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
            Handover.taken = code;
            code = "";
        }
        found = true;
        setResult(RESULT_OK, new Intent().putExtra(CODE, code));
        finish();
    }

    // ---------------------------------------------------------------- Andere Wege

    private void gallery() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), GALLERY);
        } catch (android.content.ActivityNotFoundException e) {
            status.setText(T.t("Keine App für Fotos gefunden."));
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code != GALLERY || result != RESULT_OK || data == null || data.getData() == null) return;
        String t = null;
        try {
            Bitmap b = Media.read(this, data.getData(), 1600);
            int[] p = new int[b.getWidth() * b.getHeight()];
            b.getPixels(p, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            t = new Codes().read(p, b.getWidth(), b.getHeight());
        } catch (IOException | RuntimeException ignored) {
            // Gleiche Meldung wie ohne Code.
        }
        if (t == null) status.setText(T.t("Auf diesem Foto war kein Code zu erkennen."));
        else done(t);
    }

    private void type() {
        EditText e = new EditText(this);
        e.setHint(T.t("Nummer unter dem Strichcode"));
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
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

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
        open();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) {}

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture t) {}
}
