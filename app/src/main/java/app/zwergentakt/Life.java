package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rechnet mit den allgemeinen Einträgen und weiß, was zu welchem Alter passt. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Life {
    /** So viele Tage merkt sich ein Häkchen. */
    private static final int KEEP = 60;
    /** Um diese Stunde erinnert die App am Tag davor. */
    static final int EVENING = 17;

    private Life() {}

    static List<Thing> of(List<Thing> all, String kind) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : all) if (t.kind.equals(kind)) l.add(t);
        return l;
    }

    /** Ein Eintrag, den es je Kind nur einmal gibt. Die feste Kennung verhindert, dass zwei Handys ihn doppelt anlegen. */
    static Thing single(Store s, String kind, String key) {
        String id = kind + "-" + key;
        for (Thing t : s.things) if (t.id.equals(id)) return t;
        Thing t = new Thing();
        t.kind = kind;
        t.id = id;
        t.by = s.me;
        return t;
    }

    /** Legt den Eintrag ab. War ein Dialog offen, kann der Abgleich ihn inzwischen durch ein neues Objekt ersetzt haben. */
    static void put(Store s, Thing t) {
        for (int i = 0; i < s.things.size(); i++) {
            Thing x = s.things.get(i);
            if (x != t && (t.id.isEmpty() || !x.id.equals(t.id))) continue;
            t.mod = Math.max(t.mod, x.mod);
            s.things.set(i, t);
            return;
        }
        s.things.add(t);
    }

    /** So viele Wünsche passen zu einem Anlass. Tragen zwei Handys gleichzeitig ein, können es kurz mehr sein. */
    static final int WISHES = 3;

    /** Wünsche je Anlass in der Reihenfolge der Anlässe, Lieblingswünsche zuerst. */
    static Map<String, List<Thing>> wishes(List<Thing> all, String[] order) {
        Map<String, List<Thing>> m = new java.util.LinkedHashMap<>();
        for (String o : order) m.put(o, new ArrayList<>());
        for (Thing t : of(all, Thing.WISH)) {
            if (!m.containsKey(t.text)) m.put(t.text, new ArrayList<>());
            m.get(t.text).add(t);
        }
        m.values().removeIf(List::isEmpty);
        for (List<Thing> l : m.values()) l.sort((x, y) -> y.state - x.state);
        return m;
    }

    static List<String> lines(String s) {
        List<String> l = new ArrayList<>();
        for (String x : s.split("\n")) if (!x.trim().isEmpty()) l.add(x.trim());
        return l;
    }

    static boolean done(Thing t, long day) {
        return Arrays.asList(t.log.split(",")).contains(day + "");
    }

    /** Hakt den Tag an oder wieder ab. Ältere Tage fallen irgendwann weg. */
    static void toggle(Thing t, long day) {
        List<String> l = new ArrayList<>();
        for (String x : t.log.split(",")) if (!x.isEmpty() && Long.parseLong(x) > day - KEEP) l.add(x);
        if (!l.remove(day + "")) {
            l.add(day + "");
            t.count++;
        } else {
            t.count = Math.max(0, t.count - 1);
        }
        t.log = String.join(",", l);
    }

    /** Wie viele Tage in Folge, heute muss noch nicht erledigt sein. */
    static int streak(Thing t, long today) {
        long d = done(t, today) ? today : today - 1;
        int n = 0;
        while (n < KEEP && done(t, d - n)) n++;
        return n;
    }

    // ---------------------------------------------------------------- Rhythmus der To-dos

    /** Rhythmus in Thing.value. Ältere Apps kennen ihn nicht und zeigen das To-do täglich. */
    static final int DAILY = 0, WEEKDAYS = 1, PER_WEEK = 2, ONCE = 3;
    private static final int DAYS = 100, SINGLE = 300;

    static int rhythm(Thing t) {
        int v = (int) t.value;
        return v >= 1 && v <= 6 ? PER_WEEK : v > DAYS && v < DAYS + 127 ? WEEKDAYS : v == SINGLE ? ONCE : DAILY;
    }

    /** Montag = Bit 0. Alle sieben oder keiner heißt täglich. */
    static int weekdays(Thing t) {
        return rhythm(t) == WEEKDAYS ? (int) t.value - DAYS : 127;
    }

    static int perWeek(Thing t) {
        return rhythm(t) == PER_WEEK ? (int) t.value : 7;
    }

    /** detail: Wochentage als Bits, Anzahl je Woche oder letzter Tag (0 = offen). */
    static void rhythm(Thing t, int kind, long detail) {
        t.value = kind == PER_WEEK && detail >= 1 && detail <= 6 ? detail : kind == WEEKDAYS && detail > 0 && detail < 127 ? DAYS + detail : kind == ONCE ? SINGLE : 0;
        t.at = kind == ONCE ? detail : 0;
    }

    /** Wie oft in der Woche von day erledigt, Montag bis Sonntag. */
    static int inWeek(Thing t, long day) {
        long monday = LocalDate.ofEpochDay(day).with(java.time.DayOfWeek.MONDAY).toEpochDay();
        int n = 0;
        for (long d = monday; d < monday + 7; d++) if (done(t, d)) n++;
        return n;
    }

    private static long last(Thing t) {
        long n = Long.MIN_VALUE;
        for (String x : t.log.split(",")) if (!x.isEmpty()) n = Math.max(n, Long.parseLong(x));
        return n;
    }

    /** Für heute oder die ganze Woche erledigt. */
    static boolean ticked(Thing t, long day) {
        return done(t, day) || rhythm(t) == ONCE && !t.log.isEmpty() || rhythm(t) == PER_WEEK && inWeek(t, day) >= perWeek(t);
    }

    /**
     * Ob das To-do an diesem Tag dran ist. Bei „2-mal pro Woche“ verteilt die App die Male:
     * erst nach etwas Abstand wieder, spätestens aber, wenn sonst die Tage der Woche nicht mehr reichen.
     */
    static boolean due(Thing t, long day) {
        if (ticked(t, day)) return false;
        int week = LocalDate.ofEpochDay(day).getDayOfWeek().getValue();
        switch (rhythm(t)) {
            case WEEKDAYS:
                return (weekdays(t) >> (week - 1) & 1) == 1;
            case PER_WEEK:
                long last = last(t);
                return last == Long.MIN_VALUE || day - last >= 7 / perWeek(t) || perWeek(t) - inWeek(t, day) >= 8 - week;
            case ONCE:
                return t.at == 0 || day >= t.at;
            default:
                return true;
        }
    }

    /** Hakt für diesen Tag ab. Ein einmaliges To-do geht auch später wieder auf. */
    static void check(Thing t, long day) {
        if (rhythm(t) == ONCE && !t.log.isEmpty()) {
            t.log = "";
            t.count = 0;
        } else toggle(t, day);
    }

    /** Verdiente minus eingelöste Sterne. Entfernte Aufgaben zählen weiter mit. */
    static int stars(List<Thing> all) {
        double n = 0;
        for (Thing t : all) n += t.kind.equals(Thing.CHORE) ? t.count * t.value : t.kind.equals(Thing.REWARD) ? -t.count * t.value : 0;
        return (int) Math.round(n);
    }

    /** Einmal eingelöst. at = 0 fasst zusammen, was noch ohne Datum gezählt wurde. */
    static final class Redeemed {
        final Thing reward;
        final long at;
        final String by;
        final int times;

        private Redeemed(Thing reward, long at, String by, int times) {
            this.reward = reward;
            this.at = at;
            this.by = by;
            this.times = times;
        }

        int stars() {
            return (int) Math.round(times * reward.value);
        }
    }

    /** Belohnung.state: nur einmal einlösbar. Ohne das gilt sie immer wieder, so wie vor 6.0. */
    static final int LIMITED = 1;

    /** Eingelöst und nicht wieder zu haben. Sie steht dann nur noch im Verlauf. */
    static boolean over(Thing reward) {
        return reward.state == LIMITED && reward.count > 0;
    }

    /** Ändert eine Belohnung. Schon Eingelöstes behält Namen und Wert, deshalb geht es dann mit einer neuen weiter: Das Ergebnis ist die, die in der Liste steht. */
    static Thing reward(Thing old, Thing fresh, String title, int stars, int state) {
        boolean split = old.count > 0 && (stars != Math.round(old.value) || state == LIMITED || !title.equals(old.title));
        Thing t = split ? fresh : old;
        if (split) old.state = LIMITED;
        t.title = title;
        t.value = stars;
        t.state = state;
        return t;
    }

    static void redeem(Thing t, long now, String by) {
        t.count++;
        t.log += (t.log.isEmpty() ? "" : "\n") + now + " " + by.replace('\n', ' ').trim();
    }

    /** Nimmt genau dieses Einlösen zurück, die Sterne sind wieder da. */
    static void unredeem(Redeemed r) {
        List<String> l = new ArrayList<>(java.util.Arrays.asList(r.reward.log.split("\n")));
        int i = 0;
        while (i < l.size() && !l.get(i).trim().equals((r.at + " " + r.by).trim())) i++;
        if (r.reward.count < 1 || i == l.size()) return;
        l.remove(i);
        r.reward.count--;
        r.reward.log = String.join("\n", l);
    }

    /** Alles Eingelöste, das Neueste zuerst, am Ende das ohne Datum. */
    static List<Redeemed> redeemed(List<Thing> all) {
        List<Redeemed> l = new ArrayList<>(), old = new ArrayList<>();
        for (Thing t : all) {
            if (!t.kind.equals(Thing.REWARD)) continue;
            int n = 0;
            for (String s : t.log.split("\n")) if (n < t.count && s.matches("\\d{1,15}( .*)?")) {
                String[] p = s.split(" ", 2);
                l.add(new Redeemed(t, Long.parseLong(p[0]), p.length > 1 ? p[1] : "", 1));
                n++;
            }
            if (t.count > n) old.add(new Redeemed(t, 0, "", t.count - n));
        }
        l.sort((x, y) -> Long.compare(y.at, x.at));
        l.addAll(old);
        return l;
    }

    static long cents(List<Thing> all) {
        long n = 0;
        for (Thing t : all) if (t.kind.equals(Thing.MONEY)) n += t.count;
        return n;
    }

    /** Medienzeit in Minuten zwischen zwei Tagen, beide zählen mit. */
    static int media(List<Thing> all, long from, long to) {
        int n = 0;
        for (Thing t : all) if (t.kind.equals(Thing.MEDIA) && t.at >= from && t.at <= to) n += t.count;
        return Math.max(0, n);
    }

    /** Beträge wie „2“, „2,50“ oder „1.250,00“ in Cent, -1 = unverständlich. */
    static int money(String s) {
        return Money.read(s);
    }

    /** Offene Aufgaben, nach Tag. */
    static List<Thing> open(List<Thing> all) {
        List<Thing> l = new ArrayList<>();
        for (Thing t : all) if (t.kind.equals(Thing.TASK) && t.count == 0) l.add(t);
        l.sort((a, b) -> Long.compare(a.at, b.at));
        return l;
    }

    /** Der Schließtag, der an diesem Tag gilt, oder null. */
    static Thing closed(List<Thing> all, long day) {
        for (Thing t : all) if (t.kind.equals(Thing.CLOSED) && day >= t.at && day < t.at + Math.max(1, t.count)) return t;
        return null;
    }

    /** Der nächste Schultag nach day mit eingetragenen Stunden oder Packliste, höchstens eine Woche weit; -1 = keiner, auch in den Ferien. */
    static long nextSchool(List<Thing> all, long day) {
        for (long d = day + 1; d <= day + 7; d++) {
            Thing t = school(all, d);
            if (Holidays.on(all, d) != null || Feast.on(Holidays.land(all), d) != null) continue;
            if (t != null && !(t.text + t.log).trim().isEmpty()) return d;
        }
        return -1;
    }

    static Thing school(List<Thing> all, long day) {
        int week = LocalDate.ofEpochDay(day).getDayOfWeek().getValue();
        for (Thing t : all) if (t.kind.equals(Thing.SCHOOL) && t.state == week) return t;
        return null;
    }

    // ---------------------------------------------------------------- Erinnerungen

    /** Uhrzeiten der Erinnerung an ein To-do in Minuten seit Mitternacht, aufsteigend. */
    static List<Integer> times(Thing x) {
        java.util.TreeSet<Integer> l = new java.util.TreeSet<>();
        for (String s : x.text.split(",")) if (s.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) l.add(Integer.parseInt(s.substring(0, 2)) * 60 + Integer.parseInt(s.substring(3)));
        // Ein Handy mit älterer App ändert nur die Stunde, dann gilt diese.
        if (l.isEmpty() || l.first() / 60 != x.state) {
            l.clear();
            if (x.state > 0) l.add(x.state * 60);
        }
        return new ArrayList<>(l);
    }

    static void times(Thing x, java.util.Collection<Integer> minutes) {
        List<String> l = new ArrayList<>();
        for (int m : new java.util.TreeSet<>(minutes)) l.add(String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60));
        x.text = String.join(",", l);
        x.state = l.isEmpty() ? 0 : Integer.parseInt(l.get(0).substring(0, 2));
    }

    /** Je Eintrag nur die nächste Erinnerung nach t. */
    static List<Alarm> alarms(List<Thing> all, long t, ZoneId z) {
        return alarms(all, "", Role.PARENT, t, z);
    }

    /** me und role: An Aufgaben der Familie erinnert nur das Handy der Person, die dran ist, und ein Kinderhandy nur an das, was es angeht. */
    static List<Alarm> alarms(List<Thing> all, String me, int role, long t, ZoneId z) {
        return alarms(all, me, role, null, t, z);
    }

    static List<Alarm> alarms(List<Thing> all, String me, int role, Rights own, long t, ZoneId z) {
        List<Alarm> out = new ArrayList<>();
        long today = Instant.ofEpochMilli(t).atZone(z).toLocalDate().toEpochDay();
        for (Thing x : all) {
            if (!Role.rings(role, own, x.kind) || role == Role.OWN && own != null && own.level(x) == Rights.HIDE) continue;
            switch (x.kind) {
                case Thing.JOB:
                    for (long d = today, end = Math.max(today + 7, rhythm(x) == ONCE ? x.at : 0); d <= end; d++) {
                        if (!due(x, d) || !Team.mine(x, me, d) || at(d, EVENING, z) <= t) continue;
                        out.add(alarm(at(d, EVENING, z), x.title, T.t("Du bist heute dran"), 56));
                        break;
                    }
                    break;
                case Thing.DATE:
                    if (!Dates.rings(x, all, me, role)) break;
                    for (Alarm d : Alarm.upcoming(java.util.Collections.singletonList(Dates.plain(x)), new ArrayList<>(), t, z)) {
                        List<String> who = Dates.people(x);
                        Alarm n = new Alarm(d.at, d.title, d.text + (who.isEmpty() ? "" : "\n" + T.t("Für: {0}", String.join(", ", who))), d.loud, "");
                        n.open = 71;
                        out.add(n);
                    }
                    break;
                case Thing.BIRTH:
                    out.addAll(Birthdays.alarms(x, t, z));
                    break;
                case Thing.LAND:
                    for (Holidays.Span s : Holidays.from(all, today)) {
                        long back = Holidays.back(s);
                        if (s.own == null && back > 0 && at(back - 1, EVENING, z) > t) {
                            out.add(alarm(at(back - 1, EVENING, z), T.t("Morgen ist wieder Schule"), T.t("Die Ferien sind vorbei"), 59));
                            break;
                        }
                    }
                    break;
                case Thing.HABIT:
                    long next = 0;
                    for (long d = today, end = Math.max(today + 7, rhythm(x) == ONCE ? x.at : 0); d <= end && next == 0; d++) {
                        if (!due(x, d)) continue;
                        for (int m : times(x)) if (next == 0 && SleepMath.at(LocalDate.ofEpochDay(d), m, z) > t) next = SleepMath.at(LocalDate.ofEpochDay(d), m, z);
                    }
                    if (next != 0) out.add(alarm(next, T.t(x.title), T.t("Heute noch abhaken"), 28));
                    break;
                case Thing.EVENING:
                    for (long when : new long[] {at(Instant.ofEpochMilli(x.at).atZone(z).toLocalDate().toEpochDay() - 1, EVENING, z), x.at - 120 * SleepMath.MIN}) {
                        if (when <= t) continue;
                        out.add(alarm(when, x.title, T.t("{0} Uhr", Instant.ofEpochMilli(x.at).atZone(z).format(DateTimeFormatter.ofPattern("HH:mm"))), 63));
                        break;
                    }
                    break;
                case Thing.DUE:
                    if (x.count != 0) break;
                    for (int before : new int[] {3, 1}) {
                        if (at(x.at - before, EVENING, z) <= t) continue;
                        out.add(alarm(at(x.at - before, EVENING, z), x.title, before == 1 ? T.t("Morgen ist der letzte Tag") : T.t("Noch {0} Tage Zeit", before), 63));
                        break;
                    }
                    break;
                case Thing.TASK:
                    if (x.count != 0) break;
                    for (int before : x.state >= 1 ? new int[] {3, 1} : new int[] {1}) {
                        if (at(x.at - before, EVENING, z) <= t) continue;
                        out.add(alarm(at(x.at - before, EVENING, z), x.title, x.state == 0 ? T.t("Hausaufgabe bis morgen") : before == 1 ? T.t("Die Arbeit ist morgen") : T.t("Die Arbeit ist in {0} Tagen", before), x.state == 0 ? 35 : 60));
                        break;
                    }
                    // Eine Stunde früher, damit danach noch Zeit zum Lernen ist.
                    long learn = at(today, EVENING - 1, z) > t ? today : today + 1;
                    List<String> topics = Exams.today(x, learn);
                    if (!topics.isEmpty()) out.add(alarm(at(learn, EVENING - 1, z), T.t("Heute lernen: {0}", x.title), String.join(", ", topics), 60));
                    break;
                case Thing.CLOSED:
                    if (at(x.at - 1, EVENING, z) > t) out.add(alarm(at(x.at - 1, EVENING, z), T.t("Morgen ist die Kita zu"), x.title, 33));
                    break;
                default:
            }
        }
        return out;
    }

    private static Alarm alarm(long at, String title, String text, int open) {
        Alarm a = new Alarm(at, title, text, false, "");
        a.open = open;
        return a;
    }

    private static long at(long day, int hour, ZoneId z) {
        return LocalDate.ofEpochDay(day).atTime(hour, 0).atZone(z).toInstant().toEpochMilli();
    }

    // ---------------------------------------------------------------- Alter

    /** Ab und bis zu welchem Alter in Monaten ein Punkt von allein erscheint. Was fehlt, passt immer. */
    private static final Map<String, int[]> AGES = new HashMap<>();

    static {
        put(0, 6, "Die ersten Wochen");
        put(0, 18, "Abpumpen", "Hebamme");
        put(0, 24, "Flasche", "Stillen", "Trinken");
        put(0, 36, "Baby weint", "Weinen", "Essen", "Beikost-Liste");
        put(0, 48, "Windel", "Windel nass", "Windel voll");
        put(0, 60, "Wachstumskurven", "Ablauf", "Stimmung");
        put(0, 156, "Zahnkalender", "Babysitter-Ansicht");
        put(6, 84, "Kita");
        put(6, 240, Place.FAMILY);
        put(9, 84, "Wörter und Sprüche");
        put(15, 60, "Töpfchen");
        put(18, 120, "Bildkarten", "Sanduhr");
        put(24, 999, "Medienzeit");
        put(36, 999, "Aufgaben und Sterne");
        put(48, 999, "Taschengeld");
        put(9, 228, "Elternabende und Fristen");
        put(60, 999, "Stundenplan", "Hausaufgaben und Arbeiten", "Schulferien");
        put(0, 96, "Kaufratgeber");
        put(72, 999, "Klassenarbeiten und Prüfungen");
        put(9, 228, "Speiseplan");
    }

    private static void put(int from, int to, String... names) {
        for (String n : names) AGES.put(n, new int[] {from, to});
    }

    static boolean fits(String name, double months) {
        int[] a = AGES.get(name);
        return a == null || months >= a[0] && months < a[1];
    }
}
