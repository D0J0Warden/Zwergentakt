package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;

import web.Stage;

public class Dialog implements DialogInterface {
    protected final Context context;
    protected final FrameLayout veil;
    private final Window window;
    private OnDismissListener dismissed;
    private OnCancelListener cancelled;
    private OnShowListener shown;
    private boolean showing, cancelable = true;

    public Dialog(Context c) {
        this(c, 0);
    }

    public Dialog(Context c, int theme) {
        context = c;
        veil = new FrameLayout(c);
        web.Js.mark(veil.el, "veil", true);
        window = new Window(veil);
        web.Js.on(veil.el, "pointerdown", e -> {
            if (self(e) && outside) cancel();
        });
    }

    private boolean outside = true;

    public void setCanceledOnTouchOutside(boolean on) {
        outside = on;
    }

    @org.teavm.jso.JSBody(params = "e", script = "return e.target === e.currentTarget;")
    private static native boolean self(org.teavm.jso.JSObject e);

    public Context getContext() {
        return context;
    }

    public Window getWindow() {
        return window;
    }

    public void setContentView(View v) {
        veil.removeAllViews();
        veil.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    public void setCancelable(boolean on) {
        cancelable = on;
        outside = on;
    }

    public void show() {
        if (showing) return;
        showing = true;
        Stage.show(this);
        if (shown != null) shown.onShow(this);
    }

    public View view() {
        return veil;
    }

    public boolean isShowing() {
        return showing;
    }

    @Override
    public void dismiss() {
        if (!showing) return;
        showing = false;
        Stage.hide(this);
        if (dismissed != null) dismissed.onDismiss(this);
    }

    @Override
    public void cancel() {
        if (!cancelable) return;
        if (cancelled != null) cancelled.onCancel(this);
        dismiss();
    }

    public void setOnDismissListener(OnDismissListener l) {
        dismissed = l;
    }

    public void setOnCancelListener(OnCancelListener l) {
        cancelled = l;
    }

    public void setOnShowListener(OnShowListener l) {
        shown = l;
    }
}
