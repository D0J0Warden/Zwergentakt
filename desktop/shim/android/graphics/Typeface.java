package android.graphics;

import android.content.res.AssetManager;

/** Die Schriften der App sind im Stylesheet unter ihrem Dateinamen bekannt. */
public class Typeface {
    public static final int NORMAL = 0, BOLD = 1, ITALIC = 2;
    public static final Typeface DEFAULT = new Typeface("system-ui, sans-serif", 400), DEFAULT_BOLD = new Typeface("system-ui, sans-serif", 700), MONOSPACE = new Typeface("ui-monospace, monospace", 400), SANS_SERIF = DEFAULT;
    private final String family;
    private final int weight;

    private Typeface(String family, int weight) {
        this.family = family;
        this.weight = weight;
    }

    public static Typeface createFromAsset(AssetManager a, String path) {
        return new Typeface(path.replaceAll(".*/|\\.ttf", "") + ", system-ui, sans-serif", 400);
    }

    public static Typeface create(Typeface t, int style) {
        return new Typeface((t == null ? DEFAULT : t).family, (style & BOLD) != 0 ? 700 : 400);
    }

    public static Typeface create(String name, int style) {
        return create(name != null && name.startsWith("mono") ? MONOSPACE : DEFAULT, style);
    }

    public String css() {
        return family;
    }

    public int weight() {
        return weight;
    }
}
