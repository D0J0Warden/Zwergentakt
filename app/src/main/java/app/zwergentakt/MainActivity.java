package app.zwergentakt;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static final DateTimeFormatter DAY = T.date("EEEE, d. MMMM");
    private static final DateTimeFormatter DATE = T.date("d. MMMM yyyy");
    private HintEdge edge, quick;
    /** Ob der Hinweis zur umgestellten Datei gerade auf „Heute“ steht. */
    boolean moved;
    private PullSync pull;
    /** Blättern auf der gezeigten Seite, null = keine Seite zum Blättern. */
    Slide flip;
    /** Auf „Heute“ blättert die Tagesleiste mit dem Bogen durch die Tage, der Rest wechselt die Seite. */
    Slide days;
    /** Erstes und letztes Feld auf „Heute“, zwischen denen Wischen die Tage blättert. Überall sonst wechselt es die Seite. */
    android.view.View daysFrom, daysTo;

    static final int MUSIC_PAGE = 1, DIARY = 2, MORE = 4, ORGA = 5;
    /** Unterseiten von Tagebuch und Mehr, ab RITUAL von Heute. */
    static final int CATCH_UP = 10, TIPS = 11, CHECKUPS = 12, VACCINES = 13, GROWTH = 14, FOODS = 15, SITTER = 16, SHIFT = 17,
            STOCK = 18, TEETH = 19, ALBUM = 20, HANDOVER = 21, WEEK = 22, SOURCES = 23, SETTINGS = 24, RITUAL = 25, CALM = 26, DUTY = 27,
            HABITS = 28, PUMP = 29, POTTY = 30, CARDS = 31, WORDS = 32, DAYCARE = 33, SCHOOL = 34, TASKS = 35, CHORES = 36, MONEY = 37, MEDIA = 38, EMERGENCY = 39, SAND = 40, START = 41, WISHES = 42, WHY = 43, GRAND = 44, HOBBIES = 45, ME = 46, PASS = 47, WEEKS = 48, MIDWIFE = 49, WHERE = 50, MENUS = 51, TRACK = 52, TILES = 53, FAMILIES = 54, BOARD = 55, JOBS = 56, POLLS = 57, MEALS = 58, HOLIDAYS = 59, EXAMS = 60, ROLES = 61, SHOP = 62, EVENINGS = 63, CARE = 64, NEED = 65, FAQ = 66, SEARCH = 67, TRASH = 68, TRIP = 69, BUY = 70, DATES = 71, BUDGET = 72, ORG = 73, LINKS = 74, SHIELD = 75, GIFTS = 76, LIMITS = 77, DINNER = 78, BINS = 79, ABOUT = 80;
    /** Angabe im Intent: Diese Seite öffnen. */
    static final String OPEN = "open", CHILD = "child";
    private static final int SAVE_BACKUP = 10, OPEN_BACKUP = 11, SAVE_CSV = 12, FOLDER = 13, MUSIC = 14;
    static final int NEW_FAMILY = 15, OPEN_FAMILY = 16;
    private static final int REPORT = 17, CAMERA = 18, GALLERY = 19, SCAN = 20, SAVE_MEDIA = 21, PDF = 91, OPEN_MEDIA = 22;
    static final int FORGOT = 23, SPEECH = 24;
    private static final int SAVE_RECOVERY = 27, PHOTOS = 25, SAVE_BOOK = 26, SAVE_JSON = 28, PARTS = 29, SAVE_DATES = 30, SAVE_PLAN = 31, SAVE_ICS = 32;
    static final int OPEN_DATES = 33, OPEN_BINS = 34;

    interface TimeCallback {
        void set(long millis);
    }

    final Handler handler = new Handler(Looper.getMainLooper());
    final ZoneId zone = ZoneId.systemDefault();
    Store store;
    Account account;
    private StatsPage stats;
    private CatchUpPage catchUp;
    DiaryPage diary;
    MorePage more;
    SettingsPage settings;
    FamiliesPage families;
    /** Ob die Seite gerade alle Kinder zusammen zeigt, siehe AllPage. */
    boolean all;
    ParentPage parents;
    TeamPage team;
    Shopping shopping;
    TileEdit edit;
    SchoolPage school;
    MenuPage menus;
    /** Nach dem Öffnen eines gemeinsamen Profils: gleich nach dem Einladungscode fragen, falls er fehlt. */
    boolean askCode;
    CarePage care;
    StockPage stock;
    HandPage hands;
    KeepPage keep;
    LifePage life;
    TilePage tiles;
    private WherePage where;
    HobbyPage hobbies;
    FindPage find;
    TripPage trips;
    BudgetPage budget;
    PlacePage place;
    LinkPage links;
    DatesPage dates;
    private GiftPage gifts;
    AboutPage about;
    DinnerPage dinner;
    BinPage bins;
    After after;
    AlbumPage album;
    MePage me;
    PassPage pass;
    StartPage start;
    Spots spots;
    /** Der Hinweis zum Abgleich, wie er gerade auf der Seite steht. */
    private String stuck = "";
    final SourcesPage sources = new SourcesPage(this);
    private final TodayPage today = new TodayPage(this);
    private java.util.function.Consumer<java.io.File> onPhoto;
    private java.util.function.Consumer<List<AlbumPage.Shot>> onPhotos;
    private int photoSide = Media.SIDE;
    private java.util.function.Consumer<String> onCode;
    private ScrollView scroll;
    private LinearLayout page, tabs, guide;
    SyncBar syncBar;
    int tab;
    /** Der Weg zur jetzigen Seite: Reiter, Stelle auf der Seite und ob sie alle Kinder zeigte. */
    private final java.util.ArrayList<int[]> trail = new java.util.ArrayList<>();
    /** Als Object, weil es die Klasse erst ab Android 13 gibt. */
    /** Kind für die Sicherung, die gerade gespeichert wird, -1 = alle. */
    private int backupOf = -1;
    private Object backCall;
    private boolean backWatched;
    private TextView soundStatus, nurseStatus;
    /** Letzter Eintrag per Knopfdruck, lässt sich kurz zurücknehmen. */
    private Event undo;
    /** Was beim Zurücknehmen sonst noch zurückgeht, etwa ein Beutel aus dem Vorrat. */
    private Runnable undoAlso;
    private long undoUntil, drawn;
    private int reportDays;

    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(this);
            refresh();
            if (Sync.due(MainActivity.this)) {
                if (Sync.eager()) Sync.hurry(MainActivity.this);
                syncNow();
            } else syncBar.show();
            boolean nursing = tab == 0 && store.nurseStart != 0;
            if (tab == 0 && (!nursing || SystemClock.elapsedRealtime() - drawn > 20_000)) render();
            else if (nursing) showNurse();
            else if (tab == 1) showSoundStatus();
            asking();
            handler.postDelayed(this, tab == 1 || nursing ? 1000 : 20_000);
        }
    };

    /** Fragt nach vergangenen Terminen, aber nie mitten in etwas anderem. */
    private void asking() {
        if (visible && hasWindowFocus() && !typing() && !spots.active() && !edit.on() && tab != START && start.tour.trying() < 0 && store.hasBirthDay) after.ask();
    }

    /** Die App ist gerade zu sehen und gleicht selbst ab. */
    static boolean visible;
    /** Höhe der Bedienleiste von Android unten und die Fläche dahinter. */
    int below;
    private View foot;

    private final Sync.Host host = new Sync.Host() {
        @Override
        public Store store() {
            if (!hasWindowFocus()) return null;
            refresh();
            return store;
        }

        @Override
        public void synced(boolean changed) {
            syncBar.show();
            if (Sync.confirmed()) toast(T.t("Dein Stand ist bei allen anderen angekommen."));
            if (askCode && Sync.locked(MainActivity.this) >= 0 && hasWindowFocus()) {
                askCode = false;
                int home = Sync.locked(MainActivity.this);
                if (!Sync.code(MainActivity.this, home).isEmpty()) toast(T.t("Der Code stimmt nicht."));
                VaultForm.enterCode(MainActivity.this, home);
            }
            if (Children.active(MainActivity.this) != store.id) reload();
            if (changed && hasWindowFocus() && !typing() || (tab == MORE || tab == ORGA || tab == FAMILIES) && !typing() || (tab == STOCK || tab == 0 && (!Sync.blocked(MainActivity.this, store.id).equals(stuck) || Sync.moved(MainActivity.this, 3 * SleepMath.DAY) != moved)) && hasWindowFocus()) render();
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        Sounds.setVolume(store.volume);
        account = new Account(this);
        stats = new StatsPage(this);
        catchUp = new CatchUpPage(this);
        diary = new DiaryPage(this);
        more = new MorePage(this);
        settings = new SettingsPage(this);
        menus = new MenuPage(this);
        care = new CarePage(this);
        stock = new StockPage(this);
        hands = new HandPage(this);
        keep = new KeepPage(this);
        life = new LifePage(this);
        tiles = new TilePage(this);
        where = new WherePage(this);
        after = new After(this);
        hobbies = new HobbyPage(this);
        find = new FindPage(this);
        trips = new TripPage(this);
        budget = new BudgetPage(this);
        place = new PlacePage(this);
        links = new LinkPage(this);
        dates = new DatesPage(this);
        gifts = new GiftPage(this);
        about = new AboutPage(this);
        dinner = new DinnerPage(this);
        bins = new BinPage(this);
        album = new AlbumPage(this);
        me = new MePage(this);
        pass = new PassPage(this);
        families = new FamiliesPage(this);
        team = new TeamPage(this);
        shopping = new Shopping(this);
        edit = new TileEdit(this);
        school = new SchoolPage(this);
        parents = new ParentPage(this);
        start = new StartPage(this);
        if (state == null && StartPage.wanted(this, store)) tab = START;
        if (state != null) {
            tab = state.getInt("tab");
            int[] way = state.getIntArray("trail");
            for (int i = 0; way != null && i + 2 < way.length; i += 3) trail.add(new int[] {way[i], way[i + 1], way[i + 2]});
            start.tour.trying(state.getInt("tour", -1));
        }

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            // Die Fläche hinter Gestenstrich oder den drei Tasten gehört zu den Reitern. Die Tastatur schiebt dagegen alles nach oben.
            int all = in.getSystemWindowInsetBottom();
            below = Math.min(all, in.getStableInsetBottom());
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), all - below);
            // Ein leeres View mit WRAP_CONTENT nähme den ganzen Platz, deshalb die Höhe fest setzen.
            if (foot.getLayoutParams().height != below) {
                foot.getLayoutParams().height = below;
                foot.requestLayout();
            }
            return in;
        });
        Ui.edges(this);
        pull = new PullSync(this);
        scroll = pull;
        page = Ui.column(this);
        int pad = Ui.dp(this, 20);
        page.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 28));
        scroll.addView(page);
        root.addView(pull.head);
        FrameLayout over = new FrameLayout(this);
        // Im Browser wüchse der Rahmen sonst mit der Seite, statt sie rollen zu lassen.
        over.setMinimumHeight(0);
        over.addView(scroll);
        pull.over(page, over);
        // Der letzte Eintrag der Seite soll nicht unter dem Knopf zum Abgleichen liegen.
        if (SyncCorner.here()) page.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 80));
        edge = new HintEdge(this, over, false);
        quick = new HintEdge(this, over, true);
        root.addView(over, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        guide = Ui.column(this);
        root.addView(guide);
        syncBar = new SyncBar(this, SyncCorner.here() ? new SyncCorner(this, over) : null);
        root.addView(syncBar.view);
        tabs = Ui.row(this);
        tabs.setBackgroundColor(Ui.SURFACE);
        root.addView(tabs);
        foot = new View(this);
        root.addView(foot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        setContentView(root);
        spots = new Spots(this, root, scroll, page, tabs);

        render();
        if (state == null) receive(getIntent());
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putIntArray("trail", trail.stream().flatMapToInt(java.util.Arrays::stream).toArray());
        out.putInt("tour", start.tour.trying());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        receive(intent);
    }

    @Override
    protected void onStart() {
        super.onStart();
        VaultForm.renew(this);
        visible = true;
        Notes.seen(this);
        if (ParentLock.closed(this, ParentLock.area(tab))) tab = 0;
        SyncJob.plan(this);
        Sources.plan(this);
        Updates.plan(this);
        ShortcutActivity.offer(this, store);
        // Widget oder Sticker können inzwischen etwas eingetragen haben.
        if (store.seen != Store.revision) store = new Store(this);
        if (Sync.any(this)) syncNow();
        handler.postDelayed(() -> Mail.idle(this), 3000);
        AutoBackup.run(this, store);
        Media.tidy(this, store);
        for (int f : Homes.ids(this)) Media.tidy(this, new Store(this, f));
        SleepWidget.update(this);
        if (store.watch) SleepNote.all(this);
        Sounds.listener = () -> {
            if (tab <= 1 || tab == RITUAL) render();
        };
        render();
        tick.run();
        if (tab == 0 && !spots.active()) Fresh.open(this);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        // Über Kachel oder Benachrichtigung kann etwas dazugekommen sein, ohne dass die App zu war.
        if (focus && store != null && store.seen != Store.revision) {
            refresh();
            if (!typing()) render();
        } else if (focus && store != null) shopping.redrawn();
        // Beim Start und nach jedem Dialog: vorher war der Abgleich zurückgestellt.
        if (focus && store != null && Sync.due(this)) syncNow();
        // Etwas später, weil auf ein Fenster oft gleich das nächste folgt, etwa Tag und Uhrzeit.
        if (focus && store != null) handler.postDelayed(this::asking, 1200);
    }

    @Override
    protected void onStop() {
        Sounds.listener = null;
        ParentLock.left(this, tab);
        Voice.leave();
        Speech.leave();
        handler.removeCallbacks(tick);
        visible = false;
        // Auch wenn gerade ein Abgleich läuft, soll der letzte Eintrag nicht liegen bleiben.
        Sync.secure(this);
        if (Sync.leaving(this)) Sync.run(this, null);
        super.onStop();
    }

    // ---------------------------------------------------------------- Aufbau

    /** Seiten, die es nur in der vollständigen Fassung gibt. */
    private static boolean gone(int t) {
        return !Edition.medical && (t == VACCINES || t == PASS || t == WHERE || t == MIDWIFE);
    }

    void open(int t) {
        if (gone(t)) t = ORGA;
        if (!allowed(t)) t = 0;
        show(t);
    }

    /** Ob die Rolle dieses Handys die Seite zeigt. */
    boolean allowed(int t) {
        return (Rights.team(t) ? team.opens(t) : store.rights == null || store.rights.opens(t)) && (!Sync.child(this) || KidPage.open(t, store.role));
    }

    private void show(int t) {
        if (t != tab) StartPage.OPEN.clear();
        if (t != tab && ParentLock.closed(this, ParentLock.area(t))) {
            ParentLock.guard(this, ParentLock.area(t), () -> show(t));
            return;
        }
        int[] stop = null;
        if (t != tab) {
            // Eine Seite, die auf dem Weg lag, geht wieder an derselben Stelle auf.
            for (int i = trail.size() - 1; i >= 0 && stop == null; i--) if (trail.get(i)[0] == t) {
                stop = trail.get(i);
                trail.subList(i, trail.size()).clear();
            }
            if (stop == null && !sub(t)) trail.clear();
            else if (stop == null && tab != START) trail.add(new int[] {tab, scroll.getScrollY(), all ? 1 : 0});
            all = stop != null && stop[2] == 1;
        }
        if (t != tab) edit.stop();
        more.close();
        find.close();
        dates.find.close();
        refresh();
        tab = t;
        today.reset();
        if (stop == null) diary.fresh();
        if (stop == null && t == DATES) dates.fresh();
        render();
        scroll.scrollTo(0, 0);
        if (stop != null) settle(stop[1]);
        tick.run();
    }

    /** Erst wenn die Seite angeordnet ist, steht fest, wie weit sie sich schieben lässt. */
    private void settle(int y) {
        if (y <= 0) return;
        page.addOnLayoutChangeListener(new android.view.View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(android.view.View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                page.removeOnLayoutChangeListener(this);
                scroll.scrollTo(0, y);
            }
        });
        int now = tab;
        page.postDelayed(() -> {
            if (tab == now && scroll.getScrollY() == 0) scroll.scrollTo(0, y);
        }, 60);
    }

    void render() {
        watchBack();
        SleepMath.mark(store.sleeps, store.settings, System.currentTimeMillis(), zone);
        page.removeAllViews();
        flip = days = null;
        daysFrom = daysTo = null;
        soundStatus = null;
        nurseStatus = null;
        drawn = SystemClock.elapsedRealtime();
        stuck = Sync.blocked(this, store.id);
        all &= AllPage.has(tab) && Children.several(this) && !Sync.child(this);
        if (kids()) KidsBar.draw(this, page, tab == 0, AllPage.has(tab) && !Sync.child(this));
        boolean child = Sync.child(this);
        if (!allowed(tab)) tab = 0;
        if (tab == 0 && !all) Homes.follow(this);
        if (child && tab == 0) KidPage.draw(this, page);
        else if (all) AllPage.draw(this, page, tab);
        else if (tab == 0) sleepPage();
        else if (tab == 1) musicPage();
        else if (tab == DIARY) diary.draw(page);
        else if (tab == 3) stats.draw(page);
        else if (tab == MORE) more.draw(page);
        else if (tab == ORGA) more.drawOrga(page);
        else if (tab == TIPS) more.drawTips(page);
        else if (tab == CHECKUPS) more.drawCheckups(page);
        else if (tab == VACCINES) care.vaccines(page);
        else if (tab == GROWTH) care.growth(page);
        else if (tab == FOODS) care.foods(page);
        else if (tab == SITTER) care.sitter(page);
        else if (tab == SHIFT) care.shift(page);
        else if (tab == STOCK) stock.draw(page);
        else if (tab == TEETH) keep.teeth(page);
        else if (tab == ALBUM) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            album.draw(page);
        }
        else if (tab == HANDOVER) keep.handover(page);
        else if (tab == WEEK) keep.week(page);
        else if (tab == SOURCES) sources.draw(page);
        else if (tab == SETTINGS) settings.draw(page);
        else if (tab == MENUS) menus.draw(page);
        else if (tab == TRACK) new TrackPage(this).draw(page);
        else if (tab == NEED) new NeedPage(this).draw(page);
        else if (tab == FAMILIES) families.draw(page);
        else if (tab == BOARD || tab == JOBS || tab == POLLS || tab == SHOP || tab == ROLES) team.draw(page, tab);
        else if (tab == MEALS || tab == HOLIDAYS || tab == EXAMS) school.draw(page, tab);
        else if (tab == EVENINGS) parents.draw(page);
        else if (tab == SEARCH || tab == TRASH) find.draw(page, tab);
        else if (tab == TRIP) trips.draw(page);
        else if (tab == BUDGET) budget.draw(page);
        else if (tab == GIFTS) gifts.draw(page);
        else if (tab == ABOUT) about.draw(page);
        else if (tab == DINNER) dinner.draw(page);
        else if (tab == BINS) bins.draw(page);
        else if (tab == ORG) place.draw(page);
        else if (tab == LINKS) links.draw(page);
        else if (tab == DATES) dates.draw(page);
        else if (tab == BUY) new BuyPage(this).draw(page);
        else if (tab == CARE) hands.draw(page);
        else if (tab == TILES) tiles.draw(page);
        else if (tab == RITUAL) new Ritual(this).draw(page);
        else if (tab == CALM) new CalmPage(this).draw(page);
        else if (tab == DUTY) new DutyPage(this).draw(page);
        else if (tab == START) start.draw(page);
        else if (tab == WHY) start.why(page);
        else if (tab == FAQ) start.faq(page);
        else if (tab == SHIELD) ShieldPage.draw(this, page);
        else if (tab == LIMITS) LimitsPage.draw(this, page);
        else if (tab == GRAND) new GrandPage(this).draw(page);
        else if (tab == HOBBIES) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            hobbies.draw(page);
        } else if (tab == ME) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            me.draw(page);
        } else if (tab == PASS) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            pass.draw(page);
        } else if (tab == WHERE) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            where.draw(page);
        } else if (tab == WEEKS || tab == MIDWIFE) {
            page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
            if (tab == WEEKS) new WeeksPage(this).first(page);
            else new WeeksPage(this).midwife(page);
        } else if (tab >= HABITS) life.draw(page, tab);
        else catchUp.draw(page);
        if (!child && tab != START) {
            TextView why = null;
            if (!all && spots.can(tab)) {
                why = Ui.button(this, "❓", false, v -> spots.page(tab, null));
                why.setContentDescription(T.t("Diese Seite erklären"));
            }
            Ui.tools(this, page, why);
            if (tab == MORE) more.foot(page);
        }
        start.tour.bar(guide);
        syncBar.show();
        tabs.removeAllViews();
        // Im Guide lenkt nichts ab.
        tabs.setVisibility(tab == START || child ? android.view.View.GONE : android.view.View.VISIBLE);
        foot.setBackgroundColor(tab == START || child ? Ui.BG : Ui.SURFACE);
        addTab(0, T.t("Heute"), R.drawable.ic_day);
        if (allowed(DIARY)) addTab(DIARY, T.t("Tagebuch"), R.drawable.ic_book);
        addTab(ORGA, T.t("Orga"), R.drawable.ic_plan);
        if (allowed(3)) addTab(3, T.t("Statistik"), R.drawable.ic_chart);
        addTab(MORE, T.t("Mehr"), R.drawable.ic_more);
        if (flip == null && !child && tab != START && start.tour.free()) flip = sub(tab) || section() != tab ? Slide.pages(this::back, null) : Slide.pages(beside(-1), beside(1));
        spots.redrawn();
        pull.redrawn();
        shopping.redrawn();
        edges();
    }

    /** Die beiden Leisten am Rand. */
    void edges() {
        // Auf einem Kinderhandy und im Guide bleibt der Rand frei.
        boolean bars = !Sync.child(this) && !all && tab != START && start.tour.free() && (!spots.active() || spots.rim());
        quick.show(bars && HintEdge.mode(this, true) != HintEdge.OFF);
        edge.show(bars && HintEdge.mode(this, false) != HintEdge.OFF, LimitsPage.has(this, tab), tab != SETTINGS && allowed(SETTINGS));
    }

    /** Eine davon, null = in den Einstellungen ausgeschaltet. */
    HintEdge edge(boolean left) {
        return HintEdge.mode(this, left) == HintEdge.OFF ? null : left ? quick : edge;
    }

    /** Der Reiter unten, zu dem die Seite gehört. */
    private int section() {
        switch (tab) {
            case CATCH_UP:
                return DIARY;
            case CALM:
                return 0;
            case TIPS:
            case SOURCES:
            case WHY:
            case FAQ:
            case SHIELD:
            case LIMITS:
            case GRAND:
            case WHERE:
            case ME:
            case SETTINGS:
            case MENUS:
            case TRACK:
            case NEED:
            case FAMILIES:
            case ROLES:
                return MORE;
            default:
                return sub(tab) ? ORGA : tab;
        }
    }

    /** Auf diesen Seiten geht es um ein bestimmtes Kind. */
    private boolean kids() {
        return tab != START && tab != MUSIC_PAGE && tab != RITUAL && !Rights.team(tab) && (tab == MORE || section() != MORE);
    }

    private static boolean sub(int t) {
        return t == MUSIC_PAGE || t >= CATCH_UP;
    }

    /** Zurück zu der Seite, von der aus diese geöffnet wurde, an dieselbe Stelle. */
    void back() {
        if (!start.tour.back()) open(trail.isEmpty() ? 0 : trail.get(trail.size() - 1)[0]);
    }

    /** Die Hauptseite daneben, in der Reihenfolge der Leiste unten. null = dort ist Schluss. */
    private Runnable beside(int by) {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        for (int t : new int[] {0, DIARY, ORGA, 3, MORE}) if (t == 0 || t == ORGA || t == MORE || allowed(t)) l.add(t);
        int i = l.indexOf(tab) + by;
        return i < 0 || i >= l.size() ? null : () -> {
            trail.clear();
            open(l.get(i));
        };
    }

    LinearLayout sheet() {
        return page;
    }

    private void addTab(int index, String name, int icon) {
        boolean on = index == section();
        int color = on ? Ui.ACCENT : Ui.DIM;
        LinearLayout l = Ui.column(this);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        l.setBackground(Ui.box(this, Ui.SURFACE, 0));
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        i.setImageTintList(ColorStateList.valueOf(color));
        // Der gewählte Reiter liegt auf einer hellen Pille.
        if (on) i.setBackground(Ui.box(this, Ui.RAISED, 16));
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        i.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        l.addView(i, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 32)));
        TextView label = Ui.text(this, name, 13, color);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        l.addView(label);
        l.setSelected(on);
        l.setContentDescription(T.t(name));
        l.setOnClickListener(v -> {
            // Ein Reiter beginnt immer oben.
            trail.clear();
            open(index);
        });
        tabs.addView(l, Ui.share(this, 0));
    }

    /** Übernimmt, was Widget, Sticker oder Abgleich inzwischen gespeichert haben, aber nicht unter einem offenen Dialog. */
    private void refresh() {
        if (store.seen != Store.revision && hasWindowFocus()) store = new Store(this);
    }

    /** Nach dem Teilen oder Annehmen: neu laden, anzeigen und gleich abgleichen. */
    void familyReady() {
        store = new Store(this);
        undo = null;
        // Im Guide geht es danach mit dem nächsten Schritt weiter.
        if (tab == START) start.loaded();
        else tab = FAMILIES;
        render();
        handler.postDelayed(this::syncNow, 500);
    }

    /** Für Dateinamen, bei nur einem Kind leer. */
    private String kid() {
        return Children.several(this) ? Children.name(this, store.id).replaceAll("[\\\\/:*?\"<>|]", " ") + " " : "";
    }

    /** Die Kinder auf diesem Handy haben sich geändert. */
    void reload() {
        store = new Store(this);
        undo = null;
    }

    void syncNow() {
        syncNow(() -> {});
    }

    /** false, wenn schon ein Abgleich läuft. Danach läuft end. */
    boolean syncNow(Runnable end) {
        boolean started = Sync.run(this, host, () -> {
            syncBar.show();
            end.run();
        });
        syncBar.show();
        return started;
    }

    void toast(String s) {
        Toast.makeText(this, T.t(s), Toast.LENGTH_LONG).show();
    }

    void note(String s) {
        page.addView(Ui.text(this, s, 14, Ui.DIM), Ui.full(this, 12));
    }

    /** Nach jeder Änderung am Schlaf: speichern, Wecker neu stellen, anzeigen. */
    void changed() {
        changed(store);
    }

    /** Beim Tippen in einem Suchfeld darf die Seite nicht neu aufgebaut werden. */
    boolean typing() {
        return more.typing() || find.typing() || dates.find.typing();
    }

    /** Dasselbe für ein anderes Kind oder eine Familie. */
    void changed(Store s) {
        s.save();
        ReminderReceiver.schedule(this, Homes.is(s.id) ? store : s);
        SleepWidget.update(this);
        render();
        if (Store.denied) toast(T.t("Das können in eurer Familie nur Eltern ändern."));
        Store.denied = false;
    }

    // ---------------------------------------------------------------- Schlaf

    /** Zeigt die Seite für alle Kinder zusammen. */
    void everyone() {
        all = true;
        render();
        scroll.scrollTo(0, 0);
    }

    /** Wechselt zu einem anderen Kind auf diesem Handy. */
    void choose(int child) {
        all = false;
        Children.select(this, child);
        Homes.follow(this);
        store = new Store(this);
        undo = null;
        SleepWidget.update(this);
        open(tab);
    }

    void addChild() {
        families.newKid();
    }

    /** Das neue Kind ist angelegt und gewählt. */
    void born() {
        all = false;
        store = new Store(this);
        undo = null;
        open(0);
        editProfile();
    }

    private void sleepPage() {
        long now = System.currentTimeMillis();
        LinearLayout head = Ui.row(this);
        String who = store.name.isEmpty() ? T.t("Dein Baby") : store.name;
        LinearLayout names = Ui.column(this);
        android.graphics.drawable.GradientDrawable round = new android.graphics.drawable.GradientDrawable();
        round.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        round.setColor(Ui.RAISED);
        ImageView face = Look.baby(this, store.asleep());
        face.setBackground(round);
        LinearLayout.LayoutParams small = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56));
        small.setMarginEnd(Ui.dp(this, 12));
        if (store.hasBirthDay) head.addView(face, small);
        names.addView(Ui.head(this, who, 26));
        if (store.hasBirthDay) names.addView(Ui.text(this, age(), 14, Ui.DIM));
        head.addView(names, Ui.share(this, 0));
        ImageView bell = team.bell();
        if (bell != null) {
            LinearLayout.LayoutParams before = new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48));
            before.setMarginEnd(Ui.dp(this, 8));
            head.addView(bell, before);
        }
        long quiet = WorkMode.quiet(this);
        ImageView work = Ui.icon(this, R.drawable.ic_work, quiet > 0 ? "Arbeitsmodus ausschalten" : "Arbeitsmodus einschalten", () -> WorkMode.toggle(this));
        work.setBackground(Ui.box(this, quiet > 0 ? Ui.ACCENT : Ui.SURFACE, Ui.ROUND));
        if (quiet > 0) work.setImageTintList(ColorStateList.valueOf(Ui.BG));
        work.setOnLongClickListener(v -> {
            WorkMode.show(this);
            return true;
        });
        if (store.hasBirthDay) head.addView(work, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        ImageView gear = Ui.icon(this, R.drawable.ic_gear, "Einstellungen", () -> open(SETTINGS));
        gear.setBackground(Ui.box(this, Ui.SURFACE, Ui.ROUND));
        LinearLayout.LayoutParams beside = new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48));
        beside.setMarginStart(Ui.dp(this, 8));
        head.addView(gear, beside);
        page.addView(head);
        if (quiet > 0) {
            LinearLayout row = Ui.row(this);
            row.addView(Ui.text(this, T.t("Arbeitsmodus bis {0} Uhr, dieses Handy bleibt still", Ui.clock(quiet)), 14, Ui.ACCENT), Ui.share(this, 4));
            row.addView(Ui.button(this, T.t("Anpassen"), false, v -> WorkMode.show(this)));
            page.addView(row, Ui.full(this, 10));
        }

        Updates.urgent(this);
        if (!store.hasBirthDay && (place.only(page) || hands.only(page))) return;
        if (!store.hasBirthDay) {
            LinearLayout.LayoutParams big = new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 160));
            big.gravity = Gravity.CENTER_HORIZONTAL;
            big.topMargin = Ui.dp(this, 24);
            page.addView(face, big);
            note(T.t("Mit dem Geburtstag berechnet die App, wann dein Baby wahrscheinlich wieder müde wird."));
            page.addView(Ui.button(this, T.t("Geburtstag eintragen"), true, v -> editProfile()), Ui.full(this, 20));
            // Wer umzieht oder ein zweites Handy einrichtet, muss nichts eintippen.
            if (!Children.several(this)) page.addView(Ui.button(this, T.t("Sicherung einlesen"), false, v -> openBackup()), Ui.full(this, 8));
            page.addView(Ui.button(this, T.t("Einladung annehmen"), false, v -> families.invited()), Ui.full(this, 8));
            return;
        }

        place.switcher(page, false);
        hands.quick(page);
        SleepMath.Sleep last = store.last();
        SleepMath.Forecast f = store.forecast();
        if (!store.tracks(Track.SLEEP)) {
            page.addView(Ui.title(this, T.t("Heute, {0}", Ui.day(java.time.LocalDate.now(zone)))));
            today.draw(page, f);
            TrackPage.offer(this, page);
            return;
        }
        if (!today.arrows(page)) return;
        ArcView arc = new ArcView(this);
        page.addView(arc, Ui.full(this, 4));
        if (store.asleep()) {
            boolean night = SleepMath.isNight(last, store.settings, zone);
            long from = f.wakeAt - f.wakeSpread, to = f.wakeAt + f.wakeSpread;
            arc.show(T.t("Schläft seit {0}", Ui.since(last.start)), Ui.span(now - last.start), now > to ? T.t("Wacht wohl bald auf, gerechnet war {0}", Ui.clock(f.wakeAt))
                    : T.t("{0} bis {1}{2}", (night ? T.t("Morgens wach etwa ") : T.t("Wacht etwa ")) + Ui.clock(from), Ui.clock(to), night ? "" : T.t(" auf")));
            arc.range(last.start, Math.round((to - last.start) * 1.08), now, from, to, true);
            if (f.through > 0) {
                TextView t = Ui.text(this, T.t("Als Nachtschlaf: wach etwa {0} Uhr", Ui.clock(f.through)), 15, Ui.TEXT);
                t.setGravity(Gravity.CENTER);
                page.addView(t, Ui.full(this, 4));
            }
            if (store.phases) phase(arc, new Phases(SleepMath.age(store.settings, now, zone), night, store.settings), now - last.start, now);
        } else if (last == null || (f.plan.isEmpty() && !f.nightWaking)) {
            arc.show(T.t("Bereit"), T.t("Los geht’s"), T.t("Tippe, sobald dein Baby schläft oder aufwacht"));
        } else if (f.nightWaking) {
            arc.show(T.t("Nachts wach seit"), Ui.span(now - last.end), T.t("Noch Nacht, am besten gleich weiterschlafen"));
        } else {
            SleepMath.Step s = f.plan.get(0);
            String below = now < s.from ? T.t("{0} bis {1}", (s.night ? T.t("Müde für die Nacht etwa ") : T.t("Müde etwa ")) + Ui.clock(s.from), Ui.clock(s.to))
                    : now <= s.to ? T.t("Könnte jetzt müde sein") : T.t("Schon länger wach als üblich");
            arc.show(T.t("Wach seit"), Ui.span(now - last.end), below);
            arc.range(last.end, Math.round((s.to - last.end) * 1.08), now, s.from, s.to, false);
        }

        if (store.asleep()) {
            page.addView(Ui.button(this, T.t("Aufgewacht"), true, v -> wake(System.currentTimeMillis())), Ui.full(this, 8));
        } else {
            page.addView(Ui.button(this, T.t("Eingeschlafen"), true, v -> fallAsleep()), Ui.full(this, 8));
            if (f.plan.isEmpty() && !f.nightWaking) {
                page.addView(Ui.button(this, T.t("Gerade aufgewacht: Schlaf nachtragen"), false,
                        v -> editSleep(null)), Ui.full(this, 8));
            }
        }
        daysTo = page.getChildAt(page.getChildCount() - 1);
        long event = last == null ? 0 : last.end == 0 ? last.start : last.end;
        if (last != null && now - event < 90 * SleepMath.MIN) {
            LinearLayout row = Ui.row(this);
            row.addView(Ui.text(this, (last.end == 0 ? T.t("Eingeschlafen ") : T.t("Aufgewacht ")) + Ui.since(event), 15, Ui.DIM), Ui.share(this, 4));
            for (int minutes : new int[] {5, 15}) {
                TextView b = Ui.button(this, "−" + minutes, false, v -> shift(last, minutes));
                b.setContentDescription(T.t("{0} Minuten früher", minutes));
                // Die Breite folgt dem Text, damit „−15“ auch bei großer Schrift in einer Zeile bleibt.
                b.setMaxLines(1);
                b.setMinWidth(Ui.dp(this, 58));
                b.setPadding(Ui.dp(this, 12), b.getPaddingTop(), Ui.dp(this, 12), b.getPaddingBottom());
                row.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginEnd(Ui.dp(this, 8));
            }
            row.addView(Ui.button(this, T.t("Uhrzeit"), false, v -> editSleep(last)));
            page.addView(row, Ui.full(this, 10));
        }

        AskCard.draw(this, page);
        today.draw(page, f);
        TrackPage.offer(this, page);
    }

    /** Geschätzter Leicht- und Tiefschlaf unter dem Bogen. */
    private void phase(ArcView arc, Phases p, long slept, long now) {
        // Neugeborene haben noch keinen Tiefschlaf im eigentlichen Sinn, dort heißt er ruhiger Schlaf.
        boolean small = SleepMath.age(store.settings, now, zone) < 3;
        String deep = small ? T.t("ruhiger Schlaf") : T.t("Tiefschlaf"), s;
        if (p.known(slept)) {
            arc.phases(p);
            long five = 5 * SleepMath.MIN;
            String at = Ui.clock(Math.round((now - slept + p.next(slept)) / (double) five) * five);
            s = p.deep(slept) ? T.t("Wohl {0}, leichter etwa ab {1}", deep, at) : T.t("Wohl {0} Schlaf, {1} etwa ab {2}", small ? T.t("unruhiger") : T.t("leichter"), deep, at);
        } else {
            long ten = 10 * SleepMath.MIN;
            s = T.t("Bisher etwa {0} {1}", Ui.span(Math.round(p.deepIn(slept) / (double) ten) * ten), deep);
        }
        TextView t = Ui.text(this, T.t("{0} (geschätzt)", s), 14, Ui.DIM);
        t.setGravity(android.view.Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 48));
        t.setOnClickListener(v -> new Popup(this).setTitle(T.t("Leicht- und Tiefschlaf"))
                .setMessage(T.t("Das Handy misst nichts. Die App rechnet nur mit dem Alter und der Zeit seit dem Einschlafen.\n\nEin Schlafzyklus dauert in diesem Alter im Mittel etwa {0} Minuten. Davon sind etwa {1} Minuten {2}. Die langen Striche im Bogen zeigen ihn.\n\nJedes Baby schläft anders, und mit jedem Zyklus wird die Schätzung ungenauer. Nach drei Zyklen nennt die App deshalb keine Uhrzeiten mehr. Die Werte stammen aus einer Studie mit 15 Kindern von 3 bis 24 Monaten. Für jüngere und ältere Kinder gelten andere Studien, und wann der Tiefschlaf im Zyklus beginnt, ist eine eigene Annahme.", p.cycle / SleepMath.MIN, (p.to - p.from) / SleepMath.MIN, deep))
                .setPositiveButton(T.t("Gut"), null).setNeutralButton(T.t("Studie"), (d, w) -> browse(Phases.URL)).show());
        page.addView(t, Ui.full(this, 0));
    }

    /** Die laufende Stillzeit und der letzte Eintrag. */
    void running() {
        if (store.nurseStart != 0) nurseCard();
        logged(page);
    }

    /** Der letzte Eintrag zum Zurücknehmen. */
    void logged(LinearLayout page) {
        if (undo != null && System.currentTimeMillis() < undoUntil && store.events.contains(undo)) {
            Event e = undo;
            LinearLayout row = Ui.row(this);
            String detail = e.detail();
            row.addView(Ui.text(this, T.t("{0} eingetragen", e.name() + (detail.isEmpty() ? "" : " " + detail)), 15, Ui.ACCENT), Ui.share(this, 4));
            row.addView(Ui.button(this, T.t("Ändern"), false, v -> diary.edit(e.type, e)));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMarginStart(Ui.dp(this, 8));
            row.addView(Ui.button(this, T.t("Rückgängig"), false, v -> {
                store.events.remove(e);
                if (undoAlso != null) undoAlso.run();
                undo = null;
                changed();
            }), p);
            page.addView(row, Ui.full(this, 8));
        }
    }

    /** Langes Drücken öffnet den Dialog mit allen Angaben. */
    TextView quickButton(String name, int type, Runnable action) {
        TextView b = Ui.button(this, name, false, v -> action.run());
        b.setMinHeight(Ui.dp(this, 56));
        b.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        b.setOnLongClickListener(v -> {
            diary.edit(type, null);
            return true;
        });
        return b;
    }

    void logged(Event e) {
        logged(e, null);
    }

    void logged(Event e, Runnable also) {
        undo = e;
        undoAlso = also;
        undoUntil = System.currentTimeMillis() + 60_000;
        changed();
    }

    private void nurseCard() {
        LinearLayout box = Ui.column(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        box.setBackground(Ui.box(this, Ui.SURFACE, Ui.ROUND));
        nurseStatus = Ui.head(this, "", 22);
        box.addView(nurseStatus);
        showNurse();
        LinearLayout row = Ui.row(this);
        row.addView(Ui.button(this, store.nurseIsRight ? T.t("Nach links") : T.t("Nach rechts"), false, v -> nurse(() -> Quick.swap(store, System.currentTimeMillis()))), Ui.share(this, 0));
        row.addView(Ui.button(this, store.nurseSince == 0 ? T.t("Weiter") : T.t("Pause"), false, v -> nurse(() -> Quick.pause(store, System.currentTimeMillis()))), Ui.share(this, 8));
        box.addView(row, Ui.full(this, 10));
        box.addView(Ui.button(this, T.t("Fertig gestillt"), true, v -> {
            Event e = Quick.finish(store, System.currentTimeMillis());
            if (e != null) logged(e);
            else {
                changed();
                toast(T.t("Unter einer Minute, nicht eingetragen"));
            }
        }), Ui.full(this, 8));
        page.addView(box, Ui.full(this, 8));
    }

    private void nurse(Runnable change) {
        change.run();
        store.save();
        render();
    }

    private void showNurse() {
        if (nurseStatus == null) return;
        long now = System.currentTimeMillis(), left = Quick.left(store, now), right = Quick.right(store, now);
        // Abgerundet, damit die Uhr vorwärts zählt.
        nurseStatus.setText((store.nurseSince == 0 ? T.t("Pause  ") : "") + (store.nurseIsRight ? T.t("Rechts {0}{1}", Ui.countdown(right - 999), left > 0 ? T.t("  links {0}", Ui.countdown(left - 999)) : "")
                : T.t("Links {0}{1}", Ui.countdown(left - 999), right > 0 ? T.t("  rechts {0}", Ui.countdown(right - 999)) : "")));
    }

    String feeding(Feeding f, long now) {
        String s = T.t("Zuletzt um {0} Uhr, vor {1}.", Ui.clock(f.last), Ui.span(now - f.last));
        if (f.next != 0) {
            s += f.next + 15 * SleepMath.MIN < now ? T.t(" Üblich sind etwa {0} Abstand, dein Baby könnte jetzt Hunger haben.", Ui.span(f.gap))
                    : T.t(" Nächster Hunger etwa {0} bis {1}.", Ui.clock(f.next - 15 * SleepMath.MIN), Ui.clock(f.next + 15 * SleepMath.MIN));
        }
        if (f.mlToday > 0) s += T.t(" Heute {0} ml{1}", Event.number(f.mlToday), f.mlUsual > 0 ? T.t(", üblich sind {0} ml am Tag.", Math.round(f.mlUsual)) : ".");
        return s;
    }

    void card(String name, String text, Runnable action) {
        card(name, text, action, Ui.SURFACE);
    }

    /** Mit „Gelesen“ rechts oben wie auf dem Zettel der Pinnwand, read == null ohne. */
    void card(String name, String text, Runnable action, Runnable read) {
        card(name, text, action, Ui.SURFACE);
        if (read == null) return;
        LinearLayout box = (LinearLayout) page.getChildAt(page.getChildCount() - 1), head = Ui.row(this);
        View title = box.getChildAt(0);
        box.removeViewAt(0);
        head.addView(title, Ui.share(this, 0));
        TextView b = Ui.text(this, T.t("Gelesen"), 15, Ui.ACCENT);
        b.setTypeface(Ui.STRONG);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(Ui.dp(this, 48));
        b.setPaddingRelative(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        b.setOnClickListener(v -> read.run());
        head.addView(b);
        box.addView(head, 0);
        box.setPaddingRelative(Ui.dp(this, 16), Ui.dp(this, 2), 0, Ui.dp(this, 13));
    }

    void card(String name, String text, Runnable action, int color) {
        LinearLayout box = Ui.column(this);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        box.setBackground(Ui.box(this, color, Ui.ROUND));
        TextView title = Ui.text(this, name, 16, color == Ui.SURFACE ? Ui.ACCENT : Ui.TEXT);
        title.setTypeface(Ui.STRONG);
        box.addView(title);
        box.addView(Ui.text(this, text, 14, color == Ui.SURFACE ? Ui.DIM : Ui.TEXT));
        box.setOnClickListener(v -> action.run());
        page.addView(box, Ui.full(this, 10));
    }

    private String age() {
        SleepMath.Settings s = store.settings;
        LocalDate today = LocalDate.now(zone);
        String age = ageSince(LocalDate.ofEpochDay(s.birthDay), today);
        if (!SleepMath.early(s) || SleepMath.months(s.birthDay, System.currentTimeMillis(), zone) >= 24) return age;
        return age + (s.dueDay > today.toEpochDay() ? T.t(", vor dem errechneten Termin") : T.t(", korrigiert {0}", ageSince(LocalDate.ofEpochDay(s.dueDay), today)));
    }

    static String ageSince(LocalDate birth, LocalDate today) {
        java.time.Period p = java.time.Period.between(birth, today);
        int m = (int) p.toTotalMonths();
        if (m >= 24) return T.t("{0} Jahre{1}", m / 12, m % 12 == 0 ? "" : ", " + (m % 12 == 1 ? T.t("1 Monat") : T.t("{0} Monate", m % 12)));
        if (m >= 1) return m == 1 ? T.t("1 Monat alt") : T.t("{0} Monate alt", m);
        return p.getDays() == 1 ? T.t("1 Tag alt") : T.t("{0} Tage alt", p.getDays());
    }

    void fallAsleep() {
        long now = System.currentTimeMillis();
        String problem = store.check(null, now, 0);
        if (problem != null) {
            toast(problem);
            return;
        }
        store.sleeps.add(Quick.sleep(now));
        changed();
    }

    private void wake(long now) {
        SleepMath.Sleep last = store.last();
        if (SleepMath.tooShort(last.start, now)) {
            // Meist versehentlich getippt.
            store.sleeps.remove(last);
            toast(T.t("Schlaf unter 5 Minuten zählt nicht und wird nicht gespeichert."));
        } else if (now - last.start > SleepMath.DAY) {
            toast(T.t("Der Eintrag läuft seit über 24 Stunden. Bitte stelle das Ende selbst ein."));
            editSleep(last);
            return;
        } else {
            last.end = now;
        }
        Sounds.woke();
        changed();
    }

    private void shift(SleepMath.Sleep s, int minutes) {
        long d = minutes * SleepMath.MIN;
        long start = s.end == 0 ? s.start - d : s.start, end = s.end == 0 ? 0 : s.end - d;
        String problem = store.check(s, start, end);
        if (problem != null) {
            toast(problem);
            return;
        }
        s.start = start;
        s.end = end;
        changed();
    }

    // ---------------------------------------------------------------- Musik

    private void musicPage() {
        page.addView(Ui.button(this, T.t("Zurück"), false, v -> back()));
        page.addView(Ui.head(this, T.t("Musik"), 26), Ui.full(this, 16));
        soundStatus = Ui.text(this, "", 16, Ui.ACCENT);
        page.addView(soundStatus);
        if (Sounds.playing != Sounds.NONE) {
            page.addView(Ui.button(this, T.t("Stopp"), true, v -> Sounds.stop()), Ui.full(this, 10));
        }
        showSoundStatus();

        page.addView(Ui.text(this, T.t("Geräusche und eigene Musik spielen nur, solange die App offen ist. Der Bildschirm bleibt dann an, im Nachtmodus ist er fast schwarz. Bei gesperrtem Handy spielt nur Musik aus anderen Apps, der Timer pausiert sie trotzdem."), 14, Ui.DIM), Ui.full(this, 8));

        page.addView(Ui.title(this, T.t("Timer in Minuten")));
        page.addView(Ui.timerRow(this, store.timerMinutes, m -> {
            store.timerMinutes = m;
            store.save();
            Sounds.setDuration(m * SleepMath.MIN);
            render();
        }));

        page.addView(Ui.title(this, T.t("Mit Timer in einer anderen App")));
        LinearLayout apps = Ui.row(this);
        apps.addView(Ui.button(this, "YouTube", false, v -> withTimer(PlayerActivity.YOUTUBE)), Ui.share(this, 0));
        apps.addView(Ui.button(this, "YouTube Music", false, v -> withTimer(PlayerActivity.MUSIC)), Ui.share(this, 8));
        page.addView(apps);
        LinearLayout apps2 = Ui.row(this);
        apps2.addView(Ui.button(this, "Spotify", false, v -> withTimer(MusicLink.SPOTIFY)), Ui.share(this, 0));
        apps2.addView(Ui.button(this, "Amazon Music", false, v -> withTimer(MusicLink.AMAZON)), Ui.share(this, 8));
        page.addView(apps2, Ui.full(this, 8));
        page.addView(Ui.button(this, T.t("Nur Timer starten"), false, v -> withTimer(null)), Ui.full(this, 8));
        page.addView(Ui.text(this, T.t("{0}„Nur Timer starten“ gilt auch für andere Apps, die gerade spielen.", store.timerMinutes == 0 ? T.t("Gerade ist kein Timer gewählt. ") : store.timerMinutes == 1 ? T.t("Nach 1 Minute pausiert die Musik. ") : T.t("Nach {0} Minuten pausiert die Musik. ", store.timerMinutes)), 14, Ui.DIM), Ui.full(this, 6));

        page.addView(Ui.title(this, T.t("Meine Musik")));
        for (Store.Video v : store.videos) {
            LinearLayout row = Ui.row(this);
            TextView b = Ui.button(this, v.link.isEmpty() ? v.title : v.title + "  ·  " + MusicLink.name(v.link), false, x -> play(v));
            b.setGravity(Gravity.CENTER_VERTICAL);
            Ui.select(b, Sounds.playing == Sounds.FILE && v.file.equals(Sounds.file));
            b.setMaxLines(2);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.setOnLongClickListener(x -> {
                removeVideo(v);
                return true;
            });
            row.addView(b, Ui.share(this, 0));
            TextView more = Ui.button(this, T.t("Löschen"), false, x -> removeVideo(v));
            more.setTextColor(Ui.DIM);
            more.setBackground(null);
            row.addView(more);
            page.addView(row, Ui.full(this, 6));
        }
        if (store.videos.isEmpty()) {
            page.addView(Ui.text(this, T.t("Füge Lieder und Playlists aus YouTube, Spotify oder Amazon Music hinzu oder Musikdateien von deinem Handy. Am schnellsten geht es dort über Teilen und Zwergentakt."), 15, Ui.DIM));
        }
        page.addView(Ui.button(this, T.t("Musik hinzufügen"), true, v -> addMusic()), Ui.full(this, 12));

        boolean tube = false, linked = false;
        for (Store.Video v : store.videos) {
            tube |= v.file.isEmpty() && v.link.isEmpty();
            linked |= !v.link.isEmpty();
        }
        if (tube) {
            page.addView(Ui.text(this, T.t("YouTube-Lieder abspielen"), 15, Ui.TEXT), Ui.full(this, 16));
            page.addView(Ui.choice(this, new String[] {T.t("Hier"), "YouTube", "YouTube Music"}, !store.youTubeApp ? 0 : store.tubeMusic ? 2 : 1, i -> {
                store.youTubeApp = i > 0;
                store.tubeMusic = i == 2;
                store.save();
                render();
            }), Ui.full(this, 6));
            page.addView(Ui.text(this, store.youTubeApp ? T.t("{0} die Musik auch im Hintergrund und bei gesperrtem Bildschirm. Der Timer oben pausiert sie.", store.tubeMusic ? T.t("Mit YouTube Music Premium spielt") : T.t("Mit YouTube Premium spielt"))
                    : T.t("Hier muss der Bildschirm an bleiben, so verlangt es YouTube."), 14, Ui.DIM), Ui.full(this, 6));
        }

        if (linked) page.addView(Ui.text(this, T.t("Lieder aus Spotify und Amazon Music öffnen sich in der jeweiligen App. Tippe dort auf Abspielen, der Timer oben pausiert die Musik."), 14, Ui.DIM), Ui.full(this, 12));

        page.addView(Ui.title(this, T.t("Geräusche ohne Internet")));
        for (int i = 0; i < Synth.NAMES.length; i += 2) {
            LinearLayout pair = Ui.row(this);
            for (int j = i; j < i + 2; j++) {
                int index = j;
                TextView b = Ui.button(this, Synth.NAMES[j], false, v -> {
                    if (Sounds.playing == index) Sounds.stop();
                    else {
                        playSound(index);
                    }
                });
                b.setMinHeight(Ui.dp(this, 60));
                Ui.select(b, Sounds.playing == index);
                pair.addView(b, Ui.share(this, j == i ? 0 : 8));
            }
            page.addView(pair, Ui.full(this, i == 0 ? 0 : 8));
        }
        page.addView(Ui.text(this, T.t("Lautstärke der Geräusche"), 15, Ui.TEXT), Ui.full(this, 20));
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(store.volume);
        bar.setMinimumHeight(Ui.dp(this, 48));
        bar.setContentDescription(T.t("Lautstärke der Geräusche"));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                Sounds.setVolume(p);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                store.volume = s.getProgress();
                store.save();
            }
        });
        page.addView(bar, Ui.full(this, 0));
        note(T.t("Kinderärzte raten zu höchstens 50 Dezibel, etwa so laut wie ein leises Gespräch. Lege das Handy mit Abstand zum Bett hin und lass den Ton nicht die ganze Nacht laufen."));

        page.addView(Ui.title(this, T.t("Leise kurz vor dem Aufwachen")));
        page.addView(Ui.text(this, T.t("Startet euer letztes Geräusch, zuletzt {0}, kurz vor der errechneten Aufwachzeit ganz sanft wieder. Vielleicht schläft dein Baby dann weiter. Das Geräusch endet nach der erwarteten Zeit oder wenn du Aufgewacht tippst.", Synth.NAMES[store.lastSound]), 15, Ui.DIM));
        page.addView(Ui.text(this, T.t("Das klappt nur, wenn die App dann offen ist, zum Beispiel im Nachtmodus."), 15, Ui.DIM), Ui.full(this, 4));
        page.addView(Ui.choice(this, new String[] {T.t("Aus"), T.t("An")}, store.soundAgain ? 1 : 0, i -> {
            store.soundAgain = i == 1;
            changed();
        }), Ui.full(this, 8));
    }

    /** Startet den Timer und öffnet dann die App; app == null lässt alles, wie es ist. */
    private void withTimer(String app) {
        if (store.timerMinutes > 0) {
            askNotifications();
            Sounds.start(this, Sounds.OTHER_APP, store.timerMinutes * SleepMath.MIN);
        } else if (app == null) {
            toast(T.t("Wähle oben zuerst eine Zeit."));
            return;
        }
        if (app == null) return;
        Intent open = getPackageManager().getLaunchIntentForPackage(app);
        if (open == null) open = new Intent(Intent.ACTION_VIEW, Uri.parse(app.equals(MusicLink.SPOTIFY) ? "https://open.spotify.com" : app.equals(MusicLink.AMAZON) ? MusicLink.amazonHome(java.util.Locale.getDefault().getCountry())
                : app.equals(PlayerActivity.MUSIC) ? "https://music.youtube.com" : "https://www.youtube.com"));
        try {
            startActivity(open);
        } catch (android.content.ActivityNotFoundException e) {
            toast(T.t("Diese App ist nicht installiert."));
        }
    }

    private void showSoundStatus() {
        if (soundStatus == null) return;
        int p = Sounds.playing;
        String s = p == Sounds.NONE ? T.t("Gerade läuft nichts") : p == Sounds.OTHER_APP ? T.t("Timer für andere App") : T.t("{0} läuft", Sounds.name());
        if (p != Sounds.NONE && Sounds.endsAt > 0) {
            s += T.t(", noch {0}", Ui.countdown(Sounds.endsAt - SystemClock.elapsedRealtime()));
        }
        soundStatus.setText(s);
    }

    void playSound(int index) {
        store.lastSound = index;
        store.save();
        askNotifications();
        Sounds.start(this, index, store.timerMinutes * SleepMath.MIN);
    }

    private void play(Store.Video v) {
        if (v.file.isEmpty()) {
            if (store.youTubeApp || !v.link.isEmpty()) askNotifications();
            PlayerActivity.play(this, v, store);
        } else if (Sounds.playing == Sounds.FILE && v.file.equals(Sounds.file)) {
            Sounds.stop();
        } else {
            askNotifications();
            Sounds.startFile(this, v, store.timerMinutes * SleepMath.MIN);
        }
    }

    private void addMusic() {
        String[] ways = {T.t("In {0} suchen", "YouTube"), T.t("In {0} suchen", "Spotify"), T.t("In {0} suchen", "Amazon Music"), T.t("Link einfügen"), T.t("Musikdatei vom Handy"), T.t("Playlists aus meinem YouTube-Konto")};
        new Popup(this).setTitle(T.t("Musik hinzufügen")).setItems(ways, (d, i) -> {
            if (i < 3) search(i);
            else if (i == 3) pasteLink();
            else if (i == 4) pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), MUSIC);
            else if (account.connected()) account.choose();
            else account.setUp();
        }).show();
    }

    private void addFiles(Intent data) {
        java.util.List<Uri> uris = new java.util.ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        int added = 0;
        for (Uri u : uris) {
            boolean known = false;
            for (Store.Video v : store.videos) known |= v.file.equals(u.toString());
            if (known) continue;
            try {
                // Ohne dieses Recht wäre die Datei nach einem Neustart nicht mehr lesbar.
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException e) {
                continue;
            }
            Store.Video v = new Store.Video();
            v.video = "";
            v.list = "";
            v.file = u.toString();
            v.title = fileName(u);
            store.videos.add(0, v);
            added++;
        }
        store.save();
        render();
        toast(added == 0 ? T.t("Nichts Neues hinzugefügt") : added == 1 ? T.t("Hinzugefügt") : T.t("{0} Dateien hinzugefügt", added));
    }

    private String fileName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u, new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0).replaceAll("\\.[A-Za-z0-9]{2,4}$", "");
        } catch (RuntimeException ignored) {
            // Manche Anbieter verraten keinen Namen.
        }
        return T.t("Musikdatei");
    }

    private void removeVideo(Store.Video v) {
        new Popup(this).setTitle(T.t("Aus der Liste löschen?")).setMessage(v.title)
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Löschen"), (d, w) -> {
                    store.videos.remove(v);
                    store.save();
                    render();
                }).show();
    }

    /** app: 0 YouTube, 1 Spotify, 2 Amazon Music. */
    private void search(int app) {
        String[] terms = {T.t("Schlaflieder für Babys"), T.t("Spieluhr zum Einschlafen"), T.t("Weißes Rauschen Baby"), T.t("Klaviermusik für Babys")};
        new Popup(this).setTitle(T.t("In {0} suchen", app == 0 ? "YouTube" : app == 1 ? "Spotify" : "Amazon Music")).setItems(T.all(terms), (d, i) -> {
            String link = app == 0 ? "https://www.youtube.com/results?search_query=" : app == 1 ? "https://open.spotify.com/search/" : MusicLink.amazonHome(java.util.Locale.getDefault().getCountry()) + "/search/";
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link + Uri.encode(terms[i]))));
                toast(T.t("Tippe dort bei deiner Musik auf Teilen und wähle Zwergentakt."));
            } catch (ActivityNotFoundException e) {
                toast(T.t("Keine App zum Öffnen gefunden"));
            }
        }).show();
    }

    private void pasteLink() {
        EditText e = new EditText(this);
        e.setHint("https://…");
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(e);
        new Popup(this).setTitle(T.t("Link einfügen")).setMessage(T.t("Aus YouTube, YouTube Music, Spotify oder Amazon Music")).setView(box)
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Hinzufügen"), (d, w) -> addVideo(e.getText().toString(), null)).show();
    }

    private void receive(Intent intent) {
        int to = intent == null ? 0 : intent.getIntExtra(OPEN, 0);
        if (to > 0) {
            int child = intent.getIntExtra(CHILD, store.id);
            for (int id : Children.ids(this)) if (id == child && id != store.id) choose(id);
            for (int f : Homes.ids(this)) if (f == child) Homes.select(this, f);
            setIntent(new Intent(this, MainActivity.class));
            // Benachrichtigungen zum Vorrat betreffen immer die Milch.
            if (to == STOCK) stock.show(1);
            else open(to);
            return;
        }
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        if (Take.from(this, intent)) {
            setIntent(new Intent(this, MainActivity.class));
            return;
        }
        open(MUSIC_PAGE);
        addVideo(intent.getStringExtra(Intent.EXTRA_TEXT), intent.getStringExtra(Intent.EXTRA_SUBJECT));
        setIntent(new Intent(this, MainActivity.class));
    }

    private void addVideo(String text, String subject) {
        String[] id = YouTube.parse(text);
        if (id == null) {
            String link = MusicLink.parse(text);
            if (link == null) toast(T.t("Darin steckt kein Link zu YouTube, Spotify oder Amazon Music."));
            else addLink(link, subject);
            return;
        }
        for (Store.Video v : store.videos) {
            if (v.file.isEmpty() && v.link.isEmpty() && v.video.equals(id[0]) && v.list.equals(id[1])) {
                toast(T.t("Ist schon in deiner Liste"));
                return;
            }
        }
        Store.Video v = new Store.Video();
        v.video = id[0];
        v.list = id[1];
        v.title = subject != null && !subject.trim().isEmpty() ? subject.trim()
                : id[0].isEmpty() ? "YouTube-Playlist" : T.t("YouTube-Video {0}", store.videos.size() + 1);
        store.videos.add(0, v);
        store.save();
        render();
        toast(T.t("Hinzugefügt"));
        new Thread(() -> {
            String title = fetchTitle("https://www.youtube.com/oembed?format=json&url=", YouTube.link(v.video, v.list));
            if (title != null) handler.post(() -> {
                v.title = title;
                store.save();
                if (tab == 1) render();
            });
        }).start();
    }

    /** Spotify verrät den Titel zum Link, bei Amazon Music gibt man ihn selbst ein. */
    private void addLink(String link, String subject) {
        for (Store.Video v : store.videos) {
            if (v.link.equals(link)) {
                toast(T.t("Ist schon in deiner Liste"));
                return;
            }
        }
        EditText e = more.field(T.t("Name in deiner Liste"), subject == null ? "" : subject.trim());
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(e);
        AlertDialog d = new Popup(this).setTitle(T.t("Aus {0} hinzufügen", MusicLink.name(link))).setView(box)
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Hinzufügen"), (x, w) -> {
                    Store.Video v = new Store.Video();
                    v.video = "";
                    v.list = "";
                    v.link = link;
                    String name = e.getText().toString().trim();
                    v.title = name.isEmpty() ? T.t("Meine Musik") : name;
                    store.videos.add(0, v);
                    store.save();
                    render();
                    toast(T.t("Hinzugefügt"));
                }).show();
        if (MusicLink.amazon(link)) return;
        new Thread(() -> {
            String title = fetchTitle("https://open.spotify.com/oembed?url=", link);
            if (title != null) handler.post(() -> {
                if (d.isShowing() && e.getText().length() == 0) e.setText(title);
            });
        }).start();
    }

    /** Titel über die offene oEmbed-Schnittstelle von YouTube und Spotify; ohne Netz bleibt der Ersatzname stehen. */
    private static String fetchTitle(String service, String link) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(service
                    + URLEncoder.encode(link, "UTF-8")).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            try (InputStream in = c.getInputStream()) {
                java.util.Scanner s = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A");
                String title = s.hasNext() ? new JSONObject(s.next()).optString("title") : "";
                return title.isEmpty() ? null : title;
            } finally {
                c.disconnect();
            }
        } catch (java.io.IOException | org.json.JSONException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- Verlauf

    LinearLayout sleepRow(SleepMath.Sleep s) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        row.setBackground(Ui.box(this, Ui.SURFACE, Ui.ROUND));
        Look.lead(row, Look.badge(this, SleepMath.isNight(s, store.settings, zone) ? "Nacht" : "Schläfchen", 36));
        row.addView(Ui.text(this, T.t("Schlaf {0}{1}", s.end == 0 ? T.t("{0} bis jetzt", Ui.since(s.start)) : Ui.range(s.start, s.end), s.mood == 0 ? "" : "  " + Mood.EMOJI[s.mood]), 16, Ui.TEXT), Ui.share(this, 0));
        row.addView(Ui.text(this, Ui.span((s.end == 0 ? System.currentTimeMillis() : s.end) - s.start) + (s.by.isEmpty() ? "" : T.t("\nvon {0}", s.by)), 16, Ui.DIM));
        row.setOnClickListener(v -> editSleep(s));
        return row;
    }

    private void showMoods(FrameLayout place, int[] mood) {
        place.removeAllViews();
        place.addView(Ui.moodRow(this, mood[0], m -> {
            mood[0] = m;
            showMoods(place, mood);
        }));
    }

    /** old == null legt einen neuen Eintrag an. */
    void editSleep(SleepMath.Sleep old) {
        long now = System.currentTimeMillis();
        long[] t = old == null ? new long[] {now - 60 * SleepMath.MIN, now} : new long[] {old.start, old.end};
        LinearLayout box = Ui.column(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView from = Ui.button(this, "", false, null), to = Ui.button(this, "", false, null);
        Runnable show = () -> {
            from.setText(T.t("Eingeschlafen: {0}", stamp(t[0])));
            to.setText(t[1] == 0 ? T.t("Schläft noch") : T.t("Aufgewacht: {0}", stamp(t[1])));
        };
        show.run();
        from.setOnClickListener(v -> pickTime(t[0], x -> {
            t[0] = x;
            show.run();
        }));
        to.setOnClickListener(v -> pickTime(t[1] == 0 ? now : t[1], x -> {
            t[1] = x;
            show.run();
        }));
        box.addView(from, Ui.full(this, 0));
        box.addView(to, Ui.full(this, 8));
        box.addView(Ui.text(this, T.t("Schlaf unter 5 Minuten zählt nicht und wird nicht gespeichert."), 14, Ui.DIM), Ui.full(this, 8));
        int[] mood = {old == null ? 0 : old.mood};
        box.addView(Ui.text(this, T.t("Stimmung nach dem Aufwachen"), 14, Ui.DIM), Ui.full(this, 16));
        FrameLayout moods = new FrameLayout(this);
        box.addView(moods, Ui.full(this, 6));
        showMoods(moods, mood);
        AlertDialog.Builder b = new Popup(this)
                .setTitle(old == null ? T.t("Schlaf nachtragen") : T.t("Eintrag ändern")).setView(box)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (old != null) b.setNeutralButton(T.t("Löschen"), (d, w) -> {
            store.sleeps.remove(old);
            changed();
        });
        AlertDialog dialog = b.show();
        // Eigener Klick, damit der Dialog bei einem Fehler offen bleibt.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String problem = store.check(old, t[0], t[1]);
            if (problem != null) {
                toast(problem);
                return;
            }
            SleepMath.Sleep s = old == null ? new SleepMath.Sleep(t[0], t[1]) : old;
            s.start = t[0];
            s.end = t[1];
            s.mood = t[1] == 0 ? 0 : mood[0];
            if (old == null) store.sleeps.add(s);
            dialog.dismiss();
            changed();
        });
    }

    String stamp(long t) {
        LocalDate d = Instant.ofEpochMilli(t).atZone(zone).toLocalDate();
        LocalDate today = LocalDate.now(zone);
        String day = d.equals(today) ? T.t("heute") : d.equals(today.minusDays(1)) ? T.t("gestern") : d.format(T.date("d.M."));
        return day + (d.isBefore(today.minusDays(1)) || d.isAfter(today) ? "" : ", " + Ui.day(d)) + ", " + Ui.clock(t);
    }

    void pickTime(long current, TimeCallback done) {
        pickTime(current, false, done);
    }

    void pickTime(long current, boolean future, TimeCallback done) {
        LocalDateTime c = Instant.ofEpochMilli(current).atZone(zone).toLocalDateTime();
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, day) ->
                new TimePickerDialog(this, (w, h, min) ->
                        done.set(LocalDateTime.of(y, m + 1, day, h, min).atZone(zone).toInstant().toEpochMilli()),
                        c.getHour(), c.getMinute(), true).show(),
                c.getYear(), c.getMonthValue() - 1, c.getDayOfMonth());
        if (!future) d.getDatePicker().setMaxDate(System.currentTimeMillis());
        d.show();
    }

    // ---------------------------------------------------------------- Einstellungen

    /** Ein Tag von heute bis in einem Jahr, als epochDay. */
    void pickFuture(TimeCallback done) {
        LocalDate c = LocalDate.now(zone);
        DatePickerDialog d = new DatePickerDialog(this, (w, y, m, day) -> done.set(LocalDate.of(y, m + 1, day).toEpochDay()),
                c.getYear(), c.getMonthValue() - 1, c.getDayOfMonth());
        d.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        d.getDatePicker().setMaxDate(System.currentTimeMillis() + 365 * SleepMath.DAY);
        d.show();
    }

    void edit(int type) {
        diary.edit(type, null);
    }

    void edit(Event e) {
        diary.edit(e.type, e);
    }

    // ---------------------------------------------------------------- Fotos, Codes und Aufnahmen

    void openMilk() {
        stock.show(1);
    }

    void family() {
        more.family();
    }

    void openStock() {
        stock.show(0);
    }

    /** Ob die Rolle dieses Handys einen Punkt zeigt. */
    boolean sees(String name) {
        return Rights.team(name) ? team.shows(name) : store.rights == null || store.rights.shows(name);
    }

    /** Ob ein Punkt zu dem gehört, was festgehalten und gebraucht wird. */
    boolean tracked(String name) {
        return sees(name) && Track.has(name, store.track, store.months()) && Need.has(name, store.need, store.months());
    }

    /** Ob ein Punkt festgehalten wird und zum Alter passt. Ohne Geburtstag passt alles. */
    boolean fits(String name) {
        return tracked(name) && (store.allAges || !store.hasBirthDay || Menus.fits(name, store.months(), store.shown));
    }

    /** Ob ein Punkt im Reiter Orga steht. */
    boolean inOrga(String name) {
        return tracked(name) && (store.allAges || !store.hidden.contains(name) && fits(name));
    }

    /** Altersstufe für die Empfehlungen. */
    int stage() {
        return Menus.stage(store.months());
    }

    String babyName() {
        return store.name.isEmpty() ? T.t("eurem Baby") : store.name;
    }

    void browse(String url) {
        more.browse(url);
    }

    EditText field(String hint, String value) {
        return more.field(hint, value);
    }

    void share(String text, String title) {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title));
    }

    void speak() {
        Voice.record(this, () -> {
            store = new Store(this);
            Sync.run(this, null);
            render();
        });
    }

    /** Liefert den Inhalt eines Codes. */
    void scan(java.util.function.Consumer<String> done) {
        onCode = done;
        startActivityForResult(new Intent(this, ScanActivity.class), SCAN);
    }

    /** Sammelt die Codes von Familie oder Organisation, siehe Frames und Handover. */
    void scanParts() {
        startActivityForResult(new Intent(this, ScanActivity.class).putExtra(ScanActivity.PARTS, true), PARTS);
    }

    /** Liefert ein verkleinertes Foto als vorläufige Datei. */
    void photo(java.util.function.Consumer<java.io.File> done) {
        photo(Media.SIDE, done);
    }

    void photo(int side, java.util.function.Consumer<java.io.File> done) {
        onPhoto = done;
        photoSide = side;
        // Speisepläne und Elternbriefe kommen oft als PDF, daraus wird ein Bild.
        boolean pdf = side == Media.PAPER && Take.pdfs();
        new Popup(this).setTitle(T.t("Foto")).setItems(pdf ? new String[] {T.t("Jetzt aufnehmen"), T.t("Aus den Fotos wählen"), T.t("PDF wählen")} : new String[] {T.t("Jetzt aufnehmen"), T.t("Aus den Fotos wählen")}, (d, i) -> {
            if (i == 0) camera();
            else if (i == 2) pickFile(new Intent(Intent.ACTION_GET_CONTENT).setType("application/pdf"), PDF);
            else pickFile(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), GALLERY);
        }).show();
    }

    private void camera() {
        // Wer die Kamera selbst nutzt, braucht das Recht auch für die Kamera-App.
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, CAMERA);
            return;
        }
        java.io.File f = Media.shared(this, "Kamera.jpg");
        f.delete();
        Uri u = Files.uri(f);
        Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, u)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri("", u));
        try {
            startActivityForResult(i, CAMERA);
        } catch (ActivityNotFoundException e) {
            toast(T.t("Keine Kamera-App gefunden"));
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        Voice.answered(this, code, results);
        if (code == Handover.ASK) Handover.answered();
        if (code != CAMERA) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) camera();
        else toast(T.t("Ohne Kamera kannst du ein Foto aus deiner Galerie wählen."));
    }

    private void photoReady(Uri u) {
        java.util.function.Consumer<java.io.File> done = onPhoto;
        onPhoto = null;
        if (done == null) return;
        new Thread(() -> {
            java.io.File f = null;
            try {
                f = Media.copy(getApplicationContext(), u, photoSide);
            } catch (java.io.IOException | RuntimeException ignored) {
                // Die Meldung folgt unten.
            }
            Media.shared(getApplicationContext(), "Kamera.jpg").delete();
            java.io.File ready = f;
            handler.post(() -> {
                if (isDestroyed()) return;
                if (ready == null) toast(T.t("Dieses Foto lässt sich nicht lesen."));
                else done.accept(ready);
            });
        }).start();
    }

    /** Eines aufnehmen oder viele auf einmal aus den Fotos wählen. */
    void photos(java.util.function.Consumer<List<AlbumPage.Shot>> done) {
        onPhotos = done;
        long today = LocalDate.now(zone).toEpochDay();
        new Popup(this).setTitle(T.t("Fotos hinzufügen")).setItems(new String[] {T.t("Jetzt aufnehmen"), T.t("Aus den Fotos wählen")}, (d, i) -> {
            if (i == 0) {
                onPhoto = f -> done.accept(new ArrayList<>(java.util.Collections.singletonList(new AlbumPage.Shot(f, today))));
                photoSide = Media.BOOK;
                camera();
            } else {
                pickFile(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PHOTOS);
            }
        }).show();
    }

    private void photosReady(Intent data) {
        java.util.function.Consumer<List<AlbumPage.Shot>> done = onPhotos;
        onPhotos = null;
        if (done == null) return;
        List<Uri> all = new ArrayList<>();
        android.content.ClipData clip = data.getClipData();
        for (int i = 0; clip != null && i < clip.getItemCount(); i++) if (clip.getItemAt(i).getUri() != null) all.add(clip.getItemAt(i).getUri());
        if (all.isEmpty() && data.getData() != null) all.add(data.getData());
        if (all.isEmpty()) return;
        long today = LocalDate.now(zone).toEpochDay();
        if (all.size() > 1) toast(T.t("{0} Fotos werden eingelesen", all.size()));
        new Thread(() -> {
            List<AlbumPage.Shot> shots = new ArrayList<>();
            for (Uri u : all) {
                try {
                    shots.add(new AlbumPage.Shot(Media.copy(getApplicationContext(), u, Media.BOOK), Media.taken(getApplicationContext(), u, today)));
                } catch (java.io.IOException | RuntimeException ignored) {
                    // Die Meldung folgt unten.
                }
            }
            handler.post(() -> {
                if (isDestroyed()) return;
                if (shots.size() < all.size()) toast(all.size() == 1 ? T.t("Dieses Foto lässt sich nicht lesen.") : T.t("{0} Fotos ließen sich nicht lesen.", all.size() - shots.size()));
                if (!shots.isEmpty()) done.accept(shots);
            });
        }).start();
    }

    void saveBook() {
        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/pdf").putExtra(Intent.EXTRA_TITLE, "Zwergentakt Fotobuch " + LocalDate.now(zone) + ".pdf"), SAVE_BOOK);
    }

    private void copyBook(Uri u) {
        new Thread(() -> {
            boolean ok = false;
            try (InputStream in = new java.io.FileInputStream(Media.shared(getApplicationContext(), "Fotobuch.pdf")); java.io.OutputStream out = getContentResolver().openOutputStream(u, "wt")) {
                Media.pipe(in, out);
                ok = true;
            } catch (java.io.IOException | RuntimeException ignored) {
                // Die Meldung folgt unten.
            }
            String text = ok ? T.t("Fotobuch gespeichert") : T.t("Die Datei konnte nicht gelesen oder geschrieben werden.");
            handler.post(() -> {
                if (!isDestroyed()) toast(text);
            });
        }).start();
    }

    void saveMedia() {
        // Eine leere ZIP-Datei sähe aus wie eine Sicherung.
        if (!Media.any(this)) {
            toast(T.t("Es gibt noch keine Fotos oder Aufnahmen zum Sichern."));
            return;
        }
        ParentLock.guard(this, ParentLock.DATA, () -> pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip")
                .putExtra(Intent.EXTRA_TITLE, "Zwergentakt Fotos " + LocalDate.now(zone) + ".zip"), SAVE_MEDIA));
    }

    void openMedia() {
        ParentLock.guard(this, ParentLock.DATA, () -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), OPEN_MEDIA));
    }

    private void media(Uri u, boolean save) {
        toast(save ? T.t("Wird gespeichert") : T.t("Wird eingelesen"));
        new Thread(() -> {
            String text;
            try {
                int n;
                if (save) {
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(u, "wt")) {
                        n = Media.export(getApplicationContext(), out);
                    }
                } else {
                    try (InputStream in = getContentResolver().openInputStream(u)) {
                        n = Media.restore(getApplicationContext(), in);
                    }
                }
                text = save ? n == 1 ? T.t("1 Datei gespeichert") : T.t("{0} Dateien gespeichert", n) : n == 1 ? T.t("1 Datei eingelesen") : T.t("{0} Dateien eingelesen", n);
            } catch (java.io.IOException | RuntimeException e) {
                text = T.t("Die Datei konnte nicht gelesen oder geschrieben werden.");
            }
            String message = text;
            handler.post(() -> {
                if (isDestroyed()) return;
                toast(message);
                render();
            });
        }).start();
    }

    /** Ein Tag in diesem Zeitraum, alles als epochDay. */
    void pickDay(long current, long from, long to, TimeCallback done) {
        LocalDate c = LocalDate.ofEpochDay(Math.max(from, Math.min(to, current)));
        DatePickerDialog d = new DatePickerDialog(this, (w, y, m, day) -> done.set(LocalDate.of(y, m + 1, day).toEpochDay()), c.getYear(), c.getMonthValue() - 1, c.getDayOfMonth());
        d.getDatePicker().setMinDate(LocalDate.ofEpochDay(from).atStartOfDay(zone).toInstant().toEpochMilli());
        d.getDatePicker().setMaxDate(LocalDate.ofEpochDay(to).atStartOfDay(zone).toInstant().toEpochMilli());
        d.show();
    }

    /** clear == null: Das Datum lässt sich nicht entfernen. */
    void pickDay(long current, long latest, TimeCallback done, Runnable clear) {
        LocalDate c = current == SleepMath.NO_DAY ? LocalDate.now(zone) : LocalDate.ofEpochDay(current);
        DatePickerDialog d = new DatePickerDialog(this, (w, y, m, day) -> done.set(LocalDate.of(y, m + 1, day).toEpochDay()),
                c.getYear(), c.getMonthValue() - 1, c.getDayOfMonth());
        d.getDatePicker().setMaxDate(latest);
        if (clear != null) d.setButton(android.content.DialogInterface.BUTTON_NEUTRAL, T.t("Entfernen"), (x, w) -> clear.run());
        d.show();
    }

    void editProfile() {
        // Beim ersten Eintragen gibt es noch nichts zu schützen.
        if (store.hasBirthDay) ParentLock.guard(this, ParentLock.SETTINGS, this::profileForm);
        else profileForm();
    }

    private void profileForm() {
        long[] birth = {store.hasBirthDay ? store.settings.birthDay : SleepMath.NO_DAY}, due = {store.settings.dueDay};
        int[] sex = {store.sex};
        LinearLayout box = Ui.column(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText name = new EditText(this);
        name.setHint(T.t("Name (optional)"));
        name.setText(store.name);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        TextView day = Ui.button(this, "", false, null), term = Ui.button(this, "", false, null);
        Runnable show = () -> {
            day.setText(birth[0] == SleepMath.NO_DAY ? T.t("Geburtstag wählen") : T.t("Geboren am {0}", LocalDate.ofEpochDay(birth[0]).format(DATE)));
            term.setText(due[0] == SleepMath.NO_DAY ? T.t("Errechneter Termin (optional)") : T.t("Errechnet am {0}", LocalDate.ofEpochDay(due[0]).format(DATE)));
        };
        show.run();
        day.setOnClickListener(v -> pickDay(birth[0], System.currentTimeMillis(), x -> {
            birth[0] = x;
            show.run();
        }, null));
        // Der Termin liegt bei Frühgeborenen auch einmal in der Zukunft.
        term.setOnClickListener(v -> pickDay(due[0] == SleepMath.NO_DAY ? birth[0] : due[0], System.currentTimeMillis() + 126 * SleepMath.DAY, x -> {
            due[0] = x;
            show.run();
        }, () -> {
            due[0] = SleepMath.NO_DAY;
            show.run();
        }));
        box.addView(name);
        box.addView(day, Ui.full(this, 8));
        box.addView(term, Ui.full(this, 8));
        box.addView(Ui.choice(this, new String[] {T.t("Mädchen"), T.t("Junge"), T.t("Offen")}, sex[0] == 0 ? 2 : sex[0] - 1, i -> sex[0] = i == 2 ? 0 : i + 1), Ui.full(this, 8));
        box.addView(Ui.text(this, T.t("Trage beim Geburtstag das echte Datum ein. Kam dein Baby mehr als drei Wochen zu früh, rechnet die App Schlaf und Tipps bis zum zweiten Geburtstag ab dem errechneten Termin. U-Untersuchungen und Impfungen richten sich nach dem Geburtstag. Mädchen oder Junge braucht nur die Wachstumskurve. Die Daten bleiben auf diesem Handy, außer du teilst sie selbst."), 14, Ui.DIM), Ui.full(this, 12));
        ScrollView s = new ScrollView(this);
        s.addView(box);
        AlertDialog.Builder b = new Popup(this).setTitle(T.t("Dein Baby")).setView(s)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        // Der zweite Elternteil braucht nichts einzutippen.
        if (!store.hasBirthDay) b.setNeutralButton(T.t("Einladung annehmen"), (d, w) -> families.invited());
        AlertDialog dialog = b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (birth[0] == SleepMath.NO_DAY) {
                toast(T.t("Bitte wähle den Geburtstag."));
                return;
            }
            String wrong = SleepMath.checkDue(birth[0], due[0]);
            if (wrong != null) {
                toast(wrong);
                return;
            }
            store.name = name.getText().toString().trim();
            store.settings.birthDay = birth[0];
            store.settings.dueDay = due[0];
            store.hasBirthDay = true;
            store.sex = sex[0];
            dialog.dismiss();
            changed();
            if (store.remind > 0 || store.wakeHint > 0) askNotifications();
        });
    }

    String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    // ---------------------------------------------------------------- Dateien

    void saveBackup() {
        ParentLock.guard(this, ParentLock.DATA, () -> VaultForm.before(this, () -> BackupForm.save(this)));
    }

    /** child < 0 = alle Kinder und die Einstellungen. */
    void saveBackup(int child) {
        backupOf = child;
        String who = child < 0 ? "" : " " + Children.name(this, child).replaceAll("[\\\\/:*?\"<>|]", " ");
        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(Zwergenfile.TYPE).putExtra(Intent.EXTRA_TITLE, "Zwergentakt" + who + " " + LocalDate.now(zone) + Zwergenfile.END), SAVE_BACKUP);
    }

    void saveRecovery() {
        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE, T.t("Zwergentakt Wiederherstellungscode") + ".txt"), SAVE_RECOVERY);
    }

    void openBackup() {
        ParentLock.guard(this, ParentLock.DATA, () -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), OPEN_BACKUP));
    }

    void saveReport() {
        int[] days = {7, 14, 30};
        new Popup(this).setTitle(T.t("Zeitraum für den Bericht")).setItems(new String[] {T.t("7 Tage"), T.t("14 Tage"), T.t("30 Tage")}, (d, i) -> {
            reportDays = days[i];
            pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/pdf")
                    .putExtra(Intent.EXTRA_TITLE, "Zwergentakt Bericht " + kid() + LocalDate.now(zone) + ".pdf"), REPORT);
        }).show();
    }

    void saveCsv() {
        ParentLock.guard(this, ParentLock.DATA, () -> pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
                .putExtra(Intent.EXTRA_TITLE, "Zwergentakt " + kid() + LocalDate.now(zone) + ".csv"), SAVE_CSV));
    }

    /** Was in die Datei kommt, hat DatesPage sich schon gemerkt. */
    /** form wie in DatesPage. */
    void saveDates(int form, String name) {
        pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(new String[] {"application/pdf", "text/csv", "text/calendar"}[form]).putExtra(Intent.EXTRA_TITLE, name + new String[] {".pdf", ".csv", ".ics"}[form]), new int[] {SAVE_PLAN, SAVE_DATES, SAVE_ICS}[form]);
    }

    /** Alle Einträge zum Lesen in anderen Programmen, ohne Verschlüsselung. */
    void saveJson() {
        BackupForm.admins(this, () -> new Popup(this).setTitle(T.t("Lesbare Kopie speichern?"))
                .setMessage(T.t("Diese Datei ist nicht verschlüsselt. Jeder, der sie öffnet, kann alles lesen. Zum Sichern nimm besser „Sicherung speichern“."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                        .putExtra(Intent.EXTRA_TITLE, "Zwergentakt " + LocalDate.now(zone) + ".json"), SAVE_JSON)).show());
    }

    void chooseBackupFolder() {
        // Beginnt bei „Dokumente“, damit ein Tipp genügt. Den ganzen Speicher und „Downloads“ lässt Android nicht zu.
        VaultForm.before(this, () -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")), FOLDER));
    }

    void pickFile(Intent i, int request) {
        try {
            if (request != FOLDER) i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, request);
        } catch (ActivityNotFoundException e) {
            toast(T.t("Keine Dateien-App gefunden"));
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == CAMERA) {
            // Kamera-Apps antworten ohne Daten, das Foto liegt an der vereinbarten Stelle.
            java.io.File f = Media.shared(this, "Kamera.jpg");
            if (result == RESULT_OK && f.length() > 0) photoReady(Files.uri(f));
            return;
        }
        if (request == PHOTOS) {
            if (result == RESULT_OK && data != null) photosReady(data);
            return;
        }
        if (request == FORGOT) {
            if (result == RESULT_OK) ParentLock.confirmed(this);
            return;
        }
        if (request == SPEECH) {
            Speech.result(result, data);
            return;
        }
        if (result != RESULT_OK || data == null) return;
        if (request == SCAN) {
            java.util.function.Consumer<String> done = onCode;
            String code = data.getStringExtra(ScanActivity.CODE);
            onCode = null;
            // Wurde die App inzwischen neu gestartet, geht der Code an den Vorrat.
            if (code != null && Frames.is(code)) toast(T.t("Dieser Code gehört zu Kita und Schule. Öffne dort „Code scannen“."));
            else if (code != null) (done == null ? (java.util.function.Consumer<String>) stock::scanned : done).accept(code);
            return;
        }
        if (request == PARTS) {
            String extra = data.getStringExtra(ScanActivity.CODE), code = extra == null || extra.isEmpty() ? Handover.taken : extra;
            Handover.taken = "";
            if (!code.isEmpty()) Handover.read(this, code);
            return;
        }
        if (request == MUSIC) {
            addFiles(data);
            return;
        }
        if (data.getData() == null) return;
        Uri uri = data.getData();
        if (request == GALLERY) {
            photoReady(uri);
            return;
        }
        if (request == PDF) {
            java.util.function.Consumer<java.io.File> done = onPhoto;
            onPhoto = null;
            if (done != null) Take.pdf(this, uri, done);
            return;
        }
        if (request == SAVE_BOOK) {
            copyBook(uri);
            return;
        }
        if (request == SAVE_MEDIA || request == OPEN_MEDIA) {
            media(uri, request == SAVE_MEDIA);
            return;
        }
        try {
            if (request == SAVE_BACKUP) {
                String own = backupOf < 0 ? "" : Vault.newCode();
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(Zwergenfile.bytes(own.isEmpty() ? Keys.seal(this, Children.backup(this)) : Keys.single(this, Children.single(this, backupOf), own)));
                }
                if (!own.isEmpty()) VaultForm.single(this, own);
                if (backupOf < 0 || !Children.several(this)) AutoBackup.savedByHand(this);
                toast(T.t("Sicherung gespeichert"));
            } else if (request == SAVE_RECOVERY) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(VaultForm.recoveryText(Keys.recovery(this)).getBytes("UTF-8"));
                }
                toast(T.t("Code gespeichert"));
            } else if (request == SAVE_JSON) {
                String copy = Place.plain(Children.full(this));
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(copy.getBytes("UTF-8"));
                }
                toast(T.t("Kopie gespeichert"));
            } else if (request == SAVE_CSV) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(Csv.write(store.sleeps, Done.shown(store.events), Dates.veil(Asks.free(this, store.id) ? store.appointments : secret(store.appointments)), store.settings, zone).getBytes("UTF-8"));
                }
                toast(T.t("Tabelle gespeichert"));
            } else if (request == SAVE_DATES || request == SAVE_PLAN || request == SAVE_ICS) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    dates.write(out, request == SAVE_PLAN ? DatesPage.PDF : request == SAVE_ICS ? DatesPage.ICS : DatesPage.CSV);
                }
                toast(T.t("Kalender gespeichert"));
            } else if (request == OPEN_DATES) {
                dates.ics.open(uri);
            } else if (request == OPEN_BINS) {
                bins.open(uri);
            } else if (request == REPORT) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    Report.write(out, store, reportDays == 0 ? 14 : reportDays, System.currentTimeMillis(), zone);
                }
                toast(T.t("Bericht gespeichert"));
            } else if (request == FOLDER) {
                AutoBackup.start(this, uri, store);
                render();
                toast(T.t("Automatische Sicherung ist eingeschaltet"));
            } else if (request == NEW_FAMILY || request == OPEN_FAMILY) {
                if (request == NEW_FAMILY) families.created(uri);
                else families.accept(uri);
            } else if (request == OPEN_BACKUP) {
                VaultForm.unlock(this, Sync.read(this, uri), text -> BackupForm.open(this, text));
            }
        } catch (java.io.IOException | RuntimeException e) {
            toast(T.t("Die Datei konnte nicht gelesen oder geschrieben werden."));
        }
    }

    /** Termine anderer gehen nur mit Zustimmung der Eltern hinaus, siehe Asks. */
    private static List<Appointment> secret(List<Appointment> all) {
        List<Appointment> l = new ArrayList<>(all);
        l.removeIf(t -> !t.secret);
        return l;
    }

    void exportSound() {
        if (Build.VERSION.SDK_INT < 29) {
            toast(T.t("Das geht erst ab Android 10."));
            return;
        }
        new Popup(this).setTitle(T.t("Was soll auf den Tonie?")).setItems(T.all(Synth.NAMES), (d, sound) -> {
            int[] minutes = {10, 30, 60};
            new Popup(this).setTitle(T.t("Wie lang?")).setItems(new String[] {T.t("10 Minuten"), T.t("30 Minuten"), T.t("60 Minuten")},
                    (e, i) -> export(sound, minutes[i])).show();
        }).show();
    }

    private void export(int sound, int minutes) {
        boolean[] stop = {false};
        AlertDialog d = new Popup(this).setTitle(T.t("Datei wird erstellt")).setMessage("0 %")
                .setCancelable(false).setNegativeButton(T.t("Abbrechen"), (x, w) -> stop[0] = true).show();
        new Thread(() -> {
            String message;
            try {
                String name = AudioExport.save(getApplicationContext(), sound, minutes, p -> {
                    handler.post(() -> d.setMessage(p + " %"));
                    return !stop[0] && !isDestroyed();
                });
                message = name == null ? null : T.t("„{0}“ liegt jetzt im Ordner Musik/Zwergentakt. Öffne die mytonies-App, wähle deinen Kreativ-Tonie und lade die Datei hoch.", name);
            } catch (java.io.IOException | RuntimeException e) {
                message = T.t("Die Datei konnte nicht erstellt werden. Ist genug Speicher frei?");
            }
            String text = message;
            handler.post(() -> {
                if (isDestroyed()) return;
                d.dismiss();
                if (text != null) new Popup(this).setMessage(text).setPositiveButton("OK", null).show();
            });
        }).start();
    }

    /** Bis Android 12. */
    @Override
    public void onBackPressed() {
        if (tab == 0 && !spots.active()) super.onBackPressed();
        else goBack();
    }

    private void goBack() {
        if (spots.back()) return;
        if (tab == START) start.back();
        else if (sub(tab)) back();
        else open(0);
    }

    /** Ab Android 13 meldet sich die App nur an, solange „Zurück“ in der App bleibt. Auf Heute führt es zum Startbildschirm. */
    void watchBack() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (backCall == null) backCall = (android.window.OnBackInvokedCallback) this::goBack;
        boolean wanted = tab != 0 || spots.active();
        if (wanted == backWatched) return;
        backWatched = wanted;
        android.window.OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (wanted) d.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, (android.window.OnBackInvokedCallback) backCall);
        else d.unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) backCall);
    }

    void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    /** Ab Android 14 lässt sich der Weckerbildschirm über der Sperre einzeln abschalten. */
    void askAlarm() {
        askNotifications();
        if (Build.VERSION.SDK_INT < 34 || getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent()) return;
        new Popup(this).setTitle(T.t("Wecker über der Bildschirmsperre"))
                .setMessage(T.t("Erlaube Benachrichtigungen im Vollbild, damit du den Wecker direkt auf dem gesperrten Handy ausschalten kannst."))
                .setNegativeButton(T.t("Später"), null).setPositiveButton(T.t("Einstellungen"), (d, w) -> startActivity(
                        new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())))).show();
    }
}
