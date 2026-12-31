package app.zwergentakt;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.zxing.common.BitMatrix;

import java.util.function.Consumer;

/** Zeigt die verschlüsselten QR-Codes nacheinander an und verteilt Gelesenes an die richtige Seite. Dieselben Briefe gehen auf Wunsch auch von zu Hause, siehe Mail. */
final class Handover {
    static final int ASK = 77, CALM = 1500, QUICK = 700, RUSH = 250;
    /** Vom Scanner. Für die übliche Übergabe zwischen zwei Seiten sind viele Codes zu groß. */
    static String taken = "";

    private Handover() {}

    /** Kein Knopf zum Teilen, mit Absicht. */
    static void show(MainActivity a, String title, String text, Frames.Strip codes) {
        show(a, title, text, codes, "", null);
    }

    /** next: ein Knopf für den nächsten Schritt, null = ohne. */
    static void show(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next) {
        show(a, title, text, codes, label, next, (Service) null);
    }

    /** Dasselbe gekürzt in einem einzigen Code, für Geräte, die sich nicht direkt verbinden können. note sagt, was fehlt. */
    static final class Less {
        final Frames.Strip code;
        final String note;

        Less(Frames.Strip code, String note) {
            this.code = code;
            this.note = note;
        }
    }

    static void show(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, Less less) {
        if (less == null) show(a, title, text, codes, label, next);
        else if (Direct.can()) show(a, title, text, codes, label, next, null, less);
        else less(a, title, text, codes, label, next, less);
    }

    private static void less(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, Less less) {
        TextView say = Ui.text(a, less.note, 14, Ui.DIM);
        say.setGravity(Gravity.CENTER);
        window(a, title, text, less.code, label, next, say, codes == null ? null : () -> window(a, title, text, codes, label, next, null, null), T.t("Alles übergeben, mit mehreren Codes"));
    }

    /** Was das andere Gerät über die direkte Verbindung bekommt. */
    interface Service {
        Direct.Talk talk();

        /** Ob nach diesem Gespräch Schluss ist. n = wie viele Geräte schon da waren. Läuft neben dem Bildschirm. */
        boolean served(Direct.Talk t, AlertDialog d, TextView say, int n);
    }

    private static final class Pickup implements Service {
        private final MainActivity a;
        private final char type;
        private final byte[] raw;

        Pickup(MainActivity a, Frames.Strip codes) {
            this.a = a;
            type = codes.type;
            raw = codes.raw;
        }

        @Override
        public Direct.Talk talk() {
            return new Near.Drop(type, raw);
        }

        @Override
        public boolean served(Direct.Talk t, AlertDialog d, TextView say, int n) {
            a.handler.post(() -> say.setText("✓ " + T.t("Abgeholt: {0}", n)));
            return false;
        }
    }

    /** Zu sehen ist immer nur ein Code. Passt der Inhalt nicht hinein, verbindet der Code die beiden Geräte, und der Inhalt geht direkt hinüber. service = null: Das andere Gerät holt ihn nur ab. */
    static void show(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, Service service) {
        show(a, title, text, codes, label, next, service, null);
    }

    private static void show(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, Service service, Less less) {
        if (codes == null) {
            a.toast(T.t("Das ist zu viel für QR-Codes. Bitte kürze den Text oder wähle weniger aus."));
            return;
        }
        if (codes.size() == 1 && service == null || !Direct.can()) {
            window(a, title, text, codes, label, next, null, null);
            return;
        }
        Service to = service == null ? new Pickup(a, codes) : service;
        Runnable go = () -> open(a, title, text, codes, label, next, to, service != null, less);
        if (!Wlan.asks(a) || refused) {
            go.run();
            return;
        }
        new Popup(a).setTitle(T.t("Ein Code genügt")).setMessage(T.t("Der Code verbindet die beiden Handys, die Angaben gehen dann direkt hinüber. Dafür öffnet dieses Handy kurz ein eigenes WLAN, das nicht ins Internet führt. Android fragt deshalb nach „Geräte in der Nähe“. Deinen Standort nutzt die App nicht."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), (d, w) -> {
                    waiting = go;
                    Wlan.ask(a, ASK);
                }).show();
    }

    private static Runnable waiting;
    /** Wer Nein sagt, wird bis zum nächsten Start der App nicht wieder gefragt. */
    private static boolean refused;

    /** Ja oder Nein: Es geht weiter, ohne Erlaubnis eben nur im gemeinsamen WLAN. */
    static void answered() {
        Runnable go = waiting;
        waiting = null;
        refused = true;
        if (go != null) go.run();
    }

    private static final String NO_WAY = "Dieses Handy ist in keinem WLAN und kann gerade keines öffnen. Schalte WLAN ein und den Flugmodus oder einen eigenen Hotspot aus. Oder lass viele kleine Codes nacheinander durchlaufen.";

    private static void open(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, Service service, boolean talk, Less less) {
        AlertDialog wait = new Popup(a).setMessage(T.t("Einen Moment …")).setCancelable(false).create();
        wait.show();
        Wlan.spot(a, spot -> new Thread(() -> {
            // Die Adresse im neuen WLAN steht manchmal erst kurz danach fest.
            java.util.List<byte[]> at = Direct.addresses();
            for (int i = 0, before = at.size(); spot != null && i < 10 && (i < 3 || at.isEmpty()) && at.size() == before; i++) {
                android.os.SystemClock.sleep(200);
                at = Direct.addresses();
            }
            Direct.Host h = null;
            try {
                if (!at.isEmpty()) h = new Direct.Host(at);
            } catch (java.io.IOException e) {
                // Dann geht es nur über viele Codes.
            }
            Direct.Host host = h;
            a.handler.post(() -> {
                Runnable close = () -> {
                    if (host != null) host.close();
                    if (spot != null) spot.close();
                };
                if (a.isDestroyed()) {
                    close.run();
                    return;
                }
                wait.dismiss();
                Runnable many = less != null ? () -> less(a, title, text, codes, label, next, less) : () -> window(a, title, text, codes.size() == 1 ? codes.coarse() : codes, label, next, null, null);
                if (host == null) {
                    close.run();
                    new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(T.t(NO_WAY)).setNegativeButton(less != null ? T.t("Gekürzt in einem Code") : T.t("Viele Codes zeigen"), (d, w) -> many.run())
                            .setPositiveButton(T.t("Noch einmal versuchen"), (d, w) -> open(a, title, text, codes, label, next, service, talk, less)).show();
                    return;
                }
                Near near = new Near(talk, spot == null ? "" : spot.ssid, spot == null ? "" : spot.pass, spot != null && spot.sae, host.code());
                TextView say = Ui.text(a, spot == null ? T.t("Beide Geräte müssen im selben WLAN sein. Das andere verbindet sich nach dem Scannen von selbst.") : T.t("Nach dem Scannen fragt Android auf dem anderen Gerät, ob es sich verbinden darf. Dort auf „Verbinden“ tippen, fertig."), 14, Ui.DIM);
                say.setGravity(Gravity.CENTER);
                AlertDialog d = window(a, title, text, Frames.split(Pact.NEAR, near.write()), label, next, say, many, less != null ? T.t("Klappt nicht? Gekürzt in einem Code") : T.t("Klappt nicht? Viele Codes zeigen"));
                d.setOnDismissListener(x -> close.run());
                serve(host, service, d, say);
            });
        }).start());
    }

    private static void serve(Direct.Host host, Service service, AlertDialog d, TextView say) {
        new Thread(() -> {
            for (int n = 0; host.open(); ) {
                Direct.Talk t = service.talk();
                try {
                    host.run(t);
                } catch (Exception e) {
                    // Abgebrochen. Ob trotzdem etwas ankam, weiß die Seite.
                    if (t instanceof Near.Drop) continue;
                }
                if (service.served(t, d, say, n + 1)) return;
                n++;
            }
        }).start();
    }

    /** Der Code eines anderen Geräts, das auf eine Verbindung wartet. */
    private static void fetch(MainActivity a, byte[] code) {
        Near near;
        try {
            near = Near.read(code);
        } catch (Pact.Wrong e) {
            a.toast(T.t("Dieser Code ist beschädigt. Bitte noch einmal scannen."));
            return;
        }
        if (near.talk) {
            a.place.near(near);
            return;
        }
        Near.Drop drop = new Near.Drop();
        work(a, () -> {
            join(a, near, drop);
            return drop.code();
        }, r -> {
            if (r == null || r.isEmpty()) unreachable(a);
            else if (r.charAt(0) != Pact.NEAR) read(a, r);
        });
    }

    /** Verbindet sich und spricht mit dem anderen Gerät. Läuft im Hintergrund. */
    static void join(MainActivity a, Near near, Direct.Talk talk) throws Exception {
        try (Wlan.Door door = Direct.can() ? Wlan.door(a, near) : null) {
            if (door == null) throw new java.io.IOException();
            Direct.join(near.at, door.net, talk);
        }
    }

    private static final String LOST = "Die Geräte haben sich nicht gefunden. Lass den Code auf dem anderen Gerät offen, schalte hier WLAN ein, scanne noch einmal und tippe bei der Frage von Android auf „Verbinden“. Klappt es nicht, tippe dort auf „Klappt nicht?“.",
            ALONE = "Im Browser und unter Windows kann sich das Gerät nicht direkt verbinden. Tippe auf dem anderen Gerät auf „Klappt nicht?“ und scanne noch einmal.";

    static void unreachable(MainActivity a) {
        new Popup(a).setTitle(T.t("Das hat nicht geklappt")).setMessage(Direct.can() ? T.t(LOST) : T.t(ALONE)).setPositiveButton(T.t("Gut"), null).show();
    }

    /** Das Fenster mit dem Code. many = der Ausweg über viele Codes, null = ohne. */
    private static AlertDialog window(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, TextView say, Runnable many) {
        return window(a, title, text, codes, label, next, say, many, T.t("Klappt nicht? Viele Codes zeigen"));
    }

    private static AlertDialog window(MainActivity a, String title, String text, Frames.Strip codes, String label, Runnable next, TextView say, Runnable many, String more) {
        LinearLayout box = a.life.form();
        box.addView(Ui.text(a, text, 15, Ui.TEXT));
        ImageView image = new ImageView(a);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setAdjustViewBounds(true);
        image.setContentDescription(T.t("Verschlüsselter QR-Code"));
        int side = Math.min(a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 76), Ui.dp(a, 460));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(side, side);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = Ui.dp(a, 12);
        box.addView(image, p);
        TextView state = Ui.text(a, "", 15, Ui.DIM);
        state.setGravity(Gravity.CENTER);
        box.addView(state, Ui.full(a, 8));
        if (say != null) box.addView(say, Ui.full(a, 4));
        int fast = codes.big() ? RUSH : QUICK, calm = codes.big() ? QUICK : CALM;
        Frames.Strip[] now = {codes};
        int[] at = {0}, pace = {fast};
        boolean[] hold = {false};
        Runnable draw = () -> {
            int n = now[0].size(), i = n < 4 ? at[0] % n : at[0];
            image.setImageDrawable(picture(a, now[0].at(i)));
            state.setText(n == 1 ? T.t("Ein Code genügt.") : i < n ? T.t("Code {0} von {1}", i + 1, n) : T.t("Alle {0} Codes sind durch. Jetzt kommt, was das andere Gerät verpasst hat.", n));
        };
        draw.run();
        boolean moving = codes.size() > 1;
        if (codes.size() > 1) {
            box.addView(Ui.text(a, T.t("Die Codes wechseln von selbst. Das andere Gerät sammelt sie, die Reihenfolge ist egal.") + (minutes(codes) > 1 ? " " + T.t("Das dauert etwa {0} Minuten. Stellt die Geräte am besten so hin, dass sie sich nicht bewegen.", minutes(codes)) : ""), 14, Ui.DIM), Ui.full(a, 4));
            LinearLayout row = Ui.row(a);
            TextView stop = Ui.button(a, T.t("Anhalten"), false, null), slow = Ui.button(a, T.t("Langsamer"), false, null);
            stop.setOnClickListener(v -> {
                hold[0] = !hold[0];
                stop.setText(hold[0] ? T.t("Weiter") : T.t("Anhalten"));
            });
            slow.setOnClickListener(v -> {
                pace[0] = pace[0] == fast ? calm : fast;
                slow.setText(pace[0] == fast ? T.t("Langsamer") : T.t("Schneller"));
            });
            row.addView(stop, Ui.share(a, 0));
            row.addView(slow, Ui.share(a, 8));
            box.addView(row, Ui.full(a, 8));
            if (codes.big()) {
                TextView coarse = Ui.button(a, T.t("Das andere Gerät liest nichts: gröbere Codes"), false, null);
                coarse.setOnClickListener(v -> {
                    now[0] = codes.coarse();
                    at[0] = 0;
                    coarse.setVisibility(android.view.View.GONE);
                    draw.run();
                });
                box.addView(coarse, Ui.full(a, 8));
            }
        }
        Runnable here = here(a, codes);
        AlertDialog[] shown = new AlertDialog[1];
        // Liest eine schwache Kamera den einen großen Code nicht, helfen gröbere.
        Runnable rough = many != null ? many : codes.size() == 1 && codes.big() ? () -> window(a, title, text, codes.coarse(), label, next, null, null) : null;
        if (next != null) box.addView(Ui.button(a, label, true, v -> {
            shown[0].dismiss();
            next.run();
        }), Ui.full(a, 14));
        if (here != null) {
            box.addView(Ui.text(a, T.t("Familie und Organisation sind beide auf diesem Gerät. Den Code liest es hier ohne Kamera, nichts verlässt das Gerät."), 14, Ui.DIM), Ui.full(a, 14));
            box.addView(Ui.button(a, T.t("Auf diesem Gerät einlesen"), true, v -> {
                shown[0].dismiss();
                ParentLock.guard(a, ParentLock.FAMILY, here);
            }), Ui.full(a, 8));
        }
        if (rough != null) box.addView(Ui.button(a, more, false, v -> {
            shown[0].dismiss();
            rough.run();
        }), Ui.full(a, 14));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        AlertDialog d = shown[0] = new Popup(a).setTitle(title).setView(scroll).setPositiveButton(T.t("Fertig"), null).create();
        if (d.getWindow() != null) d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d.show();
        Popup.fit(d);
        Runnable[] step = new Runnable[1];
        step[0] = () -> {
            if (a.isDestroyed() || !d.isShowing()) return;
            if (!hold[0]) {
                at[0]++;
                draw.run();
            }
            a.handler.postDelayed(step[0], pace[0]);
        };
        if (moving) a.handler.postDelayed(step[0], pace[0]);
        return d;
    }

    private static int minutes(Frames.Strip codes) {
        return codes.big() ? Math.round(codes.size() * RUSH * 1.2f / 60_000) : 0;
    }

    /** Rechnet im Hintergrund, solange ein Fenster um Geduld bittet. then bekommt null, wenn es nicht ging. */
    static <R> void work(MainActivity a, java.util.concurrent.Callable<R> task, Consumer<R> then) {
        AlertDialog d = new Popup(a).setMessage(T.t("Einen Moment …")).setCancelable(false).create();
        // Meist ist es sofort fertig, dann soll nichts aufblitzen.
        Runnable show = () -> {
            if (!a.isDestroyed()) d.show();
        };
        a.handler.postDelayed(show, 300);
        new Thread(() -> {
            R r = null;
            try {
                r = task.call();
            } catch (Exception e) {
                // Die Seite sagt, was das heißt.
            }
            R done = r;
            a.handler.post(() -> {
                a.handler.removeCallbacks(show);
                if (a.isDestroyed()) return;
                if (d.isShowing()) d.dismiss();
                then.accept(done);
            });
        }).start();
    }

    /** Schwarz auf Weiß mit Rand, auch im dunklen Design. */
    private static android.graphics.drawable.Drawable picture(MainActivity a, String code) {
        BitMatrix q = Codes.screen(code);
        int n = q.getWidth(), edge = 4, size = n + 2 * edge;
        int[] p = new int[size * size];
        java.util.Arrays.fill(p, Color.WHITE);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (q.get(x, y)) p[(y + edge) * size + x + edge] = Color.BLACK;
        // Vergrößert, damit die Felder scharf bleiben.
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(a.getResources(), Bitmap.createBitmap(p, size, size, Bitmap.Config.ARGB_8888));
        d.setFilterBitmap(false);
        return d;
    }

    /** Wer Familie und Organisation auf demselben Gerät hat, kann den eigenen Bildschirm nicht scannen. Derselbe verschlüsselte Code wird dann direkt gelesen. null = nicht für dieses Gerät. */
    private static Runnable here(MainActivity a, Frames.Strip codes) {
        int org = Homes.org(a);
        if (org < 0) return null;
        Frames f = new Frames();
        for (String c : codes) f.add(c);
        byte[] b = f.bytes();
        boolean fits = f.type() == Pact.CONNECT ? a.links.free() : f.type() == Pact.ORG ? a.links.opens(b) : a.place.opens(b);
        return b == null || !fits ? null : () -> read(a, Frames.pack(f.type(), b));
    }

    /** Gelesen: Die Art entscheidet, welche Seite zuständig ist. */
    static void read(MainActivity a, String code) {
        byte[] b = Frames.unpack(code);
        switch (code.charAt(0)) {
            case Pact.CONNECT:
                a.links.connect(b);
                break;
            case Pact.ORG:
                a.links.receive(b);
                break;
            case Pact.FAMILY:
                a.place.receive(b);
                break;
            case Pact.JOIN:
                a.place.request(b);
                break;
            case Pact.NEAR:
                fetch(a, b);
                break;
            case Baton.KEY:
                a.hands.key(b);
                break;
            case Baton.GIVE:
                a.hands.take(b);
                break;
            case Baton.BACK:
                a.hands.back(b);
                break;
            case Pact.TEAM:
                a.place.hear(b);
                break;
            default:
                a.toast(T.t("Diesen Code kennt die App nicht. Vielleicht braucht sie ein Update."));
        }
    }

    static android.widget.CheckBox check(MainActivity a, LinearLayout box, String text, boolean on) {
        android.widget.CheckBox c = new android.widget.CheckBox(a);
        c.setText(text);
        c.setTextSize(16);
        c.setTextColor(Ui.TEXT);
        c.setMinHeight(Ui.dp(a, 48));
        c.setChecked(on);
        box.addView(c);
        return c;
    }

    /** Kleines Schild neben dem Titel. */
    static void beta(MainActivity a, LinearLayout page) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        Look.lead(row, Look.sign(a, "🧪", 40));
        TextView t = Ui.text(a, T.t("Beta-Version"), 16, Ui.ACCENT);
        t.setTypeface(Ui.STRONG);
        words.addView(t);
        words.addView(Ui.text(a, T.t("Diese Funktion ist neu und noch in Erprobung. Verlasst euch bei Wichtigem nicht allein darauf und sagt es zusätzlich persönlich."), 14, Ui.DIM));
        row.addView(words, Ui.share(a, 0));
        page.addView(row, Ui.full(a, 12));
    }
}
