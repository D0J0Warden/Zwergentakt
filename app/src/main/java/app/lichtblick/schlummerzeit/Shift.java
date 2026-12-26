package app.lichtblick.schlummerzeit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.zone.ZoneOffsetTransition;

/** Verschiebt die Bettzeit rund um Zeitumstellung oder Reise in kleinen Schritten. */
final class Shift {
    /** Tag, ab dem die neue Uhrzeit gilt, als epochDay. NO_DAY = kein Plan. */
    long day = SleepMath.NO_DAY;
    /** Um so viele Minuten springt die Uhr an diesem Tag vor, negativ = zurück. */
    int jump;
    /** Minuten je Tag. */
    int step = 15;
    /** An so vielen Tagen davor wird schon verschoben. */
    int lead;

    /** Beginnt so früh wie nötig, aber höchstens eine Woche vorher und nicht vor heute. */
    void plan(long today) {
        lead = (int) Math.max(0, Math.min(Math.min(7, (Math.abs(jump) + step - 1) / step), day - today));
    }

    /** Erster und letzter Tag mit verschobener Zeit. */
    long first() {
        return day - lead;
    }

    long last() {
        int rest = Math.max(0, Math.abs(jump) - lead * step);
        return day + Math.max(-1, (rest + step - 1) / step - 1);
    }

    /** Verschiebung der Bettzeit in Minuten an einem Tag, nach der Uhr, die an diesem Tag gilt. */
    int offset(long on) {
        if (day == SleepMath.NO_DAY || jump == 0 || on < first() || on > last()) return 0;
        int size = Math.abs(jump), sign = jump > 0 ? 1 : -1;
        if (on < day) return -sign * Math.min(size, (int) (on - first() + 1) * step);
        return sign * Math.max(0, size - lead * step - (int) (on - day) * step);
    }

    /** Nächste Zeitumstellung oder null, wenn es am Ort keine gibt. */
    static Shift next(long now, ZoneId z) {
        ZoneOffsetTransition t = z.getRules().nextTransition(Instant.ofEpochMilli(now));
        if (t == null) return null;
        Shift s = new Shift();
        s.day = LocalDate.from(t.getDateTimeBefore()).toEpochDay();
        s.jump = (int) t.getDuration().toMinutes();
        s.plan(Instant.ofEpochMilli(now).atZone(z).toLocalDate().toEpochDay());
        return s;
    }

    String text() {
        return day == SleepMath.NO_DAY ? "" : day + "|" + jump + "|" + step + "|" + lead;
    }

    /** Liefert false und ändert nichts, wenn der Text ungültig ist. */
    boolean read(String text) {
        if (text.isEmpty()) {
            day = SleepMath.NO_DAY;
            jump = 0;
            return true;
        }
        if (!text.matches("-?\\d{1,7}\\|-?\\d{1,3}\\|\\d{1,2}\\|\\d")) return false;
        String[] p = text.split("\\|");
        int j = Integer.parseInt(p[1]), s = Integer.parseInt(p[2]);
        if (Math.abs(j) > 720 || s < 5 || s > 60) return false;
        day = Long.parseLong(p[0]);
        jump = j;
        step = s;
        lead = Integer.parseInt(p[3]);
        return true;
    }
}
