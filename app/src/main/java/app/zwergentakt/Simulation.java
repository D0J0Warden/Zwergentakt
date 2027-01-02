package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Führt in einem Fenster Schritt für Schritt durch die Umstellung auf .zwergenfile. Steht auf der Familienseite, solange die Datei noch nicht umgestellt ist.
 * Gerechnet wird mit denselben Bausteinen wie im Abgleich (Move, Vault, Zwergenfile), aber nur an Kopien im Zwischenspeicher. Die Datei der Familie bleibt, wie sie ist.
 */
final class Simulation {
    private static final int START = 0, READY = 1, COPY = 2, PACK = 3, SEAL = 4, CHECK = 5, BROKEN = 6, DAILY = 7, END = 8;
    private static final int GOOD = 0xFF45C9A5, WARN = 0xFFFFB347;

    private final MainActivity a;
    private final int home;
    private final String label;
    private final Runnable real;
    private final TextView count, title, words, result;
    private final Scene scene;
    private final ScrollView scroll;
    private final AlertDialog d;
    private final String[] results = new String[END + 1];
    private int step;
    private boolean busy;

    // Zwischenstände, jeder Schritt baut auf dem davor auf.
    private String json, before, after, code;
    private List<Vault.Lock> locks;
    private int parts;

    /** real läuft am Ende nach einem Tipp auf den Knopf label, null = nur ansehen. */
    static void show(MainActivity a, int home, String label, Runnable real) {
        new Simulation(a, home, label, real).go(START);
    }

    private Simulation(MainActivity a, int home, String label, Runnable real) {
        this.label = label;
        this.a = a;
        this.home = home;
        this.real = real;
        LinearLayout box = a.life.form();
        count = Ui.text(a, "", 13, WARN);
        title = Ui.head(a, "", 21);
        scene = new Scene(a);
        words = Ui.text(a, "", 16, Ui.TEXT);
        result = Ui.text(a, "", 15, GOOD);
        box.addView(count);
        box.addView(title, Ui.full(a, 4));
        box.addView(scene, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 170)));
        box.addView(words, Ui.full(a, 10));
        box.addView(result, Ui.full(a, 12));
        scroll = new ScrollView(a);
        scroll.addView(box);
        d = new Popup(a).setView(scroll).setPositiveButton(T.t("Weiter"), null).setNegativeButton(T.t("Zurück"), null).setNeutralButton(T.t("Schließen"), null).show();
        d.setOnDismissListener(x -> clear());
        // Eigene Empfänger, sonst schlösse jeder Knopf das Fenster.
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (busy) return;
            if (step < END) go(step + 1);
            else {
                d.dismiss();
                if (real != null) real.run();
            }
        });
        d.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
            if (!busy && step > START) go(step - 1);
        });
    }

    private void go(int to) {
        step = to;
        count.setText(T.t("Simulation, Schritt {0} von {1}", to + 1, END + 1));
        title.setText(T.t(TITLES[to]));
        words.setText(T.t(WORDS[to]));
        d.getButton(AlertDialog.BUTTON_NEGATIVE).setVisibility(to == START ? View.GONE : View.VISIBLE);
        TextView next = d.getButton(AlertDialog.BUTTON_POSITIVE);
        next.setText(to < END ? T.t("Weiter") : real != null ? label : T.t("Fertig"));
        scroll.scrollTo(0, 0);
        scene.play(to);
        if (results[to] != null) {
            say(results[to], to);
            return;
        }
        busy = true;
        next.setAlpha(0.4f);
        result.setTextColor(Ui.DIM);
        result.setText(T.t("Die App arbeitet gerade …"));
        long begin = android.os.SystemClock.elapsedRealtime();
        new Thread(() -> {
            String s;
            boolean ok = true;
            try {
                s = work(to);
            } catch (Exception e) {
                ok = false;
                s = "✗ " + T.t("Dieser Schritt hat in der Simulation nicht geklappt. An eurer Datei wurde nichts geändert.");
            }
            String text = s;
            boolean good = ok;
            // Die Zeichnung soll zu sehen sein, auch wenn das Handy schneller ist.
            a.handler.postDelayed(() -> {
                busy = false;
                next.setAlpha(1);
                if (good) results[to] = text;
                say(text, good ? to : -1);
            }, Math.max(0, Scene.LONG - (android.os.SystemClock.elapsedRealtime() - begin)));
        }).start();
    }

    private void say(String text, int at) {
        result.setTextColor(at < 0 ? WARN : at == START ? WARN : GOOD);
        result.setText(text);
    }

    // ---------------------------------------------------------------- Was wirklich gerechnet wird

    private String work(int at) throws Exception {
        switch (at) {
            case START:
                load();
                return T.t("Die App prüft: Wartet noch auf {0}.\nAlte Datei: {1}, Einträge: {2}.", String.join(", ", behind(56, "5.8")), kb(before), number(entries(new JSONObject(json))));
            case READY:
                if (!behind(57, "6.0").isEmpty()) throw new IOException("wartet");
                return "✓ " + T.t("Alle Handys haben 6.0, niemand fehlt mehr.");
            case COPY:
                write("alt.json", before);
                write("gemeinsam", before);
                if (!read("alt.json").equals(before)) throw new IOException("Kopie");
                return "✓ " + T.t("Kopie gespeichert und geprüft, {0}.", kb(before));
            case PACK: {
                TreeMap<String, byte[]> all = Zwergenfile.pack(json);
                TreeMap<String, Integer> years = new TreeMap<>();
                for (String k : all.keySet()) if (k.length() >= 5) years.merge(k.substring(1, 5), 1, Integer::sum);
                parts = all.size();
                StringBuilder b = new StringBuilder("✓ ").append(T.t("Gepackte Fächer: {0}", parts));
                for (Map.Entry<String, Integer> y : years.entrySet()) b.append("\n").append(y.getKey().equals("0000") ? T.t("ohne Datum") : y.getKey()).append(": ").append(y.getValue());
                b.append("\n").append(T.t("Grunddaten")).append(": 1");
                return b.toString();
            }
            case SEAL:
                after = Zwergenfile.seal(Store.APP + Store.FAMILY, json, locks);
                write("gemeinsam", after);
                return "✓ " + T.t("Neue Datei geschrieben. Vorher {0}, jetzt {1}.", kb(before), kb(after));
            case CHECK: {
                String back = Vault.open(read("gemeinsam"), Collections.singleton(code), null);
                if (!Zwergenfile.same(back, json)) throw new IOException("Vergleich");
                int old = entries(new JSONObject(json)), now = entries(new JSONObject(back));
                if (old != now) throw new IOException("Anzahl");
                return "✓ " + T.t("Einträge vorher: {0}, nachher: {1}. Der Inhalt ist gleich.", number(old), number(now));
            }
            case BROKEN: {
                // Ein einziges Zeichen in den Fächern ist falsch, so wie nach einer abgebrochenen Übertragung.
                char[] c = after.toCharArray();
                c[c.length - 40] ^= 1;
                write("gemeinsam", new String(c));
                // Dieselbe Prüfung wie bei der echten Umstellung: Steht in der Datei genau das, was geschrieben wurde?
                if (read("gemeinsam").equals(after)) throw new IOException("Fehler nicht bemerkt");
                write("gemeinsam", read("alt.json"));
                if (!read("gemeinsam").equals(before) || !Zwergenfile.same(Vault.open(read("gemeinsam"), Collections.singleton(code), null), json)) throw new IOException("Rückweg");
                write("gemeinsam", after);
                return "✓ " + T.t("Der Fehler wurde bemerkt, und die alte Datei stand danach wieder vollständig da. Für die Simulation geht es mit der heilen neuen Datei weiter.");
            }
            case DAILY: {
                TreeMap<String, byte[]> old = Zwergenfile.pack(json), now = Zwergenfile.pack(changed());
                int n = 0;
                for (Map.Entry<String, byte[]> e : now.entrySet()) if (!Arrays.equals(e.getValue(), old.get(e.getKey()))) n++;
                return "✓ " + T.t("Ein Eintrag wurde geändert. Neue Fächer: {0} von {1}. Die übrigen erkennt die App wieder.", n, now.size());
            }
            default:
                clear();
                return "✓ " + T.t("Aus {0} wurden {1}, kein Eintrag ging verloren.", kb(before), kb(after));
        }
    }

    /** Derselbe Stand wie in der gemeinsamen Datei. Sie wird nur gelesen. */
    private void load() throws JSONException, IOException {
        Store s = new Store(a, home);
        locks = Person.locks(s.things);
        code = Sync.code(a, home);
        json = null;
        try {
            String text = Sync.read(a, android.net.Uri.parse(Sync.file(a, home)));
            if (!text.trim().isEmpty()) json = Vault.open(text, Collections.singleton(code), null);
        } catch (Exception e) {
            // Dann eben der Stand vom Handy.
        }
        if (json == null) json = Children.saves(a) ? Children.backup(a) : a.store.backup();
        // Ohne eingerichtete Familie bekommt die Kopie ein eigenes Schloss.
        if (code.isEmpty() || locks.isEmpty()) {
            code = Vault.newCode();
            locks = new ArrayList<>(Collections.singletonList(Vault.code(code)));
        }
        before = Vault.seal(Store.APP + Store.FAMILY, json, locks, 2);
    }

    /** Fragt die Regel der App, auf wen die Umstellung wartet, mit Papa auf diesem und Mama auf einem gedachten Handy. */
    private static List<String> behind(int version, String name) {
        Thing papa = Person.make(T.t("Papa"), Role.PARENT, ""), mama = Person.make(T.t("Mama"), Role.PARENT, "");
        Person.join(papa, "a");
        Person.join(mama, "b");
        Phones.Phone x = new Phones.Phone();
        x.name = T.t("Mama");
        x.code = version;
        x.version = name;
        Map<String, Phones.Phone> all = new HashMap<>();
        all.put("b", x);
        return Move.behind(Arrays.asList(papa, mama), new HashMap<>(), all, "a", System.currentTimeMillis());
    }

    /** Der Stand mit einem geänderten Eintrag. */
    private String changed() throws JSONException {
        JSONObject o = new JSONObject(json);
        JSONObject e = newest(o, null);
        if (e != null) e.put("mod", System.currentTimeMillis()).put("note", "Simulation");
        return o.toString();
    }

    private static JSONObject newest(Object o, JSONObject best) throws JSONException {
        if (o instanceof JSONObject) {
            JSONObject x = (JSONObject) o;
            if (x.has("id") && x.has("mod") && (best == null || x.getLong("mod") > best.getLong("mod"))) best = x;
            JSONArray names = x.names();
            for (int i = 0; names != null && i < names.length(); i++) best = newest(x.get(names.getString(i)), best);
        } else if (o instanceof JSONArray) {
            for (int i = 0; i < ((JSONArray) o).length(); i++) best = newest(((JSONArray) o).get(i), best);
        }
        return best;
    }

    private static int entries(Object o) throws JSONException {
        int n = 0;
        if (o instanceof JSONObject) {
            JSONObject x = (JSONObject) o;
            if (x.has("id")) n++;
            JSONArray names = x.names();
            for (int i = 0; names != null && i < names.length(); i++) n += entries(x.get(names.getString(i)));
        } else if (o instanceof JSONArray) {
            for (int i = 0; i < ((JSONArray) o).length(); i++) n += entries(((JSONArray) o).get(i));
        }
        return n;
    }

    /** Die Kopien sind verschlüsselt und nach dem Schließen weg. */
    private void clear() {
        for (String f : new String[] {"alt.json", "gemeinsam"}) file(f).delete();
    }

    private File file(String name) {
        File f = new File(a.getCacheDir(), "simulation");
        f.mkdirs();
        return new File(f, name);
    }

    private void write(String name, String text) throws IOException {
        try (OutputStream o = new FileOutputStream(file(name))) {
            o.write(Zwergenfile.bytes(text));
        }
    }

    private String read(String name) throws IOException {
        try (InputStream in = new FileInputStream(file(name)); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            Media.pipe(in, out);
            return Zwergenfile.text(out.toByteArray());
        }
    }

    private static int size(String file) {
        return Zwergenfile.bytes(file).length;
    }

    private static String kb(String file) {
        return number((size(file) + 1023) / 1024) + " KB";
    }

    private static String number(int n) {
        return n < 1000 ? String.valueOf(n) : n / 1000 + "." + String.format(java.util.Locale.ROOT, "%03d", n % 1000);
    }

    // ---------------------------------------------------------------- Texte

    private static final String[] TITLES = {"So ist es heute", "Alle brauchen 6.0", "Erst eine Kopie", "Umpacken in Fächer", "Verschließen und schreiben", "Vergleichen", "Und wenn etwas schiefgeht?", "So läuft es danach", "Geschafft"};
    private static final String[] WORDS = {
            "Ein Beispiel: Papa und Mama teilen sich eine Datei, zum Beispiel in Google Drive. Bisher ist das ein einziger großer Block im Format JSON.\n\nPapa hat schon 6.0, Mama noch 5.8. Mamas App könnte die neue Datei nicht lesen, deshalb wartet die Umstellung. Beide nutzen die App ganz normal weiter.",
            "Mama installiert das Update. Beim nächsten Abgleich meldet ihr Handy die neue Version, und die Umstellung kann von selbst beginnen. Niemand muss etwas antippen.\n\nBenutzt jemand ein altes Handy nicht mehr, können Eltern auf der Familienseite trotzdem umstellen.",
            "Bevor sich etwas ändert, legt die App eine Kopie der alten Datei auf dem Handy ab. Sie bleibt dort als Sicherheitsnetz.",
            "Jetzt sortiert die App alle Einträge in Fächer: je Kind und Jahr ein eigenes. Vorne steht ein Verzeichnis, damit sie jedes Fach sofort findet.",
            "Jedes Fach wird einzeln zusammengedrückt und verschlüsselt. Öffnen können die Datei weiterhin nur eure Handys mit ihrem Code. Der Name am Speicherort bleibt, ihr müsst nichts neu freigeben.",
            "Die App liest die neue Datei sofort wieder und vergleicht sie mit dem alten Stand, Eintrag für Eintrag. Erst wenn alles gleich ist, gilt die Umstellung.",
            "Das probiert die Simulation jetzt aus: Sie beschädigt absichtlich ein einziges Zeichen in der neuen Datei. Die App muss das merken und die alte Datei aus der Kopie zurückholen.\n\nIm Alltag versucht sie es dann am nächsten Tag noch einmal.",
            "Trägst du etwas ein, ändert sich nur das passende Fach. Die anderen Handys müssen nur dieses neu auspacken. So bleibt die App auch nach vielen Jahren schnell.",
            "Das war die ganze Umstellung. Auf euren Handys passiert das alles in wenigen Augenblicken im Hintergrund.\n\nBis hier hat die Simulation nur mit Kopien gearbeitet."
    };

    // ---------------------------------------------------------------- Zeichnung

    /** Papas Handy links, Mamas rechts, die gemeinsame Datei in der Mitte. */
    private static final class Scene extends View {
        static final int LONG = 1100;
        private static final int[] COLORS = {0xFFFF9B73, 0xFF45C9A5, 0xFF5AA9FF, 0xFFFFD166, 0xFFB79CFF, 0xFFFF9B73};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int step;
        private long begin;

        Scene(Context c) {
            super(c);
            p.setTypeface(Ui.HEAD);
        }

        void play(int to) {
            step = to;
            begin = android.os.SystemClock.elapsedRealtime();
            setContentDescription(T.t(TITLES[to]));
            tick(to);
        }

        private void tick(int of) {
            invalidate();
            if (step == of && android.os.SystemClock.elapsedRealtime() - begin < LONG) postDelayed(() -> tick(of), 30);
        }

        @Override
        protected void onDraw(Canvas c) {
            // Gerechnet auf 320 mal 170 Einheiten.
            float k = Math.min(getWidth() / 320f, getHeight() / 170f), t = Math.min(1, (android.os.SystemClock.elapsedRealtime() - begin) / (float) LONG);
            c.save();
            c.translate((getWidth() - 320 * k) / 2, (getHeight() - 170 * k) / 2);
            c.scale(k, k);
            phone(c, 8, T.t("Papa"), true, step == START ? 0 : t);
            phone(c, 256, T.t("Mama"), step > READY || step == READY && t > 0.5f, t);
            boolean lines = step == READY || step == DAILY || step == END;
            p.setStrokeWidth(3);
            p.setColor(lines ? GOOD : Ui.DIM);
            c.drawLine(68, 80, 112, 80, p);
            c.drawLine(208, 80, 252, 80, p);
            if (lines) for (int i = 0; i < 2; i++) c.drawCircle(i == 0 ? 68 + 44 * t : 208 + 44 * t, 80, 5, p);
            if (step < PACK) old(c, 120, 1);
            if (step == COPY) {
                // Die Kopie rutscht aus der Datei zu Papas Handy.
                c.save();
                c.translate(120 - 106 * t, 38 + 22 * t);
                c.scale(1 - 0.4f * t, 1 - 0.4f * t);
                old(c, 0, 0.9f);
                c.restore();
            }
            if (step >= PACK) parts(c, step == PACK ? t : 1, t);
            if (step == SEAL) lock(c, 160, 122, t);
            if (step == CHECK || step == END) mark(c, 160, 82, t, true);
            if (step == BROKEN) {
                if (t < 0.55f) mark(c, 160, 82, t / 0.55f, false);
                else mark(c, 160, 82, (t - 0.55f) / 0.45f, true);
            }
            c.restore();
        }

        private void word(Canvas c, String s, float x, float y, float size, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(size);
            p.setColor(color);
            c.drawText(s, x, y, p);
        }

        private void phone(Canvas c, float x, String name, boolean neu, float t) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(neu ? GOOD : WARN);
            c.drawRoundRect(new RectF(x, 30, x + 56, 130), 11, 11, p);
            p.setColor(Ui.BG);
            c.drawRoundRect(new RectF(x + 3, 33, x + 53, 127), 9, 9, p);
            word(c, neu ? "6.0" : "5.8", x + 28, 62, 17, neu ? GOOD : WARN);
            word(c, name, x + 28, 150, 14, Ui.TEXT);
        }

        /** Die alte Datei: ein Block voller Zeilen. */
        private void old(Canvas c, float x, float alpha) {
            float y = x == 0 ? 0 : 38;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF7F8CA8);
            c.drawRoundRect(new RectF(x, y, x + 80, y + 92), 8, 8, p);
            p.setColor(0xFF5D6985);
            for (int i = 0; i < 6; i++) c.drawRect(x + 10, y + 34 + i * 9, x + 70 - i % 3 * 12, y + 38 + i * 9, p);
            word(c, "JSON", x + 40, y + 24, 15, 0xFF14264D);
        }

        /** Die neue Datei: Verzeichnis, darunter die Fächer. */
        private void parts(Canvas c, float shown, float t) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.BG);
            c.drawRoundRect(new RectF(116, 34, 204, 134), 10, 10, p);
            p.setColor(Ui.TEXT);
            c.drawRoundRect(new RectF(120, 38, 200, 52), 4, 4, p);
            for (int i = 0; i < 6; i++) {
                if (shown * 6 < i + 0.5f) break;
                float x = 120 + i % 2 * 42, y = 57 + i / 2 * 25;
                boolean hot = step != DAILY || i == 5;
                p.setColor(hot ? COLORS[i] : COLORS[i] & 0x00FFFFFF | 0x55000000);
                c.drawRoundRect(new RectF(x, y, x + 38, y + 21), 5, 5, p);
            }
            word(c, ".zwergenfile", 160, 150, 13, Ui.TEXT);
        }

        private void lock(Canvas c, float x, float y, float t) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.BG);
            c.drawCircle(x, y - 26, 27, p);
            p.setColor(0xFFFFD166);
            c.drawRoundRect(new RectF(x - 14, y - 30, x + 14, y - 10), 4, 4, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            // Der Bügel schnappt zu.
            c.drawArc(new RectF(x - 9, y - 50 + 6 * t, x + 9, y - 28 + 6 * t), 180, 180, false, p);
            p.setStyle(Paint.Style.FILL);
        }

        private void mark(Canvas c, float x, float y, float t, boolean good) {
            float r = 24 * Math.min(1, t * 1.6f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(good ? 0xFF1C7D62 : 0xFFC0392B);
            c.drawCircle(x, y, r, p);
            if (t < 0.5f) return;
            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(5);
            if (good) {
                c.drawLine(x - 10, y + 1, x - 3, y + 8, p);
                c.drawLine(x - 3, y + 8, x + 11, y - 7, p);
            } else {
                c.drawLine(x - 8, y - 8, x + 8, y + 8, p);
                c.drawLine(x + 8, y - 8, x - 8, y + 8, p);
            }
        }
    }
}
