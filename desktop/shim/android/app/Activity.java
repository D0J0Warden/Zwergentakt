package android.app;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;

import web.Js;
import web.Stage;

/** Ein Bildschirm der App. Stage zeigt immer den obersten. */
public class Activity extends Context {
    public static final int RESULT_OK = -1, RESULT_CANCELED = 0;
    private FrameLayout box;
    private Window window;
    private Intent intent;
    public int request = -1, result;
    public Intent answer;
    private boolean finished, turning;

    /** Vor onCreate, danach steht getWindow bereit. */
    public final void open(Intent i, int request) {
        intent = i;
        this.request = request;
        box = new FrameLayout(this);
        Js.mark(box.el, "screen", true);
        window = new Window(box);
    }

    public final View box() {
        return box;
    }

    public void applyOverrideConfiguration(Configuration c) {
        resources(new Resources(c));
    }

    public Window getWindow() {
        return window;
    }

    public Intent getIntent() {
        return intent;
    }

    public void setIntent(Intent i) {
        intent = i;
    }

    public void setContentView(View v) {
        box.removeAllViews();
        box.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Liegt über der Seite. Ein leerer Rahmen lässt Berührungen durch. */
    public void addContentView(View v, android.view.ViewGroup.LayoutParams p) {
        web.Js.mark(v.el, "over", true);
        box.addView(v, p);
    }

    public void startActivityForResult(Intent i, int request) {
        Stage.start(i, request);
    }

    public final void setResult(int r) {
        result = r;
    }

    public final void setResult(int r, Intent data) {
        result = r;
        answer = data;
    }

    public void finish() {
        if (finished) return;
        finished = true;
        Stage.finish(this);
    }

    public boolean isFinishing() {
        return finished;
    }

    public boolean isDestroyed() {
        return finished;
    }

    public void recreate() {
        turning = true;
        Stage.recreate(this);
    }

    public boolean isChangingConfigurations() {
        return turning;
    }

    public boolean hasWindowFocus() {
        return Stage.focused(this);
    }

    public final void runOnUiThread(Runnable r) {
        if (Stage.inside()) Js.later(r::run, 0);
        else r.run();
    }

    public final void requestPermissions(String[] names, int code) {
        if (names[0].endsWith("POST_NOTIFICATIONS")) Js.askNotify();
        else if (names[0].endsWith("RECORD_AUDIO")) Js.askMicrophone(on -> onRequestPermissionsResult(code, names, new int[] {on ? 0 : -1}));
    }

    public void setShowWhenLocked(boolean on) {}

    public void setTurnScreenOn(boolean on) {}

    public final void setVolumeControlStream(int s) {}

    public void setRequestedOrientation(int o) {}

    public void overridePendingTransition(int a, int b) {}

    protected void onCreate(Bundle state) {}

    protected void onStart() {}

    protected void onResume() {}

    protected void onPause() {}

    protected void onStop() {}

    protected void onDestroy() {}

    protected void onNewIntent(Intent i) {}

    protected void onSaveInstanceState(Bundle out) {}

    protected void onActivityResult(int request, int result, Intent data) {}

    public void onRequestPermissionsResult(int code, String[] names, int[] results) {}

    public void onConfigurationChanged(Configuration c) {}

    public void onWindowFocusChanged(boolean on) {}

    public void onBackPressed() {
        finish();
    }

    public final void create(Bundle s) {
        onCreate(s);
    }

    public final void started() {
        onStart();
        onResume();
    }

    public final void stopped() {
        onPause();
        onStop();
    }

    public final void destroyed() {
        finished = true;
        onDestroy();
    }

    public final void again(Intent i) {
        intent = i;
        onNewIntent(i);
    }

    public final void save(Bundle b) {
        onSaveInstanceState(b);
    }

    public final void answered(int request, int result, Intent data) {
        onActivityResult(request, result, data);
    }
}
