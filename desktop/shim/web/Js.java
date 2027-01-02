package web;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/** Alles, was die Oberfläche direkt vom Browser braucht. Dateien und Speicher liegen in host.js. */
public final class Js {
    private Js() {}

    @JSFunctor
    public interface Event extends JSObject {
        void on(JSObject event);
    }

    @JSFunctor
    public interface Call extends JSObject {
        void run();
    }

    @JSFunctor
    public interface Ask extends JSObject {
        boolean ask();
    }

    @JSFunctor
    public interface Far extends JSObject {
        void on(double pixels);
    }

    /** Ziehen mit dem Finger von ganz oben nach unten. Der Browser soll dabei nicht selbst rollen oder neu laden. */
    @JSBody(params = {"e", "may", "drag", "drop"}, script = "var x = 0, y = 0, ready = false, on = false;"
            + "e.addEventListener('touchstart', function(v) { if (on) return; x = v.touches[0].clientX; y = v.touches[0].clientY; ready = v.touches.length === 1 && may(); }, {passive: true});"
            + "e.addEventListener('touchmove', function(v) { var dx = v.touches[0].clientX - x, dy = v.touches[0].clientY - y;"
            + "if (!on) { if (Math.abs(dx) > 8 && Math.abs(dx) > dy || dy < -8) ready = false; if (ready && dy > 0 && e.scrollTop <= 0) { if (v.cancelable) v.preventDefault(); on = dy > 16; } }"
            + "if (on) { if (v.cancelable) v.preventDefault(); drag(dy); } }, {passive: false});"
            + "e.addEventListener('touchend', function(v) { if (!on) return; on = false; if (v.cancelable) v.preventDefault(); drop(v.changedTouches[0].clientY - y); });"
            + "e.addEventListener('touchcancel', function() { if (on) { on = false; drop(0); } });")
    public static native void pull(JSObject e, Ask may, Far drag, Far drop);

    @JSFunctor
    public interface Spot extends JSObject {
        boolean on(double x, double y);
    }

    @JSFunctor
    public interface End extends JSObject {
        void on(double pixels, boolean quick);
    }

    /** Wischen mit dem Finger zur Seite. grab: Lässt sich hier etwas schieben? can: Auch in diese Richtung? */
    @JSBody(params = {"e", "grab", "can", "slide", "done"}, script = "var x = 0, y = 0, at = 0, ready = false, on = false;"
            + "e.addEventListener('touchstart', function(v) { if (on) return; if (v.touches.length > 1) { ready = false; return; } x = v.touches[0].clientX; y = v.touches[0].clientY; at = Date.now(); ready = grab(x, y); }, {passive: true});"
            + "e.addEventListener('touchmove', function(v) { if (!on && !ready) return; var dx = v.touches[0].clientX - x, dy = v.touches[0].clientY - y;"
            + "if (!on) { if (Math.abs(dy) > 8 && Math.abs(dy) >= Math.abs(dx)) ready = false; else if (Math.abs(dx) > 1.5 * Math.abs(dy) && Math.abs(dx) > 3) { if (!v.cancelable || !can(dx)) ready = false; else { v.preventDefault(); on = Math.abs(dx) > 12; } } }"
            + "if (on) { if (v.cancelable) v.preventDefault(); slide(dx); } }, {passive: false});"
            + "e.addEventListener('touchend', function(v) { ready = false; if (!on) return; on = false; if (v.cancelable) v.preventDefault(); done(v.changedTouches[0].clientX - x, Date.now() - at < 300); });"
            + "e.addEventListener('touchcancel', function() { ready = false; if (on) { on = false; done(0, false); } });")
    public static native void side(JSObject e, Spot grab, Way can, Far slide, End let);

    @JSFunctor
    public interface Way extends JSObject {
        boolean on(double pixels);
    }

    @JSFunctor
    public interface Text extends JSObject {
        void on(String text);
    }

    @JSBody(params = "tag", script = "return document.createElement(tag);")
    public static native JSObject make(String tag);

    @JSBody(params = {"e", "name", "value"}, script = "e.style.setProperty(name, value);")
    public static native void css(JSObject e, String name, String value);

    @JSBody(params = {"e", "name", "value"}, script = "if (value === null) e.removeAttribute(name); else e.setAttribute(name, value);")
    public static native void attr(JSObject e, String name, String value);

    @JSBody(params = {"e", "name", "value"}, script = "e[name] = value;")
    public static native void set(JSObject e, String name, String value);

    @JSBody(params = {"e", "name", "value"}, script = "e[name] = value;")
    public static native void set(JSObject e, String name, double value);

    @JSBody(params = {"e", "name", "value"}, script = "e[name] = value;")
    public static native void set(JSObject e, String name, boolean value);

    @JSBody(params = {"e", "name"}, script = "return String(e[name]);")
    public static native String get(JSObject e, String name);

    @JSBody(params = {"e", "name"}, script = "return +e[name] || 0;")
    public static native double num(JSObject e, String name);

    @JSBody(params = {"e", "name"}, script = "return !!e[name];")
    public static native boolean is(JSObject e, String name);

    @JSBody(params = {"e", "name", "on"}, script = "e.classList.toggle(name, on);")
    public static native void mark(JSObject e, String name, boolean on);

    @JSBody(params = {"parent", "child", "index"}, script = "parent.insertBefore(child, index < 0 ? null : parent.children[index] || null);")
    public static native void add(JSObject parent, JSObject child, int index);

    @JSBody(params = "e", script = "e.remove();")
    public static native void remove(JSObject e);

    /** schneller.py legt zwInside in app.js an. */
    @JSBody(script = "return globalThis.zwInside();")
    public static native boolean inside();

    @JSBody(params = {"e", "name", "h"}, script = "e.addEventListener(name, h);")
    public static native void on(JSObject e, String name, Event h);

    @JSBody(params = {"e", "h"}, script = "e.tabIndex = 0; e.onclick = function(v) { v.stopPropagation(); h(v); };"
            + "e.onkeydown = function(v) { if ((v.key === 'Enter' || v.key === ' ') && v.target === e) { v.preventDefault(); v.stopPropagation(); h(v); } };")
    public static native void click(JSObject e, Event h);

    @JSBody(params = "e", script = "e.onclick = function(v) { v.stopPropagation(); };")
    public static native void hush(JSObject e);

    @JSBody(params = "e", script = "e.onclick = null; e.onkeydown = null; e.removeAttribute('tabindex');")
    public static native void unclick(JSObject e);

    /** Alles bis zum Loslassen geht an dieses Element. */
    @JSBody(params = {"e", "v"}, script = "try { e.setPointerCapture(v.pointerId); } catch (x) {}")
    public static native void grab(JSObject e, JSObject v);

    /** Langes Drücken am Bildschirm oder die rechte Maustaste. */
    @JSBody(params = {"e", "h"}, script = "e.oncontextmenu = function(v) { v.preventDefault(); v.stopPropagation(); h(v); };")
    public static native void hold(JSObject e, Event h);

    @JSBody(params = "v", script = "v.preventDefault(); v.stopPropagation();")
    public static native void stop(JSObject v);

    @JSBody(params = {"e", "name"}, script = "e[name]();")
    public static native void call(JSObject e, String name);

    @JSBody(script = "return document.body;")
    public static native JSObject body();

    @JSBody(params = "id", script = "return document.getElementById(id);")
    public static native JSObject id(String id);

    @JSBody(params = {"r", "ms"}, script = "return setTimeout(r, ms);")
    public static native int later(Call r, double ms);

    @JSBody(params = "id", script = "clearTimeout(id);")
    public static native void cancel(int id);

    /** Ruft h, sobald das Element eine neue Breite hat. */
    @JSBody(params = {"e", "h"}, script = "var w = -1; new ResizeObserver(function() { var n = e.clientWidth; if (n !== w && n > 0) { w = n; h(); } }).observe(e);")
    public static native void sized(JSObject e, Call h);

    @JSBody(script = "return window.devicePixelRatio || 1;")
    public static native double ratio();

    @JSBody(script = "return innerWidth;")
    public static native int width();

    @JSBody(script = "return innerHeight;")
    public static native int height();

    @JSBody(script = "return performance.now();")
    public static native double now();

    @JSBody(script = "var l = new Intl.Locale(navigator.language || 'de').maximize(); return l.language + '-' + l.region;")
    public static native String language();

    @JSBody(params = "s", script = "console.log(s);")
    public static native void log(String s);

    @JSBody(params = "e", script = "return getComputedStyle(e).direction === 'rtl';")
    public static native boolean rtl(JSObject e);

    @JSBody(params = {"e", "x", "y", "smooth"}, script = "e.scrollTo({left: x, top: y, behavior: smooth ? 'smooth' : 'auto'});")
    public static native void scroll(JSObject e, int x, int y, boolean smooth);

    @JSBody(params = "ms", script = "return new Date(ms).getTimezoneOffset();")
    public static native int offset(double ms);

    @JSBody(script = "return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';")
    public static native String zone();

    @JSBody(params = "s", script = "return s.normalize('NFC');")
    public static native String nfc(String s);

    @JSBody(params = {"a", "b", "lang"}, script = "return a.localeCompare(b, lang);")
    public static native int compare(String a, String b, String lang);

    // ---------------------------------------------------------------- host.js

    @JSBody(params = "name", script = "var v = host.kept(name); return v === undefined ? null : v;")
    public static native String kept(String name);

    /** Läuft nach dem gerade laufenden Schritt, noch vor allem anderen. */
    @JSBody(params = "c", script = "Promise.resolve().then(c);")
    public static native void after(Call c);

    @JSBody(params = {"s", "what", "from"}, script = "return s.indexOf(what, from);")
    public static native int find(String s, String what, int from);

    @JSBody(params = "s", script = "return Number(s);")
    public static native double number(String s);

    /** Eine Einstellungsdatei lesen: je Wert Name, Art und Text. Eine Menge kommt als leerer Eintrag und danach Text für Text. */
    @JSBody(params = {"s", "to"}, script = "var o = JSON.parse(s); for (var k in o) { var v = o[k]; if (v[0] !== 't') to(k, v[0], v[1]); else { to(k, 't', null); for (var i = 1; i < v.length; i++) to(k, 't', v[i]); } }")
    static native void entries(String s, Entry to);

    @JSBody(params = "s", script = "return JSON.stringify(s);")
    static native String quote(String s);

    @JSFunctor
    interface Entry extends JSObject {
        void on(String key, String kind, String value);
    }

    /** k mal der Punkt (x, y) auf P-256, alles hexadezimal. */
    @JSBody(params = {"k", "x", "y"}, script = "return host.curve(k, x, y);")
    public static native String curve(String k, String x, String y);

    @JSBody(params = {"name", "value"}, script = "host.keep(name, value);")
    public static native void keep(String name, String value);

    @JSBody(params = "path", script = "var v = host.asset(path); return v;")
    private static native Int8Array assetBytes(String path);

    /** null = gibt es nicht. */
    public static byte[] asset(String path) {
        Int8Array a = assetBytes(path);
        return a == null ? null : bytes(a);
    }

    public static byte[] bytes(Int8Array a) {
        byte[] b = new byte[a.getLength()];
        for (int i = 0; i < b.length; i++) b[i] = a.get(i);
        return b;
    }

    public static Int8Array array(byte[] b) {
        Int8Array a = new Int8Array(b.length);
        for (int i = 0; i < b.length; i++) a.set(i, b[i]);
        return a;
    }

    /** Öffnet die Dateiauswahl. Ergebnis sind Adressen, je Zeile eine, leer = abgebrochen. */
    @JSBody(params = {"type", "many", "keep", "done"}, script = "host.pick(type, many, keep, done);")
    public static native void pick(String type, boolean many, boolean keep, Text done);

    @JSBody(params = {"name", "type", "done"}, script = "host.create(name, type, done);")
    public static native void create(String name, String type, Text done);

    @JSBody(params = "done", script = "host.folder(done);")
    public static native void folder(Text done);

    @JSBody(params = "uri", script = "return host.fileName(uri);")
    public static native String fileName(String uri);

    /** Was beim Auswählen schon gelesen wurde, sonst null. */
    @JSBody(params = "uri", script = "host.fresh(uri);")
    public static native void fresh(String uri);

    @JSBody(params = "uri", script = "return host.ready(uri);")
    private static native Int8Array ready(String uri);

    public static byte[] picked(String uri) {
        Int8Array a = ready(uri);
        return a == null ? null : bytes(a);
    }

    @JSFunctor
    interface Read extends JSObject {
        void done(Int8Array data);
    }

    @JSBody(params = {"uri", "done"}, script = "host.read(uri).then(done, function() { done(null); });")
    private static native void read(String uri, Read done);

    /** Wartet. Nur in einem eigenen Thread aufrufen. null = nicht erreichbar. */
    @Async
    public static native byte[] read(String uri);

    private static void read(String uri, AsyncCallback<byte[]> done) {
        read(uri, (Read) a -> done.complete(a == null ? null : bytes(a)));
    }

    @JSFunctor
    public interface Done extends JSObject {
        void done(boolean ok);
    }

    @JSBody(params = {"uri", "data", "done"}, script = "host.write(uri, data).then(function() { done(true); }, function() { done(false); });")
    private static native void write(String uri, Int8Array data, Done done);

    /** Speichert im Hintergrund. */
    public static void write(String uri, byte[] data) {
        write(uri, array(data), ok -> {});
    }

    /** Wartet auf das Speichern. Nur in einem eigenen Thread aufrufen. */
    @Async
    public static native boolean store(String uri, byte[] data);

    private static void store(String uri, byte[] data, AsyncCallback<Boolean> done) {
        write(uri, array(data), done::complete);
    }

    @JSFunctor
    interface Bytes extends JSObject {
        void done(Int8Array data);
    }

    @JSBody(params = {"model", "gray", "w", "h", "mode", "done"}, script = "host.ocr(model, gray, w, h, mode).then(done, function(e) { console.log(e); done(null); });")
    private static native void ocr(Int8Array model, Int8Array gray, int w, int h, int mode, Bytes done);

    /** Texterkennung. Wartet, nur in einem eigenen Thread aufrufen. */
    @Async
    public static native byte[] ocr(byte[] model, byte[] gray, int w, int h, int mode);

    private static void ocr(byte[] model, byte[] gray, int w, int h, int mode, AsyncCallback<byte[]> done) {
        ocr(array(model), array(gray), w, h, mode, (Bytes) a -> done.complete(a == null ? null : bytes(a)));
    }

    /** Hängt Töne an eine Datei an, die download am Ende speichert. */
    @JSBody(params = {"name", "part"}, script = "host.append(name, part);")
    private static native void append(String name, Int8Array part);

    public static void append(String name, byte[] part) {
        append(name, array(part));
    }

    /** type leer = verwerfen. */
    @JSBody(params = {"name", "type"}, script = "host.finish(name, type);")
    public static native void finish(String name, String type);

    @JSBody(params = "uri", script = "host.erase(uri);")
    public static native void erase(String uri);

    @JSBody(script = "return host.system();")
    public static native String system();

    @JSBody(script = "return !document.querySelector('.veil');")
    public static native boolean alone();

    @JSBody(script = "return document.hasFocus();")
    public static native boolean focused();

    @JSBody(script = "return !!window.Notification && Notification.permission === 'granted';")
    public static native boolean canNotify();

    @JSBody(script = "if (window.Notification && Notification.permission === 'default') Notification.requestPermission();")
    public static native void askNotify();

    @JSBody(script = "return host.microphone;")
    public static native boolean microphone();

    @JSBody(params = "done", script = "host.askMicrophone(done);")
    public static native void askMicrophone(Done done);

    /** Ob der Browser Sprache in Text umwandeln kann. */
    @JSBody(script = "return host.hears();")
    public static native boolean hears();

    @JSFunctor
    public interface Heard extends JSObject {
        void text(String s);
    }

    /** Schreibt mit, bis deaf es beendet. */
    @JSBody(params = {"lang", "live", "over"}, script = "return host.scribe(lang, live, over);")
    public static native JSObject scribe(String lang, Text live, Call over);

    /** heard bekommt den Text, leer = nichts gehört, null = geht hier nicht. */
    @JSBody(params = {"lang", "heard"}, script = "return host.listen(lang, heard);")
    public static native JSObject listen(String lang, Heard heard);

    /** Hört auf zuzuhören, das bis dahin Gesagte kommt noch an. */
    @JSBody(params = "ear", script = "if (ear) ear.stop();")
    public static native void deaf(JSObject ear);

    /** Abstand vom Rand des Fensters. */
    @JSBody(params = {"e", "side"}, script = "return e.getBoundingClientRect()[side];")
    public static native double place(JSObject e, String side);

    /** Setzt die Eingabe auf das erste Feld eines Dialogs, sonst auf den Dialog selbst. */
    @JSBody(params = "e", script = "var f = e.querySelector('textarea, input'); if (f && matchMedia('(pointer: fine)').matches) f.focus(); else { e.tabIndex = -1; e.focus(); }")
    public static native void first(JSObject e);

    @JSBody(params = "uri", script = "host.forget(uri);")
    public static native void forget(String uri);

    @JSBody(params = {"dir", "name", "type"}, script = "return host.child(dir, name, type);")
    public static native String child(String dir, String name, String type);

    @JSBody(params = {"title", "text"}, script = "host.share(title, text);")
    public static native void share(String title, String text);

    @JSBody(params = {"name", "type", "data"}, script = "host.download(name, type, data);")
    private static native void download(String name, String type, Int8Array data);

    @JSBody(params = {"name", "type", "data"}, script = "host.shareFile(name, type, data);")
    private static native void shareFile(String name, String type, Int8Array data);

    public static void shareFile(String name, String type, byte[] data) {
        shareFile(name, type, array(data));
    }

    @JSBody(params = {"name", "type", "data"}, script = "host.pack.push(new File([data], name, {type: type}));")
    private static native void pack(String name, String type, Int8Array data);

    /** Sammelt Dateien, die sharePack zusammen mit einem Text verschickt. */
    public static void pack(String name, String type, byte[] data) {
        pack(name, type, array(data));
    }

    @JSBody(params = {"title", "text"}, script = "host.sharePack(title, text);")
    public static native void sharePack(String title, String text);

    /** Zeigt ein Video von GitHub über der Seite, geladen wird es erst jetzt. */
    @JSBody(params = {"url", "close", "title", "failed"}, script = "host.film(url, close, title, failed);")
    public static native void film(String url, String close, String title, String failed);

    public static void download(String name, String type, byte[] data) {
        download(name, type, array(data));
    }

    @JSBody(params = "url", script = "host.open(url);")
    public static native void open(String url);

    @JSBody(params = "text", script = "host.copy(text);")
    public static native void copy(String text);

    @JSBody(params = {"title", "text", "tag", "click"}, script = "host.notify(title, text, tag, click);")
    public static native void notify(String title, String text, String tag, Call click);

    @JSBody(params = "tag", script = "host.unnotify(tag);")
    public static native void unnotify(String tag);

    // ---------------------------------------------------------------- Dateien der App

    @JSBody(script = "return host.paths();")
    public static native String paths();

    @JSBody(params = "path", script = "return host.load(path);")
    private static native Int8Array loadBytes(String path);

    public static byte[] load(String path) {
        Int8Array a = loadBytes(path);
        return a == null ? null : bytes(a);
    }

    @JSBody(params = {"path", "data"}, script = "host.save(path, data);")
    private static native void save(String path, Int8Array data);

    public static void save(String path, byte[] data) {
        save(path, data == null ? null : array(data));
    }

    @JSBody(params = {"data", "type"}, script = "return URL.createObjectURL(new Blob([data], {type: type}));")
    private static native String url(Int8Array data, String type);

    public static String url(byte[] data, String type) {
        return url(array(data), type);
    }

    @JSBody(params = "r", script = "window.addEventListener('pagehide', r);")
    public static native void leaving(Call r);

    @JSBody(params = "r", script = "host.back = r;")
    public static native void back(Call r);

    /** Meldet, dass etwas in diesem Browser nicht geht, siehe BrowserForm. */
    @JSBody(params = "r", script = "host.limits = r;")
    public static native void limits(Call r);

    @JSBody(script = "return !!navigator.brave;")
    public static native boolean brave();

    /** Texte für host.js in der Sprache der App. */
    @JSBody(params = {"allow", "yes", "copied"}, script = "host.words = {allow: allow, yes: yes, copied: copied};")
    public static native void words(String allow, String yes, String copied);

    /** Wie ein Update hier ankommt: gar nicht, als Windows-Programm, über die gemerkte oder erst noch gewählte eigene Datei, als Download. */
    public static final int NEVER = 0, WINDOWS = 1, KNOWN = 2, CHOOSE = 3, DOWNLOAD = 4;

    @JSBody(script = "return host.updates();")
    public static native int updates();

    /** Der Name der Datei, mit der die App offen ist. */
    @JSBody(script = "return host.self();")
    public static native String self();

    /** Meldet den Namen des neuesten Releases, ohne Antwort leer. */
    @JSBody(params = "done", script = "host.latest(done);")
    public static native void latest(Text done);

    /** Meldet „load“, sobald das Laden beginnt, danach „done“, „stopped“, „other“ oder „failed“. */
    @JSBody(params = "done", script = "host.update(done);")
    public static native void update(Text done);

    @JSBody(script = "return host.place();")
    public static native int place();

    @JSBody(script = "return host.apple;")
    public static native boolean apple();

    @JSBody(script = "host.install();")
    public static native void install();

    @JSBody(script = "return navigator.onLine !== false;")
    public static native boolean online();

    /** Ob sich gewählte Dateien merken und wieder beschreiben lassen. */
    @JSBody(script = "return host.real;")
    public static native boolean keeps();

    @JSFunctor
    public interface Page extends JSObject {
        void open(int n);
    }

    /** Öffnet eine Seite von außen, zum Beispiel aus dem Menü des Fensters unter Windows. */
    @JSBody(params = "p", script = "host.page = p;")
    public static native void pages(Page p);

    /** Meldet 1, wenn das Fenster verdeckt oder im Hintergrund ist, sonst 0. */
    @JSBody(params = "p", script = "document.addEventListener('visibilitychange', function() { p(document.hidden ? 1 : 0); });")
    public static native void hidden(Page p);

    @JSBody(params = {"on", "r"}, script = "host.window = r;")
    public static native void focus(boolean on, Call r);

    @JSBody(params = "rtl", script = "document.documentElement.dir = rtl ? 'rtl' : 'ltr';")
    public static native void direction(boolean rtl);

    /** Vollbild: ob es geht, umschalten und bei jeder Änderung Bescheid bekommen. */
    @JSBody(script = "return host.wide.can();")
    public static native boolean wide();

    @JSBody(script = "host.wide.turn();")
    public static native void turnWide();

    @JSBody(params = "r", script = "host.wide.tell = r; r(host.wide.on() ? 1 : 0);")
    public static native void onWide(Page r);

    @JSBody(script = "location.reload();")
    public static native void reload();
}
