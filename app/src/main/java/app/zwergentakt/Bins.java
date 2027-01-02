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
    /** Dieselben Farben, dunkel genug für Papier. */
    static final int[] PRINT = {0xFF4A4F57, 0xFF8A5A2B, 0xFF2467B5, 0xFFD9A800, 0xFF3E9C8C, 0xFFD9552B, 0xFF4B8F3A, 0xFF9C3FC0};
    /** Woran ein Termin als Müllabfuhr zu erkennen ist. */
    private static final String[] WASTE = {"müll", "tonne", "gelber sack", "gelbe säcke", "gelben sack", "sperrgut", "abfall", "abfuhr", "altpapier", "altglas", "grünschnitt", "grüngut", "schadstoffmobil", "wertstoff", "leichtverpackung", "leichtstoff"};
    /** Woran eine Kalenderdatei die Tonne erkennen lässt, je Zeile die Nummer der Art und Wortteile. */
    private static final Object[][] WORDS = {{7, "schadstoff", "problemm", "sondermüll"}, {5, "sperr"}, {3, "gelb", "leichtverpack", "leichtstoff", "wertstoff", "lvp"}, {1, "bio"}, {2, "papier", "pappe", "blaue"},
            {4, "glas"}, {6, "grünschnitt", "grüngut", "garten", "laub", "baum", "strauch"}};
    /** Eine Datei vom November reicht bis Ende des nächsten Jahres. So viele Tage im Voraus sucht die App, und so lange bleiben vergangene Ausnahmen stehen. */
    static final int AHEAD = 500, PAST = 60;
    static final int OFF = -1, USUAL = 18 * 60, BRING = 7;

    private Bins() {}

    static int guess(String title) {
        String s = title.toLowerCase(Locale.ROOT);
        for (Object[] w : WORDS) for (int i = 1; i < w.length; i++) if (s.contains((String) w[i])) return (Integer) w[0];
        return 0;
    }

    static boolean waste(String title) {
        // Wer zu Familie Müller geht, hat nichts mit dem Müll zu tun.
        String s = title.toLowerCase(Locale.ROOT).replace("müller", "");
        if (s.trim().matches("papier|pappe|glas|bio|gelb|garten|sperrgut|laub")) return true;
        for (String w : WASTE) if (s.contains(w)) return true;
        return false;
    }

    static int kind(Thing t) {
        return Math.max(0, Math.min(KINDS.length - 1, t.state));
    }

    static String name(Thing t) {
        return ICONS[kind(t)] + " " + label(t);
    }

    /** Ohne Zeichen. Nur bei einem weiteren Abfallkalender steht dabei, zu welchem die Tonne gehört. */
    static String label(Thing t) {
        return T.t(t.title) + of(cal(t));
    }

    // ---------------------------------------------------------------- Mehrere Abfallkalender

    /** So heißt der erste Abfallkalender, solange ihm niemand einen Namen gibt. Gespeichert ist er als „“. */
    static final String HOME = "Zuhause";

    /** Zu welchem Abfallkalender die Tonne gehört, zweite Zeile von text. */
    static String cal(Thing t) {
        int i = t.text.indexOf('\n');
        return i < 0 ? "" : t.text.substring(i + 1).trim();
    }

    /** Wie die Tonne in ihrer Kalenderdatei heißt, leer = von Hand eingetragen. */
    static String source(Thing t) {
        int i = t.text.indexOf('\n');
        return i < 0 ? t.text : t.text.substring(0, i);
    }

    static void cal(Thing t, String cal) {
        text(t, source(t), cal);
    }

    private static void text(Thing t, String source, String cal) {
        String c = cal.replaceAll("\\s+", " ").trim();
        t.text = source.replaceAll("\\s+", " ").trim() + (c.isEmpty() ? "" : "\n" + c);
    }

    static String title(String cal) {
        return cal.isEmpty() ? T.t(HOME) : cal;
    }

    private static String of(String cal) {
        return cal.isEmpty() ? "" : " (" + cal + ")";
    }

    /** Alle Abfallkalender mit mindestens einer Tonne, der ohne Namen zuerst. */
    static List<String> cals(List<Thing> things) {
        TreeSet<String> l = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Thing t : all(things)) l.add(cal(t));
        return new ArrayList<>(l);
    }

    static List<Thing> of(List<Thing> things, String cal) {
        List<Thing> l = all(things);
        l.removeIf(t -> !cal(t).equalsIgnoreCase(cal));
        return l;
    }

    /** Ohne die Abfallkalender, die auf diesem Handy ausgeblendet sind. */
    static List<Thing> shown(Context c, int family, List<Thing> things) {
        List<Thing> l = all(things);
        l.removeIf(t -> !shows(c, family, cal(t)));
        return l;
    }

    private static String slot(String what, int family, String cal) {
        return what + "/" + family + "/" + cal.toLowerCase(Locale.ROOT);
    }

    /** Ob dieses Handy den Abfallkalender auf „Heute“ und in „Alle Termine“ zeigt und an ihn erinnert. */
    static boolean shows(Context c, int family, String cal) {
        return prefs(c).getBoolean(slot("show", family, cal), true);
    }

    static void shows(Context c, int family, String cal, boolean on) {
        prefs(c).edit().putBoolean(slot("show", family, cal), on).apply();
    }

    /** Die Internetseite des Entsorgers. Der erste Kalender hat sie dort, wo sie schon immer stand. */
    static String site(Context c, int family, String cal) {
        return prefs(c).getString(cal.isEmpty() ? "site" : slot("site", family, cal), "");
    }

    static void site(Context c, int family, String cal, String site) {
        prefs(c).edit().putString(cal.isEmpty() ? "site" : slot("site", family, cal), site).apply();
    }

    /** Gibt einem Abfallkalender einen anderen Namen. Heißt schon einer so, werden beide einer. */
    static void rename(List<Thing> things, String from, String to) {
        for (Thing t : of(things, from)) cal(t, to);
    }

    /** Gleiche Tonnen mehrerer Familien zählen als eine. */
    static String key(Thing t) {
        return kind(t) + t.title + "\n" + cal(t).toLowerCase(Locale.ROOT);
    }

    /** Nur diese Tonne, „“ = alle. */
    static List<Thing> only(List<Thing> things, String key) {
        List<Thing> l = all(things);
        l.removeIf(t -> !key.isEmpty() && !key(t).equals(key));
        return l;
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
        // Was sonst zu einem Tag dasteht, bleibt.
        for (long d = today - PAST; d <= today + 2 * AHEAD; d++) if (t.log.contains("=" + d + " ") && !note(t, d).isEmpty()) l.add(line(d, note(t, d)));
        t.log = String.join("\n", l);
    }

    private static String line(long day, String note) {
        return "=" + day + " " + note.replace("\n", "¶");
    }

    /** Ort, Uhrzeit oder Hinweis für einen Tag, etwa wo das Schadstoffmobil steht. Leer = nichts. */
    static String note(Thing t, long day) {
        String head = "=" + day + " ";
        for (String s : t.log.split("\n")) if (s.startsWith(head)) return s.substring(head.length()).replace("¶", "\n").trim();
        return "";
    }

    static void note(Thing t, long day, String note) {
        List<String> l = new ArrayList<>();
        for (String s : t.log.split("\n")) if (!s.isEmpty() && !s.startsWith("=" + day + " ")) l.add(s);
        String clean = note.trim();
        if (clean.length() > 1000) clean = clean.substring(0, 1000);
        if (!clean.isEmpty()) l.add(line(day, clean));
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
        String note = note(t, from);
        days(t, more, less, today);
        if (note.isEmpty()) return;
        note(t, from, "");
        if (to >= 0) note(t, to, note);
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
        List<TreeSet<Long>> more = new ArrayList<>(), less = new ArrayList<>();
        for (Thing t : all) {
            more.add(days(t, '+'));
            less.add(days(t, '-'));
        }
        for (long d = from; d < from + days; d++) for (int i = 0; i < all.size(); i++) if (more.get(i).contains(d) || regular(all.get(i), d) && !less.get(i).contains(d)) m.computeIfAbsent(d, k -> new ArrayList<>()).add(all.get(i));
        return m;
    }

    static String names(List<Thing> l) {
        List<String> s = new ArrayList<>();
        for (Thing t : l) s.add(name(t));
        return String.join(", ", s);
    }

    /** Mit dem, was zu diesem Tag dasteht. */
    static String names(List<Thing> l, long day) {
        List<String> s = new ArrayList<>();
        for (Thing t : l) s.add(name(t) + (note(t, day).isEmpty() ? "" : " (" + note(t, day).replace("\n", "; ") + ")"));
        return String.join(", ", s);
    }

    // ---------------------------------------------------------------- Aus einer Kalenderdatei

    /** Was in der Datei über den Namen hinaus etwas sagt: Ort, Uhrzeit, Hinweis. */
    private static String detail(Ics.Found f, java.util.Set<String> dull) {
        String place = dull.contains(f.place) ? "" : brief(f.place), about = f.about;
        if (dull.contains(about)) about = "";
        if (about.toLowerCase(Locale.ROOT).startsWith(f.title.toLowerCase(Locale.ROOT))) about = about.substring(f.title.length());
        about = about.replaceAll("(?i)\\s*(bitte )?nicht vergessen\\s*[!.]*", " ").trim();
        if (about.matches("(?s)\\([^()]*\\)")) about = about.substring(1, about.length() - 1);
        about = brief(about.replaceAll("^[\\s:,;.–-]+", "").trim());
        return place.isEmpty() || about.contains(place) ? about : about.isEmpty() ? place : place + "\n" + about;
    }

    /** „Musterstadt, Musterstadt“ sagt nicht mehr als „Musterstadt“. */
    private static String brief(String s) {
        List<String> l = new ArrayList<>();
        for (String x : s.split(", ")) if (l.isEmpty() || !l.get(l.size() - 1).equals(x)) l.add(x);
        return String.join(", ", l);
    }

    /** Was bei verschiedenen Tonnen gleich dasteht, etwa nur der Name der Stadt, hilft niemandem. */
    private static java.util.Set<String> dull(List<Ics.Found> found) {
        Map<String, java.util.Set<String>> seen = new java.util.HashMap<>();
        for (Ics.Found f : found) for (String s : new String[] {f.place, f.about}) seen.computeIfAbsent(s, k -> new java.util.HashSet<>()).add(f.title.toLowerCase(Locale.ROOT));
        seen.values().removeIf(x -> x.size() < 2);
        return seen.keySet();
    }

    /** Je Name in der Datei eine Tonne mit allen Tagen ab heute. */
    static List<Thing> read(List<Ics.Found> found, long today, ZoneId z) {
        Map<String, Thing> out = new LinkedHashMap<>();
        Map<String, TreeSet<Long>> days = new LinkedHashMap<>();
        java.util.Set<String> dull = dull(found);
        for (Ics.Found f : found) {
            String key = f.title.toLowerCase(Locale.ROOT);
            Thing t = out.computeIfAbsent(key, k -> new Thing());
            t.kind = Thing.BIN;
            if (t.title.isEmpty()) {
                t.title = f.title;
                text(t, f.title, "");
            }
            t.state = guess(f.title);
            TreeSet<Long> l = days.computeIfAbsent(key, k -> new TreeSet<>());
            String detail = detail(f, dull);
            for (Appointment a : f.dates) for (long at : Dates.times(a, today, today + AHEAD, z)) {
                long day = Dates.epoch(at, z);
                l.add(day);
                if (detail.isEmpty()) continue;
                // Eine Uhrzeit allein sagt meist nur, ab wann die Tonne draußen stehen soll.
                String clock = a.whole || detail.matches("(?s).*\\d{1,2}[:.]\\d{2}.*") ? "" : Instant.ofEpochMilli(at).atZone(z).toLocalTime() + (a.span > 0 && a.span < 1440 ? "–" + Instant.ofEpochMilli(at + a.span * 60_000L).atZone(z).toLocalTime() : "") + ", ";
                // Das Schadstoffmobil hält am selben Tag oft an mehreren Orten.
                java.util.TreeSet<String> all = new TreeSet<>(java.util.Arrays.asList(note(t, day).split("\n")));
                all.remove("");
                all.add(clock + detail.replace("\n", ", "));
                note(t, day, String.join("\n", all));
            }
        }
        out.keySet().removeIf(k -> days.get(k).isEmpty());
        for (Map.Entry<String, Thing> e : out.entrySet()) {
            days(e.getValue(), days.get(e.getKey()), new TreeSet<>(), today);
            e.getValue().at = days.get(e.getKey()).first();
        }
        return new ArrayList<>(out.values());
    }

    /** Die Tonne desselben Abfallkalenders, die schon einmal aus so einer Datei kam oder gleich heißt, sonst null. */
    static Thing same(List<Thing> things, Thing x) {
        List<Thing> all = of(things, cal(x));
        for (Thing t : all) if (!source(t).isEmpty() && source(t).equalsIgnoreCase(source(x))) return t;
        for (Thing t : all) if (t.title.equalsIgnoreCase(x.title)) return t;
        return null;
    }

    /** Übernimmt die Tage einer neuen Datei in eine vorhandene Tonne. Ihr Name und ihre Art bleiben. */
    static void renew(Thing t, Thing x, long today) {
        // Was schon abgeholt wurde, steht nicht in der Datei und bleibt deshalb stehen. Ist es die Datei für das neue Jahr, bleibt auch der Rest des alten.
        TreeSet<Long> more = days(x, '+');
        long till = LocalDate.ofEpochDay(x.at).getYear() > LocalDate.ofEpochDay(today).getYear() ? x.at : today;
        for (long d = today - PAST; d < till; d++) if (on(t, d)) more.add(d);
        text(t, source(x), cal(t));
        t.value = 0;
        t.at = x.at;
        for (String s : x.log.split("\n")) if (s.matches("(?s)=\\d{1,6} .*")) {
            long day = Long.parseLong(s.substring(1, s.indexOf(' ')));
            note(t, day, note(x, day));
        }
        days(t, more, new TreeSet<>(), today);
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

    static final String NEW = "Neuer Abfallkalender";

    /** An den Kalender für das neue Jahr erinnern, je Handy. Ohne eine Tonne nur, wer es ausdrücklich wollte. */
    static boolean yearly(Context c, int role, boolean any) {
        return prefs(c).getBoolean("yearly", any && role == Role.PARENT);
    }

    static void yearly(Context c, boolean on) {
        prefs(c).edit().putBoolean("yearly", on).apply();
    }

    /** Das Jahr, für das noch keine Tage da sind, von November bis Februar, sonst 0. Ein Rhythmus läuft von selbst weiter. */
    static int missing(List<Thing> things, LocalDate day) {
        int year = day.getMonthValue() >= 11 ? day.getYear() + 1 : day.getMonthValue() <= 2 ? day.getYear() : 0;
        List<Thing> all = all(things);
        if (year == 0 || !all.isEmpty() && all.stream().allMatch(t -> t.value > 0)) return 0;
        // Manche Dateien reichen noch ein paar Tage in den Januar.
        long from = LocalDate.of(year, 1, 15).toEpochDay();
        for (Thing t : all) if (t.value == 0 && !days(t, '+').isEmpty() && days(t, '+').last() >= from) return 0;
        return year;
    }

    /** Jeden Samstag um 10 Uhr, solange der neue Kalender fehlt. */
    static List<Alarm> yearly(List<Thing> things, long t, ZoneId z) {
        List<Alarm> l = new ArrayList<>();
        LocalDate d = Instant.ofEpochMilli(t).atZone(z).toLocalDate().with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SATURDAY));
        for (int i = 0; i < 54; i++, d = d.plusWeeks(1)) {
            long at = d.atTime(10, 0).atZone(z).toInstant().toEpochMilli();
            if (at <= t) continue;
            int year = 0;
            List<String> which = new ArrayList<>();
            for (String cal : all(things).isEmpty() ? java.util.Collections.singletonList("") : cals(things)) {
                int y = missing(of(things, cal), d);
                if (y > 0) which.add(title(cal));
                year = Math.max(year, y);
            }
            if (year == 0) continue;
            // Gibt es nur den einen Kalender, braucht er keinen Namen.
            Alarm a = new Alarm(at, T.t(NEW) + (cals(things).size() > 1 ? of(String.join(", ", which)) : ""), T.t("Für {0} ist noch keine Abholung eingetragen. Lies die neue Datei eures Entsorgers ein oder trage die Tage von Hand ein.", year + ""), false, "");
            a.open = MainActivity.BINS;
            l.add(a);
            break;
        }
        return l;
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
            // Zum Schadstoffmobil bringt man den Müll selbst.
            boolean bring = open.stream().allMatch(x -> kind(x) == BRING);
            Alarm a = new Alarm(at, bring ? T.t(KINDS[BRING]) : T.t("Müll rausstellen"), T.t(bring ? "Morgen: {0}" : "Morgen wird abgeholt: {0}", names(open, e.getKey())), false, "");
            a.open = MainActivity.BINS;
            l.add(a);
            break;
        }
        return l;
    }
}
