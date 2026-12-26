package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Unterseiten zum Festhalten und Weitergeben: Übergabe, Wochenrückblick, Zahnkalender und Album. */
final class KeepPage {
    private static final DateTimeFormatter DATE = MorePage.DATE;
    private static final int[] HOURS = {0, 4, 8, 12, 24};
    private final MainActivity a;
    private int period = -1, weeksBack;

    KeepPage(MainActivity a) {
        this.a = a;
    }

    private void top(LinearLayout page, String name, String text) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, name, 26), Ui.full(a, 16));
        page.addView(Ui.text(a, text, 14, Ui.DIM), Ui.full(a, 4));
    }

    private void lines(LinearLayout page, List<String> lines, String empty) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        for (String s : lines) box.addView(Ui.text(a, s, 16, Ui.TEXT), Ui.full(a, 6));
        if (lines.isEmpty()) box.addView(Ui.text(a, empty, 15, Ui.DIM), Ui.full(a, 4));
        page.addView(box, Ui.full(a, 12));
    }

    // ---------------------------------------------------------------- Übergabe

    private List<String> unseen() {
        List<SleepMath.Sleep> sleeps = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        for (SleepMath.Sleep s : a.store.sleeps) if (a.store.unseen.contains(s.id)) sleeps.add(s);
        for (Event e : a.store.events) if (a.store.unseen.contains(e.id)) events.add(e);
        return Digest.handover(sleeps, events, a.zone);
    }

    private List<String> since(int hours) {
        long from = System.currentTimeMillis() - hours * 60 * SleepMath.MIN;
        List<SleepMath.Sleep> sleeps = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        for (SleepMath.Sleep s : a.store.sleeps) if (s.end == 0 || s.end > from) sleeps.add(s);
        for (Event e : a.store.events) if (e.at > from) events.add(e);
        return Digest.handover(sleeps, events, a.zone);
    }

    /** Kurzfassung für Heute, null ohne Neues. */
    String news() {
        List<String> l = unseen();
        return l.isEmpty() ? null : String.join("\n", l);
    }

    void seen() {
        a.store.unseen.clear();
        a.store.save();
    }

    void handover(LinearLayout page) {
        top(page, T.t("Übergabe"), T.t("Was seit deinem letzten Blick dazukam oder in den letzten Stunden war. Praktisch beim Schichtwechsel zu Hause."));
        List<String> news = unseen();
        int now = period >= 0 ? period : news.isEmpty() ? 2 : 0;
        page.addView(Ui.choice(a, new String[] {T.t("Neu"), T.t("4 Std"), T.t("8 Std"), T.t("12 Std"), T.t("24 Std")}, now, i -> {
            period = i;
            a.render();
        }), Ui.full(a, 14));
        List<String> lines = now == 0 ? news : since(HOURS[now]);
        lines(page, lines, now == 0 ? Sync.active(a) ? T.t("Nichts Neues vom anderen Elternteil.") : T.t("Dafür braucht es das gemeinsame Profil auf beiden Handys. Die Stunden daneben gehen auch ohne.") : T.t("In dieser Zeit wurde nichts eingetragen."));
        SleepMath.Forecast f = a.store.hasBirthDay ? a.store.forecast() : null;
        if (f != null && f.wakeAt > 0) page.addView(Ui.text(a, T.t("Wacht wohl gegen {0} Uhr auf.", Ui.clock(f.wakeAt)), 15, Ui.DIM), Ui.full(a, 10));
        else if (f != null && !f.plan.isEmpty()) page.addView(Ui.text(a, T.t("{0} bis {1} Uhr.", (f.plan.get(0).night ? T.t("Müde für die Nacht etwa ") : T.t("Müde etwa ")) + Ui.clock(f.plan.get(0).from), Ui.clock(f.plan.get(0).to)), 15, Ui.DIM), Ui.full(a, 10));
        if (!lines.isEmpty()) page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> a.share((now == 0 ? T.t("Neu bei {0}", a.babyName()) : T.t("Die letzten {0} Stunden mit {1}", HOURS[now], a.babyName()))
                + ":\n" + String.join("\n", lines), T.t("Übergabe teilen"))), Ui.full(a, 14));
        if (!news.isEmpty() && now == 0) page.addView(Ui.button(a, T.t("Alles gesehen"), false, v -> {
            seen();
            a.render();
        }), Ui.full(a, 8));
    }

    // ---------------------------------------------------------------- Wochenrückblick

    void week(LinearLayout page) {
        LocalDate last = LocalDate.now(a.zone).minusWeeks(weeksBack);
        top(page, T.t("Wochenrückblick"), T.t("Vom {0} bis {1}", last.minusDays(6).format(DATE), last.format(DATE)));
        List<String> lines = Digest.week(a.store.sleeps, a.store.events, a.store.stock, a.store.settings, last, System.currentTimeMillis(), a.zone);
        lines(page, lines, T.t("In dieser Woche wurde nichts eingetragen."));
        long from = last.minusDays(6).atStartOfDay(a.zone).toInstant().toEpochMilli(), to = last.plusDays(1).atStartOfDay(a.zone).toInstant().toEpochMilli();
        List<Event> shots = new ArrayList<>();
        for (Event e : a.store.events) if (e.at >= from && e.at < to && Media.has(Media.photo(a, a.store.id, e))) shots.add(e);
        for (Event e : shots) picture(page, e);
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Woche davor"), false, v -> go(1)), Ui.share(a, 0));
        if (weeksBack > 0) row.addView(Ui.button(a, T.t("Woche danach"), false, v -> go(-1)), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 14));
        if (!lines.isEmpty()) page.addView(Ui.button(a, T.t("Als Nachricht teilen"), true, v -> a.share(T.t("Die Woche von {0}, {1} bis {2}:\n{3}", a.babyName(), last.minusDays(6).format(DATE), last.format(DATE), String.join("\n", lines)), T.t("Rückblick teilen"))), Ui.full(a, 8));
        page.addView(Ui.text(a, T.t("Benachrichtigung jeden Sonntag um {0} Uhr", Digest.HOUR), 14, Ui.DIM), Ui.full(a, 18));
        page.addView(Ui.choice(a, new String[] {T.t("An"), T.t("Aus")}, a.store.weekly ? 0 : 1, i -> {
            a.store.weekly = i == 0;
            a.changed();
            if (i == 0) a.askNotifications();
        }), Ui.full(a, 6));
    }

    private void go(int by) {
        weeksBack += by;
        a.open(MainActivity.WEEK);
    }

    // ---------------------------------------------------------------- Zähne

    void teeth(LinearLayout page) {
        top(page, T.t("Zahnkalender"), T.t("Tippe einen Zahn an, sobald er zu sehen oder zu fühlen ist. Rechts und links gelten aus Sicht deines Kindes, wie beim Zahnarzt."));
        Map<Integer, Event> there = new TreeMap<>();
        for (Event e : a.store.events) if (e.type == Event.TOOTH && Teeth.number(e.text) != 0) there.put(Teeth.number(e.text), e);
        double months = a.store.hasBirthDay ? SleepMath.age(a.store.settings, System.currentTimeMillis(), a.zone) : -1;
        page.addView(new ToothView(a, there.keySet(), months, t -> tooth(t, there.get(t))), Ui.full(a, 12));
        if (months >= 0) page.addView(Ui.text(a, T.t("Umrandet sind Zähne, die in diesem Alter üblich sind. Ein paar Monate früher oder später sind normal."), 14, Ui.DIM), Ui.full(a, 4));
        page.addView(Ui.title(a, T.t("Alle Zähne")));
        int[] order = {71, 81, 51, 61, 52, 62, 72, 82, 54, 64, 74, 84, 53, 63, 73, 83, 55, 65, 75, 85};
        for (int t : order) {
            Event e = there.get(t);
            int[] m = Teeth.months(t);
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            row.setBackground(Ui.box(a, e == null ? Ui.SURFACE : Ui.RAISED, Ui.ROUND));
            String[] name = Teeth.name(t).split(", ");
            LinearLayout text = Ui.column(a);
            text.addView(Ui.text(a, name[1].substring(0, 1).toUpperCase(java.util.Locale.GERMAN) + name[1].substring(1), 16, Ui.TEXT));
            text.addView(Ui.text(a, name[0], 14, Ui.DIM));
            row.addView(text, Ui.share(a, 0));
            row.addView(Ui.text(a, e == null ? T.t("{0} bis {1} Monate", m[0], m[1]) : T.t("seit {0}", date(e.at)), 14, e == null ? Ui.DIM : Ui.ACCENT));
            row.setOnClickListener(v -> tooth(t, e));
            page.addView(row, Ui.full(a, 6));
        }
        page.addView(Ui.text(a, T.t("Den ersten Zahn von Anfang an mit weicher Kinderzahnbürste putzen. Fragen dazu beantwortet die Zahnarztpraxis."), 14, Ui.DIM), Ui.full(a, 12));
        page.addView(Ui.button(a, T.t("Quelle: kindergesundheit-info.de"), false, v -> a.browse(Teeth.URL)), Ui.full(a, 8));
    }

    private void tooth(int t, Event old) {
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(Teeth.name(t));
        if (old == null) {
            b.setMessage(T.t("Ist der Zahn da?")).setPositiveButton(T.t("Heute gesehen"), (d, w) -> keep(t, null, System.currentTimeMillis()))
                    .setNegativeButton(T.t("Anderer Tag"), (d, w) -> a.pickTime(System.currentTimeMillis(), x -> keep(t, null, x)))
                    .setNeutralButton(T.t("Abbrechen"), null).show();
        } else {
            b.setMessage(T.t("Eingetragen am {0}", date(old.at))).setPositiveButton(T.t("Schließen"), null)
                    .setNegativeButton(T.t("Datum ändern"), (d, w) -> a.pickTime(old.at, x -> keep(t, old, x)))
                    .setNeutralButton(T.t("Entfernen"), (d, w) -> {
                        a.store.events.remove(old);
                        a.changed();
                    }).show();
        }
    }

    private void keep(int t, Event old, long at) {
        Event e = old == null ? new Event() : old;
        e.type = Event.TOOTH;
        e.text = t + "";
        e.at = Math.min(at, System.currentTimeMillis());
        if (old == null) a.store.events.add(e);
        a.changed();
    }

    private String date(long t) {
        return Instant.ofEpochMilli(t).atZone(a.zone).toLocalDate().format(DATE);
    }

    // ---------------------------------------------------------------- Album

    void album(LinearLayout page) {
        top(page, T.t("Album"), T.t("Meilensteine und alle Einträge mit Foto. Die Bilder bleiben auf diesem Handy und sind nicht in der normalen Sicherung enthalten."));
        page.addView(Ui.button(a, T.t("Meilenstein mit Foto"), true, v -> a.edit(Event.MILESTONE)), Ui.full(a, 14));
        List<Event> list = new ArrayList<>();
        for (Event e : a.store.events) if (e.type == Event.MILESTONE || Media.has(Media.photo(a, a.store.id, e))) list.add(0, e);
        if (list.isEmpty()) page.addView(Ui.text(a, T.t("Das erste Lächeln, der erste Brei, das erste Mal gedreht: Hier entsteht euer Album."), 15, Ui.DIM), Ui.full(a, 16));
        for (Event e : list) picture(page, e);
        page.addView(Ui.title(a, T.t("Fotos und Sprachnotizen sichern")));
        page.addView(Ui.text(a, T.t("Für ein neues Handy: zuerst die normale Sicherung einlesen, danach diese ZIP-Datei."), 14, Ui.DIM));
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Speichern"), false, v -> a.saveMedia()), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Einlesen"), false, v -> a.openMedia()), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 8));
    }

    private void picture(LinearLayout page, Event e) {
        LinearLayout box = Ui.column(a);
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        File f = Media.photo(a, a.store.id, e);
        if (Media.has(f)) {
            ImageView i = PhotoField.image(a, f, 220, () -> PhotoField.show(a, f));
            box.addView(i);
        }
        LinearLayout text = Ui.column(a);
        text.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 14));
        String t = e.detail();
        text.addView(Ui.text(a, e.type == Event.MILESTONE ? t : T.t(Event.NAMES[e.type]) + (t.isEmpty() ? "" : ": " + t), 17, Ui.TEXT));
        String when = date(e.at);
        if (a.store.hasBirthDay && LocalDate.ofEpochDay(a.store.settings.birthDay).compareTo(Instant.ofEpochMilli(e.at).atZone(a.zone).toLocalDate()) <= 0) {
            when += ", " + MainActivity.ageSince(LocalDate.ofEpochDay(a.store.settings.birthDay), Instant.ofEpochMilli(e.at).atZone(a.zone).toLocalDate());
        }
        text.addView(Ui.text(a, when, 14, Ui.DIM), Ui.full(a, 2));
        if (e.type == Event.MILESTONE) {
            text.addView(Ui.button(a, T.t("Als Karte teilen"), false, v -> MilestoneCard.share(a, t, e.at, f)), Ui.full(a, 10));
        }
        box.addView(text);
        box.setOnClickListener(v -> a.edit(e));
        page.addView(box, Ui.full(a, 10));
    }
}
