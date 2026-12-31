package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;

/** Umbruch für gezeichneten Text. */
public class StaticLayout extends Layout {
    private final TextPaint p;
    private final int width;
    private final Alignment align;
    private final boolean rtl;
    private final float high;
    private final List<String> lines = new ArrayList<>();
    private boolean cut;

    private StaticLayout(Builder b) {
        p = b.p;
        width = b.width;
        align = b.align;
        rtl = b.rtl || arabic(b.text);
        high = p.descent() - p.ascent();
        for (String part : b.text.split("\n", -1)) wrap(part);
        if (lines.size() > b.max) {
            while (lines.size() > b.max) lines.remove(lines.size() - 1);
            cut = true;
            String last = lines.get(b.max - 1);
            while (!last.isEmpty() && p.measureText(last + "…") > width) last = last.substring(0, last.length() - 1);
            lines.set(b.max - 1, last.trim() + "…");
        }
    }

    /** Wie Android: Der erste Buchstabe bestimmt die Richtung. */
    private static boolean arabic(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return s.charAt(i) >= 0x590 && s.charAt(i) < 0x900;
        return false;
    }

    private void wrap(String s) {
        String now = "";
        for (String w : s.split(" ", -1)) {
            String more = now.isEmpty() ? w : now + " " + w;
            if (p.measureText(more) <= width) {
                now = more;
                continue;
            }
            if (!now.isEmpty()) lines.add(now);
            // Ein einzelnes zu langes Wort wird geteilt.
            while (p.measureText(w) > width && w.length() > 1) {
                int n = Math.max(1, p.breakText(w, true, width, null));
                lines.add(w.substring(0, n));
                w = w.substring(n);
            }
            now = w;
        }
        lines.add(now);
    }

    @Override
    public int getHeight() {
        return Math.round(lines.size() * high);
    }

    @Override
    public int getLineCount() {
        return lines.size();
    }

    public int getLineTop(int i) {
        return Math.round(i * high);
    }

    public int getLineBottom(int i) {
        return getLineTop(i + 1);
    }

    public int getEllipsisCount(int i) {
        return cut && i == lines.size() - 1 ? 1 : 0;
    }

    @Override
    public void draw(Canvas c) {
        int side = align == Alignment.ALIGN_CENTER ? 1 : (align == Alignment.ALIGN_OPPOSITE) != rtl ? 2 : 0;
        p.setTextAlign(side == 1 ? Paint.Align.CENTER : side == 2 ? Paint.Align.RIGHT : Paint.Align.LEFT);
        for (int i = 0; i < lines.size(); i++) c.drawText(lines.get(i), side * width / 2f, i * high - p.ascent(), p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    public static final class Builder {
        private String text;
        private TextPaint p;
        private int width, max = Integer.MAX_VALUE;
        private Alignment align = Alignment.ALIGN_NORMAL;
        private boolean rtl;

        public static Builder obtain(CharSequence s, int from, int to, TextPaint p, int width) {
            Builder b = new Builder();
            b.text = s.subSequence(from, to).toString();
            b.p = p;
            b.width = Math.max(1, width);
            return b;
        }

        public Builder setAlignment(Alignment a) {
            align = a;
            return this;
        }

        public Builder setEllipsize(TextUtils.TruncateAt t) {
            return this;
        }

        public Builder setIncludePad(boolean on) {
            return this;
        }

        public Builder setLineSpacing(float add, float times) {
            return this;
        }

        public Builder setMaxLines(int n) {
            max = n;
            return this;
        }

        public Builder setTextDirection(TextDirectionHeuristic d) {
            rtl = d == TextDirectionHeuristics.RTL;
            return this;
        }

        public StaticLayout build() {
            return new StaticLayout(this);
        }
    }
}
