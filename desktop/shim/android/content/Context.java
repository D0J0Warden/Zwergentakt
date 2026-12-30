package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import web.Stage;

/** Zugang zu Einstellungen, Dateien und Diensten. Ein Umhang um base, wie bei Android. */
public class Context {
    public static final int MODE_PRIVATE = 0, BIND_AUTO_CREATE = 1;
    private static final Resources PLAIN = new Resources();
    private static final Map<String, web.Prefs> PREFS = new HashMap<>();
    private Context base;
    private Resources own;

    protected void attachBaseContext(Context base) {
        this.base = base;
    }

    public final void attach(Context base) {
        attachBaseContext(base);
    }

    protected final void resources(Resources r) {
        own = r;
    }

    public Resources getResources() {
        return own != null ? own : base != null ? base.getResources() : PLAIN;
    }

    public Context getApplicationContext() {
        return Stage.app;
    }

    public Context getBaseContext() {
        return base;
    }

    public AssetManager getAssets() {
        return AssetManager.ALL;
    }

    public File getFilesDir() {
        return folder("files");
    }

    public File getCacheDir() {
        return folder("cache");
    }

    private static File folder(String name) {
        File f = new File("/" + name);
        f.mkdirs();
        return f;
    }

    public ContentResolver getContentResolver() {
        return ContentResolver.ALL;
    }

    public Drawable getDrawable(int id) {
        return new android.graphics.drawable.Vector(app.zwergentakt.Names.drawable(id));
    }

    public final String getString(int id) {
        return "Zwergentakt";
    }

    public int getColor(int id) {
        return 0xFF0D1932;
    }

    public android.content.pm.PackageManager getPackageManager() {
        return new android.content.pm.PackageManager();
    }

    public String getPackageName() {
        return "app.zwergentakt";
    }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        return PREFS.computeIfAbsent(name, web.Prefs::new);
    }

    public boolean deleteSharedPreferences(String name) {
        SharedPreferences p = PREFS.remove(name);
        if (p != null) ((web.Prefs) p).drop();
        web.Js.keep(name, null);
        return true;
    }

    public <T> T getSystemService(Class<T> c) {
        return web.Services.get(c);
    }

    public Intent registerReceiver(BroadcastReceiver r, IntentFilter f) {
        return null;
    }

    public void unregisterReceiver(BroadcastReceiver r) {}

    public void sendBroadcast(Intent i) {
        Stage.send(i);
    }

    public void startActivity(Intent i) {
        Stage.start(i, -1);
    }

    public int checkSelfPermission(String name) {
        return name.endsWith("RECORD_AUDIO") && !web.Js.microphone() ? -1 : name.endsWith("POST_NOTIFICATIONS") && !web.Js.canNotify() ? -1 : 0;
    }

    public java.util.concurrent.Executor getMainExecutor() {
        return Runnable::run;
    }
}
