package app.zwergentakt;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Hobbys mit gemeinsamem Kalender, Terminen und einer Packliste je Hobby. */
final class HobbyPage {
    private static final String[] IDEAS = {"Schwimmen", "Turnen", "Musik", "Fußball", "Tanzen"};
    private final MainActivity a;
    /** Der erste Tag des gezeigten Monats und der angetippte Tag, null = dieser Monat und heute. */
    private LocalDate month, chosen;

    HobbyPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        a.life.head(page, "Hobbys", T.t("Termine aller Hobbys im Kalender und je Hobby eine Liste, was gebraucht wird."));
        List<Thing> list = Life.of(a.store.things, Thing.HOBBY);
        if (!list.isEmpty()) calendar(page);
        for (Thing t : list) hobby(page, t);
        List<String> ideas = new ArrayList<>(java.util.Arrays.asList(IDEAS));
        for (Thing t : list) ideas.removeIf(s -> T.t(s).equals(t.title));
        a.life.suggest(page, ideas.toArray(new String[0]), list, s -> {
            Thing t = a.life.make(Thing.HOBBY, "");
            t.title = T.t(s);
            edit(t, true);
        }, () -> edit(a.life.make(Thing.HOBBY, ""), true));
    }

    // ---------------------------------------------------------------- Kalender

    private void calendar(LinearLayout page) {
        LocalDate today = LocalDate.now(a.zone);
        if (month == null) month = today.withDayOfMonth(1);
        if (chosen == null) chosen = today;
        LocalDate first = month.with(DayOfWeek.MONDAY).isAfter(month) ? month.minusWeeks(1).with(DayOfWeek.MONDAY) : month.with(DayOfWeek.MONDAY);
        int weeks = (int) (month.plusMonths(1).toEpochDay() - 1 - first.toEpochDay()) / 7 + 1;
        Map<LocalDate, List<Hobby.Date>> days = new HashMap<>();
        for (Hobby.Date d : Hobby.between(a.store.things, a.store.appointments, first.toEpochDay(), first.toEpochDay() + weeks * 7L - 1, a.zone))
            days.computeIfAbsent(LocalDate.ofEpochDay(Hobby.day(d.at, a.zone)), k -> new ArrayList<>()).add(d);

        a.flip = Slide.flip(() -> turn(-1), () -> turn(1));
        LinearLayout box = Ui.column(a), top = Ui.row(a);
        box.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 10));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        LinearLayout.LayoutParams arrow = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
        top.addView(Ui.icon(a, R.drawable.ic_back, "Voriger Monat", () -> turn(-1)), arrow);
        TextView name = Ui.text(a, month.format(T.date("LLLL yyyy")), 17, Ui.TEXT);
        name.setGravity(Gravity.CENTER);
        top.addView(name, Ui.share(a, 0));
        top.addView(Ui.icon(a, R.drawable.ic_next, "Nächster Monat", () -> turn(1)), arrow);
        box.addView(top);
        LinearLayout names = Ui.row(a);
        for (DayOfWeek d : DayOfWeek.values()) names.addView(cell(d.getDisplayName(TextStyle.SHORT_STANDALONE, T.locale()), 13, Ui.DIM), Ui.share(a, 0));
        box.addView(names);
        for (int w = 0; w < weeks; w++) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < 7; i++) {
                LocalDate d = first.plusDays(w * 7L + i);
                boolean any = false;
                for (Hobby.Date x : days.getOrDefault(d, new ArrayList<>())) any |= x.date.cancelled == 0;
                boolean on = d.equals(chosen);
                TextView c = cell(d.getDayOfMonth() + "", 16, on ? Ui.ON_ACCENT : d.getMonth() == month.getMonth() ? Ui.TEXT : Ui.DIM);
                c.setHeight(Ui.dp(a, 44));
                c.setBackground(Ui.box(a, on ? Ui.ACCENT : any ? Ui.TODO : Ui.SURFACE, 12));
                if (d.equals(today)) c.setPaintFlags(c.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                c.setContentDescription(d.format(T.date("EEEE, d. MMMM")) + (any ? ", " + T.t("mit Termin") : ""));
                c.setSelected(on);
                c.setOnClickListener(v -> {
                    chosen = d;
                    month = d.withDayOfMonth(1);
                    a.render();
                });
                LinearLayout.LayoutParams p = Ui.share(a, 1);
                p.setMarginEnd(Ui.dp(a, 1));
                p.topMargin = Ui.dp(a, 2);
                row.addView(c, p);
            }
            box.addView(row);
        }
        page.addView(box, Ui.full(a, 12));

        page.addView(Ui.title(a, chosen.format(T.date("EEEE, d. MMMM"))));
        List<Hobby.Date> here = days.getOrDefault(chosen, new ArrayList<>());
        for (Hobby.Date d : here) page.addView(a.more.appointmentRow(d.date, true, d.at), Ui.full(a, 6));
        if (here.isEmpty()) a.life.hint(page, T.t("An diesem Tag ist nichts geplant."));
        if (!chosen.isBefore(today)) page.addView(Ui.button(a, T.t("Termin an diesem Tag"), false, v -> pick()), Ui.full(a, 8));
    }

    private TextView cell(String s, float size, int color) {
        TextView v = Ui.text(a, s, size, color);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private void turn(int by) {
        month = month.plusMonths(by);
        LocalDate today = LocalDate.now(a.zone);
        chosen = today.withDayOfMonth(1).equals(month) ? today : month;
        a.render();
    }

    /** Zu welchem Hobby gehört der neue Termin? Bei nur einem steht das fest. */
    private void pick() {
        List<Thing> list = Life.of(a.store.things, Thing.HOBBY);
        if (list.size() == 1) {
            a.more.editAppointment(list.get(0).title, null, chosen);
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).title;
        new Popup(a).setTitle(T.t("Welches Hobby?")).setItems(names, (d, i) -> a.more.editAppointment(names[i], null, chosen)).show();
    }

    // ---------------------------------------------------------------- Ein Hobby

    private void hobby(LinearLayout page, Thing t) {
        long now = System.currentTimeMillis(), next = Hobby.next(t, a.store.appointments, now, a.zone);
        // Ohne Termin gelten die Haken für heute.
        long day = Hobby.day(next == 0 ? now : next, a.zone);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.title(a, t.title), Ui.share(a, 0));
        head.addView(Ui.icon(a, R.drawable.ic_more, T.t("{0} ändern", t.title), () -> edit(t, false)), new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(head, Ui.full(a, 8));
        if (!t.text.isEmpty()) page.addView(Ui.text(a, t.text, 14, Ui.DIM));
        a.life.line(page, next == 0 ? T.t("Kein Termin geplant") : T.t("Nächstes Mal: {0}", a.more.when(next)), T.t("Tippe, um einen Termin einzutragen."), "+", () -> a.more.editAppointment(t.title, null, null));
        List<String> missing = Hobby.missing(t, day);
        for (String s : Hobby.needs(t)) a.life.tick(page, s, "", !missing.contains(s), () -> {
            Hobby.pack(t, s, day);
            Life.put(a.store, t);
            a.changed();
        }, null);
        page.addView(Ui.button(a, missing.isEmpty() && Hobby.needs(t).isEmpty() ? T.t("Was wird gebraucht?") : T.t("Liste ändern"), false, v -> edit(t, false)), Ui.full(a, 8));
    }

    private void edit(Thing t, boolean fresh) {
        LinearLayout box = a.life.form();
        EditText name = a.field(T.t("Name, zum Beispiel Turnen"), t.title), note = a.field(T.t("Ort, Telefon oder Notiz (optional)"), t.text),
                needs = a.life.lines(T.t("Sportschuhe\nTrinkflasche\nHandtuch"), String.join("\n", Hobby.needs(t)));
        box.addView(name);
        box.addView(note, Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Was gebraucht wird, je Zeile eine Sache"), 14, Ui.DIM), Ui.full(a, 12));
        box.addView(Speech.field(a, needs, true));
        AlertDialog d = a.life.show(T.t("Hobby"), box, () -> {}, fresh ? null : () -> remove(t));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = Hobby.name(LifePage.get(name));
            Thing same = Hobby.of(a.store.things, s);
            if (s.isEmpty() || same != null && !s.equals(t.title) || same != null && fresh) {
                a.toast(s.isEmpty() ? T.t("Bitte gib dem Hobby einen Namen.") : T.t("Dieses Hobby gibt es schon."));
                return;
            }
            Hobby.rename(a.store, t, s);
            t.text = LifePage.get(note);
            Hobby.needs(t, Life.lines(LifePage.get(needs)));
            Life.put(a.store, t);
            d.dismiss();
            a.changed();
        });
    }

    private void remove(Thing t) {
        new Popup(a).setTitle(T.t("{0} löschen?", t.title)).setMessage(T.t("Die Termine dieses Hobbys werden mit gelöscht."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Löschen"), (d, w) -> {
                    a.store.appointments.removeIf(x -> x.title.equals(t.title));
                    a.store.things.removeIf(x -> x.id.equals(t.id));
                    a.changed();
                }).show();
    }

    // ---------------------------------------------------------------- Heute

    /** Hobbys heute und morgen mit dem, was noch einzupacken ist, null = nichts. */
    String soon() {
        long now = System.currentTimeMillis(), today = LocalDate.now(a.zone).toEpochDay();
        Set<String> out = new LinkedHashSet<>();
        for (Hobby.Date d : Hobby.between(a.store.things, a.store.appointments, today, today + 1, a.zone)) {
            if (d.at <= now || d.date.cancelled != 0) continue;
            long day = Hobby.day(d.at, a.zone);
            List<String> missing = Hobby.missing(Hobby.of(a.store.things, d.date.title), day);
            out.add((day == today ? T.t("Heute um {0} Uhr: {1}", Ui.clock(d.at), d.date.title) : T.t("Morgen um {0} Uhr: {1}", Ui.clock(d.at), d.date.title)) + (missing.isEmpty() ? "" : "\n" + T.t("Einpacken: {0}", String.join(", ", missing))));
        }
        return out.isEmpty() ? null : String.join("\n", out);
    }
}
