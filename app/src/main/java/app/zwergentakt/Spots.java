package app.zwergentakt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Erklärt die echten Seiten: Alles wird abgedunkelt, nur eine Stelle bleibt hell und bekommt einen Rahmen, daneben steht, wofür sie da ist.
 * Ein Tipp in den Rahmen führt aus, was dort steht. Fehlt eine Stelle, etwa weil sie nicht zum Alter passt, geht es mit der nächsten weiter.
 */
final class Spots {
    /** Besondere Stellen, die keinen festen Text haben. */
    private static final String ARC = "@arc", LEFT = "@left", RIGHT = "@right", DAYS = "@days", STAR = "@star", SEARCH = "@search", CHECKUP = "@checkup", DOSE = "@dose", TOPIC = "@topic", PULL = "@pull", SEND = "@send", WRITE = "@write", MIC = "@mic", CAMERA = "@camera", CALENDAR = "@calendar";

    private static final class Spot {
        final int tab;
        final String text;
        /** Wonach auf der Seite gesucht wird, das Erste, das es gibt. */
        final String[] names;
        /** Ein Reiter unten statt einer Stelle auf der Seite. */
        final boolean bottom;
        /** Zum Mitmachen: Ein Tipp in den Rahmen führt es aus. */
        final boolean act;

        Spot(int tab, boolean bottom, boolean act, String text, String... names) {
            this.tab = tab;
            this.bottom = bottom;
            this.act = act;
            this.text = text;
            this.names = names;
        }
    }

    private static final Spot[] ALL = {
            look(0, "Das Wichtigste zuerst: Zieh oben auf der Seite mit dem Finger nach unten und lass los. Dann holt die App sofort, was die anderen eingetragen haben. Das geht auf jeder Seite.", PULL),
            look(0, "Der Bogen zeigt, wie lange dein Kind wach ist oder schläft und wann die nächste Müdigkeit zu erwarten ist. Alle Zeiten sind Schätzungen.", ARC),
            look(0, "Mit den Pfeilen oder einem Wisch zur Seite siehst du andere Tage: was war und was die App für morgen schätzt.", DAYS),
            look(0, "Damit trägst du Schlaf ein: ein Tipp beim Einschlafen, einer beim Aufwachen.", "Eingeschlafen", "Aufgewacht"),
            look(0, "Ein Tipp auf so einen Knopf trägt etwas ein. Hältst du ihn gedrückt, kannst du genauere Angaben machen.", "Trinken", "Essen", "Windel", "Windel nass", "Mehr eintragen"),
            look(0, "Mit dem Plus holst du Kacheln auf die Seite.", "Hinzufügen"),
            look(0, "Mit dem Minus nimmst du Kacheln wieder weg. Einträge bleiben erhalten, mit dem Häkchen bist du fertig.", "Entfernen"),
            go(0, "Weiter geht es im Tagebuch. Tippe auf den Reiter.", "Tagebuch"),
            look(MainActivity.DIARY, "Mit diesem Knopf trägst du alles Weitere ein. Ein Tipp auf einen Eintrag darunter ändert oder löscht ihn.", "Mehr eintragen"),
            look(MainActivity.DIARY, "Hast du etwas vergessen? Schlaf lässt sich auch für mehrere Tage nachtragen.", "Schlaf nachtragen"),
            look(MainActivity.DIARY, "Mit dem Plus holst du Kacheln auf die Seite.", "Hinzufügen"),
            look(MainActivity.DIARY, "Mit dem Minus nimmst du Kacheln wieder weg. Einträge bleiben erhalten, mit dem Häkchen bist du fertig.", "Entfernen"),
            go(MainActivity.DIARY, "Unter „Orga“ liegen Termine, Kita, Schule und alles für die Familie. Tippe auf den Reiter.", "Orga"),
            look(MainActivity.ORGA, "Alles ist nach Themen sortiert. Ein Tipp klappt ein Thema auf oder zu.", TOPIC),
            look(MainActivity.ORGA, "Der Stern holt einen Punkt ganz nach oben. So findest du ihn schnell wieder.", STAR),
            look(MainActivity.ORGA, "Mit dem Stift blendest du hier Punkte ein und aus.", "Hinzufügen und entfernen"),
            look(MainActivity.ORGA, "Ist dir das zu viel? Hier blendest du aus, was ihr nicht braucht.", "Menüs anpassen"),
            go(MainActivity.ORGA, "Die Statistik fasst eure Einträge zusammen. Tippe auf den Reiter.", "Statistik"),
            look(3, "Hier wählst du, wie viele Tage die Auswertung zeigt.", "14 Tage"),
            go(3, "Unter „Mehr“ findest du Familie, Einstellungen und Hilfe. Tippe auf den Reiter.", "Mehr"),
            look(MainActivity.MORE, "Notruf und Bereitschaftsdienst stehen immer ganz oben.", "Notruf"),
            look(MainActivity.MORE, "Du suchst etwas? Schreibe hier ein Wort, zum Beispiel „Zahn“. Das findet auch alles aus „Orga“.", SEARCH),
            look(MainActivity.MORE, "Hier legst du fest, wer zur Familie gehört und wer was sehen darf.", "Familie"),
            look(MainActivity.MORE, "Alles zum Einstellen steckt hier: Bereiche, Schlaf, Erinnerungen, Sperre und Sicherung.", "Einstellungen"),

            act(MainActivity.TRACK, "Tippe an, was ihr eintragen möchtet. Ohne Auswahl bleibt alles sichtbar.", "Schlaf"),
            act(MainActivity.NEED, "Tippe an, was ihr nutzen möchtet. Ohne Auswahl bleibt alles sichtbar.", "Haushalt und Alltag"),
            look(MainActivity.SETTINGS, "Alles ist nach Themen sortiert. Ein Tipp klappt ein Thema auf oder zu.", TOPIC),
            look(MainActivity.SETTINGS, "Hier blendest du aus, was ihr nicht braucht.", "Welche Bereiche braucht ihr?"),
            look(MainActivity.SETTINGS, "Ist dir die Schrift zu klein, stellst du sie hier größer.", "Schriftgröße"),
            look(MainActivity.SETTINGS, "Kommen Erinnerungen oder Einträge zu spät? Hier stellst du um, dass dein Handy Zwergentakt nicht bremst.", AwakeForm.NAME),
            look(MainActivity.SETTINGS, "Macht eine Funktion Ärger, schaltest du sie hier einzeln ab.", "Notschalter"),
            look(MainActivity.SETTINGS, "Hier stellst du ein, ob die App Aufnahmen gleich als Text mitschreibt.", "Aufnahmen mitschreiben"),
            act(MainActivity.SETTINGS, "Tippe auf „Morgens wach gegen“ und stelle ein, wann ihr meistens aufsteht.", "Morgens wach gegen"),
            look(MainActivity.DATES, "Hier trägst du alles mit einem Datum ein: Termine für Mama, Papa, ein Kind oder alle, Elternabende, Fristen, Klassenarbeiten und Geburtstage.", "Termin eintragen"),
            look(MainActivity.DATES, "Im Archiv liegen erledigte Termine. Hier verschickst du den Kalender auch als Bild und liest Kalenderdateien ein.", "Archiv, Export und mehr"),
            look(MainActivity.BUDGET, "Oben siehst du, was in diesem Monat noch übrig ist. Hier trägst du eine Ausgabe ein.", "Ausgabe eintragen"),
            look(MainActivity.BUDGET, "Miete, Gehalt, Kindergeld oder Kitabeitrag trägst du einmal ein. Danach zählen sie in jedem Monat von selbst mit.", "Regelmäßiges eintragen"),
            act(MainActivity.DINNER, "Tippe auf einen Tag und trage ein, was es gibt. Die Zutaten kommen auf Wunsch auf die Einkaufsliste.", "+"),
            look(MainActivity.BINS, "Hier trägst du ein, wann welche Tonne abgeholt wird. Mit einer Datei vom Abfallkalender eurer Stadt geht es auf einmal.", "Tonne hinzufügen"),
            act(MainActivity.TRIP, "Lege eine Reise an, dann schlägt die App die Packliste vor.", "Neue Reise"),
            look(MainActivity.LINKS, "Hier scannst du jeden Code, den dir Kita oder Schule zeigt: erst den zum Verbinden, später ihre Dokumente.", "Code scannen"),
            look(MainActivity.ORG, "Zeigt eine Familie ihren QR-Code, scannst du ihn hier. Das Kind steht danach in der Liste.", "Code einer Familie scannen"),
            look(MainActivity.ORG, "Diesen Code scannt jede Familie einmal, bevor sie euch Angaben gibt.", "Verbindungscode zeigen"),
            look(MainActivity.CHECKUPS, "Hier trägst du einen Termin ein, auf Wunsch mit Erinnerung oder Wecker.", "Termin eintragen"),
            look(MainActivity.CHECKUPS, "Der kleine Pfeil schickt den Termin an eine andere Familie, etwa an Papa oder Oma. Dort übernimmt ihn ein Tipp in den Kalender.", SEND),
            look(MainActivity.CHECKUPS, "Mit dem kleinen Kalender übernimmst du einen Termin in den Kalender deines Handys.", CALENDAR),
            look(MainActivity.MEALS, "Die Kamera liest den Speiseplan deiner Kita, auch für vier Wochen oder einen Monat. Du prüfst alles vor dem Speichern.", CAMERA),
            look(MainActivity.TASKS, "Ein Tipp auf das Mikrofon, und die App hört gleich zu. Sag ruhig mehrere Aufgaben hintereinander. Noch ein Tipp macht Pause.", MIC),
            look(MainActivity.TASKS, "Die Kamera liest den Text von einem Zettel. Die App macht daraus einzelne Einträge, die du vor dem Speichern prüfst.", CAMERA),
            look(MainActivity.SEARCH, "Schreibe hier, wonach du suchst. Gefunden wird alles, was dieses Handy sehen darf.", SEARCH),
            act(MainActivity.CHECKUPS, "Tippe auf eine Untersuchung. Hake sie ab, wenn sie schon war, oder trage den Termin ein.", CHECKUP),
            act(MainActivity.VACCINES, "Tippe auf eine Impfung. Hake sie ab, wenn euer Kind sie schon hat, oder trage einen Termin ein.", DOSE),
            look(MainActivity.PASS, "Fotografiere eine Seite, dann schlägt die App die Angaben vor. Prüfe sie, bevor du speicherst.", "Impfausweis fotografieren"),
            act(MainActivity.PASS, "Ohne Foto geht es auch: Hier trägst du eine Impfung von Hand ein.", "Impfung von Hand eintragen"),
            look(MainActivity.EMERGENCY, "Die fertige Karte kannst du ausdrucken oder jemandem schicken.", "Als PDF teilen"),
            act(MainActivity.EMERGENCY, "Tippe auf ein Feld und trage etwas ein, zum Beispiel die Kinderarztpraxis.", "Kinderarztpraxis mit Telefon"),
            act(MainActivity.HABITS, "Tippe auf „Baden“. Über die drei Punkte stellst du danach ein, wie oft es dran ist.", "Baden"),
            look(MainActivity.FAMILIES, "Hier stellst du ein, was jede Rolle sehen und ändern darf.", "Rollen und Berechtigungen"),
            look(MainActivity.FAMILIES, "Hast du einen Code bekommen? Damit kommst du zu einer Familie dazu.", "Einladung annehmen"),
            look(MainActivity.FAMILIES, "Hier siehst du, wann zuletzt abgeglichen wurde, und gleichst sofort ab. Schneller geht es auf jeder Seite: oben mit dem Finger nach unten wischen.", "Jetzt abgleichen"),
            act(MainActivity.FAMILIES, "Tippe auf „Person hinzufügen“, zum Beispiel für den anderen Elternteil. Nutzt du die App allein, geh einfach weiter.", "Person hinzufügen"),
            look(MainActivity.ROLES, "Soll jemand eigene Rechte haben, legst du dafür eine eigene Rolle an.", "Eigene Rolle anlegen"),
            act(MainActivity.ROLES, "Tippe hier. Jede Kategorie stellst du einzeln ein: nicht zeigen, ansehen oder ändern.", "Großeltern und Betreuung"),
            act(MainActivity.BOARD, "Hier schreibst du eine kurze Nachricht, die alle in der Familie sehen.", "Nachricht anpinnen"),
            look(MainActivity.BOARD, "Zum Schreiben keine Hand frei? Nimm bis zu 20 Sekunden auf, alle in der Familie können es abspielen. Auf Wunsch schreibt die App gleich mit.", "Sprachnachricht aufnehmen"),
            look(MainActivity.BOARD, "Der kleine Pfeil schickt die Nachricht an eine andere Familie, in der du auch bist.", SEND),
            look(MainActivity.BOARD, "Das Mikrofon neben „Abspielen“ schreibt eine Aufnahme als Text auf.", WRITE),
            act(MainActivity.SHOP, "Hier kommt etwas auf die Liste. Wer einkauft, hakt es ab, und alle sehen es.", "Eintragen"),
            act(MainActivity.POLLS, "Stelle eine Frage mit mehreren Antworten. Jede Person hat eine Stimme.", "Neue Abstimmung"),
            look(MainActivity.CARE, "Betreust du selbst Kinder, zeigst du den Eltern hier deinen Code oder scannst ihren.", "Ich betreue Kinder"),
            act(MainActivity.CARE, "Hier wählst du Kinder, Betreuung und was sie sehen darf. Danach bestätigt ihr beide die Übergabe.", "Betreuung einrichten")};

    /** Die beiden Leisten am Rand, ein eigenes Thema im Guide. */
    private static final Spot[] BARS = {
            look(0, "Wisch hier zur Seite, dann blätterst du von Tag zu Tag. Überall sonst kommst du so zum nächsten Reiter.", DAYS),
            look(0, "Das ist die Favoritenleiste. Hier liegen bis zu drei Bereiche, die du oft brauchst, ein Tipp öffnet sie. Zum Einklappen schiebst du sie an den Rand, zum Aufklappen ziehst du sie heraus.", LEFT),
            look(0, "Über das Plus holst du einen Favoriten dazu, ein langer Tipp tauscht einen aus. Hältst du die Leiste fest, lässt sie sich nach oben und unten schieben.", LEFT),
            look(0, "Das ist die Helferleiste. Sie gehört immer zu der Seite, auf der du gerade bist, und lässt sich genauso ziehen und verschieben.", RIGHT),
            look(0, "Das Fragezeichen sagt dir, was auf dieser Seite wichtig ist. Von hier aus lässt du dir die Seite erklären oder öffnest den Guide.", RIGHT + HintEdge.ASK),
            look(0, "Das Zahnrad zeigt die Einstellungen, die zu dieser Seite passen.", RIGHT + HintEdge.GEAR),
            look(0, "Der Pfeil führt zu Updates und zu allem, was neu ist.", RIGHT + HintEdge.NEWS)};

    private static Spot look(int tab, String text, String... names) {
        return new Spot(tab, false, false, text, names);
    }

    private static Spot act(int tab, String text, String... names) {
        return new Spot(tab, false, true, text, names);
    }

    private static Spot go(int tab, String text, String name) {
        return new Spot(tab, true, false, text, name);
    }

    private final MainActivity a;
    private final LinearLayout root, page, tabs;
    private final ScrollView scroll;
    private final Shade shade;
    private final FrameLayout front;
    private final List<Spot> run = new ArrayList<>();
    private int at;
    private Runnable end;
    private View target;

    Spots(MainActivity a, LinearLayout root, ScrollView scroll, LinearLayout page, LinearLayout tabs) {
        this.a = a;
        this.root = root;
        this.scroll = scroll;
        this.page = page;
        this.tabs = tabs;
        shade = new Shade(a);
        front = new FrameLayout(a);
        a.addContentView(shade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        a.addContentView(front, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        shade.setVisibility(View.GONE);
        front.setVisibility(View.GONE);
    }

    /** Auf der gezeigten Seite gibt es gerade etwas zu erklären. */
    boolean can(int tab) {
        for (Spot s : ALL) if (s.tab == tab && !s.bottom && target(s) != null) return true;
        return false;
    }

    boolean active() {
        return !run.isEmpty();
    }

    /** Erklärt eine Seite, danach läuft end. */
    void page(int tab, Runnable end) {
        List<Spot> l = new ArrayList<>();
        for (Spot s : ALL) if (s.tab == tab && !s.bottom) l.add(s);
        start(l, end);
    }

    /** Nur eine Stelle einer Seite. */
    void one(int tab, String name) {
        List<Spot> l = new ArrayList<>();
        for (Spot s : ALL) if (s.tab == tab && s.names[0].equals(name)) l.add(s);
        start(l, null);
    }

    /** Ein einzelnes Thema zum Aufklappen. */
    void topic(int tab, String name) {
        start(new ArrayList<>(java.util.Collections.singletonList(look(tab, "Alles ist nach Themen sortiert. Ein Tipp klappt ein Thema auf oder zu.", name))), null);
    }

    /** Der Rundgang durch alle fünf Reiter. */
    void walk(Runnable end) {
        List<Spot> l = new ArrayList<>();
        // Plus und Minus gibt es auf zwei Seiten, einmal erklären genügt.
        for (Spot s : ALL) if (s.tab < MainActivity.CATCH_UP && l.stream().noneMatch(x -> x.text.equals(s.text))) l.add(s);
        start(l, end);
    }

    /** Die Favoritenleiste links und die Helferleiste rechts. */
    void bars() {
        start(java.util.Arrays.asList(BARS), null);
    }

    /** Wird gerade eine der Leisten erklärt, steht sie offen da. */
    boolean rim() {
        return active() && at >= 0 && at < run.size() && bar(run.get(at));
    }

    private static boolean bar(Spot s) {
        return s.names[0].equals(LEFT) || s.names[0].startsWith(RIGHT);
    }

    private static HintEdge edge(View v) {
        return v instanceof HintEdge ? (HintEdge) v : null;
    }

    private void start(List<Spot> l, Runnable end) {
        stop();
        // Was hier gerade nicht zu sehen ist, zählt nicht mit, etwa eine Liste, die es in dieser Fassung nicht gibt.
        for (Spot s : l) {
            if (s.tab == a.tab) reveal(s);
            if (s.tab != a.tab || target(s) != null) run.add(s);
        }
        this.end = end;
        at = -1;
        step(1);
    }

    /** Beendet das Erklären, ohne weiterzugehen. */
    void stop() {
        run.clear();
        target = null;
        shade.setVisibility(View.GONE);
        front.setVisibility(View.GONE);
        front.removeAllViews();
    }

    private void finish() {
        Runnable r = end;
        stop();
        a.render();
        if (r != null) r.run();
    }

    /** by = 1 weiter, -1 zurück. */
    private void step(int by) {
        int to = at + by;
        if (to < 0) return;
        if (to >= run.size()) {
            finish();
            return;
        }
        at = to;
        Spot s = run.get(to);
        if (a.tab != s.tab) {
            a.open(s.tab);
            if (a.tab != s.tab) {
                // Bei einer Sperre fragt die Seite gerade nach der PIN. Sonst blendet die Rolle dieses Handys sie aus.
                if (by < 0 && to == 0 || ParentLock.closed(a, ParentLock.area(s.tab))) stop();
                else step(by);
                return;
            }
        }
        find(by, 0);
    }

    /** Klappt das Thema auf, in dem die Stelle steckt. */
    private void reveal(Spot s) {
        if (s.bottom) return;
        if (s.tab == MainActivity.SETTINGS) a.settings.reveal(s.names[0]);
        if (s.tab == MainActivity.ORGA && s.names[0].equals(STAR)) a.more.reveal();
    }

    /** Erst nach dem Anordnen der Seite steht fest, wo etwas liegt. */
    private void find(int by, int tries) {
        Spot s = run.get(at);
        reveal(s);
        a.edges();
        page.postDelayed(() -> {
            if (run.isEmpty() || run.get(Math.min(at, run.size() - 1)) != s) return;
            View v = target(s);
            if (v == null) {
                if (tries < 2) find(by, tries + 1);
                else if (by < 0 && at == 0) step(1);
                else step(by);
                return;
            }
            target = v;
            if (!s.bottom && edge(v) == null) scroll.scrollTo(0, Math.max(0, scroll.getScrollY() + place(v)[1] - place(scroll)[1] - scroll.getHeight() / 4));
            page.postDelayed(() -> {
                if (target == v && active()) show(s);
            }, 60);
        }, 60);
    }

    /** Die Seite wurde neu gezeichnet, die Stelle ist jetzt eine andere Ansicht. */
    void redrawn() {
        if (!active() || at < 0 || a.tab != run.get(at).tab) return;
        target = null;
        find(1, 0);
    }

    private void show(Spot s) {
        int[] v = place(target), o = place(shade);
        int[] part = part();
        int y = v[1] - o[1] + part[0];
        front.setPadding(root.getPaddingLeft(), root.getPaddingTop(), root.getPaddingRight(), root.getPaddingBottom() + a.below);
        shade.setVisibility(View.VISIBLE);
        front.setVisibility(View.VISIBLE);
        a.watchBack();
        frame();
        // Die Erklärung steht dort, wo mehr Platz ist.
        bubble(s, y + part[1] / 2f < place(root)[1] - o[1] + root.getHeight() / 2f);
    }

    private void frame() {
        int[] v = place(target), o = place(shade);
        int[] part = part();
        shade.hole(v[0] - o[0], v[1] - o[1] + part[0], target.getWidth(), part[1]);
        follow(target, v, target.getWidth());
    }

    /** Von wo an und wie hoch eingerahmt wird: alles oder in der Helferleiste ein einzelner Knopf. */
    private int[] part() {
        String name = run.get(at).names[0];
        HintEdge e = edge(target);
        return e != null && name.length() > RIGHT.length() && name.startsWith(RIGHT) ? e.part(Integer.parseInt(name.substring(RIGHT.length()))) : new int[] {0, target.getHeight()};
    }

    /** Verschiebt sich die Seite noch, wandert der Rahmen mit. */
    private void follow(View v, int[] was, int wide) {
        page.postDelayed(() -> {
            if (target != v || !active()) return;
            int[] now = place(v);
            if (now[0] != was[0] || now[1] != was[1] || v.getWidth() != wide) frame();
            else follow(v, was, wide);
        }, 300);
    }

    private void bubble(Spot s, boolean below) {
        front.removeAllViews();
        LinearLayout box = Ui.column(a), row = Ui.row(a);
        box.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 12));
        // Nichts soll durch die Erklärung hindurch getippt werden.
        box.setClickable(true);
        box.addView(Ui.text(a, T.t("Schritt {0} von {1}", at + 1, run.size()), 13, Ui.DIM));
        TextView words = Ui.text(a, (s.act ? "👉  " : "") + T.t(s.text), 16, Ui.TEXT);
        words.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(words, Ui.full(a, 4));
        boolean last = at == run.size() - 1;
        if (at > 0) row.addView(Ui.button(a, T.t("Zurück"), false, v -> step(-1)), Ui.share(a, 0));
        row.addView(Ui.button(a, last ? T.t("Fertig") : T.t("Weiter"), true, v -> step(1)), Ui.share(a, at > 0 ? 8 : 0));
        box.addView(row, Ui.full(a, 12));
        if (!last) {
            TextView off = Ui.text(a, T.t("Erklärung beenden"), 14, Ui.DIM);
            off.setGravity(Gravity.CENTER);
            off.setMinHeight(Ui.dp(a, 48));
            off.setOnClickListener(v -> finish());
            box.addView(off, Ui.full(a, 0));
        }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, below ? Gravity.BOTTOM : Gravity.TOP);
        p.setMargins(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        front.addView(box, p);
    }

    /** Ein Tipp in den Rahmen. */
    private void tapped() {
        View v = target;
        Spot s = run.get(at);
        if (!s.act) {
            step(1);
            return;
        }
        // Das Fenster zum Eintragen gehört jetzt der Familie, der Guide wartet solange.
        boolean last = at == run.size() - 1;
        if (last) finish();
        else step(1);
        if (last && v != null) v.performClick();
    }

    /** Zurück am Handy beendet die Erklärung. */
    boolean back() {
        if (!active()) return false;
        finish();
        return true;
    }

    // ---------------------------------------------------------------- Stellen suchen

    private static int[] place(View v) {
        int[] p = new int[2];
        v.getLocationInWindow(p);
        return p;
    }

    private View target(Spot s) {
        // Am Computer gleicht der Knopf in der Ecke ab, dort gibt es nichts zu ziehen.
        if (s.names[0].equals(PULL)) return SyncCorner.here() || page.getChildCount() == 0 ? null : page.getChildAt(0);
        if (s.names[0].equals(DAYS)) return a.daysFrom != null && a.daysFrom.isAttachedToWindow() ? a.daysFrom : null;
        if (s.names[0].equals(LEFT)) return a.edge(true);
        if (s.names[0].startsWith(RIGHT)) {
            HintEdge e = a.edge(false);
            return e == null || s.names[0].length() > RIGHT.length() && e.part(Integer.parseInt(s.names[0].substring(RIGHT.length()))) == null ? null : e;
        }
        for (String name : names(s)) {
            View v = search(s.bottom ? tabs : page, name);
            if (v != null) return whole(v);
        }
        return null;
    }

    private String[] names(Spot s) {
        if (s.names[0].equals(CHECKUP)) {
            List<String> l = new ArrayList<>();
            for (String c : Guide.CHECKUPS) if (!a.store.checkups.contains(c)) l.add(c);
            return l.toArray(new String[0]);
        }
        if (s.names[0].equals(DOSE)) {
            List<String> l = new ArrayList<>();
            if (a.store.hasBirthDay) for (Vaccines.Dose d : Vaccines.of(a.store.settings)) if (!a.store.checkups.contains(d.key)) l.add(d.name);
            return l.toArray(new String[0]);
        }
        return s.names;
    }

    private static View search(View v, String name) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (name.equals(ARC) ? v instanceof ArcView : name.equals(SEARCH) ? v instanceof EditText : name.equals(STAR) ? star(v) : name.equals(SEND) ? sign(v, SendForm.NAME) : name.equals(WRITE) ? sign(v, DiaryPage.WRITE) : name.equals(MIC) ? v instanceof Mic : name.equals(CAMERA) ? sign(v, "Text aus einem Foto lesen") : name.equals(CALENDAR) ? sign(v, Cal.NAME) : name.equals(TOPIC) ? v.getTag() == Fold.HEAD : sign(v, name) || v instanceof TextView && !(v instanceof EditText) && says((TextView) v, T.t(name))) return v;
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View found = search(g.getChildAt(i), name);
            if (found != null) return found;
        }
        return null;
    }

    private static boolean sign(View v, String name) {
        return v instanceof android.widget.ImageView && T.t(name).contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription());
    }

    private static boolean star(View v) {
        return v instanceof android.widget.ImageView && v.hasOnClickListeners() && v.getTag() != TileEdit.SYMBOL;
    }

    /** Rollt zu dieser Stelle, sobald die Seite angeordnet ist. */
    void roll(String name) {
        page.postDelayed(() -> {
            View v = search(page, name);
            if (v == null) v = begins(page, T.t(name));
            if (v != null) scroll.scrollTo(0, Math.max(0, scroll.getScrollY() + place(v)[1] - place(scroll)[1] - scroll.getHeight() / 4));
        }, 120);
    }

    /** Manche Punkte sind auf der Seite ausführlicher beschriftet als in der Übersicht. */
    private static View begins(View v, String name) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && ((TextView) v).getText().toString().replaceFirst("^\\P{L}+", "").startsWith(name)) return v;
        for (int i = 0; v instanceof ViewGroup && i < ((ViewGroup) v).getChildCount(); i++) {
            View found = begins(((ViewGroup) v).getChildAt(i), name);
            if (found != null) return found;
        }
        return null;
    }

    /** Vor dem Namen kann ein Emoji stehen. */
    private static boolean says(TextView v, String name) {
        String s = v.getText().toString();
        return s.equals(name) || s.endsWith("  " + name) || s.endsWith(" " + name) && s.length() <= name.length() + 5;
    }

    /** Die ganze Zeile zum Antippen, nicht nur ihr Text. */
    private View whole(View v) {
        for (View x = v; x != page && x != tabs; x = (View) x.getParent()) if (x.hasOnClickListeners()) return x;
        return v;
    }

    // ---------------------------------------------------------------- Abdunkeln und Rahmen

    private final class Shade extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float left, top, right, bottom;

        Shade(Context c) {
            super(c);
        }

        void hole(float x, float y, float w, float h) {
            int gap = Ui.dp(getContext(), 6);
            // Am Rand des Bildschirms bleibt der Rahmen rundum zu sehen.
            int rim = Ui.dp(getContext(), 2);
            left = Math.max(rim, x - gap);
            top = Math.max(rim, y - gap);
            right = Math.min(getWidth() > 0 ? getWidth() - rim : Float.MAX_VALUE, x + w + gap);
            bottom = y + h + gap;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xCC050B18);
            c.drawRect(0, 0, getWidth(), top, paint);
            c.drawRect(0, bottom, getWidth(), getHeight(), paint);
            c.drawRect(0, top, left, bottom, paint);
            c.drawRect(right, top, getWidth(), bottom, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 3));
            paint.setColor(Ui.ACCENT);
            float r = Ui.dp(getContext(), 10);
            c.drawRoundRect(left, top, right, bottom, r, r, paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP && e.getX() >= left && e.getX() <= right && e.getY() >= top && e.getY() <= bottom && target != null) tapped();
            return true;
        }
    }
}
