package app.zwergentakt;

import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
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
        show(a, java.util.Collections.singletonList(f), 0);
    }

    /** Mehrere Fotos zum Durchblättern, mit dem Finger oder den Pfeilen. */
    static void show(MainActivity a, java.util.List<File> all, int at) {
        Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar);
        if (fill(a, d, all, at)) d.show();
    }

    private static boolean fill(MainActivity a, Dialog d, java.util.List<File> all, int at) {
        File f = all.get(at);
        LinearLayout box = Ui.column(a);
        box.setBackgroundColor(0xFF000000);
        Bitmap b = Media.load(f, 1600);
        if (b == null) {
            a.toast(T.t("Das Foto konnte nicht gelesen werden."));
            return false;
        }
        ZoomView i = new ZoomView(a, b);
        i.setContentDescription(T.t("Foto"));
        box.addView(i, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        int pad = Ui.dp(a, 16);
        if (all.size() > 1) {
            i.turn = by -> at + by >= 0 && at + by < all.size() && fill(a, d, all, at + by);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)), q = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
            LinearLayout turn = Ui.row(a);
            turn.setPadding(pad, Ui.dp(a, 8), pad, 0);
            View back = Ui.icon(a, R.drawable.ic_back, "Voriges Foto", () -> i.turn.turn(-1)), next = Ui.icon(a, R.drawable.ic_next, "Nächstes Foto", () -> i.turn.turn(1));
            back.setVisibility(at > 0 ? View.VISIBLE : View.INVISIBLE);
            next.setVisibility(at < all.size() - 1 ? View.VISIBLE : View.INVISIBLE);
            TextView count = Ui.text(a, T.t("{0} von {1}", at + 1, all.size()), 15, Ui.DIM);
            count.setGravity(android.view.Gravity.CENTER);
            turn.addView(back, p);
            turn.addView(count, Ui.share(a, 0));
            turn.addView(next, q);
            box.addView(turn);
        }
        LinearLayout row = Ui.row(a);
        row.setPadding(pad, pad, pad, pad * 2);
        TextView close = Ui.button(a, T.t("Schließen"), false, v -> d.dismiss());
        row.addView(Ui.button(a, T.t("Teilen"), false, v -> share(a, f)), Ui.share(a, 0));
        row.addView(close, Ui.share(a, 8));
        box.addView(row);
        d.setContentView(box);
        return true;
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
