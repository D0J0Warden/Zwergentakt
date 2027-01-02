package app.zwergentakt;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;

/** Schattentheater: zuschauen, selbst spielen, Geschichten, Suchspiel und Schatten mit der Hand. */
public class TheaterActivity extends Activity {
    /** Startet die Seite ohne die übrige App, dann gibt es kein Zurück. */
    static final String ALONE = "alone";
    private static final int HOME = 0, WATCH = 1, PLAY = 2, TALE = 3, SEEK = 4, HANDS = 5;
    private static final int[] LIGHTS = {0xFFFF8A3C, 0xFFFFC98A, 0xFFFF5B3A, 0xFFF2F2EA, 0xFF7FCF8A, 0xFF8FA6FF};
    private static final String[] LIGHT_NAMES = {"Orange", "Warmweiß", "Rot", "Weiß", "Grün", "Blau"};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private FrameLayout root;
    private int mode = HOME, world, season, light, volume, minutes, tale, page, hand;
    private boolean sound, hard, birthday;
    private long endsAt;
    private Scenery scenery;
    private HandView hands;
    private ImageView back;
    private TextView line, left;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            long now = SystemClock.elapsedRealtime();
            if (endsAt > 0 && mode != HOME && now >= endsAt) {
                endsAt = 0;
                leave();
                return;
            }
            if (left != null) left.setText(endsAt > 0 ? T.t("Geht in {0} aus", Ui.countdown(endsAt - now)) : T.t("Bleibt an, bis du es beendest"));
            // Der Knopf wandert jede Minute ein wenig, damit auch nach Stunden nichts auf dem Bildschirm zurückbleibt.
            if (back != null) {
                int step = (int) (now / SleepMath.MIN % 6);
                back.setTranslationX(Ui.dp(TheaterActivity.this, 4 * (step < 4 ? step : 6 - step)));
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("theater", MODE_PRIVATE);
        world = limit(prefs.getInt("world", 0), World.ALL.length);
        season = limit(prefs.getInt("season", World.AUTO), World.SEASONS.length);
        light = limit(prefs.getInt("light", 0), LIGHTS.length);
        sound = prefs.getBoolean("sound", false);
        volume = prefs.getInt("volume", 35);
        minutes = prefs.getInt("minutes", 15);
        hard = prefs.getBoolean("hard", false);
        birthday = birthday();
        root = new FrameLayout(this);
        Ui.edges(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(root);
        home();
    }

    private static int limit(int i, int n) {
        return Math.max(0, Math.min(n - 1, i));
    }

    /** Ob heute eines der Kinder auf diesem Handy Geburtstag hat. */
    private boolean birthday() {
        LocalDate now = LocalDate.now();
        for (int id : Children.own(this)) {
            Store s = new Store(this, id);
            if (!s.hasBirthDay) continue;
            LocalDate d = LocalDate.ofEpochDay(s.settings.birthDay);
            if (d.getMonthValue() == now.getMonthValue() && d.getDayOfMonth() == now.getDayOfMonth() && d.isBefore(now)) return true;
        }
        return false;
    }

    private void save() {
        prefs.edit().putInt("world", world).putInt("season", season).putInt("light", light).putBoolean("sound", sound).putInt("volume", volume).putInt("minutes", minutes).putBoolean("hard", hard).apply();
    }

    private int seasonNow() {
        return season == World.AUTO ? World.season(LocalDate.now(), birthday) : season;
    }

    // ---------------------------------------------------------------- Übersicht

    private void clear() {
        if (scenery != null) scenery.run(false);
        if (hands != null) hands.run(false);
        scenery = null;
        hands = null;
        back = null;
        line = null;
        left = null;
        root.removeAllViews();
    }

    private void home() {
        clear();
        mode = HOME;
        endsAt = 0;
        quiet();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        bars(Ui.BG);
        LinearLayout column = Ui.column(this), box = Ui.column(this);
        column.setBackgroundColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        int pad = Ui.dp(this, 18);
        box.setPadding(pad, pad, pad, pad * 2);
        scroll.addView(box);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout top = Ui.row(this);
        if (!getIntent().getBooleanExtra(ALONE, false)) top.addView(Ui.icon(this, R.drawable.ic_back, "Zurück", this::finish), new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        top.addView(Ui.head(this, T.t("Schattentheater"), 26), Ui.share(this, 4));
        box.addView(top, Ui.full(this, 0));

        box.addView(Ui.title(this, T.t("Zuschauen")), Ui.full(this, 0));
        box.addView(Ui.text(this, T.t("Wählt eine Welt, die passenden Figuren kommen von selbst. Ein Tipp lässt sie hüpfen oder schickt eine neue los."), 14, Ui.DIM), Ui.full(this, 0));
        int[] faces = {Shade.HARE, Shade.FOX, Shade.OCTOPUS, Shade.ROCKET, Shade.COW, Shade.FIRE};
        for (int i = 0; i < World.ALL.length; i += 3) {
            LinearLayout row = Ui.row(this);
            for (int k = i; k < i + 3; k++) {
                int index = k;
                row.addView(tile(faces[k], World.ALL[k].name, () -> {
                    world = index;
                    save();
                    watch();
                }), Ui.share(this, k == i ? 0 : 8));
            }
            box.addView(row, Ui.full(this, i == 0 ? 12 : 8));
        }

        box.addView(Ui.title(this, T.t("Mitmachen")), Ui.full(this, 0));
        box.addView(card(Shade.DEER, "Theater spielen", "Eine Bühne mit Vorhang. Zieht die Figuren aus der Kiste und führt sie mit dem Finger. Ab etwa 3 Jahren.", this::pickStage), Ui.full(this, 0));
        box.addView(card(Shade.HEDGEHOG, "Suchspiel", "„Wo ist der Igel?“ Leicht ab etwa 2 Jahren, versteckt ab etwa 3 Jahren.", this::pickSeek), Ui.full(this, 8));
        box.addView(card(Shade.DOG, "Schatten mit der Hand", "So zeigt ihr Hund, Hase und Vogel an der Wand. Zuschauen ab dem Babyalter, mitmachen ab etwa 4 Jahren.", () -> hands(0)), Ui.full(this, 8));

        box.addView(Ui.title(this, T.t("Geschichten zum Vorlesen")), Ui.full(this, 0));
        for (int i = 0; i < Tales.ALL.length; i++) {
            int index = i;
            Tales.Tale t = Tales.ALL[i];
            box.addView(card(t.face, t.title, t.about, () -> tale(index)), Ui.full(this, i == 0 ? 0 : 8));
        }

        box.addView(Ui.title(this, T.t("Einstellungen")), Ui.full(this, 0));
        box.addView(Ui.text(this, T.t("Farbe des Lichts"), 15, Ui.TEXT), Ui.full(this, 0));
        LinearLayout colors = Ui.row(this);
        box.addView(colors, Ui.full(this, 6));
        colors(colors);
        box.addView(Ui.text(this, T.t("Jahreszeit"), 15, Ui.TEXT), Ui.full(this, 14));
        TextView now = Ui.text(this, "", 13, Ui.DIM);
        box.addView(Ui.grid(this, World.SEASONS, season, i -> {
            season = i;
            save();
            explain(now);
        }), Ui.full(this, 6));
        box.addView(now, Ui.full(this, 6));
        explain(now);
        box.addView(Ui.text(this, T.t("Leise Geräusche passend zur Welt"), 15, Ui.TEXT), Ui.full(this, 14));
        box.addView(Ui.choice(this, new String[] {"Aus", "Leise", "Etwas lauter"}, !sound ? 0 : volume < 50 ? 1 : 2, i -> {
            sound = i > 0;
            volume = i == 2 ? 60 : 35;
            save();
        }), Ui.full(this, 6));
        box.addView(Ui.text(this, T.t("Timer in Minuten"), 15, Ui.TEXT), Ui.full(this, 14));
        FrameLayout timer = new FrameLayout(this);
        box.addView(timer, Ui.full(this, 6));
        timer(timer);
    }

    private void explain(TextView v) {
        v.setText(season == World.AUTO ? T.t("Heute: {0}. Am Geburtstag eines Kindes gibt es Torte und Luftballons.", T.t(World.SEASONS[seasonNow()])) : T.t("Im Meer und im Weltall ist nur der Geburtstag zu sehen."));
    }

    private void timer(FrameLayout box) {
        box.removeAllViews();
        box.addView(Ui.timerRow(this, minutes, m -> {
            minutes = m;
            save();
            timer(box);
        }));
    }

    private void colors(LinearLayout row) {
        row.removeAllViews();
        for (int i = 0; i < LIGHTS.length; i++) {
            int index = i;
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(LIGHTS[i]);
            g.setStroke(Ui.dp(this, 4), i == light ? Ui.TEXT : Ui.BG);
            dot.setBackground(g);
            dot.setContentDescription(T.t(LIGHT_NAMES[i]));
            dot.setSelected(i == light);
            dot.setOnClickListener(v -> {
                light = index;
                save();
                home();
            });
            FrameLayout cell = new FrameLayout(this);
            cell.addView(dot, new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48), Gravity.CENTER));
            row.addView(cell, Ui.share(this, 0));
        }
    }

    /** Kleines Bild einer Figur vor dem Licht. */
    private final class Face extends View {
        private final Shade shade = new Shade();
        private final int kind;

        Face(int kind) {
            super(TheaterActivity.this);
            this.kind = kind;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = Math.min(getWidth(), getHeight()) * 0.78f;
            shade.colors(Scenery.INK, LIGHTS[light]);
            c.translate(getWidth() / 2f, Shade.air(kind) ? getHeight() * 0.5f : getHeight() / 2f + u * (kind == Shade.DEER ? 0.58f : 0.42f));
            c.scale(u, u);
            if (kind == Shade.DEER) c.scale(0.82f, 0.82f);
            shade.draw(c, kind, 0.4);
        }
    }

    private FrameLayout face(int kind) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.box(this, LIGHTS[light], 14));
        f.addView(new Face(kind), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return f;
    }

    private LinearLayout tile(int kind, String name, Runnable action) {
        LinearLayout box = Ui.column(this);
        int p = Ui.dp(this, 8);
        box.setPadding(p, p, p, p);
        box.setBackground(Ui.box(this, Ui.SURFACE, Ui.ROUND));
        box.addView(face(kind), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 84)));
        TextView t = Ui.text(this, T.t(name), 14, Ui.TEXT);
        t.setTypeface(Ui.STRONG);
        t.setGravity(Gravity.CENTER);
        box.addView(t, Ui.full(this, 7));
        box.setOnClickListener(v -> action.run());
        return box;
    }

    private LinearLayout card(int kind, String name, String about, Runnable action) {
        LinearLayout row = Ui.row(this), box = Ui.column(this);
        int p = Ui.dp(this, 10);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.box(this, Ui.SURFACE, Ui.ROUND));
        row.addView(face(kind), new LinearLayout.LayoutParams(Ui.dp(this, 68), Ui.dp(this, 68)));
        TextView t = Ui.text(this, T.t(name), 16, Ui.TEXT);
        t.setTypeface(Ui.STRONG);
        box.addView(t);
        box.addView(Ui.text(this, T.t(about), 13, Ui.DIM), Ui.full(this, 2));
        row.addView(box, Ui.share(this, 12));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private void pickStage() {
        new Popup(this).setTitle(T.t("Wo soll das Stück spielen?")).setItems(T.all(World.names()), (d, i) -> {
            world = i;
            save();
            stage();
        }).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    private void pickSeek() {
        LinearLayout box = Ui.column(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p / 2, p, 0);
        box.addView(Ui.text(this, T.t("Wie schwer?"), 15, Ui.TEXT), Ui.full(this, 0));
        box.addView(Ui.choice(this, new String[] {"Leicht, ab etwa 2 Jahren", "Versteckt, ab etwa 3 Jahren"}, hard ? 1 : 0, i -> hard = i == 1), Ui.full(this, 6));
        box.addView(Ui.text(this, T.t("In welcher Welt?"), 15, Ui.TEXT), Ui.full(this, 16));
        box.addView(Ui.grid(this, World.names(), world, i -> world = i), Ui.full(this, 6));
        box.addView(Ui.text(this, T.t("Das Alter ist nur ein Anhaltspunkt. Jedes Kind hat sein eigenes Tempo."), 13, Ui.DIM), Ui.full(this, 12));
        new Popup(this).setTitle(T.t("Suchspiel")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Los geht’s"), (d, w) -> {
            save();
            seek();
        }).show();
    }

    // ---------------------------------------------------------------- Vorstellung

    private void enter(int mode, View stage) {
        clear();
        this.mode = mode;
        endsAt = minutes > 0 ? SystemClock.elapsedRealtime() + minutes * SleepMath.MIN : 0;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (stage instanceof Scenery) {
            scenery = (Scenery) stage;
            scenery.setBackgroundColor(LIGHTS[light]);
            scenery.light(LIGHTS[light]);
            bars(LIGHTS[light]);
        }
        back = Ui.icon(this, R.drawable.ic_back, "Zurück", this::leave);
        back.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        back.setBackground(Ui.box(this, 0x66000000, 24));
        back.setAlpha(0.75f);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48), Gravity.TOP | Gravity.LEFT);
        int m = Ui.dp(this, 10);
        p.setMargins(m, m, m, m);
        root.addView(back, p);
        tick.run();
    }

    private void bars(int color) {
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);
    }

    private void leave() {
        if (mode == HOME) finish();
        else home();
    }

    private void watch() {
        ShadowView v = new ShadowView(this);
        enter(WATCH, v);
        begin(v, world);
    }

    private void begin(Scenery v, int world) {
        // Zu den Geschichten passt nicht jede Jahreszeit.
        v.scene(World.ALL[world], mode == TALE ? World.NONE : seasonNow());
        v.run(true);
        if (!sound) return;
        // Läuft schon Musik oder ein Geräusch von euch, bleibt es dabei.
        if (Sounds.playing != Sounds.NONE) return;
        before = Sounds.volume;
        Sounds.setVolume(volume);
        Sounds.start(this, World.ALL[world].sound, minutes * SleepMath.MIN);
    }

    private float before = -1;

    private void quiet() {
        if (before < 0) return;
        if (Sounds.playing >= Synth.NAMES.length) Sounds.stop();
        Sounds.volume = before;
        before = -1;
    }

    private void stage() {
        PuppetView v = new PuppetView(this);
        enter(PLAY, v);
        begin(v, world);
        if (!prefs.getBoolean("knows", false)) {
            hint(T.t("Zieht eine Figur aus der Kiste auf die Bühne. Zurück in die Kiste räumt ihr sie weg. Ein Tipp auf den Vorhang macht ihn zu und wieder auf."), 9000);
            prefs.edit().putBoolean("knows", true).apply();
        }
    }

    private void hint(String s, long time) {
        TextView t = plate(s, 15);
        handler.postDelayed(() -> root.removeView(t), time);
    }

    /** Text auf dunklem Grund oben im Bild, rechts neben dem Knopf. */
    private TextView plate(String s, int size) {
        TextView t = Ui.text(this, s, size, 0xFFFFF1E0);
        t.setTypeface(Ui.STRONG);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 14);
        t.setPadding(p, p * 2 / 3, p, p * 2 / 3);
        t.setBackground(Ui.box(this, 0xE0281A12, 20));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        l.setMargins(Ui.dp(this, 76), Ui.dp(this, 12), Ui.dp(this, 14), 0);
        root.addView(t, l);
        return t;
    }

    private void seek() {
        SeekView v = new SeekView(this, k -> {
            if (line == null) line = plate("", 20);
            line.setText(k >= 0 ? T.t("Wo ist {0}?", T.t(Shade.NAMES[k])) : T.t("Da ist {0}!", T.t(Shade.NAMES[-1 - k])));
        });
        enter(SEEK, v);
        begin(v, world);
        v.start(hard);
    }

    private void tale(int index) {
        tale = index;
        page = 0;
        TaleView v = new TaleView(this);
        Tales.Tale t = Tales.ALL[index];
        LinearLayout column = Ui.column(this);
        column.setBackgroundColor(0xFF1C120D);
        column.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = Ui.column(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p * 3 / 4, p, p * 3 / 4);
        TextView text = Ui.text(this, "", 19, 0xFFF3DCC4);
        text.setLineSpacing(0, 1.25f);
        android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
        boolean flat = screen.widthPixels > screen.heightPixels;
        // Am Computer und quer bleibt die Zeile kurz genug zum Vorlesen.
        text.setMinHeight(Ui.dp(this, flat ? 80 : 150));
        box.addView(text, Ui.full(this, 0));
        LinearLayout row = Ui.row(this);
        TextView before = Ui.button(this, T.t("Zurück"), false, null), next = Ui.button(this, "", false, null), at = Ui.text(this, "", 14, 0xFFB99A80);
        at.setGravity(Gravity.CENTER);
        row.addView(before, Ui.share(this, 0));
        row.addView(at, new LinearLayout.LayoutParams(Ui.dp(this, 64), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(next, Ui.share(this, 0));
        box.addView(row, Ui.full(this, 12));
        LinearLayout.LayoutParams narrow = new LinearLayout.LayoutParams(Math.min(screen.widthPixels, Ui.dp(this, 760)), ViewGroup.LayoutParams.WRAP_CONTENT);
        narrow.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(box, narrow);
        enter(TALE, column);
        bars(0xFF1C120D);
        scenery = v;
        v.setBackgroundColor(LIGHTS[light]);
        v.light(LIGHTS[light]);
        begin(v, t.world);
        for (TextView b : new TextView[] {before, next}) {
            b.setBackground(Ui.box(this, 0xFF3A261B, Ui.ROUND));
            b.setTextColor(0xFFF3DCC4);
        }
        Runnable show = () -> {
            text.setText(T.t(t.pages[page].text));
            at.setText(page + 1 + " / " + t.pages.length);
            before.setAlpha(page == 0 ? 0.35f : 1);
            next.setText(T.t(page == t.pages.length - 1 ? "Gute Nacht" : "Weiter"));
            v.page(t.pages[page]);
        };
        before.setOnClickListener(x -> {
            if (page == 0) return;
            page--;
            show.run();
        });
        next.setOnClickListener(x -> {
            if (page == t.pages.length - 1) {
                leave();
                return;
            }
            page++;
            show.run();
        });
        show.run();
    }

    private void hands(int pose) {
        hand = pose;
        LinearLayout column = Ui.column(this), box = Ui.column(this);
        column.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 16);
        box.setPadding(p, Ui.dp(this, 64), p, p);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        HandView v = new HandView(this);
        v.pose(pose);
        TextView how = Ui.text(this, T.t(HandView.HOW[pose]), 16, Ui.TEXT);
        box.addView(Ui.choice(this, HandView.NAMES, pose, i -> {
            v.pose(i);
            how.setText(T.t(HandView.HOW[i]));
        }), Ui.full(this, 0));
        box.addView(Ui.text(this, T.t("Zuerst eure Hände, daneben oder darunter der Schatten an der Wand"), 13, Ui.DIM), Ui.full(this, 12));
        box.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 440)));
        box.addView(how, Ui.full(this, 14));
        box.addView(Ui.text(this, T.t("So wird der Schatten scharf: Macht das Zimmer dunkel und legt eine kleine Lampe oder das Handy mit eingeschalteter LED zwei bis drei Meter vor die Wand. Haltet die Hände näher an die Wand als an das Licht."), 14, Ui.DIM), Ui.full(this, 12));
        if (Torch.findCamera(this) != null) box.addView(Ui.button(this, T.t("LED ein- oder ausschalten"), false, x -> {
            if (Torch.on) Torch.turnOff();
            else Torch.turnOn(this, 100, 10 * SleepMath.MIN);
        }), Ui.full(this, 14));
        box.addView(Ui.text(this, T.t("Leuchtet nie jemandem in die Augen, auch nicht kurz."), 14, Ui.DIM), Ui.full(this, 8));
        enter(HANDS, column);
        bars(Ui.BG);
        hands = v;
        v.run(true);
    }

    @Override
    public void onBackPressed() {
        if (mode == HOME) super.onBackPressed();
        else leave();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (scenery != null) scenery.run(true);
        if (hands != null) hands.run(true);
        tick.run();
    }

    @Override
    protected void onStop() {
        if (scenery != null) scenery.run(false);
        if (hands != null) hands.run(false);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) quiet();
        if (mode == HANDS) Torch.turnOff();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
