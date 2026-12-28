package android.graphics;

import org.teavm.jso.JSBody;

public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1, SUBPIXEL_TEXT_FLAG = 128, FILTER_BITMAP_FLAG = 2, UNDERLINE_TEXT_FLAG = 8, STRIKE_THRU_TEXT_FLAG = 16;

    public enum Style {
        FILL, STROKE, FILL_AND_STROKE
    }

    public enum Cap {
        BUTT, ROUND, SQUARE
    }

    public enum Join {
        MITER, ROUND, BEVEL
    }

    public enum Align {
        LEFT, CENTER, RIGHT
    }

    int color = 0xFF000000;
    float stroke;
    Style style = Style.FILL;
    Cap cap = Cap.BUTT;
    Align align = Align.LEFT;
    Typeface face = Typeface.DEFAULT;
    float size = 12;

    public Paint() {}

    public Paint(int flags) {}

    public void setAntiAlias(boolean on) {}

    public void setColor(int c) {
        color = c;
    }

    public int getColor() {
        return color;
    }

    public void setAlpha(int a) {
        color = color & 0xFFFFFF | a << 24;
    }

    public void setStyle(Style s) {
        style = s;
    }

    public void setStrokeWidth(float w) {
        stroke = w;
    }

    public void setStrokeCap(Cap c) {
        cap = c;
    }

    public void setStrokeJoin(Join j) {}

    public void setTextAlign(Align a) {
        align = a;
    }

    public void setTextSize(float s) {
        size = s;
    }

    public float getTextSize() {
        return size;
    }

    public Typeface setTypeface(Typeface t) {
        face = t == null ? Typeface.DEFAULT : t;
        return face;
    }

    public void setFakeBoldText(boolean on) {}

    String font() {
        return face.weight() + " " + size + "px " + face.css();
    }

    @JSBody(params = {"font", "s"}, script = "var c = window.measuring || (window.measuring = document.createElement('canvas').getContext('2d')); c.font = font; return c.measureText(s).width;")
    private static native float measure(String font, String s);

    public float measureText(String s) {
        return measure(font(), s);
    }

    public int breakText(String s, boolean forwards, float width, float[] used) {
        int n = s.length();
        while (n > 0 && measureText(s.substring(0, n)) > width) n--;
        if (used != null) used[0] = measureText(s.substring(0, n));
        return n;
    }

    /** Fehlt ein Zeichen in einer Schrift, nimmt der Browser eine andere. */
    public boolean hasGlyph(String s) {
        return true;
    }

    public float ascent() {
        return -0.93f * size;
    }

    public float descent() {
        return 0.24f * size;
    }
}
