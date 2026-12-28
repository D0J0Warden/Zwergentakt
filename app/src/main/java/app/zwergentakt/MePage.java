package app.zwergentakt;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Auszeit für Eltern: Ideen passend zur Zeit, ein stiller Timer, Atempause und wer in dieser Woche schon dran war. */
final class MePage {
    private static final String BLUES = "https://gesund.bund.de/wochenbettdepression";
    private final MainActivity a;
    /** Stelle in Me.MINUTES, -1 = nach der Schlafvorhersage. */
    private int time = -1, idea;
    private boolean free;

    MePage(MainActivity a) {
        this.a = a;
    }

    /** Die laufende Auszeit gehört nur zu diesem Handy. */
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("me", Context.MODE_PRIVATE);
    }

    void draw(LinearLayout page) {
        a.life.head(page, "Zeit für mich", T.t("Für dich, nicht fürs Kind. Auch fünf Minuten zählen."));
        long now = System.currentTimeMillis(), until = prefs(a).getLong("until", 0);
        if (until > now) running(page, until);
        else {
            if (until > 0) end(until);
            choose(page, now);
        }

        LinearLayout two = Ui.row(a);
        two.addView(Ui.button(a, T.t("Kurz durchatmen"), false, v -> breathe()), Ui.share(a, 0));
        two.addView(Ui.button(a, T.t("Auszeit planen"), false, v -> plan()), Ui.share(a, 8));
        page.addView(two, Ui.full(a, 14));
        page.addView(Ui.button(a, T.t("Um eine Pause bitten"), false, v -> ask()), Ui.full(a, 8));

        Map<String, Integer> week = Me.week(a.store.things, LocalDate.now(a.zone).toEpochDay());
        page.addView(Ui.title(a, T.t("Auszeiten in dieser Woche")));
        for (Map.Entry<String, Integer> e : week.entrySet()) a.life.line(page, e.getKey().isEmpty() ? T.t("Ich") : e.getKey(), "", Ui.span(e.getValue() * SleepMath.MIN), null);
        a.life.hint(page, week.isEmpty() ? T.t("Noch keine. Starte oben eine, sie zählt dann hier mit.") : T.t("Kein Wettbewerb, nur eine Erinnerung, dass alle mal dran sind. Seid ihr in derselben Familie, seht ihr beide dieselbe Liste."));

        page.addView(Ui.title(a, T.t("Was mir guttut")));
        for (Thing t : Life.of(a.store.things, Thing.TREAT)) a.life.line(page, t.title, t.count == 0 ? T.t("Passt immer") : T.t("{0} Min", t.count), "", () -> treat(t));
        page.addView(Ui.button(a, T.t("Eigene Idee hinzufügen"), false, v -> treat(null)), Ui.full(a, 8));

        page.addView(Ui.title(a, T.t("Wenn es mehr ist als müde")));
        a.card(T.t("Hol dir Hilfe, du musst das nicht allein schaffen"), T.t("Ein Stimmungstief nach der Geburt vergeht meist nach einigen Tagen. Hält es länger als zwei Wochen an, sprich mit deiner Hebamme oder Arztpraxis. Bei Gedanken, dir oder dem Kind etwas anzutun, ruf sofort die 112. Quelle: {0}", "gesund.bund.de"), () -> a.browse(BLUES));
        a.card(T.t("Elterntelefon 0800 111 0 550"), T.t("Kostenlos. Mo bis Fr 9 bis 17 Uhr, Di und Do bis 19 Uhr"), () -> a.more.dial("08001110550"));
    }

    // ---------------------------------------------------------------- Idee und Timer

    private void choose(LinearLayout page, long now) {
        // Nur solange geschlafen wird, sagt die Vorhersage etwas über freie Zeit.
        long left = a.store.asleep() ? (a.store.forecast().wakeAt - now) / SleepMath.MIN : 0;
        if (left >= 5) a.life.hint(page, T.t("Dein Kind schläft voraussichtlich noch etwa {0}.", Ui.span(left * SleepMath.MIN)));
        int stage = time >= 0 ? time : left >= 5 ? Me.fits(left) : 1;
        String[] names = new String[Me.MINUTES.length];
        for (int i = 0; i < names.length; i++) names[i] = T.t("{0} Min", Me.MINUTES[i]);
        page.addView(Ui.choice(a, names, stage, i -> {
            time = i;
            idea = 0;
            a.render();
        }), Ui.full(a, 12));
        page.addView(Ui.choice(a, new String[] {T.t("Ich passe auf"), T.t("Jemand anderes")}, free ? 1 : 0, i -> {
            free = i == 1;
            idea = 0;
            a.render();
        }), Ui.full(a, 8));
        List<Me.Idea> offer = Me.offer(Me.MINUTES[stage], free, a.store.things);
        // Jeden Tag beginnt es mit einer anderen Idee.
        Me.Idea x = offer.get((int) ((LocalDate.now(a.zone).toEpochDay() + idea) % offer.size()));
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.box(a, Ui.SURFACE, 24));
        TextView picture = Ui.text(a, x.emoji, 44, Ui.TEXT), title = Ui.head(a, T.t(x.title), 21), text = Ui.text(a, T.t(x.text), 16, Ui.DIM);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (TextView t : new TextView[] {picture, title, text}) t.setGravity(Gravity.CENTER);
        box.addView(picture);
        box.addView(title, Ui.full(a, 6));
        if (!x.text.isEmpty()) box.addView(text, Ui.full(a, 6));
        page.addView(box, Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Auszeit starten"), true, v -> start(Me.MINUTES[stage], T.t(x.title))), Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Andere Idee"), false, v -> {
            idea++;
            a.render();
        }), Ui.full(a, 8));
    }

    private void start(int minutes, String what) {
        long now = System.currentTimeMillis(), until = now + minutes * SleepMath.MIN;
        prefs(a).edit().putLong("since", now).putLong("until", until).putString("what", what).putInt("child", a.store.id).apply();
        Alarm x = new Alarm(until, T.t("Deine Auszeit ist um"), T.t("Schön, dass du sie dir genommen hast."), false, "");
        x.child = a.store.id;
        x.open = MainActivity.ME;
        Reminders.add(a, x);
        a.changed();
        a.askNotifications();
    }

    private void running(LinearLayout page, long until) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 24);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.box(a, Ui.TODO, 24));
        TextView title = Ui.head(a, T.t("Auszeit bis {0} Uhr", Ui.clock(until)), 24), what = Ui.text(a, prefs(a).getString("what", ""), 17, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        what.setGravity(Gravity.CENTER);
        box.addView(title);
        box.addView(what, Ui.full(a, 8));
        page.addView(box, Ui.full(a, 14));
        a.life.hint(page, T.t("Leg das Handy ruhig weg, es meldet sich leise."));
        page.addView(Ui.button(a, T.t("Auszeit beenden"), false, v -> {
            Reminders.remove(a, until);
            end(System.currentTimeMillis());
            a.changed();
        }), Ui.full(a, 8));
    }

    /** Trägt die Auszeit ein. Unter einer Minute war es wohl ein Versehen. */
    private void end(long at) {
        SharedPreferences p = prefs(a);
        // Wurde inzwischen ein anderes Kind gewählt, wartet der Eintrag, bis das richtige wieder offen ist.
        if (p.getInt("child", 0) != a.store.id && java.util.Arrays.stream(Children.ids(a)).anyMatch(k -> k == p.getInt("child", 0))) return;
        long since = p.getLong("since", at);
        int minutes = (int) ((at - since) / SleepMath.MIN);
        p.edit().clear().apply();
        if (minutes < 1) return;
        Thing t = a.life.make(Thing.PAUSE, a.store.me);
        t.count = minutes;
        t.at = Album.day(since, a.zone);
        a.store.things.add(t);
        a.store.save();
    }

    // ---------------------------------------------------------------- Planen und bitten

    private void plan() {
        String name = a.store.me.isEmpty() ? T.t("Auszeit") : T.t("Auszeit für {0}", Hobby.name(a.store.me));
        a.more.editAppointment(name, null, null);
    }

    private void ask() {
        String[] texts = {T.t("Ich brauche heute {0} Minuten für mich. Übernimmst du?", 30), T.t("Magst du heute Abend übernehmen? Ich würde gern mal in Ruhe baden."), T.t("Kannst du diese Woche eine Stunde aufpassen? Ich möchte einfach mal raus.")};
        new AlertDialog.Builder(a).setTitle(T.t("Um eine Pause bitten")).setItems(texts, (d, i) -> a.share(texts[i], T.t("Um eine Pause bitten"))).setNegativeButton(T.t("Schließen"), null).show();
    }

    private void treat(Thing old) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Zum Beispiel Gitarre spielen"), old == null ? "" : old.title);
        int[] minutes = {0, 5, 15, 30, 60}, now = {old == null ? 0 : old.count};
        int at = 0;
        String[] names = new String[minutes.length];
        names[0] = T.t("Immer");
        for (int i = 1; i < names.length; i++) {
            names[i] = minutes[i] + "";
            if (minutes[i] == now[0]) at = i;
        }
        box.addView(name);
        box.addView(Ui.text(a, T.t("Bei wie vielen Minuten vorschlagen?"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(Ui.choice(a, names, at, i -> now[0] = minutes[i]), Ui.full(a, 6));
        a.life.show(T.t("Was mir guttut"), box, () -> {
            if (LifePage.get(name).isEmpty()) return;
            Thing t = old == null ? a.life.make(Thing.TREAT, "") : old;
            t.title = LifePage.get(name);
            t.count = now[0];
            Life.put(a.store, t);
            a.changed();
        }, old == null ? null : () -> a.life.remove(old, old.title));
    }

    // ---------------------------------------------------------------- Atempause

    private void breathe() {
        Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar);
        LinearLayout box = Ui.column(a);
        box.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(a, 24);
        box.setPadding(pad, pad * 2, pad, pad * 2);
        TextView hint = Ui.text(a, T.t("Folge dem Kreis, so lange du magst. Wird dir schwindelig, atme einfach normal weiter."), 15, Ui.DIM);
        hint.setGravity(Gravity.CENTER);
        box.addView(new Breath(a), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        box.addView(hint);
        box.addView(Ui.button(a, T.t("Fertig"), true, v -> d.dismiss()), Ui.full(a, 20));
        d.setContentView(box);
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d.show();
    }

    /** Ein Kreis, der vier Sekunden wächst und sechs Sekunden schrumpft. */
    private static final class Breath extends View {
        private static final long IN = 4000, OUT = 6000;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long start = SystemClock.uptimeMillis();
        private boolean in = true;

        Breath(Context c) {
            super(c);
            setContentDescription(T.t("Einatmen"));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Ui.HEAD);
        }

        @Override
        protected void onDraw(Canvas c) {
            // Die Zeit zählt selbst, damit der Kreis auch bei abgeschalteten Animationen läuft.
            long t = (SystemClock.uptimeMillis() - start) % (IN + OUT);
            boolean now = t < IN;
            float part = now ? t / (float) IN : 1 - (t - IN) / (float) OUT, size = (float) (0.5 - Math.cos(part * Math.PI) / 2);
            float x = getWidth() / 2f, y = getHeight() / 2f, most = Math.min(x, y) * 0.95f, r = most * (0.45f + 0.55f * size);
            paint.setColor(Ui.SURFACE);
            c.drawCircle(x, y, most, paint);
            paint.setColor(Ui.SLEEP);
            c.drawCircle(x, y, r, paint);
            paint.setColor(Ui.BG);
            paint.setTextSize(Ui.dp(getContext(), 24));
            c.drawText(now ? T.t("Einatmen") : T.t("Ausatmen"), x, y + Ui.dp(getContext(), 8), paint);
            if (now != in) {
                in = now;
                setContentDescription(now ? T.t("Einatmen") : T.t("Ausatmen"));
            }
            postInvalidateOnAnimation();
        }
    }
}
