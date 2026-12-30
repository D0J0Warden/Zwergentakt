package app.zwergentakt;

import com.google.zxing.DecodeHintType;
import com.google.zxing.ReaderException;
import com.google.zxing.ResultPoint;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.GridSampler;
import com.google.zxing.common.PerspectiveTransform;
import com.google.zxing.multi.qrcode.detector.MultiFinderPatternFinder;
import com.google.zxing.qrcode.decoder.Decoder;
import com.google.zxing.qrcode.decoder.Version;
import com.google.zxing.qrcode.detector.Detector;
import com.google.zxing.qrcode.detector.FinderPattern;
import com.google.zxing.qrcode.detector.FinderPatternInfo;

import java.util.Collections;
import java.util.Map;

/**
 * Liest sehr feine QR-Codes. ZXing schätzt aus drei Ecken, wie viele Felder ein Code breit ist, und liegt bei mehr als 100 Feldern leicht um einige daneben.
 * Hier kommen auch die Nachbargrößen dran. Die richtige verrät sich von selbst, weil nur bei ihr die Prüfzeichen stimmen.
 */
final class Dense extends Detector {
    private static final int[] NEAR = {0, 4, -4, 8, -8, 12, -12};
    private static final Map<DecodeHintType, Object> HARD = Collections.singletonMap(DecodeHintType.TRY_HARDER, (Object) true);
    private final BitMatrix image;

    private Dense(BitMatrix image) {
        super(image);
        this.image = image;
    }

    /** null = nichts gefunden. */
    static String read(BitMatrix image) {
        try {
            FinderPatternInfo[] all = new MultiFinderPatternFinder(image, null).findMulti(HARD);
            for (int i = 0; i < all.length && i < 3; i++) {
                String s = new Dense(image).read(all[i]);
                if (s != null) return s;
            }
        } catch (ReaderException e) {
            // Kein Code im Bild.
        }
        return null;
    }

    private String read(FinderPatternInfo f) {
        FinderPattern a = f.getTopLeft(), b = f.getTopRight(), c = f.getBottomLeft();
        float size = calculateModuleSize(a, b, c);
        if (size < 1) return null;
        int wide = Math.round((ResultPoint.distance(a, b) + ResultPoint.distance(a, c)) / 2 / size) + 7;
        // Es gibt nur 17 + 4 * Version Felder.
        wide = 17 + 4 * Math.round((wide - 17) / 4f);
        for (int near : NEAR) {
            int n = wide + near;
            if (n < 21 || n > 177) continue;
            try {
                return new Decoder().decode(sample(a, b, c, n)).getText();
            } catch (ReaderException | IllegalArgumentException e) {
                // Falsche Größe oder zu unscharf.
            }
        }
        return null;
    }

    private BitMatrix sample(FinderPattern a, FinderPattern b, FinderPattern c, int n) throws ReaderException {
        float end = n - 3.5f, corner = end, x = b.getX() - a.getX() + c.getX(), y = b.getY() - a.getY() + c.getY();
        int[] marks = Version.getVersionForNumber((n - 17) / 4).getAlignmentPatternCenters();
        if (marks.length > 0) {
            // Das kleine Quadrat unten rechts gleicht aus, dass die Kamera schräg steht.
            float size = (ResultPoint.distance(a, b) + ResultPoint.distance(a, c)) / 2 / (n - 7), share = 1 - 3f / (n - 7);
            for (int reach = 4; reach <= 16; reach *= 2) try {
                ResultPoint p = findAlignmentInRegion(size, (int) (a.getX() + share * (x - a.getX())), (int) (a.getY() + share * (y - a.getY())), reach);
                x = p.getX();
                y = p.getY();
                corner = end - 3;
                break;
            } catch (ReaderException e) {
                // Weiter außen suchen.
            }
        }
        PerspectiveTransform t = PerspectiveTransform.quadrilateralToQuadrilateral(3.5f, 3.5f, end, 3.5f, corner, corner, 3.5f, end, a.getX(), a.getY(), b.getX(), b.getY(), x, y, c.getX(), c.getY());
        return GridSampler.getInstance().sampleGrid(image, n, n, t);
    }
}
