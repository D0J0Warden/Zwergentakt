package app.zwergentakt;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Benachrichtigungen über Neues von anderen aus der Familie. Jede Person stellt für ihr Handy selbst ein, worüber. */
final class Notes {
    static final String PIN = Thing.PIN, POLL = Thing.POLL, SHOP = Thing.SHOP, CARE = Thing.CARE, SYNC = "sync", ASK = Thing.ASK;
    static final String[] KINDS = {PIN, POLL, SHOP, CARE, SYNC, ASK};
    static final String[] NAMES = {"Neue Nachrichten an der Pinnwand", "Neue Abstimmungen", "Neues auf Einkaufslisten", "Übergaben an Betreuer", "Wenn der Abgleich nicht klappt", "Anfragen an die Eltern"};
    private static final String[] TITLES = {"Neu an der Pinnwand", "Neue Abstimmung", "Neu auf der Einkaufsliste", "Betreuung", "Der Abgleich mit der Familie steht", "Anfrage an die Eltern"};
    private static final int[] PAGES = {MainActivity.BOARD, MainActivity.POLLS, MainActivity.SHOP, MainActivity.CARE, MainActivity.FAMILIES, 0};
    /** Weit weg von den Nummern der anderen Benachrichtigungen, sonst ersetzt eine die andere. */
    private static final int ID = 100_000, LINES = 6;

    private Notes() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("notes", Context.MODE_PRIVATE);
    }

    static boolean on(Context c, String kind) {
        return prefs(c).getBoolean("on_" + kind, true);
    }

    static void on(Context c, String kind, boolean on) {
        prefs(c).edit().putBoolean("on_" + kind, on).apply();
    }

    static String state(Context c) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < KINDS.length; i++) if (on(c, KINDS[i])) l.add(T.t(NAMES[i]));
        return l.isEmpty() ? T.t("Ausgeschaltet") : l.size() == KINDS.length ? T.t("Pinnwand, Abstimmungen, Einkaufslisten, Übergaben, Abgleich und Anfragen") : String.join(", ", l);
    }

    /** Auswahl für dieses Handy. */
    static void choose(MainActivity a) {
        String[] names = new String[NAMES.length];
        boolean[] on = new boolean[NAMES.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = T.t(NAMES[i]);
            on[i] = on(a, KINDS[i]);
        }
        new Popup(a).setTitle(T.t("Worüber möchtest du benachrichtigt werden?")).setMultiChoiceItems(names, on, (d, i, now) -> on[i] = now)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), (d, w) -> {
                    boolean any = false;
                    for (int i = 0; i < on.length; i++) {
                        on(a, KINDS[i], on[i]);
                        any |= on[i];
                    }
                    a.render();
                    if (any) a.askNotifications();
                }).show();
    }

    static void show(Context c, int home, Map<String, List<String>> news) {
        for (Map.Entry<String, List<String>> n : news.entrySet()) show(c, n.getKey(), home, n.getValue());
    }

    /** Fasst alles zusammen, was seit dem letzten Öffnen der App kam. false, wenn nichts gezeigt wurde. */
    static boolean show(Context c, String kind, int home, List<String> lines) {
        // Wer die App gerade offen hat, sieht es dort. Im Arbeitsmodus bleibt das Handy still, auf „Heute“ steht es trotzdem.
        if (lines.isEmpty() || !on(c, kind) || MainActivity.visible || WorkMode.quiet(c) > 0) return false;
        int i = Arrays.asList(KINDS).indexOf(kind);
        String key = "open_" + kind + "_" + home, old = prefs(c).getString(key, "");
        List<String> all = new ArrayList<>();
        if (!old.isEmpty()) all.addAll(Arrays.asList(old.split("\n")));
        for (String s : lines) all.add(s.replace('\n', ' '));
        prefs(c).edit().putString(key, String.join("\n", all)).apply();
        List<String> shown = all.subList(Math.max(0, all.size() - LINES), all.size());
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        String channel = "family_" + kind;
        nm.createNotificationChannel(new NotificationChannel(channel, T.t(NAMES[i]), NotificationManager.IMPORTANCE_DEFAULT));
        int id = ID + 10 * (home - Homes.BASE) + i;
        String title = T.t(TITLES[i]) + (Homes.several(c) && !Homes.care(c, home) ? ", " + Homes.name(c, home) : "");
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.OPEN, PAGES[i]).putExtra(MainActivity.CHILD, home);
        nm.notify(id, new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_day).setContentTitle(title).setContentText(String.join(", ", shown))
                .setStyle(new Notification.BigTextStyle().bigText(String.join("\n", shown))).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
        return true;
    }

    /** Ist alles gekauft, abgestimmt oder abgehängt, was in einer Benachrichtigung steht, verschwindet sie. */
    static void tidy(Context c, int home, List<Thing> things) {
        for (String kind : new String[] {PIN, POLL, SHOP, ASK}) {
            String key = "open_" + kind + "_" + home, lines = prefs(c).getString(key, "");
            if (lines.isEmpty() || open(kind, lines, things)) continue;
            c.getSystemService(NotificationManager.class).cancel(ID + 10 * (home - Homes.BASE) + Arrays.asList(KINDS).indexOf(kind));
            prefs(c).edit().remove(key).apply();
        }
    }

    static boolean open(String kind, String lines, List<Thing> things) {
        for (String line : lines.split("\n")) for (Thing t : things) {
            if (kind.equals(ASK) && t.kind.equals(ASK) && Team.current(t)) return true;
            String title = t.title.replace('\n', ' ');
            if (t.kind.equals(kind) && Team.current(t) && (line.equals(title) || line.endsWith(": " + title))) return true;
        }
        return false;
    }

    /** Die App ist offen, die Benachrichtigungen haben ihren Zweck erfüllt. */
    static void seen(Context c) {
        SharedPreferences.Editor e = prefs(c).edit();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        for (String key : prefs(c).getAll().keySet()) {
            if (!key.startsWith("open_")) continue;
            String[] p = key.split("_");
            nm.cancel(ID + 10 * (Integer.parseInt(p[2]) - Homes.BASE) + Arrays.asList(KINDS).indexOf(p[1]));
            e.remove(key);
        }
        e.apply();
    }
}
