package app.zwergentakt;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.time.LocalDate;

/** Ein erstes Mal als Bild zum Verschicken: Foto oder Babygesicht, dazu Text, Name, Alter und Datum. */
final class MilestoneCard {
    private static final int W = 1080, H = 1350, PAD = 70, PICTURE = 860;

    private MilestoneCard() {}

    static void share(MainActivity a, String title, long at, File photo) {
        LocalDate day = Instant.ofEpochMilli(at).atZone(a.zone).toLocalDate(), birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        String below = a.store.name;
        if (a.store.hasBirthDay && !birth.isAfter(day)) below += (below.isEmpty() ? "" : ", ") + MainActivity.ageSince(birth, day);
        below += (below.isEmpty() ? "" : "\n") + day.format(T.date("d. MMMM yyyy"));
        File f = Media.shared(a, "karte.jpg");
        Bitmap b = draw(a, title, below, Media.has(photo) ? Media.load(photo, W) : null);
        try (OutputStream out = new FileOutputStream(f)) {
            if (!b.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException("Bild");
        } catch (IOException e) {
            a.toast(T.t("Die Karte ließ sich nicht speichern. Vielleicht ist der Speicher voll."));
            return;
        }
        Uri u = Files.uri(f);
        Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", u));
        a.startActivity(Intent.createChooser(i, T.t("Karte teilen")));
    }

    private static Bitmap draw(MainActivity a, String title, String below, Bitmap photo) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Ui.BG);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF box = new RectF(PAD, PAD, W - PAD, PICTURE);
        p.setColor(Ui.SURFACE);
        c.drawRoundRect(box, 60, 60, p);
        if (photo != null) {
            // Ausschnitt aus der Mitte, damit das Foto den Rahmen füllt.
            float scale = Math.max(box.width() / photo.getWidth(), box.height() / photo.getHeight());
            int w = Math.round(box.width() / scale), h = Math.round(box.height() / scale), x = (photo.getWidth() - w) / 2, y = (photo.getHeight() - h) / 2;
            Path round = new Path();
            round.addRoundRect(box, 60, 60, Path.Direction.CW);
            c.save();
            c.clipPath(round);
            c.drawBitmap(photo, new Rect(x, y, x + w, y + h), box, p);
            c.restore();
        } else {
            Drawable d = a.getDrawable(R.drawable.baby_awake);
            int size = 460;
            d.setBounds((W - size) / 2, (int) box.centerY() - size / 2, (W + size) / 2, (int) box.centerY() + size / 2);
            d.draw(c);
            int[] colors = {Ui.ACCENT, Ui.SLEEP, 0xFFFFD166, 0xFF5AA9FF};
            for (int i = 0; i < 26; i++) {
                // Konfetti an festen Stellen, damit dieselbe Karte immer gleich aussieht.
                p.setColor(colors[i % colors.length]);
                float x = box.left + 50 + (i * 367) % (int) (box.width() - 100), y = box.top + 45 + (i * 211) % (int) (box.height() - 90);
                if (Math.hypot(x - W / 2f, y - box.centerY()) > size * 0.6) c.drawCircle(x, y, 9 + i % 4 * 3, p);
            }
        }
        float size = 76;
        StaticLayout head;
        // Lange Texte werden kleiner, zur Not gekürzt.
        do {
            head = text(title, size, Ui.TEXT, true);
            size -= 6;
        } while (head.getHeight() > 230 && size > 34);
        StaticLayout foot = text(below, 42, Ui.DIM, false);
        float top = PICTURE + 40, room = H - 40 - top - foot.getHeight();
        c.save();
        c.translate(PAD, top + Math.max(0, (room - head.getHeight()) / 2));
        c.clipRect(0, 0, W, room);
        head.draw(c);
        c.restore();
        c.save();
        c.translate(PAD, H - 40 - foot.getHeight());
        foot.draw(c);
        c.restore();
        return b;
    }

    private static StaticLayout text(String s, float size, int color, boolean head) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(head ? Ui.HEAD : Ui.BODY);
        p.setTextSize(size);
        p.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, W - 2 * PAD).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(5).setEllipsize(android.text.TextUtils.TruncateAt.END).build();
    }
}
