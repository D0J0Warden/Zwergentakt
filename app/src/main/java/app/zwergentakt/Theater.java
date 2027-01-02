package app.zwergentakt;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;

/** Das Schattentheater im Nachtlicht: Es spielt vor dem Licht und benutzt dessen Farbe, Helligkeit und Timer. Bedient wird es hinter demselben Zahnrad. */
final class Theater {
    private static final int OFF = 0, WATCH = 1, PLAY = 2, SEEK = 3, TALE = 4, HANDS = 5;
    static final String[] MODES = {"Aus", "Zuschauen", "Theater spielen", "Suchspiel", "Geschichten", "Schatten mit der Hand"};
    /** Google Play führt die App „ab 18, für Eltern“. Das Suchspiel, bei dem das Kind tippt, fehlt dort deshalb, das Theater spielen die Eltern vor, siehe playstore/ANLEITUNG.md. */
    private static final int[] OFFERED = Edition.medical ? new int[] {OFF, WATCH, PLAY, SEEK, TALE, HANDS} : new int[] {OFF, WATCH, PLAY, TALE, HANDS};
    private static final int[] FACES = {Shade.HARE, Shade.FOX, Shade.OCTOPUS, Shade.ROCKET, Shade.COW, Shade.FIRE, Shade.TIGER, Shade.PENGUIN, Shade.CASTLE};
    private static final float[] SCALES = {0.68f, 1, 1.4f};
    private static final int PAPER = 0xFFF3DCC4, WOOD = 0xFF3A261B;

    private final LightActivity a;
    private final FrameLayout stage;
    private final LinearLayout box;
    private final Runnable close;
    private final SharedPreferences prefs;
    private int mode, world, season, tale, page, hand, light, size;
    /** 0 = aus, 1 = leise, 2 = etwas lauter. */
    private int sound;
    private boolean hard, more, running, voices;
    private final boolean birthday;
    private Scenery scenery;
    private HandView hands;
    private LinearLayout[] tiles = {};
    /** Was gerade gespielt wird, -1 = noch nichts. */
    private int shown = -1;
    private TextView line, hint;
    /** Lautstärke, die vorher eingestellt war, -1 = nichts verändert. */
    private float before = -1;

    /** stage liegt direkt vor dem Licht, box ist der Platz in der Bedienung, close klappt sie zu. */
    Theater(LightActivity a, FrameLayout stage, LinearLayout box, int light, Runnable close) {
        this.a = a;
        this.stage = stage;
        this.box = box;
        this.light = light;
        this.close = close;
        prefs = a.getSharedPreferences("light", android.content.Context.MODE_PRIVATE);
        // Bis 6.0 gab es nur an und aus.
        mode = limit(prefs.getInt("theater", prefs.getBoolean("play", false) ? WATCH : OFF), MODES.length);
        if (place() < 0) mode = WATCH;
        world = limit(prefs.getInt("world", 0), World.ALL.length);
        season = limit(prefs.getInt("season", World.AUTO), World.SEASONS.length);
        sound = limit(prefs.getInt("sound", 0), 3);
        hard = prefs.getBoolean("hard", false);
        voices = prefs.getBoolean("voices", true);
        size = limit(prefs.getInt("size", 1), SCALES.length);
        birthday = birthday();
        options();
        show();
    }

    /** Wo die gewählte Art in der Auswahl steht, -1 = gibt es in dieser Fassung nicht. */
    private int place() {
        for (int i = 0; i < OFFERED.length; i++) if (OFFERED[i] == mode) return i;
        return -1;
    }

    private static int limit(int i, int n) {
        return Math.max(0, Math.min(n - 1, i));
    }

    /** Ob heute eines der Kinder auf diesem Handy Geburtstag hat. */
    private boolean birthday() {
        LocalDate now = LocalDate.now();
        for (int id : Children.own(a)) {
            Store s = new Store(a, id);
            if (!s.hasBirthDay) continue;
            LocalDate d = LocalDate.ofEpochDay(s.settings.birthDay);
            if (d.getMonthValue() == now.getMonthValue() && d.getDayOfMonth() == now.getDayOfMonth() && d.isBefore(now)) return true;
        }
        return false;
    }

    private void save() {
        prefs.edit().putInt("theater", mode).putInt("world", world).putInt("season", season).putInt("sound", sound).putInt("size", size).putBoolean("hard", hard).putBoolean("voices", voices).apply();
    }

    private int seasonNow() {
        // Zu den Geschichten passt nicht jede Jahreszeit, manche bringen ihre eigene mit.
        if (mode == TALE) return Tales.ALL[tale].season;
        return season == World.AUTO ? World.season(LocalDate.now(), birthday) : season;
    }

    void light(int color) {
        boolean changed = light != color;
        light = color;
        if (scenery != null) scenery.light(color);
        if (hands != null) hands.light(color);
        if (changed) options();
    }

    void run(boolean on) {
        running = on;
        if (scenery != null) scenery.run(on);
        if (hands != null) hands.run(on);
    }

    void end() {
        quiet();
    }

    // ---------------------------------------------------------------- Bedienung

    private TextView label(String s) {
        return Ui.text(a, T.t(s), 15, Ui.TEXT);
    }

    private TextView note(String s) {
        return Ui.text(a, s, 13, Ui.DIM);
    }

    private void options() {
        box.removeAllViews();
        box.addView(label("Schattentheater"), Ui.full(a, 0));
        String[] names = new String[OFFERED.length];
        for (int i = 0; i < names.length; i++) names[i] = T.t(MODES[OFFERED[i]]);
        box.addView(Ui.grid(a, names, place(), i -> {
            mode = OFFERED[i];
            page = 0;
            save();
            options();
            show();
        }), Ui.full(a, 6));
        if (mode == OFF) return;
        box.addView(note(T.t(mode == WATCH ? "Die Figuren kommen von selbst. Tipp sie an, dann hüpfen sie. Ein Tipp daneben schickt eine neue los."
                : mode == PLAY ? "Zum Vorspielen: Zieht die Figuren aus der Kiste und führt sie mit dem Finger. Zurück in der Kiste sind sie aufgeräumt. Ein Tipp auf den geschlossenen Vorhang öffnet ihn, ein Tipp auf den Rand schließt ihn."
                : mode == SEEK ? "„Wo ist der Igel?“ Lest die Frage vor, euer Kind tippt. Das Alter ist nur ein Anhaltspunkt."
                : mode == TALE ? "Zum Vorlesen, die Schatten spielen dazu."
                : "Zum Nachmachen an der Wand. Zuschauen ab dem Babyalter, mitmachen ab etwa 4 Jahren.")), Ui.full(a, 6));
        if (mode == PLAY) {
            if (Edition.medical) box.addView(note(T.t("Selbst spielen können Kinder ab etwa 3 Jahren.")), Ui.full(a, 2));
            box.addView(label("Geräusche der Figuren"), Ui.full(a, 10));
            box.addView(Ui.choice(a, new String[] {"Aus", "An"}, voices ? 1 : 0, i -> {
                voices = i == 1;
                save();
                if (scenery instanceof PuppetView) ((PuppetView) scenery).voices(voices);
            }), Ui.full(a, 6));
        }
        if (mode == SEEK) box.addView(Ui.choice(a, new String[] {"Leicht, ab etwa 2 Jahren", "Versteckt, ab etwa 3 Jahren"}, hard ? 1 : 0, i -> {
            hard = i == 1;
            save();
            show();
        }), Ui.full(a, 8));
        if (mode == TALE) {
            for (int i = 0; i < Tales.ALL.length; i++) {
                int index = i;
                Tales.Tale t = Tales.ALL[i];
                box.addView(card(t.face, t.title, t.about, i == tale, () -> {
                    tale = index;
                    page = 0;
                    options();
                    show();
                    close.run();
                }), Ui.full(a, 8));
            }
        } else if (mode == HANDS) {
            box.addView(Ui.choice(a, HandView.NAMES, hand, i -> {
                hand = i;
                show();
            }), Ui.full(a, 8));
            return;
        } else {
            tiles = new LinearLayout[World.ALL.length];
            for (int i = 0; i < World.ALL.length; i += 3) {
                LinearLayout row = Ui.row(a);
                for (int k = i; k < i + 3; k++) {
                    int index = k;
                    tiles[k] = tile(FACES[k], World.ALL[k].name, () -> {
                        world = index;
                        save();
                        mark();
                        show();
                    });
                    row.addView(tiles[k], Ui.share(a, k == i ? 0 : 6));
                }
                box.addView(row, Ui.full(a, i == 0 ? 10 : 6));
            }
            hint = note(T.t("Hier kann jede Figur etwas. Tippt auf das Maul von Drache, Frosch und Wolf, den Po von Einhorn und Gans, den Kopf von Prinzessin, Eule und Gespenst, die Krone vom König, den Hut vom Zauberer, den Bart vom Zwerg, das Schild vom Ritter, den Zauberstab der Fee, den Besen der Hexe und mitten auf die Kutsche."));
            box.addView(hint, Ui.full(a, 6));
            mark();
        }
        box.addView(label("Größe der Figuren"), Ui.full(a, 10));
        box.addView(Ui.choice(a, new String[] {"Klein", "Mittel", "Groß"}, size, i -> {
            size = i;
            save();
            if (scenery != null) scenery.scale(SCALES[i]);
        }), Ui.full(a, 6));
        box.addView(Ui.button(a, T.t(mode == TALE ? "Geräusche" : "Jahreszeit und Geräusche") + (more ? "  ▴" : "  ▾"), false, v -> {
            more = !more;
            options();
        }), Ui.full(a, 8));
        if (!more) return;
        if (mode != TALE) {
            TextView now = note("");
            box.addView(label("Jahreszeit"), Ui.full(a, 10));
            box.addView(Ui.grid(a, World.SEASONS, season, i -> {
                season = i;
                save();
                explain(now);
                show();
            }), Ui.full(a, 6));
            box.addView(now, Ui.full(a, 6));
            explain(now);
        }
        box.addView(label("Leise Geräusche passend zur Welt"), Ui.full(a, 10));
        box.addView(Ui.choice(a, new String[] {"Aus", "Leise", "Etwas lauter"}, sound, i -> {
            sound = i;
            save();
            quiet();
            play();
        }), Ui.full(a, 6));
    }

    private void explain(TextView v) {
        v.setText(season == World.AUTO ? T.t("Heute: {0}. Am Geburtstag eines Kindes gibt es Torte und Luftballons.", T.t(World.SEASONS[seasonNow()])) : T.t("Im Meer, im Weltall und im Dschungel ist nur der Geburtstag zu sehen, in „Eis und Schnee“ ist immer Winter."));
    }

    /** Kleines Bild einer Figur vor dem Licht. */
    private final class Face extends View {
        private final Shade shade = new Shade();
        private final int kind;

        Face(int kind) {
            super(a);
            this.kind = kind;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = Math.min(getWidth(), getHeight()) * 0.78f;
            shade.colors(Scenery.INK, light);
            c.translate(getWidth() / 2f, Shade.air(kind) ? getHeight() * 0.5f : getHeight() / 2f + u * 0.42f);
            c.scale(u, u);
            shade.draw(c, kind, 0.4);
        }
    }

    private FrameLayout face(int kind) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(Ui.box(a, light, 12));
        f.addView(new Face(kind), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return f;
    }

    private LinearLayout tile(int kind, String name, Runnable action) {
        LinearLayout v = Ui.column(a);
        int p = Ui.dp(a, 6);
        v.setPadding(p, p, p, p);
        v.addView(face(kind), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 56)));
        TextView t = Ui.text(a, T.t(name), 13, Ui.TEXT);
        t.setTypeface(Ui.STRONG);
        t.setGravity(Gravity.CENTER);
        v.addView(t, Ui.full(a, 5));
        v.setOnClickListener(x -> action.run());
        return v;
    }

    /** Hebt die gewählte Welt hervor, ohne die Bilder neu aufzubauen. Das flackerte sonst. */
    private void mark() {
        hint.setVisibility(world == World.FAIRYLAND ? View.VISIBLE : View.GONE);
        for (int i = 0; i < tiles.length; i++) {
            boolean on = i == world;
            tiles[i].setBackground(Ui.box(a, on ? Ui.ACCENT : Ui.RAISED, Ui.ROUND));
            tiles[i].setSelected(on);
            ((TextView) tiles[i].getChildAt(1)).setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
    }

    private LinearLayout card(int kind, String name, String about, boolean on, Runnable action) {
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        int p = Ui.dp(a, 8);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.box(a, on ? Ui.ACCENT : Ui.RAISED, Ui.ROUND));
        row.setSelected(on);
        row.addView(face(kind), new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
        TextView t = Ui.text(a, T.t(name), 15, on ? Ui.ON_ACCENT : Ui.TEXT);
        t.setTypeface(Ui.STRONG);
        text.addView(t);
        text.addView(Ui.text(a, T.t(about), 13, on ? Ui.ON_ACCENT : Ui.DIM), Ui.full(a, 1));
        row.addView(text, Ui.share(a, 10));
        row.setOnClickListener(x -> action.run());
        return row;
    }

    // ---------------------------------------------------------------- Vorstellung

    private void show() {
        if (scenery != null && mode == shown && mode != TALE) {
            // Gleiche Art, andere Welt: dieselbe Bühne umbauen, damit das Licht dazwischen nicht aufblitzt.
            quiet();
            scenery.scene(World.ALL[world], seasonNow());
            if (scenery instanceof SeekView) ((SeekView) scenery).start(hard);
            play();
            return;
        }
        shown = mode;
        java.util.List<View> old = new java.util.ArrayList<>();
        for (int i = 0; i < stage.getChildCount(); i++) old.add(stage.getChildAt(i));
        if (hands != null) hands.run(false);
        Scenery last = scenery;
        scenery = null;
        hands = null;
        line = null;
        quiet();
        if (mode == WATCH) begin(new ShadowView(a), world);
        else if (mode == PLAY) {
            PuppetView v = new PuppetView(a);
            v.voices(voices);
            begin(v, world);
        }
        else if (mode == SEEK) seek();
        else if (mode == TALE) tale();
        else if (mode == HANDS) hands();
        // Das Alte verschwindet erst, wenn das Neue gezeichnet ist.
        Runnable clear = () -> {
            if (last != null) last.run(false);
            for (View v : old) stage.removeView(v);
        };
        if (mode == OFF || old.isEmpty()) clear.run();
        else stage.postDelayed(clear, 120);
        play();
    }

    private static FrameLayout.LayoutParams whole() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void begin(Scenery v, int world) {
        stage.addView(v, whole());
        start(v, world);
    }

    private void start(Scenery v, int world) {
        scenery = v;
        v.light(light);
        v.scale(SCALES[size]);
        v.scene(World.ALL[world], seasonNow());
        v.run(running);
    }

    private void play() {
        // Läuft schon Musik oder ein Geräusch von euch, bleibt es dabei.
        if (sound == 0 || mode == OFF || mode == HANDS || Sounds.playing != Sounds.NONE) return;
        before = Sounds.volume;
        Sounds.setVolume(sound == 2 ? 60 : 35);
        Sounds.start(a, World.ALL[mode == TALE ? Tales.ALL[tale].world : world].sound, a.left());
    }

    /** Der Timer vom Nachtlicht gilt auch für das Geräusch. */
    void timer(long left) {
        if (before >= 0 && Sounds.playing >= Synth.NAMES.length) Sounds.setDuration(left);
    }

    private void quiet() {
        if (before < 0) return;
        if (Sounds.playing >= Synth.NAMES.length) Sounds.stop();
        Sounds.volume = before;
        before = -1;
    }

    /** Text auf dunklem Grund oben im Bild. */
    private TextView plate(String s, int size) {
        TextView t = Ui.text(a, s, size, 0xFFFFF1E0);
        t.setTypeface(Ui.STRONG);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(a, 14);
        t.setPadding(p, p * 2 / 3, p, p * 2 / 3);
        t.setBackground(Ui.box(a, 0xE0281A12, 20));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        l.setMargins(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), 0);
        stage.addView(t, l);
        return t;
    }

    private void seek() {
        SeekView v = new SeekView(a, k -> {
            if (line == null) line = plate("", 20);
            line.setText(k >= 0 ? T.t("Wo ist {0}?", T.t(Shade.NAMES[k])) : T.t("Da ist {0}!", T.t(Shade.NAMES[-1 - k])));
        });
        begin(v, world);
        v.start(hard);
    }

    private void tale() {
        TaleView v = new TaleView(a);
        Tales.Tale t = Tales.ALL[tale];
        LinearLayout column = Ui.column(a);
        column.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout under = Ui.column(a), inner = Ui.column(a);
        under.setBackgroundColor(Scenery.INK);
        int p = Ui.dp(a, 20);
        inner.setPadding(p, p * 3 / 4, p, Ui.dp(a, 14));
        TextView text = Ui.text(a, "", 19, PAPER);
        text.setLineSpacing(0, 1.25f);
        android.util.DisplayMetrics screen = a.getResources().getDisplayMetrics();
        text.setMinHeight(Ui.dp(a, screen.widthPixels > screen.heightPixels ? 80 : 150));
        inner.addView(text, Ui.full(a, 0));
        LinearLayout row = Ui.row(a);
        TextView back = Ui.button(a, T.t("Zurück"), false, null), next = Ui.button(a, "", false, null), at = Ui.text(a, "", 14, 0xFFB99A80);
        for (TextView b : new TextView[] {back, next}) {
            b.setBackground(Ui.box(a, WOOD, Ui.ROUND));
            b.setTextColor(PAPER);
        }
        at.setGravity(Gravity.CENTER);
        row.addView(back, Ui.share(a, 0));
        row.addView(at, new LinearLayout.LayoutParams(Ui.dp(a, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(next, Ui.share(a, 0));
        // Rechts daneben bleibt das Zahnrad frei.
        LinearLayout.LayoutParams free = Ui.full(a, 12);
        free.setMarginEnd(Ui.dp(a, 60));
        inner.addView(row, free);
        // Am Computer und quer bleibt die Zeile kurz genug zum Vorlesen.
        LinearLayout.LayoutParams narrow = new LinearLayout.LayoutParams(Math.min(screen.widthPixels, Ui.dp(a, 760)), ViewGroup.LayoutParams.WRAP_CONTENT);
        narrow.gravity = Gravity.CENTER_HORIZONTAL;
        under.addView(inner, narrow);
        column.addView(under, Ui.full(a, 0));
        stage.addView(column, whole());
        start(v, t.world);
        Runnable show = () -> {
            text.setText(T.t(t.pages[page].text));
            at.setText(page + 1 + " / " + t.pages.length);
            back.setAlpha(page == 0 ? 0.35f : 1);
            next.setText(T.t(page == t.pages.length - 1 ? "Noch einmal" : "Weiter"));
            v.page(t.pages[page]);
        };
        back.setOnClickListener(x -> {
            if (page == 0) return;
            page--;
            show.run();
        });
        next.setOnClickListener(x -> {
            page = (page + 1) % t.pages.length;
            show.run();
        });
        show.run();
    }

    private void hands() {
        LinearLayout column = Ui.column(a), inner = Ui.column(a);
        column.setBackgroundColor(Ui.BG);
        int p = Ui.dp(a, 16);
        inner.setPadding(p, p, p, Ui.dp(a, 76));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(inner);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        HandView v = new HandView(a);
        v.pose(hand);
        v.light(light);
        inner.addView(Ui.head(a, T.t(HandView.NAMES[hand]), 22), Ui.full(a, 0));
        inner.addView(note(T.t("Zuerst eure Hände, daneben oder darunter der Schatten an der Wand")), Ui.full(a, 4));
        inner.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 440)));
        inner.addView(Ui.text(a, T.t(HandView.HOW[hand]), 16, Ui.TEXT), Ui.full(a, 14));
        inner.addView(Ui.text(a, T.t("So wird der Schatten scharf: Macht das Zimmer dunkel und legt eine kleine Lampe oder das Handy mit eingeschalteter LED zwei bis drei Meter vor die Wand. Haltet die Hände näher an die Wand als an das Licht."), 14, Ui.DIM), Ui.full(a, 12));
        inner.addView(Ui.text(a, T.t("Leuchtet nie jemandem in die Augen, auch nicht kurz."), 14, Ui.DIM), Ui.full(a, 8));
        stage.addView(column, whole());
        hands = v;
        v.run(running);
    }
}
