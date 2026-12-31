package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;

/** Ein fotografiertes Blatt in Graustufen und die Linien der Tabellen darauf. Rechnet ohne Android, damit es sich prüfen lässt. */
final class Sheet {
    /** Längste Seite wie bei Media.PAPER. */
    private static final int SIDE = 2600;
    /** Mehr Punkte dauern auf älteren Handys zu lange. */
    private static final double MOST = 7e6;

    final byte[] gray;
    final int w, h;
    /** Waagerechte Stücke {y, links, rechts} und senkrechte {x, oben, unten}. */
    private final List<int[]> across = new ArrayList<>(), down = new ArrayList<>();
    private boolean[] line;
    private double slope;
    private int base;

    Sheet(byte[] gray, int w, int h) {
        this.gray = gray;
        this.w = w;
        this.h = h;
    }

    /** Ob zwischen zwei Wörtern auf einer Höhe eine senkrechte Linie steht. */
    boolean between(int left, int right, int y) {
        for (int[] r : down) if (r[0] >= left - 3 && r[0] <= right + 3 && r[1] <= y && r[2] >= y) return true;
        return false;
    }

    /** Wie schräg die Zeilen laufen: so viel tiefer je Punkt nach rechts, gerechnet ab der Stelle x. */
    void lean(double slope, int x) {
        this.slope = slope;
        base = x;
    }

    /** Die erste waagerechte Linie an der Stelle x zwischen oben und unten, -1 = keine. Höhen gelten gerade gerückt. */
    int rule(int x, int top, int bottom) {
        int best = -1, by = (int) (slope * (x - base));
        for (int[] r : across) {
            int y = r[0] - by;
            if (r[1] <= x + 4 && r[2] >= x - 4 && y >= top && y <= bottom && (best < 0 || y < best)) best = y;
        }
        return best;
    }

    /** Wo die Tabelle an der Stelle x aufhört, -1 = ohne Linien. */
    int last(int x, int top) {
        int best = -1, by = (int) (slope * (x - base));
        for (int[] r : across) if (r[1] <= x + 4 && r[2] >= x - 4 && r[0] - by >= top) best = Math.max(best, r[0] - by);
        return best;
    }

    /** Dasselbe Blatt, bei kleinen Bildern auf die Tabelle zugeschnitten und vergrößert. */
    Sheet near() {
        find();
        int l = w, t = h, r = 0, b = 0, n = 0;
        // Nur was sich mehrfach kreuzt, ist eine Tabelle, kein Rand und kein Balken der Bedienung.
        for (int[] x : across) {
            int last = -100, cross = 0;
            for (int[] v : down) if (v[0] - last > 8 && v[0] >= x[1] - 5 && v[0] <= x[2] + 5 && v[1] <= x[0] + 5 && v[2] >= x[0] - 5) {
                cross++;
                last = v[0];
            }
            if (cross < 3) continue;
            n++;
            l = Math.min(l, x[1]);
            r = Math.max(r, x[2]);
            t = Math.min(t, x[0]);
            b = Math.max(b, x[0]);
        }
        if (n < 3 || r - l < w / 3 || b - t < 60) {
            l = t = 0;
            r = w;
            b = h;
        } else {
            // Über der Tabelle steht oft, für welche Zeit sie gilt.
            int up = Math.max((b - t) / 4, w / 6), side = w / 40;
            l = Math.max(0, l - side);
            r = Math.min(w, r + side);
            t = Math.max(0, t - up);
            b = Math.min(h, b + side);
        }
        int cw = r - l, ch = b - t;
        double by = Math.min(Math.min(3, (double) SIDE / Math.max(cw, ch)), Math.sqrt(MOST / ((double) cw * ch)));
        if (by < 1.2) return new Sheet(gray, w, h);
        int nw = (int) (cw * by), nh = (int) (ch * by);
        byte[] out = new byte[nw * nh];
        for (int y = 0; y < nh; y++) {
            double sy = Math.max(0, (y + 0.5) / by - 0.5);
            int y0 = (int) sy, y1 = Math.min(ch - 1, y0 + 1), fy = (int) ((sy - y0) * 256);
            for (int x = 0; x < nw; x++) {
                double sx = Math.max(0, (x + 0.5) / by - 0.5);
                int x0 = (int) sx, x1 = Math.min(cw - 1, x0 + 1), fx = (int) ((sx - x0) * 256);
                int up = at(l + x0, t + y0) * (256 - fx) + at(l + x1, t + y0) * fx, low = at(l + x0, t + y1) * (256 - fx) + at(l + x1, t + y1) * fx;
                out[y * nw + x] = (byte) (up * (256 - fy) + low * fy >> 16);
            }
        }
        return new Sheet(out, nw, nh);
    }

    private int at(int x, int y) {
        return gray[y * w + x] & 255;
    }

    private void find() {
        across.clear();
        down.clear();
        line = new boolean[w * h];
        byte[] g = gray;
        int size = Math.max(8, Math.max(w, h) / 40), least = Math.max(40, Math.max(w, h) / 22);
        boolean[] dark = new boolean[w * h];
        // Dunkler als die Umgebung. Summen je Spalte halten das auch bei großen Bildern schnell.
        int[] column = new int[w];
        int rows = 0;
        for (int y = 0; y < Math.min(h, size); y++, rows++) for (int x = 0; x < w; x++) column[x] += g[y * w + x] & 255;
        for (int y = 0; y < h; y++) {
            if (y + size < h) {
                for (int x = 0; x < w; x++) column[x] += g[(y + size) * w + x] & 255;
                rows++;
            }
            if (y - size - 1 >= 0) {
                for (int x = 0; x < w; x++) column[x] -= g[(y - size - 1) * w + x] & 255;
                rows--;
            }
            long sum = 0;
            int cols = 0;
            for (int x = 0; x < Math.min(w, size); x++, cols++) sum += column[x];
            for (int x = 0; x < w; x++) {
                if (x + size < w) {
                    sum += column[x + size];
                    cols++;
                }
                if (x - size - 1 >= 0) {
                    sum -= column[x - size - 1];
                    cols--;
                }
                dark[y * w + x] = (g[y * w + x] & 255) * (long) (rows * cols) * 5 < sum * 4;
            }
        }
        for (int y = 0; y < h; y++) for (int x = 0, n = 0; x <= w; x++) {
            if (x < w && dark[y * w + x]) n++;
            else {
                if (n >= least) {
                    across.add(new int[] {y, x - n, x});
                    for (int k = x - n; k < x; k++) line[y * w + k] = true;
                }
                n = 0;
            }
        }
        for (int x = 0; x < w; x++) for (int y = 0, n = 0; y <= h; y++) {
            if (y < h && dark[y * w + x]) n++;
            else {
                if (n >= least) {
                    down.add(new int[] {x, y - n, y});
                    for (int k = y - n; k < y; k++) line[k * w + x] = true;
                }
                n = 0;
            }
        }
        // Dunkle Flächen sind keine Linien.
        across.removeIf(r -> block(r, true));
        down.removeIf(r -> block(r, false));
    }

    private boolean block(int[] r, boolean flat) {
        int far = Math.max(6, Math.max(w, h) / 250), thick = 0, all = 0;
        for (int k = r[1]; k < r[2]; k += 4, all++) {
            for (int by = -far; by <= far; by += 2 * far) {
                int x = flat ? k : r[0] + by, y = flat ? r[0] + by : k;
                if (x >= 0 && y >= 0 && x < w && y < h && line[y * w + x]) {
                    thick++;
                    break;
                }
            }
        }
        return thick * 3 > all;
    }

    /** Nimmt die Linien von Tabellen heraus, sonst liest die Texterkennung sie mit und findet kaum ein Wort. */
    void unrule() {
        find();
        byte[] g = gray;
        // Mit den weichen Rändern, gefüllt mit dem Hellsten daneben.
        byte[] old = g.clone();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!line[y * w + x]) continue;
            int light = 0;
            for (int dy = -8; dy <= 8; dy += 4) for (int dx = -8; dx <= 8; dx += 4) if (y + dy >= 0 && y + dy < h && x + dx >= 0 && x + dx < w) light = Math.max(light, old[(y + dy) * w + x + dx] & 255);
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) if (y + dy >= 0 && y + dy < h && x + dx >= 0 && x + dx < w) g[(y + dy) * w + x + dx] = (byte) light;
        }
        line = null;
    }
}
