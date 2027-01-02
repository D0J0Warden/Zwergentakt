package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/** Müllkalender: wann welche Tonne abgeholt wird. Ohne Oberfläche, siehe BinPage. Die Felder stehen bei Thing.BIN. */
final class Bins {
    static final String[] KINDS = {"Restmüll", "Biotonne", "Papier", "Gelbe Tonne oder Gelber Sack", "Glas", "Sperrmüll", "Grünschnitt", "Schadstoffe"};
    static final String[] ICONS = {"⚫", "🟤", "🔵", "🟡", "⚪", "🛋️", "🌿", "🧪"};
    /** Balken im Kalender, hell genug für den dunklen Grund. */
    static final int[] COLORS = {0xFFC3CAD9, 0xFFC68B59, 0xFF5C9DFF, 0xFFFFD93D, 0xFF7FE3D4, 0xFFFF9E80, 0xFF7ED957, 0xFFE58CFF};
    /** Woran ein Termin als Müllabfuhr zu erkennen ist. */
    private static final String[] WASTE = {"müll", "tonne", "gelber sack", "gelbe säcke", "gelben sack", "sperrgut", "abfall", "abfuhr", "altpapier", "altglas", "grünschnitt", "grüngut", "schadstoffmobil", "wertstoff", "leichtverpackung", "leichtstoff"};
    /** Woran eine Kalenderdatei die Tonne erkennen lässt, je Zeile die Nummer der Art und Wortteile. */
    private static final Object[][] WORDS = {{7, "schadstoff", "problemm", "sondermüll"}, {5, "sperr"}, {3, "gelb", "leichtverpack", "leichtstoff", "wertstoff", "lvp"}, {1, "bio"}, {2, "papier", "pappe", "blaue"},
            {4, "glas"}, {6, "grünschnitt", "grüngut", "garten", "laub", "baum", "strauch"}};
    /** So viele Tage im Voraus sucht die App, und so lange bleiben vergangene Ausnahmen stehen. */
    static final int AHEAD = 400, PAST = 60;
    static final int OFF = -1, USUAL = 18 * 60;

    private Bins() {}

    static int guess(String title) {
        String s = title.toLowerCase(Locale.ROOT);
        for (Object[] w : WORDS) for (int i = 1; i < w.length; i++) if (s.contains((String) w[i])) return (Integer) w[0];
        return 0;
    }

    static boolean waste(String title) {
        // Wer zu Familie Müller geht, hat nichts mit dem Müll zu tun.
        String s = title.toLowerCase(Locale.ROOT).replace("müller", "");
        for (String w : WASTE) if (s.contains(w)) return true;
        return false;
    }

    static int kind(Thing t) {
        return Math.max(0, Math.min(KINDS.length - 1, t.state));
    }

    static String name(Thing t) {
        return ICONS[kind(t)] + " " + T.t(t.title);
    }

    static List<Thing> all(List<Thing> things) {
        List<Thing> l = Life.of(things, Thing.BIN);
        l.sort((x, y) -> kind(x) != kind(y) ? kind(x) - kind(y) : x.title.compareToIgnoreCase(y.title));
        return l;
    }

    // ---------------------------------------------------------------- Tage

    /** Zusätzliche („+“) oder ausgefallene („-“) Tage. Unlesbares fehlt. */
    static TreeSet<Long> days(Thing t, char sign) {
        TreeSet<Long> l = new TreeSet<>();
        for (String s : t.log.split("\n")) if (s.matches("[+-]\\d{1,6}") && s.charAt(0) == sign) l.add(Long.parseLong(s.substring(1)));
        return l;
    }

    static void days(Thing t, TreeSet<Long> more, TreeSet<Long> less, long today) {
        List<String> l = new ArrayList<>();
        for (long d : more) if (d >= today - PAST) l.add("+" + d);
        for (long d : less) if (d >= today - PAST) l.add("-" + d);
        t.log = String.join("\n", l);
    }

    private static boolean regular(Thing t, long d) {
        int step = (int) t.value * 7;
        return step > 0 && d >= t.at && (d - t.at) % step == 0;
    }

    static boolean on(Thing t, long d) {
        return days(t, '+').contains(d) || regular(t, d) && !days(t, '-').contains(d);
    }

    /** Die nächste Abholung ab diesem Tag, -1 = keine bekannt. */
    static long next(Thing t, long from) {
        TreeSet<Long> more = days(t, '+'), less = days(t, '-');
        for (long d = Math.max(0, from); d <= from + AHEAD; d++) if (more.contains(d) || regular(t, d) && !less.contains(d)) return d;
        return -1;
    }

    static boolean out(Thing t, long day) {
        return t.count >= day;
    }

    /** Ein Feiertag verschiebt die Abholung. to = -1: Sie fällt aus. */
    static void move(Thing t, long from, long to, long today) {
        TreeSet<Long> more = days(t, '+'), less = days(t, '-');
        more.remove(from);
        if (regular(t, from)) less.add(from);
        if (to >= 0) {
            less.remove(to);
            if (!regular(t, to)) more.add(to);
        }
        // Wer die Tonne schon draußen hatte, wird zum neuen Tag wieder erinnert.
        if (t.count == from) t.count = 0;
        days(t, more, less, today);
    }

    /** Die letzte Abholung vor heute, -1 = keine in den vergangenen zwei Wochen. */
    static long last(Thing t, long today) {
        for (long d = today - 1; d >= today - 14; d--) if (on(t, d)) return d;
        return -1;
    }

    /** Wurde nicht abgeholt: kommt an einem anderen Tag noch einmal. */
    static void again(Thing t, long to, long today) {
        TreeSet<Long> more = days(t, '+'), less = days(t, '-');
        less.remove(to);
        if (!regular(t, to)) more.add(to);
        if (t.count >= to) t.count = 0;
        days(t, more, less, today);
    }

    /** Die nächsten Tage mit allem, was abgeholt wird. */
    static Map<Long, List<Thing>> ahead(List<Thing> things, long from, int days) {
        Map<Long, List<Thing>> m = new LinkedHashMap<>();
        List<Thing> all = all(things);
        for (long d = from; d < from + days; d++) for (Thing t : all) if (on(t, d)) m.computeIfAbsent(d, k -> new ArrayList<>()).add(t);
        return m;
    }

    static String names(List<Thing> l) {
        List<String> s = new ArrayList<>();
        for (Thing t : l) s.add(name(t));
        return String.join(", ", s);
    }

    // ---------------------------------------------------------------- Aus einer Kalenderdatei

    /** Je Name in der Datei eine Tonne mit allen Tagen ab heute. */
    static List<Thing> read(List<Ics.Found> found, long today, ZoneId z) {
        Map<String, Thing> out = new LinkedHashMap<>();
        Map<String, TreeSet<Long>> days = new LinkedHashMap<>();
        for (Ics.Found f : found) {
            String key = f.title.toLowerCase(Locale.ROOT);
            Thing t = out.computeIfAbsent(key, k -> new Thing());
            t.kind = Thing.BIN;
            if (t.title.isEmpty()) t.title = t.text = f.title;
            t.state = guess(f.title);
            TreeSet<Long> l = days.computeIfAbsent(key, k -> new TreeSet<>());
            for (Appointment a : f.dates) for (long at : Dates.times(a, today, today + AHEAD, z)) l.add(Dates.epoch(at, z));
        }
        out.keySet().removeIf(k -> days.get(k).isEmpty());
        for (Map.Entry<String, Thing> e : out.entrySet()) {
            days(e.getValue(), days.get(e.getKey()), new TreeSet<>(), today);
            e.getValue().at = days.get(e.getKey()).first();
        }
        return new ArrayList<>(out.values());
    }

    /** Die Tonne, die schon einmal aus so einer Datei kam oder gleich heißt, sonst null. */
    static Thing same(List<Thing> things, Thing x) {
        for (Thing t : all(things)) if (!t.text.isEmpty() && t.text.equalsIgnoreCase(x.text)) return t;
        for (Thing t : all(things)) if (t.title.equalsIgnoreCase(x.title)) return t;
        return null;
    }

    /** Übernimmt die Tage einer neuen Datei in eine vorhandene Tonne. Ihr Name und ihre Art bleiben. */
    static void renew(Thing t, Thing x) {
        t.text = x.text;
        t.value = 0;
        t.at = x.at;
        t.log = x.log;
    }

    // ---------------------------------------------------------------- Erinnerung am Abend vorher

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("bins", Context.MODE_PRIVATE);
    }

    /** Uhrzeit am Abend vorher in Minuten, je Handy. Von selbst erinnert werden nur Eltern. */
    static int time(Context c, int role) {
        return prefs(c).getInt("time", role == Role.PARENT ? USUAL : OFF);
    }

    static void time(Context c, int role, int minutes) {
        prefs(c).edit().putInt("time", minutes).apply();
    }

    /** Die nächste Erinnerung nach t. Was schon draußen steht, zählt nicht. */
    static List<Alarm> alarms(List<Thing> things, int minutes, long t, ZoneId z) {
        List<Alarm> l = new ArrayList<>();
        if (minutes < 0) return l;
        long today = Instant.ofEpochMilli(t).atZone(z).toLocalDate().toEpochDay();
        for (Map.Entry<Long, List<Thing>> e : ahead(things, today + 1, 32).entrySet()) {
            long at = LocalDate.ofEpochDay(e.getKey() - 1).atTime(minutes / 60, minutes % 60).atZone(z).toInstant().toEpochMilli();
            List<Thing> open = new ArrayList<>(e.getValue());
            open.removeIf(x -> out(x, e.getKey()));
            if (at <= t || open.isEmpty()) continue;
            Alarm a = new Alarm(at, T.t("Müll rausstellen"), T.t("Morgen wird abgeholt: {0}", names(open)), false, "");
            a.open = MainActivity.BINS;
            l.add(a);
            break;
        }
        return l;
    }
}
