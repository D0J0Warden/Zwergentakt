package android.content.res;

import android.os.LocaleList;

import java.util.Locale;

public class Configuration {
    public static final int ORIENTATION_LANDSCAPE = 2, ORIENTATION_PORTRAIT = 1;
    public float fontScale = 1;
    public int orientation = ORIENTATION_PORTRAIT;
    private Locale locale = home();

    private static Locale home() {
        String[] s = web.Js.language().split("-");
        return new Locale(s[0], s[1]);
    }

    public void setLocale(Locale l) {
        locale = l;
    }

    public LocaleList getLocales() {
        return new LocaleList(locale);
    }
}
