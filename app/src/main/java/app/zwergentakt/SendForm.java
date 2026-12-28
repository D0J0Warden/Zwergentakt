package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Schickt einen Termin oder eine Nachricht der Pinnwand an eine andere Familie auf diesem Handy. Dort steht es an der Pinnwand. */
final class SendForm {
    /** Beschreibt das Symbol, der Guide sucht danach. */
    static final String NAME = "An andere Familie senden";

    private SendForm() {}

    static ImageView icon(MainActivity a, Runnable action) {
        return Ui.icon(a, R.drawable.ic_send, NAME, action);
    }

    static LinearLayout.LayoutParams size(MainActivity a) {
        return new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
    }

    /** Ein Handy mit der Rolle „Kind“ verschickt nichts. */
    static boolean here(Store s) {
        return s.role != Role.CHILD;
    }

    /**
     * @param title wie im Kalender, damit ihn die andere Familie übernehmen kann
     * @param label so steht er in der Nachricht
     * @param note geht nur mit, wenn man es anhakt
     */
    static void date(MainActivity a, String title, String label, String child, long at, String note) {
        String text = "📅 " + label + "\n" + a.more.when(at) + (child.isEmpty() ? "" : "\n" + child);
        CheckBox with = new CheckBox(a);
        with.setText(T.t("Notiz mitschicken"));
        with.setTextColor(Ui.TEXT);
        Supplier<String> all = () -> text + (with.isChecked() ? "\n" + note : "");
        show(a, T.t("Termin senden"), text, note.isEmpty() ? null : with, -1, f -> a.team.receive(f, Team.invite(all.get(), at, title, Instant.ofEpochMilli(at).atZone(a.zone).toLocalDate().toEpochDay())), all);
    }

    static void pin(MainActivity a, Thing t, int from) {
        show(a, T.t("Nachricht senden"), (Team.voice(t) ? "🎙️ " : "") + t.title, null, from, f -> a.team.receive(f, Team.forward(t)), Team.voice(t) ? null : () -> t.title);
    }

    /** Oben, was verschickt wird, darunter je Familie ein Knopf. Ein Tipp genügt. */
    private static void show(MainActivity a, String title, String text, CheckBox extra, int from, IntConsumer send, Supplier<String> message) {
        List<Integer> to = new ArrayList<>();
        for (int f : Homes.ids(a)) if (f != from && a.team.store(f).can(Thing.PIN)) to.add(f);
        LinearLayout box = a.life.form();
        TextView what = Ui.text(a, text, 16, Ui.TEXT);
        what.setMaxLines(8);
        what.setEllipsize(android.text.TextUtils.TruncateAt.END);
        what.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        what.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.addView(what);
        if (extra != null) box.addView(extra, Ui.full(a, 8));
        AlertDialog[] d = new AlertDialog[1];
        if (!to.isEmpty()) box.addView(Ui.text(a, T.t("Es steht dann dort an der Familienpinnwand."), 14, Ui.DIM), Ui.full(a, 10));
        for (int f : to) box.addView(Ui.button(a, "👨‍👩‍👧  " + Homes.name(a, f), true, v -> {
            d[0].dismiss();
            a.team.rules(() -> send.accept(f));
        }), Ui.full(a, 8));
        if (to.isEmpty()) box.addView(Ui.text(a, T.t("Auf diesem Handy gibt es keine andere Familie, in die du schreiben darfst."), 14, Ui.DIM), Ui.full(a, 10));
        if (message != null) box.addView(Ui.button(a, "💬  " + T.t("Mit einer anderen App senden"), false, v -> {
            d[0].dismiss();
            a.share(message.get(), title);
        }), Ui.full(a, 8));
        ScrollView s = new ScrollView(a);
        s.addView(box);
        d[0] = new AlertDialog.Builder(a).setTitle(title).setView(s).setNegativeButton(T.t("Abbrechen"), null).show();
    }

    // ---------------------------------------------------------------- Bei der anderen Familie

    /** Unter einer Nachricht mit Termin: ein Knopf, der ihn in den Kalender eines Kindes übernimmt. */
    static void offer(MainActivity a, LinearLayout text, Thing pin, int home) {
        long at = Team.date(pin);
        if (at <= System.currentTimeMillis()) return;
        List<Integer> open = new ArrayList<>();
        boolean known = false;
        for (int k : Homes.kids(a, home)) {
            Store s = kid(a, k);
            boolean has = false;
            for (Appointment x : s.appointments) has |= x.at == at && x.title.equals(Team.dateTitle(pin));
            for (Thing x : Life.of(s.things, Thing.EVENING)) has |= x.at == at && x.title.equals(Team.dateTitle(pin));
            known |= has;
            if (!has && s.can(Rights.DATES)) open.add(k);
        }
        if (known) text.addView(Ui.text(a, "✓ " + T.t("Steht im Kalender"), 14, Ui.ACCENT), Ui.full(a, 6));
        else if (!open.isEmpty()) text.addView(Ui.button(a, "📅  " + T.t("In Termine übernehmen"), false, v -> {
            if (open.size() == 1) {
                take(a, open.get(0), pin);
                return;
            }
            String[] names = new String[open.size()];
            for (int i = 0; i < names.length; i++) names[i] = Children.name(a, open.get(i));
            new AlertDialog.Builder(a).setTitle(T.t("Für wen?")).setItems(names, (d, i) -> take(a, open.get(i), pin)).show();
        }), Ui.full(a, 8));
    }

    private static Store kid(MainActivity a, int id) {
        return a.store.id == id ? a.store : new Store(a, id);
    }

    private static void take(MainActivity a, int kid, Thing pin) {
        Store s = kid(a, kid);
        Appointment t = new Appointment();
        t.title = Team.dateTitle(pin);
        t.at = Team.date(pin);
        Alarm.leads(t, java.util.Collections.singleton(120));
        s.appointments.add(t);
        a.changed(s);
        a.toast(T.t("Termin für {0} eingetragen", Children.name(a, kid)));
        a.askNotifications();
    }
}
