package app.zwergentakt;

import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Ein Foto in einem Dialog: aufnehmen, ansehen, entfernen. Gespeichert wird erst mit dem Eintrag. */
final class PhotoField {
    final LinearLayout view;
    private final MainActivity a;
    private File shown, fresh;
    private boolean changed;

    PhotoField(MainActivity a, Item old) {
        this.a = a;
        view = Ui.column(a);
        File f = old == null ? null : Media.photo(a, a.store.id, old);
        shown = f != null && Media.has(f) ? f : null;
        draw();
    }

    private void draw() {
        view.removeAllViews();
        if (shown == null) {
            view.addView(Ui.button(a, T.t("Foto hinzufügen"), false, v -> pick()), Ui.full(a, 0));
            return;
        }
        File f = shown;
        view.addView(image(a, f, 150, () -> show(a, f)));
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Neues Foto"), false, v -> pick()), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Foto entfernen"), false, v -> set(null)), Ui.share(a, 8));
        view.addView(row, Ui.full(a, 6));
    }

    private void pick() {
        a.photo(this::set);
    }

    private void set(File f) {
        fresh = f;
        shown = f;
        changed = true;
        draw();
    }

    /** Nach dem Speichern aufrufen, dann hat der Eintrag seine Kennung. */
    void save(Item i) {
        if (!changed) return;
        File target = Media.photo(a, a.store.id, i);
        if (fresh == null) target.delete();
        else if (!Media.keep(fresh, target)) a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
    }

    static ImageView image(MainActivity a, File f, int height, Runnable tap) {
        ImageView i = new ImageView(a);
        Bitmap b = Media.load(f, Ui.dp(a, height));
        i.setImageBitmap(b);
        i.setScaleType(ImageView.ScaleType.CENTER_CROP);
        i.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        i.setClipToOutline(true);
        i.setContentDescription(T.t("Foto ansehen"));
        i.setOnClickListener(v -> tap.run());
        i.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, height)));
        return i;
    }

    static void show(MainActivity a, File f) {
        Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar);
        LinearLayout box = Ui.column(a);
        box.setBackgroundColor(0xFF000000);
        Bitmap b = Media.load(f, 1600);
        if (b == null) {
            a.toast(T.t("Das Foto konnte nicht gelesen werden."));
            return;
        }
        ZoomView i = new ZoomView(a, b);
        i.setContentDescription(T.t("Foto"));
        box.addView(i, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout row = Ui.row(a);
        int pad = Ui.dp(a, 16);
        row.setPadding(pad, pad, pad, pad * 2);
        TextView close = Ui.button(a, T.t("Schließen"), false, v -> d.dismiss());
        row.addView(Ui.button(a, T.t("Teilen"), false, v -> share(a, f)), Ui.share(a, 0));
        row.addView(close, Ui.share(a, 8));
        box.addView(row);
        d.setContentView(box);
        d.show();
    }

    private static void share(MainActivity a, File f) {
        File copy = Media.shared(a, "Foto.jpg");
        try (InputStream in = new FileInputStream(f); OutputStream out = new FileOutputStream(copy)) {
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        } catch (IOException e) {
            a.toast(T.t("Das Foto konnte nicht gelesen werden."));
            return;
        }
        Uri u = Files.uri(copy);
        Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", u));
        a.startActivity(Intent.createChooser(i, T.t("Foto teilen")));
    }
}
