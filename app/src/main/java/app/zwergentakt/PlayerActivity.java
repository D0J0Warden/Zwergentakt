package app.zwergentakt;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Der offizielle eingebettete YouTube-Player mit Timer. YouTube erlaubt eingebetteten Playern keine
 * Wiedergabe im Hintergrund und nichts über dem Video. Deshalb pausiert er beim Verlassen,
 * und abgedunkelt wird über die Bildschirmhelligkeit.
 */
public class PlayerActivity extends Activity {
    private static final String ORIGIN = "https://app.zwergentakt";
    private static final long FADE = 30_000;
    static final String YOUTUBE = "com.google.android.youtube", MUSIC = "com.google.android.apps.youtube.music";

    /** Spielt hier mit Timer oder, wenn so eingestellt, in der YouTube-App. Unser Timer pausiert sie danach. */
    static void play(Activity a, Store.Video v, Store s) {
        if (!v.link.isEmpty()) {
            timer(a, s);
            Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(v.link));
            try {
                a.startActivity(new Intent(open).setPackage(MusicLink.app(v.link)));
            } catch (android.content.ActivityNotFoundException e) {
                try {
                    a.startActivity(open);
                } catch (android.content.ActivityNotFoundException none) {
                    android.widget.Toast.makeText(a, T.t("Diese App ist nicht installiert."), android.widget.Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        // Private Playlists aus dem eigenen Konto kennt nur der Link zur Playlist.
        if (!s.youTubeApp || v.video.isEmpty() && v.list.isEmpty()) {
            a.startActivity(intent(a, v));
            return;
        }
        timer(a, s);
        try {
            Uri link = Uri.parse(YouTube.link(v.video, v.list, s.tubeMusic));
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, link).setPackage(s.tubeMusic ? MUSIC : YOUTUBE));
            } catch (android.content.ActivityNotFoundException e) {
                a.startActivity(new Intent(Intent.ACTION_VIEW, link));
            }
        } catch (android.content.ActivityNotFoundException e) {
            a.startActivity(intent(a, v));
        }
    }

    /** Pausiert die andere App nach der gewählten Zeit. */
    private static void timer(Activity a, Store s) {
        if (s.timerMinutes > 0) Sounds.start(a, Sounds.OTHER_APP, s.timerMinutes * SleepMath.MIN);
        else Sounds.stop();
    }

    private static Intent intent(android.content.Context c, Store.Video v) {
        return new Intent(c, PlayerActivity.class).putExtra("title", v.title)
                .putExtra("video", v.video).putExtra("list", v.list).putExtra("ids", v.ids);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private WebView web;
    private FrameLayout timerBox;
    private TextView status, dim, loop;
    private String video, list, ids;
    private long endsAt;
    private boolean playing, dark;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            if (endsAt > 0) {
                long left = endsAt - SystemClock.elapsedRealtime();
                if (left <= 0) {
                    timeUp();
                    return;
                }
                status.setText(T.t("Pausiert in {0}", Ui.countdown(left)));
                if (left < FADE) js("fade(" + left / (float) FADE + ")");
            }
            handler.postDelayed(this, 500);
        }
    };

    private final Runnable slow = () -> status.setText(T.t("YouTube antwortet nicht. Prüfe die Internetverbindung."));

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        video = getIntent().getStringExtra("video");
        list = getIntent().getStringExtra("list");
        ids = getIntent().getStringExtra("ids");

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });

        TextView title = Ui.text(this, getIntent().getStringExtra("title"), 18, Ui.TEXT);
        title.setMaxLines(2);
        title.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        root.addView(title);

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "app");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                open(r.getUrl());
                return true;
            }

            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                // Ohne diese Behandlung würde Android die ganze App beenden.
                android.widget.Toast.makeText(PlayerActivity.this,
                        T.t("Der YouTube-Player wurde beendet. Bitte öffne das Video noch einmal."),
                        android.widget.Toast.LENGTH_LONG).show();
                finish();
                return true;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        sizePlayer();

        LinearLayout controls = Ui.column(this);
        int pad = Ui.dp(this, 20);
        controls.setPadding(pad, Ui.dp(this, 16), pad, pad);
        status = Ui.text(this, T.t("Video wird geladen"), 16, Ui.ACCENT);
        status.setGravity(Gravity.CENTER);
        controls.addView(status, Ui.full(this, 0));
        controls.addView(Ui.title(this, T.t("Timer in Minuten")));
        timerBox = new FrameLayout(this);
        controls.addView(timerBox);
        LinearLayout row = Ui.row(this);
        dim = Ui.button(this, T.t("Abdunkeln"), false, v -> setDark(!dark));
        loop = Ui.button(this, T.t("Wiederholen"), false, v -> {
            store.loop = !store.loop;
            store.savePlayback();
            Ui.select(loop, store.loop);
            js("setLoop(" + store.loop + ")");
        });
        Ui.select(loop, store.loop);
        row.addView(dim, Ui.share(this, 0));
        row.addView(loop, Ui.share(this, 8));
        controls.addView(row, Ui.full(this, 12));
        controls.addView(Ui.button(this, T.t("Mit Timer in der YouTube-App öffnen"), false, v -> openApp()), Ui.full(this, 8));
        TextView hint = Ui.text(this, T.t("Der Bildschirm muss hier an bleiben, so verlangt es YouTube. Mit YouTube Premium kannst du ihn in der YouTube-App ausschalten, der Timer pausiert auch dort."), 14, Ui.DIM);
        controls.addView(hint, Ui.full(this, 14));
        // Verlangt YouTube von jeder App mit eigenem Player.
        controls.addView(Ui.text(this, T.t("Spielst du hier YouTube ab, stimmst du den Nutzungsbedingungen von YouTube zu. Außerdem gilt die Datenschutzerklärung von Google."), 14, Ui.DIM), Ui.full(this, 14));
        controls.addView(Ui.button(this, T.t("Nutzungsbedingungen von YouTube"), false, v -> open(Uri.parse(YouTube.TERMS))), Ui.full(this, 8));
        controls.addView(Ui.button(this, T.t("Datenschutzerklärung von Google"), false, v -> open(Uri.parse(YouTube.PRIVACY))), Ui.full(this, 8));
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(controls);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        showTimer();

        Sounds.stop();
        web.loadDataWithBaseURL(ORIGIN + "/", page(), "text/html", "utf-8", null);
        handler.postDelayed(slow, 20_000);
    }

    /** 16:9, aber im Querformat nie höher als gut die Hälfte des Bildschirms. */
    private void sizePlayer() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int h = Math.min(m.widthPixels * 9 / 16, Math.round(m.heightPixels * 0.6f));
        web.getLayoutParams().height = Math.max(h, Ui.dp(this, 200));
        web.requestLayout();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        sizePlayer();
    }

    /** video, list und ids bestehen nur aus Buchstaben, Ziffern, Komma, - und _ (siehe YouTube.parse, Store.read). */
    private String page() {
        // Eigene Playlists können privat sein, dann kennt der Player nur die einzelnen Videos.
        boolean queue = !ids.isEmpty();
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<meta name='referrer' content='strict-origin-when-cross-origin'>"
                + "<style>html,body,#p{margin:0;width:100%;height:100%;background:#000;border:0;overflow:hidden}</style></head>"
                + "<body><div id='p'></div><script>"
                + "var p,loop=" + store.loop + ",list='" + (queue ? "" : list) + "',ids='" + ids + "',ready=false,vol=100;"
                + "function onYouTubeIframeAPIReady(){var v={autoplay:1,playsinline:1,rel:0,origin:'" + ORIGIN + "'};"
                + "if(list){v.listType='playlist';v.list=list}"
                + "var o={width:'100%',height:'100%',playerVars:v,events:{"
                + "onReady:function(){ready=true;if(ids)p.loadPlaylist(ids.split(','));if(list||ids)p.setLoop(loop);app.ready();if(!ids)p.playVideo()},"
                + "onStateChange:function(e){if(e.data===0&&loop&&!list&&!ids){p.seekTo(0);p.playVideo()}else app.state(e.data)},"
                + "onError:function(e){app.error(e.data)}}};"
                + (video.isEmpty() ? "" : "o.videoId='" + video + "';")
                + "p=new YT.Player('p',o)}"
                + "function setLoop(l){loop=l;if(ready&&(list||ids))p.setLoop(l)}"
                + "function fade(f){if(ready){if(f>=1)p.setVolume(100);else p.setVolume(Math.round(100*f))}}"
                + "function pause(){if(ready)p.pauseVideo()}"
                + "var s=document.createElement('script');s.src='https://www.youtube.com/iframe_api';"
                + "s.onerror=function(){app.error(-1)};document.body.appendChild(s);"
                + "</script></body></html>";
    }

    private void js(String code) {
        web.evaluateJavascript(code, null);
    }

    private void showTimer() {
        timerBox.removeAllViews();
        timerBox.addView(Ui.timerRow(this, store.timerMinutes, m -> {
            store.timerMinutes = m;
            store.savePlayback();
            showTimer();
            js("fade(1)");
            if (playing) startTimer();
        }));
    }

    private void startTimer() {
        endsAt = store.timerMinutes > 0 ? SystemClock.elapsedRealtime() + store.timerMinutes * SleepMath.MIN : 0;
        if (endsAt == 0) status.setText(T.t("Läuft ohne Timer"));
        tick.run();
    }

    private void timeUp() {
        endsAt = 0;
        playing = false;
        js("pause()");
        handler.postDelayed(() -> js("fade(1)"), 1000);
        status.setText(T.t("Timer abgelaufen, Musik ist pausiert"));
        // Danach geht der Bildschirm wie gewohnt von selbst aus.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void setDark(boolean on) {
        dark = on;
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = on ? 0.01f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(p);
        Ui.select(dim, on);
        dim.setText(on ? T.t("Aufhellen") : T.t("Abdunkeln"));
    }

    private void openApp() {
        js("pause()");
        if (store.timerMinutes > 0) {
            Sounds.start(this, Sounds.OTHER_APP, store.timerMinutes * SleepMath.MIN);
        }
        open(Uri.parse(YouTube.link(video, list)));
    }

    private void open(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (android.content.ActivityNotFoundException e) {
            status.setText(T.t("Keine App zum Öffnen gefunden"));
        }
    }

    @Override
    protected void onStop() {
        js("pause()");
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        ((ViewGroup) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }

    private final class Bridge {
        @JavascriptInterface
        public void ready() {
            handler.post(() -> {
                handler.removeCallbacks(slow);
                status.setText(T.t("Tippe auf das Video, falls es nicht von selbst startet"));
            });
        }

        @JavascriptInterface
        public void state(int s) {
            handler.post(() -> {
                if (s == 1 && !playing) {
                    playing = true;
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    if (endsAt == 0) startTimer();
                } else if (s == 2 || s == 0) {
                    playing = false;
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }

        @JavascriptInterface
        public void error(int code) {
            handler.removeCallbacks(slow);
            handler.post(() -> status.setText(code == -1 ? T.t("Keine Verbindung zu YouTube")
                    : code == 100 ? T.t("Dieses Video gibt es nicht mehr oder es ist privat")
                    : T.t("Dieses Video lässt sich hier nicht abspielen (Fehler {0}). Öffne es unten in der YouTube-App.", code)));
        }
    }
}
