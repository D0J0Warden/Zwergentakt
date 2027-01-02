"""Ersetzt in den kopierten Quellen, was es im Browser nicht gibt."""
import pathlib, re, sys

RULES = [
    (r'\bjavax\.crypto\.(spec\.)?', 'web.crypto.'),
    (r'\bjava\.security\.(MessageDigest|GeneralSecurityException|NoSuchAlgorithmException)\b', r'web.crypto.\1'),
    (r'\bjava\.text\.(Collator|Normalizer)\b', r'web.\1'),
    (r'\bjava\.util\.Scanner\b', 'web.Scanner'),
    (r'Runtime\.getRuntime\(\)\.exit\(0\)', 'web.Js.reload()'),
]
ONLY = {'T.java': [(r's == null \|\| words\.isEmpty\(\) \? s :', 's == null || words.isEmpty() ? web.Computer.text(s) :'), (r'Locale\.forLanguageTag\(lang\.equals\("ar"\) \? "ar-u-nu-latn" : lang\)', 'new Locale(lang)')], 'MainActivity.java': [
    (r'if \(Build\.VERSION\.SDK_INT >= 33\s*&& checkSelf', 'if (checkSelf'),
    (r'if \(Build\.VERSION\.SDK_INT < 29\) \{', 'if (false) {'),
    (r'syncBar = new SyncBar\(', 'WideCorner.add(this, over);\n        syncBar = new SyncBar('),
    (r'tabs = Ui\.row\(this\);', 'tabs = Ui.row(this);\n        web.Js.mark(tabs.el, "tabs", true);'),
    (r'T\.t\("„\{0\}“ liegt jetzt im Ordner[^"]*"', 'T.t("„{0}“ liegt jetzt bei deinen Downloads. Öffne die mytonies-App oder die Webseite, wähle deinen Kreativ-Tonie und lade die Datei hoch."'),
], 'MorePage.java': [
    # Tor, OpenSSL, libevent und zlib stecken nur in der Android-App.
    (r', \{"Tor", "BSD-3-Clause-Tor\.txt"\}.*?\{"zlib", "Zlib\.txt"\}\}', ', {"TeaVM, tesseract.js, JSON-java", "Computer-Bausteine.txt"}}'),
    # Gibt es nur auf dem Handy.
    (r'\n +r\.add\("(Kachel in den Schnelleinstellungen|Smartwatch|Widget auf den Startbildschirm|App-Symbol auf den Startbildschirm|NFC-Sticker[^"]*)".*', ''),
], 'FamiliesPage.java': [
    # Eine gemeinsame Datei geht nur in Browsern, die sich Dateien merken.
    (r'void invited\(\) \{', 'void invited() {\n        if (!web.Js.keeps()) {\n            BrowserForm.show(a);\n            return;\n        }'),
], 'PassPage.java': [
    (r'java\.nio\.file\.Files\.copy\(f\.toPath\(\), copy\.toPath\(\), java\.nio\.file\.StandardCopyOption\.REPLACE_EXISTING\);', 'web.Js.save(copy.getPath(), web.Js.load(f.getPath()));'),
], 'PullSync.java': [
    # Berührungen meldet hier der Browser.
    (r'(?s)    @Override\n    public boolean dispatchTouchEvent.*?\n    }\n\n', ''),
    (r'        tall\(0\);\n    }\n\n    private void tall', '        tall(0);\n        web.Js.pull(el, this::may, d -> {\n            pulling = true;\n            drag((float) d);\n        }, d -> {\n            pulling = false;\n            drop((float) d);\n        });\n        web.Js.on(el, "scroll", e -> rolled());\n        web.Js.side(el, (x, y) -> grab((float) x, (float) y), x -> move != null && move.can((float) x), x -> slide((float) x), (x, quick) -> let((float) x, quick));\n    }\n\n    private void tall'),
    (r'(?s)    /\*\* Was darunter liegt, bekommt den Finger nicht mehr\. \*/.*?\n    }\n\n', ''),
    (r'(?s)    @Override\n    protected void onScrollChanged.*?\n    }\n\n', ''),
    (r'slop = [^;]*;', 'slop = 0;'), (r'import android.view.(MotionEvent|ViewConfiguration);\n', ''),
], 'ZoomView.java': [
    # Sonst nähme der Browser den Finger zum Rollen.
    (r'this\.image = image;', 'this.image = image;\n        setSystemGestureExclusionRects(null);'),
], 'PlayerActivity.java': [
    (r'web\.addJavascriptInterface\(new Bridge\(\), "app"\);', 'Bridge b = new Bridge();\n        web.events(b::ready, b::state, b::error);'),
    (r'(?s)web\.getSettings\(\)\.\w+\([^;]*;\n\s*', ''),
    (r'(?s)web\.setWebViewClient\(.*?\n        \}\);', ''),
], 'SettingsPage.java': [
    (r'"Kachel in den Schnelleinstellungen", "Widget auf den Startbildschirm", "Smartwatch", "NFC-Sticker", "Notschalter", "Updates von GitHub"', '"YouTube-Konto trennen", "Notschalter", "Updates von GitHub"'),
], 'Take.java': [
    (r'import android\.(graphics\.pdf\.PdfRenderer|os\.ParcelFileDescriptor);\n', ''),
], 'Cal.java': [
    (r'import android\.provider\.CalendarContract;\n', ''),
], 'Film.java': [
    (r'(?s)    private static boolean fetch\(.*?\n    }\n', '    private static boolean fetch(File to, String where) throws IOException { return false; }\n'),
    (r'(?s)    /\*\* Bildschirmfüllend.*\Z', '    private static void play(MainActivity a, File f) {}\n}\n'),
], 'Switches.java': [
    # Teilen aus anderen Apps gibt es nur unter Android.
    (r', TAKE, CALENDAR, VIDEO\}', ', CALENDAR, VIDEO}'), (r'"Inhalte aus anderen Apps annehmen", ', ''),
], 'SleepWidget.java': [
    # Widgets gibt es hier nicht.
    (r'        update\(c, new Store\(c\)\);\n', ''),
],
    # Stellen, die Einträge nur ansehen, siehe Shelf.
    'KidsBar.java': [(r': new Store\(a, k\);', ': Shelf.at(a, k);')],
    'After.java': [(r'Store s = store\((id|f)\);\n(?=            (?:for \(Appointment t : s\.seen|if \(!s\.can))', r'Store s = \1 == a.store.id ? a.store : Shelf.at(a, \1);\n')],
    'DatesPage.java': [
        (r'(?m)^(        for \(int \w+ : (?:Children|Homes)\.\w+\(a[^\n]*?)\bstore\((\w+)\)', r'\1look(\2)'),
        (r'Store s = store\(home\);\n(?=        if \(!s\.me)', 'Store s = look(home);\n'),
        (r'return store\(home\)\.can', 'return look(home).can'),
        (r'    Store store\(int id\) \{', '    private Store look(int id) {\n        return id == a.store.id ? a.store : Shelf.at(a, id);\n    }\n\n    Store store(int id) {'),
    ],
    'Reminders.java': [(r'loaded\.computeIfAbsent\((id|f), i -> new Store\(c, i\)\)', r'Shelf.at(c, \1)')],
    'ReminderReceiver.java': [(r'schedule\(c, new Store\(c, id\)\)', 'schedule(c, Shelf.at(c, id))')],
    'SleepNote.java': [(r'update\(c, new Store\(c, id\)\)', 'update(c, Shelf.at(c, id))')],
    'Sync.java': [(r'new Store\(c, (f|home)\)\.things', r'Shelf.at(c, \1).things')],
    'HandPage.java': [(r'new Store\(a, (f|home)\)\.things', r'Shelf.at(a, \1).things'), (r'!new Store\(a, k\)\.hasBirthDay', '!Shelf.at(a, k).hasBirthDay')],
}
for p in pathlib.Path(sys.argv[1]).rglob('*.java'):
    s = old = p.read_text()
    for a, b in RULES:
        s = re.sub(a, b, s)
    for a, b in ONLY.get(p.name, []):
        s, n = re.subn(a, b, s)
        # Greift eine Regel nicht mehr, soll der Bau das melden, statt still etwas wegzulassen.
        assert n, (p.name, a)
    if s != old:
        p.write_text(s)

ROOT = pathlib.Path(sys.argv[1]) / 'app/zwergentakt'


def body(name, head, new):
    """Tauscht den Inhalt einer Methode. head steht genau einmal in der Datei."""
    p = ROOT / name
    s = p.read_text()
    assert s.count(head) == 1, (name, head)
    i = s.index('{', s.index(head) + len(head) - 1)
    k, depth = i, 0
    while True:
        depth += {'{': 1, '}': -1}.get(s[k], 0)
        k += 1
        if not depth:
            break
    p.write_text(s[:i] + '{' + new + '}' + s[k:])


body('SleepWidget.java', 'private static void update(Context c, Store s) {', '')
body('SleepTile.java', 'static void refresh(Context c) {', '')
body('SleepNote.java', 'static void update(Context c, Store s) {', '')
body('ShortcutActivity.java', 'static void offer(Context c, Store s) {', '')
body('Labels.java', 'static void print(Context c) {', '''
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            write(out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        web.Js.download("Zwergentakt Etiketten.pdf", "application/pdf", out.toByteArray());
    ''')
body('MainActivity.java', '    void watchBack() {', '')
body('Take.java', 'static boolean from(MainActivity a, Intent i) {', 'return false;')
body('Take.java', 'static boolean pdfs() {', 'return false;')
body('Take.java', 'private static int pages(MainActivity a, Uri u) throws IOException {', 'throw new IOException();')
body('Take.java', 'private static void page(MainActivity a, Uri u, int page, File to) throws IOException {', 'throw new IOException();')
# Statt des Formulars im Handykalender entsteht eine Kalenderdatei.
body('Cal.java', 'private static void open(MainActivity a, String title, long from, long to, boolean all, String place, String note, String rule) {', '''
        web.Js.download(T.t("Termin") + ".ics", "text/calendar", Ics.ics(title, from, to, all, place, note, rule, System.currentTimeMillis()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        a.toast(T.t("Die Kalenderdatei liegt bei deinen Downloads. Öffne sie mit deinem Kalender."));
    ''')
body('Film.java', 'static void ask(MainActivity a) {', '''
        if (!here(a)) {
            a.toast(T.t("Das Video ist gerade abgeschaltet, siehe „Notschalter“."));
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t(TITLE)).setMessage(T.t(ABOUT)).setPositiveButton(T.t("Laden und ansehen"), (d, w) -> web.Js.film(address("V" + a.version()) + " " + address("main"), T.t("Schließen"), T.t(TITLE), T.t("Das Video ließ sich nicht laden. Bitte prüfe das Internet und versuche es später noch einmal.")))
                .setNegativeButton(T.t("Abbrechen"), null).show();
    ''')
# Am Computer gibt es weder Mobilfunk noch die Drive-App.
body('MobileForm.java', 'static boolean here() {', 'return false;')
body('MobileForm.java', 'static boolean metered(Context c) {', 'return false;')
body('MobileForm.java', 'static boolean online(Context c) {', 'return web.Js.online();')
body('MobileForm.java', 'static String net(Context c) {', 'return "";')
body('MobileForm.java', 'static void show(MainActivity a) {', '')
# Mit der Maus wischt niemand, dafür gibt es einen Knopf in der Ecke.
body('SyncCorner.java', 'static boolean here() {', 'return true;')
body('SyncCorner.java', 'private static void tip(ViewGroup v, String s) {', 'v.setContentDescription(s);\n        web.Js.attr(v.el, "title", s);')
body('Fresh.java', 'private static boolean computer() {', 'return true;')
body('HomeForm.java', 'static int place() {', 'return web.Js.place();')
body('HomeForm.java', 'static boolean apple() {', 'return web.Js.apple();')
body('HomeForm.java', 'private static void install() {', 'web.Js.install();')
# Der Computer bremst nichts im Hintergrund.
body('AwakeForm.java', 'static boolean here() {', 'return false;')
body('AwakeForm.java', 'static boolean limited(Context c) {', 'return false;')
body('AwakeForm.java', 'static boolean open(Context c) {', 'return false;')
body('AwakeForm.java', 'static void show(MainActivity a) {', '')
body('AwakeForm.java', 'static boolean free(Context c) {', 'return true;')
body('AwakeForm.java', 'static boolean strict() {', 'return false;')
body('AwakeForm.java', 'private static void maker(MainActivity a) {', '')
body('AwakeForm.java', 'private static void battery(MainActivity a, String app) {', '')
body('AwakeForm.java', 'private static boolean start(MainActivity a, Intent i) {', 'return false;')
body('Speech.java', 'private static boolean window(Context c) {', 'return false;')
body('TipStrip.java', 'private final class Strip extends HorizontalScrollView {', '''
        Strip(Context c) {
            super(c);
            web.Js.mark(el, "snap", true);
            web.Js.mark(el, "single", count < 2);
            post(() -> scrollTo(side() * pos * step(), 0));
            web.Js.on(el, "scroll", e -> {
                if (step() == 0) return;
                at(Math.max(0, Math.min(total - 1, Math.round(Math.abs(getScrollX()) / (float) step()))));
                removeCallbacks(rest);
                if (turn() != 0) postDelayed(rest, 150);
            });
        }

        /** Nach dem Einrasten von einer doppelten Karte zur echten. */
        private final Runnable rest = () -> {
            int by = turn();
            if (by == 0) return;
            pos += by;
            scrollTo(side() * pos * step(), 0);
        };

        private int side() {
            return web.Js.rtl(el) ? -1 : 1;
        }

        private int step() {
            return ((LinearLayout) getChildAt(0)).getChildAt(0).getWidth() + 8;
        }
    ''')
body('AudioExport.java', 'static String save(Context c, int sound, int minutes, Progress progress) throws IOException {', '''
        String name = Synth.NAMES[sound].replace(":", "") + " " + minutes + " Min.wav";
        Synth synth = new Synth(sound);
        int rate = Synth.RATE, total = minutes * 60;
        java.nio.ByteBuffer head = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        head.put("RIFF".getBytes()).putInt(36 + total * rate * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(total * rate * 2);
        web.Js.append(name, head.array());
        long n = 0, all = (long) total * rate, fade = 5L * rate;
        byte[] b = new byte[2 * rate];
        for (int s = 0; s < total; s++) {
            for (int i = 0; i < rate; i++, n++) {
                double gain = 0.8 * Math.min(1, Math.min(n, all - n) / (double) fade);
                short v = (short) (Math.max(-1, Math.min(1, synth.next() * gain)) * 32767);
                b[2 * i] = (byte) v;
                b[2 * i + 1] = (byte) (v >> 8);
            }
            web.Js.append(name, b);
            if (s % 5 > 0) continue;
            if (!progress.at((int) (100L * s / total))) {
                web.Js.finish(name, "");
                return null;
            }
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
        web.Js.finish(name, "audio/wav");
        return name;
    ''')
body('AudioExport.java', 'private static boolean encode(ParcelFileDescriptor file, Synth synth, long total, Progress progress) throws IOException {', 'return false;')
# Namen der Symbole, Seiten und Empfänger, denn im Browser gibt es weder Ressourcen noch Reflexion.
r = (ROOT / 'R.java').read_text()
block = re.search(r'class drawable \{(.*?)\n  \}', r, re.S).group(1)
names = re.findall(r'int (\w+)=(0x\w+)', block) + [('ic_launcher', x) for x in re.findall(r'int ic_launcher=(0x\w+)', r)]
man = pathlib.Path(sys.argv[2]).read_text()
pages = re.findall(r'<activity\b[^>]*?android:name="\.(\w+)"', man)
takers = [x for x in re.findall(r'<receiver\b[^>]*?android:name="\.(\w+)"', man) if x != 'SleepWidget']
pages = [x for x in pages if x not in ('NfcActivity', 'ShortcutActivity', 'LockActivity')]
ver = re.search(r'CODE=(\d+) NAME=(\S+)', pathlib.Path(sys.argv[3]).read_text())
(ROOT / 'Names.java').write_text('''package app.zwergentakt;

/** Beim Bauen erzeugt. */
public final class Names {
    public static final int CODE = %s;
    public static final String VERSION = "%s";

    private Names() {}

    public static String drawable(int id) {
        switch (id) {
%s
            default: throw new IllegalArgumentException();
        }
    }

    public static Class<?> boot() {
        return ReminderReceiver.class;
    }

    public static boolean single(Class<?> c) {
        return c == MainActivity.class;
    }

    public static android.content.BroadcastReceiver receiver(Class<?> c) {
        return %s : null;
    }

    public static android.app.Activity page(Class<?> c) {
        return %s : null;
    }
}
''' % (ver[1], ver[2], '\n'.join('            case %s: return "%s";' % (b, a) for a, b in names),
       ' : '.join('c == %s.class ? new %s()' % (x, x) for x in takers), ' : '.join('c == %s.class ? new %s()' % (x, x) for x in pages)))
