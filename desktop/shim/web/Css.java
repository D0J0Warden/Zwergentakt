package web;

import android.view.Gravity;

/** Maße, Farben und Ausrichtung in der Schreibweise von CSS. */
public final class Css {
    private Css() {}

    public static String px(double v) {
        return v + "px";
    }

    public static String color(int c) {
        return "rgba(" + (c >> 16 & 255) + "," + (c >> 8 & 255) + "," + (c & 255) + "," + (c >>> 24) / 255f + ")";
    }

    /** Waagerecht: start, center oder end; leer = keine Angabe. */
    public static String across(int gravity) {
        int g = gravity & 7;
        return (gravity & Gravity.FILL_HORIZONTAL) == Gravity.FILL_HORIZONTAL ? "" : g == 1 ? "center" : g == 5 ? "flex-end" : g == 3 ? "flex-start" : "";
    }

    public static String down(int gravity) {
        int g = gravity & 0x70;
        return g == 0x10 ? "center" : g == 0x50 ? "flex-end" : g == 0x30 ? "flex-start" : "";
    }

    public static String align(int gravity) {
        String a = across(gravity);
        return a.equals("center") ? "center" : a.equals("flex-end") ? "end" : "start";
    }
}
