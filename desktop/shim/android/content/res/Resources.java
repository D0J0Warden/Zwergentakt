package android.content.res;

import android.util.DisplayMetrics;

public class Resources {
    private static final Resources SYSTEM = new Resources();
    private final Configuration c;

    public Resources() {
        this(new Configuration());
    }

    public Resources(Configuration c) {
        this.c = c;
    }

    public static Resources getSystem() {
        return SYSTEM;
    }

    public Configuration getConfiguration() {
        return c;
    }

    public DisplayMetrics getDisplayMetrics() {
        return new DisplayMetrics();
    }
}
