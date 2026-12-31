package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

/** Beta: verschickt und holt Post zwischen Familie und Organisation, siehe Post. Netz im Hintergrund, Einträge ändert nur die Oberfläche. Zugänge und Ausgang liegen nur auf diesem Gerät. */
final class Mail {
    private static final long HOUR = 3_600_000L, AGAIN = 6 * HOUR, RETRY = HOUR / 4, RESEND = 24 * HOUR;
    private static final String FOLLOW = "mail";
    private static boolean busy;

    private Mail() {}

    /** Im Browser gibt es keinen dieser Wege. */
    static boolean can() {
        return Http.can();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FOLLOW, Context.MODE_PRIVATE);
    }

    private static JSONObject read(Context c, String key) {
        return Place.json(prefs(c).getString(key, ""));
    }

    private static void write(Context c, String key, JSONObject o) {
        prefs(c).edit().putString(key, o.toString()).apply();
    }

    /** Läuft auf der Oberfläche, wartet hier auf das Ergebnis. */
    private static <R> R there(MainActivity a, Callable<R> task) throws Exception {
        Object[] out = new Object[1];
        Exception[] bad = new Exception[1];
        boolean[] done = {false};
        a.handler.post(() -> {
            synchronized (done) {
                try {
                    out[0] = task.call();
                } catch (Exception e) {
                    bad[0] = e;
                }
                done[0] = true;
                done.notifyAll();
            }
        });
        synchronized (done) {
            while (!done[0]) done.wait();
        }
        if (bad[0] != null) throw bad[0];
        @SuppressWarnings("unchecked") R r = (R) out[0];
        return r;
    }

    // ---------------------------------------------------------------- Familie: Ausgang

    private static String key(int f, String link) {
        return "f" + f + ":" + link;
    }

    static void add(Context c, int f, String link, JSONObject data) {
        JSONObject o = read(c, key(f, link));
        JSONArray a = o.optJSONArray("out");
        Place.put(o, "out", (a == null ? new JSONArray() : a).put(Post.mail(data)));
        write(c, key(f, link), o);
    }

    /** Wie viele Briefe noch auf den Versand oder die Bestätigung warten. */
    static int waiting(Context c, int f, String link) {
        JSONArray a = read(c, key(f, link)).optJSONArray("out");
        return a == null ? 0 : a.length();
    }

    static long last(Context c, int f, String link) {
        return read(c, key(f, link)).optLong("last");
    }

    /** Verbindung weg oder Post abgeschaltet. */
    static void forget(Context c, int f, String link) {
        Matrix m = matrix(read(c, key(f, link)));
        prefs(c).edit().remove(key(f, link)).apply();
        logout(m);
    }

    private static void logout(Matrix m) {
        if (m != null) new Thread(() -> {
            try {
                m.logout();
            } catch (IOException e) {
                // Dann läuft die Anmeldung auf dem Server irgendwann ab.
            }
        }).start();
    }

    private static Matrix matrix(JSONObject o) {
        return o.optString("token").isEmpty() ? null : new Matrix(o.optString("url"), o.optString("user"), o.optString("token"));
    }

    static String account(Context c, int f, String link) {
        return read(c, key(f, link)).optString("user");
    }

    static void account(Context c, int f, String link, Matrix m) {
        JSONObject o = read(c, key(f, link));
        put(o, m);
        o.remove("room");
        o.remove("since");
        write(c, key(f, link), o);
    }

    private static void put(JSONObject o, Matrix m) {
        Place.put(Place.put(Place.put(o, "url", m.url), "user", m.user), "token", m.token);
    }

    /** Ob es ohne weitere Einrichtung losgehen kann. Matrix braucht noch das Konto der Familie. */
    static boolean ready(Context c, int f, Thing link) {
        JSONObject way = Post.way(link);
        return can() && Post.agreed(link) && (Post.cloud(way) || !Post.onion(way).isEmpty() && Tor.can() || !Post.matrix(way).isEmpty() && !account(c, f, link.id).isEmpty());
    }

    /** Was beim Verschicken und Holen herauskam. */
    static final class Report {
        int sent, letters, refused;
        /** laid = liegt zum Abholen bereit, das Gerät der Einrichtung hat es noch nicht gelesen. */
        boolean laid, unknown, failed;
    }

    /** Im Hintergrund. Nimmt den ersten Weg, der klappt: Cloud, dann die direkte Leitung, dann Matrix. */
    private static Report post(MainActivity a, int f, String id, java.util.function.Consumer<String> say) {
        Report r = new Report();
        r.failed = true;
        try {
            Thing link = Place.find(there(a, () -> new Store(a, f)).things, id);
            if (link == null || !ready(a, f, link)) return r;
            JSONObject way = Post.way(link);
            if (Post.cloud(way)) try {
                say.accept(T.t("Cloud der Einrichtung …"));
                cloud(a, f, link, r);
            } catch (IOException e) {
                r.failed = true;
            }
            if (r.failed && !Post.onion(way).isEmpty() && Tor.can()) try {
                List<JSONObject> out = out(a, f, id, 0);
                byte[] raw = there(a, () -> Post.pack(new Store(a, f).things, link, out));
                byte[] back = Tor.ask(a, Post.onion(way), raw, n -> say.accept(n < 100 ? T.t("Direkte Leitung wird aufgebaut: {0} %", n) : T.t("Das Gerät der Einrichtung wird gesucht …")));
                take(a, f, id, back, r);
                r.failed = false;
            } catch (IOException e) {
                r.failed = true;
            }
            if (r.failed && !Post.matrix(way).isEmpty() && !account(a, f, id).isEmpty()) {
                say.accept(T.t("Matrix-Server …"));
                room(a, f, link, r);
            }
        } catch (Exception e) {
            r.failed = true;
        }
        if (!r.failed) {
            JSONObject o = read(a, key(f, id));
            write(a, key(f, id), Place.put(o, "last", System.currentTimeMillis()));
        }
        return r;
    }

    /** older = nur Briefe, die noch nie oder vor so langer Zeit verschickt wurden, 0 = alle. */
    private static List<JSONObject> out(Context c, int f, String link, long older) {
        List<JSONObject> l = new ArrayList<>();
        JSONArray all = read(c, key(f, link)).optJSONArray("out");
        for (int i = 0; all != null && i < all.length(); i++) if (all.optJSONObject(i) != null && (older == 0 || all.optJSONObject(i).optLong("sent") < System.currentTimeMillis() - older)) l.add(all.optJSONObject(i));
        return l;
    }

    /** ids sind erledigt. sent = nur als verschickt merken. */
    private static void done(Context c, int f, String link, java.util.Collection<String> ids, boolean sent) {
        JSONObject o = read(c, key(f, link));
        JSONArray all = o.optJSONArray("out"), left = new JSONArray();
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject x = all.optJSONObject(i);
            if (x == null || ids.contains(x.optString("id")) && !sent) continue;
            left.put(ids.contains(x.optString("id")) ? Place.put(x, "sent", System.currentTimeMillis()) : x);
        }
        write(c, key(f, link), Place.put(o, "out", left));
    }

    private static List<String> ids(List<JSONObject> l) {
        List<String> ids = new ArrayList<>();
        for (JSONObject o : l) ids.add(o.optString("id"));
        return ids;
    }

    /** Eine Antwort des Geräts der Einrichtung. */
    private static void take(MainActivity a, int f, String link, byte[] raw, Report r) throws Exception {
        there(a, () -> {
            Store s = new Store(a, f);
            Thing t = Place.find(s.things, link);
            if (t == null) return null;
            String before = t.log;
            Post.News n = Post.unpack(s.things, t, raw, System.currentTimeMillis());
            r.sent += n.got.size();
            r.refused += n.refused.size();
            r.letters += n.letters.size();
            r.unknown |= n.unknown;
            if (!n.letters.isEmpty() || !before.equals(t.log)) a.changed(s);
            List<String> gone = new ArrayList<>(n.got);
            gone.addAll(n.refused);
            done(a, f, link, gone, false);
            return null;
        });
    }

    private static void cloud(MainActivity a, int f, Thing link, Report r) throws Exception {
        JSONObject way = Post.way(link);
        List<JSONObject> out = out(a, f, link.id, 0);
        Cloud from = Cloud.shared(way.optString("url"), way.optString("out"));
        if (!out.isEmpty()) {
            byte[] raw = there(a, () -> Post.pack(new Store(a, f).things, link, out));
            Cloud.shared(way.optString("url"), way.optString("in")).put("", Post.letter(), raw);
            done(a, f, link.id, ids(out), false);
            r.sent = out.size();
            r.laid = true;
        }
        r.failed = false;
        Set<String> seen = new HashSet<>(), here = new HashSet<>();
        JSONArray old = read(a, key(f, link.id)).optJSONArray("seen");
        for (int i = 0; old != null && i < old.length(); i++) seen.add(old.optString(i));
        List<byte[]> fresh = new ArrayList<>();
        for (Cloud.Entry e : from.list("")) {
            if (!Post.mine(e.name, link)) continue;
            here.add(e.name);
            if (!seen.contains(e.name) && e.size <= Post.MOST) fresh.add(from.get("", e.name));
        }
        if (!fresh.isEmpty()) there(a, () -> {
            Store s = new Store(a, f);
            Thing t = Place.find(s.things, link.id);
            if (t == null) return null;
            boolean changed = false;
            for (byte[] b : fresh) try {
                String before = t.log;
                boolean letter = Post.fetched(s.things, t, b, System.currentTimeMillis()) != null;
                if (letter) r.letters++;
                changed |= letter || !before.equals(t.log);
            } catch (Pact.Wrong e) {
                // Für andere Familien.
            }
            if (changed) a.changed(s);
            return null;
        });
        write(a, key(f, link.id), Place.put(read(a, key(f, link.id)), "seen", new JSONArray(here)));
    }

    private static void room(MainActivity a, int f, Thing link, Report r) throws Exception {
        String k = key(f, link.id), other = Post.matrix(Post.way(link));
        JSONObject o = read(a, k);
        Matrix m = matrix(o);
        if (o.optString("room").isEmpty() || !o.optString("to").equals(other)) {
            Place.put(Place.put(o, "room", m.room(other)), "to", other);
            write(a, k, o);
        }
        List<JSONObject> out = out(a, f, link.id, RESEND);
        // Auch ohne Briefe einmal am Tag fragen, dann kommen Dokumente nach, die verloren gingen.
        boolean ask = !out.isEmpty() || o.optLong("asked") < System.currentTimeMillis() - RESEND;
        if (ask) {
            m.send(o.optString("room"), there(a, () -> Post.pack(new Store(a, f).things, link, out)));
            done(a, f, link.id, ids(out), true);
            write(a, k, Place.put(read(a, k), "asked", System.currentTimeMillis()));
            r.laid = !out.isEmpty();
            r.sent = out.size();
        }
        r.failed = false;
        Matrix.News n = m.sync(o.optString("since"), ask ? 8_000 : 0);
        for (Matrix.Letter l : n.letters) {
            if (!l.room.equals(o.optString("room"))) continue;
            try {
                Report x = new Report();
                take(a, f, link.id, m.open(l), x);
                r.letters += x.letters;
                r.refused += x.refused;
                r.unknown |= x.unknown;
                if (x.sent > 0) r.laid = false;
                m.erase(l);
            } catch (Pact.Wrong e) {
                // Nicht für uns.
            }
        }
        write(a, k, Place.put(read(a, k), "since", n.next));
    }

    /** Mit Fenster und Ergebnis. */
    static void run(MainActivity a, int f, String link) {
        TextView text = Ui.text(a, T.t("Einen Moment …"), 16, Ui.TEXT);
        LinearLayout box = a.life.form();
        box.addView(text);
        AlertDialog d = new Popup(a).setTitle(T.t("Post von zu Hause")).setView(box).setPositiveButton(T.t("Im Hintergrund weiter"), null).show();
        if (busy) {
            text.setText(T.t("Die App ist gerade schon dabei. Bitte versuche es gleich noch einmal."));
            return;
        }
        busy = true;
        new Thread(() -> {
            Report r = post(a, f, link, s -> a.handler.post(() -> text.setText(s)));
            a.handler.post(() -> {
                busy = false;
                if (a.isDestroyed()) return;
                a.render();
                String s = told(r);
                if (d.isShowing()) {
                    text.setText(s);
                    d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Gut"));
                } else a.toast(s);
            });
        }).start();
    }

    private static String told(Report r) {
        if (r.failed) return T.t("Die Einrichtung ist gerade nicht erreichbar. Dein Brief wartet hier, die App versucht es später noch einmal. Vor Ort geht es immer per QR-Code.");
        if (r.unknown) return T.t("Die Einrichtung kennt euch noch nicht. Zeigt eure Angaben bitte einmal vor Ort als QR-Code, danach geht es auch von zu Hause.");
        List<String> l = new ArrayList<>();
        if (r.sent > 0) l.add(r.laid ? T.t("Verschickt: {0}. Es liegt verschlüsselt bereit, bis die Einrichtung es abholt.", r.sent) : T.t("Angekommen: {0}", r.sent));
        if (r.refused > 0) l.add(T.t("Nicht angenommen: {0}. Das Dokument gibt es dort nicht mehr, oder es fehlt ein zweiter Admin.", r.refused));
        l.add(r.letters > 0 ? T.t("Neue Dokumente: {0}", r.letters) : T.t("Keine neuen Dokumente."));
        return String.join("\n\n", l);
    }

    // ---------------------------------------------------------------- Von selbst

    /** Beim Öffnen der App, höchstens alle paar Stunden. */
    static void idle(MainActivity a) {
        if (!can() || busy) return;
        long now = System.currentTimeMillis();
        List<Object[]> todo = new ArrayList<>();
        for (int f : Homes.ids(a)) {
            if (Homes.org(a) == f || Sync.role(a, f) != Role.PARENT) continue;
            for (Thing t : Life.of(new Store(a, f).things, Thing.LINK)) {
                long tried = read(a, key(f, t.id)).optLong("tried");
                if (ready(a, f, t) && now - tried > (waiting(a, f, t.id) > 0 ? RETRY : AGAIN)) todo.add(new Object[] {f, t.id});
            }
        }
        boolean org = Homes.org(a) >= 0 && serves(a) && now - prefs(a).getLong("tried", 0) > RETRY;
        if (todo.isEmpty() && !org) return;
        busy = true;
        new Thread(() -> {
            int n = 0;
            for (Object[] x : todo) {
                write(a, key((int) x[0], (String) x[1]), Place.put(read(a, key((int) x[0], (String) x[1])), "tried", now));
                n += post(a, (int) x[0], (String) x[1], s -> {}).letters;
            }
            int got = org ? collect(a) : 0, letters = n;
            a.handler.post(() -> {
                busy = false;
                if (a.isDestroyed() || letters == 0 && got <= 0) return;
                if (!a.typing()) a.render();
                a.toast(letters > 0 ? T.t("Neue Dokumente von Kita oder Schule: {0}", letters) : T.t("Neue Post von Familien: {0}", got));
            });
        }).start();
    }

    // ---------------------------------------------------------------- Organisation

    private static final String CLOUD = "cloud", MATRIX = "matrix", HOST = "host";

    /** Ob dieses Gerät die Post für die Organisation holt. */
    static boolean serves(Context c) {
        return prefs(c).contains(CLOUD) || prefs(c).contains(MATRIX);
    }

    static boolean hosts(Context c) {
        return prefs(c).getBoolean(HOST, false);
    }

    static void hosts(Context c, boolean on) {
        prefs(c).edit().putBoolean(HOST, on).apply();
    }

    /** Im Hintergrund: meldet an, legt die Ordner an. Rückgabe wie Cloud.prepare. */
    static String[] cloud(Context c, String url, String user, String password) throws IOException {
        String[] t = Cloud.owner(url, user, password).prepare();
        write(c, CLOUD, Place.put(Place.put(Place.put(new JSONObject(), "url", url), "user", user), "pass", password));
        return t;
    }

    private static Cloud owner(Context c) {
        JSONObject o = read(c, CLOUD);
        return prefs(c).contains(CLOUD) ? Cloud.owner(o.optString("url"), o.optString("user"), o.optString("pass")) : null;
    }

    /** Schaltet die Cloud ab und löscht dort die Ordner. */
    static void uncloud(Context c) {
        Cloud own = owner(c);
        prefs(c).edit().remove(CLOUD).apply();
        if (own != null) new Thread(() -> {
            try {
                own.drop();
            } catch (IOException e) {
                // Der Hinweis im Fenster nennt den Ordner.
            }
        }).start();
    }

    static void matrix(Context c, Matrix m) {
        JSONObject o = new JSONObject();
        put(o, m);
        write(c, MATRIX, o);
    }

    static void unmatrix(Context c) {
        Matrix m = matrix(read(c, MATRIX));
        prefs(c).edit().remove(MATRIX).apply();
        logout(m);
    }

    /** Die Organisation ist von diesem Gerät weg. */
    static void close(Context c) {
        logout(matrix(read(c, MATRIX)));
        prefs(c).edit().remove(CLOUD).remove(MATRIX).remove(HOST).remove("tried").apply();
        if (Tor.can()) new Thread(() -> Tor.forget(c)).start();
    }

    /** Ein Brief auf der Oberfläche. null = nicht lesbar. */
    private static Post.Served serve(MainActivity a, byte[] raw, boolean answer) throws Exception {
        return there(a, () -> {
            try {
                return a.place.serve(raw, answer);
            } catch (Pact.Wrong e) {
                return null;
            }
        });
    }

    /** Im Hintergrund: holt Briefe und legt Dokumente bereit. Wie viele Briefe etwas geändert haben, -1 = ein Weg ging nicht. */
    static int collect(MainActivity a) {
        int n = 0;
        boolean bad = false;
        prefs(a).edit().putLong("tried", System.currentTimeMillis()).apply();
        Cloud own = owner(a);
        if (own != null) try {
            for (Cloud.Entry e : own.list(Cloud.IN)) {
                boolean old = e.at < System.currentTimeMillis() - Post.WAIT;
                Post.Served s = Post.letter(e.name) && e.size <= Post.MOST ? serve(a, own.get(Cloud.IN, e.name), false) : null;
                if (s != null && s.changed()) n++;
                if (s == null || !s.wait || old) own.delete(Cloud.IN, e.name);
            }
            Map<String, Post.Stack> want = new LinkedHashMap<>();
            List<Thing> things = there(a, () -> a.place.things(want));
            for (Cloud.Entry e : own.list(Cloud.OUT)) if (Post.stack(e.name) && want.remove(e.name) == null) own.delete(Cloud.OUT, e.name);
            for (Map.Entry<String, Post.Stack> x : want.entrySet()) own.put(Cloud.OUT, x.getKey(), Post.seal(things, x.getValue()));
        } catch (Exception e) {
            bad = true;
        }
        JSONObject o = read(a, MATRIX);
        Matrix m = matrix(o);
        if (m != null) try {
            n += rooms(a, m, o);
        } catch (Exception e) {
            bad = true;
        }
        return bad && n == 0 ? -1 : n;
    }

    private static int rooms(MainActivity a, Matrix m, JSONObject o) throws Exception {
        int n = 0;
        JSONObject rooms = o.optJSONObject("rooms") == null ? new JSONObject() : o.optJSONObject("rooms");
        for (int turn = 0; turn < 2; turn++) {
            Matrix.News news = m.sync(o.optString("since"), 0);
            for (Matrix.Letter l : news.letters) {
                Post.Served s = serve(a, m.open(l), true);
                if (s != null) {
                    if (s.changed()) n++;
                    m.send(l.room, s.reply);
                    if (!s.family.isEmpty()) Place.put(rooms, l.room, Place.put(Place.put(new JSONObject(), "f", s.family), "have", s.have));
                }
                m.erase(l);
            }
            Place.put(Place.put(o, "since", news.next), "rooms", rooms);
            write(a, MATRIX, o);
            for (String r : news.invited) try {
                m.join(r);
            } catch (Http.Failed e) {
                // Die Einladung gilt nicht mehr.
            }
            if (news.invited.isEmpty()) break;
        }
        // Neue Dokumente gehen ohne neue Frage hinaus.
        List<Thing> things = there(a, () -> a.place.things(null));
        for (Iterator<String> i = rooms.keys(); i.hasNext(); ) {
            String r = i.next();
            JSONObject x = rooms.optJSONObject(r);
            byte[] b = Post.push(things, x.optString("f"), x.optJSONObject("have"), System.currentTimeMillis());
            if (b != null) m.send(r, b);
        }
        write(a, MATRIX, o);
        return n;
    }

    /** Holt die Post jetzt, mit Ergebnis. */
    static void fetch(MainActivity a) {
        if (busy) {
            a.toast(T.t("Die App ist gerade schon dabei. Bitte versuche es gleich noch einmal."));
            return;
        }
        busy = true;
        Handover.work(a, () -> collect(a), n -> {
            busy = false;
            a.render();
            a.toast(n == null || n < 0 ? T.t("Die Post ließ sich nicht holen. Ist das Gerät online und stimmt der Zugang noch?") : n == 0 ? T.t("Keine neue Post. Eure Dokumente liegen bereit.") : T.t("Neue Post von Familien: {0}", n));
        });
    }

    // ---------------------------------------------------------------- Briefkasten

    private static final long EVERY = 10 * 60_000;

    /** Solange dieses Fenster offen ist, erreichen Familien das Gerät. Ein Dienst im Hintergrund ist das mit Absicht nicht. */
    static void host(MainActivity a) {
        LinearLayout box = a.life.form();
        TextView state = Ui.text(a, T.t("Direkte Leitung wird aufgebaut: {0} %", 0), 18, Ui.TEXT), count = Ui.text(a, "", 15, Ui.DIM);
        box.addView(state);
        box.addView(count, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Lasst das Gerät am Strom, im WLAN und dieses Fenster offen. Der Bildschirm bleibt an und wird dunkler. Schließt ihr das Fenster oder wechselt ihr die App, ist der Briefkasten zu, und Briefe warten auf den Handys der Familien."), 14, Ui.DIM), Ui.full(a, 14));
        AlertDialog d = new Popup(a).setTitle("📮 " + T.t("Briefkasten")).setView(box).setPositiveButton(T.t("Briefkasten schließen"), null).setCancelable(false).show();
        if (d.getWindow() != null) {
            d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowManager.LayoutParams p = d.getWindow().getAttributes();
            p.screenBrightness = 0.08f;
            d.getWindow().setAttributes(p);
        }
        int[] n = {0, 0};
        String[] bad = {""};
        long[] next = {System.currentTimeMillis()};
        Runnable[] step = new Runnable[1];
        step[0] = () -> {
            if (a.isDestroyed() || !d.isShowing()) return;
            int s = Tor.state();
            state.setText(!bad[0].isEmpty() ? bad[0] : s == 100 ? "✓ " + T.t("Erreichbar für Familien") : T.t("Direkte Leitung wird aufgebaut: {0} %", Math.max(0, s)));
            count.setText(T.t("Besuche: {0}, neue Briefe: {1}", n[0], n[1]));
            if (serves(a) && !busy && System.currentTimeMillis() >= next[0]) {
                next[0] = System.currentTimeMillis() + EVERY;
                busy = true;
                new Thread(() -> {
                    int got = collect(a);
                    a.handler.post(() -> {
                        busy = false;
                        n[1] += Math.max(0, got);
                    });
                }).start();
            }
            a.handler.postDelayed(step[0], 1000);
        };
        step[0].run();
        d.setOnDismissListener(x -> {
            new Thread(Tor::halt).start();
            if (!a.isDestroyed()) a.render();
        });
        new Thread(() -> {
            try {
                String address = Tor.serve(a, raw -> {
                    Post.Served s = serve(a, raw, true);
                    if (s == null) return null;
                    a.handler.post(() -> {
                        n[0]++;
                        if (s.changed()) n[1]++;
                    });
                    return s.reply;
                });
                a.handler.post(() -> {
                    if (d.isShowing()) a.place.onion(address);
                    else new Thread(Tor::halt).start();
                });
            } catch (IOException | RuntimeException e) {
                a.handler.post(() -> bad[0] = T.t("Die direkte Leitung ließ sich nicht starten. Schließt das Fenster und versucht es noch einmal."));
            }
        }).start();
    }

    /** Fragt nach Konto und Passwort und meldet im Hintergrund an. */
    static void login(MainActivity a, String title, String about, java.util.function.Consumer<Matrix> done) {
        LinearLayout box = a.life.form();
        EditText user = a.field(T.t("Matrix-Adresse, zum Beispiel @name:schule.de"), ""), pass = a.field(T.t("Passwort"), "");
        user.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(Ui.text(a, about, 15, Ui.TEXT));
        box.addView(user, Ui.full(a, 12));
        box.addView(pass, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Das Passwort geht nur an diesen Server und wird nicht gespeichert."), 14, Ui.DIM), Ui.full(a, 6));
        AlertDialog d = a.life.show(title, box, () -> {}, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Anmelden"));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = LifePage.get(user), word = pass.getText().toString();
            if (!Matrix.valid(name) || word.isEmpty()) {
                a.toast(T.t("Bitte gib die ganze Matrix-Adresse und das Passwort ein."));
                return;
            }
            int[] status = {0};
            Handover.work(a, () -> {
                try {
                    return Matrix.login(name, word);
                } catch (Http.Failed e) {
                    status[0] = e.status;
                    return null;
                }
            }, m -> {
                if (m == null) {
                    a.toast(status[0] == 403 ? T.t("Adresse oder Passwort stimmen nicht.") : T.t("Der Server antwortet nicht oder erlaubt keine Anmeldung mit Passwort."));
                    return;
                }
                d.dismiss();
                done.accept(m);
            });
        });
    }
}
