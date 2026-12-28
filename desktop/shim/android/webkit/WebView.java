package android.webkit;

import android.content.Context;
import android.view.View;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

import java.util.function.IntConsumer;

import web.Js;

/** Ein eingebetteter Rahmen. Hier steckt nur der YouTube-Player darin. */
public class WebView extends View {
    @JSFunctor
    interface Number extends JSObject {
        void on(int n);
    }

    private Runnable ready;
    private IntConsumer state, error;

    public WebView(Context c) {
        super(c, "iframe", false);
        Js.attr(el, "allow", "autoplay; encrypted-media; fullscreen");
    }

    /** Statt addJavascriptInterface, denn dafür bräuchte es Reflexion. */
    public void events(Runnable ready, IntConsumer state, IntConsumer error) {
        this.ready = ready;
        this.state = state;
        this.error = error;
    }

    @JSBody(params = {"e", "html", "r", "s", "x"}, script = "e.srcdoc = html.split('https://app.zwergentakt').join(location.origin);"
            + "window.addEventListener('message', function(m) { if (m.source !== e.contentWindow || !m.data || !m.data.app) return; var d = m.data; if (d.app === 'ready') r(); else if (d.app === 'state') s(d.n); else x(d.n); });")
    private static native void load(JSObject e, String html, Js.Call r, Number s, Number x);

    @JSBody(params = {"e", "code"}, script = "try { e.contentWindow.eval(code); } catch (x) {}")
    private static native void eval(JSObject e, String code);

    public void loadDataWithBaseURL(String base, String html, String type, String charset, String history) {
        String send = "<script>var app={ready:function(){parent.postMessage({app:'ready'},'*')},state:function(n){parent.postMessage({app:'state',n:n},'*')},error:function(n){parent.postMessage({app:'error',n:n},'*')}}</script>";
        load(el, html.replace("<body>", "<body>" + send), ready::run, n -> state.accept(n), n -> error.accept(n));
    }

    public void evaluateJavascript(String code, Object done) {
        eval(el, code);
    }

    public void destroy() {}
}
