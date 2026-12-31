package app.zwergentakt;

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

    /** Tag der Rückreise, ab dem wieder die Uhr von zu Hause gilt. NO_DAY = keine. Steht getrennt vom übrigen Plan, weil ältere Versionen ihn sonst nicht lesen. */
    long back = SleepMath.NO_DAY;

    /** Weite Reisen über mehr als sechs Stunden: Vorher sind zwei Tage genug, und am Ziel geht es gleich in die Nähe der Ortszeit. */
    private static final int FAR = 360, NEAR = 180, EARLY = 2;

    /** Minuten je Tag für einen Zeitunterschied. Mehr als eine Stunde am Tag schafft der Körper kaum. */
    static int step(int jump) {
        int size = Math.abs(jump);
        return size > FAR ? 60 : size > 180 ? 30 : 15;
    }

    private boolean far() {
        return Math.abs(jump) > FAR;
    }

    private int days(int size) {
        return Math.min(far() ? EARLY : 7, (size + step - 1) / step);
    }

    /** Beginnt so früh wie nötig, aber höchstens eine Woche vorher und nicht vor heute. */
    void plan(long today) {
        lead = (int) Math.max(0, Math.min(days(Math.abs(jump)), day - today));
    }

    /** Erster und letzter Tag mit verschobener Zeit. */
    long first() {
        return day - lead;
    }

    long last() {
        return returns() ? back + Math.max(-1, (home() + step - 1) / step - 1) : day + Math.max(-1, (there() + step - 1) / step - 1);
    }

    boolean returns() {
        return day != SleepMath.NO_DAY && back != SleepMath.NO_DAY && back > day;
    }

    /** So weit liegt die Bettzeit am ersten Tag am Ziel noch neben der Ortszeit. */
    private int there() {
        int rest = Math.max(0, Math.abs(jump) - lead * step);
        return far() ? Math.min(NEAR, rest) : rest;
    }

    /** Ab diesem Tag geht es am Ziel schon wieder Richtung zu Hause. Auf kurzen Reisen bleibt dafür weniger Zeit. */
    private long turn() {
        return back - Math.min(days(Math.abs(jump)), (back - day) / 3);
    }

    /** So viele Minuten ist der Körper an einem Tag am Ziel schon umgestellt. */
    private int settled(long on) {
        int size = Math.abs(jump);
        if (!returns() || on < turn()) return size - Math.max(0, there() - (int) (on - day) * step);
        return Math.max(0, settled(turn() - 1) - (int) (on - turn() + 1) * step);
    }

    /** So weit liegt die Bettzeit am ersten Tag zu Hause noch daneben. */
    private int home() {
        int rest = settled(back - 1);
        return far() ? Math.min(NEAR, rest) : rest;
    }

    /** Verschiebung der Bettzeit in Minuten an einem Tag, nach der Uhr, die an diesem Tag gilt. */
    int offset(long on) {
        if (day == SleepMath.NO_DAY || jump == 0 || on < first() || on > last()) return 0;
        int size = Math.abs(jump), sign = jump > 0 ? 1 : -1;
        if (on < day) return -sign * Math.min(size, (int) (on - first() + 1) * step);
        if (returns() && on >= back) return -sign * Math.max(0, home() - (int) (on - back) * step);
        return sign * (size - settled(on));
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
            day = back = SleepMath.NO_DAY;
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

    /** Alles für den Vergleich, ob sich der Plan geändert hat. */
    String whole() {
        return returns() ? text() + "|" + back : text();
    }

    /** Liest die Rückreise nach dem Plan. Unmögliches zählt als keine. */
    void readBack(long on) {
        back = day != SleepMath.NO_DAY && on > day && on - day <= 400 ? on : SleepMath.NO_DAY;
    }
}
