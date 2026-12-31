package app.zwergentakt;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.PersistableBundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

/** Zwei Bilder zur Einladung: was die App kann und wie man dazukommt. Namen, Code und Dateiname stehen nie auf den Bildern, nur in der Nachricht. */
final class InviteCard {
    static final int W = 1080, H = 1350;
    private static final int PAD = 80;

    private InviteCard() {}

    /** Verschickt Nachricht und Bilder zusammen. Manche Apps lassen den Text bei mehreren Bildern weg, deshalb liegt er auch in der Zwischenablage. */
    static void send(MainActivity a, String message) {
        ArrayList<Uri> all = new ArrayList<>();
        try {
            all.add(save(a, "Zwergentakt-1.jpg", about(a)));
            all.add(save(a, "Zwergentakt-2.jpg", steps(a)));
        } catch (IOException e) {
            // Ohne Platz für die Bilder geht wenigstens die Nachricht hinaus.
            a.share(message, T.t("Einladung senden"));
            return;
        }
        copy(a, message);
        Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").putExtra(Intent.EXTRA_TEXT, message).putParcelableArrayListExtra(Intent.EXTRA_STREAM, all).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ClipData c = ClipData.newRawUri("", all.get(0));
        c.addItem(new ClipData.Item(all.get(1)));
        i.setClipData(c);
        a.startActivity(Intent.createChooser(i, T.t("Einladung senden")));
    }

    private static void copy(MainActivity a, String message) {
        ClipData c = ClipData.newPlainText(T.t("Einladung senden"), message);
        // Der Code gehört nicht in die Vorschau der Zwischenablage.
        PersistableBundle hidden = new PersistableBundle();
        hidden.putBoolean("android.content.extra.IS_SENSITIVE", true);
        c.getDescription().setExtras(hidden);
        a.getSystemService(ClipboardManager.class).setPrimaryClip(c);
    }

    private static Uri save(MainActivity a, String name, Bitmap b) throws IOException {
        File f = Media.shared(a, name);
        try (OutputStream out = new FileOutputStream(f)) {
            if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw new IOException("Bild");
        }
        return Files.uri(f);
    }

    /** Erstes Bild: Name und was die App kann. */
    static Bitmap about(MainActivity a) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Ui.BG);
        icon(a, c, R.drawable.baby_awake, W / 2f, 190, 270, 0);
        line(c, "Zwergentakt", 120, Ui.TEXT, true, 0, W, 325, 170);
        line(c, T.t("Die Familienapp"), 56, Ui.ACCENT, true, 0, W, 475, 90);
        line(c, T.t("Die App von Klein bis Groß"), 46, Ui.TEXT, false, 0, W, 558, 74);
        int[] icons = {R.drawable.ic_book, R.drawable.ic_calendar, R.drawable.ic_star, R.drawable.ic_sync};
        String[] texts = {T.t("Tagebuch, Schlaf und Mahlzeiten"), T.t("Termine für die ganze Familie"), T.t("Kita, Schule und Aufgaben"), T.t("Gemeinsam auf allen Handys"), T.t("Ohne Werbung")};
        int high = 112, y = 650;
        for (int i = 0; i < texts.length; i++, y += high + 16) {
            float x = row(c, y, high);
            if (i < icons.length) icon(a, c, icons[i], x, y + high / 2f, 56, Ui.ACCENT);
            else tick(c, x, y + high / 2f);
            words(c, texts[i], 44, y, high);
        }
        return b;
    }

    /** Zweites Bild: die vier Schritte aus der Nachricht. */
    static Bitmap steps(MainActivity a) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Ui.BG);
        icon(a, c, R.drawable.baby_awake, W / 2f, 150, 180, 0);
        line(c, T.t("So bist du dabei"), 80, Ui.TEXT, true, 0, W, 255, 130);
        String[] texts = {T.t("App installieren"), T.t("App öffnen und „{0}“ antippen", T.t("Ich habe eine Einladung")), T.t("Die freigegebene Datei öffnen, zum Beispiel in Google Drive"), T.t("Den Code aus der Nachricht eingeben")};
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int high = 200, y = 425;
        for (int i = 0; i < texts.length; i++, y += high + 22) {
            float x = row(c, y, high);
            p.setColor(Ui.ACCENT);
            c.drawCircle(x, y + high / 2f, 46, p);
            line(c, String.valueOf(i + 1), 52, Ui.BG, true, x - 50, 100, y, high);
            words(c, texts[i], 46, y, high);
        }
        return b;
    }

    /** Eine Zeile als Karte. Liefert die Mitte des Zeichens am Anfang der Zeile. */
    private static float row(Canvas c, float y, float high) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Ui.SURFACE);
        c.drawRoundRect(new RectF(PAD, y, W - PAD, y + high), 40, 40, p);
        return T.rtl() ? W - PAD - 86 : PAD + 86;
    }

    private static void words(Canvas c, String s, float size, float y, float high) {
        fit(c, s, size, Ui.TEXT, false, T.rtl() ? PAD + 36 : PAD + 164, W - 2 * PAD - 200, y, high, Layout.Alignment.ALIGN_NORMAL);
    }

    private static void line(Canvas c, String s, float size, int color, boolean head, float x, int wide, float y, float high) {
        fit(c, s, size, color, head, x, wide, y, high, Layout.Alignment.ALIGN_CENTER);
    }

    /** Schreibt mittig in die Höhe und wird kleiner, bis der Text passt. */
    private static void fit(Canvas c, String s, float size, int color, boolean head, float x, int wide, float y, float high, Layout.Alignment side) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(head ? Ui.HEAD : Ui.BODY);
        p.setColor(color);
        StaticLayout l;
        do {
            p.setTextSize(size);
            l = StaticLayout.Builder.obtain(s, 0, s.length(), p, wide).setAlignment(side).build();
            size -= 3;
        } while (l.getHeight() > high && size > 24);
        c.save();
        c.translate(x, y + (high - l.getHeight()) / 2);
        l.draw(c);
        c.restore();
    }

    private static void tick(Canvas c, float x, float y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Ui.ACCENT);
        p.setStrokeWidth(8);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x - 20, y + 1, x - 6, y + 15, p);
        c.drawLine(x - 6, y + 15, x + 21, y - 14, p);
    }

    private static void icon(MainActivity a, Canvas c, int id, float x, float y, int size, int tint) {
        Drawable d = a.getDrawable(id).mutate();
        if (tint != 0) d.setTint(tint);
        d.setBounds(Math.round(x - size / 2f), Math.round(y - size / 2f), Math.round(x + size / 2f), Math.round(y + size / 2f));
        d.draw(c);
    }
}
