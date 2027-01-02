package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Liest Termine aus einer Kalenderdatei. Alles bleibt auf diesem Gerät, und vor dem Speichern wählen Eltern aus, was übernommen wird. */
final class IcsForm {
    private static final int LARGEST = 5_000_000, FIRST = 30;
    private static final int[] LEADS = {-1, 120, 1440};
    private final MainActivity a;
    private final DatesPage dates;

    IcsForm(MainActivity a, DatesPage dates) {
        this.a = a;
        this.dates = dates;
    }

    /** Nur für Eltern, die hier auch eintragen dürfen. */
    boolean here() {
        return dates.may() && dates.store(dates.home()).role == Role.PARENT && !Sync.child(a);
    }

    void button(LinearLayout page) {
        if (here()) page.addView(Ui.button(a, "📥  " + T.t("Kalenderdatei einlesen (.ics)"), false, v -> ParentLock.guard(a, ParentLock.DATA, () -> a.pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), MainActivity.OPEN_DATES))), Ui.full(a, 8));
    }

    void open(Uri uri) throws IOException {
        if (!here()) return;
        List<Ics.Found> found = read(a, uri);
        if (found == null) return;
        int waste = 0;
        for (Ics.Found f : found) if (Bins.waste(f.title)) waste++;
        if (waste * 2 <= found.size() || !a.bins.takes()) {
            show(found);
            return;
        }
        new Popup(a).setMessage(T.t("Das sieht nach einem Abfallkalender aus. Im Müllkalender erinnert dich die App am Abend vorher, und es kommt keine Nachfrage danach."))
                .setPositiveButton(T.t("In den Müllkalender"), (d, w) -> a.bins.take(found)).setNegativeButton(T.t("Als Termine"), (d, w) -> show(found)).show();
    }

    /** null = keine Kalenderdatei, das steht dann schon auf dem Bildschirm. */
    static List<Ics.Found> read(MainActivity a, Uri uri) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (InputStream in = a.getContentResolver().openInputStream(uri)) {
            byte[] b = new byte[8192];
            for (int n; in != null && (n = in.read(b)) > 0; ) {
                all.write(b, 0, n);
                if (all.size() > LARGEST) throw new IOException("zu groß");
            }
        }
        String text = new String(all.toByteArray(), "UTF-8");
        // Ältere Kalender schreiben Umlaute noch anders.
        if (text.indexOf('\uFFFD') >= 0) text = new String(all.toByteArray(), "ISO-8859-1");
        if (!Ics.is(text)) {
            a.toast(T.t("Das ist keine Kalenderdatei. Sie endet meist auf .ics."));
            return null;
        }
        return Ics.read(text, LocalDate.now(a.zone), a.zone);
    }

    private static String key(Appointment t) {
        return t.title + "|" + t.at + "|" + t.repeat;
    }

    private void show(List<Ics.Found> found) {
        int home = dates.home();
        // Was schon da ist, kommt nicht doppelt.
        Set<String> known = new HashSet<>();
        for (Thing t : dates.store(home).things) if (t.kind.equals(Thing.DATE)) known.add(key(Dates.plain(t)));
        for (int id : Homes.kids(a, home)) for (Appointment t : dates.store(id).appointments) known.add(key(t));
        int before = found.size();
        for (Ics.Found f : found) f.dates.removeIf(t -> known.contains(key(t)));
        found.removeIf(f -> f.dates.isEmpty());
        if (found.isEmpty()) {
            new Popup(a).setMessage(before > 0 ? T.t("Alle Termine aus dieser Datei sind schon eingetragen.") : T.t("In dieser Datei stehen keine kommenden Termine.")).setPositiveButton(T.t("Gut"), null).show();
            return;
        }
        Set<Ics.Found> on = new LinkedHashSet<>(found);
        Set<String> chosen = new LinkedHashSet<>();
        int[] lead = {0};
        boolean[] all = {found.size() <= FIRST};
        LinearLayout box = a.life.form(), people = Ui.column(a), list = Ui.column(a);
        box.addView(Ui.text(a, T.t("Gelesen wird nur auf diesem Gerät. Vergangenes fehlt hier. Tippe an, was nicht übernommen werden soll."), 14, Ui.DIM));
        box.addView(list);
        Runnable[] show = new Runnable[2];
        show[0] = () -> {
            list.removeAllViews();
            list.addView(Ui.button(a, on.isEmpty() ? T.t("Alle auswählen") : T.t("Alle abwählen"), false, v -> {
                if (on.isEmpty()) on.addAll(found);
                else on.clear();
                show[0].run();
            }), Ui.full(a, 8));
            for (Ics.Found f : all[0] ? found : found.subList(0, FIRST)) row(list, f, on, show[0]);
            if (!all[0]) list.addView(Ui.button(a, T.t("Weitere anzeigen ({0})", found.size() - FIRST), false, v -> {
                all[0] = true;
                show[0].run();
            }), Ui.full(a, 8));
        };
        show[0].run();
        show[1] = () -> {
            people.removeAllViews();
            dates.chips(people, new ArrayList<>(dates.names(home)), chosen, n -> {
                if (n.isEmpty()) chosen.clear();
                else if (!chosen.remove(n)) chosen.add(n);
                show[1].run();
            });
        };
        show[1].run();
        box.addView(Ui.text(a, T.t("Für wen?"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(people);
        box.addView(Ui.text(a, T.t("Erinnern"), 14, Ui.DIM), Ui.full(a, 14));
        box.addView(Ui.choice(a, new String[] {T.t("Nein"), T.t("2 Std vorher"), T.t("1 Tag vorher")}, 0, i -> lead[0] = i), Ui.full(a, 6));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog d = new Popup(a).setTitle(T.t("Termine aus der Datei")).setView(s).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Übernehmen"), null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (on.isEmpty()) {
                a.toast(T.t("Wähle mindestens einen Termin aus."));
                return;
            }
            d.dismiss();
            List<Thing> l = new ArrayList<>();
            for (Ics.Found f : on) for (Appointment x : f.dates) {
                Thing t = a.life.make(Thing.DATE, f.title);
                t.at = x.at;
                Dates.details(t, lead[0] == 0 ? Collections.emptyList() : Collections.singleton(LEADS[lead[0]]), false, f.note);
                Dates.timing(t, x);
                l.add(t);
            }
            dates.take(home, l, chosen);
            if (lead[0] > 0) a.askNotifications();
        });
    }

    private void row(LinearLayout list, Ics.Found f, Set<Ics.Found> on, Runnable then) {
        Appointment first = f.dates.get(0);
        long now = System.currentTimeMillis();
        String when = dates.when(first, Dates.coming(first, now, a.zone));
        if (first.repeat > 0) when += ", " + T.t(Alarm.REPEATS[first.repeat]);
        if (f.dates.size() > 1) when += "\n" + T.t("{0} Termine", f.dates.size()) + (f.partly ? ", " + T.t("weitere bitte später neu einlesen") : "");
        LinearLayout row = Ui.row(a), text = Ui.column(a);
        boolean set = on.contains(f);
        row.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        row.setBackground(Ui.box(a, set ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
        text.addView(Ui.text(a, f.title, 16, Ui.TEXT));
        text.addView(Ui.text(a, when, 13, Ui.DIM));
        row.addView(text, Ui.share(a, 0));
        TextView mark = Ui.text(a, set ? "✓" : "○", 20, set ? Ui.ACCENT : Ui.DIM);
        mark.setPaddingRelative(Ui.dp(a, 10), 0, 0, 0);
        row.addView(mark);
        row.setContentDescription(f.title + ", " + when + ", " + (set ? T.t("An") : T.t("Aus")));
        for (View v : new View[] {text, mark}) v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        row.setOnClickListener(v -> {
            if (!on.remove(f)) on.add(f);
            then.run();
        });
        list.addView(row, Ui.full(a, 6));
    }
}
