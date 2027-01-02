package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Fotoalbum mit Ereignissen, dazu Meilensteine und Fotos aus dem Tagebuch. Daraus entsteht das Fotobuch. */
final class AlbumPage {
    /** So viele Bilder zeigt die Seite auf einmal, damit sie auch bei großen Alben flüssig bleibt. */
    private static final int STEP = 20;
    private final MainActivity a;
    /** Gezeigtes Ereignis, null = alle. */
    private String only;
    private int most = STEP;
    /** Zuletzt gewählt für das Fotobuch, solange die App offen ist. */
    private int format, per = 1, order, span;
    private String title, wish = "";
    private boolean diary = true, lists = true, greetings = true;

    AlbumPage(MainActivity a) {
        this.a = a;
    }

    /** Ein Foto aus der Auswahl mit seinem Aufnahmetag. */
    static final class Shot {
        final File file;
        final long day;

        Shot(File file, long day) {
            this.file = file;
            this.day = day;
        }
    }

    private static final class Entry {
        final long day;
        final Thing thing;
        final Event event;

        Entry(long day, Thing thing, Event event) {
            this.day = day;
            this.thing = thing;
            this.event = event;
        }
    }

    /** Alle Fotos der gezeigten Auswahl, zum Blättern in groß. */
    private final List<File> shown = new ArrayList<>();

    void draw(LinearLayout page) {
        a.life.head(page, "Album", T.t("Eure Fotos mit Ereignis und Geschichte, dazu Meilensteine und Fotos aus dem Tagebuch. Die Bilder bleiben auf diesem Handy und sind nicht in der normalen Sicherung enthalten."));
        page.addView(Ui.button(a, T.t("Fotos hinzufügen"), true, v -> a.photos(l -> add(l, "", ""))), Ui.full(a, 14));
        LinearLayout two = Ui.row(a);
        two.addView(Ui.button(a, T.t("Foto-Ideen"), false, v -> ideas()), Ui.share(a, 0));
        two.addView(Ui.button(a, T.t("Meilenstein"), false, v -> a.edit(Event.MILESTONE)), Ui.share(a, 8));
        page.addView(two, Ui.full(a, 8));
        List<Entry> list = entries();
        if (list.isEmpty()) {
            page.addView(Ui.text(a, T.t("Das erste Lächeln, der erste Brei, das erste Mal gedreht: Hier entsteht euer Album."), 15, Ui.DIM), Ui.full(a, 16));
        } else {
            page.addView(Ui.button(a, T.t("Fotobuch als PDF"), false, v -> book()), Ui.full(a, 8));
        }
        filter(page, list);
        if (only != null) list.removeIf(e -> !only.equals(name(e)));
        shown.clear();
        for (Entry e : list) if (Media.has(file(a, e))) shown.add(file(a, e));
        for (Entry e : list.subList(0, Math.min(most, list.size()))) picture(page, e);
        if (list.size() > most) page.addView(Ui.button(a, T.t("Mehr zeigen"), false, v -> {
            most += STEP;
            a.render();
        }), Ui.full(a, 10));
        page.addView(Ui.title(a, T.t("Fotos und Sprachnotizen sichern")));
        page.addView(Ui.text(a, T.t("Für ein neues Handy: zuerst die normale Sicherung einlesen, danach diese ZIP-Datei."), 14, Ui.DIM));
        if (Asks.limited(a)) page.addView(Ui.text(a, T.t("Wo du nicht die Rolle „Eltern“ hast, kommt nur mit, was zu deinen eigenen Einträgen gehört."), 14, Ui.DIM), Ui.full(a, 4));
        LinearLayout row = Ui.row(a);
        row.addView(Ui.button(a, T.t("Speichern"), false, v -> a.saveMedia()), Ui.share(a, 0));
        row.addView(Ui.button(a, T.t("Einlesen"), false, v -> a.openMedia()), Ui.share(a, 8));
        page.addView(row, Ui.full(a, 8));
    }

    /** Neueste zuerst. */
    private List<Entry> entries() {
        List<Entry> l = new ArrayList<>();
        for (Event e : a.store.seenEvents()) if (e.type == Event.MILESTONE || Media.has(Media.photo(a, a.store.id, e))) l.add(new Entry(Album.day(e.at, a.zone), null, e));
        for (Thing t : Life.of(a.store.things, Thing.MEMORY)) l.add(new Entry(t.at, t, null));
        l.sort((x, y) -> Long.compare(y.day, x.day));
        return l;
    }

    private static String name(Entry e) {
        return e.thing == null ? (e.event.type == Event.MILESTONE ? T.t("Erste Male") : T.t("Aus dem Tagebuch")) : e.thing.text.isEmpty() ? T.t("Ohne Ereignis") : T.t(e.thing.text);
    }

    private static File file(MainActivity a, Entry e) {
        return Media.photo(a, a.store.id, e.thing == null ? e.event : e.thing);
    }

    private static String title(Entry e) {
        if (e.thing != null) return T.t(e.thing.title);
        String t = e.event.detail();
        return e.event.type == Event.MILESTONE ? t : T.t(Event.NAMES[e.event.type]) + (t.isEmpty() ? "" : ": " + t);
    }

    private void filter(LinearLayout page, List<Entry> list) {
        Set<String> names = new LinkedHashSet<>();
        for (Entry e : list) names.add(name(e));
        if (only != null && !names.contains(only)) only = null;
        if (names.size() < 2) return;
        List<String> l = new ArrayList<>(names);
        Collections.sort(l);
        page.addView(Ui.button(a, only == null ? T.t("Alle Ereignisse zeigen ({0})", list.size()) : only, false, v -> {
            String[] all = new String[l.size() + 1];
            all[0] = T.t("Alle Ereignisse");
            for (int i = 0; i < l.size(); i++) all[i + 1] = l.get(i);
            new Popup(a).setTitle(T.t("Was soll zu sehen sein?")).setItems(all, (d, i) -> {
                only = i == 0 ? null : all[i];
                most = STEP;
                a.render();
            }).show();
        }), Ui.full(a, 8));
    }

    void picture(LinearLayout page, Event e) {
        picture(page, new Entry(Album.day(e.at, a.zone), null, e));
    }

    private void picture(LinearLayout page, Entry e) {
        LinearLayout box = Ui.column(a), text = Ui.column(a);
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        File f = file(a, e);
        boolean here = Media.has(f);
        if (here) box.addView(PhotoField.image(a, f, 220, () -> {
            List<File> all = new ArrayList<>(shown);
            PhotoField.show(a, all.isEmpty() ? java.util.Collections.singletonList(f) : all, Math.max(0, all.indexOf(f)));
        }));
        text.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 14));
        String name = title(e), when = LocalDate.ofEpochDay(e.day).format(MorePage.DATE);
        text.addView(Ui.text(a, name.isEmpty() ? name(e) : name, 17, Ui.TEXT));
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        if (a.store.hasBirthDay && birth.toEpochDay() <= e.day) when += ", " + MainActivity.ageSince(birth, LocalDate.ofEpochDay(e.day));
        if (e.thing != null && !name.isEmpty() && !e.thing.text.isEmpty()) when = name(e) + ", " + when;
        text.addView(Ui.text(a, when, 14, Ui.DIM), Ui.full(a, 2));
        if (e.thing != null && !e.thing.log.isEmpty()) text.addView(Ui.text(a, e.thing.log, 15, Ui.TEXT), Ui.full(a, 6));
        if (e.thing != null && !here) text.addView(Ui.text(a, T.t("Das Bild liegt auf einem anderen Handy."), 14, Ui.DIM), Ui.full(a, 4));
        if (e.thing == null && e.event.type == Event.MILESTONE)
            text.addView(Ui.button(a, T.t("Als Karte teilen"), false, v -> MilestoneCard.share(a, name, e.event.at, f)), Ui.full(a, 10));
        box.addView(text);
        box.setOnClickListener(v -> {
            if (e.thing == null) a.edit(e.event);
            else change(e.thing);
        });
        page.addView(box, Ui.full(a, 10));
    }

    // ---------------------------------------------------------------- Eintragen

    private void ideas() {
        Set<String> have = new LinkedHashSet<>();
        for (Thing t : Life.of(a.store.things, Thing.MEMORY)) have.add(t.title);
        String[] names = new String[Album.IDEAS.length];
        for (int i = 0; i < names.length; i++) names[i] = (have.contains(Album.IDEAS[i][0]) ? "✓ " : "") + T.t(Album.IDEAS[i][0]);
        new Popup(a).setTitle(T.t("Foto-Ideen")).setItems(names, (d, i) -> a.photos(l -> add(l, Album.IDEAS[i][0], Album.IDEAS[i][1]))).setNegativeButton(T.t("Schließen"), null).show();
    }

    /** Neue Bilder bekommen gemeinsam Ereignis und Text, jedes behält seinen Aufnahmetag. */
    private void add(List<Shot> shots, String title, String event) {
        long[] day = {-1};
        long first = Long.MAX_VALUE, last = 0;
        for (Shot s : shots) {
            first = Math.min(first, s.day);
            last = Math.max(last, s.day);
        }
        LinearLayout box = a.life.form(), strip = Ui.row(a);
        for (int i = 0; i < Math.min(3, shots.size()); i++) {
            File f = shots.get(i).file;
            ImageView v = PhotoField.image(a, f, 110, () -> PhotoField.show(a, f));
            LinearLayout.LayoutParams p = Ui.share(a, i == 0 ? 0 : 6);
            p.height = Ui.dp(a, 110);
            strip.addView(v, p);
        }
        box.addView(strip);
        String when = first == last ? date(first) : T.t("{0} bis {1}", date(first), date(last));
        Fields x = new Fields(box, title, event, "", T.t("Aufgenommen: {0}", when), shots.get(0).day, day, false);
        a.life.show(shots.size() == 1 ? T.t("Neues Foto") : T.t("{0} neue Fotos", shots.size()), box, () -> {
            List<Thing> made = new ArrayList<>();
            for (Shot s : shots) {
                Thing t = a.life.make(Thing.MEMORY, "");
                x.read(t);
                t.at = day[0] < 0 ? s.day : day[0];
                a.store.things.add(t);
                made.add(t);
            }
            // Beim Speichern bekommen die Einträge ihre Kennung, danach heißen die Bilder.
            a.store.save();
            boolean ok = true;
            for (int i = 0; i < made.size(); i++) ok &= Media.keep(shots.get(i).file, Media.photo(a, a.store.id, made.get(i)));
            if (!ok) a.toast(T.t("Das Foto konnte nicht gespeichert werden."));
            a.changed();
        }, null);
    }

    private void change(Thing t) {
        LinearLayout box = a.life.form();
        File f = Media.photo(a, a.store.id, t);
        if (Media.has(f)) box.addView(PhotoField.image(a, f, 180, () -> PhotoField.show(a, f)));
        long[] day = {t.at};
        Fields x = new Fields(box, t.title, t.text, t.log, date(t.at), t.at, day, t.state == 1);
        a.life.show(T.t("Foto"), box, () -> {
            x.read(t);
            t.at = day[0];
            Life.put(a.store, t);
            a.changed();
        }, () -> a.life.remove(t, t.title.isEmpty() ? T.t("Foto") : T.t(t.title)));
    }

    private static String date(long day) {
        return LocalDate.ofEpochDay(day).format(MorePage.DATE);
    }

    /** Die Angaben zu einem oder mehreren Bildern. */
    private final class Fields {
        private final EditText name, event, story;
        private final String oldName;
        private final int[] big = {0};

        /** day[0] ändert sich erst, wenn ein anderer Tag gewählt wird. */
        Fields(LinearLayout box, String title, String occasion, String text, String when, long start, long[] day, boolean large) {
            oldName = title;
            big[0] = large ? 1 : 0;
            name = a.field(T.t("Bildunterschrift (optional)"), T.t(title));
            event = a.field(T.t("Ereignis, zum Beispiel Geburtstag"), T.t(occasion));
            story = a.life.lines(T.t("Die Geschichte dazu (optional)"), text);
            box.addView(event, Ui.full(a, 8));
            // Eigene Ereignisse stehen beim nächsten Mal mit zur Auswahl.
            Set<String> offer = new LinkedHashSet<>();
            for (Thing t : Life.of(a.store.things, Thing.MEMORY)) if (!t.text.isEmpty()) offer.add(t.text);
            Collections.addAll(offer, Album.EVENTS);
            String[] names = new String[offer.size()];
            int n = 0;
            for (String s : offer) names[n++] = T.t(s);
            box.addView(Ui.button(a, T.t("Ereignis auswählen"), false, v -> new Popup(a).setTitle(T.t("Ereignis")).setItems(names, (d, i) -> event.setText(names[i])).show()), Ui.full(a, 6));
            box.addView(name, Ui.full(a, 8));
            box.addView(Speech.field(a, story, false), Ui.full(a, 8));
            TextView date = Ui.button(a, when, false, null);
            date.setOnClickListener(v -> a.pickDay(start, System.currentTimeMillis(), d -> {
                day[0] = d;
                date.setText(AlbumPage.date(d));
            }, null));
            box.addView(date, Ui.full(a, 8));
            box.addView(Ui.choice(a, new String[] {T.t("Normal im Buch"), T.t("Ganze Seite")}, big[0], i -> big[0] = i), Ui.full(a, 8));
        }

        void read(Thing t) {
            String s = LifePage.get(name), o = LifePage.get(event);
            // Unveränderte Vorschläge bleiben übersetzbar.
            t.title = s.equals(T.t(oldName)) ? oldName : s;
            t.text = o;
            for (String e : Album.EVENTS) if (T.t(e).equals(o)) t.text = e;
            t.log = LifePage.get(story);
            t.state = big[0];
        }
    }

    // ---------------------------------------------------------------- Fotobuch

    private void book() {
        LinearLayout box = a.life.form();
        String who = a.store.name;
        EditText name = a.field(T.t("Titel"), title != null ? title : who.isEmpty() ? T.t("Unser Fotobuch") : T.t("Das Buch von {0}", who)),
                words = a.life.lines(T.t("Widmung auf der ersten Seite (optional)"), wish);
        box.addView(name);
        box.addView(Speech.field(a, words, false), Ui.full(a, 8));
        label(box, T.t("Format"));
        box.addView(Ui.choice(a, new String[] {T.t("A4"), T.t("Quadrat"), T.t("Faltheft")}, format, i -> format = i), Ui.full(a, 6));
        box.addView(Ui.text(a, T.t("Das Faltheft liegt auf A4-Bögen: beidseitig drucken, über die kurze Kante wenden, falten und in der Mitte heften."), 13, Ui.DIM), Ui.full(a, 4));
        label(box, T.t("Bilder je Seite"));
        box.addView(Ui.choice(a, new String[] {"1", "2", "3", "4"}, per, i -> per = i), Ui.full(a, 6));
        label(box, T.t("Kapitel"));
        box.addView(Ui.choice(a, new String[] {T.t("Nach Ereignis"), T.t("Nach Monat")}, order, i -> order = i), Ui.full(a, 6));
        label(box, T.t("Zeitraum"));
        box.addView(Ui.choice(a, new String[] {T.t("Alles"), T.t("1. Lebensjahr"), T.t("12 Monate")}, span, i -> span = i), Ui.full(a, 6));
        label(box, T.t("Fotos aus dem Tagebuch"));
        box.addView(Ui.choice(a, new String[] {T.t("Mit hinein"), T.t("Weglassen")}, diary ? 0 : 1, i -> diary = i == 0), Ui.full(a, 6));
        label(box, T.t("Erste Male, Größe und Gewicht, Sprüche"));
        box.addView(Ui.choice(a, new String[] {T.t("Mit hinein"), T.t("Weglassen")}, lists ? 0 : 1, i -> lists = i == 0), Ui.full(a, 6));
        label(box, T.t("Seite für Grüße von Hand"));
        box.addView(Ui.choice(a, new String[] {T.t("Mit hinein"), T.t("Weglassen")}, greetings ? 0 : 1, i -> greetings = i == 0), Ui.full(a, 6));
        AlertDialog d = a.life.show(T.t("Fotobuch als PDF"), box, () -> {
            title = LifePage.get(name);
            wish = LifePage.get(words);
            make();
        }, null);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setText(T.t("Erstellen"));
    }

    private void label(LinearLayout box, String s) {
        box.addView(Ui.text(a, s, 14, Ui.DIM), Ui.full(a, 14));
    }

    private AlbumBook plan() {
        AlbumBook b = new AlbumBook(a.getApplicationContext());
        b.format = format;
        b.per = per + 1;
        b.wish = wish;
        b.title = title.isEmpty() ? T.t("Unser Fotobuch") : title;
        b.greetings = greetings;
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay), today = LocalDate.now(a.zone);
        if (a.store.hasBirthDay) b.birth = birth;
        long from = span == 0 ? Long.MIN_VALUE : span == 1 && a.store.hasBirthDay ? birth.toEpochDay() : today.minusYears(1).toEpochDay(),
                to = span == 1 && a.store.hasBirthDay ? birth.plusYears(1).toEpochDay() : Long.MAX_VALUE;
        List<Album.Pic> pics = new ArrayList<>();
        List<String[]> first = new ArrayList<>(), size = new ArrayList<>(), said = new ArrayList<>();
        List<Entry> all = entries();
        Collections.reverse(all);
        for (Entry e : all) {
            if (e.day < from || e.day > to) continue;
            File f = file(a, e);
            boolean stone = e.thing == null && e.event.type == Event.MILESTONE;
            if (stone) first.add(new String[] {title(e), when(e.day)});
            if (Media.has(f) && (diary || e.thing != null || stone)) pics.add(new Album.Pic(e.day, title(e), name(e), e.thing == null ? "" : e.thing.log, f.getPath(), e.thing != null && e.thing.state == 1));
        }
        b.chapters = Album.chapters(pics, order == 0 ? p -> p.event : p -> LocalDate.ofEpochDay(p.day).format(T.date("LLLL yyyy")));
        Album.Pic best = null;
        for (Album.Pic p : pics) if (best == null || p.big && !best.big) best = p;
        b.cover = best == null ? null : best.path;
        if (!pics.isEmpty()) {
            long start = pics.get(0).day, end = pics.get(pics.size() - 1).day;
            b.below = start == end ? date(start) : T.t("{0} bis {1}", date(start), date(end));
        }
        if (lists) {
            for (Event e : a.store.seenEvents()) {
                long day = Album.day(e.at, a.zone);
                if (day >= from && day <= to && (e.type == Event.WEIGHT || e.type == Event.HEIGHT)) size.add(new String[] {T.t(Event.NAMES[e.type]) + ": " + Event.number(e.value) + " " + Event.UNITS[e.type], when(day)});
            }
            List<Thing> words = Life.of(a.store.things, Thing.WORD);
            words.addAll(Life.of(a.store.things, Thing.QUOTE));
            words.sort((x, y) -> Long.compare(x.at, y.at));
            for (Thing t : words) {
                long day = Album.day(t.at, a.zone);
                if (day >= from && day <= to) said.add(new String[] {t.kind.equals(Thing.QUOTE) ? "„" + t.title + "“" : t.title, (t.text.isEmpty() ? "" : t.text + ", ") + when(day)});
            }
            if (!first.isEmpty()) b.words.add(new AlbumBook.Words(T.t("Erste Male"), first));
            if (!size.isEmpty()) b.words.add(new AlbumBook.Words(T.t("So bist du gewachsen"), size));
            if (!said.isEmpty()) b.words.add(new AlbumBook.Words(T.t("Das hast du gesagt"), said));
        }
        return b;
    }

    private String when(long day) {
        LocalDate birth = LocalDate.ofEpochDay(a.store.settings.birthDay);
        return date(day) + (a.store.hasBirthDay && birth.toEpochDay() <= day ? ", " + MainActivity.ageSince(birth, LocalDate.ofEpochDay(day)) : "");
    }

    private void make() {
        AlbumBook b = plan();
        if (b.chapters.isEmpty() && b.words.isEmpty()) {
            a.toast(T.t("In diesem Zeitraum gibt es noch nichts für das Buch."));
            return;
        }
        File f = Media.shared(a, "Fotobuch.pdf");
        AtomicBoolean stop = new AtomicBoolean();
        AlertDialog wait = new Popup(a).setTitle(T.t("Fotobuch als PDF")).setMessage(T.t("Das Buch entsteht: {0} Prozent", 0)).setCancelable(false).setNegativeButton(T.t("Abbrechen"), (d, w) -> stop.set(true)).show();
        new Thread(() -> {
            boolean done = false, failed = false;
            try {
                done = b.write(f, n -> {
                    a.runOnUiThread(() -> {
                        if (!a.isDestroyed() && wait.isShowing()) wait.setMessage(T.t("Das Buch entsteht: {0} Prozent", n));
                    });
                    return !stop.get() && !a.isDestroyed();
                });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                failed = true;
            }
            if (!done) f.delete();
            boolean ok = done, bad = failed;
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                wait.dismiss();
                if (bad) a.toast(T.t("Das Buch ließ sich nicht speichern. Vielleicht ist der Speicher voll."));
                if (ok) ready(f, b.count());
            });
        }).start();
    }

    private void ready(File f, int pages) {
        new Popup(a).setTitle(T.t("Euer Fotobuch ist fertig")).setMessage(T.t("{0} Seiten, {1} MB", pages, Math.max(1, f.length() / 1000000)))
                .setPositiveButton(T.t("Speichern"), (d, w) -> a.saveBook()).setNegativeButton(T.t("Teilen"), (d, w) -> Files.share(a, f, T.t("Fotobuch als PDF"))).setNeutralButton(T.t("Schließen"), null).show();
    }
}
