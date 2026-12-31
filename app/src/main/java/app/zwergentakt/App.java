package app.zwergentakt;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** Lädt die Sprache, bevor irgendein anderer Teil der App Texte braucht. */
public class App extends Application {
    private static final String LANG = "lang";

    private static SharedPreferences device(Context c) {
        return c.getSharedPreferences(Children.file("zwergentakt", 0), Context.MODE_PRIVATE);
    }

    /** Gewählte Sprache, leer = wie das Handy. */
    static String chosen(Context c) {
        String s = device(c).getString(LANG, "");
        return Arrays.asList(T.CODES).contains(s) ? s : "";
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        load(base);
        Ui.fonts(base);
    }

    /** So viele Seiten der App sind gerade zu sehen. */
    static int shown;

    @Override
    public void onCreate() {
        super.onCreate();
        Sounds.prepare(this);
        Torch.prepare(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(Activity a) {
                if (shown == 0) AppLock.back(a);
                shown++;
                AppLock.guard(a);
                Sounds.window = a.getWindow();
                Sounds.awake();
            }

            @Override
            public void onActivityStopped(Activity a) {
                shown--;
                if (Sounds.window == a.getWindow()) Sounds.window = null;
                // Beim Drehen des Handys ist gleich wieder eine Seite da.
                if (shown > 0 || a.isChangingConfigurations()) return;
                AppLock.away();
                if (!Sounds.own()) return;
                Sounds.stop();
                Toast.makeText(App.this, T.t("Musik gestoppt. Sie spielt nur, solange die App offen ist."), Toast.LENGTH_LONG).show();
            }

            @Override
            public void onActivityCreated(Activity a, Bundle state) {}

            @Override
            public void onActivityResumed(Activity a) {
                AppLock.guard(a);
            }

            @Override
            public void onActivityPaused(Activity a) {}

            @Override
            public void onActivitySaveInstanceState(Activity a, Bundle state) {}

            @Override
            public void onActivityDestroyed(Activity a) {}
        });
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        load(this);
    }

    private static void load(Context base) {
        String s = chosen(base);
        if (s.isEmpty()) s = base.getResources().getConfiguration().getLocales().get(0).getLanguage();
        // Deutsch steht im Quelltext und gilt auch für alle anderen Sprachen des Handys.
        if (s.equals("de") || !Arrays.asList(T.CODES).contains(s)) s = "de";
        if (s.equals(T.lang)) return;
        if (s.equals("de")) {
            T.load(s, "");
            return;
        }
        try (InputStream in = base.getAssets().open("lang/" + s + ".tsv")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            T.load(s, out.toString("UTF-8"));
        } catch (IOException e) {
            // Dann bleibt es bei Deutsch.
        }
    }

    /** Startet die App neu, weil manche Texte und Datumsformate nur einmal gebildet werden. */
    static void choose(MainActivity a, String code) {
        if (code.equals(chosen(a))) return;
        device(a).edit().putString(LANG, code).apply();
        restart(a);
    }

    /** Nach dem Einlesen einer Sicherung: Sprache und Schriftgröße können andere sein. */
    static void refresh(MainActivity a) {
        String s = chosen(a);
        if (s.isEmpty() || s.equals(T.lang)) a.recreate();
        else restart(a);
    }

    private static void restart(MainActivity a) {
        // Gleich endet der Prozess. commit wartet, bis auch frühere Änderungen auf der Platte sind.
        for (String name : new String[] {"children", "ritual", "light"}) a.getSharedPreferences(name, Context.MODE_PRIVATE).edit().commit();
        for (int id : Children.ids(a)) a.getSharedPreferences(Children.file("zwergentakt", id), Context.MODE_PRIVATE).edit().commit();
        a.startActivity(new Intent(a, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Runtime.getRuntime().exit(0);
    }
}
