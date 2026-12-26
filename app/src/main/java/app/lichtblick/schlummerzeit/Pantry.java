package app.lichtblick.schlummerzeit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Rechnet mit dem Vorrat. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Pantry {
    /** So viele Tage vorher steht etwas auf der Einkaufsliste. */
    static final int SOON = 4;
    static final String BREAST = "Muttermilch";

    /** Bestand und Verbrauch einer Sache. */
    static final class Level {
        double left, perDay;
        /** Verbrauch der letzten sieben Tage, heute steht hinten. */
        final double[] week = new double[7];

        /** Reicht noch so viele Tage, -1 = noch nicht abschätzbar. */
        double days() {
            return perDay <= 0 ? -1 : left / perDay;
        }

        double today() {
            return week[6];
        }

        boolean low() {
            return left <= 0 || perDay > 0 && days() < SOON;
        }
    }

    private Pantry() {}

    /** Beutel, die noch da sind; was zuerst verbraucht werden sollte, steht vorn. */
    static List<Stock> milk(List<Stock> all, ZoneId z) {
        List<Stock> out = new ArrayList<>();
        for (Stock s : all) if (s.kind == Stock.MILK && s.used == 0) out.add(s);
        out.sort((a, b) -> Long.compare(a.until(z), b.until(z)));
        return out;
    }

    /** Ob diese Packung oder dieser Verbrauch dazugehört. Windeln und Milchpulver zählen über alle Marken zusammen. */
    private static boolean belongs(Stock s, int kind, String title) {
        return (s.kind == kind || s.kind == Stock.USE && s.of == kind) && (kind != Stock.OTHER || s.title.equals(title));
    }

    /** Verbrauch als Zeitpunkt und Menge: Windeln und Flaschen aus dem Tagebuch, alles andere von Hand eingetragen. */
    private static List<double[]> usage(List<Stock> all, List<Event> events, int kind, String title, double per, long now) {
        List<double[]> out = new ArrayList<>();
        for (Stock s : all) if (s.kind == Stock.USE && belongs(s, kind, title) && s.at <= now) out.add(new double[] {s.at, s.amount});
        for (Event e : events) {
            if (e.at > now) continue;
            if (kind == Stock.DIAPERS && e.type == Event.DIAPER) out.add(new double[] {e.at, 1});
            if (kind == Stock.FORMULA && e.type == Event.BOTTLE && e.value > 0 && !e.text.contains(BREAST)) out.add(new double[] {e.at, e.value * per / 100});
        }
        out.sort((a, b) -> Double.compare(a[0], b[0]));
        return out;
    }

    /** null, solange nichts davon eingetragen wurde. title zählt nur bei OTHER. */
    static Level level(List<Stock> all, List<Event> events, int kind, String title, long now, ZoneId z) {
        List<Stock> packs = new ArrayList<>();
        double per = 0;
        for (Stock s : all) {
            if (s.kind != kind || !belongs(s, kind, title)) continue;
            packs.add(s);
            if (s.per > 0) per = s.per;
        }
        if (packs.isEmpty()) return null;
        packs.sort((a, b) -> Long.compare(a.at, b.at));
        List<double[]> use = usage(all, events, kind, title, per, now);
        Level l = new Level();
        int k = 0;
        for (Stock s : packs) {
            for (; k < use.size() && use.get(k)[0] < s.at; k++) l.left = Math.max(0, l.left - use.get(k)[1]);
            l.left = s.level ? s.amount : l.left + s.amount;
        }
        for (; k < use.size(); k++) l.left = Math.max(0, l.left - use.get(k)[1]);
        LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        double sum = 0, first = 0;
        for (double[] u : use) {
            long ago = today.toEpochDay() - Instant.ofEpochMilli((long) u[0]).atZone(z).toLocalDate().toEpochDay();
            if (ago < 7) l.week[(int) (6 - ago)] += u[1];
            if (u[0] < now - 7 * SleepMath.DAY) continue;
            if (first == 0) first = u[0];
            sum += u[1];
        }
        // Erst nach einem vollen Tag sagt der Verbrauch etwas aus.
        if (first != 0 && now - first >= SleepMath.DAY) l.perDay = sum * SleepMath.DAY / (now - first);
        return l;
    }

    /** Namen aller selbst angelegten Dinge, in der Reihenfolge des ersten Eintrags. */
    static List<String> products(List<Stock> all) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (Stock s : all) if (s.kind == Stock.OTHER) out.add(s.title);
        return new ArrayList<>(out);
    }

    /** Was laut Inventar fehlt, ohne die selbst eingetragenen Wünsche. */
    static List<String> missing(List<Stock> all, List<Event> events, long now, ZoneId z) {
        List<String> out = new ArrayList<>();
        for (int kind : new int[] {Stock.DIAPERS, Stock.FORMULA}) {
            Level l = level(all, events, kind, "", now, z);
            Stock last = latest(all, kind, null);
            if (l != null && l.low()) out.add(last.title.isEmpty() ? Stock.KINDS[kind] : last.title);
        }
        for (String p : products(all)) if (level(all, events, Stock.OTHER, p, now, z).low()) out.add(p);
        return out;
    }

    static List<Stock> wishes(List<Stock> all) {
        List<Stock> out = new ArrayList<>();
        for (Stock s : all) if (s.kind == Stock.WISH && s.used == 0) out.add(s);
        return out;
    }

    /** Letzte echte Packung, sonst die letzte Zählung; title == null nimmt jede dieser Art. */
    static Stock latest(List<Stock> all, int kind, String title) {
        Stock best = null;
        for (Stock s : all) {
            if (s.kind != kind || title != null && !s.title.equals(title)) continue;
            if (best == null || best.level && !s.level || best.level == s.level && s.at >= best.at) best = s;
        }
        return best;
    }

    /** Der Beutel mit diesem Code, der noch da ist. Behälter und Code lassen sich danach wieder verwenden. */
    static Stock bag(List<Stock> all, String code) {
        for (Stock s : all) if (s.kind == Stock.MILK && s.used == 0 && s.code.equals(code)) return s;
        return null;
    }

    /** Ein bekanntes Produkt mit diesem Code, sonst null. */
    static Stock product(List<Stock> all, String code) {
        Stock best = null;
        for (Stock s : all) if (s.kind != Stock.MILK && s.kind != Stock.WISH && s.kind != Stock.USE && s.code.equals(code) && (best == null || s.at >= best.at)) best = s;
        return best;
    }

    /** Abgepumpte Menge seit diesem Zeitpunkt. */
    static double pumped(List<Stock> all, long from) {
        double sum = 0;
        for (Stock s : all) if (s.kind == Stock.MILK && s.at >= from) sum += s.amount;
        return sum;
    }

    /** Erinnerungen vor dem Ablauf, höchstens eine am Tag. */
    static List<Alarm> alarms(List<Stock> all, long after, ZoneId z) {
        Map<LocalDate, List<Stock>> days = new java.util.TreeMap<>();
        for (Stock s : milk(all, z)) {
            long t = remind(s, z);
            if (t > after) days.computeIfAbsent(Instant.ofEpochMilli(t).atZone(z).toLocalDate(), d -> new ArrayList<>()).add(s);
        }
        List<Alarm> out = new ArrayList<>();
        for (List<Stock> bags : days.values()) {
            long at = Long.MAX_VALUE, until = Long.MAX_VALUE;
            double ml = 0;
            for (Stock s : bags) {
                at = Math.min(at, remind(s, z));
                until = Math.min(until, s.until(z));
                ml += s.amount;
            }
            out.add(new Alarm(at, T.t("Muttermilch bald verbrauchen"), T.t("{0} ml, haltbar bis {1} Uhr", Event.number(ml), Instant.ofEpochMilli(until).atZone(z)
                    .format(T.date("EE d.M., HH:mm"))), false, ""));
        }
        return out;
    }

    /** Zu einer Uhrzeit, zu der niemand geweckt wird, außer es eilt. */
    private static long remind(Stock s, ZoneId z) {
        long until = s.until(z), hour = 60 * SleepMath.MIN;
        if (s.place == Stock.ROOM) return until - hour;
        if (s.place == Stock.WARM) return 0;
        long t = until - (s.place == Stock.FREEZER ? 7 * SleepMath.DAY : s.place == Stock.ICEBOX ? 2 * SleepMath.DAY : s.place == Stock.THAWED ? 12 * hour : SleepMath.DAY);
        ZonedDateTime d = Instant.ofEpochMilli(t).atZone(z);
        if (d.getHour() < 8) d = d.toLocalDate().atTime(8, 0).atZone(z);
        else if (d.getHour() >= 20) d = d.toLocalDate().atTime(20, 0).atZone(z);
        return d.toInstant().toEpochMilli();
    }
}
