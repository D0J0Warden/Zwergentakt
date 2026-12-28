package android.content.pm;

import web.Js;

public class PackageInfo {
    public int versionCode = app.zwergentakt.Names.CODE;
    public String versionName = app.zwergentakt.Names.VERSION;
    /** Der erste Start in diesem Browser. */
    public long firstInstallTime = first();

    private static long first() {
        String s = Js.kept("installed");
        if (s == null) Js.keep("installed", s = System.currentTimeMillis() + "");
        return Long.parseLong(s);
    }
}
