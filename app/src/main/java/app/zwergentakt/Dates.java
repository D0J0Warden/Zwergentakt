package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Termine, die nicht nur ein Kind betreffen, und die Übersicht über alles mit einem Tag. Ohne Oberfläche, siehe DatesPage. */
final class Dates {
    /** So lange bleibt ein begonnener Termin oben stehen. */
    static final long RUNNING = 60 * SleepMath.MIN;

    private Dates() {}

    /** Für wen der Termin ist, leer = alle. */
    static List<String> people(Thing t) {
        List<String> l = new ArrayList<>();
        for (String s : t.text.split("\n")) if (!s.trim().isEmpty()) l.add(s.trim());
        return l;
    }

    static void people(Thing t, Collection<String> names) {
        t.text = String.join("\n", names);
    }

    static String note(Thing t) {
        int i = t.log.indexOf('\n');
        return i < 0 ? "" : t.log.substring(i + 1);
    }

    static boolean loud(Thing t) {
        return t.log.startsWith("!");
    }

    static List<Integer> leads(Thing t) {
        int i = t.log.indexOf('\n');
        List<Integer> l = new ArrayList<>();
        for (String s : Alarm.clean((i < 0 ? t.log : t.log.substring(0, i)).replace("!", "")).split(",")) if (!s.isEmpty()) l.add(Integer.parseInt(s));
        return l;
    }

    static void details(Thing t, Collection<Integer> leads, boolean loud, String note) {
        List<String> l = new ArrayList<>();
        for (int x : new java.util.TreeSet<>(leads)) l.add(x + "");
        t.log = (loud ? "!" : "") + String.join(",", l) + "\n" + note;
    }

    /** Als gewöhnlicher Termin, damit Wiederholung und Erinnerung überall gleich rechnen. */
    static Appointment plain(Thing t) {
        Appointment a = new Appointment();
        a.id = t.id;
        a.title = t.title;
        a.at = t.at;
        a.secret = t.secret;
        a.note = note(t);
        a.cancelled = t.state == 1 ? 2 : 0;
        done(a, done(t));
        a.repeat = t.count >= 0 && t.count < Alarm.REPEATS.length ? t.count : 0;
        a.loud = loud(t);
        Alarm.leads(a, leads(t));
        return a;
    }

    /** Ein Kinderhandy zeigt nur, was für alle oder für dieses Kind ist. Die übrigen Termine können ein Geschenk verraten. */
    static boolean sees(Thing t, String me, int role) {
        List<String> l = people(t);
        return role != Role.CHILD || l.isEmpty() || l.contains(me);
    }

    /** Erinnert werden alle, die es betrifft. Hat von ihnen niemand ein eigenes Handy, erinnern die Handys der Großen. */
    static boolean rings(Thing t, List<Thing> all, String me, int role) {
        List<String> l = people(t);
        // Von einem privaten Termin weiß kein anderes Handy.
        if (t.secret || l.isEmpty() || l.contains(me)) return true;
        if (role == Role.CHILD) return false;
        for (Thing p : Person.all(all)) if (p.count == Person.JOINED && l.contains(p.title)) return false;
        return true;
    }

    /** So lange nach dem Beginn fragt die App, ob der Termin erledigt ist, und nach zwei Wochen nicht mehr. */
    static final long WAIT = 6 * 60 * SleepMath.MIN, LATEST = 14 * SleepMath.DAY;

    static boolean done(Appointment t) {
        return t.cancelled == 0 && t.who.equals(Appointment.DONE);
    }

    static void done(Appointment t, boolean on) {
        if (t.cancelled == 0) t.who = on ? Appointment.DONE : "";
    }

    static boolean done(Thing t) {
        return t.state == 2;
    }

    static void done(Thing t, boolean on) {
        if (t.state != 1) t.state = on ? 2 : 0;
    }

    /** Wiederkehrende laufen von selbst weiter, nach Abgesagten muss niemand fragen. */
    static boolean asks(Appointment t, long now) {
        return t.repeat == 0 && t.cancelled == 0 && !done(t) && t.at + WAIT <= now && t.at > now - LATEST;
    }

    // ---------------------------------------------------------------- Privat

    static final String PRIVATE = "Privater Termin";

    /** Erledigte und vergangene private Termine zeigen nur noch, dass da einer war. Alles Weitere steht erst im geöffneten Termin. */
    static boolean veiled(Item i, long now) {
        if (!i.secret) return false;
        Appointment t = i instanceof Appointment ? (Appointment) i : plain((Thing) i);
        return done(t) || t.repeat == 0 && t.at + WAIT <= now;
    }

    /** Für Tabellen und alles andere, was das Handy verlässt. */
    static List<Appointment> veil(List<Appointment> all) {
        List<Appointment> l = new ArrayList<>();
        for (Appointment t : all) {
            if (t.secret) {
                Appointment x = new Appointment();
                x.title = T.t(PRIVATE);
                x.at = t.at;
                x.repeat = t.repeat;
                x.cancelled = t.cancelled;
                l.add(x);
            } else l.add(t);
        }
        return l;
    }

    // ---------------------------------------------------------------- Übersicht

    static final class Row {
        /** Bei ganzen Tagen der Beginn des Tages. */
        final long at;
        final boolean day;
        final String title, kind, below;
        /** Leer = alle. */
        final List<String> who;
        final boolean off;
        final Store store;
        final Item item;

        Row(Store store, Item item, long at, boolean day, String title, String kind, String below, List<String> who, boolean off) {
            boolean veil = item != null && Dates.veiled(item, System.currentTimeMillis());
            this.store = store;
            this.item = item;
            this.at = at;
            this.day = day;
            this.title = veil ? (title.startsWith("✓ ") ? "✓ " : "") + T.t(PRIVATE) : title;
            this.kind = kind;
            this.below = veil ? "" : below;
            this.who = who;
            this.off = off;
        }

        boolean veiled() {
            return item != null && Dates.veiled(item, System.currentTimeMillis());
        }

        long epoch(ZoneId z) {
            return Instant.ofEpochMilli(at).atZone(z).toLocalDate().toEpochDay();
        }

        boolean of(String name) {
            return name.isEmpty() || who.isEmpty() || who.contains(name);
        }
    }

    static long start(long day, ZoneId z) {
        return LocalDate.ofEpochDay(day).atStartOfDay(z).toInstant().toEpochMilli();
    }

    private static String often(int repeat) {
        return repeat == 0 ? "" : T.t(Alarm.REPEATS[repeat]);
    }

    private static String join(String... all) {
        List<String> l = new ArrayList<>();
        for (String s : all) if (!s.trim().isEmpty()) l.add(s.trim());
        return String.join("\n", l);
    }

    /** Alles mit einem Tag, was in der Ablage eines Kindes liegt und dieses Handy sehen darf. */
    static List<Row> kid(Store s, String name, long now, ZoneId z) {
        List<Row> l = new ArrayList<>();
        List<String> who = Collections.singletonList(name);
        long today = Instant.ofEpochMilli(now).atZone(z).toLocalDate().toEpochDay();
        for (Appointment t : s.seenAppointments()) {
            long at = Alarm.next(t, now - RUNNING, z);
            if (at > now - RUNNING) l.add(new Row(s, t, at, false, Visit.label(t.title), "", join(t.note, often(t.repeat), t.cancelText()), who, t.cancelled != 0));
        }
        for (Thing t : s.things) {
            if (s.rights != null && !s.sees(Rights.area(t))) continue;
            if (t.kind.equals(Thing.EVENING) && t.at > now - RUNNING) {
                l.add(evening(s, t, who));
            } else if (t.kind.equals(Thing.TASK) && Exams.is(t) && t.count == 0 && t.at >= today) {
                l.add(new Row(s, t, start(t.at, z), true, t.title, Exams.type(t), t.text, who, false));
            } else if (t.kind.equals(Thing.CLOSED) && t.at + Math.max(1, t.count) > today) {
                l.add(closed(s, t, Math.max(today, t.at), who, z));
            } else if (t.kind.equals(Thing.DUE) && t.count == 0) {
                l.add(new Row(s, t, start(Math.max(today, t.at), z), true, t.title, "Frist", "", due(t, who), false));
            }
        }
        return l;
    }

    /** Die Termine einer Familie. */
    static List<Row> home(Store s, long now, ZoneId z) {
        List<Row> l = new ArrayList<>();
        if (s.rights != null && !s.sees(Rights.FAMILY_DATES)) return l;
        for (Thing t : s.things) {
            if (!t.kind.equals(Thing.DATE) || !sees(t, s.me, s.role)) continue;
            Appointment a = plain(t);
            long at = Alarm.next(a, now - RUNNING, z);
            if (at > now - RUNNING) l.add(new Row(s, t, at, false, t.title, "", join(a.note, often(a.repeat), t.state == 1 ? T.t("Abgesagt") : ""), people(t), t.state == 1));
        }
        return l;
    }

    // ---------------------------------------------------------------- Kalender

    /** So weit reicht der Kalender in ganzen Jahren zurück und voraus. */
    static final int BACK = 3, AHEAD = 10;

    static LocalDate first(LocalDate today) {
        return LocalDate.of(today.getYear() - BACK, 1, 1);
    }

    static LocalDate last(LocalDate today) {
        return LocalDate.of(today.getYear() + AHEAD, 12, 31);
    }

    /** Jeder Tag, an dem der Termin in diesem Zeitraum stattfindet. */
    static List<Long> times(Appointment a, long from, long to, ZoneId z) {
        List<Long> l = new ArrayList<>();
        long begin = start(from, z), end = start(to + 1, z);
        if (a.repeat == 0) {
            if (a.at >= begin && a.at < end) l.add(a.at);
            return l;
        }
        for (long at = a.at >= begin ? a.at : Alarm.next(a, begin - 1, z); at < end; at = Alarm.next(a, at, z)) l.add(at);
        return l;
    }

    /** Alles in einem Zeitraum, auch Vergangenes und jede Wiederholung einzeln. name = Kind, null = Familie. */
    static List<Row> span(Store s, String name, long from, long to, ZoneId z) {
        List<Row> l = new ArrayList<>(Birthdays.rows(s, name, from, to, z));
        if (name == null) {
            if (s.rights != null && !s.sees(Rights.FAMILY_DATES)) return l;
            for (Thing t : s.things) {
                if (!t.kind.equals(Thing.DATE) || !sees(t, s.me, s.role)) continue;
                Appointment a = plain(t);
                for (long at : times(a, from, to, z)) l.add(new Row(s, t, at, false, (done(t) ? "✓ " : "") + t.title, "", join(a.note, often(a.repeat), t.state == 1 ? T.t("Abgesagt") : ""), people(t), t.state == 1));
            }
            return l;
        }
        List<String> who = Collections.singletonList(name);
        for (Appointment t : s.seenAppointments())
            for (long at : times(t, from, to, z)) l.add(new Row(s, t, at, false, (done(t) ? "✓ " : "") + Visit.label(t.title), "", join(t.note, often(t.repeat), t.cancelText()), who, t.cancelled != 0));
        for (Thing t : s.things) {
            if (s.rights != null && !s.sees(Rights.area(t))) continue;
            if (t.kind.equals(Thing.EVENING)) {
                if (t.at >= start(from, z) && t.at < start(to + 1, z)) l.add(evening(s, t, who));
            } else if (t.kind.equals(Thing.TASK) && Exams.is(t)) {
                if (t.at >= from && t.at <= to) l.add(new Row(s, t, start(t.at, z), true, (t.count != 0 ? "✓ " : "") + t.title, Exams.type(t), t.text, who, false));
            } else if (t.kind.equals(Thing.CLOSED)) {
                for (long d = Math.max(from, t.at); d <= Math.min(to, t.at + Math.max(1, t.count) - 1); d++) l.add(closed(s, t, d, who, z));
            } else if (t.kind.equals(Thing.DUE)) {
                if (t.at >= from && t.at <= to) l.add(new Row(s, t, start(t.at, z), true, (t.count != 0 ? "✓ " : "") + t.title, "Frist", "", due(t, who), false));
            }
        }
        return l;
    }

    /** Ferien und freie Tage eines Kindes in einem Zeitraum. */
    static List<Holidays.Span> free(Store s, long from, long to) {
        List<Holidays.Span> l = new ArrayList<>();
        if (s.rights != null && !s.sees(Rights.HOLIDAYS)) return l;
        for (Holidays.Span x : Holidays.from(s.things, from)) if (x.from <= to) l.add(x);
        return l;
    }

    /** Das Kind und wer sich um die Frist kümmert. */
    private static List<String> due(Thing t, List<String> who) {
        Set<String> both = new LinkedHashSet<>(who);
        if (!t.text.trim().isEmpty()) both.add(t.text.trim());
        return new ArrayList<>(both);
    }

    private static Row evening(Store s, Thing t, List<String> who) {
        String[] p = t.text.split("\n", -1);
        Set<String> both = new LinkedHashSet<>(who);
        if (p.length > 1 && !p[1].trim().isEmpty()) both.add(p[1].trim());
        return new Row(s, t, t.at, false, t.title, "Elternabend", p[0], new ArrayList<>(both), false);
    }

    private static Row closed(Store s, Thing t, long day, List<String> who, ZoneId z) {
        String to = t.count > 1 ? T.t("{0} bis {1}", LifePage.date(t.at), LifePage.date(t.at + t.count - 1)) : "";
        return new Row(s, t, start(day, z), true, t.title, "Schließtage", join(to, t.text), who, false);
    }

    /** Nach Tag, ganze Tage zuerst. */
    static void sort(List<Row> l, ZoneId z) {
        l.sort((x, y) -> {
            int c = Long.compare(x.epoch(z), y.epoch(z));
            if (c == 0) c = Boolean.compare(y.day, x.day);
            if (c == 0) c = Long.compare(x.at, y.at);
            return c != 0 ? c : x.title.compareTo(y.title);
        });
    }

    /** Vergangene Termine einer Familie, der neueste zuerst. */
    static List<Thing> past(Store s, long now) {
        List<Thing> l = new ArrayList<>();
        if (s.rights != null && !s.sees(Rights.FAMILY_DATES)) return l;
        for (Thing t : s.things) if (t.kind.equals(Thing.DATE) && t.count == 0 && !done(t) && t.at <= now - RUNNING && sees(t, s.me, s.role)) l.add(t);
        l.sort((x, y) -> Long.compare(y.at, x.at));
        return l;
    }
}
