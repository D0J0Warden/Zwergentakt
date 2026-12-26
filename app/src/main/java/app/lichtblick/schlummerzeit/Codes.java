package app.lichtblick.schlummerzeit;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** Liest und erzeugt Bar- und QR-Codes, ganz auf dem Handy. */
final class Codes {
    /** Beginn der Codes auf unseren eigenen Etiketten. */
    static final String OWN = "SZ-";
    private static final String LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private final MultiFormatReader reader = new MultiFormatReader();

    Codes() {
        Map<DecodeHintType, Object> h = new EnumMap<>(DecodeHintType.class);
        h.put(DecodeHintType.POSSIBLE_FORMATS, Arrays.asList(BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
                BarcodeFormat.UPC_E, BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.ITF, BarcodeFormat.DATA_MATRIX));
        h.put(DecodeHintType.TRY_HARDER, true);
        reader.setHints(h);
    }

    /** Neuer Code für ein Etikett. */
    static String create() {
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder b = new StringBuilder(OWN);
        for (int i = 0; i < 10; i++) b.append(LETTERS.charAt(r.nextInt(LETTERS.length())));
        return b.toString();
    }

    private String read(LuminanceSource s) {
        try {
            String t = reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(s))).getText().trim();
            return t.isEmpty() || t.length() > 300 ? null : t;
        } catch (NotFoundException e) {
            return null;
        } finally {
            reader.reset();
        }
    }

    /** Helligkeit eines Kamerabilds. Strichcodes werden nur entlang der Zeilen gelesen, deshalb auch gedreht versuchen. */
    String read(byte[] y, int stride, int w, int h) {
        String t = read(new PlanarYUVLuminanceSource(y, stride, h, 0, 0, w, h, false));
        if (t != null) return t;
        byte[] turned = new byte[w * h];
        for (int row = 0; row < h; row++) for (int x = 0; x < w; x++) turned[x * h + h - 1 - row] = y[row * stride + x];
        return read(new PlanarYUVLuminanceSource(turned, h, w, 0, 0, h, w, false));
    }

    /** Ein fertiges Foto. */
    String read(int[] pixels, int w, int h) {
        String t = read(new RGBLuminanceSource(w, h, pixels));
        if (t != null) return t;
        int[] turned = new int[w * h];
        for (int row = 0; row < h; row++) for (int x = 0; x < w; x++) turned[x * h + h - 1 - row] = pixels[row * w + x];
        return read(new RGBLuminanceSource(h, w, turned));
    }

    /** Die Felder eines QR-Codes ohne Rand. */
    static BitMatrix qr(String text) {
        Map<EncodeHintType, Object> h = new EnumMap<>(EncodeHintType.class);
        h.put(EncodeHintType.MARGIN, 0);
        // Etiketten im Gefrierfach leiden, deshalb viel Fehlerkorrektur.
        h.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        try {
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, h);
        } catch (WriterException e) {
            throw new IllegalStateException(e);
        }
    }
}
